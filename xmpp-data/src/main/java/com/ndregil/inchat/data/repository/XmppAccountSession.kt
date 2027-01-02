package com.ndregil.inchat.data.repository

import android.content.Context
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.network.BlockedContactsManager
import com.ndregil.inchat.data.network.JingleCallManager
import com.ndregil.inchat.data.network.JingleFileTransferManager
import com.ndregil.inchat.data.network.MultiUserChatManager
import com.ndregil.inchat.data.network.RosterManager
import com.ndregil.inchat.data.network.ServiceDiscoveryManager
import com.ndregil.inchat.data.network.Xep0049PrivateStorageManager
import com.ndregil.inchat.data.network.Xep0085ChatStateManager
import com.ndregil.inchat.data.network.Xep0249DirectInviteManager
import com.ndregil.inchat.data.network.Xep0352CsiManager
import com.ndregil.inchat.data.network.XmppAvatarManager
import com.ndregil.inchat.data.network.XmppConnectionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import org.jivesoftware.smack.XMPPConnection
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Isolated XMPP session container for a single saved/enabled account.
 * Multiple [XmppAccountSession] instances run concurrently in [XmppRepository]
 * so all enabled accounts stay online and process messages independently.
 */
class XmppAccountSession(
    val accountJid: String,
    context: Context,
    database: AppDatabase,
    scope: CoroutineScope,
    initialAccount: XmppAccount = XmppAccount(jid = accountJid)
) {
    @Volatile
    var accountModel: XmppAccount = initialAccount

    val smackConnectionManager = XmppConnectionManager()
    val smackAvatarManager = XmppAvatarManager(smackConnectionManager, database.avatarDao(), scope)
    val smackMucManager = MultiUserChatManager(smackConnectionManager, smackAvatarManager, scope)
    val smackDiscoManager = ServiceDiscoveryManager(smackConnectionManager)
    val smackRosterManager = RosterManager(smackConnectionManager, smackAvatarManager, scope, accountJid)
    val smackCallManager = JingleCallManager(context, smackConnectionManager, scope).apply {
        accountJid = this@XmppAccountSession.accountJid
    }
    val jingleFileTransferManager = JingleFileTransferManager(context, smackConnectionManager, scope, accountJid)
    val privateStorageManager = Xep0049PrivateStorageManager(smackConnectionManager)
    val chatStateManager = Xep0085ChatStateManager(smackConnectionManager, smackMucManager, scope)
    val directInviteManager = Xep0249DirectInviteManager(smackConnectionManager, accountJid)
    val csiManager = Xep0352CsiManager(smackConnectionManager, accountJid)
    val blockedContactsManager = BlockedContactsManager(context, smackConnectionManager).apply {
        setActiveAccount(this@XmppAccountSession.accountJid)
    }

    val connectionMutex = Mutex()
    val incomingMessageMutex = Mutex()
    val autoJoinMutex = Mutex()
    val verifyMembershipMutex = Mutex()
    val reconnectCheckMutex = Mutex()
    val pushRegistrationMutex = Mutex()
    val jelajahJoinMutex = Mutex()
    val accountToggleMutex = Mutex()
    val bookmarkSyncMutex = Mutex()
    val listenerAttachLock = Any()

    // Tracks recent local bookmark auto-join writes (normRoomJid -> Pair(timestampMs, isAutoJoin))
    // to ignore stale in-flight PEP notifications echoing pre-update server state.
    val recentLocalBookmarkAutoJoin = ConcurrentHashMap<String, Pair<Long, Boolean>>()

    @Volatile
    var lastAutoJoinCompletedAtMs: Long = 0L

    @Volatile
    var lastConnectCompletedAtMs: Long = 0L

    @Volatile
    var lastConnectSucceeded: Boolean = false

    @Volatile
    var omemoReadyForSession: Boolean = false

    @Volatile
    var lastAttachedConnection: XMPPConnection? = null

    @Volatile
    var lastAttachedReceiptConnection: XMPPConnection? = null

    val mamSyncJobs = ConcurrentHashMap<String, Job>()
    val mamSyncMutexes = ConcurrentHashMap<String, Mutex>()
    val activeMamSyncRooms = ConcurrentHashMap.newKeySet<String>()
    val pendingPostOmemoMamSync = ConcurrentHashMap.newKeySet<String>()
    val postOmemoSyncedRoomsForSession = ConcurrentHashMap.newKeySet<String>()
    val postOmemoSyncAttemptsForSession = ConcurrentHashMap<String, Int>()
    val omemoDecryptFailureCounts = ConcurrentHashMap<String, Int>()
    val manuallyLeftRooms = ConcurrentHashMap.newKeySet<String>()

    val processedStanzaIdsLock = Any()
    val processedStanzaIds = object : LinkedHashMap<String, Boolean>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean {
            return size > 500
        }
    }

    val userPresence = MutableStateFlow(UserPresence.ONLINE)
    val userStatusMessage = MutableStateFlow(
        initialAccount.statusMessage
            .trim()
            .takeUnless {
                it.equals("Active on InChat", ignoreCase = true) ||
                    it.equals("Aktif di InChat", ignoreCase = true)
            }
            .orEmpty()
    )

    @Volatile
    var isAttached: Boolean = false

    @Volatile
    var isReleased: Boolean = false

    @Volatile
    var waitingForNetwork: Boolean = false

    @Volatile
    var consecutiveConflictCount: Int = 0

    @Volatile
    var lastConflictHandledAtMs: Long = 0L

    @Volatile
    var conflictRecoveryInProgress: Boolean = false

    val sessionEpoch = AtomicLong(0L)
    val toggleGeneration = AtomicLong(0L)

    @Volatile
    var activeConnectJob: Job? = null

    @Volatile
    var postConnectJoinJob: Job? = null

    @Volatile
    var fallbackReconnectJob: Job? = null

    @Volatile
    var conflictRecoveryJob: Job? = null

    init {
        smackCallManager.isBlockedChecker = { jid ->
            blockedContactsManager.isBlocked(jid)
        }
        smackCallManager.onNonCallJingleIq = { iq, action, sid, rawXml ->
            jingleFileTransferManager.handleIncomingJingleIq(iq, action, sid, rawXml)
        }
        jingleFileTransferManager.isBlockedChecker = { jid ->
            blockedContactsManager.isBlocked(jid)
        }
        chatStateManager.isBlockedChecker = { jid ->
            blockedContactsManager.isBlocked(jid)
        }
        directInviteManager.isBlockedChecker = { jid ->
            blockedContactsManager.isBlocked(jid)
        }
    }

    fun resetSessionTracking() {
        omemoReadyForSession = false
        postOmemoSyncedRoomsForSession.clear()
        postOmemoSyncAttemptsForSession.clear()
        omemoDecryptFailureCounts.clear()
        activeMamSyncRooms.clear()
        pendingPostOmemoMamSync.clear()
        postConnectJoinJob?.cancel()
        postConnectJoinJob = null
        synchronized(processedStanzaIdsLock) {
            processedStanzaIds.clear()
        }
        synchronized(listenerAttachLock) {
            lastAttachedConnection = null
            lastAttachedReceiptConnection = null
        }
        runCatching { csiManager.reset() }
    }

    suspend fun cancelInFlightConnect() {
        isReleased = true
        sessionEpoch.incrementAndGet()
        activeConnectJob?.cancel()
        activeConnectJob = null
        postConnectJoinJob?.cancel()
        postConnectJoinJob = null
        fallbackReconnectJob?.cancel()
        fallbackReconnectJob = null
        conflictRecoveryJob?.cancel()
        conflictRecoveryJob = null
        conflictRecoveryInProgress = false
        runCatching { smackConnectionManager.disconnect() }
    }

    suspend fun disconnectAndRelease(leaveRooms: Boolean = true) {
        isReleased = true
        sessionEpoch.incrementAndGet()
        activeConnectJob?.cancel()
        activeConnectJob = null
        postConnectJoinJob?.cancel()
        postConnectJoinJob = null
        fallbackReconnectJob?.cancel()
        fallbackReconnectJob = null
        conflictRecoveryJob?.cancel()
        conflictRecoveryJob = null
        conflictRecoveryInProgress = false
        manuallyLeftRooms.clear()
        resetSessionTracking()
        mamSyncJobs.values.forEach { runCatching { it.cancel() } }
        mamSyncJobs.clear()
        if (leaveRooms) {
            runCatching { smackMucManager.leaveAllRooms() }
        } else {
            runCatching { smackMucManager.resetMucSession() }
        }
        runCatching { smackRosterManager.release() }
        runCatching { chatStateManager.release() }
        runCatching { directInviteManager.release() }
        runCatching { csiManager.release() }
        runCatching { jingleFileTransferManager.release() }
        runCatching { smackCallManager.release() }
        runCatching { smackConnectionManager.disconnect() }
    }
}

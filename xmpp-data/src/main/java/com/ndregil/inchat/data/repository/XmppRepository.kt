package com.ndregil.inchat.data.repository

import androidx.room.withTransaction
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.local.security.LocalSecretCipher
import android.util.Log
import com.ndregil.inchat.data.local.entity.AccountEntity
import com.ndregil.inchat.data.local.entity.ContactEntity
import com.ndregil.inchat.data.local.entity.MessageEntity
import com.ndregil.inchat.data.local.entity.RoomConfigEntity
import com.ndregil.inchat.data.local.entity.RoomEntity
import com.ndregil.inchat.data.model.CallInfo
import com.ndregil.inchat.data.model.CallState
import com.ndregil.inchat.data.model.ConnectionErrorType
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.DiscoveredRoom
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.PublicDirectoryRoom
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.ServerDiscoResult
import com.ndregil.inchat.data.model.StanzaLog
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.network.XmppAvatarManager
import com.ndregil.inchat.data.network.HttpFileUploadManager
import com.ndregil.inchat.data.network.JingleCallManager
import com.ndregil.inchat.data.network.ClientRegistryManager
import com.ndregil.inchat.data.network.MultiUserChatManager
import com.ndregil.inchat.ui.i18n.getAppStrings
import com.ndregil.inchat.data.network.RosterManager
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.delay
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.core.AvatarCacheRegistry
import com.ndregil.inchat.core.AvatarProvider
import com.ndregil.inchat.data.network.ServiceDiscoveryManager
import com.ndregil.inchat.data.network.XmppConnectionManager
import com.ndregil.inchat.data.network.XmppConnectionService
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import com.ndregil.inchat.data.network.FirestoreErrorHandler
import com.ndregil.inchat.data.network.GoogleAdminAuthHelper
import com.ndregil.inchat.data.network.OperationType
import com.ndregil.inchat.ui.model.FeedSource
import com.ndregil.inchat.ui.model.GoogleAdminState
import com.ndregil.inchat.ui.model.JelajahAdminEntry
import com.ndregil.inchat.ui.model.JelajahBannedUser
import com.ndregil.inchat.ui.model.JelajahReport
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.data.network.fcm.PushMessagePayload
import com.ndregil.inchat.data.network.OmemoEncryptionManager
import com.ndregil.inchat.data.network.OmemoSupportResult
import com.ndregil.inchat.data.network.OmemoUndecidedDevice
import com.ndregil.inchat.data.network.Xep0352CsiManager
import com.ndregil.inchat.data.network.OmemoUndecidedDevicesException
import com.ndregil.inchat.data.network.OmemoUnsupportedContactException
import com.ndregil.inchat.util.MentionDetector
import org.jxmpp.jid.impl.JidCreate
import org.jivesoftware.smackx.delay.DelayInformationManager
import org.jivesoftware.smackx.push_notifications.PushNotificationsManager

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

sealed class SendMessageOutcome {
    object Sent : SendMessageOutcome()
    data class OmemoUnsupported(val reason: String, val failedMessageId: String) : SendMessageOutcome()
    data class OmemoUndecidedDevices(
        val targetBareJid: String,
        val devices: List<OmemoUndecidedDevice>,
        val reason: String,
        val failedMessageId: String
    ) : SendMessageOutcome()
    data class Failed(val reason: String, val failedMessageId: String?) : SendMessageOutcome()
}

class XmppRepository(
    private val context: android.content.Context,
    private val database: AppDatabase,
    private val scope: CoroutineScope
) {
    private val sessions = ConcurrentHashMap<String, XmppAccountSession>()
    private val translationInFlight = ConcurrentHashMap.newKeySet<String>()
    private val translationAttempted = ConcurrentHashMap<String, String>()
    private val autoTranslateSemaphore = Semaphore(4)
    private val bookmarkSyncPrefs by lazy {
        context.getSharedPreferences("inchat_bookmark_sync", android.content.Context.MODE_PRIVATE)
    }

    private fun pendingBookmarkPrefKey(prefix: String, accountJid: String): String =
        "${prefix}_${normalizeBareJid(accountJid).ifBlank { "default" }}"

    private fun getPendingBookmarkSet(prefix: String, accountJid: String): Set<String> {
        val raw = bookmarkSyncPrefs.getStringSet(pendingBookmarkPrefKey(prefix, accountJid), emptySet())
        return raw?.map { normalizeBareJid(it) }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }

    private fun addPendingBookmarkOp(prefix: String, accountJid: String, roomJid: String) {
        val clean = normalizeBareJid(roomJid)
        if (clean.isBlank()) return
        val key = pendingBookmarkPrefKey(prefix, accountJid)
        synchronized(bookmarkSyncPrefs) {
            val next = getPendingBookmarkSet(prefix, accountJid).toMutableSet()
            next.add(clean)
            bookmarkSyncPrefs.edit().putStringSet(key, next).apply()
        }
    }

    private fun removePendingBookmarkOp(prefix: String, accountJid: String, roomJid: String) {
        val clean = normalizeBareJid(roomJid)
        if (clean.isBlank()) return
        val key = pendingBookmarkPrefKey(prefix, accountJid)
        synchronized(bookmarkSyncPrefs) {
            val next = getPendingBookmarkSet(prefix, accountJid).toMutableSet()
            if (next.remove(clean)) {
                bookmarkSyncPrefs.edit().putStringSet(key, next).apply()
            }
        }
    }

    private suspend fun flushPendingBookmarkOps(session: XmppAccountSession) {
        if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) return
        session.bookmarkSyncMutex.withLock {
            flushPendingBookmarkOpsLocked(session)
        }
    }

    private suspend fun flushPendingBookmarkOpsLocked(session: XmppAccountSession) {
        val acct = session.accountJid
        if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) return

        for (pendingDel in getPendingBookmarkSet("pending_bm_del", acct)) {
            val delRes = session.smackMucManager.removeBookmark(pendingDel)
            if (delRes.isSuccess || isBookmarkStorageUnsupportedError(delRes.exceptionOrNull())) {
                removePendingBookmarkOp("pending_bm_del", acct, pendingDel)
            }
        }

        for (pendingUpsert in getPendingBookmarkSet("pending_bm_upsert", acct)) {
            val room = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, pendingUpsert)
                    ?: database.roomDao().getRoomByJidForAccount("", pendingUpsert)
            } else {
                database.roomDao().getRoomByJid(pendingUpsert)
            }
            val cfg = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, pendingUpsert)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", pendingUpsert)
            } else {
                database.roomConfigDao().getRoomConfigSync(pendingUpsert)
            }
            val isStillBookmarked = (room?.isBookmarked == true) || (cfg?.isBookmarked == true)
            val isGroup = room?.isGroupChat ?: cfg?.isGroupChat ?: isMucJid(pendingUpsert, acct)
            if (!isStillBookmarked || !isGroup) {
                removePendingBookmarkOp("pending_bm_upsert", acct, pendingUpsert)
                continue
            }
            val pendingAutoJoin = when {
                room != null && cfg != null -> room.isAutoJoin && cfg.isAutoJoin
                cfg != null -> cfg.isAutoJoin
                room != null -> room.isAutoJoin
                else -> true
            }
            val normPending = normalizeBareJid(pendingUpsert)
            if (normPending.isNotBlank()) {
                session.recentLocalBookmarkAutoJoin[normPending] = System.currentTimeMillis() to pendingAutoJoin
            }
            val pushRes = session.smackMucManager.saveBookmark(
                roomJid = pendingUpsert,
                name = cfg?.roomName?.takeIf { it.isNotBlank() } ?: room?.name ?: pendingUpsert.substringBefore("@"),
                nickname = cfg?.nickname?.takeIf { it.isNotBlank() }
                    ?: room?.myNickname?.takeIf { it.isNotBlank() }
                    ?: session.accountModel.nickname,
                password = LocalSecretCipher.decryptNullable(cfg?.password) ?: LocalSecretCipher.decryptNullable(room?.password),
                autoJoin = pendingAutoJoin
            )
            if (pushRes.isSuccess || isBookmarkStorageUnsupportedError(pushRes.exceptionOrNull())) {
                removePendingBookmarkOp("pending_bm_upsert", acct, pendingUpsert)
            }
        }
    }

    companion object {
        const val JELAJAH_MUC_JID = "inchat@conference.siacs.eu"
        const val JELAJAH_OWNER_ADMIN_EMAIL = "kangndregil@gmail.com"
        private val VALID_JID_DOC_REGEX = Regex("^[a-zA-Z0-9_.@+\\-]+$")
        private val VALID_EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private const val OMEMO_RETRY_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L
        private const val MAX_OMEMO_DECRYPT_ATTEMPTS_PER_SESSION = 2
        private const val MAM_SYNC_TOTAL_TIMEOUT_MS = 60_000L
        private const val FALLBACK_RECONNECT_DELAY_MS = 8_000L
        private const val PROBE_TIMEOUT_MS = 9_000L
        private const val MAX_CONSECUTIVE_CONFLICT_RETRIES = 3

        private val INTERNAL_CONTROL_SUBJECTS = setOf(
            "INCHAT_FEED_COMMENT",
            "INCHAT_FEED_LIKE",
            "INCHAT_FEED_COMMENT_LIKE",
            "INCHAT_STORY",
            "INCHAT_STORY_VIEW"
        )

        private val INTERNAL_CONTROL_PREFIXES = listOf(
            "[FEED_COMMENT]",
            "[FEED_LIKE]",
            "[FEED_COMMENT_LIKE]",
            "[STORY_UPDATE]",
            "[STORY_VIEWED]"
        )

        fun isInternalControlPayload(subject: String?, body: String?): Boolean {
            val cleanSubject = subject?.trim()
            if (!cleanSubject.isNullOrBlank() && INTERNAL_CONTROL_SUBJECTS.any { it.equals(cleanSubject, ignoreCase = true) }) {
                return true
            }
            val cleanBody = body?.trim() ?: return false
            if (cleanBody.isEmpty()) return false
            return INTERNAL_CONTROL_PREFIXES.any { prefix -> cleanBody.startsWith(prefix) }
        }

        @Volatile
        private var INSTANCE: XmppRepository? = null

        fun getInstance(context: android.content.Context): XmppRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    val db = AppDatabase.getDatabase(appContext)
                    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                    XmppRepository(appContext, db, appScope).also { repo ->
                        INSTANCE = repo
                        AvatarCacheRegistry.provider = object : AvatarProvider {
                            override fun getRoomAvatar(context: android.content.Context, key: String): ByteArray? {
                                val repo = getInstance(context)
                                val bare = key.substringBefore("/").lowercase(java.util.Locale.ROOT)
                                val acct = repo.activeSelectedRoomPair
                                    ?.takeIf { it.second.equals(bare, ignoreCase = true) }
                                    ?.first
                                return repo.getRoomAvatar(key, acct)
                            }

                            override fun getCachedAvatarOnly(context: android.content.Context, key: String): ByteArray? =
                                getInstance(context).getCachedAvatarOnlyAnySession(key)

                            override fun isMucDomain(context: android.content.Context, jidBare: String): Boolean {
                                val repo = getInstance(context)
                                val bare = jidBare.substringBefore("/").lowercase(java.util.Locale.ROOT)
                                val acct = repo.activeSelectedRoomPair
                                    ?.takeIf { it.second.equals(bare, ignoreCase = true) }
                                    ?.first
                                return repo.isMucJid(jidBare, acct)
                            }

                            override fun avatarUpdates(context: android.content.Context): SharedFlow<String> =
                                getInstance(context).allAvatarUpdates
                        }
                    }
                }
            }
        }
    }

    init {
        try {
            org.jivesoftware.smack.android.AndroidSmackInitializer.initialize(context)
        } catch (t: Throwable) {
            Log.w("XmppRepository", "AndroidSmackInitializer note: ${t.message}")
        }
        try {
            com.ndregil.inchat.data.network.HybridAndroidDnsResolver.setup()
        } catch (t: Throwable) {
            Log.w("XmppRepository", "HybridAndroidDnsResolver setup note: ${t.message}")
        }
    }

    private fun normalizeBareJid(jid: String?): String =
        jid.orEmpty().trim().substringBefore("/").lowercase(java.util.Locale.ROOT)

    private fun compositeRoomKey(accountJid: String, roomJid: String): String =
        "${normalizeBareJid(accountJid)}|${normalizeBareJid(roomJid)}"

    private val _currentAccount = MutableStateFlow(XmppAccount())
    val currentAccount: StateFlow<XmppAccount> = _currentAccount.asStateFlow()

    private val _sessionsRevision = MutableStateFlow(0L)

    private val fallbackSession: XmppAccountSession by lazy {
        XmppAccountSession("", context, database, scope, XmppAccount())
    }
    private val registrationConnectionManager = XmppConnectionManager()

    private fun focusedSessionOrNull(): XmppAccountSession? {
        val focusedJid = normalizeBareJid(_currentAccount.value.jid)
        return (if (focusedJid.isNotBlank()) sessions[focusedJid] else null)
            ?: sessions.values.firstOrNull()
    }

    private fun focusedSession(): XmppAccountSession = focusedSessionOrNull() ?: fallbackSession

    @OptIn(ExperimentalCoroutinesApi::class)
    private val focusedSessionFlow: StateFlow<XmppAccountSession> = combine(
        _currentAccount,
        _sessionsRevision
    ) { _, _ ->
        focusedSession()
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, fallbackSession)

    suspend fun hasAnyEnabledAccount(): Boolean = withContext(Dispatchers.IO) {
        database.accountDao().getEnabledAccountsSync().isNotEmpty()
    }

    fun getSession(accountJid: String?): XmppAccountSession? {
        val clean = normalizeBareJid(accountJid)
        if (clean.isBlank()) return focusedSessionOrNull()
        return sessions[clean]
    }

    private fun activeCallSession(): XmppAccountSession? {
        val focused = focusedSessionOrNull()?.takeIf { !it.isReleased }
        if (focused?.smackCallManager?.currentCall?.value?.let {
                it.state != com.ndregil.inchat.data.model.CallState.ENDED
            } == true
        ) {
            return focused
        }
        sessions.values.firstOrNull {
            !it.isReleased &&
                it.smackCallManager.currentCall.value?.let { c ->
                    c.state != com.ndregil.inchat.data.model.CallState.ENDED
                } == true
        }?.let { return it }
        if (focused?.smackCallManager?.currentCall?.value != null) {
            return focused
        }
        return sessions.values.firstOrNull { !it.isReleased && it.smackCallManager.currentCall.value != null }
    }

    private fun resolveSession(accountJid: String? = null, roomJid: String? = null): XmppAccountSession {
        val cleanExplicit = normalizeBareJid(accountJid)
        if (cleanExplicit.isNotBlank()) {
            return sessions[cleanExplicit] ?: focusedSession()
        }
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isNotBlank()) {
            activeSelectedRoomPair?.let { (acct, room) ->
                if (room.equals(cleanRoom, ignoreCase = true) && acct.isNotBlank()) {
                    sessions[acct]?.let { return it }
                }
            }
            val focused = focusedSessionOrNull()
            if (focused != null && (focused.smackMucManager.isRoomJoined(cleanRoom) ||
                    focused.smackMucManager.isRoomInActiveMucs(cleanRoom) ||
                    focused.smackRosterManager.contacts.value.any { normalizeBareJid(it.jid) == cleanRoom })
            ) {
                return focused
            }
            sessions.values.firstOrNull { session ->
                session.smackMucManager.isRoomJoined(cleanRoom) ||
                    session.smackMucManager.isRoomInActiveMucs(cleanRoom) ||
                    session.smackRosterManager.contacts.value.any { normalizeBareJid(it.jid) == cleanRoom }
            }?.let { return it }
        }
        return focusedSession()
    }

    private fun resolveExplicitSessionOrNull(accountJid: String? = null, roomJid: String? = null): XmppAccountSession? {
        val cleanExplicit = normalizeBareJid(accountJid)
        if (cleanExplicit.isNotBlank()) {
            return sessions[cleanExplicit]?.takeIf { !it.isReleased }
        }
        return resolveSession(null, roomJid)
    }

    private suspend fun resolveAccountForRoom(roomJid: String, explicitAccountJid: String? = null): String {
        val cleanExplicit = normalizeBareJid(explicitAccountJid)
        if (cleanExplicit.isNotBlank()) return cleanExplicit
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isNotBlank()) {
            activeSelectedRoomPair?.let { (acct, room) ->
                if (room.equals(cleanRoom, ignoreCase = true) && acct.isNotBlank()) {
                    return acct
                }
            }
            val focused = focusedSessionOrNull()
            if (focused != null) {
                if (focused.smackMucManager.isRoomJoined(cleanRoom) ||
                    focused.smackMucManager.isRoomInActiveMucs(cleanRoom) ||
                    database.roomDao().getRoomByJidForAccount(focused.accountJid, cleanRoom) != null ||
                    focused.smackRosterManager.contacts.value.any { normalizeBareJid(it.jid) == cleanRoom }
                ) {
                    return focused.accountJid
                }
            }
            sessions.values.firstOrNull { session ->
                session.smackMucManager.isRoomJoined(cleanRoom) ||
                    session.smackMucManager.isRoomInActiveMucs(cleanRoom) ||
                    session.smackRosterManager.contacts.value.any { normalizeBareJid(it.jid) == cleanRoom }
            }?.let { return it.accountJid }

            database.roomDao().getRoomByJid(cleanRoom)?.accountJid
                ?.let(::normalizeBareJid)
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }
        return normalizeBareJid(_currentAccount.value.jid)
            .ifBlank { sessions.keys.firstOrNull().orEmpty() }
    }

    val smackConnectionManager: XmppConnectionManager get() = focusedSession().smackConnectionManager
    val smackAvatarManager: XmppAvatarManager get() = focusedSession().smackAvatarManager
    val smackMucManager: MultiUserChatManager get() = focusedSession().smackMucManager
    val smackDiscoManager: ServiceDiscoveryManager get() = focusedSession().smackDiscoManager
    val smackRosterManager: RosterManager get() = focusedSession().smackRosterManager
    val smackCallManager: JingleCallManager get() = (activeCallSession() ?: focusedSession()).smackCallManager
    val blockedContactsManager: com.ndregil.inchat.data.network.BlockedContactsManager
        get() = focusedSession().blockedContactsManager

    val smackFileUploadManager = com.ndregil.inchat.data.network.FileTransferManager(context)
    val jabberSearchManager = com.ndregil.inchat.data.network.JabberNetworkSearchManager()
    val backupManager = com.ndregil.inchat.data.local.backup.ChatBackupManager(context, database)
    val themePreferencesManager = com.ndregil.inchat.data.local.ThemePreferencesManager(context)
    val translationService = com.ndregil.inchat.data.network.TranslationService()
    val translationPreferencesManager = com.ndregil.inchat.data.local.TranslationPreferencesManager(context)
    val omemoEncryptionManager = com.ndregil.inchat.data.network.OmemoEncryptionManager(context)
    val pubSubFeedManager = com.ndregil.inchat.data.network.PubSubFeedManager(context)
    val xep0055SearchManager = com.ndregil.inchat.data.network.Xep0055UserSearchManager()

    private val _allAvatarUpdates = MutableSharedFlow<String>(extraBufferCapacity = 512)
    val allAvatarUpdates: SharedFlow<String> = _allAvatarUpdates.asSharedFlow()

    private val _liveIncomingWhispers = MutableSharedFlow<XmppMessage>(extraBufferCapacity = 64)
    val liveIncomingWhispers: SharedFlow<XmppMessage> = _liveIncomingWhispers.asSharedFlow()

    private val _accountConnectionStatuses = MutableStateFlow<Map<String, ConnectionStatus>>(emptyMap())
    val accountConnectionStatuses: StateFlow<Map<String, ConnectionStatus>> = _accountConnectionStatuses.asStateFlow()

    private val _accountConnectionErrors = MutableStateFlow<Map<String, String?>>(emptyMap())
    val accountConnectionErrors: StateFlow<Map<String, String?>> = _accountConnectionErrors.asStateFlow()

    private val _accountConnectionErrorTypes = MutableStateFlow<Map<String, ConnectionErrorType?>>(emptyMap())
    val accountConnectionErrorTypes: StateFlow<Map<String, ConnectionErrorType?>> = _accountConnectionErrorTypes.asStateFlow()

    private val _accountPresences = MutableStateFlow<Map<String, UserPresence>>(emptyMap())
    val accountPresences: StateFlow<Map<String, UserPresence>> = _accountPresences.asStateFlow()

    private val _accountStatusMessages = MutableStateFlow<Map<String, String>>(emptyMap())
    val accountStatusMessages: StateFlow<Map<String, String>> = _accountStatusMessages.asStateFlow()

    private val _autoStatusConfigs = MutableStateFlow<Map<String, com.ndregil.inchat.data.model.AutoStatusConfig>>(emptyMap())
    val autoStatusConfigs: StateFlow<Map<String, com.ndregil.inchat.data.model.AutoStatusConfig>> =
        _autoStatusConfigs.asStateFlow()

    @Volatile
    private var lastUserActivityMs: Long = System.currentTimeMillis()
    private val autoStatusApplied = ConcurrentHashMap<String, UserPresence>()
    private val autoStatusRestorePresence = ConcurrentHashMap<String, UserPresence>()
    private val autoStatusRestoreMessage = ConcurrentHashMap<String, String>()

    private val _blockedJidsByAccount = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val blockedJidsByAccount: StateFlow<Map<String, Set<String>>> = _blockedJidsByAccount.asStateFlow()

    private val _blockedJids = MutableStateFlow<Set<String>>(emptySet())
    val blockedJids: StateFlow<Set<String>> = _blockedJids.asStateFlow()

    private val _pendingDirectMucInvites = MutableStateFlow<List<com.ndregil.inchat.data.model.DirectMucInvite>>(emptyList())
    val pendingDirectMucInvites: StateFlow<List<com.ndregil.inchat.data.model.DirectMucInvite>> =
        _pendingDirectMucInvites.asStateFlow()

    private val _jingleFileTransfers = MutableStateFlow<List<com.ndregil.inchat.data.model.JingleFileTransferItem>>(emptyList())
    val jingleFileTransfers: StateFlow<List<com.ndregil.inchat.data.model.JingleFileTransferItem>> =
        _jingleFileTransfers.asStateFlow()

    private val _typingUsersByRoom = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val typingUsersByRoom: StateFlow<Map<String, List<String>>> = _typingUsersByRoom.asStateFlow()

    private fun buildOwnClientCaps(accountJid: String? = null): com.ndregil.inchat.data.model.ClientCaps {
        val session = resolveSession(accountJid)
        val myCapsVer = try {
            session.smackConnectionManager.getRawConnection()?.let {
                org.jivesoftware.smackx.caps.EntityCapsManager.getInstanceFor(it)?.capsVersionAndHash?.version
            }
        } catch (_: Exception) {
            null
        }
        return ClientRegistryManager.buildOwnInChatCaps(
            jid = session.accountModel.jid.ifBlank { session.accountJid }.ifBlank { currentAccount.value.jid },
            ver = myCapsVer
        )
    }

    private val _xep0055State = MutableStateFlow(com.ndregil.inchat.data.network.Xep0055SearchState())
    val xep0055State: StateFlow<com.ndregil.inchat.data.network.Xep0055SearchState> = _xep0055State.asStateFlow()

    private val _pepFeedPosts = MutableStateFlow<List<com.ndregil.inchat.ui.model.FeedPost>>(emptyList())
    val pepFeedPosts: StateFlow<List<com.ndregil.inchat.ui.model.FeedPost>> = _pepFeedPosts.asStateFlow()

    private val _exploreFeedPosts = MutableStateFlow<List<com.ndregil.inchat.ui.model.FeedPost>>(emptyList())
    val exploreFeedPosts: StateFlow<List<com.ndregil.inchat.ui.model.FeedPost>> = _exploreFeedPosts.asStateFlow()

    private val _isRefreshingFeed = MutableStateFlow(false)
    val isRefreshingFeed: StateFlow<Boolean> = _isRefreshingFeed.asStateFlow()

    private val _isPublishingExplorePost = MutableStateFlow(false)
    val isPublishingExplorePost: StateFlow<Boolean> = _isPublishingExplorePost.asStateFlow()

    private val _exploreFeedStatus = MutableStateFlow<String?>(null)
    val exploreFeedStatus: StateFlow<String?> = _exploreFeedStatus.asStateFlow()

    private val _followedFeedJids = MutableStateFlow<Set<String>>(emptySet())
    val followedFeedJids: StateFlow<Set<String>> = _followedFeedJids.asStateFlow()

    private val _feedInteractions = MutableStateFlow<Map<String, com.ndregil.inchat.data.network.FeedEngagement>>(emptyMap())
    val feedInteractions: StateFlow<Map<String, com.ndregil.inchat.data.network.FeedEngagement>> = _feedInteractions.asStateFlow()

    private val _isSendingFeedComment = MutableStateFlow(false)
    val isSendingFeedComment: StateFlow<Boolean> = _isSendingFeedComment.asStateFlow()

    private val _feedCommentError = MutableStateFlow<String?>(null)
    val feedCommentError: StateFlow<String?> = _feedCommentError.asStateFlow()

    fun clearFeedCommentError() {
        _feedCommentError.value = null
    }

    private val roomGroupChatCache = ConcurrentHashMap<String, Boolean>()
    private val roomConfigGroupChatCache = ConcurrentHashMap<String, Boolean>()
    private val mucDomainDiscoCache = ConcurrentHashMap<String, Boolean>()
    private val mucDomainDiscoInFlight = ConcurrentHashMap.newKeySet<String>()
    private val _sessionAttachMutex = Mutex()
    @Volatile
    private var activeSelectedRoomPair: Pair<String, String>? = null
    @Volatile
    private var showRoomPresenceMessages: Boolean = false
    private val lastPersistedOccupantCounts = ConcurrentHashMap<String, Int>()
    private val lastPersistedOccupantRoles = ConcurrentHashMap<String, Pair<com.ndregil.inchat.data.model.OccupantRole, com.ndregil.inchat.data.model.OccupantAffiliation>>()
    private var currentAppLanguage = "system"

    fun setActiveSelectedRoom(roomJid: String?, accountJid: String? = null) {
        val cleanRoom = roomJid?.trim()?.takeIf { it.isNotBlank() }
        if (cleanRoom == null) {
            if (accountJid.isNullOrBlank()) {
                activeSelectedRoomPair = null
            } else {
                val cleanAcct = normalizeBareJid(accountJid)
                if (activeSelectedRoomPair?.first.equals(cleanAcct, ignoreCase = true)) {
                    activeSelectedRoomPair = null
                }
            }
            return
        }
        val resolvedAcct = normalizeBareJid(accountJid).ifBlank {
            resolveSession(null, cleanRoom).accountJid
        }
        activeSelectedRoomPair = resolvedAcct to cleanRoom
        val session = sessions[resolvedAcct]
        if (session != null && session.omemoReadyForSession) {
            triggerPostOmemoMamSyncIfEligible(session, cleanRoom)
        }
    }

    private fun triggerPostOmemoMamSyncIfEligible(session: XmppAccountSession, roomJid: String) {
        val cleanRoom = roomJid.trim()
        if (cleanRoom.isBlank() ||
            isMucJid(cleanRoom, session.accountJid) ||
            !session.omemoReadyForSession ||
            !session.smackConnectionManager.isConnected() ||
            !session.smackConnectionManager.isAuthenticated()
        ) {
            return
        }
        val sessionKey = cleanRoom.lowercase()
        val attempts = session.postOmemoSyncAttemptsForSession.getOrDefault(sessionKey, 0)
        if (attempts >= 2) {
            Log.d("XmppRepository", "[${session.accountJid}] Post-OMEMO MAM sync reached max attempts (2) for $cleanRoom in this session.")
            return
        }
        if (!session.postOmemoSyncedRoomsForSession.add(sessionKey)) {
            return
        }
        session.postOmemoSyncAttemptsForSession[sessionKey] = attempts + 1
        Log.i("XmppRepository", "[${session.accountJid}] OMEMO ready; triggering post-OMEMO MAM sync for 1-on-1 room $cleanRoom (attempt ${attempts + 1}/2)")
        scope.launch(Dispatchers.IO) {
            try {
                val success = syncMamHistory(cleanRoom, recheckAfterOmemo = true, accountJid = session.accountJid)
                if (!success) {
                    session.postOmemoSyncedRoomsForSession.remove(sessionKey)
                }
            } catch (e: CancellationException) {
                session.postOmemoSyncedRoomsForSession.remove(sessionKey)
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "[${session.accountJid}] Post-OMEMO MAM sync failed for $cleanRoom: ${e.message}")
                session.postOmemoSyncedRoomsForSession.remove(sessionKey)
            }
        }
    }

    val themePreferences: Flow<com.ndregil.inchat.data.model.ThemePreferences> = themePreferencesManager.themePreferences
    suspend fun updateThemePreferences(prefs: com.ndregil.inchat.data.model.ThemePreferences) {
        themePreferencesManager.updateThemePreferences(prefs)
    }

    private fun resolveAppTargetLanguageCode(appLang: String): String {
        val raw = if (appLang.isBlank() || appLang.equals("system", ignoreCase = true)) {
            com.ndregil.inchat.data.network.TranslationLanguages.getDefaultSystemLanguageCode()
        } else {
            appLang.trim()
        }
        return when (raw.lowercase(java.util.Locale.ROOT)) {
            "in" -> "id"
            "iw" -> "he"
            "ji" -> "yi"
            else -> raw
        }
    }

    val translationPreferences: Flow<com.ndregil.inchat.data.model.TranslationPreferences> = combine(
        translationPreferencesManager.translationPreferences,
        themePreferencesManager.themePreferences.map { it.appLanguage }.distinctUntilChanged()
    ) { prefs, appLang ->
        if (prefs.isTargetLanguageExplicit) {
            prefs
        } else {
            prefs.copy(targetLanguageCode = resolveAppTargetLanguageCode(appLang))
        }
    }

    suspend fun updateTranslationPreferences(prefs: com.ndregil.inchat.data.model.TranslationPreferences) {
        translationPreferencesManager.updatePreferences(prefs)
    }

    suspend fun translateMessage(messageId: String, targetLanguage: String = "", accountJid: String? = null): String? {
        val cleanAcct = normalizeBareJid(accountJid)
        val message = if (cleanAcct.isNotBlank()) {
            database.messageDao().getMessageByIdSyncForAccount(cleanAcct, messageId)
        } else {
            database.messageDao().getMessageByIdSync(messageId)
        } ?: return null
        if (message.body.isBlank() ||
            OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(message.messageType, message.body)
        ) return null

        val prefs = translationPreferences.first()
        val appLangCode = resolveAppTargetLanguageCode(themePreferencesManager.themePreferences.first().appLanguage)
        val initialTarget = when {
            !prefs.isTargetLanguageExplicit -> appLangCode
            targetLanguage.isNotBlank() -> targetLanguage.trim()
            else -> prefs.targetLanguageCode.trim().ifBlank { appLangCode }
        }

        val initialResult = translationService.translateTextWithResult(
            text = message.body,
            targetLangCode = initialTarget,
            skipHeuristics = true
        )

        var finalText = initialResult?.text
        var finalTarget = initialTarget

        val sameAsOriginal = finalText == null ||
            finalText.trim().equals(message.body.trim(), ignoreCase = true)
        val detectedSameAsInitialTarget = initialResult?.detectedSourceLang != null &&
            com.ndregil.inchat.data.network.TranslationLanguages.normalizeBaseLangCode(initialResult.detectedSourceLang) ==
            com.ndregil.inchat.data.network.TranslationLanguages.normalizeBaseLangCode(initialTarget)
        val appDiffersFromInitial = com.ndregil.inchat.data.network.TranslationLanguages.normalizeBaseLangCode(appLangCode) !=
            com.ndregil.inchat.data.network.TranslationLanguages.normalizeBaseLangCode(initialTarget)

        if ((sameAsOriginal || detectedSameAsInitialTarget) && appDiffersFromInitial) {
            val fallbackResult = translationService.translateTextWithResult(
                text = message.body,
                targetLangCode = appLangCode,
                skipHeuristics = true
            )
            if (!fallbackResult?.text.isNullOrBlank()) {
                finalText = fallbackResult!!.text
                finalTarget = appLangCode
            }
        }

        if (!finalText.isNullOrBlank()) {
            database.messageDao().updateMessageTranslationForAccount(message.accountJid, messageId, finalText, finalTarget)
            translationAttempted["${message.accountJid}|$messageId"] = finalTarget
        }
        return finalText
    }

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _connectionError = MutableStateFlow<String?>(null)
    val connectionError: StateFlow<String?> = _connectionError.asStateFlow()

    private val _connectionErrorType = MutableStateFlow<ConnectionErrorType?>(null)
    val connectionErrorType: StateFlow<ConnectionErrorType?> = _connectionErrorType.asStateFlow()

    private val _stanzaLogs = MutableStateFlow<List<StanzaLog>>(emptyList())
    val stanzaLogs: StateFlow<List<StanzaLog>> = _stanzaLogs.asStateFlow()

    private val _roomOccupants = MutableStateFlow<Map<String, List<RoomOccupant>>>(emptyMap())
    val roomOccupants: StateFlow<Map<String, List<RoomOccupant>>> = _roomOccupants.asStateFlow()

    private val _currentCall = MutableStateFlow<CallInfo?>(null)
    val currentCall: StateFlow<CallInfo?> = _currentCall.asStateFlow()

    private val _callLocalVideoTrack = MutableStateFlow<org.webrtc.VideoTrack?>(null)
    val callLocalVideoTrack: StateFlow<org.webrtc.VideoTrack?> = _callLocalVideoTrack.asStateFlow()

    private val _callRemoteVideoTrack = MutableStateFlow<org.webrtc.VideoTrack?>(null)
    val callRemoteVideoTrack: StateFlow<org.webrtc.VideoTrack?> = _callRemoteVideoTrack.asStateFlow()

    val callEglBaseContext: org.webrtc.EglBase.Context
        get() = (activeCallSession() ?: focusedSession()).smackCallManager.eglBaseContext

    @OptIn(ExperimentalCoroutinesApi::class)
    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = focusedSessionFlow
        .flatMapLatest { it.smackDiscoManager.discoveredRooms }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val isDiscovering: StateFlow<Boolean> = focusedSessionFlow
        .flatMapLatest { it.smackDiscoManager.isDiscovering }
        .stateIn(scope, SharingStarted.Eagerly, false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val mucServiceDomains: StateFlow<List<String>> = focusedSessionFlow
        .flatMapLatest { it.smackDiscoManager.mucServiceDomains }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val serverDiscoResult: StateFlow<ServerDiscoResult> = focusedSessionFlow
        .flatMapLatest { it.smackDiscoManager.serverDiscoResult }
        .stateIn(scope, SharingStarted.Eagerly, ServerDiscoResult())

    @OptIn(ExperimentalCoroutinesApi::class)
    val isDiscoServerLoading: StateFlow<Boolean> = focusedSessionFlow
        .flatMapLatest { it.smackDiscoManager.isDiscoServerLoading }
        .stateIn(scope, SharingStarted.Eagerly, false)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeServerDiscoResult(accountJid: String?): kotlinx.coroutines.flow.Flow<ServerDiscoResult> {
        val clean = normalizeBareJid(accountJid)
        if (clean.isBlank()) return serverDiscoResult
        return _sessionsRevision.flatMapLatest {
            sessions[clean]?.smackDiscoManager?.serverDiscoResult
                ?: kotlinx.coroutines.flow.flowOf(ServerDiscoResult())
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeIsDiscoServerLoading(accountJid: String?): kotlinx.coroutines.flow.Flow<Boolean> {
        val clean = normalizeBareJid(accountJid)
        if (clean.isBlank()) return isDiscoServerLoading
        return _sessionsRevision.flatMapLatest {
            sessions[clean]?.smackDiscoManager?.isDiscoServerLoading
                ?: kotlinx.coroutines.flow.flowOf(false)
        }
    }

    private val _rosterContacts = MutableStateFlow<List<RosterContact>>(emptyList())
    val rosterContacts: StateFlow<List<RosterContact>> = _rosterContacts.asStateFlow()

    private val _rosterPresenceMap = MutableStateFlow<Map<String, UserPresence>>(emptyMap())
    val rosterPresenceMap: StateFlow<Map<String, UserPresence>> = _rosterPresenceMap.asStateFlow()

    private val _pendingSubscriptionRequests = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    val pendingSubscriptionRequests: StateFlow<Map<String, Set<String>>> = _pendingSubscriptionRequests.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val isRosterLoading: StateFlow<Boolean> = _sessionsRevision
        .flatMapLatest {
            val managers = sessions.values.filter { !it.isReleased }.map { it.smackRosterManager.isLoading }
            if (managers.isEmpty()) {
                kotlinx.coroutines.flow.flowOf(false)
            } else {
                combine(managers) { states -> states.any { it } }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, false)

    private val autoApprovePrefs by lazy {
        context.getSharedPreferences("inchat_roster_prefs", android.content.Context.MODE_PRIVATE)
    }

    private val _autoApproveSubscription = MutableStateFlow(true)
    val autoApproveSubscription: StateFlow<Boolean> = _autoApproveSubscription.asStateFlow()

    fun setAutoApproveSubscription(enabled: Boolean, accountJid: String? = null) {
        val target = normalizeBareJid(accountJid)
        if (target.isNotBlank()) {
            sessions[target]?.smackRosterManager?.setAutoApproveSubscription(enabled)
        } else {
            _autoApproveSubscription.value = enabled
            runCatching {
                autoApprovePrefs.edit().putBoolean("auto_approve_subscription", enabled).apply()
            }
            sessions.values.forEach { it.smackRosterManager.setAutoApproveSubscription(enabled) }
        }
    }

    fun setStanzaLoggingEnabled(enabled: Boolean, accountJid: String? = null) {
        val target = normalizeBareJid(accountJid)
        if (target.isNotBlank()) {
            sessions[target]?.smackConnectionManager?.setStanzaLoggingEnabled(enabled)
        } else {
            sessions.values.forEach { it.smackConnectionManager.setStanzaLoggingEnabled(enabled) }
        }
    }

    private val _userPresence = MutableStateFlow(UserPresence.ONLINE)
    val userPresence: StateFlow<UserPresence> = _userPresence.asStateFlow()

    private val _userStatusMessage = MutableStateFlow("")
    val userStatusMessage: StateFlow<String> = _userStatusMessage.asStateFlow()

    private val _autoJoinEvents = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val autoJoinEvents: SharedFlow<String> = _autoJoinEvents.asSharedFlow()

    private val _isUploadingFile = MutableStateFlow(false)
    val isUploadingFile: StateFlow<Boolean> = _isUploadingFile.asStateFlow()

    val roomDao = database.roomDao()
    val messageDao = database.messageDao()
    val chatMessageDao = database.chatMessageDao()
    val roomConfigDao = database.roomConfigDao()

    private fun currentAccountJid(): String = normalizeBareJid(currentAccount.value.jid)

    private val _savedAccountsSnapshot = MutableStateFlow<List<XmppAccount>>(emptyList())
    val savedAccounts: Flow<List<XmppAccount>> = database.accountDao().getAllAccounts()
        .map { list -> list.map { it.toModel() } }
        .onEach { list ->
            _savedAccountsSnapshot.value = list
            com.ndregil.inchat.data.network.fcm.FcmPushManager.hasMultipleAccounts = list.size > 1
        }

    fun savedAccountsListSnapshot(): List<XmppAccount> = _savedAccountsSnapshot.value

    // Unified Multi-Account Inbox: aggregates all accounts' rooms sorted by lastMessageTime DESC
    val rooms: Flow<List<XmppRoom>> = database.roomDao().getAllRooms().map { entities ->
        entities.map { it.toModel() }
    }

    val jelajahRoom: Flow<XmppRoom?> = combine(
        currentAccount,
        database.roomDao().getAllRooms()
    ) { account, allRooms ->
        val acctJid = normalizeBareJid(account.jid)
        val match = allRooms.firstOrNull {
            it.jid.equals(JELAJAH_MUC_JID, ignoreCase = true) &&
                (acctJid.isBlank() || it.accountJid.equals(acctJid, ignoreCase = true))
        } ?: allRooms.firstOrNull { it.jid.equals(JELAJAH_MUC_JID, ignoreCase = true) }
        match?.toModel()
    }

    val roomConfigs: Flow<List<RoomConfigEntity>> = database.roomConfigDao().getAllRoomConfigs()
        .map { list -> list.map { it.withDecryptedPassword() } }

    private val firestoreDbOrNull: FirebaseFirestore? by lazy {
        try {
            val dbId = AppRes.str(context, "firestore_database_id")
            if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
        } catch (t: Throwable) {
            Log.w("XmppRepository", "Firestore unavailable during init: ${t.message}")
            try {
                FirebaseFirestore.getInstance()
            } catch (fallbackErr: Throwable) {
                Log.w("XmppRepository", "Default Firestore instance unavailable: ${fallbackErr.message}")
                null
            }
        }
    }

    private fun getFirestoreOrNull(): FirebaseFirestore? = firestoreDbOrNull

    private val _firestoreJelajahPosts = MutableStateFlow<List<com.ndregil.inchat.ui.model.FeedPost>>(emptyList())
    val firestoreJelajahPosts: StateFlow<List<com.ndregil.inchat.ui.model.FeedPost>> = _firestoreJelajahPosts.asStateFlow()

    private val _googleAdminState = MutableStateFlow(GoogleAdminState())
    val googleAdminState: StateFlow<GoogleAdminState> = _googleAdminState.asStateFlow()

    private val _jelajahReports = MutableStateFlow<List<JelajahReport>>(emptyList())
    val jelajahReports: StateFlow<List<JelajahReport>> = _jelajahReports.asStateFlow()

    private val _jelajahBannedUsers = MutableStateFlow<List<JelajahBannedUser>>(emptyList())
    val jelajahBannedUsers: StateFlow<List<JelajahBannedUser>> = _jelajahBannedUsers.asStateFlow()

    private val _jelajahAdmins = MutableStateFlow<List<JelajahAdminEntry>>(emptyList())
    val jelajahAdmins: StateFlow<List<JelajahAdminEntry>> = _jelajahAdmins.asStateFlow()

    private val _currentUserJelajahBan = MutableStateFlow<JelajahBannedUser?>(null)
    val currentUserJelajahBan: StateFlow<JelajahBannedUser?> = _currentUserJelajahBan.asStateFlow()

    private var jelajahReportsListener: ListenerRegistration? = null
    private var jelajahBannedListListener: ListenerRegistration? = null
    private var jelajahAdminsListener: ListenerRegistration? = null
    private var currentUserBanListener: ListenerRegistration? = null
    @Volatile
    private var isVerifyingGoogleAdminSignIn = false
    private val firebaseAuthListener = FirebaseAuth.AuthStateListener { auth ->
        if (!isVerifyingGoogleAdminSignIn) {
            updateGoogleAdminState(auth.currentUser)
        }
    }

    val connectionService = XmppConnectionService(context, this, scope)

    private fun refreshAggregateConnectionStates() {
        val statusMap = LinkedHashMap<String, ConnectionStatus>()
        val errorMap = LinkedHashMap<String, String?>()
        val errorTypeMap = LinkedHashMap<String, ConnectionErrorType?>()
        val presenceMap = LinkedHashMap<String, UserPresence>()
        val statusMsgMap = LinkedHashMap<String, String>()
        sessions.entries.toList().forEach { (jid, session) ->
            statusMap[jid] = session.smackConnectionManager.connectionStatus.value
            errorMap[jid] = session.smackConnectionManager.lastError.value
            errorTypeMap[jid] = session.smackConnectionManager.lastErrorType.value
            presenceMap[jid] = session.userPresence.value
            statusMsgMap[jid] = session.userStatusMessage.value
        }
        _accountConnectionStatuses.value = statusMap
        _accountConnectionErrors.value = errorMap
        _accountConnectionErrorTypes.value = errorTypeMap
        _accountPresences.value = presenceMap
        _accountStatusMessages.value = statusMsgMap

        val focused = focusedSessionOrNull()
        val anyConnected = statusMap.values.any { it == ConnectionStatus.CONNECTED }
        val focusedStatus = focused?.smackConnectionManager?.connectionStatus?.value
        _connectionStatus.value = when {
            anyConnected -> ConnectionStatus.CONNECTED
            focusedStatus != null -> focusedStatus
            statusMap.values.any { it == ConnectionStatus.AUTHENTICATING } -> ConnectionStatus.AUTHENTICATING
            statusMap.values.any { it == ConnectionStatus.CONNECTING } -> ConnectionStatus.CONNECTING
            statusMap.values.any { it == ConnectionStatus.ERROR } -> ConnectionStatus.ERROR
            else -> ConnectionStatus.DISCONNECTED
        }

        val errSession = focused ?: sessions.values.firstOrNull { !it.smackConnectionManager.lastError.value.isNullOrBlank() }
        _connectionError.value = errSession?.smackConnectionManager?.lastError?.value
        _connectionErrorType.value = errSession?.smackConnectionManager?.lastErrorType?.value

        focused?.let {
            _userPresence.value = it.userPresence.value
            _userStatusMessage.value = it.userStatusMessage.value
        }
    }

    private fun refreshAggregateRosters() {
        val mergedContacts = mutableListOf<RosterContact>()
        val seenKeys = HashSet<String>()
        val mergedPresence = LinkedHashMap<String, UserPresence>()
        val focusedJid = normalizeBareJid(_currentAccount.value.jid)

        val orderedSessions = sessions.values.sortedByDescending { it.accountJid.equals(focusedJid, ignoreCase = true) }
        for (session in orderedSessions) {
            val acct = session.accountJid
            session.smackRosterManager.contacts.value.forEach { contact ->
                val bare = normalizeBareJid(contact.jid)
                val composite = "$acct|$bare"
                if (seenKeys.add(composite)) {
                    mergedContacts.add(contact.copy(accountJid = acct))
                }
            }
            session.smackRosterManager.presenceMap.value.forEach { (jid, pres) ->
                val bare = normalizeBareJid(jid)
                mergedPresence["$acct|$bare"] = pres
                if (!mergedPresence.containsKey(bare) || acct.equals(focusedJid, ignoreCase = true)) {
                    mergedPresence[bare] = pres
                }
            }
        }
        _rosterContacts.value = mergedContacts.sortedBy { it.displayName.lowercase() }
        _rosterPresenceMap.value = mergedPresence
    }

    private fun refreshAggregatePendingSubscriptions() {
        val merged = LinkedHashMap<String, Set<String>>()
        sessions.values.forEach { session ->
            val pending = session.smackRosterManager.pendingSubscriptionRequests.value
            if (pending.isNotEmpty()) {
                merged[session.accountJid] = pending
            }
        }
        _pendingSubscriptionRequests.value = merged
    }

    private fun refreshAggregateOccupants() {
        val merged = LinkedHashMap<String, List<RoomOccupant>>()
        val focusedJid = normalizeBareJid(_currentAccount.value.jid)
        val orderedSessions = sessions.values.sortedByDescending { it.accountJid.equals(focusedJid, ignoreCase = true) }
        for (session in orderedSessions) {
            val acct = session.accountJid
            session.smackMucManager.roomOccupants.value.forEach { (roomJid, occupants) ->
                val cleanRoom = normalizeBareJid(roomJid)
                merged["$acct|$cleanRoom"] = occupants
                if (!merged.containsKey(cleanRoom) || acct.equals(focusedJid, ignoreCase = true)) {
                    merged[cleanRoom] = occupants
                }
            }
        }
        _roomOccupants.value = merged
    }

    private fun refreshAggregateStanzaLogs() {
        val allLogs = mutableListOf<StanzaLog>()
        sessions.values.forEach { session ->
            val acct = session.accountJid
            session.smackConnectionManager.stanzaLogs.value.forEach { log ->
                allLogs.add(log.copy(accountJid = acct))
            }
        }
        _stanzaLogs.value = allLogs.takeLast(300)
    }

    private fun refreshAggregateCalls() {
        val activeSession = activeCallSession() ?: focusedSessionOrNull()
        _currentCall.value = activeSession?.smackCallManager?.currentCall?.value
        _callLocalVideoTrack.value = activeSession?.smackCallManager?.localVideoTrack?.value
        _callRemoteVideoTrack.value = activeSession?.smackCallManager?.remoteVideoTrack?.value
    }

    private fun refreshAggregateBlockedJids() {
        val byAcct = LinkedHashMap<String, Set<String>>()
        sessions.entries.toList().forEach { (jid, session) ->
            byAcct[jid] = session.blockedContactsManager.blockedJids.value
        }
        _blockedJidsByAccount.value = byAcct
        val focused = focusedSessionOrNull()
        _blockedJids.value = focused?.blockedContactsManager?.blockedJids?.value
            ?: byAcct.values.flatten().toSet()
    }

    private fun refreshAggregateDirectInvites() {
        _pendingDirectMucInvites.value = sessions.values
            .flatMap { it.directInviteManager.pendingInvites.value }
            .sortedByDescending { it.timestamp }
    }

    private fun refreshAggregateFileTransfers() {
        _jingleFileTransfers.value = sessions.values
            .flatMap { it.jingleFileTransferManager.transfers.value }
            .sortedByDescending { it.createdAt }
    }

    private fun refreshAggregateTypingUsers() {
        val merged = LinkedHashMap<String, List<String>>()
        val focusedJid = focusedSessionOrNull()?.accountJid.orEmpty()
        sessions.values.forEach { session ->
            val acct = session.accountJid
            session.chatStateManager.typingUsersByRoom.value.forEach { (roomJid, typers) ->
                val cleanRoom = normalizeBareJid(roomJid)
                merged["$acct|$cleanRoom"] = typers
                if (!merged.containsKey(cleanRoom) || acct.equals(focusedJid, ignoreCase = true)) {
                    merged[cleanRoom] = typers
                }
            }
        }
        _typingUsersByRoom.value = merged
    }

    private fun getOrCreateSession(accountJid: String, accountModel: XmppAccount? = null): XmppAccountSession {
        val key = normalizeBareJid(accountJid)
        if (key.isBlank()) return fallbackSession
        val session = synchronized(sessions) {
            sessions[key] ?: XmppAccountSession(
                accountJid = key,
                context = context,
                database = database,
                scope = scope,
                initialAccount = accountModel ?: XmppAccount(jid = key)
            ).also {
                sessions[key] = it
                _sessionsRevision.value += 1
            }
        }
        session.isReleased = false
        if (accountModel != null && accountModel.jid.isNotBlank()) {
            session.accountModel = accountModel
        }
        session.smackRosterManager.setAutoApproveSubscription(_autoApproveSubscription.value)
        attachSessionIfNeeded(session)
        return session
    }

    private fun attachSessionIfNeeded(session: XmppAccountSession) {
        synchronized(session) {
            if (session.isAttached) return
            session.isAttached = true
        }
        val acctKey = session.accountJid
        session.smackCallManager.canAcceptIncomingCallChecker = { incomingCallId ->
            sessions.values.none { other ->
                other !== session &&
                    !other.isReleased &&
                    other.smackCallManager.currentCall.value?.let { c ->
                        c.callId != incomingCallId && c.state != com.ndregil.inchat.data.model.CallState.ENDED
                    } == true
            }
        }
        session.smackCallManager.onBeforeStartNewCall = {
            sessions.values.forEach { other ->
                if (other.smackCallManager.currentCall.value?.state == com.ndregil.inchat.data.model.CallState.ENDED) {
                    other.smackCallManager.clearEndedCallImmediately()
                }
            }
        }
        session.smackAvatarManager.mucDomainResolver = { bare ->
            val clean = normalizeBareJid(bare)
            if (clean.isBlank() || clean == acctKey || sessions.containsKey(clean)) {
                false
            } else {
                roomGroupChatCache[compositeRoomKey(acctKey, clean)] == true ||
                    session.smackMucManager.isRoomInActiveMucs(clean)
            }
        }
        session.chatStateManager.isMucRoomChecker = { bare ->
            val clean = normalizeBareJid(bare)
            clean.isNotBlank() &&
                (roomGroupChatCache[compositeRoomKey(acctKey, clean)] == true ||
                    session.smackMucManager.isRoomInActiveMucs(clean) ||
                    session.smackMucManager.isRoomJoined(clean))
        }
        session.jingleFileTransferManager.onIncomingFileCompleted = { completedItem ->
            scope.launch(Dispatchers.IO) {
                val peerBare = normalizeBareJid(completedItem.peerJid)
                val senderNick = resolveDirectContactName(peerBare, null, acctKey)
                val isImage = completedItem.mimeType.startsWith("image/", ignoreCase = true)
                val msg = XmppMessage(
                    id = "jingle_${completedItem.sid}",
                    roomJid = peerBare,
                    senderJid = peerBare,
                    senderNickname = senderNick,
                    avatarKey = peerBare,
                    body = if (isImage) "📷 ${completedItem.fileName}" else "📎 ${completedItem.fileName}",
                    timestamp = System.currentTimeMillis(),
                    isMine = false,
                    messageType = MessageType.FILE,
                    status = DeliveryStatus.DELIVERED,
                    fileUrl = completedItem.localFileUri,
                    fileMimeType = completedItem.mimeType,
                    fileName = completedItem.fileName,
                    fileSize = completedItem.fileSize,
                    accountJid = acctKey
                )
                processIncomingMessage(msg, acctKey)
            }
        }
        session.smackConnectionManager.onOwnAvatarHashUpdated = {
            scope.launch(Dispatchers.IO) {
                try {
                    session.smackMucManager.updatePresenceInRooms(
                        session.userPresence.value,
                        session.userStatusMessage.value
                    )
                } catch (_: Exception) {}
            }
        }
        session.smackConnectionManager.onBeforeConnectPrepared = { conn ->
            omemoEncryptionManager.prepareForConnection(conn, acctKey)
            session.smackCallManager.attachToConnection(conn)
        }
        session.smackConnectionManager.onSessionStarted = { _ ->
            Log.i("XmppRepository", "[$acctKey] Session started (resumed=false, trigger=smack_session_start): resetting MUC session, roster presence, and group join status.")
            session.csiManager.reset()
            session.smackRosterManager.clearPresenceMap()
            session.smackMucManager.resetMucSession()
            scope.launch(Dispatchers.IO) {
                try {
                    database.roomDao().resetGroupJoinedForAccount(acctKey)
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acctKey] Failed resetting group joined on session start: ${e.message}")
                }
            }
        }
        session.smackConnectionManager.onSessionReset = {
            Log.i("XmppRepository", "[$acctKey] Connection torn down: resetting MUC session, roster presence, and group join status.")
            session.resetSessionTracking()
            setActiveSelectedRoom(null, acctKey)
            session.smackRosterManager.clearPresenceMap()
            session.smackMucManager.resetMucSession()
            scope.launch(Dispatchers.IO) {
                try {
                    database.roomDao().resetGroupJoinedForAccount(acctKey)
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acctKey] Failed resetting group joined on session reset: ${e.message}")
                }
            }
        }
        session.smackConnectionManager.onConnectionLostOrClosed = {
            val resumable = session.smackConnectionManager.isStreamResumptionPossible()
            val errType = session.smackConnectionManager.lastErrorType.value
            val errMsg = session.smackConnectionManager.lastError.value
            Log.i(
                "XmppRepository",
                "[$acctKey] Connection lost/closed (resumable=$resumable, errorType=$errType, reason=$errMsg)."
            )
            if (!resumable) {
                session.omemoReadyForSession = false
                session.postOmemoSyncedRoomsForSession.clear()
                session.postOmemoSyncAttemptsForSession.clear()
                session.smackRosterManager.clearPresenceMap()
                session.smackMucManager.clearAllOccupantsAndCache()
                scope.launch(Dispatchers.IO) {
                    try {
                        database.roomDao().resetGroupJoinedForAccount(acctKey)
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acctKey] Failed resetting group joined on connection lost: ${e.message}")
                    }
                }
            } else {
                Log.d("XmppRepository", "[$acctKey] Preserving MUC/roster state on connection loss: SM resumption possible.")
            }
        }
        session.smackConnectionManager.onReconnectFallbackNeeded = { reason ->
            if (!session.isReleased && !session.waitingForNetwork && hasNetworkConnection()) {
                val errType = session.smackConnectionManager.lastErrorType.value
                if (!session.smackConnectionManager.isAutoReconnecting &&
                    errType != ConnectionErrorType.AUTH_FAILED &&
                    errType != ConnectionErrorType.TLS_CERTIFICATE &&
                    errType != ConnectionErrorType.TLS_REQUIRED &&
                    errType != ConnectionErrorType.CONFLICT
                ) {
                    Log.w("XmppRepository", "[$acctKey] Triggering immediate fallback reconnect (trigger=$reason).")
                    checkAndReconnectIfNeeded(targetAccountJid = acctKey, trigger = reason)
                }
            }
        }
        session.smackConnectionManager.onCarbonMessageReceived = { direction, carbonMessage, _ ->
            handleIncomingCarbonMessage(session, direction, carbonMessage)
        }
        session.smackConnectionManager.onReconnectedAuthenticated = { conn, resumed ->
            scope.launch(Dispatchers.IO) {
                try {
                    Log.i("XmppRepository", "[$acctKey] onReconnectedAuthenticated (resumed=$resumed, trigger=Smack): running post-auth setup.")
                    session.smackAvatarManager.prepareOwnAvatarBeforePresence(conn)
                    try {
                        session.smackConnectionManager.updatePresence(
                            session.userPresence.value,
                            session.userStatusMessage.value
                        )
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acctKey] Reconnect presence warning: ${e.message}")
                    }

                    session.smackAvatarManager.onConnectionReady(conn)
                    session.chatStateManager.attachToConnection(conn)
                    session.directInviteManager.attachToConnection(conn)
                    session.jingleFileTransferManager.attachToConnection(conn)
                    session.smackCallManager.attachToConnection(conn)
                    setupReceiptListener(session, conn)
                    setupIncomingStanzaListener(session)
                    session.csiManager.onSessionAuthenticated(
                        conn = conn,
                        desiredActive = resolveDesiredCsiActive(session),
                        resumed = resumed
                    )

                    session.postConnectJoinJob?.cancel()
                    if (!resumed) {
                        Log.i("XmppRepository", "[$acctKey] Fresh reconnect (resumed=false): reloading roster and auto-joining rooms.")
                        session.smackRosterManager.loadContacts(forceReload = true)
                        scope.launch(Dispatchers.IO) {
                            if (!session.isReleased && session.smackConnectionManager.isAuthenticated()) {
                                runCatching { flushPendingBookmarkOps(session) }
                            }
                        }
                        session.postConnectJoinJob = scope.launch(Dispatchers.IO) {
                            kotlinx.coroutines.delay(2_000L + kotlin.random.Random.nextLong(200L, 800L))
                            if (session.isReleased || !session.smackConnectionManager.isAuthenticated()) return@launch
                            runCatching { syncServerBookmarks(acctKey) }
                                .onFailure { Log.w("XmppRepository", "[$acctKey] Reconnect bookmark sync warning: ${it.message}") }
                            if (session.isReleased || !session.smackConnectionManager.isAuthenticated()) return@launch
                            autoJoinConfiguredRooms(acctKey)
                            refreshAllRoomOccupantCounts(acctKey)
                            kotlinx.coroutines.delay(10_000L)
                            if (session.isReleased || !session.smackConnectionManager.isAuthenticated()) return@launch
                            verifyRoomMemberships(reason = "post_autojoin_10s", accountJid = acctKey)
                        }
                    } else {
                        Log.i("XmppRepository", "[$acctKey] Stream resumed (resumed=true): preserving MUC/roster state, skipping room rejoin.")
                        scope.launch(Dispatchers.IO) {
                            if (!session.isReleased && session.smackConnectionManager.isAuthenticated()) {
                                runCatching { flushPendingBookmarkOps(session) }
                            }
                        }
                        refreshAllRoomOccupantCounts(acctKey)
                    }

                    if (!resumed || !session.omemoReadyForSession) {
                        scope.launch(Dispatchers.IO) {
                            try {
                                omemoEncryptionManager.onConnectionReady(conn, acctKey)
                            } catch (e: Exception) {
                                Log.w("XmppRepository", "[$acctKey] OMEMO reconnect async init warning: ${e.message}")
                            }
                        }
                    }
                    if (!resumed) {
                        scope.launch(Dispatchers.IO) {
                            syncPushRegistrationIfConnected(forceUpdate = false, accountJid = acctKey)
                        }
                    }
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acctKey] Reconnect post-auth setup warning: ${e.message}")
                }
            }
        }

        scope.launch {
            session.smackConnectionManager.connectionStatus.collect { status ->
                refreshAggregateConnectionStates()
                if (status == ConnectionStatus.CONNECTED && !session.isReleased) {
                    session.fallbackReconnectJob?.cancel()
                    session.fallbackReconnectJob = null
                    session.conflictRecoveryJob?.cancel()
                    session.conflictRecoveryJob = null
                    session.conflictRecoveryInProgress = false
                    Log.i(
                        "XmppRepository",
                        "[$acctKey] Connected (resumed=${session.smackConnectionManager.lastAuthResumed}): attaching stanza listener & syncing blocking list."
                    )
                    setupIncomingStanzaListener(session)
                    session.smackConnectionManager.getRawConnection()?.let { conn ->
                        scope.launch(Dispatchers.IO) {
                            if (!session.isReleased) {
                                session.csiManager.syncIfNeeded(conn, resolveDesiredCsiActive(session))
                            }
                        }
                    }
                    session.blockedContactsManager.syncWithServer(session.smackConnectionManager.getRawConnection())

                    if (session.consecutiveConflictCount > 0) {
                        scope.launch(Dispatchers.IO) {
                            kotlinx.coroutines.delay(15_000L)
                            if (!session.isReleased &&
                                session.smackConnectionManager.connectionStatus.value == ConnectionStatus.CONNECTED
                            ) {
                                session.consecutiveConflictCount = 0
                                Log.i("XmppRepository", "[$acctKey] Connection stable for 15s; reset consecutive conflict counter.")
                            }
                        }
                    }
                } else if ((status == ConnectionStatus.ERROR || status == ConnectionStatus.DISCONNECTED) && !session.isReleased) {
                    val currentError = session.smackConnectionManager.lastErrorType.value
                    val currentReason = session.smackConnectionManager.lastError.value
                    if (currentError == ConnectionErrorType.CONFLICT) {
                        scheduleConflictRecoveryIfNeeded(session)
                    } else if (currentError != ConnectionErrorType.AUTH_FAILED &&
                        currentError != ConnectionErrorType.TLS_CERTIFICATE &&
                        currentError != ConnectionErrorType.TLS_REQUIRED
                    ) {
                        val smackActive = session.smackConnectionManager.isAutoReconnecting
                        Log.i(
                            "XmppRepository",
                            "[$acctKey] Disconnected (status=$status, errorType=$currentError, smackAutoReconnect=$smackActive, reason=$currentReason); arming ${FALLBACK_RECONNECT_DELAY_MS}ms fallback."
                        )
                        session.fallbackReconnectJob?.cancel()
                        session.fallbackReconnectJob = scope.launch(Dispatchers.IO) {
                            kotlinx.coroutines.delay(FALLBACK_RECONNECT_DELAY_MS)
                            if (session.isReleased) return@launch
                            val latestStatus = session.smackConnectionManager.connectionStatus.value
                            val latestError = session.smackConnectionManager.lastErrorType.value
                            if (latestStatus != ConnectionStatus.ERROR && latestStatus != ConnectionStatus.DISCONNECTED) {
                                return@launch
                            }
                            if (latestError == ConnectionErrorType.AUTH_FAILED ||
                                latestError == ConnectionErrorType.TLS_CERTIFICATE ||
                                latestError == ConnectionErrorType.TLS_REQUIRED ||
                                latestError == ConnectionErrorType.CONFLICT
                            ) {
                                return@launch
                            }
                            if (session.smackConnectionManager.isAutoReconnecting) {
                                Log.d(
                                    "XmppRepository",
                                    "[$acctKey] Skipping fallback reconnect after ${FALLBACK_RECONNECT_DELAY_MS}ms: Smack ReconnectionManager is active."
                                )
                                return@launch
                            }
                            if (session.waitingForNetwork || !hasNetworkConnection()) {
                                Log.d("XmppRepository", "[$acctKey] Deferring fallback reconnect: network unavailable.")
                                return@launch
                            }
                            Log.w(
                                "XmppRepository",
                                "[$acctKey] Triggering fallback reconnect after ${FALLBACK_RECONNECT_DELAY_MS}ms (status=$latestStatus, errorType=$latestError, trigger=fallback repository)."
                            )
                            performReconnectCheckIfNeeded(
                                ignoreCooldown = false,
                                targetAccountJid = acctKey,
                                trigger = "fallback repository"
                            )
                        }
                    }
                }
            }
        }
        scope.launch {
            session.smackConnectionManager.lastError.collect { refreshAggregateConnectionStates() }
        }
        scope.launch {
            session.smackConnectionManager.lastErrorType.collect { refreshAggregateConnectionStates() }
        }
        scope.launch {
            session.smackConnectionManager.stanzaLogs.collect { refreshAggregateStanzaLogs() }
        }
        scope.launch {
            session.userPresence.collect { refreshAggregateConnectionStates() }
        }
        scope.launch {
            session.userStatusMessage.collect { refreshAggregateConnectionStates() }
        }
        scope.launch {
            session.smackAvatarManager.avatarUpdates.collect { key ->
                _allAvatarUpdates.emit(key)
            }
        }
        scope.launch {
            session.blockedContactsManager.blockedJids.collect { refreshAggregateBlockedJids() }
        }
        scope.launch {
            session.smackCallManager.currentCall.collect { refreshAggregateCalls() }
        }
        scope.launch {
            session.smackCallManager.localVideoTrack.collect { refreshAggregateCalls() }
        }
        scope.launch {
            session.smackCallManager.remoteVideoTrack.collect { refreshAggregateCalls() }
        }
        scope.launch {
            try {
                session.smackMucManager.incomingMessages.collect { msg ->
                    processIncomingMessage(msg.copy(accountJid = acctKey), acctKey)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("XmppRepository", "[$acctKey] Error collecting incoming MUC messages: ${e.message}", e)
            }
        }
        scope.launch {
            try {
                session.smackMucManager.correctionUpdates.collect { corr ->
                    applyIncomingMessageCorrection(
                        session = session,
                        roomJid = corr.roomJid,
                        senderJid = corr.senderJid,
                        senderNickname = corr.senderNickname,
                        isMineSender = corr.senderNickname.equals(
                            session.smackMucManager.getRoomNickname(corr.roomJid).orEmpty(),
                            ignoreCase = true
                        ),
                        originalId = corr.originalId,
                        newBody = corr.newBody,
                        correctionTimestamp = corr.correctionTimestamp
                    )
                }
            } catch (_: Exception) {}
        }
        scope.launch {
            session.directInviteManager.pendingInvites.collect { refreshAggregateDirectInvites() }
        }
        scope.launch {
            session.jingleFileTransferManager.transfers.collect { refreshAggregateFileTransfers() }
        }
        scope.launch {
            session.chatStateManager.typingUsersByRoom.collect { refreshAggregateTypingUsers() }
        }
        scope.launch(Dispatchers.IO) {
            session.smackCallManager.currentCall
                .map { it != null && it.state != CallState.ENDED }
                .distinctUntilChanged()
                .drop(1)
                .collect { hasActiveCall ->
                    if (!session.isReleased) {
                        session.csiManager.syncState(
                            Xep0352CsiManager.resolveDesiredActive(
                                isAppInForeground = FcmPushManager.isAppInForeground,
                                hasActiveCall = hasActiveCall
                            )
                        )
                    }
                }
        }
        scope.launch {
            try {
                session.smackMucManager.topicUpdates.collect { (roomJid, newTopic) ->
                    database.roomDao().updateTopicForAccount(acctKey, roomJid, newTopic)
                    database.roomConfigDao().updateSubjectForAccount(acctKey, roomJid, newTopic)
                }
            } catch (_: Exception) {}
        }
        scope.launch {
            try {
                session.smackMucManager.selfNicknameUpdates.collect { (roomJid, newNick) ->
                    val cleanRoom = normalizeBareJid(roomJid)
                    val clean = newNick.trim()
                    if (cleanRoom.isNotBlank() && clean.isNotBlank()) {
                        database.roomDao().updateNicknameForAccount(acctKey, cleanRoom, clean)
                    }
                }
            } catch (_: Exception) {}
        }
        @OptIn(FlowPreview::class)
        scope.launch {
            try {
                session.smackMucManager.roomOccupants.collect { occupantsMap ->
                    refreshAggregateOccupants()
                    val seenRooms = mutableSetOf<String>()
                    occupantsMap.forEach { (roomJid, occupants) ->
                        val normRoom = normalizeBareJid(roomJid)
                        if (!seenRooms.add(normRoom)) return@forEach
                        val cacheKey = "$acctKey|$normRoom"
                        if (occupants.isNotEmpty()) {
                            val prevCount = lastPersistedOccupantCounts[cacheKey]
                            if (prevCount != occupants.size) {
                                lastPersistedOccupantCounts[cacheKey] = occupants.size
                                database.roomDao().updateOccupantCountForAccount(acctKey, normRoom, occupants.size)
                            }
                        }
                        val me = occupants.find { it.isMe }
                        if (me != null) {
                            val rolePair = Pair(me.role, me.affiliation)
                            if (lastPersistedOccupantRoles[cacheKey] != rolePair) {
                                lastPersistedOccupantRoles[cacheKey] = rolePair
                                database.roomDao().updateOccupantRoleAndAffiliationForAccount(acctKey, normRoom, me.role, me.affiliation)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acctKey] Error syncing occupant role/affiliation: ${e.message}")
            }
        }
        scope.launch {
            session.smackRosterManager.contacts.collect { refreshAggregateRosters() }
        }
        scope.launch {
            session.smackRosterManager.presenceMap.collect { refreshAggregateRosters() }
        }
        scope.launch {
            session.smackRosterManager.pendingSubscriptionRequests.collect { refreshAggregatePendingSubscriptions() }
        }
        @OptIn(FlowPreview::class)
        scope.launch {
            try {
                session.smackRosterManager.contacts
                    .debounce(1500L)
                    .distinctUntilChanged { oldList, newList ->
                        if (oldList.size != newList.size) return@distinctUntilChanged false
                        for (i in oldList.indices) {
                            val a = oldList[i]
                            val b = newList[i]
                            if (a.jid != b.jid ||
                                a.name != b.name ||
                                a.nickname != b.nickname ||
                                a.groups != b.groups ||
                                a.subscriptionType != b.subscriptionType ||
                                a.isPendingApproval != b.isPendingApproval ||
                                a.clientCaps != b.clientCaps
                            ) {
                                return@distinctUntilChanged false
                            }
                        }
                        true
                    }
                    .collect { contactsList ->
                        if (contactsList.isNotEmpty()) {
                            val entities = contactsList.map {
                                ContactEntity.fromModel(
                                    it.copy(presence = UserPresence.OFFLINE, statusMessage = ""),
                                    accountJid = acctKey
                                )
                            }
                            database.contactDao().insertOrUpdateContacts(entities)
                            if (session.smackRosterManager.isLoaded.value && session.smackConnectionManager.isAuthenticated()) {
                                val activeJids = contactsList.map { normalizeBareJid(it.jid) }.filter { it.isNotBlank() }.distinct()
                                if (activeJids.isNotEmpty()) {
                                    database.contactDao().deleteContactsNotInForAccount(acctKey, activeJids)
                                }
                            }
                            val contactByBareJid = contactsList.associateBy { normalizeBareJid(it.jid) }
                            database.roomDao().getAllRoomsListForAccount(acctKey)
                                .filter { !it.isGroupChat }
                                .forEach { directRoom ->
                                    val bare = normalizeBareJid(directRoom.jid)
                                    val contact = contactByBareJid[bare]
                                    val resolvedName = contact?.displayName?.takeIf { it.isNotBlank() }
                                    if (resolvedName != null && directRoom.name != resolvedName) {
                                        database.roomDao().updateRoomNameForAccount(acctKey, directRoom.jid, resolvedName)
                                    }
                                }
                        } else if (session.smackRosterManager.isLoaded.value && session.smackConnectionManager.isAuthenticated()) {
                            database.contactDao().clearContactsForAccount(acctKey)
                        }
                    }
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acctKey] Error syncing contacts to database: ${e.message}")
            }
        }
        refreshAggregateConnectionStates()
        refreshAggregateBlockedJids()
    }

    @OptIn(FlowPreview::class)
    private fun startCapsRevisionObserver() {
        scope.launch(Dispatchers.IO) {
            ClientRegistryManager.capsRevision
                .drop(1)
                .debounce(150L)
                .collect {
                    var contactsUpdated = false
                    sessions.values.toList().forEach { session ->
                        if (session.smackRosterManager.refreshClientCapsFromCache()) {
                            contactsUpdated = true
                        }
                        session.smackMucManager.refreshAllActiveRoomOccupantsFromCache()
                    }
                    if (contactsUpdated) {
                        refreshAggregateRosters()
                    }
                    refreshAggregateOccupants()
                }
        }
    }

    init {
        initFirestoreJelajahListener()
        initGoogleAdminAuthObserver()
        initCurrentUserBanObserver()
        ClientRegistryManager.attachCapabilityDao(database.clientCapabilityDao(), scope)
        startCapsRevisionObserver()
        runCatching {
            _autoApproveSubscription.value = autoApprovePrefs.getBoolean("auto_approve_subscription", true)
        }
        loadAutoStatusConfigs()
        startAutoStatusMonitor()

        scope.launch(Dispatchers.IO) {
            FcmPushManager.ensureInitialized(context)
            combine(
                FcmPushManager.isPushEnabled,
                FcmPushManager.pushServiceJid,
                FcmPushManager.fcmToken
            ) { enabled, serviceJid, token ->
                Triple(enabled, serviceJid, token)
            }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    syncPushRegistrationIfConnected(forceUpdate = false)
                }
        }

        scope.launch(Dispatchers.IO) {
            FcmPushManager.appInForegroundFlow
                .drop(1)
                .collect { isForeground ->
                    val activeSessions = sessions.values.toList()
                    for (s in activeSessions) {
                        if (!s.isReleased) {
                            s.csiManager.syncState(resolveDesiredCsiActive(s, isForeground))
                        }
                    }
                }
        }

        omemoEncryptionManager.onDecryptedMessageReceived = { xmppMsg, _ ->
            scope.launch(Dispatchers.IO) {
                val acctJid = normalizeBareJid(xmppMsg.accountJid.ifBlank { _currentAccount.value.jid })
                val session = getOrCreateSession(acctJid)
                val bareRoom = omemoEncryptionManager.toBareJid(xmppMsg.roomJid)
                val contactMatch = findContactByBareJid(bareRoom, acctJid)
                val resolvedNick = if (xmppMsg.isMine) {
                    session.accountModel.nickname.ifBlank { session.accountModel.username }
                } else {
                    resolveDirectContactName(bareRoom, xmppMsg.senderNickname, acctJid)
                }
                val resolvedCaps = if (xmppMsg.isMine) {
                    buildOwnClientCaps(acctJid)
                } else {
                    contactMatch?.clientCaps?.takeIf { it.hasClientInfo() }
                        ?: ClientRegistryManager.getCachedCaps(xmppMsg.senderJid)
                        ?: ClientRegistryManager.getCachedCaps(bareRoom)
                        ?: xmppMsg.senderClientCaps
                }
                processIncomingMessage(
                    xmppMsg.copy(
                        senderNickname = resolvedNick,
                        senderClientCaps = resolvedCaps,
                        accountJid = acctJid
                    ),
                    acctJid
                )
            }
        }

        omemoEncryptionManager.onDecryptedMessageCorrection = { roomJid, senderJid, isMine, origId, newBody, corrTs, acctRaw ->
            scope.launch(Dispatchers.IO) {
                val acctJid = normalizeBareJid(acctRaw.ifBlank { _currentAccount.value.jid })
                val session = getOrCreateSession(acctJid)
                applyIncomingMessageCorrection(
                    session = session,
                    roomJid = roomJid,
                    senderJid = senderJid,
                    senderNickname = "",
                    isMineSender = isMine,
                    originalId = origId,
                    newBody = newBody,
                    correctionTimestamp = corrTs
                )
            }
        }

        omemoEncryptionManager.onOmemoInitializationFinished = { ownerAccountJid ->
            val cleanAcct = normalizeBareJid(ownerAccountJid)
            val session = sessions[cleanAcct]
            if (session != null) {
                session.omemoReadyForSession = true
                val activePair = activeSelectedRoomPair
                if (activePair != null && activePair.first.equals(cleanAcct, ignoreCase = true) && activePair.second.isNotBlank()) {
                    triggerPostOmemoMamSyncIfEligible(session, activePair.second)
                }
            }
        }

        scope.launch(Dispatchers.IO) {
            try {
                var lastShowPresence: Boolean? = null
                themePreferencesManager.themePreferences.collect { prefs ->
                    currentAppLanguage = prefs.appLanguage
                    sessions.values.toList().forEach {
                        it.smackMucManager.activeLanguageCode = prefs.appLanguage
                        it.smackDiscoManager.activeLanguageCode = prefs.appLanguage
                    }
                    val presenceChanged = lastShowPresence != prefs.showRoomPresenceMessages
                    lastShowPresence = prefs.showRoomPresenceMessages
                    showRoomPresenceMessages = prefs.showRoomPresenceMessages
                    if (presenceChanged) {
                        sanitizeRoomPreviewsAndUnreadCounts()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "Theme preference observer error: ${e.message}")
            }
        }

        scope.launch(Dispatchers.IO) {
            try {
                migratePlaintextPasswordsIfNeeded()
                cleanupLeakedInternalMessages()
                migratePresenceUnreadCountsIfNeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "Startup migration error: ${e.message}")
            }
        }

        scope.launch(Dispatchers.IO) {
            try {
                database.roomDao().getAllRooms().collect { roomEntities ->
                    val updated = HashMap<String, Boolean>(roomEntities.size)
                    for (r in roomEntities) {
                        val key = compositeRoomKey(r.accountJid, r.jid)
                        updated[key] = r.isGroupChat
                    }
                    roomGroupChatCache.keys.retainAll(updated.keys)
                    roomGroupChatCache.putAll(updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "Error syncing roomGroupChatCache: ${e.message}")
            }
        }

        scope.launch(Dispatchers.IO) {
            try {
                database.roomConfigDao().getAllRoomConfigs().collect { configs ->
                    val updated = HashMap<String, Boolean>(configs.size)
                    for (c in configs) {
                        val key = compositeRoomKey(c.accountJid, c.roomJid)
                        updated[key] = c.isGroupChat
                    }
                    roomConfigGroupChatCache.keys.retainAll(updated.keys)
                    roomConfigGroupChatCache.putAll(updated)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "Error syncing roomConfigGroupChatCache: ${e.message}")
            }
        }

        // Restore contacts per account and launch ALL enabled accounts simultaneously (Conversations-style)
        scope.launch(Dispatchers.IO) {
            try {
                database.roomDao().resetGroupJoined()
                val allAccounts = database.accountDao().getAllAccountsList()
                val allModels = allAccounts.map { it.toModel() }
                _savedAccountsSnapshot.value = allModels
                com.ndregil.inchat.data.network.fcm.FcmPushManager.hasMultipleAccounts = allModels.size > 1
                val enabledAccounts = allAccounts.filter { it.isActive && it.jid.isNotBlank() }
                val primaryFocus = enabledAccounts.firstOrNull() ?: allAccounts.firstOrNull()
                if (primaryFocus != null) {
                    val primaryModel = primaryFocus.toModel()
                    _currentAccount.value = primaryModel
                    omemoEncryptionManager.setActiveAccount(primaryModel.jid)
                    loadFeedStateForAccount(primaryModel.jid)
                }

                // Restore offline contacts for each saved account into its session
                val storedContacts = database.contactDao().getAllContactsList()
                val contactsByAccount = storedContacts.groupBy { normalizeBareJid(it.accountJid) }
                allAccounts.forEach { acctEntity ->
                    val cleanAcct = normalizeBareJid(acctEntity.jid)
                    if (cleanAcct.isNotBlank()) {
                        val session = getOrCreateSession(cleanAcct, acctEntity.toModel())
                        session.smackMucManager.activeLanguageCode = currentAppLanguage
                        session.smackDiscoManager.activeLanguageCode = currentAppLanguage
                        val acctContacts = contactsByAccount[cleanAcct].orEmpty()
                        if (acctContacts.isNotEmpty()) {
                            session.smackRosterManager.setInitialContacts(
                                acctContacts.map {
                                    it.toModel().copy(presence = UserPresence.OFFLINE, statusMessage = "", accountJid = cleanAcct)
                                }
                            )
                        }
                    }
                }
                refreshAggregateRosters()
                refreshAggregateConnectionStates()

                if (enabledAccounts.isNotEmpty()) {
                    connectionService.start()
                }

                if (enabledAccounts.isNotEmpty() && hasNetworkConnection()) {
                    enabledAccounts.forEachIndexed { index, acctEntity ->
                        val cleanAcct = normalizeBareJid(acctEntity.jid)
                        if (acctEntity.password.isBlank()) {
                            Log.w("XmppRepository", "[$cleanAcct] Skipping startup auto-login: account has no saved password.")
                            val session = getOrCreateSession(cleanAcct, acctEntity.toModel())
                            session.smackConnectionManager.setLastError(
                                "Autentikasi gagal: Password diperlukan untuk akun ini.",
                                ConnectionErrorType.AUTH_FAILED
                            )
                            return@forEachIndexed
                        }
                        val staggerMs = if (index == 0) 0L else (index * 1_200L) + kotlin.random.Random.nextLong(200L, 600L)
                        scope.launch(Dispatchers.IO) {
                            try {
                                if (staggerMs > 0L) {
                                    delay(staggerMs)
                                }
                                val freshEntity = database.accountDao().getAccountByJidSync(cleanAcct)
                                if (freshEntity == null || !freshEntity.isActive) {
                                    Log.i("XmppRepository", "[$cleanAcct] Skipping startup auto-login: account disabled during stagger.")
                                    return@launch
                                }
                                if (!hasNetworkConnection()) {
                                    Log.i("XmppRepository", "[$cleanAcct] Startup auto-login deferred: network unavailable.")
                                    return@launch
                                }
                                Log.i("XmppRepository", "[$cleanAcct] Starting account connection (index=$index, stagger=${staggerMs}ms, trigger=startup).")
                                connectAccountInternal(
                                    account = freshEntity.toModel(),
                                    password = LocalSecretCipher.decrypt(freshEntity.password),
                                    focusIfUnset = true,
                                    setExplicitFocus = false
                                )
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (e: Exception) {
                                Log.w("XmppRepository", "[$cleanAcct] Isolated startup connect failure: ${e.message}")
                            }
                        }
                    }
                } else if (enabledAccounts.isNotEmpty()) {
                    Log.i("XmppRepository", "Deferring startup auto-login for ${enabledAccounts.size} enabled account(s): no internet yet.")
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "Startup multi-account initialization warning: ${e.message}")
            }
        }
    }

    private fun hasNetworkConnection(): Boolean {
        return try {
            val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                as? android.net.ConnectivityManager ?: return true
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun isAccountAutoReconnecting(accountJid: String): Boolean {
        val clean = normalizeBareJid(accountJid)
        if (clean.isBlank()) return false
        return sessions[clean]?.smackConnectionManager?.isAutoReconnecting == true
    }

    fun onNetworkLost() {
        Log.i("XmppRepository", "Network lost across device; marking active sessions waitingForNetwork and cancelling pending reconnect/conflict jobs.")
        sessions.values.toList().forEach { session ->
            session.waitingForNetwork = true
            session.fallbackReconnectJob?.cancel()
            session.fallbackReconnectJob = null
            session.conflictRecoveryJob?.cancel()
            session.conflictRecoveryJob = null
            session.conflictRecoveryInProgress = false
            session.smackConnectionManager.disableAutoReconnection("network_lost")
        }
    }

    fun onNetworkAvailable() {
        Log.i("XmppRepository", "Network available; clearing waitingForNetwork flag across sessions.")
        sessions.values.toList().forEach { session ->
            session.waitingForNetwork = false
            val errType = session.smackConnectionManager.lastErrorType.value
            if (errType != ConnectionErrorType.AUTH_FAILED &&
                errType != ConnectionErrorType.TLS_CERTIFICATE &&
                errType != ConnectionErrorType.TLS_REQUIRED &&
                errType != ConnectionErrorType.CONFLICT
            ) {
                session.smackConnectionManager.enableAutoReconnectionIfAuthenticated()
            }
        }
    }

    private fun scheduleConflictRecoveryIfNeeded(session: XmppAccountSession) {
        val acctKey = session.accountJid
        if (session.isReleased || session.conflictRecoveryInProgress) return
        if (session.waitingForNetwork || !hasNetworkConnection()) {
            Log.d("XmppRepository", "[$acctKey] Deferring <conflict/> recovery: network unavailable.")
            return
        }
        if (session.consecutiveConflictCount >= MAX_CONSECUTIVE_CONFLICT_RETRIES) {
            Log.w(
                "XmppRepository",
                "[$acctKey] Stopping <conflict/> auto-reconnect: reached max $MAX_CONSECUTIVE_CONFLICT_RETRIES consecutive retries."
            )
            session.smackConnectionManager.setLastError(
                "Konflik sesi XMPP (<conflict/>) berulang. Reconnect otomatis dihentikan setelah $MAX_CONSECUTIVE_CONFLICT_RETRIES percobaan.",
                ConnectionErrorType.CONFLICT
            )
            return
        }
        session.conflictRecoveryInProgress = true
        session.conflictRecoveryJob?.cancel()
        session.conflictRecoveryJob = scope.launch(Dispatchers.IO) {
            try {
                if (session.isReleased || session.waitingForNetwork || !hasNetworkConnection()) {
                    Log.d("XmppRepository", "[$acctKey] Deferring <conflict/> recovery: network unavailable.")
                    return@launch
                }
                val attempt = session.consecutiveConflictCount + 1
                session.consecutiveConflictCount = attempt
                session.lastConflictHandledAtMs = System.currentTimeMillis()
                val backoffMs = 3_000L * attempt
                Log.w(
                    "XmppRepository",
                    "[$acctKey] Handling <conflict/> error (attempt=$attempt/$MAX_CONSECUTIVE_CONFLICT_RETRIES, backoff=${backoffMs}ms, trigger=conflict_handler)."
                )
                delay(backoffMs)
                if (session.isReleased) return@launch
                if (session.waitingForNetwork || !hasNetworkConnection()) {
                    session.consecutiveConflictCount = (attempt - 1).coerceAtLeast(0)
                    Log.d("XmppRepository", "[$acctKey] Deferring <conflict/> recovery after backoff: network unavailable.")
                    return@launch
                }
                val currentStatus = session.smackConnectionManager.connectionStatus.value
                if (currentStatus == ConnectionStatus.CONNECTED) return@launch
                val savedAccount = database.accountDao().getAccountByJidSync(acctKey) ?: return@launch
                if (!savedAccount.isActive || savedAccount.password.isBlank()) return@launch

                regenerateAccountResource(acctKey)
                connectAccountInternal(
                    account = savedAccount.toModel(),
                    password = LocalSecretCipher.decrypt(savedAccount.password),
                    focusIfUnset = true,
                    setExplicitFocus = false,
                    forceReconnect = true
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acctKey] Conflict recovery error: ${e.message}")
            } finally {
                session.conflictRecoveryInProgress = false
            }
        }
    }

    fun forEachSession(action: (XmppAccountSession) -> Unit) {
        sessions.values.forEach(action)
    }

    fun getSessionLastActivityElapsedMs(accountJid: String): Long {
        val session = sessions[accountJid.trim().substringBefore("/").lowercase()] ?: return 0L
        return session.smackConnectionManager.getLastActivityElapsedMs()
    }

    /**
     * Probes every connected account session with staggered delays to avoid simultaneous spikes.
     */
    suspend fun probeAllConnections(timeoutMs: Long = PROBE_TIMEOUT_MS): Map<String, Boolean> = withContext(Dispatchers.IO) {
        if (!hasNetworkConnection()) {
            Log.i("XmppRepository", "probeAllConnections skipped: no active network.")
            return@withContext emptyMap()
        }
        val targetKeys = sessions.keys.toList()
        if (targetKeys.isEmpty()) return@withContext emptyMap()
        supervisorScope {
            targetKeys.mapIndexed { index, acctKey ->
                async(Dispatchers.IO) {
                    if (index > 0) {
                        delay((index * 450L) + kotlin.random.Random.nextLong(100L, 300L))
                    }
                    val ok = try {
                        probeConnection(timeoutMs = timeoutMs, accountJid = acctKey)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acctKey] probeAllConnections isolated error: ${e.message}")
                        false
                    }
                    acctKey to ok
                }
            }.awaitAll().toMap(LinkedHashMap())
        }
    }

    /**
     * Probes the XMPP connection for [accountJid] (or focused session) with an 8-10s server ping,
     * retrying once after 1s before declaring the socket dead.
     */
    suspend fun probeConnection(timeoutMs: Long = PROBE_TIMEOUT_MS, accountJid: String? = null): Boolean = withContext(Dispatchers.IO) {
        val session = resolveSession(accountJid)
        val acct = session.accountJid
        if (!hasNetworkConnection() || session.waitingForNetwork) {
            Log.i("XmppRepository", "[$acct] probeConnection skipped: no active network (trigger=probe).")
            return@withContext false
        }
        if (!session.smackConnectionManager.isAuthenticated()) {
            Log.i("XmppRepository", "[$acct] probeConnection: not authenticated, probe result=false.")
            return@withContext false
        }
        val conn = session.smackConnectionManager.getRawConnection()
        if (conn == null || !conn.isConnected || !conn.isAuthenticated) {
            Log.i("XmppRepository", "[$acct] probeConnection: active connection unavailable, probe result=false.")
            return@withContext false
        }

        val activityElapsedBeforeMs = session.smackConnectionManager.getLastActivityElapsedMs()
        if (activityElapsedBeforeMs < 25_000L) {
            Log.d("XmppRepository", "[$acct] probeConnection skipped: stanza activity ${activityElapsedBeforeMs}ms ago (<25s), connection healthy.")
            return@withContext true
        }

        val effectiveTimeoutMs = timeoutMs.coerceIn(8_000L, 10_000L)
        suspend fun pingOnce(attempt: Int): Boolean {
            val attemptStartMs = System.currentTimeMillis()
            return try {
                val pingManager = org.jivesoftware.smackx.ping.PingManager.getInstanceFor(conn)
                val ok = pingManager.pingMyServer(false, effectiveTimeoutMs)
                val elapsed = System.currentTimeMillis() - attemptStartMs
                if (ok) {
                    Log.i("XmppRepository", "[$acct] probeConnection: ping attempt #$attempt succeeded in ${elapsed}ms.")
                } else {
                    Log.w("XmppRepository", "[$acct] probeConnection: ping attempt #$attempt returned false after ${elapsed}ms.")
                }
                ok
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val elapsed = System.currentTimeMillis() - attemptStartMs
                Log.w("XmppRepository", "[$acct] probeConnection: ping attempt #$attempt failed after ${elapsed}ms: ${e.message}")
                false
            }
        }

        val firstOk = pingOnce(1)
        val pingSucceeded = if (firstOk || session.smackConnectionManager.getLastActivityElapsedMs() < 25_000L) {
            true
        } else {
            if (!hasNetworkConnection() || session.waitingForNetwork || !session.smackConnectionManager.isAuthenticated()) {
                Log.i("XmppRepository", "[$acct] probeConnection: skipping retry after attempt #1 (network/auth unavailable).")
                return@withContext false
            }
            delay(1_000L)
            if (!hasNetworkConnection() || session.waitingForNetwork || !session.smackConnectionManager.isAuthenticated()) {
                Log.i("XmppRepository", "[$acct] probeConnection: skipping retry after 1s delay (network/auth unavailable).")
                return@withContext false
            }
            pingOnce(2) || session.smackConnectionManager.getLastActivityElapsedMs() < 25_000L
        }

        if (pingSucceeded) {
            true
        } else if (!hasNetworkConnection() || session.waitingForNetwork) {
            Log.i("XmppRepository", "[$acct] probeConnection: aborted shutdown because network went offline.")
            false
        } else if (session.smackConnectionManager.isStreamResumptionPossible()) {
            Log.w("XmppRepository", "[$acct] probeConnection: both ping attempts failed; closing socket cleanly to allow Smack stream resumption.")
            session.smackConnectionManager.closeSocketForStreamResumption("Koneksi terputus (Probe ping gagal)")
            false
        } else {
            Log.w("XmppRepository", "[$acct] probeConnection: both ping attempts failed; shutting down dead socket and reconnecting (trigger=probe).")
            session.smackConnectionManager.forceConnectionErrorAndShutdown("Koneksi terputus (Probe ping gagal)")
            performReconnectCheckIfNeeded(ignoreCooldown = true, targetAccountJid = acct, trigger = "probe")
            false
        }
    }

    /**
     * Unified foreground connection health check across ALL enabled accounts (staggered & isolated).
     */
    suspend fun checkAndProbeConnectionOnForeground() = withContext(Dispatchers.IO) {
        if (!hasNetworkConnection()) {
            Log.i("XmppRepository", "checkAndProbeConnectionOnForeground skipped: no active network.")
            return@withContext
        }
        val enabledAccounts = database.accountDao().getEnabledAccountsSync()
        if (enabledAccounts.isEmpty()) {
            val focused = focusedSessionOrNull() ?: return@withContext
            val sinceConnectMs = System.currentTimeMillis() - focused.lastConnectCompletedAtMs
            if (focused.smackConnectionManager.isConnected() && focused.smackConnectionManager.isAuthenticated()) {
                if (focused.lastConnectSucceeded && focused.lastConnectCompletedAtMs > 0L && sinceConnectMs < 15_000L) {
                    Log.d("XmppRepository", "[${focused.accountJid}] Foreground probe skipped: recently connected (${sinceConnectMs}ms ago).")
                    return@withContext
                }
                if (probeConnection(accountJid = focused.accountJid) && !focused.smackConnectionManager.lastAuthResumed) {
                    verifyRoomMemberships(reason = "foreground_after_probe", accountJid = focused.accountJid)
                }
            } else if (!focused.smackConnectionManager.isAutoReconnecting) {
                performReconnectCheckIfNeeded(ignoreCooldown = false, trigger = "probe_foreground")
            }
            return@withContext
        }
        supervisorScope {
            enabledAccounts.mapIndexed { index, entity ->
                async(Dispatchers.IO) {
                    if (index > 0) {
                        delay((index * 500L) + kotlin.random.Random.nextLong(100L, 300L))
                    }
                    val cleanAcct = normalizeBareJid(entity.jid)
                    if (cleanAcct.isBlank()) return@async
                    try {
                        val session = sessions[cleanAcct]
                        if (session != null && session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                            val sinceConnectMs = System.currentTimeMillis() - session.lastConnectCompletedAtMs
                            if (session.lastConnectSucceeded && session.lastConnectCompletedAtMs > 0L && sinceConnectMs < 15_000L) {
                                Log.d("XmppRepository", "[$cleanAcct] Foreground probe skipped: recently connected (${sinceConnectMs}ms ago).")
                                return@async
                            }
                            if (probeConnection(accountJid = cleanAcct) && !session.smackConnectionManager.lastAuthResumed) {
                                verifyRoomMemberships(reason = "foreground_after_probe", accountJid = cleanAcct)
                            }
                        } else if (session?.smackConnectionManager?.isAutoReconnecting != true) {
                            performReconnectCheckIfNeeded(
                                ignoreCooldown = false,
                                targetAccountJid = cleanAcct,
                                trigger = "probe_foreground"
                            )
                        } else {
                            Log.d("XmppRepository", "[$cleanAcct] Foreground check: Smack ReconnectionManager already active.")
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$cleanAcct] Isolated foreground probe failure: ${e.message}")
                    }
                }
            }.awaitAll()
        }
    }

    // Note: For XEP-0357 background notifications to wake InChat reliably, the XMPP push app server
    // MUST send FCM data messages (not notification-only payloads) containing keys:
    // room_jid, sender_nick, body, message_id / server_id, is_whisper.
    suspend fun syncPushRegistrationIfConnected(
        forceUpdate: Boolean = false,
        accountJid: String? = null
    ) {
        val targetKey = normalizeBareJid(accountJid)
        val targetSessions = if (targetKey.isNotBlank()) {
            listOfNotNull(sessions[targetKey])
        } else {
            sessions.values.toList()
        }
        for (session in targetSessions) {
            session.pushRegistrationMutex.withLock {
                val conn = session.smackConnectionManager.getRawConnection() ?: return@withLock
                if (!conn.isConnected || !conn.isAuthenticated) return@withLock

                FcmPushManager.ensureInitialized(context)
                if (!FcmPushManager.isPushEnabled.value) {
                    disablePushNotificationsInternal(conn, session.accountJid)
                    return@withLock
                }

                val token = FcmPushManager.fcmToken.value?.trim()?.takeIf { it.isNotBlank() } ?: run {
                    Log.d("XmppRepository", "[${session.accountJid}] XEP-0357 enable deferred: FCM token not yet available.")
                    return@withLock
                }
                val pushServiceJidStr = FcmPushManager.pushServiceJid.value.trim()
                if (pushServiceJidStr.isBlank()) return@withLock

                val acctBare = session.accountJid.ifBlank {
                    conn.user?.asBareJid()?.toString().orEmpty()
                }.trim().substringBefore("/").lowercase()
                if (acctBare.isBlank()) return@withLock
                val node = token

                if (!forceUpdate && FcmPushManager.isPushRegisteredFor(context, acctBare, pushServiceJidStr, node, token)) {
                    Log.d("XmppRepository", "[$acctBare] XEP-0357 already registered -> $pushServiceJidStr; skipping redundant enable.")
                    return@withLock
                }

                try {
                    val pushManager = PushNotificationsManager.getInstanceFor(conn)
                    val isSupported = try {
                        pushManager.isSupported()
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acctBare] XEP-0357 disco check ('urn:xmpp:push:0') failed safely: ${e.message}")
                        false
                    }
                    if (!isSupported) {
                        Log.w("XmppRepository", "[$acctBare] XMPP server does not support XEP-0357 ('urn:xmpp:push:0'); skipping push enable.")
                        return@withLock
                    }

                    val prev = FcmPushManager.getRegisteredPushState(context, acctBare)
                    if (prev != null && prev.accountJid.equals(acctBare, ignoreCase = true) &&
                        (!prev.pushServiceJid.equals(pushServiceJidStr, ignoreCase = true) || prev.node != node)
                    ) {
                        try {
                            pushManager.disable(JidCreate.from(prev.pushServiceJid), prev.node)
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctBare] XEP-0357 previous node disable warning: ${e.message}")
                        }
                    }

                    val pushJid = JidCreate.from(pushServiceJidStr)
                    val publishOptions = hashMapOf(
                        "token" to token,
                        "service" to "fcm"
                    )
                    val enabled = pushManager.enable(pushJid, node, publishOptions)
                    if (enabled) {
                        FcmPushManager.saveRegisteredPushState(context, acctBare, pushServiceJidStr, node, token)
                        Log.i("XmppRepository", "[$acctBare] XEP-0357 push notifications enabled (pushJid=$pushServiceJidStr)")
                    } else {
                        Log.w("XmppRepository", "[$acctBare] XEP-0357 enable returned false (pushJid=$pushServiceJidStr)")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acctBare] XEP-0357 push enable warning: ${e.message}")
                }
            }
        }
    }

    fun onFcmTokenUpdated() {
        scope.launch(Dispatchers.IO) {
            sessions.values.toList().forEach { session ->
                if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                    syncPushRegistrationIfConnected(forceUpdate = true, accountJid = session.accountJid)
                }
            }
        }
    }

    private suspend fun disablePushNotificationsInternal(
        conn: org.jivesoftware.smack.XMPPConnection? = smackConnectionManager.getRawConnection(),
        accountJid: String? = null
    ) {
        val acctBare = normalizeBareJid(accountJid).ifBlank {
            conn?.user?.asBareJid()?.toString()?.let(::normalizeBareJid).orEmpty()
        }
        val regState = FcmPushManager.getRegisteredPushState(context, acctBare)
        val pushServiceJidStr = regState?.pushServiceJid ?: FcmPushManager.pushServiceJid.value.trim()
        val node = regState?.node ?: FcmPushManager.fcmToken.value?.trim()
        try {
            if (conn != null && conn.isConnected && conn.isAuthenticated && pushServiceJidStr.isNotBlank()) {
                val pushManager = PushNotificationsManager.getInstanceFor(conn)
                val isSupported = try {
                    pushManager.isSupported()
                } catch (_: Exception) {
                    false
                }
                if (isSupported) {
                    val pushJid = JidCreate.from(pushServiceJidStr)
                    if (!node.isNullOrBlank()) {
                        pushManager.disable(pushJid, node)
                    } else {
                        pushManager.disableAll(pushJid)
                    }
                    Log.i("XmppRepository", "[$acctBare] XEP-0357 push notifications disabled (pushJid=$pushServiceJidStr)")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$acctBare] XEP-0357 push disable warning: ${e.message}")
        } finally {
            if (acctBare.isNotBlank()) {
                FcmPushManager.clearRegisteredPushState(context, acctBare)
            } else {
                FcmPushManager.clearRegisteredPushState(context)
            }
        }
    }

    /**
     * Checks if any enabled account's connection dropped and reconnects each independently.
     */
    fun checkAndReconnectIfNeeded(
        ignoreCooldown: Boolean = false,
        targetAccountJid: String? = null,
        trigger: String = "repository"
    ) {
        scope.launch {
            performReconnectCheckIfNeeded(
                ignoreCooldown = ignoreCooldown,
                targetAccountJid = targetAccountJid,
                trigger = trigger
            )
        }
    }

    fun performReconnectCheckAsync(
        ignoreCooldown: Boolean = false,
        targetAccountJid: String? = null,
        trigger: String = "repository"
    ): Job = scope.launch(Dispatchers.IO) {
        performReconnectCheckIfNeeded(
            ignoreCooldown = ignoreCooldown,
            targetAccountJid = targetAccountJid,
            trigger = trigger
        )
    }

    suspend fun performReconnectCheckIfNeeded(
        ignoreCooldown: Boolean = false,
        targetAccountJid: String? = null,
        trigger: String = "repository"
    ) {
        try {
            if (!hasNetworkConnection()) {
                Log.d("XmppRepository", "Skipping performReconnectCheckIfNeeded (trigger=$trigger): no active internet network.")
                return
            }

            val cleanTarget = normalizeBareJid(targetAccountJid)
            val accountsToCheck = if (cleanTarget.isNotBlank()) {
                listOfNotNull(database.accountDao().getAccountByJidSync(cleanTarget)?.takeIf { it.isActive })
            } else {
                database.accountDao().getEnabledAccountsSync()
            }

            supervisorScope {
                accountsToCheck.mapIndexed { index, savedAccountEntity ->
                    async(Dispatchers.IO) {
                        if (index > 0) {
                            delay((index * 450L) + kotlin.random.Random.nextLong(100L, 350L))
                        }
                        val acctKey = normalizeBareJid(savedAccountEntity.jid)
                        if (acctKey.isBlank()) return@async
                        try {
                            val freshEntity = database.accountDao().getAccountByJidSync(acctKey)
                            if (freshEntity == null || !freshEntity.isActive) {
                                return@async
                            }
                            val session = getOrCreateSession(acctKey, freshEntity.toModel())
                            if (freshEntity.password.isBlank()) {
                                session.smackConnectionManager.setLastError(
                                    "Autentikasi gagal: Password diperlukan untuk akun ini.",
                                    ConnectionErrorType.AUTH_FAILED
                                )
                                return@async
                            }
                            session.reconnectCheckMutex.withLock {
                                if (session.isReleased || session.waitingForNetwork || !hasNetworkConnection()) {
                                    return@withLock
                                }
                                if (session.connectionMutex.isLocked) {
                                    Log.d("XmppRepository", "[$acctKey] Skipping reconnect check ($trigger): connect already in progress.")
                                    return@withLock
                                }
                                if (session.smackConnectionManager.isAutoReconnecting) {
                                    Log.d(
                                        "XmppRepository",
                                        "[$acctKey] Skipping reconnect check ($trigger): Smack ReconnectionManager already running."
                                    )
                                    return@withLock
                                }
                                val status = session.smackConnectionManager.connectionStatus.value
                                if (status == ConnectionStatus.CONNECTING || status == ConnectionStatus.AUTHENTICATING) {
                                    Log.d("XmppRepository", "[$acctKey] Skipping reconnect check ($trigger): currently $status.")
                                    return@withLock
                                }
                                val currentErrorType = session.smackConnectionManager.lastErrorType.value
                                if (currentErrorType == ConnectionErrorType.AUTH_FAILED ||
                                    currentErrorType == ConnectionErrorType.TLS_CERTIFICATE ||
                                    currentErrorType == ConnectionErrorType.TLS_REQUIRED
                                ) {
                                    Log.w("XmppRepository", "[$acctKey] Skipping auto-reconnect ($trigger): $currentErrorType (${session.smackConnectionManager.lastError.value})")
                                    return@withLock
                                }
                                if (currentErrorType == ConnectionErrorType.CONFLICT) {
                                    Log.d("XmppRepository", "[$acctKey] Skipping generic reconnect ($trigger): handled by conflict recovery.")
                                    scheduleConflictRecoveryIfNeeded(session)
                                    return@withLock
                                }
                                val elapsed = System.currentTimeMillis() - session.lastConnectCompletedAtMs
                                if (!ignoreCooldown && !session.lastConnectSucceeded && session.lastConnectCompletedAtMs > 0L && elapsed < 15_000L) {
                                    Log.d("XmppRepository", "[$acctKey] Skipping reconnect check ($trigger): failure cooldown (${elapsed}ms).")
                                    return@withLock
                                }
                                if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                                    val latestEntity = database.accountDao().getAccountByJidSync(acctKey)
                                    if (latestEntity == null || !latestEntity.isActive || session.isReleased) {
                                        Log.i("XmppRepository", "[$acctKey] Skipping reconnect ($trigger): account disabled or released.")
                                        return@withLock
                                    }
                                    Log.i(
                                        "XmppRepository",
                                        "[$acctKey] Executing reconnect (status=$status, errorType=$currentErrorType, trigger=$trigger)."
                                    )
                                    connectAccountInternal(
                                        account = latestEntity.toModel(),
                                        password = LocalSecretCipher.decrypt(latestEntity.password),
                                        focusIfUnset = true,
                                        setExplicitFocus = false
                                    )
                                }
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctKey] Isolated reconnect failure ($trigger): ${e.message}")
                        }
                    }
                }.awaitAll()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "performReconnectCheckIfNeeded error ($trigger): ${e.message}")
        }
    }

    private suspend fun seedDefaultRoomsIfEmpty() {
        // Function removed to avoid simulated rooms
    }

    fun getMessagesForRoom(roomJid: String, maxCount: Int = 30, accountJid: String? = null): Flow<List<XmppMessage>> {
        if (roomJid.isBlank()) return flowOf(emptyList())
        val resolvedAcct = normalizeBareJid(accountJid).ifBlank {
            resolveSession(null, roomJid).accountJid
        }
        val roomFlow = try {
            if (resolvedAcct.isNotBlank()) {
                database.messageDao().getRecentMessagesForRoomForAccount(resolvedAcct, roomJid, maxCount)
            } else {
                database.messageDao().getRecentMessagesForRoom(roomJid, maxCount)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e("XmppRepository", "Error accessing messageDao for $roomJid ($resolvedAcct)", e)
            flowOf(emptyList())
        }
        return mapRoomMessageEntitiesFlow(roomJid, resolvedAcct, roomFlow)
    }

    fun getWhisperMessagesForRoom(roomJid: String, maxCount: Int = 60, accountJid: String? = null): Flow<List<XmppMessage>> {
        if (roomJid.isBlank()) return flowOf(emptyList())
        val resolvedAcct = normalizeBareJid(accountJid).ifBlank {
            resolveSession(null, roomJid).accountJid
        }
        val roomFlow = try {
            if (resolvedAcct.isNotBlank()) {
                database.messageDao().getRecentWhisperMessagesForRoomForAccount(resolvedAcct, roomJid, maxCount)
            } else {
                database.messageDao().getRecentWhisperMessagesForRoom(roomJid, maxCount)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e("XmppRepository", "Error accessing whisper messageDao for $roomJid ($resolvedAcct)", e)
            flowOf(emptyList())
        }
        return mapRoomMessageEntitiesFlow(roomJid, resolvedAcct, roomFlow)
    }

    @OptIn(FlowPreview::class)
    private fun mapRoomMessageEntitiesFlow(
        roomJid: String,
        resolvedAcct: String,
        roomFlow: Flow<List<com.ndregil.inchat.data.local.entity.MessageEntity>>
    ): Flow<List<XmppMessage>> {
        val debouncedCapsRevision = kotlinx.coroutines.flow.flow {
            emit(ClientRegistryManager.capsRevision.value)
            ClientRegistryManager.capsRevision.drop(1).debounce(250L).collect { emit(it) }
        }
        return combine(
            roomFlow,
            translationPreferences.distinctUntilChanged(),
            debouncedCapsRevision
        ) { entities, prefs, _ ->
            val list = entities ?: emptyList()
            val acctOwner = normalizeBareJid(list.firstOrNull()?.accountJid).ifBlank { resolvedAcct }
            val ownerSession = resolveSession(acctOwner, roomJid)
            val effectiveAcct = acctOwner.ifBlank { ownerSession.accountJid }
            if (list.isNotEmpty()) {
                val isGroup = isMucJid(roomJid, effectiveAcct)
                val shouldTranslate = prefs.isAutoTranslateEnabled &&
                    if (isGroup) prefs.translateRooms else prefs.translateContacts

                if (shouldTranslate) {
                    val targetLang = prefs.targetLanguageCode
                    val untranslated = list.filter { entity ->
                        val translateThis = if (entity.isMine) prefs.translateOutgoing else true
                        val needsTranslationForTarget = entity.translatedBody.isNullOrBlank() ||
                            !entity.translationLanguage.equals(targetLang, ignoreCase = true)
                        val alreadyAttemptedForTarget =
                            translationAttempted["${entity.accountJid}|${entity.id}"]?.equals(targetLang, ignoreCase = true) == true ||
                                translationAttempted[entity.id]?.equals(targetLang, ignoreCase = true) == true
                        translateThis &&
                            needsTranslationForTarget &&
                            !alreadyAttemptedForTarget &&
                            entity.body.isNotBlank() &&
                            !OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(entity.messageType, entity.body) &&
                            entity.messageType != MessageType.FILE &&
                            entity.messageType != MessageType.VOICE &&
                            entity.messageType != MessageType.CALL_SIGNALLING &&
                            entity.messageType != MessageType.SYSTEM_JOIN &&
                            entity.messageType != MessageType.SYSTEM_LEAVE
                    }

                    for (entity in untranslated) {
                        val flightKey = "${entity.accountJid}|${entity.id}:$targetLang"
                        if (!translationInFlight.add(flightKey)) continue
                        scope.launch(Dispatchers.IO) {
                            try {
                                autoTranslateSemaphore.withPermit {
                                    val translated = translationService.translateText(entity.body, targetLang)
                                    translationAttempted["${entity.accountJid}|${entity.id}"] = targetLang
                                    if (!translated.isNullOrBlank()) {
                                        database.messageDao().updateMessageTranslationForAccount(entity.accountJid, entity.id, translated, targetLang)
                                    }
                                }
                            } catch (e: Exception) {
                                Log.w("XmppRepository", "Room auto-translate item error: ${e.message}")
                            } finally {
                                translationInFlight.remove(flightKey)
                            }
                        }
                    }
                }
            }

            val myJid = effectiveAcct.ifBlank { currentAccount.value.jid }
            val ownCaps = buildOwnClientCaps(effectiveAcct)
            val isGroup = isMucJid(roomJid, effectiveAcct)
            list.map { entity ->
                val model = entity.toModel()
                val avatarJid = if (model.isMine && myJid.isNotBlank()) myJid else model.senderJid
                val enrichedCaps = when {
                    model.isMine -> ownCaps
                    model.senderClientCaps.isIdentified() -> model.senderClientCaps
                    else -> {
                        val verArg = model.senderClientCaps.ver.takeIf { it.isNotBlank() }
                        val nodeArg = model.senderClientCaps.rawNode.takeIf { it.isNotBlank() }
                        val hashArg = model.senderClientCaps.hash.takeIf { it.isNotBlank() }
                        val candidateCaps = if (isGroup && model.senderNickname.isNotBlank()) {
                            ownerSession.smackMucManager.getOccupantCaps(roomJid, model.senderNickname)
                                ?: ClientRegistryManager.getCachedCaps("$roomJid/${model.senderNickname}", verArg, nodeArg, hashArg)
                        } else {
                            val bareSender = normalizeBareJid(avatarJid.ifBlank { model.senderJid })
                            ownerSession.smackRosterManager.contacts.value
                                .firstOrNull { normalizeBareJid(it.jid) == bareSender }
                                ?.clientCaps
                                ?.takeIf { it.hasClientInfo() }
                        }
                        val cachedCaps = candidateCaps?.takeIf { it.hasClientInfo() }
                            ?: ClientRegistryManager.getCachedCaps(avatarJid, verArg, nodeArg, hashArg)
                            ?: ClientRegistryManager.getCachedCaps(model.senderJid, verArg, nodeArg, hashArg)
                        when {
                            cachedCaps != null && cachedCaps.isIdentified() -> cachedCaps
                            !model.senderClientCaps.hasClientInfo() && cachedCaps != null -> cachedCaps
                            model.senderClientCaps.platform == com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN &&
                                cachedCaps != null && cachedCaps.platform != com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN -> cachedCaps
                            else -> model.senderClientCaps
                        }
                    }
                }
                model.copy(avatarKey = avatarJid, senderClientCaps = enrichedCaps, accountJid = entity.accountJid)
            }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun markRoomAsRead(roomJid: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        if (acct.isNotBlank()) {
            database.roomDao().markRoomAsReadForAccount(acct, roomJid)
        } else {
            database.roomDao().markRoomAsRead(roomJid)
        }
    }

    suspend fun sendDisplayedMarker(roomJid: String, accountJid: String? = null) = withContext(Dispatchers.IO) {
        val rawRoomJid = roomJid.trim()
        if (rawRoomJid.isBlank()) return@withContext
        val acct = resolveAccountForRoom(rawRoomJid, accountJid)
        val session = resolveSession(acct, rawRoomJid)
        val canonicalJid = (if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, rawRoomJid)
        } else {
            database.roomDao().getRoomByJid(rawRoomJid)
        })?.jid ?: rawRoomJid

        val conn = session.smackConnectionManager.getRawConnection()
        if (conn == null || !conn.isConnected || !conn.isAuthenticated) {
            Log.d("XmppRepository", "[$acct] Skipping XEP-0333 displayed marker for $canonicalJid: XMPP not authenticated.")
            return@withContext
        }

        try {
            val latestIncoming = if (acct.isNotBlank()) {
                database.messageDao().getLatestIncomingMessageSyncForAccount(acct, canonicalJid)
            } else {
                database.messageDao().getLatestIncomingMessageSync(canonicalJid)
            }
            if (latestIncoming == null) {
                Log.d("XmppRepository", "[$acct] Skipping XEP-0333 displayed marker for $canonicalJid: no incoming message found.")
                return@withContext
            }

            val markerId = if (latestIncoming.id.startsWith("mam_") && !latestIncoming.serverMsgId.isNullOrBlank()) {
                latestIncoming.serverMsgId
            } else {
                latestIncoming.id.takeIf { it.isNotBlank() } ?: latestIncoming.serverMsgId
            }?.trim()?.takeIf { it.isNotBlank() } ?: return@withContext

            val isGroup = isMucJid(canonicalJid, acct) || session.smackMucManager.isRoomJoined(canonicalJid)
            val isWhisper = latestIncoming.messageType == MessageType.WHISPER

            val targetPair: Pair<org.jxmpp.jid.Jid, org.jivesoftware.smack.packet.Message.Type>? = when {
                isWhisper && latestIncoming.senderJid.isNotBlank() -> {
                    JidCreate.from(latestIncoming.senderJid.trim()) to org.jivesoftware.smack.packet.Message.Type.chat
                }
                isGroup -> {
                    if (!session.smackMucManager.isRoomJoined(canonicalJid)) {
                        Log.d("XmppRepository", "[$acct] Skipping MUC XEP-0333 displayed marker for $canonicalJid: room not joined.")
                        null
                    } else {
                        JidCreate.entityBareFrom(canonicalJid) to org.jivesoftware.smack.packet.Message.Type.groupchat
                    }
                }
                else -> {
                    JidCreate.entityBareFrom(canonicalJid.substringBefore("/").trim()) to org.jivesoftware.smack.packet.Message.Type.chat
                }
            }

            if (targetPair == null) return@withContext

            val (targetJid, messageType) = targetPair
            val displayedExt = org.jivesoftware.smack.packet.StandardExtensionElement
                .builder("displayed", "urn:xmpp:chat-markers:0")
                .addAttribute("id", markerId)
                .build()
            val noStoreExt = org.jivesoftware.smack.packet.StandardExtensionElement
                .builder("no-store", "urn:xmpp:hints")
                .build()

            val markerStanza = org.jivesoftware.smack.packet.Message(targetJid, messageType).apply {
                addExtension(displayedExt)
                addExtension(noStoreExt)
            }
            conn.sendStanza(markerStanza)
            Log.i("XmppRepository", "[$acct] Sent XEP-0333 displayed marker (id=$markerId) to $targetJid (type=$messageType)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$acct] Failed to send XEP-0333 displayed marker for $canonicalJid: ${e.message}", e)
        }
    }

    private fun getOrCreateAccountResource(bareJid: String): String {
        val normalizedJid = bareJid.trim().substringBefore("/").lowercase(java.util.Locale.ROOT)
        val key = "res_${normalizedJid.ifBlank { "default" }}"
        val prefs = context.getSharedPreferences("inchat_xmpp_resources", android.content.Context.MODE_PRIVATE)
        val existing = prefs.getString(key, null)?.trim()
        if (!existing.isNullOrBlank() && existing.matches(Regex("^InChat\\.[0-9a-z]{6}$"))) {
            return existing
        }
        val generated = com.ndregil.inchat.data.network.XmppCredentials.generateUniqueResource()
        prefs.edit().putString(key, generated).apply()
        return generated
    }

    private fun regenerateAccountResource(bareJid: String): String {
        val normalizedJid = bareJid.trim().substringBefore("/").lowercase(java.util.Locale.ROOT)
        val key = "res_${normalizedJid.ifBlank { "default" }}"
        val prefs = context.getSharedPreferences("inchat_xmpp_resources", android.content.Context.MODE_PRIVATE)
        val previous = prefs.getString(key, null)?.trim()
        var generated = com.ndregil.inchat.data.network.XmppCredentials.generateUniqueResource()
        var attempts = 0
        while (generated == previous && attempts < 5) {
            generated = com.ndregil.inchat.data.network.XmppCredentials.generateUniqueResource()
            attempts++
        }
        prefs.edit().putString(key, generated).apply()
        Log.i("XmppRepository", "[$normalizedJid] Regenerated XMPP resource after <conflict/>: $previous -> $generated")
        return generated
    }

    /**
     * Connects or adds an account WITHOUT disconnecting or erasing other enabled accounts.
     * Multiple enabled accounts run simultaneously in isolated [XmppAccountSession] instances.
     */
    suspend fun connect(account: XmppAccount, password: String = "") {
        connectAccountInternal(
            account = account,
            password = password,
            focusIfUnset = true,
            setExplicitFocus = true
        )
    }

    private suspend fun connectAccountInternal(
        account: XmppAccount,
        password: String = "",
        focusIfUnset: Boolean = true,
        setExplicitFocus: Boolean = false,
        forceReconnect: Boolean = false
    ) {
        val rawDomain = account.domain.ifBlank {
            account.jid.substringAfter("@", "").substringBefore("/")
        }
        val cleanDomain = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeDomain(rawDomain)
        val cleanHost = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeHost(account.host, cleanDomain)
        val rawJid = account.jid.ifBlank {
            if (account.username.isNotBlank() && cleanDomain.isNotBlank()) "${account.username}@$cleanDomain" else ""
        }
        val cleanJid = normalizeBareJid(com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeJid(rawJid))
        if (cleanJid.isBlank()) {
            Log.w("XmppRepository", "connectAccountInternal aborted: blank account JID")
            return
        }

        val sanitizedAccount = account.copy(
            jid = cleanJid,
            domain = cleanDomain,
            host = cleanHost,
            isActive = true,
            lastActiveTime = System.currentTimeMillis()
        )
        val session = getOrCreateSession(cleanJid, sanitizedAccount)
        val myEpoch = session.sessionEpoch.get()

        session.connectionMutex.withLock {
            if (session.sessionEpoch.get() != myEpoch || session.isReleased) {
                Log.i("XmppRepository", "[$cleanJid] Aborting connectAccountInternal: session disabled or released while waiting for lock.")
                return@withLock
            }
            val currentJob = kotlin.coroutines.coroutineContext[Job]
            session.activeConnectJob = currentJob
            try {
                if (setExplicitFocus) {
                    session.consecutiveConflictCount = 0
                }
                val currentErrorType = session.smackConnectionManager.lastErrorType.value
                if (currentErrorType == ConnectionErrorType.AUTH_FAILED && password.isBlank()) {
                    Log.w("XmppRepository", "[$cleanJid] Aborting connection attempt: previous AUTH_FAILED and no new password provided.")
                    return@withLock
                }
                if (password.isNotBlank()) {
                    session.smackConnectionManager.clearLastError()
                }

                val savedEntity = database.accountDao().getAccountByJidSync(cleanJid)
                val savedPlainPassword = LocalSecretCipher.decrypt(savedEntity?.password ?: "")
                val pwdToSave = if (password.isNotBlank()) password else savedPlainPassword
                if (pwdToSave.isBlank()) {
                    Log.w("XmppRepository", "[$cleanJid] Aborting connectAccountInternal: password is blank.")
                    session.smackConnectionManager.setLastError(
                        "Autentikasi gagal: Password diperlukan untuk akun ini.",
                        ConnectionErrorType.AUTH_FAILED
                    )
                    refreshAggregateConnectionStates()
                    return@withLock
                }

                val connectionSettingsChanged = savedEntity != null && (
                    !cleanHost.equals(savedEntity.host, ignoreCase = true) ||
                        sanitizedAccount.port != savedEntity.port ||
                        sanitizedAccount.useTls != savedEntity.useTls ||
                        (password.isNotBlank() && password != savedPlainPassword)
                    )
                val mergedAccount = sanitizedAccount.copy(
                    nickname = sanitizedAccount.nickname.ifBlank { savedEntity?.nickname.orEmpty() },
                    statusMessage = sanitizedAccount.statusMessage.ifBlank { savedEntity?.statusMessage.orEmpty() }
                )
                session.accountModel = mergedAccount.copy(hasSavedPassword = pwdToSave.isNotBlank())
                if (mergedAccount.statusMessage.isNotBlank()) {
                    session.userStatusMessage.value = mergedAccount.statusMessage
                }

                database.accountDao().saveAccount(
                    mergedAccount.toEntity(
                        password = pwdToSave,
                        isActive = true,
                        lastActiveTime = System.currentTimeMillis()
                    )
                )
                database.accountDao().markAccountActive(cleanJid, System.currentTimeMillis())

                val shouldFocus = setExplicitFocus || (focusIfUnset && _currentAccount.value.jid.isBlank())
                if (shouldFocus) {
                    _currentAccount.value = mergedAccount.copy(hasSavedPassword = pwdToSave.isNotBlank())
                    omemoEncryptionManager.setActiveAccount(cleanJid)
                    loadFeedStateForAccount(cleanJid)
                    refreshAggregateConnectionStates()
                    refreshAggregateBlockedJids()
                    refreshAggregateRosters()
                    refreshAggregateOccupants()
                    refreshAggregateCalls()
                } else {
                    refreshAggregateConnectionStates()
                }
                connectionService.start()

                // Check if this session is already connected with the same bare JID and unchanged settings
                val activeConn = session.smackConnectionManager.getRawConnection()
                if (activeConn != null && activeConn.isConnected && activeConn.isAuthenticated) {
                    val activeBareJid = normalizeBareJid(activeConn.user?.asBareJid()?.toString())
                    if (activeBareJid.isNotBlank() && activeBareJid.equals(cleanJid, ignoreCase = true)) {
                        if (!connectionSettingsChanged) {
                            return@withLock
                        }
                        Log.i("XmppRepository", "[$cleanJid] Connection settings/password updated; reconnecting active session.")
                        session.smackConnectionManager.disconnect()
                    }
                }

                if (session.sessionEpoch.get() != myEpoch || session.isReleased) {
                    return@withLock
                }

                val targetResource = getOrCreateAccountResource(cleanJid)
                val smackResult = session.smackConnectionManager.connectAndLogin(
                    overrideCredentials = com.ndregil.inchat.data.network.XmppCredentials.fromAccount(
                        account = mergedAccount,
                        password = pwdToSave,
                        resource = targetResource
                    ),
                    forceReconnect = forceReconnect || connectionSettingsChanged || setExplicitFocus
                )
                session.lastConnectCompletedAtMs = System.currentTimeMillis()
                session.lastConnectSucceeded = smackResult.isSuccess

                if (session.sessionEpoch.get() != myEpoch || session.isReleased) {
                    Log.i("XmppRepository", "[$cleanJid] Session disabled/released during connectAndLogin; tearing down zombie connection.")
                    runCatching { session.smackConnectionManager.disconnect() }
                    runCatching { database.roomDao().resetGroupJoinedForAccount(cleanJid) }
                    refreshAggregateConnectionStates()
                    return@withLock
                }

                if (smackResult.isFailure) {
                    refreshAggregateConnectionStates()
                    return@withLock
                }

                if (forceReconnect || setExplicitFocus) {
                    session.consecutiveConflictCount = 0
                }
                val conn = smackResult.getOrNull()
                refreshAggregateConnectionStates()
                if (conn != null) {
                    session.smackAvatarManager.prepareOwnAvatarBeforePresence(conn)
                    try {
                        session.smackConnectionManager.updatePresence(
                            session.userPresence.value,
                            session.userStatusMessage.value
                        )
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$cleanJid] Initial presence warning: ${e.message}")
                    }
                    session.smackAvatarManager.onConnectionReady(conn)
                    setupReceiptListener(session, conn)
                    setupIncomingStanzaListener(session)
                    scope.launch(Dispatchers.IO) {
                        if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                        session.csiManager.onSessionAuthenticated(
                            conn = conn,
                            desiredActive = resolveDesiredCsiActive(session),
                            resumed = session.smackConnectionManager.lastAuthResumed
                        )
                    }
                    scope.launch(Dispatchers.IO) {
                        if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                        try {
                            omemoEncryptionManager.onConnectionReady(conn, cleanJid)
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$cleanJid] OMEMO async init warning: ${e.message}")
                        }
                    }
                    scope.launch(Dispatchers.IO) {
                        if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                        syncPushRegistrationIfConnected(forceUpdate = false, accountJid = cleanJid)
                    }
                }

                scope.launch(Dispatchers.IO) {
                    if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                    try {
                        session.smackRosterManager.initializeRoster()
                        session.smackRosterManager.loadContacts(forceReload = true)
                        if (currentAccount.value.jid.equals(cleanJid, ignoreCase = true)) {
                            refreshFeed(cleanJid)
                        }
                    } catch (e: Exception) {
                        Log.e("XmppRepository", "[$cleanJid] Error during roster sync: ${e.message}")
                    }
                }

                scope.launch(Dispatchers.IO) {
                    if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                    runCatching { flushPendingBookmarkOps(session) }
                }

                session.postConnectJoinJob?.cancel()
                session.postConnectJoinJob = scope.launch(Dispatchers.IO) {
                    kotlinx.coroutines.delay(1_400L + kotlin.random.Random.nextLong(150L, 550L))
                    if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                    if (!session.smackConnectionManager.isAuthenticated()) return@launch
                    try {
                        syncServerBookmarks(cleanJid)
                    } catch (e: Exception) {
                        Log.e("XmppRepository", "[$cleanJid] Error syncing bookmarks before auto-join: ${e.message}")
                    }
                    if (session.sessionEpoch.get() != myEpoch || session.isReleased) return@launch
                    if (!session.smackConnectionManager.isAuthenticated()) return@launch
                    autoJoinConfiguredRooms(cleanJid)
                    refreshAllRoomOccupantCounts(cleanJid)
                }
            } finally {
                if (session.activeConnectJob === currentJob) {
                    session.activeConnectJob = null
                }
            }
        }
    }

    /**
     * Enables or disables an account in place (Conversations-style Switch).
     * Enabling connects this account concurrently without disturbing other active accounts;
     * disabling disconnects only this account's session while preserving all messages and config.
     */
    suspend fun setAccountEnabled(jid: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val cleanJid = normalizeBareJid(jid)
        if (cleanJid.isBlank()) return@withContext
        val entity = database.accountDao().getAccountByJidSync(cleanJid) ?: return@withContext
        val now = System.currentTimeMillis()
        database.accountDao().setAccountEnabled(cleanJid, enabled, now)

        val session = if (enabled) {
            getOrCreateSession(cleanJid, entity.toModel().copy(isActive = true, lastActiveTime = now))
        } else {
            sessions[cleanJid]
        }
        val mySeq = session?.toggleGeneration?.incrementAndGet()

        if (enabled) {
            session!!.accountToggleMutex.withLock {
                if (session.toggleGeneration.get() != mySeq) return@withContext
                val freshEntity = database.accountDao().getAccountByJidSync(cleanJid) ?: return@withContext
                if (!freshEntity.isActive) return@withContext
            }
            if (session.toggleGeneration.get() != mySeq) return@withContext
            val latestEntity = database.accountDao().getAccountByJidSync(cleanJid) ?: return@withContext
            if (!latestEntity.isActive) return@withContext
            connectAccountInternal(
                account = latestEntity.toModel().copy(isActive = true, lastActiveTime = now),
                password = LocalSecretCipher.decrypt(latestEntity.password),
                focusIfUnset = true,
                setExplicitFocus = _currentAccount.value.jid.isBlank()
            )
        } else {
            if (session != null) {
                // Immediately invalidate session and halt auto-reconnect outside mutex
                // so any in-flight connect attempt aborts right away without blocking.
                setActiveSelectedRoom(null, cleanJid)
                session.isReleased = true
                session.sessionEpoch.incrementAndGet()
                session.activeConnectJob?.cancel()
                session.activeConnectJob = null
                session.postConnectJoinJob?.cancel()
                session.postConnectJoinJob = null
                session.fallbackReconnectJob?.cancel()
                session.fallbackReconnectJob = null
                session.conflictRecoveryJob?.cancel()
                session.conflictRecoveryJob = null
                session.conflictRecoveryInProgress = false
                session.smackConnectionManager.disableAutoReconnection("account_disabled")

                session.accountToggleMutex.withLock {
                    if (session.toggleGeneration.get() != mySeq) {
                        runCatching { session.smackConnectionManager.disconnect() }
                        return@withContext
                    }
                    if (session.smackConnectionManager.isAuthenticated()) {
                        withTimeoutOrNull(1_200L) {
                            session.pushRegistrationMutex.withLock {
                                if (session.toggleGeneration.get() == mySeq) {
                                    disablePushNotificationsInternal(
                                        conn = session.smackConnectionManager.getRawConnection(),
                                        accountJid = cleanJid
                                    )
                                }
                            }
                        }
                    } else {
                        runCatching { session.smackConnectionManager.disconnect() }
                    }
                    if (session.toggleGeneration.get() != mySeq) {
                        runCatching { session.smackConnectionManager.disconnect() }
                        return@withContext
                    }
                    omemoEncryptionManager.cleanupAccount(cleanJid)
                    session.disconnectAndRelease(leaveRooms = true)
                    database.roomDao().resetGroupJoinedForAccount(cleanJid)
                }
            } else {
                database.roomDao().resetGroupJoinedForAccount(cleanJid)
            }

            if (session != null && session.toggleGeneration.get() != mySeq) return@withContext
            val latestDisabled = database.accountDao().getAccountByJidSync(cleanJid)?.isActive == false
            if (!latestDisabled) return@withContext

            if (session != null && session.toggleGeneration.get() == mySeq) {
                runCatching {
                    val savedContacts = database.contactDao().getAllContactsListForAccount(cleanJid)
                        .map { entity ->
                            entity.toModel().copy(
                                presence = UserPresence.OFFLINE,
                                statusMessage = "",
                                accountJid = cleanJid
                            )
                        }
                    if (session.toggleGeneration.get() == mySeq) {
                        session.smackRosterManager.setInitialContacts(savedContacts)
                    }
                }
            }

            if (_currentAccount.value.jid.equals(cleanJid, ignoreCase = true)) {
                val nextEnabled = database.accountDao().getEnabledAccountsSync()
                    .firstOrNull { !it.jid.equals(cleanJid, ignoreCase = true) }
                if (nextEnabled != null) {
                    focusAccount(nextEnabled.jid)
                } else {
                    val refreshed = database.accountDao().getAccountByJidSync(cleanJid)?.toModel()
                    if (refreshed != null) {
                        _currentAccount.value = refreshed
                    }
                }
            }
            if (database.accountDao().getEnabledAccountsSync().isEmpty()) {
                runCatching { connectionService.release() }
            }
            refreshAggregateConnectionStates()
            refreshAggregateRosters()
            refreshAggregatePendingSubscriptions()
            refreshAggregateOccupants()
            refreshAggregateBlockedJids()
            refreshAggregateCalls()
        }
    }

    suspend fun reconnectAccount(jid: String) = withContext(Dispatchers.IO) {
        val cleanJid = normalizeBareJid(jid)
        if (cleanJid.isBlank()) return@withContext
        val entity = database.accountDao().getAccountByJidSync(cleanJid) ?: return@withContext
        database.accountDao().setAccountEnabled(cleanJid, true, System.currentTimeMillis())
        sessions[cleanJid]?.let { session ->
            session.fallbackReconnectJob?.cancel()
            session.fallbackReconnectJob = null
            session.conflictRecoveryJob?.cancel()
            session.conflictRecoveryJob = null
            session.conflictRecoveryInProgress = false
            session.consecutiveConflictCount = 0
            if (hasNetworkConnection()) {
                session.waitingForNetwork = false
            }
            session.smackConnectionManager.clearLastError()
        }
        connectAccountInternal(
            account = entity.toModel().copy(isActive = true),
            password = LocalSecretCipher.decrypt(entity.password),
            focusIfUnset = true,
            setExplicitFocus = false,
            forceReconnect = true
        )
    }

    suspend fun focusAccount(jid: String) = withContext(Dispatchers.IO) {
        val cleanJid = normalizeBareJid(jid)
        if (cleanJid.isBlank()) return@withContext
        val entity = database.accountDao().getAccountByJidSync(cleanJid) ?: return@withContext
        val model = entity.toModel()
        _currentAccount.value = model
        omemoEncryptionManager.setActiveAccount(cleanJid)
        loadFeedStateForAccount(cleanJid)
        getOrCreateSession(cleanJid, model)
        refreshAggregateConnectionStates()
        refreshAggregateBlockedJids()
        refreshAggregateRosters()
        refreshAggregateOccupants()
        refreshAggregateCalls()
    }

    /**
     * Synchronizes server-side bookmarks (XEP-0048) with the local database for [accountJid].
     */
    suspend fun syncServerBookmarks(accountJid: String? = null): Result<Boolean> {
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isBlank()) {
            val connectedSessions = sessions.values.filter {
                it.smackConnectionManager.isConnected() && it.smackConnectionManager.isAuthenticated()
            }
            if (connectedSessions.isEmpty()) {
                return Result.failure(IllegalStateException("Akun belum terhubung ke server XMPP."))
            }
            var anyAddedNew = false
            var lastErr: Throwable? = null
            var successCount = 0
            for (sess in connectedSessions) {
                val res = runCatching { syncServerBookmarks(sess.accountJid).getOrThrow() }
                if (res.isSuccess) {
                    successCount++
                    if (res.getOrDefault(false)) {
                        anyAddedNew = true
                    }
                } else {
                    lastErr = res.exceptionOrNull()
                }
            }
            return if (successCount > 0 || anyAddedNew) {
                Result.success(anyAddedNew)
            } else {
                Result.failure(lastErr ?: IllegalStateException("Gagal sinkronisasi bookmark dari server."))
            }
        }

        val session = resolveSession(cleanAcct)
        val acct = session.accountJid
        if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
            Log.w("XmppRepository", "[$acct] Cannot sync bookmarks: Not connected/authenticated")
            return Result.failure(IllegalStateException("Akun belum terhubung ke server XMPP."))
        }

        return session.bookmarkSyncMutex.withLock {
            if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                Log.w("XmppRepository", "[$acct] Cannot sync bookmarks: Not connected/authenticated")
                return@withLock Result.failure(IllegalStateException("Akun belum terhubung ke server XMPP."))
            }

            // Flush pending offline removals & upserts before fetching server bookmarks
            flushPendingBookmarkOpsLocked(session)

            var addedNew = false
            Log.i("XmppRepository", "[$acct] Syncing server-side bookmarks (XEP-0048/XEP-0402)...")
            val result = session.smackMucManager.fetchBookmarks()
            if (result.isFailure) {
                return@withLock Result.failure(result.exceptionOrNull() ?: IllegalStateException("Gagal mengambil daftar bookmark dari server."))
            }
            val bookmarks = result.getOrDefault(emptyList())
            val stillPendingRemovals = getPendingBookmarkSet("pending_bm_del", acct)
            val stillPendingUpserts = getPendingBookmarkSet("pending_bm_upsert", acct)
            val serverRoomJids = mutableSetOf<String>()

            Log.i("XmppRepository", "[$acct] Fetched ${bookmarks.size} bookmarks from server.")
            for (bm in bookmarks) {
                val roomJid = bm.jid.toString()
                val normRoomJid = normalizeBareJid(roomJid)
                if (normRoomJid in stillPendingRemovals) {
                    continue
                }
                serverRoomJids.add(normRoomJid)
                val serverName = bm.name?.trim()?.takeIf { it.isNotBlank() }
                val name = serverName ?: roomJid.substringBefore("@")
                val serverNick = bm.nickname?.toString()?.trim()?.takeIf { it.isNotBlank() }
                val nick = serverNick ?: session.accountModel.nickname.ifBlank { session.accountModel.username }
                val serverAutoJoin = bm.isAutoJoin

                val existing = if (acct.isNotBlank()) {
                    database.roomDao().getRoomByJidForAccount(acct, roomJid)
                        ?: database.roomDao().getRoomByJidForAccount("", roomJid)
                } else {
                    database.roomDao().getRoomByJid(roomJid)
                }
                val existingConfig = if (acct.isNotBlank()) {
                    database.roomConfigDao().getRoomConfigSyncForAccount(acct, roomJid)
                        ?: database.roomConfigDao().getRoomConfigSyncForAccount("", roomJid)
                } else {
                    database.roomConfigDao().getRoomConfigSync(roomJid)
                }
                val hasLocalRecord = existing != null || existingConfig != null
                val wasLocallyBookmarked = (existing?.isBookmarked == true) || (existingConfig?.isBookmarked == true)
                val localAutoJoin = when {
                    existing != null && existingConfig != null -> existing.isAutoJoin && existingConfig.isAutoJoin
                    existingConfig != null -> existingConfig.isAutoJoin
                    existing != null -> existing.isAutoJoin
                    else -> serverAutoJoin
                }
                val recentLocal = session.recentLocalBookmarkAutoJoin[normRoomJid]
                val hasFreshLocalToggle = recentLocal != null && (System.currentTimeMillis() - recentLocal.first) < 15_000L
                val effectiveAutoJoin = when {
                    hasFreshLocalToggle -> recentLocal!!.second
                    wasLocallyBookmarked -> localAutoJoin
                    else -> serverAutoJoin
                }

                if ((!hasLocalRecord || !wasLocallyBookmarked) && effectiveAutoJoin) {
                    addedNew = true
                }

                val allowServerOverwrite = normRoomJid !in stillPendingUpserts
                saveRoomLocally(
                    session = session,
                    roomJid = roomJid,
                    roomName = name,
                    nickname = nick,
                    isBookmarked = true,
                    isAutoJoin = effectiveAutoJoin,
                    password = bm.password,
                    overwriteNameFromServer = allowServerOverwrite && serverName != null,
                    overwriteNickFromServer = allowServerOverwrite && serverNick != null,
                    overwritePasswordFromServer = allowServerOverwrite
                )

                // Only push local autojoin back if this room was actively bookmarked locally and server holds a stale value
                if ((wasLocallyBookmarked || hasFreshLocalToggle) && allowServerOverwrite && serverAutoJoin != effectiveAutoJoin &&
                    session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()
                ) {
                    session.recentLocalBookmarkAutoJoin[normRoomJid] = System.currentTimeMillis() to effectiveAutoJoin
                    val pushRes = session.smackMucManager.saveBookmark(
                        roomJid = roomJid,
                        name = existingConfig?.roomName?.takeIf { it.isNotBlank() } ?: existing?.name?.takeIf { it.isNotBlank() } ?: name,
                        nickname = existingConfig?.nickname?.takeIf { it.isNotBlank() } ?: existing?.myNickname?.takeIf { it.isNotBlank() } ?: nick,
                        password = if (allowServerOverwrite) bm.password else (LocalSecretCipher.decryptNullable(existingConfig?.password) ?: LocalSecretCipher.decryptNullable(existing?.password) ?: bm.password),
                        autoJoin = effectiveAutoJoin
                    )
                    if (pushRes.isFailure && !isBookmarkStorageUnsupportedError(pushRes.exceptionOrNull())) {
                        addPendingBookmarkOp("pending_bm_upsert", acct, roomJid)
                    } else {
                        removePendingBookmarkOp("pending_bm_upsert", acct, roomJid)
                    }
                }
                session.smackAvatarManager.getAvatar(roomJid)
            }

            Result.success(addedNew)
        }
    }

    private suspend fun saveRoomLocally(
        session: XmppAccountSession,
        roomJid: String,
        roomName: String,
        nickname: String,
        isBookmarked: Boolean,
        isAutoJoin: Boolean = true,
        password: String? = null,
        overwriteNameFromServer: Boolean = false,
        overwriteNickFromServer: Boolean = false,
        overwritePasswordFromServer: Boolean = false
    ) {
        val acct = session.accountJid
        val cleanRoomJid = normalizeBareJid(roomJid).ifBlank { roomJid.trim().substringBefore("/") }
        val normalizedPassword = password?.trim()?.takeIf { it.isNotEmpty() }
        val existingRoom = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, cleanRoomJid)
        } else {
            database.roomDao().getRoomByJid(cleanRoomJid)
        }
        val isMuc = existingRoom?.isGroupChat ?: true
        if (existingRoom != null) {
            database.roomDao().insertOrUpdateRoom(
                existingRoom.copy(
                    accountJid = acct.ifBlank { existingRoom.accountJid },
                    name = if (overwriteNameFromServer && roomName.isNotBlank()) {
                        roomName
                    } else {
                        existingRoom.name.takeIf { it.isNotBlank() } ?: roomName
                    },
                    myNickname = if (overwriteNickFromServer && nickname.isNotBlank()) {
                        nickname
                    } else {
                        existingRoom.myNickname.takeIf { it.isNotBlank() } ?: nickname
                    },
                    isBookmarked = isBookmarked,
                    isAutoJoin = isAutoJoin,
                    password = if (overwritePasswordFromServer) LocalSecretCipher.encryptNullable(normalizedPassword) else (LocalSecretCipher.encryptNullable(normalizedPassword) ?: existingRoom.password)
                )
            )
        } else {
            val newRoom = RoomEntity(
                accountJid = acct,
                jid = cleanRoomJid,
                name = roomName,
                topic = "Sinkronisasi Favorit",
                myNickname = nickname,
                occupantCount = 1,
                unreadCount = 0,
                lastMessageText = "Sinkronisasi dari server",
                lastMessageTime = System.currentTimeMillis(),
                isJoined = false,
                isBookmarked = isBookmarked,
                myRole = OccupantRole.MEMBER,
                myAffiliation = OccupantAffiliation.MEMBER,
                colorHex = randomColorForRoom(cleanRoomJid),
                password = LocalSecretCipher.encryptNullable(normalizedPassword),
                isAutoJoin = isAutoJoin,
                isGroupChat = isMuc
            )
            database.roomDao().insertOrUpdateRoom(newRoom)
        }
        roomGroupChatCache[compositeRoomKey(acct, cleanRoomJid)] = isMuc

        val existingConfig = if (acct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoomJid)
                ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoomJid)
        } else {
            database.roomConfigDao().getRoomConfigSync(cleanRoomJid)
        }
        val config = (existingConfig ?: RoomConfigEntity(
            accountJid = acct,
            roomJid = cleanRoomJid,
            roomName = roomName,
            nickname = nickname,
            isBookmarked = isBookmarked,
            isAutoJoin = isAutoJoin,
            password = LocalSecretCipher.encryptNullable(normalizedPassword),
            isGroupChat = isMuc
        )).copy(
            roomName = if (overwriteNameFromServer && roomName.isNotBlank()) {
                roomName
            } else {
                existingConfig?.roomName?.takeIf { it.isNotBlank() } ?: roomName
            },
            nickname = if (overwriteNickFromServer && nickname.isNotBlank()) {
                nickname
            } else {
                existingConfig?.nickname?.takeIf { it.isNotBlank() } ?: nickname
            },
            isBookmarked = isBookmarked,
            isAutoJoin = isAutoJoin,
            password = if (overwritePasswordFromServer) LocalSecretCipher.encryptNullable(normalizedPassword) else (LocalSecretCipher.encryptNullable(normalizedPassword) ?: existingConfig?.password)
        )
        database.roomConfigDao().insertOrUpdateConfig(config)
        roomConfigGroupChatCache[compositeRoomKey(acct, cleanRoomJid)] = isMuc
    }

    suspend fun publishProfileAvatar(bytes: ByteArray, accountJid: String? = null): Result<Unit> {
        return resolveSession(accountJid).smackAvatarManager.publishAvatar(bytes)
    }

    suspend fun updateRoomAvatar(roomJid: String, bytes: ByteArray, accountJid: String? = null): Result<Unit> {
        return resolveSession(accountJid, roomJid).smackAvatarManager.updateRoomAvatar(roomJid, bytes)
    }

    fun getRoomAvatar(roomJid: String, accountJid: String? = null): ByteArray? {
        return getAvatarForAccount(accountJid, roomJid)
    }

    fun getCachedAvatarOnlyAnySession(key: String): ByteArray? {
        val focused = focusedSessionOrNull()?.smackAvatarManager?.getCachedAvatarOnly(key)
        if (focused != null) return focused
        sessions.values.toList().forEach { session ->
            session.smackAvatarManager.getCachedAvatarOnly(key)?.let { return it }
        }
        return null
    }

    fun getAvatarForAccount(accountJid: String?, targetJid: String): ByteArray? {
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            return sessions[cleanAcct]?.smackAvatarManager?.getAvatar(targetJid)
        }
        val focused = focusedSessionOrNull()?.smackAvatarManager?.getAvatar(targetJid)
        if (focused != null) return focused
        sessions.values.toList().forEach { session ->
            session.smackAvatarManager.getCachedAvatarOnly(targetJid)?.let { return it }
        }
        return null
    }

    suspend fun registerAccount(
        username: String,
        password: String,
        domain: String,
        host: String = "",
        port: Int = 5222,
        nickname: String = "",
        email: String = "",
        useTls: Boolean = true
    ): Result<String> {
        return registrationConnectionManager.registerAccount(
            username = username,
            password = password,
            domain = domain,
            host = host,
            port = port,
            nickname = nickname,
            email = email,
            useTls = useTls
        )
    }

    suspend fun submitCaptchaAnswer(
        challenge: com.ndregil.inchat.data.network.CaptchaChallengeData,
        captchaAnswer: String,
        extraFieldValues: Map<String, String> = emptyMap()
    ): Result<String> {
        return registrationConnectionManager.submitCaptchaAnswer(challenge, captchaAnswer, extraFieldValues)
    }

    suspend fun disconnectAccount(accountJid: String, disableAutoReconnect: Boolean = true) {
        val cleanJid = normalizeBareJid(accountJid)
        if (cleanJid.isBlank()) return
        if (disableAutoReconnect) {
            runCatching {
                database.accountDao().setAccountEnabled(cleanJid, false, System.currentTimeMillis())
            }
        }
        val session = sessions[cleanJid]
        if (session != null) {
            setActiveSelectedRoom(null, cleanJid)
            session.cancelInFlightConnect()
            omemoEncryptionManager.cleanupAccount(cleanJid)
            session.disconnectAndRelease(leaveRooms = true)
        }
        try {
            database.roomDao().resetGroupJoinedForAccount(cleanJid)
        } catch (_: Exception) {}
        if (database.accountDao().getEnabledAccountsSync().isEmpty()) {
            runCatching { connectionService.release() }
        }
        refreshAggregateConnectionStates()
        refreshAggregateRosters()
        refreshAggregateOccupants()
        refreshAggregateBlockedJids()
        refreshAggregateCalls()
    }

    suspend fun disconnect() {
        setActiveSelectedRoom(null)
        sessions.keys.toList().forEach { acctKey ->
            omemoEncryptionManager.cleanupAccount(acctKey)
            sessions[acctKey]?.disconnectAndRelease(leaveRooms = true)
        }
        try {
            connectionService.release()
        } catch (_: Exception) {}
        try {
            database.roomDao().resetGroupJoined()
        } catch (_: Exception) {}
        _currentAccount.value = XmppAccount()
        refreshAggregateConnectionStates()
        refreshAggregateRosters()
        refreshAggregateOccupants()
    }

    /**
     * Conversations-style focus + ensure connected WITHOUT disconnecting other accounts.
     */
    suspend fun switchToSavedAccount(jid: String) {
        val cleanJid = normalizeBareJid(jid)
        if (cleanJid.isBlank()) return
        val targetEntity = database.accountDao().getAccountByJidSync(cleanJid) ?: return

        Log.i("XmppRepository", "Focusing saved account (preserving other active sessions): $cleanJid")
        database.accountDao().setAccountEnabled(cleanJid, true, System.currentTimeMillis())
        focusAccount(cleanJid)
        if (targetEntity.password.isNotBlank()) {
            sessions[cleanJid]?.smackConnectionManager?.clearLastError()
        }
        connectAccountInternal(
            account = targetEntity.toModel().copy(isActive = true),
            password = LocalSecretCipher.decrypt(targetEntity.password),
            focusIfUnset = true,
            setExplicitFocus = true
        )
    }

    suspend fun signOut(targetJid: String? = null) {
        val currentAcctJid = normalizeBareJid(currentAccount.value.jid)
        val cleanTarget = normalizeBareJid(targetJid ?: currentAcctJid)
        if (cleanTarget.isBlank()) return

        val isFocusedAccount = cleanTarget.equals(currentAcctJid, ignoreCase = true)
        val session = sessions.remove(cleanTarget)
        if (session != null) {
            _sessionsRevision.value += 1
            setActiveSelectedRoom(null, cleanTarget)
            session.isReleased = true
            session.sessionEpoch.incrementAndGet()
            session.activeConnectJob?.cancel()
            session.activeConnectJob = null
            if (session.smackConnectionManager.isAuthenticated()) {
                withTimeoutOrNull(3_000L) {
                    session.pushRegistrationMutex.withLock {
                        disablePushNotificationsInternal(
                            conn = session.smackConnectionManager.getRawConnection(),
                            accountJid = cleanTarget
                        )
                    }
                }
            } else {
                runCatching { session.smackConnectionManager.disconnect() }
            }
            session.disconnectAndRelease(leaveRooms = true)
        }

        omemoEncryptionManager.cleanupAccount(cleanTarget)
        omemoEncryptionManager.clearAccountData(cleanTarget)

        val remainingBeforeDelete = database.accountDao().getAllAccountsList()
            .filter { !normalizeBareJid(it.jid).equals(cleanTarget, ignoreCase = true) }
        val nextEnabled = if (isFocusedAccount) {
            remainingBeforeDelete.firstOrNull { it.isActive } ?: remainingBeforeDelete.firstOrNull()
        } else null
        if (isFocusedAccount) {
            if (nextEnabled != null) {
                focusAccount(nextEnabled.jid)
            } else {
                _currentAccount.value = XmppAccount()
            }
        }

        database.accountDao().deleteAccountByJid(cleanTarget)
        database.roomDao().clearRoomsForAccount(cleanTarget)
        database.messageDao().clearMessagesForAccount(cleanTarget)
        database.roomConfigDao().clearConfigsForAccount(cleanTarget)
        database.contactDao().clearContactsForAccount(cleanTarget)
        database.storyDao().deleteViewersForAccountStories(cleanTarget)
        database.storyDao().clearStoriesForAccount(cleanTarget)

        roomGroupChatCache.keys.removeAll { it.startsWith("$cleanTarget|") }
        roomConfigGroupChatCache.keys.removeAll { it.startsWith("$cleanTarget|") }

        if (isFocusedAccount && nextEnabled != null && nextEnabled.isActive) {
            scope.launch(Dispatchers.IO) {
                connectAccountInternal(
                    account = nextEnabled.toModel(),
                    password = LocalSecretCipher.decrypt(nextEnabled.password),
                    focusIfUnset = true,
                    setExplicitFocus = true
                )
            }
        }
        if (remainingBeforeDelete.none { it.isActive }) {
            runCatching { connectionService.release() }
        }
        refreshAggregateConnectionStates()
        refreshAggregateRosters()
        refreshAggregateOccupants()
        refreshAggregateBlockedJids()
        refreshAggregateCalls()
    }

    /**
     * Non-destructive multi-account helper: previously wiped everything, now simply ensures current sessions
     * stay alive so users can add another account alongside existing accounts.
     */
    suspend fun prepareSwitchAccount() {
        Log.i("XmppRepository", "prepareSwitchAccount: preserving active simultaneous sessions for adding another account.")
    }

    suspend fun exitApp() {
        setActiveSelectedRoom(null)
        sessions.values.toList().forEach { session ->
            session.disconnectAndRelease(leaveRooms = false)
        }
        try {
            connectionService.release()
        } catch (_: Exception) {}
        refreshAggregateConnectionStates()
    }

    private suspend fun findContactByBareJid(bareJid: String, accountJid: String? = null): RosterContact? {
        val cleanBare = bareJid.trim().substringBefore("/")
        if (cleanBare.isBlank()) return null
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            sessions[cleanAcct]?.smackRosterManager?.contacts?.value?.find {
                it.jid.trim().substringBefore("/").equals(cleanBare, ignoreCase = true)
            }?.let { return it.copy(accountJid = cleanAcct) }
            database.contactDao().getContactByJidIgnoreCaseForAccount(cleanAcct, cleanBare)?.let {
                return it.toModel()
            }
        }
        return rosterContacts.value.find {
            it.jid.trim().substringBefore("/").equals(cleanBare, ignoreCase = true)
        } ?: database.contactDao().getContactByJidIgnoreCase(cleanBare)?.toModel()
    }

    private suspend fun resolveDirectContactName(
        bareJid: String,
        stanzaNick: String? = null,
        accountJid: String? = null
    ): String {
        val cleanBare = bareJid.trim().substringBefore("/")
        if (cleanBare.isBlank()) return stanzaNick?.trim().orEmpty()
        val contact = findContactByBareJid(cleanBare, accountJid)
        val localpart = cleanBare.substringBefore("@").ifBlank { cleanBare }
        val contactDisplay = contact?.displayName?.takeIf { it.isNotBlank() }
        val cleanStanzaNick = stanzaNick?.trim()?.takeIf { it.isNotBlank() }
        return when {
            contactDisplay != null && !contactDisplay.equals(localpart, ignoreCase = true) -> contactDisplay
            cleanStanzaNick != null && !cleanStanzaNick.equals(localpart, ignoreCase = true) -> cleanStanzaNick
            contactDisplay != null -> contactDisplay
            cleanStanzaNick != null -> cleanStanzaNick
            else -> localpart
        }
    }

    private fun extractMessageNickname(
        message: org.jivesoftware.smack.packet.Message,
        cachedXml: String? = null
    ): String? {
        try {
            val nickExt = message.getExtension(org.jivesoftware.smackx.nick.packet.Nick::class.java)
            if (nickExt != null && !nickExt.name.isNullOrBlank()) {
                return nickExt.name.trim()
            }
        } catch (_: Throwable) {}
        try {
            val ext = message.extensions.firstOrNull {
                it.elementName == "nick" && it.namespace == "http://jabber.org/protocol/nick"
            }
            if (ext is org.jivesoftware.smackx.nick.packet.Nick) {
                return ext.name?.trim()?.takeIf { it.isNotBlank() }
            }
            if (ext != null) {
                val xml = cachedXml ?: message.toXML().toString()
                val match = Regex("""<nick[^>]*xmlns=['"]http://jabber\.org/protocol/nick['"][^>]*>([^<]+)</nick>""", RegexOption.IGNORE_CASE)
                    .find(xml)?.groupValues?.get(1)
                    ?: Regex("""<nick[^>]*>([^<]+)</nick>""", RegexOption.IGNORE_CASE)
                        .find(xml)?.groupValues?.get(1)
                if (!match.isNullOrBlank()) return match.trim()
            }
        } catch (_: Throwable) {}
        return null
    }

    private fun resolveDesiredCsiActive(
        session: XmppAccountSession,
        isAppInForeground: Boolean = FcmPushManager.isAppInForeground
    ): Boolean {
        val hasActiveCall = session.smackCallManager.currentCall.value
            ?.let { it.state != CallState.ENDED } == true
        return Xep0352CsiManager.resolveDesiredActive(
            isAppInForeground = isAppInForeground,
            hasActiveCall = hasActiveCall
        )
    }

    private fun setupIncomingStanzaListener(session: XmppAccountSession) {
        val conn = session.smackConnectionManager.getRawConnection() ?: return
        val acctKey = session.accountJid
        synchronized(session.listenerAttachLock) {
            if (!conn.isAuthenticated || session.lastAttachedConnection == conn) return
            session.lastAttachedConnection = conn
        }
        session.chatStateManager.attachToConnection(conn)
        session.directInviteManager.attachToConnection(conn)
        session.jingleFileTransferManager.attachToConnection(conn)
        session.smackCallManager.attachToConnection(conn)

        val filter = org.jivesoftware.smack.filter.StanzaTypeFilter(org.jivesoftware.smack.packet.Message::class.java)
        conn.addAsyncStanzaListener({ stanza ->
            val message = stanza as? org.jivesoftware.smack.packet.Message ?: return@addAsyncStanzaListener

            val receiptExt = message.getExtension("received", "urn:xmpp:receipts") as? org.jivesoftware.smackx.receipts.DeliveryReceipt
            val displayedExt = message.getExtension("displayed", "urn:xmpp:chat-markers:0") as? org.jivesoftware.smack.packet.StandardExtensionElement

            val cachedXml: String? by lazy(LazyThreadSafetyMode.NONE) {
                try {
                    message.toXML().toString()
                } catch (_: Throwable) {
                    null
                }
            }

            val receiptId = receiptExt?.id
                ?: if (message.hasExtension("received", "urn:xmpp:receipts")) {
                    val xml = cachedXml ?: ""
                    Regex("""<received[^>]*xmlns=['"]urn:xmpp:receipts['"][^>]*id=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE).find(xml)?.groupValues?.get(1)
                        ?: Regex("""<received[^>]*id=['"]([^'"]+)['"][^>]*xmlns=['"]urn:xmpp:receipts['"]""", RegexOption.IGNORE_CASE).find(xml)?.groupValues?.get(1)
                } else null

            val markerFromBare = message.from?.asBareJid()?.toString().orEmpty()
            val canApplyMarker = markerFromBare.isNotBlank() &&
                message.type != org.jivesoftware.smack.packet.Message.Type.groupchat &&
                !session.blockedContactsManager.isBlocked(markerFromBare)

            if (!receiptId.isNullOrBlank() && canApplyMarker) {
                scope.launch(Dispatchers.IO) {
                    try {
                        if (acctKey.isNotBlank()) {
                            database.messageDao().updateMineMessageStatusForRoomForAccount(acctKey, markerFromBare, receiptId, DeliveryStatus.DELIVERED)
                        } else {
                            database.messageDao().updateMineMessageStatusForRoom(markerFromBare, receiptId, DeliveryStatus.DELIVERED)
                        }
                    } catch (e: Exception) {
                        Log.e("XmppRepository", "[$acctKey] Failed to update receipt status: ${e.message}")
                    }
                }
            }

            val displayedId = displayedExt?.getAttributeValue("id")
                ?: if (message.hasExtension("displayed", "urn:xmpp:chat-markers:0")) {
                    Regex("""<displayed[^>]*id=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE).find(cachedXml ?: "")?.groupValues?.get(1)
                } else null
            if (!displayedId.isNullOrBlank() && canApplyMarker) {
                scope.launch(Dispatchers.IO) {
                    try {
                        if (acctKey.isNotBlank()) {
                            database.messageDao().updateMineMessageStatusForRoomForAccount(acctKey, markerFromBare, displayedId, DeliveryStatus.READ)
                        } else {
                            database.messageDao().updateMineMessageStatusForRoom(markerFromBare, displayedId, DeliveryStatus.READ)
                        }
                    } catch (e: Exception) {
                        Log.e("XmppRepository", "[$acctKey] Failed to update chat marker status: ${e.message}")
                    }
                }
            }

            // Handle incoming XMPP PEP PubSub Feed events (urn:inchat:feed)
            val pepFeedEvent = try {
                org.jivesoftware.smackx.pubsub.EventElement.from(message)
            } catch (_: Exception) { null }
            if (pepFeedEvent != null) {
                val eventFromBare = message.from?.asBareJid()?.toString().orEmpty()
                val ownBareForPep = normalizeBareJid(acctKey.ifBlank { session.accountModel.jid })
                val isOwnPepEvent = eventFromBare.isBlank() ||
                    (ownBareForPep.isNotBlank() && eventFromBare.equals(ownBareForPep, ignoreCase = true))
                if (isOwnPepEvent) {
                    val bookmarkUpdate = com.ndregil.inchat.data.network.Xep0402BookmarksManager.parsePepEvent(pepFeedEvent)
                    if (bookmarkUpdate != null) {
                        com.ndregil.inchat.data.network.Xep0402BookmarksManager.markSupported(conn, explicitXep0402 = true)
                        scope.launch(Dispatchers.IO) {
                            session.bookmarkSyncMutex.withLock {
                                try {
                                    val pendingUpserts = getPendingBookmarkSet("pending_bm_upsert", acctKey)
                                    val pendingDels = getPendingBookmarkSet("pending_bm_del", acctKey)
                                    val filteredRetracted = mutableListOf<String>()
                                    val filteredUpdated = mutableListOf<org.jivesoftware.smackx.bookmarks.BookmarkedConference>()

                                    bookmarkUpdate.retractedJids.forEach { retractedJid ->
                                        val cleanRetracted = normalizeBareJid(retractedJid)
                                        if (cleanRetracted.isNotBlank() && cleanRetracted !in pendingUpserts) {
                                            filteredRetracted.add(cleanRetracted)
                                            if (acctKey.isNotBlank()) {
                                                database.roomDao().updateBookmarkForAccount(acctKey, cleanRetracted, false)
                                                database.roomDao().updateAutoJoinForAccount(acctKey, cleanRetracted, false)
                                                database.roomConfigDao().updateBookmarkForAccount(acctKey, cleanRetracted, false)
                                                database.roomConfigDao().updateAutoJoinForAccount(acctKey, cleanRetracted, false)
                                                database.roomDao().updateBookmarkForAccount("", cleanRetracted, false)
                                                database.roomDao().updateAutoJoinForAccount("", cleanRetracted, false)
                                                database.roomConfigDao().updateBookmarkForAccount("", cleanRetracted, false)
                                                database.roomConfigDao().updateAutoJoinForAccount("", cleanRetracted, false)
                                            } else {
                                                database.roomDao().updateBookmark(cleanRetracted, false)
                                                database.roomDao().updateAutoJoin(cleanRetracted, false)
                                                database.roomConfigDao().updateBookmark(cleanRetracted, false)
                                                database.roomConfigDao().updateAutoJoin(cleanRetracted, false)
                                            }
                                        }
                                    }
                                    val nowMs = System.currentTimeMillis()
                                    bookmarkUpdate.updated.forEach { bm ->
                                        val roomJid = bm.jid.toString()
                                        val normRoom = normalizeBareJid(roomJid)
                                        if (normRoom in pendingDels || normRoom in pendingUpserts) {
                                            Log.i("XmppRepository", "[$acctKey] Skipping PEP bookmark update for $normRoom due to pending local op")
                                            return@forEach
                                        }
                                        val recentLocal = session.recentLocalBookmarkAutoJoin[normRoom]
                                        val effectiveAutoJoin = if (recentLocal != null && (nowMs - recentLocal.first) < 15_000L && bm.isAutoJoin != recentLocal.second) {
                                            Log.i("XmppRepository", "[$acctKey] Preserving recent local autoJoin=${recentLocal.second} for $normRoom against stale PEP event (${bm.isAutoJoin})")
                                            recentLocal.second
                                        } else {
                                            bm.isAutoJoin
                                        }
                                        val effectiveBm = if (effectiveAutoJoin == bm.isAutoJoin) {
                                            bm
                                        } else {
                                            com.ndregil.inchat.data.network.Xep0402BookmarksManager.createBookmarkedConference(
                                                bm.name,
                                                bm.jid,
                                                effectiveAutoJoin,
                                                bm.nickname,
                                                bm.password
                                            )
                                        }
                                        filteredUpdated.add(effectiveBm)
                                        val serverName = bm.name?.trim()?.takeIf { it.isNotBlank() } ?: roomJid.substringBefore("@")
                                        val serverNick = bm.nickname?.toString()?.trim()?.takeIf { it.isNotBlank() }
                                            ?: session.accountModel.nickname.ifBlank { session.accountModel.username }
                                        saveRoomLocally(
                                            session = session,
                                            roomJid = roomJid,
                                            roomName = serverName,
                                            nickname = serverNick,
                                            isBookmarked = true,
                                            isAutoJoin = effectiveAutoJoin,
                                            password = bm.password,
                                            overwriteNameFromServer = true,
                                            overwriteNickFromServer = true,
                                            overwritePasswordFromServer = true
                                        )
                                    }
                                    if (filteredUpdated.isNotEmpty() || filteredRetracted.isNotEmpty()) {
                                        session.smackMucManager.applyPepBookmarkUpdate(
                                            com.ndregil.inchat.data.network.Xep0402BookmarksManager.BookmarkPepUpdate(
                                                updated = filteredUpdated,
                                                retractedJids = filteredRetracted
                                            )
                                        )
                                    }
                                    Log.i("XmppRepository", "[$acctKey] Applied real-time XEP-0402 PEP bookmark update (updated=${filteredUpdated.size}, retracted=${filteredRetracted.size})")
                                } catch (e: Exception) {
                                    Log.w("XmppRepository", "[$acctKey] Failed applying XEP-0402 PEP bookmark update: ${e.message}")
                                }
                            }
                        }
                        return@addAsyncStanzaListener
                    }
                }
                if (session.blockedContactsManager.isBlocked(eventFromBare)) {
                    Log.i("XmppRepository", "[$acctKey] Ignored PEP feed event from blocked contact: $eventFromBare")
                    return@addAsyncStanzaListener
                }
                val incomingPosts = pubSubFeedManager.parseIncomingPepEvent(pepFeedEvent, eventFromBare)
                if (incomingPosts.isNotEmpty()) {
                    scope.launch(Dispatchers.IO) {
                        val myBare = acctKey.ifBlank { normalizeBareJid(session.accountModel.jid) }
                        val cutoff24h = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                        val merged = (_pepFeedPosts.value + incomingPosts)
                            .distinctBy { it.id }
                            .sortedByDescending { it.timestamp }
                        _pepFeedPosts.value = merged
                        incomingPosts.forEach { post ->
                            if (post.timestamp >= cutoff24h) {
                                val storyType = when (post.mediaType) {
                                    com.ndregil.inchat.ui.model.FeedMediaType.IMAGE -> com.ndregil.inchat.data.model.StoryMediaType.IMAGE
                                    com.ndregil.inchat.ui.model.FeedMediaType.VIDEO -> com.ndregil.inchat.data.model.StoryMediaType.VIDEO
                                    else -> com.ndregil.inchat.data.model.StoryMediaType.TEXT
                                }
                                val entity = com.ndregil.inchat.data.local.entity.StoryEntity(
                                    accountJid = acctKey,
                                    id = post.id,
                                    senderJid = post.authorJid,
                                    senderName = post.authorName,
                                    text = post.text,
                                    mediaUrl = post.mediaUrl,
                                    mediaType = storyType.name,
                                    backgroundColorHex = post.backgroundColorHex ?: "#0284C7",
                                    timestamp = post.timestamp,
                                    isMine = post.authorJid.equals(myBare, ignoreCase = true),
                                    isViewed = post.authorJid.equals(myBare, ignoreCase = true)
                                )
                                database.storyDao().insertOrUpdateStory(entity)
                            }
                        }
                    }
                    return@addAsyncStanzaListener
                }
            }

            val omemoLegacyExt = message.getExtension<org.jivesoftware.smack.packet.ExtensionElement>(
                "encrypted",
                "eu.siacs.conversations.axolotl"
            )
            val omemo2Ext = message.getExtension<org.jivesoftware.smack.packet.ExtensionElement>(
                "encrypted",
                "urn:xmpp:omemo:2"
            )
            val hasOmemoLegacy = omemoLegacyExt != null
            val hasOmemo2 = omemo2Ext != null
            val hasOmemo = hasOmemoLegacy || hasOmemo2
            val isOmemoLegacyKeyTransport = (omemoLegacyExt as? org.jivesoftware.smackx.omemo.element.OmemoElement)?.isKeyTransportElement == true
            val isOmemo2KeyTransport = if (omemo2Ext != null) {
                val omemo2Xml = try {
                    omemo2Ext.toXML(null as org.jivesoftware.smack.packet.XmlEnvironment?).toString()
                } catch (_: Throwable) {
                    cachedXml.orEmpty()
                }
                !omemo2Xml.contains("<payload", ignoreCase = true)
            } else false
            val isOmemoKeyTransport = isOmemoLegacyKeyTransport || isOmemo2KeyTransport
            val hasOpenPgp = message.hasExtension("openpgp", "urn:xmpp:openpgp:0")
            val preParsedOobUrl = if (message.hasExtension("x", "jabber:x:oob")) {
                val xml = cachedXml ?: ""
                Regex("""<x[^>]*xmlns=['"]jabber:x:oob['"][^>]*>\s*<url>([^<]+)</url>""", RegexOption.IGNORE_CASE)
                    .find(xml)?.groupValues?.get(1)?.trim()
            } else null

            if (hasOmemo && isOmemoKeyTransport && message.body.isNullOrBlank()) {
                return@addAsyncStanzaListener
            }

            var isOmemoDecryptPlaceholder = false
            var bodyText = message.body
            if (bodyText.isNullOrBlank()) {
                if (!preParsedOobUrl.isNullOrBlank()) {
                    bodyText = preParsedOobUrl
                } else if (hasOmemo) {
                    isOmemoDecryptPlaceholder = true
                    bodyText = ""
                } else if (hasOpenPgp) {
                    bodyText = "🔒 [Pesan Terenkripsi OpenPGP]"
                } else {
                    return@addAsyncStanzaListener
                }
            }

            val fromJid = message.from ?: return@addAsyncStanzaListener
            val fromStr = fromJid.toString()
            val fromBareJid = fromJid.asBareJid().toString()
            val myJid = session.accountModel.jid.ifBlank { acctKey }
            val myBareJid = normalizeBareJid(myJid)

            if (fromBareJid.equals(myBareJid, ignoreCase = true) && fromStr.equals(conn.user?.toString(), ignoreCase = true)) {
                return@addAsyncStanzaListener
            }

            if (message.type == org.jivesoftware.smack.packet.Message.Type.groupchat) {
                return@addAsyncStanzaListener
            }

            if (session.blockedContactsManager.isBlocked(fromBareJid)) {
                Log.i("XmppRepository", "[$acctKey] Ignored incoming stanza from blocked contact: $fromBareJid")
                return@addAsyncStanzaListener
            }

            val stanzaId = message.stanzaId
            val trimmedBody = bodyText.trim()
            val isInternalControl = isInternalControlPayload(message.subject, trimmedBody)

            if (isInternalControl) {
                if (fromBareJid.equals(myBareJid, ignoreCase = true)) {
                    return@addAsyncStanzaListener
                }
                if (!stanzaId.isNullOrBlank()) {
                    val alreadySeen = synchronized(session.processedStanzaIdsLock) {
                        if (session.processedStanzaIds.containsKey(stanzaId)) {
                            true
                        } else {
                            session.processedStanzaIds[stanzaId] = true
                            false
                        }
                    }
                    if (alreadySeen) return@addAsyncStanzaListener
                }

                if (message.subject.equals("INCHAT_STORY", ignoreCase = true) || trimmedBody.startsWith("[STORY_UPDATE]")) {
                    val jsonStr = trimmedBody.removePrefix("[STORY_UPDATE]").trim()
                    scope.launch(Dispatchers.IO) {
                        try {
                            val json = org.json.JSONObject(jsonStr)
                            val storyId = json.optString("id", java.util.UUID.randomUUID().toString())
                            val senderName = json.optString("senderName", fromBareJid.substringBefore("@"))
                            val text = json.optString("text", "")
                            val mediaUrl = json.optString("mediaUrl", "").takeIf { it.isNotBlank() }
                            val mediaType = json.optString("mediaType", "TEXT")
                            val bgColor = json.optString("bgColor", "#0284C7")
                            val timestamp = json.optLong("timestamp", System.currentTimeMillis())

                            val storyEntity = com.ndregil.inchat.data.local.entity.StoryEntity(
                                accountJid = acctKey,
                                id = storyId,
                                senderJid = fromBareJid,
                                senderName = senderName,
                                text = text,
                                mediaUrl = mediaUrl,
                                mediaType = mediaType,
                                backgroundColorHex = bgColor,
                                timestamp = timestamp,
                                isMine = false,
                                isViewed = false
                            )
                            database.storyDao().insertOrUpdateStory(storyEntity)
                            Log.i("XmppRepository", "[$acctKey] Saved incoming story update from $fromBareJid")
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctKey] Failed to parse incoming story update: ${e.message}")
                        }
                    }
                    return@addAsyncStanzaListener
                }

                if (message.subject.equals("INCHAT_STORY_VIEW", ignoreCase = true) || trimmedBody.startsWith("[STORY_VIEWED]")) {
                    val jsonStr = trimmedBody.removePrefix("[STORY_VIEWED]").trim()
                    scope.launch(Dispatchers.IO) {
                        try {
                            val json = org.json.JSONObject(jsonStr)
                            val storyId = json.optString("storyId", "").trim()
                            if (storyId.isBlank()) return@launch

                            val myStory = if (acctKey.isNotBlank()) {
                                database.storyDao().getMyStoryByIdForAccount(acctKey, storyId)
                            } else {
                                database.storyDao().getMyStoryById(storyId)
                            }
                            if (myStory == null || !myStory.isMine) {
                                Log.w("XmppRepository", "[$acctKey] Ignored story view notification: story $storyId unknown or not mine.")
                                return@launch
                            }

                            val rawViewerJid = json.optString("viewerJid", "").ifBlank { fromBareJid }
                            val normalizedViewerJid = rawViewerJid.trim().substringBefore("/").lowercase()
                            if (normalizedViewerJid.isBlank() ||
                                (myBareJid.isNotBlank() && normalizedViewerJid.equals(myBareJid, ignoreCase = true))
                            ) {
                                return@launch
                            }
                            val contactMatch = findContactByBareJid(normalizedViewerJid, acctKey)
                            val viewerName = contactMatch?.displayName?.takeIf { it.isNotBlank() }
                                ?: contactMatch?.name?.takeIf { it.isNotBlank() }
                                ?: json.optString("viewerName", "").takeIf { it.isNotBlank() }
                                ?: normalizedViewerJid.substringBefore("@")
                            val timestamp = json.optLong("timestamp", System.currentTimeMillis())

                            val viewerEntity = com.ndregil.inchat.data.local.entity.StoryViewerEntity(
                                id = "${storyId}_${normalizedViewerJid}",
                                storyId = storyId,
                                viewerJid = normalizedViewerJid,
                                viewerName = viewerName,
                                viewedAt = timestamp
                            )
                            database.storyDao().insertOrUpdateViewer(viewerEntity)
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctKey] Failed to parse incoming story view notification: ${e.message}")
                        }
                    }
                    return@addAsyncStanzaListener
                }

                if (message.subject.equals("INCHAT_FEED_COMMENT", ignoreCase = true) || trimmedBody.startsWith("[FEED_COMMENT]")) {
                    val jsonStr = trimmedBody.removePrefix("[FEED_COMMENT]").trim()
                    scope.launch(Dispatchers.IO) {
                        try {
                            val json = org.json.JSONObject(jsonStr)
                            val postId = json.optString("postId", "").trim()
                            val commentId = json.optString("commentId", java.util.UUID.randomUUID().toString())
                            val text = json.optString("text", "").trim()
                            val mediaUrl = json.optString("mediaUrl", "").takeIf { it.isNotBlank() }
                            val mediaType = runCatching {
                                com.ndregil.inchat.ui.model.FeedMediaType.valueOf(json.optString("mediaType", "TEXT"))
                            }.getOrDefault(com.ndregil.inchat.ui.model.FeedMediaType.TEXT)
                            val fileName = json.optString("fileName", "").takeIf { it.isNotBlank() }
                            val fileMimeType = json.optString("fileMimeType", "").takeIf { it.isNotBlank() }
                            val parentCommentId = json.optString("parentCommentId", "").takeIf { it.isNotBlank() }
                            val replyToAuthorName = json.optString("replyToAuthorName", "").takeIf { it.isNotBlank() }
                            val timestamp = json.optLong("timestamp", System.currentTimeMillis())
                            if (postId.isBlank() || (text.isBlank() && mediaUrl == null)) return@launch

                            val contactMatch = findContactByBareJid(fromBareJid, acctKey)
                            val authorName = contactMatch?.displayName?.takeIf { it.isNotBlank() }
                                ?: json.optString("authorName", "").takeIf { it.isNotBlank() }
                                ?: fromBareJid.substringBefore("@")
                            val resolvedMediaType = if (mediaUrl != null && mediaType == com.ndregil.inchat.ui.model.FeedMediaType.TEXT) {
                                when {
                                    com.ndregil.inchat.util.MediaUrlUtils.isKnownVideoUrl(mediaUrl, fileMimeType) ->
                                        com.ndregil.inchat.ui.model.FeedMediaType.VIDEO
                                    com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(mediaUrl, fileMimeType) ->
                                        com.ndregil.inchat.ui.model.FeedMediaType.IMAGE
                                    else -> com.ndregil.inchat.ui.model.FeedMediaType.FILE
                                }
                            } else {
                                mediaType
                            }
                            val comment = com.ndregil.inchat.ui.model.FeedComment(
                                id = commentId,
                                authorJid = fromBareJid,
                                authorName = authorName,
                                text = text,
                                timestamp = timestamp,
                                mediaUrl = mediaUrl,
                                mediaType = resolvedMediaType,
                                fileName = fileName,
                                fileMimeType = fileMimeType,
                                parentCommentId = parentCommentId,
                                replyToAuthorName = replyToAuthorName
                            )
                            val currentMap = pubSubFeedManager.loadInteractions(acctKey).toMutableMap()
                            val existing = currentMap[postId] ?: com.ndregil.inchat.data.network.FeedEngagement()
                            if (existing.comments.none { it.id == comment.id }) {
                                currentMap[postId] = existing.copy(comments = existing.comments + comment)
                                pubSubFeedManager.saveInteractions(acctKey, currentMap)
                                if (currentAccount.value.jid.equals(acctKey, ignoreCase = true)) {
                                    _feedInteractions.value = currentMap
                                }

                                try {
                                    val strings = getAppStrings(currentAppLanguage)
                                    val commentPreview = text.ifBlank {
                                        when (resolvedMediaType) {
                                            com.ndregil.inchat.ui.model.FeedMediaType.IMAGE -> "📷"
                                            com.ndregil.inchat.ui.model.FeedMediaType.VIDEO -> "🎥"
                                            com.ndregil.inchat.ui.model.FeedMediaType.FILE -> fileName ?: "📎"
                                            else -> ""
                                        }
                                    }
                                    val notifBody = if (commentPreview.isNotBlank()) {
                                        String.format(strings.feedCommentNotifBody, commentPreview)
                                    } else {
                                        String.format(strings.feedCommentNotifBody, "").trimEnd(':', ' ')
                                    }
                                    FcmPushManager.showFeedNotification(
                                        context = context,
                                        eventKey = "feed_comment:$postId:$fromBareJid",
                                        messageId = commentId,
                                        senderJid = fromBareJid,
                                        senderName = authorName,
                                        bodyText = notifBody,
                                        timestamp = timestamp,
                                        postId = postId,
                                        commentId = commentId,
                                        openComments = true,
                                        feedType = com.ndregil.inchat.data.network.fcm.FeedNotificationType.COMMENT
                                    )
                                } catch (_: Exception) {}
                            }
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctKey] Failed to parse incoming feed comment: ${e.message}")
                        }
                    }
                    return@addAsyncStanzaListener
                }

                if (message.subject.equals("INCHAT_FEED_COMMENT_LIKE", ignoreCase = true) || trimmedBody.startsWith("[FEED_COMMENT_LIKE]")) {
                    val jsonStr = trimmedBody.removePrefix("[FEED_COMMENT_LIKE]").trim()
                    scope.launch(Dispatchers.IO) {
                        try {
                            val json = org.json.JSONObject(jsonStr)
                            val postId = json.optString("postId", "").trim()
                            val commentId = json.optString("commentId", "").trim()
                            val liked = json.optBoolean("liked", true)
                            val timestamp = json.optLong("timestamp", System.currentTimeMillis())
                            if (postId.isBlank() || commentId.isBlank()) return@launch
                            val currentMap = pubSubFeedManager.loadInteractions(acctKey).toMutableMap()
                            val existing = currentMap[postId]
                            if (existing != null) {
                                val updatedComments = existing.comments.map { c ->
                                    if (c.id == commentId) {
                                        val updatedCount = if (liked) c.likesCount + 1 else (c.likesCount - 1).coerceAtLeast(0)
                                        c.copy(likesCount = updatedCount)
                                    } else c
                                }
                                currentMap[postId] = existing.copy(comments = updatedComments)
                                pubSubFeedManager.saveInteractions(acctKey, currentMap)
                                if (currentAccount.value.jid.equals(acctKey, ignoreCase = true)) {
                                    _feedInteractions.value = currentMap
                                }
                            }

                            if (liked) {
                                try {
                                    val strings = getAppStrings(currentAppLanguage)
                                    val contactMatch = findContactByBareJid(fromBareJid, acctKey)
                                    val authorName = contactMatch?.displayName?.takeIf { it.isNotBlank() } ?: fromBareJid.substringBefore("@")
                                    val msgId = stanzaId?.takeIf { it.isNotBlank() }
                                        ?: "feed_clike_${postId}_${commentId}_${fromBareJid}_${timestamp / 5_000L}"
                                    FcmPushManager.showFeedNotification(
                                        context = context,
                                        eventKey = "feed_comment_like:$postId:$fromBareJid",
                                        messageId = msgId,
                                        senderJid = fromBareJid,
                                        senderName = authorName,
                                        bodyText = strings.feedCommentLikeNotif,
                                        timestamp = timestamp,
                                        postId = postId,
                                        commentId = commentId,
                                        openComments = true,
                                        feedType = com.ndregil.inchat.data.network.fcm.FeedNotificationType.COMMENT_LIKE
                                    )
                                } catch (_: Exception) {}
                            }
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctKey] Failed to parse incoming feed comment like: ${e.message}")
                        }
                    }
                    return@addAsyncStanzaListener
                }

                if (message.subject.equals("INCHAT_FEED_LIKE", ignoreCase = true) || trimmedBody.startsWith("[FEED_LIKE]")) {
                    val jsonStr = trimmedBody.removePrefix("[FEED_LIKE]").trim()
                    scope.launch(Dispatchers.IO) {
                        try {
                            val json = org.json.JSONObject(jsonStr)
                            val postId = json.optString("postId", "").trim()
                            val liked = json.optBoolean("liked", true)
                            val timestamp = json.optLong("timestamp", System.currentTimeMillis())
                            if (postId.isBlank()) return@launch
                            val currentMap = pubSubFeedManager.loadInteractions(acctKey).toMutableMap()
                            val existing = currentMap[postId] ?: com.ndregil.inchat.data.network.FeedEngagement()
                            val updatedCount = if (liked) existing.likesCount + 1 else (existing.likesCount - 1).coerceAtLeast(0)
                            currentMap[postId] = existing.copy(likesCount = updatedCount)
                            pubSubFeedManager.saveInteractions(acctKey, currentMap)
                            if (currentAccount.value.jid.equals(acctKey, ignoreCase = true)) {
                                _feedInteractions.value = currentMap
                            }

                            if (liked) {
                                try {
                                    val strings = getAppStrings(currentAppLanguage)
                                    val contactMatch = findContactByBareJid(fromBareJid, acctKey)
                                    val authorName = contactMatch?.displayName?.takeIf { it.isNotBlank() } ?: fromBareJid.substringBefore("@")
                                    val msgId = stanzaId?.takeIf { it.isNotBlank() }
                                        ?: "feed_like_${postId}_${fromBareJid}_${timestamp / 5_000L}"
                                    FcmPushManager.showFeedNotification(
                                        context = context,
                                        eventKey = "feed_like:$postId:$fromBareJid",
                                        messageId = msgId,
                                        senderJid = fromBareJid,
                                        senderName = authorName,
                                        bodyText = strings.feedPostLikeNotif,
                                        timestamp = timestamp,
                                        postId = postId,
                                        openComments = false,
                                        feedType = com.ndregil.inchat.data.network.fcm.FeedNotificationType.POST_LIKE
                                    )
                                } catch (_: Exception) {}
                            }
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acctKey] Failed to parse incoming feed like: ${e.message}")
                        }
                    }
                    return@addAsyncStanzaListener
                }

                return@addAsyncStanzaListener
            }

            if (hasOmemoLegacy && !isMucJid(fromBareJid, acctKey)) {
                if (!isOmemoKeyTransport && !stanzaId.isNullOrBlank() && !fromBareJid.equals(myBareJid, ignoreCase = true)) {
                    scope.launch(Dispatchers.IO) {
                        kotlinx.coroutines.delay(3500L)
                        val existing = if (acctKey.isNotBlank()) {
                            database.messageDao().getMessageByIdSyncForAccount(acctKey, stanzaId)
                        } else {
                            database.messageDao().getMessageByIdSync(stanzaId)
                        }
                        if (existing == null) {
                            val cleanBare = fromBareJid.substringBefore("/").trim()
                            val contactMatch = findContactByBareJid(cleanBare, acctKey)
                            val msgNick = extractMessageNickname(message, cachedXml)
                            val fallbackNick = resolveDirectContactName(cleanBare, msgNick, acctKey)
                            val fallbackMsg = XmppMessage(
                                accountJid = acctKey,
                                id = stanzaId,
                                roomJid = fromBareJid,
                                senderNickname = fallbackNick,
                                senderJid = fromStr,
                                avatarKey = fromStr,
                                senderClientCaps = contactMatch?.clientCaps?.takeIf { it.hasClientInfo() }
                                    ?: ClientRegistryManager.getCachedCaps(fromStr)
                                    ?: ClientRegistryManager.getCachedCaps(cleanBare)
                                    ?: com.ndregil.inchat.data.model.ClientCaps.resolveFor("", fromStr),
                                body = "",
                                timestamp = org.jivesoftware.smackx.delay.DelayInformationManager.getDelayInformation(message)?.stamp?.time
                                    ?: System.currentTimeMillis(),
                                isMine = false,
                                messageType = MessageType.OMEMO_DECRYPT_FAILED,
                                status = DeliveryStatus.DELIVERED,
                                isEncrypted = false,
                                stanzaId = stanzaId
                            )
                            Log.w("XmppRepository", "[$acctKey] OMEMO decryption timeout/failure for stanza $stanzaId from $fromBareJid; inserting fallback notice.")
                            processIncomingMessage(fallbackMsg, acctKey)
                        }
                    }
                }
                return@addAsyncStanzaListener
            }

            if (!stanzaId.isNullOrBlank()) {
                val alreadySeen = synchronized(session.processedStanzaIdsLock) {
                    if (session.processedStanzaIds.containsKey(stanzaId)) {
                        true
                    } else {
                        session.processedStanzaIds[stanzaId] = true
                        false
                    }
                }
                if (alreadySeen) return@addAsyncStanzaListener
            }

            val resourcePart = (fromJid as? org.jxmpp.jid.FullJid)?.resourcepart?.toString()
                ?: fromStr.substringAfterLast("/").takeIf { fromStr.contains("/") && !it.equals(fromBareJid, ignoreCase = true) }

            scope.launch(Dispatchers.IO) {
                try {
                    val urls = com.ndregil.inchat.util.MediaUrlUtils.extractUrls(bodyText)
                    val bodyImageUrl = urls.firstOrNull { com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(it) }

                    val oobUrl = if (message.hasExtension("x", "jabber:x:oob")) {
                        val xml = cachedXml ?: message.toXML().toString()
                        Regex("""<x[^>]*xmlns=['"]jabber:x:oob['"][^>]*>\s*<url>([^<]+)</url>""", RegexOption.IGNORE_CASE)
                            .find(xml)?.groupValues?.get(1)?.trim()
                    } else null
                    val isOobImage = oobUrl != null && com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(oobUrl)

                    val isVoice = bodyText.contains("🎤 Pesan Suara", ignoreCase = true) ||
                        bodyText.contains("🎤 Voice", ignoreCase = true) ||
                        (bodyText.trimStart().startsWith("🎤") && urls.isNotEmpty()) ||
                        urls.any { com.ndregil.inchat.util.MediaUrlUtils.isVoiceOrAudioUrl(it) }

                    val isImage = isOobImage || bodyImageUrl != null
                    val isFile = isImage || oobUrl != null

                    val fileUrl = oobUrl ?: bodyImageUrl ?: if (isVoice) urls.firstOrNull() else null
                    val inferredFileName = if (isFile && !fileUrl.isNullOrBlank()) {
                        fileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                            .takeIf { it.isNotBlank() } ?: "Lampiran"
                    } else null
                    val inferredFileMime = when {
                        isImage -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferImageMimeType(it) } ?: "image/*"
                        isVoice -> "audio/mp4"
                        isFile -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferFileMimeType(it) } ?: "application/octet-stream"
                        else -> null
                    }

                    val voiceDuration = if (isVoice) {
                        val durationMatch = Regex("\\((\\d+)[a-zA-Z]{0,5}\\)").find(bodyText)
                        durationMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
                    } else null

                    val delayInfo = DelayInformationManager.getDelayInformation(message)
                    val stanzaTimestamp = delayInfo?.stamp?.time ?: System.currentTimeMillis()
                    val isDelayedHistory = delayInfo != null
                    val rawStanzaId = stanzaId?.trim()?.ifBlank { null }

                    val roomEntity = if (acctKey.isNotBlank()) {
                        database.roomDao().getRoomByJidForAccount(acctKey, fromBareJid)
                    } else {
                        database.roomDao().getRoomByJid(fromBareJid)
                    }
                    val isMucContext = session.smackMucManager.isRoomJoined(fromBareJid) ||
                        session.smackMucManager.isRoomInActiveMucs(fromBareJid) ||
                        (roomEntity?.isGroupChat == true) ||
                        message.type == org.jivesoftware.smack.packet.Message.Type.groupchat ||
                        detectMucJidWithSource(fromBareJid, allowNetworkDisco = true, accountJid = acctKey).first

                    if (isMucContext && !fromBareJid.equals(myBareJid, ignoreCase = true)) {
                        val roomJid = fromBareJid
                        val senderNick = resourcePart ?: fromStr.substringAfterLast("/").takeIf { it.isNotBlank() } ?: fromBareJid.substringBefore("@")
                        val myRoomNick = roomEntity?.myNickname ?: session.accountModel.nickname

                        if (senderNick.equals(myRoomNick, ignoreCase = true)) return@launch

                        val cachedCaps = session.smackMucManager.getOccupantCaps(roomJid, senderNick)
                        val serverMsgId = try {
                            org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(message)?.id?.trim()?.ifBlank { null }
                        } catch (_: Throwable) {
                            null
                        }

                        val xmppMsg = XmppMessage(
                            accountJid = acctKey,
                            id = rawStanzaId ?: java.util.UUID.randomUUID().toString(),
                            roomJid = roomJid,
                            senderNickname = senderNick,
                            senderJid = fromStr,
                            avatarKey = fromStr,
                            senderClientCaps = cachedCaps
                                ?: ClientRegistryManager.getCachedCaps(fromStr)
                                ?: com.ndregil.inchat.data.model.ClientCaps.resolveFor("", fromStr),
                            body = bodyText,
                            timestamp = stanzaTimestamp,
                            isMine = false,
                            messageType = when {
                                isOmemoDecryptPlaceholder -> MessageType.OMEMO_DECRYPT_FAILED
                                isVoice -> MessageType.VOICE
                                isFile -> MessageType.FILE
                                else -> MessageType.WHISPER
                            },
                            status = DeliveryStatus.DELIVERED,
                            recipientNickname = myRoomNick,
                            fileUrl = fileUrl,
                            fileMimeType = inferredFileMime,
                            fileName = inferredFileName,
                            voiceDurationSeconds = voiceDuration,
                            isHistory = isDelayedHistory,
                            serverMsgId = serverMsgId,
                            stanzaId = rawStanzaId
                        )

                        Log.i("XmppRepository", "[$acctKey] Received WHISPER from '$senderNick' in room [$roomJid]: $bodyText (isImage=$isImage)")
                        processIncomingMessage(xmppMsg, acctKey)
                        return@launch
                    }

                    val isSentByMe = fromBareJid.equals(myBareJid, ignoreCase = true)
                    val targetRoomJid = if (isSentByMe) {
                        message.to?.asBareJid()?.toString()
                    } else {
                        fromBareJid
                    }

                    if (targetRoomJid == null || targetRoomJid.equals(myBareJid, ignoreCase = true)) {
                        return@launch
                    }

                    val cleanTargetBareJid = targetRoomJid.substringBefore("/").trim()
                    val replaceTargetId = com.ndregil.inchat.data.network.MucMessageListener.extractReplaceId(message)
                    if (!replaceTargetId.isNullOrBlank() && !isOmemoDecryptPlaceholder && !hasOpenPgp) {
                        applyIncomingMessageCorrection(
                            session = session,
                            roomJid = if (isMucContext) targetRoomJid else cleanTargetBareJid,
                            senderJid = if (isSentByMe) myJid else fromStr,
                            senderNickname = if (isMucContext) (resourcePart ?: "") else "",
                            isMineSender = isSentByMe,
                            originalId = replaceTargetId,
                            newBody = bodyText,
                            correctionTimestamp = stanzaTimestamp
                        )
                        return@launch
                    }
                    val contactMatch = findContactByBareJid(cleanTargetBareJid, acctKey)
                    val msgNick = if (isSentByMe) null else extractMessageNickname(message, cachedXml)
                    val senderNick = if (isSentByMe) {
                        session.accountModel.nickname.ifBlank { session.accountModel.username }
                    } else {
                        resolveDirectContactName(cleanTargetBareJid, msgNick, acctKey)
                    }

                    val cachedCaps = if (isMucContext) {
                        session.smackMucManager.getOccupantCaps(targetRoomJid, senderNick)
                    } else {
                        contactMatch?.clientCaps?.takeIf { it.hasClientInfo() }
                    }

                    val serverMsgId = try {
                        org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(message)?.id?.trim()?.ifBlank { null }
                    } catch (_: Throwable) {
                        null
                    }

                    val parsedDirectReply = if (!isOmemoDecryptPlaceholder) {
                        com.ndregil.inchat.data.network.Xep0461ReplyHelper.parseReplyFromMessage(message, bodyText)
                    } else {
                        com.ndregil.inchat.data.network.Xep0461ReplyHelper.ParsedReply(null, null, null, null, bodyText)
                    }
                    val directCleanBody = if (parsedDirectReply.replyToMessageId != null) {
                        parsedDirectReply.cleanBody.ifBlank { oobUrl ?: bodyText }
                    } else {
                        bodyText
                    }
                    val directUrls = if (parsedDirectReply.replyToMessageId != null) {
                        com.ndregil.inchat.util.MediaUrlUtils.extractUrls(directCleanBody)
                    } else urls
                    val directBodyImageUrl = directUrls.firstOrNull { com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(it) }
                    val directIsVoice = directCleanBody.contains("🎤 Pesan Suara", ignoreCase = true) ||
                        directCleanBody.contains("🎤 Voice", ignoreCase = true) ||
                        (directCleanBody.trimStart().startsWith("🎤") && directUrls.isNotEmpty()) ||
                        directUrls.any { com.ndregil.inchat.util.MediaUrlUtils.isVoiceOrAudioUrl(it) }
                    val directIsImage = isOobImage || directBodyImageUrl != null
                    val directIsFile = directIsImage || oobUrl != null
                    val directFileUrl = oobUrl ?: directBodyImageUrl ?: if (directIsVoice) directUrls.firstOrNull() else null
                    val directFileName = if (directIsFile && !directFileUrl.isNullOrBlank()) {
                        directFileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                            .takeIf { it.isNotBlank() } ?: "Lampiran"
                    } else null
                    val directFileMime = when {
                        directIsImage -> directFileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferImageMimeType(it) } ?: "image/*"
                        directIsVoice -> "audio/mp4"
                        directIsFile -> directFileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferFileMimeType(it) } ?: "application/octet-stream"
                        else -> null
                    }
                    val directVoiceDuration = if (directIsVoice) {
                        Regex("\\((\\d+)[a-zA-Z]{0,5}\\)").find(directCleanBody)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
                    } else null

                    val effectiveSenderJid = if (isSentByMe) myJid else fromStr
                    val xmppMsg = XmppMessage(
                        accountJid = acctKey,
                        id = rawStanzaId ?: java.util.UUID.randomUUID().toString(),
                        roomJid = targetRoomJid,
                        senderNickname = senderNick,
                        senderJid = effectiveSenderJid,
                        avatarKey = effectiveSenderJid,
                        senderClientCaps = if (isSentByMe) {
                            buildOwnClientCaps(acctKey)
                        } else {
                            cachedCaps?.takeIf { it.hasClientInfo() }
                                ?: ClientRegistryManager.getCachedCaps(effectiveSenderJid)
                                ?: ClientRegistryManager.getCachedCaps(cleanTargetBareJid)
                                ?: com.ndregil.inchat.data.model.ClientCaps.resolveFor("", effectiveSenderJid)
                        },
                        body = directCleanBody,
                        timestamp = stanzaTimestamp,
                        isMine = isSentByMe,
                        messageType = when {
                            isOmemoDecryptPlaceholder -> MessageType.OMEMO_DECRYPT_FAILED
                            directIsVoice -> MessageType.VOICE
                            directIsFile -> MessageType.FILE
                            else -> MessageType.CHAT
                        },
                        status = if (isSentByMe) DeliveryStatus.SENT else DeliveryStatus.DELIVERED,
                        replyToMessageId = parsedDirectReply.replyToMessageId,
                        replyToSender = parsedDirectReply.replyToSender,
                        replyToText = parsedDirectReply.replyToText,
                        fileUrl = directFileUrl,
                        fileMimeType = directFileMime,
                        fileName = directFileName,
                        voiceDurationSeconds = directVoiceDuration,
                        isHistory = false,
                        serverMsgId = serverMsgId,
                        stanzaId = rawStanzaId
                    )

                    Log.i("XmppRepository", "[$acctKey] Received 1-on-1 direct message (isMine=$isSentByMe) for [$targetRoomJid]: $directCleanBody (isImage=$directIsImage)")
                    processIncomingMessage(xmppMsg, acctKey)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("XmppRepository", "[$acctKey] Error handling incoming stanza from $fromStr: ${e.message}", e)
                }
            }
        }, filter)

        Log.i("XmppRepository", "[$acctKey] StanzaListener attached to connection ${conn.user} for direct messages & whispers")
    }

    private fun handleIncomingCarbonMessage(
        session: XmppAccountSession,
        direction: org.jivesoftware.smackx.carbons.packet.CarbonExtension.Direction,
        carbonMessage: org.jivesoftware.smack.packet.Message
    ) {
        val acctKey = session.accountJid
        if (carbonMessage.type == org.jivesoftware.smack.packet.Message.Type.groupchat) return
        // OMEMO carbon copies are decrypted and routed by OmemoEncryptionManager.onOmemoCarbonCopyReceived
        if (carbonMessage.hasExtension("encrypted", "eu.siacs.conversations.axolotl") ||
            carbonMessage.hasExtension("encrypted", "urn:xmpp:omemo:2")
        ) {
            return
        }
        val isSentByMe = direction == org.jivesoftware.smackx.carbons.packet.CarbonExtension.Direction.sent
        val myJid = session.accountModel.jid.ifBlank { acctKey }
        val myBareJid = normalizeBareJid(myJid)
        val targetRoomJid = if (isSentByMe) {
            carbonMessage.to?.asBareJid()?.toString()
        } else {
            carbonMessage.from?.asBareJid()?.toString()
        }?.trim()?.takeIf { it.isNotBlank() } ?: return
        if (targetRoomJid.equals(myBareJid, ignoreCase = true)) return
        if (!isSentByMe && session.blockedContactsManager.isBlocked(targetRoomJid)) return

        val rawOobUrl = if (carbonMessage.hasExtension("x", "jabber:x:oob")) {
            val xml = try { carbonMessage.toXML().toString() } catch (_: Throwable) { "" }
            Regex("""<x[^>]*xmlns=['"]jabber:x:oob['"][^>]*>\s*<url>([^<]+)</url>""", RegexOption.IGNORE_CASE)
                .find(xml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
        } else null
        val rawBody = carbonMessage.body?.takeIf { it.isNotBlank() } ?: rawOobUrl ?: return
        if (isInternalControlPayload(carbonMessage.subject, rawBody.trim())) return

        val rawStanzaId = carbonMessage.stanzaId?.trim()?.ifBlank { null }
        val serverMsgId = try {
            org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(carbonMessage)?.id?.trim()?.ifBlank { null }
        } catch (_: Throwable) {
            null
        }
        val dedupId = rawStanzaId ?: serverMsgId?.let { "mam_$it" }
        if (!dedupId.isNullOrBlank()) {
            val alreadySeen = synchronized(session.processedStanzaIdsLock) {
                if (session.processedStanzaIds.containsKey(dedupId)) {
                    true
                } else {
                    session.processedStanzaIds[dedupId] = true
                    false
                }
            }
            if (alreadySeen) return
        }

        scope.launch(Dispatchers.IO) {
            try {
                val parsedReply = com.ndregil.inchat.data.network.Xep0461ReplyHelper.parseReplyFromMessage(carbonMessage, rawBody)
                val cleanBody = if (parsedReply.replyToMessageId != null) {
                    parsedReply.cleanBody.ifBlank { rawOobUrl ?: rawBody }
                } else rawBody
                val urls = com.ndregil.inchat.util.MediaUrlUtils.extractUrls(cleanBody)
                val bodyImageUrl = urls.firstOrNull { com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(it) }
                val isOobImage = rawOobUrl != null && com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(rawOobUrl)
                val isVoice = cleanBody.contains("🎤 Pesan Suara", ignoreCase = true) ||
                    cleanBody.contains("🎤 Voice", ignoreCase = true) ||
                    (cleanBody.trimStart().startsWith("🎤") && urls.isNotEmpty()) ||
                    urls.any { com.ndregil.inchat.util.MediaUrlUtils.isVoiceOrAudioUrl(it) }
                val isImage = isOobImage || bodyImageUrl != null
                val isFile = isImage || rawOobUrl != null
                val fileUrl = rawOobUrl ?: bodyImageUrl ?: if (isVoice) urls.firstOrNull() else null
                val inferredFileName = if (isFile && !fileUrl.isNullOrBlank()) {
                    fileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                        .takeIf { it.isNotBlank() } ?: "Lampiran"
                } else null
                val voiceDuration = if (isVoice) {
                    Regex("\\((\\d+)[a-zA-Z]{0,5}\\)").find(cleanBody)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
                } else null

                val cleanTargetBare = targetRoomJid.substringBefore("/").trim()
                val contactMatch = findContactByBareJid(cleanTargetBare, acctKey)
                val msgNick = if (isSentByMe) null else extractMessageNickname(carbonMessage)
                val senderNick = if (isSentByMe) {
                    session.accountModel.nickname.ifBlank { session.accountModel.username }
                } else {
                    resolveDirectContactName(cleanTargetBare, msgNick, acctKey)
                }
                val effectiveSenderJid = if (isSentByMe) myJid else (carbonMessage.from?.toString() ?: targetRoomJid)
                val timestamp = DelayInformationManager.getDelayInformation(carbonMessage)?.stamp?.time
                    ?: System.currentTimeMillis()
                val xmppMsg = XmppMessage(
                    accountJid = acctKey,
                    id = dedupId ?: "carbon_${timestamp}_${targetRoomJid.hashCode()}_${cleanBody.hashCode()}",
                    roomJid = targetRoomJid,
                    senderNickname = senderNick,
                    senderJid = effectiveSenderJid,
                    avatarKey = effectiveSenderJid,
                    senderClientCaps = if (isSentByMe) {
                        buildOwnClientCaps(acctKey)
                    } else {
                        contactMatch?.clientCaps?.takeIf { it.hasClientInfo() }
                            ?: ClientRegistryManager.getCachedCaps(effectiveSenderJid)
                            ?: ClientRegistryManager.getCachedCaps(cleanTargetBare)
                            ?: com.ndregil.inchat.data.model.ClientCaps.resolveFor("", effectiveSenderJid)
                    },
                    body = cleanBody,
                    timestamp = timestamp,
                    isMine = isSentByMe,
                    messageType = when {
                        isVoice -> MessageType.VOICE
                        isFile -> MessageType.FILE
                        else -> MessageType.CHAT
                    },
                    status = if (isSentByMe) DeliveryStatus.SENT else DeliveryStatus.DELIVERED,
                    replyToMessageId = parsedReply.replyToMessageId,
                    replyToSender = parsedReply.replyToSender,
                    replyToText = parsedReply.replyToText,
                    fileUrl = fileUrl,
                    fileMimeType = when {
                        isImage -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferImageMimeType(it) } ?: "image/*"
                        isVoice -> "audio/mp4"
                        isFile -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferFileMimeType(it) } ?: "application/octet-stream"
                        else -> null
                    },
                    fileName = inferredFileName,
                    voiceDurationSeconds = voiceDuration,
                    isHistory = false,
                    serverMsgId = serverMsgId,
                    stanzaId = rawStanzaId
                )
                Log.i("XmppRepository", "[$acctKey] Received XEP-0280 carbon ($direction) for [$targetRoomJid]")
                processIncomingMessage(xmppMsg, acctKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acctKey] Failed handling XEP-0280 carbon: ${e.message}", e)
            }
        }
    }

    private fun setupReceiptListener(session: XmppAccountSession, connection: org.jivesoftware.smack.XMPPConnection) {
        val acctKey = session.accountJid
        synchronized(session.listenerAttachLock) {
            if (session.lastAttachedReceiptConnection == connection) return
            session.lastAttachedReceiptConnection = connection
        }
        val receiptManager = org.jivesoftware.smackx.receipts.DeliveryReceiptManager.getInstanceFor(connection)
        receiptManager.addReceiptReceivedListener { fromJid, _, receiptId, _ ->
            val receiptRoomBare = fromJid?.asBareJid()?.toString().orEmpty()
            if (receiptRoomBare.isBlank() || session.blockedContactsManager.isBlocked(receiptRoomBare)) {
                return@addReceiptReceivedListener
            }
            Log.d("XmppRepository", "[$acctKey] Received delivery receipt for message $receiptId from $fromJid")
            scope.launch {
                try {
                    if (acctKey.isNotBlank()) {
                        database.messageDao().updateMineMessageStatusForRoomForAccount(acctKey, receiptRoomBare, receiptId, DeliveryStatus.DELIVERED)
                    } else {
                        database.messageDao().updateMineMessageStatusForRoom(receiptRoomBare, receiptId, DeliveryStatus.DELIVERED)
                    }
                } catch (e: Exception) {
                    Log.e("XmppRepository", "[$acctKey] Failed to update message status on receipt: ${e.message}")
                }
            }
        }
    }

    private suspend fun processIncomingMessage(msg: XmppMessage, accountJid: String = msg.accountJid) {
        if (!showRoomPresenceMessages && isPresenceEventType(msg.messageType)) {
            return
        }
        val acct = normalizeBareJid(accountJid.ifBlank { msg.accountJid }).ifBlank {
            resolveAccountForRoom(msg.roomJid, null)
        }
        val session = resolveSession(acct, msg.roomJid)
        session.incomingMessageMutex.withLock {
            try {
                if (isInternalControlPayload(null, msg.body)) {
                    Log.d("XmppRepository", "[$acct] Blocked internal control payload from entering chat DB (room=${msg.roomJid})")
                    return@withLock
                }
                val roomLookup = if (acct.isNotBlank()) {
                    database.roomDao().getRoomByJidForAccount(acct, msg.roomJid)
                } else {
                    database.roomDao().getRoomByJid(msg.roomJid)
                }
                val canonicalRoomJid = roomLookup?.jid ?: msg.roomJid.trim()
                val isGroupRoom = roomLookup?.isGroupChat ?: isMucJid(canonicalRoomJid, acct)

                val senderBare = msg.senderJid.trim().substringBefore("/").ifBlank { canonicalRoomJid.substringBefore("/") }
                if (!msg.isMine && (session.blockedContactsManager.isBlocked(senderBare) || (!isGroupRoom && session.blockedContactsManager.isBlocked(canonicalRoomJid)))) {
                    Log.i("XmppRepository", "[$acct] Dropped incoming message from blocked contact: $senderBare (room: $canonicalRoomJid)")
                    return@withLock
                }

                val byId = if (msg.id.isNotBlank()) {
                    if (acct.isNotBlank()) database.messageDao().getMessageByIdSyncForAccount(acct, msg.id)
                    else database.messageDao().getMessageByIdSync(msg.id)
                } else null
                val msgStanzaId = msg.stanzaId
                val msgServerId = msg.serverMsgId
                val byExplicitStanzaId = if (byId == null && !msgStanzaId.isNullOrBlank() && msgStanzaId != msg.id) {
                    if (acct.isNotBlank()) database.messageDao().getMessageByIdSyncForAccount(acct, msgStanzaId)
                    else database.messageDao().getMessageByIdSync(msgStanzaId)
                } else null
                val byServerId = if (byId == null && byExplicitStanzaId == null && !msgServerId.isNullOrBlank()) {
                    if (acct.isNotBlank()) database.messageDao().getMessageByServerIdSyncForAccount(acct, canonicalRoomJid, msgServerId)
                    else database.messageDao().getMessageByServerIdSync(canonicalRoomJid, msgServerId)
                } else null
                val existingById = byId ?: byExplicitStanzaId ?: byServerId
                if (existingById != null) {
                    if ((!existingById.isEncrypted ||
                            existingById.messageType == MessageType.OMEMO_DECRYPT_FAILED ||
                            OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(existingById.messageType, existingById.body)) &&
                        msg.isEncrypted &&
                        msg.messageType != MessageType.OMEMO_DECRYPT_FAILED &&
                        !existingById.isMine
                    ) {
                        val updatedEntity = msg.copy(
                            accountJid = acct,
                            id = existingById.id,
                            roomJid = canonicalRoomJid,
                            timestamp = existingById.timestamp.takeIf { it > 0L } ?: msg.timestamp
                        ).toEntity(acct)
                        val previewText = when (updatedEntity.messageType) {
                            MessageType.FILE -> "[Berkas] ${updatedEntity.fileName ?: "Lampiran"}"
                            MessageType.VOICE -> "[Pesan Suara]"
                            else -> updatedEntity.body
                        }
                        database.messageDao().upsertMessage(updatedEntity)
                        if (acct.isNotBlank()) {
                            database.roomDao().updateLastMessageForAccount(acct, canonicalRoomJid, previewText, updatedEntity.timestamp, 0)
                        } else {
                            database.roomDao().updateLastMessage(canonicalRoomJid, previewText, updatedEntity.timestamp, 0)
                        }
                        Log.i("XmppRepository", "[$acct] Updated placeholder OMEMO message ${existingById.id} with decrypted plaintext")
                        return@withLock
                    }
                    if (!msgServerId.isNullOrBlank() && existingById.serverMsgId.isNullOrBlank()) {
                        if (acct.isNotBlank()) {
                            database.messageDao().updateServerMsgIdIfAbsentForAccount(acct, existingById.id, msgServerId)
                        } else {
                            database.messageDao().updateServerMsgIdIfAbsent(existingById.id, msgServerId)
                        }
                    }
                    if (existingById.isMine && existingById.status == DeliveryStatus.SENDING) {
                        if (acct.isNotBlank()) {
                            database.messageDao().updateMessageStatusForAccount(acct, existingById.id, DeliveryStatus.SENT)
                        } else {
                            database.messageDao().updateMessageStatus(existingById.id, DeliveryStatus.SENT)
                        }
                    }
                    return@withLock
                }

                val liveMucNick = session.smackMucManager.getMultiUserChat(canonicalRoomJid)?.nickname?.toString()
                val storedRoomNick = roomLookup?.myNickname
                val effectiveIsMine = msg.isMine || (
                    isGroupRoom && (
                        (!liveMucNick.isNullOrBlank() && msg.senderNickname.equals(liveMucNick, ignoreCase = true)) ||
                        (!storedRoomNick.isNullOrBlank() && msg.senderNickname.equals(storedRoomNick, ignoreCase = true))
                    )
                )

                val withCaps = when {
                    effectiveIsMine -> msg.copy(senderClientCaps = buildOwnClientCaps(acct))
                    !msg.senderClientCaps.hasClientInfo() -> {
                        val mucCaps = if (isMucJid(canonicalRoomJid, acct) && msg.senderNickname.isNotBlank()) {
                            session.smackMucManager.getOccupantCaps(canonicalRoomJid, msg.senderNickname)
                                ?: ClientRegistryManager.getCachedCaps("$canonicalRoomJid/${msg.senderNickname}")
                        } else null
                        val cached = mucCaps?.takeIf { it.hasClientInfo() }
                            ?: ClientRegistryManager.getCachedCaps(msg.senderJid)
                        if (cached != null) msg.copy(senderClientCaps = cached) else msg
                    }
                    else -> msg
                }

                val finalMsg = withCaps.copy(
                    accountJid = acct,
                    roomJid = canonicalRoomJid,
                    isMine = effectiveIsMine
                )

                val hasExplicitId = !finalMsg.serverMsgId.isNullOrBlank() || !finalMsg.stanzaId.isNullOrBlank()
                if (!hasExplicitId && finalMsg.messageType != MessageType.OMEMO_DECRYPT_FAILED) {
                    val contentDedupWindowMs = 5_000L
                    if (finalMsg.isMine) {
                        val recentMine = if (acct.isNotBlank()) {
                            database.messageDao().findRecentOutgoingMessageForAccount(acct, finalMsg.roomJid, finalMsg.body)
                        } else {
                            database.messageDao().findRecentOutgoingMessage(finalMsg.roomJid, finalMsg.body)
                        }
                        if (recentMine != null && kotlin.math.abs(recentMine.timestamp - finalMsg.timestamp) < contentDedupWindowMs) {
                            if (recentMine.status == DeliveryStatus.SENDING) {
                                if (acct.isNotBlank()) database.messageDao().updateMessageStatusForAccount(acct, recentMine.id, DeliveryStatus.SENT)
                                else database.messageDao().updateMessageStatus(recentMine.id, DeliveryStatus.SENT)
                            }
                            return@withLock
                        }

                        val finalFileUrl = finalMsg.fileUrl
                        if (!finalFileUrl.isNullOrBlank()) {
                            val recentByUrl = if (acct.isNotBlank()) {
                                database.messageDao().findRecentOutgoingByFileUrlForAccount(acct, finalMsg.roomJid, finalFileUrl)
                            } else {
                                database.messageDao().findRecentOutgoingByFileUrl(finalMsg.roomJid, finalFileUrl)
                            }
                            if (recentByUrl != null && kotlin.math.abs(recentByUrl.timestamp - finalMsg.timestamp) < contentDedupWindowMs) {
                                if (recentByUrl.status == DeliveryStatus.SENDING) {
                                    if (acct.isNotBlank()) database.messageDao().updateMessageStatusForAccount(acct, recentByUrl.id, DeliveryStatus.SENT)
                                    else database.messageDao().updateMessageStatus(recentByUrl.id, DeliveryStatus.SENT)
                                }
                                return@withLock
                            }
                        }

                        val latestMine = if (acct.isNotBlank()) {
                            database.messageDao().findLatestMineMessageForAccount(acct, finalMsg.roomJid)
                        } else {
                            database.messageDao().findLatestMineMessage(finalMsg.roomJid)
                        }
                        if (latestMine != null && kotlin.math.abs(latestMine.timestamp - finalMsg.timestamp) < contentDedupWindowMs &&
                            (latestMine.body.trim() == finalMsg.body.trim() || latestMine.translatedBody?.trim() == finalMsg.body.trim())
                        ) {
                            if (latestMine.status == DeliveryStatus.SENDING) {
                                if (acct.isNotBlank()) database.messageDao().updateMessageStatusForAccount(acct, latestMine.id, DeliveryStatus.SENT)
                                else database.messageDao().updateMessageStatus(latestMine.id, DeliveryStatus.SENT)
                            }
                            return@withLock
                        }
                    }

                    val existing = if (acct.isNotBlank()) {
                        database.messageDao().findRecentMessageForAccount(acct, finalMsg.roomJid, finalMsg.body, finalMsg.isMine)
                    } else {
                        database.messageDao().findRecentMessage(finalMsg.roomJid, finalMsg.body, finalMsg.isMine)
                    }
                    if (existing != null && kotlin.math.abs(existing.timestamp - finalMsg.timestamp) < contentDedupWindowMs) {
                        return@withLock
                    }
                }

                if (!finalMsg.isMine && hasExplicitId) {
                    val fcmPlaceholder = if (acct.isNotBlank()) {
                        database.messageDao().findFcmPlaceholderMessageForAccount(
                            accountJid = acct,
                            roomJid = finalMsg.roomJid,
                            body = finalMsg.body,
                            timestamp = finalMsg.timestamp,
                            windowMs = 60_000L
                        )
                    } else {
                        database.messageDao().findFcmPlaceholderMessage(
                            roomJid = finalMsg.roomJid,
                            body = finalMsg.body,
                            timestamp = finalMsg.timestamp,
                            windowMs = 60_000L
                        )
                    }
                    if (fcmPlaceholder != null) {
                        val canonicalId = finalMsg.id.takeIf { it.isNotBlank() && !it.startsWith("fcm_") }
                            ?: finalMsg.stanzaId?.takeIf { it.isNotBlank() }
                            ?: finalMsg.serverMsgId?.takeIf { it.isNotBlank() }
                            ?: fcmPlaceholder.id
                        val canonicalServerMsgId = finalMsg.serverMsgId ?: finalMsg.stanzaId ?: fcmPlaceholder.serverMsgId
                        database.withTransaction {
                            if (canonicalId != fcmPlaceholder.id) {
                                if (acct.isNotBlank()) {
                                    database.messageDao().upgradeFcmMessageIdsForAccount(acct, fcmPlaceholder.id, canonicalId, canonicalServerMsgId)
                                } else {
                                    database.messageDao().upgradeFcmMessageIds(fcmPlaceholder.id, canonicalId, canonicalServerMsgId)
                                }
                            }
                            database.messageDao().upsertMessage(
                                finalMsg.copy(
                                    accountJid = acct,
                                    id = canonicalId,
                                    serverMsgId = canonicalServerMsgId,
                                    translatedBody = fcmPlaceholder.translatedBody ?: finalMsg.translatedBody,
                                    translationLanguage = fcmPlaceholder.translationLanguage ?: finalMsg.translationLanguage
                                ).toEntity(acct)
                            )
                        }
                        return@withLock
                    }
                }

                val existingRoom = if (acct.isNotBlank()) {
                    database.roomDao().getRoomByJidForAccount(acct, finalMsg.roomJid)
                } else {
                    database.roomDao().getRoomByJid(finalMsg.roomJid)
                }
                if (existingRoom == null) {
                    val isGroup = finalMsg.messageType == MessageType.GROUPCHAT ||
                        detectMucJidWithSource(finalMsg.roomJid, allowNetworkDisco = false, accountJid = acct).first
                    val existingCfgAutoJoin = if (isGroup) {
                        val cfg = if (acct.isNotBlank()) {
                            database.roomConfigDao().getRoomConfigSyncForAccount(acct, finalMsg.roomJid)
                        } else {
                            database.roomConfigDao().getRoomConfigSync(finalMsg.roomJid)
                        }
                        cfg?.isAutoJoin ?: false
                    } else false
                    val defaultName = if (isGroup) "# " + finalMsg.roomJid.substringBefore("@") else finalMsg.senderNickname.ifBlank { finalMsg.roomJid.substringBefore("@") }
                    val newRoom = RoomEntity(
                        accountJid = acct,
                        jid = finalMsg.roomJid,
                        name = defaultName,
                        topic = if (isGroup) AppRes.str(context, "default_room_topic_muc") else AppRes.str(context, "default_room_topic_direct"),
                        myNickname = session.accountModel.nickname.ifBlank { session.accountModel.username },
                        occupantCount = if (isGroup) 1 else 2,
                        unreadCount = 0,
                        lastMessageText = "",
                        lastMessageTime = finalMsg.timestamp,
                        isJoined = if (isGroup) session.smackMucManager.isRoomJoined(finalMsg.roomJid) else true,
                        isBookmarked = false,
                        myRole = if (isGroup) OccupantRole.PARTICIPANT else OccupantRole.NONE,
                        myAffiliation = if (isGroup) OccupantAffiliation.MEMBER else OccupantAffiliation.NONE,
                        colorHex = randomColorForRoom(finalMsg.roomJid),
                        isAutoJoin = existingCfgAutoJoin,
                        isGroupChat = isGroup
                    )
                    database.roomDao().insertOrUpdateRoom(newRoom)
                    roomGroupChatCache[compositeRoomKey(acct, finalMsg.roomJid)] = isGroup
                } else if (!existingRoom.isGroupChat && !finalMsg.isMine && finalMsg.senderNickname.isNotBlank()) {
                    val rawLocalpart = existingRoom.jid.substringBefore("@")
                    val resolvedName = finalMsg.senderNickname
                    if ((existingRoom.name.isBlank() || existingRoom.name.equals(rawLocalpart, ignoreCase = true)) &&
                        existingRoom.name != resolvedName &&
                        !resolvedName.equals(rawLocalpart, ignoreCase = true)
                    ) {
                        database.roomDao().updateRoomNameForAccount(acct, existingRoom.jid, resolvedName)
                    }
                }

                database.messageDao().insertMessage(finalMsg.toEntity(acct))
                if (!finalMsg.isHistory && !finalMsg.isMine && finalMsg.messageType == MessageType.WHISPER) {
                    _liveIncomingWhispers.tryEmit(finalMsg.copy(accountJid = acct))
                }

                if (!finalMsg.isMine && finalMsg.body.isNotBlank() &&
                    !OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(finalMsg.messageType, finalMsg.body) &&
                    finalMsg.messageType != MessageType.FILE &&
                    finalMsg.messageType != MessageType.VOICE &&
                    finalMsg.messageType != MessageType.CALL_SIGNALLING &&
                    finalMsg.messageType != MessageType.SYSTEM_JOIN &&
                    finalMsg.messageType != MessageType.SYSTEM_LEAVE
                ) {
                    scope.launch(Dispatchers.IO) {
                        try {
                            val prefs = translationPreferences.first()
                            val isGroup = isMucJid(finalMsg.roomJid, acct)
                            val shouldTranslate = prefs.isAutoTranslateEnabled &&
                                if (isGroup) prefs.translateRooms else prefs.translateContacts

                            if (shouldTranslate) {
                                val targetLang = prefs.targetLanguageCode
                                val flightKey = "${acct}|${finalMsg.id}:$targetLang"
                                if (translationInFlight.add(flightKey)) {
                                    try {
                                        autoTranslateSemaphore.withPermit {
                                            val translated = translationService.translateText(finalMsg.body, targetLang)
                                            translationAttempted["${acct}|${finalMsg.id}"] = targetLang
                                            if (!translated.isNullOrBlank()) {
                                                database.messageDao().updateMessageTranslationForAccount(acct, finalMsg.id, translated, targetLang)
                                            }
                                        }
                                    } finally {
                                        translationInFlight.remove(flightKey)
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acct] Auto-translate error: ${e.message}")
                        }
                    }
                }

                val lastText = formatRoomPreviewText(
                    messageType = finalMsg.messageType,
                    body = finalMsg.body,
                    fileName = finalMsg.fileName,
                    senderNickname = finalMsg.senderNickname
                )

                val isPresenceEvent = isPresenceEventType(finalMsg.messageType)
                val isNonMessageEvent = isNonMessageEventType(finalMsg.messageType)

                val viewedRoomJid = FcmPushManager.activeRoomJid
                val viewedAccountJid = FcmPushManager.activeAccountJid
                val matchesActiveRoom = !viewedRoomJid.isNullOrBlank() &&
                    viewedRoomJid.trim().substringBefore("/").equals(
                        finalMsg.roomJid.trim().substringBefore("/"),
                        ignoreCase = true
                    )
                val matchesActiveAccount = viewedAccountJid.isNullOrBlank() ||
                    acct.isBlank() ||
                    viewedAccountJid.equals(acct, ignoreCase = true)
                val isViewingActiveRoom = FcmPushManager.isAppInForeground && matchesActiveRoom && matchesActiveAccount

                val unreadIncrement = if (finalMsg.isMine || finalMsg.isHistory || isNonMessageEvent || isViewingActiveRoom) 0 else 1
                if (isViewingActiveRoom && unreadIncrement == 0 && !finalMsg.isMine && !finalMsg.isHistory && !isNonMessageEvent) {
                    FcmPushManager.clearRoomNotificationHistory(context, finalMsg.roomJid, acct)
                }

                // Presence events (join/leave/status) stay in the room chat feed when enabled,
                // but must never affect the room list preview, timestamp, or unread badge count.
                val shouldUpdateRoomPreview = !isPresenceEvent &&
                    finalMsg.messageType != MessageType.CALL_SIGNALLING

                if (shouldUpdateRoomPreview) {
                    val updatedRows = if (acct.isNotBlank()) {
                        database.roomDao().updateLastMessageForAccount(acct, finalMsg.roomJid, lastText, finalMsg.timestamp, unreadIncrement)
                    } else {
                        database.roomDao().updateLastMessage(finalMsg.roomJid, lastText, finalMsg.timestamp, unreadIncrement)
                    }
                    if (updatedRows == 0 && unreadIncrement > 0 && !isNonMessageEvent) {
                        if (acct.isNotBlank()) {
                            database.roomDao().incrementUnreadCountForAccount(acct, finalMsg.roomJid, unreadIncrement)
                        } else {
                            database.roomDao().incrementUnreadCount(finalMsg.roomJid, unreadIncrement)
                        }
                    }
                } else if (unreadIncrement > 0 && !isNonMessageEvent) {
                    if (acct.isNotBlank()) {
                        database.roomDao().incrementUnreadCountForAccount(acct, finalMsg.roomJid, unreadIncrement)
                    } else {
                        database.roomDao().incrementUnreadCount(finalMsg.roomJid, unreadIncrement)
                    }
                }

                if (!finalMsg.isMine && !finalMsg.isHistory &&
                    finalMsg.messageType != MessageType.SYSTEM_JOIN &&
                    finalMsg.messageType != MessageType.SYSTEM_LEAVE &&
                    finalMsg.messageType != MessageType.SYSTEM_STATUS &&
                    finalMsg.messageType != MessageType.SYSTEM_TOPIC &&
                    (finalMsg.body.isNotBlank() || !finalMsg.fileName.isNullOrBlank())
                ) {
                    val msgAgeMs = System.currentTimeMillis() - finalMsg.timestamp
                    val isRecent = msgAgeMs < 30_000L || (!isGroupRoom && msgAgeMs < 24 * 60 * 60 * 1000L)
                    if (isRecent) {
                        FcmPushManager.ensureInitialized(context)
                        val roomConfig = if (acct.isNotBlank()) {
                            database.roomConfigDao().getRoomConfigSyncForAccount(acct, finalMsg.roomJid)
                        } else {
                            database.roomConfigDao().getRoomConfigSync(finalMsg.roomJid)
                        }
                        val notificationMode = roomConfig?.notificationMode ?: 0
                        val isWhisper = finalMsg.messageType == MessageType.WHISPER
                        val isDirect = finalMsg.messageType == MessageType.CHAT || !isMucJid(finalMsg.roomJid, acct)
                        val isOmemo = finalMsg.isEncrypted || finalMsg.messageType == MessageType.OMEMO_DECRYPT_FAILED

                        val roomNick = existingRoom?.myNickname?.takeIf { it.isNotBlank() }
                            ?: roomConfig?.nickname?.takeIf { it.isNotBlank() }
                        val isMentionByBody = MentionDetector.detect(
                            body = finalMsg.body,
                            roomNickname = roomNick,
                            account = session.accountModel
                        )
                        val replySender = finalMsg.replyToSender
                        val isMentionByReplySender = !replySender.isNullOrBlank() && MentionDetector.detect(
                            body = replySender,
                            roomNickname = roomNick,
                            account = session.accountModel
                        )
                        val replyMsgId = finalMsg.replyToMessageId
                        val isReplyToMyMessage = if (!replyMsgId.isNullOrBlank()) {
                            val parentMsg = if (acct.isNotBlank()) {
                                database.messageDao().getMessageByServerIdSyncForAccount(acct, finalMsg.roomJid, replyMsgId)
                                    ?: database.messageDao().getMessageByIdSyncForAccount(acct, replyMsgId)
                            } else {
                                database.messageDao().getMessageByServerIdSync(finalMsg.roomJid, replyMsgId)
                                    ?: database.messageDao().getMessageByIdSync(replyMsgId)
                            }
                            parentMsg?.isMine == true
                        } else {
                            false
                        }
                        val isMention = isMentionByBody || isMentionByReplySender || isReplyToMyMessage

                        val shouldNotify = FcmPushManager.shouldNotify(
                            roomJid = finalMsg.roomJid,
                            notificationMode = notificationMode,
                            isMention = isMention,
                            isWhisper = isWhisper,
                            isDirect = isDirect,
                            isOmemo = isOmemo
                        )

                        if (shouldNotify) {
                            val senderName = finalMsg.senderNickname.ifBlank { finalMsg.senderJid.substringBefore("@") }
                            val resolvedRoomTitle = if (isDirect) {
                                senderName
                            } else {
                                existingRoom?.name?.takeIf { it.isNotBlank() }
                                    ?: finalMsg.roomJid.substringBefore("@")
                            }

                            val payload = PushMessagePayload(
                                messageId = finalMsg.id,
                                roomJid = finalMsg.roomJid,
                                senderNickname = senderName,
                                body = lastText,
                                isWhisper = isWhisper,
                                isDirect = isDirect,
                                roomTitle = resolvedRoomTitle,
                                timestamp = finalMsg.timestamp,
                                isMention = isMention,
                                serverMsgId = finalMsg.serverMsgId,
                                stanzaId = finalMsg.stanzaId,
                                accountJid = acct
                            )
                            FcmPushManager.showSystemNotification(context, payload)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(
                    "XmppRepository",
                    "[$acct] Error processing message (id=${msg.id}, room=${msg.roomJid}, isHistory=${msg.isHistory}): ${e.message}",
                    e
                )
            }
        }
    }

    private fun isPresenceEventType(type: MessageType): Boolean {
        return type == MessageType.SYSTEM_JOIN ||
            type == MessageType.SYSTEM_LEAVE ||
            type == MessageType.SYSTEM_STATUS
    }

    private fun isNonMessageEventType(type: MessageType): Boolean {
        return isPresenceEventType(type) ||
            type == MessageType.SYSTEM_TOPIC ||
            type == MessageType.MODERATION ||
            type == MessageType.CALL_SIGNALLING
    }

    private fun formatRoomPreviewText(
        messageType: MessageType,
        body: String,
        fileName: String?,
        senderNickname: String
    ): String {
        return when (messageType) {
            MessageType.WHISPER -> "[Bisikan] $body"
            MessageType.CHAT -> body
            MessageType.FILE -> "[Berkas] ${fileName ?: "Lampiran"}"
            MessageType.VOICE -> "[Pesan Suara]"
            MessageType.ACTION -> "* $senderNickname $body"
            MessageType.OMEMO_DECRYPT_FAILED -> OmemoEncryptionManager.ENCRYPTED_PREVIEW_MARKER
            else -> body
        }
    }

    private fun isLikelyPresencePreviewText(text: String): Boolean {
        val trimmed = text.trim()
        if (!trimmed.startsWith("[")) return false
        return trimmed.contains("joined the room as ", ignoreCase = true) ||
            trimmed.contains("bergabung ke ruangan sebagai ", ignoreCase = true) ||
            trimmed.contains("has left the room.", ignoreCase = true) ||
            trimmed.contains("telah meninggalkan ruangan.", ignoreCase = true) ||
            trimmed.contains("is now ", ignoreCase = true) ||
            trimmed.contains("sekarang ", ignoreCase = true) ||
            trimmed.contains("changed nickname to", ignoreCase = true) ||
            trimmed.contains("mengganti nickname menjadi", ignoreCase = true)
    }

    private suspend fun migratePlaintextPasswordsIfNeeded() {
        try {
            val accounts = database.accountDao().getAllAccountsList()
            for (account in accounts) {
                if (account.password.isNotEmpty() && !LocalSecretCipher.isEncrypted(account.password)) {
                    val encrypted = LocalSecretCipher.encrypt(account.password)
                    if (encrypted != account.password) {
                        database.accountDao().saveAccount(account.copy(password = encrypted))
                    }
                }
            }
            val roomsList = database.roomDao().getAllRoomsList()
            for (room in roomsList) {
                val pwd = room.password
                if (!pwd.isNullOrEmpty() && !LocalSecretCipher.isEncrypted(pwd)) {
                    val encrypted = LocalSecretCipher.encrypt(pwd)
                    if (encrypted != pwd) {
                        database.roomDao().updatePasswordForAccount(room.accountJid, room.jid, encrypted)
                    }
                }
            }
            val configsList = database.roomConfigDao().getAllRoomConfigsList()
            for (cfg in configsList) {
                val pwd = cfg.password
                if (!pwd.isNullOrEmpty() && !LocalSecretCipher.isEncrypted(pwd)) {
                    val encrypted = LocalSecretCipher.encrypt(pwd)
                    if (encrypted != pwd) {
                        database.roomConfigDao().updatePasswordForAccount(cfg.accountJid, cfg.roomJid, encrypted)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "Password encryption migration warning: ${e.message}")
        }
    }

    private suspend fun migratePresenceUnreadCountsIfNeeded() {
        val prefs = context.getSharedPreferences("inchat_repo_migrations", android.content.Context.MODE_PRIVATE)
        if (prefs.getBoolean("migrated_presence_unread_v1", false)) return
        try {
            val roomsList = database.roomDao().getAllRoomsList()
            for (room in roomsList) {
                if (room.unreadCount > 0) {
                    val nonSystemIncomingCount = database.messageDao().getNonSystemIncomingMessageCountSyncForAccount(room.accountJid, room.jid)
                    if (nonSystemIncomingCount <= 0) {
                        database.roomDao().resetUnreadCountForAccount(room.accountJid, room.jid)
                    } else {
                        val latestRealTs = database.messageDao().getLatestNonSystemAnyTimestampSyncForAccount(room.accountJid, room.jid) ?: 0L
                        val trailingPresenceCount = database.messageDao().getSystemOrPresenceCountAfterSyncForAccount(room.accountJid, room.jid, latestRealTs)
                        val adjusted = (room.unreadCount - trailingPresenceCount).coerceIn(0, nonSystemIncomingCount)
                        if (adjusted != room.unreadCount) {
                            database.roomDao().setUnreadCountForAccount(room.accountJid, room.jid, adjusted)
                        }
                    }
                }
            }
            prefs.edit().putBoolean("migrated_presence_unread_v1", true).apply()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "Presence unread migration warning: ${e.message}")
        }
    }

    private suspend fun sanitizeRoomPreviewsAndUnreadCounts() {
        try {
            val roomsList = database.roomDao().getAllRoomsList()
            for (room in roomsList) {
                val latestAny = database.messageDao().getLatestAnyMessageSyncForAccount(room.accountJid, room.jid)
                val latestIsPresence = latestAny != null && isPresenceEventType(latestAny.messageType)
                val bodyIsPresence = room.lastMessageText.isNotBlank() && (
                    isLikelyPresencePreviewText(room.lastMessageText) ||
                        database.messageDao().isBodyFromPresenceMessageSyncForAccount(room.accountJid, room.jid, room.lastMessageText)
                    )
                if (latestIsPresence || bodyIsPresence) {
                    val latestNonPresence = database.messageDao().getLatestNonPresenceMessageSyncForAccount(room.accountJid, room.jid)
                    if (latestNonPresence != null) {
                        val previewText = formatRoomPreviewText(
                            messageType = latestNonPresence.messageType,
                            body = latestNonPresence.body,
                            fileName = latestNonPresence.fileName,
                            senderNickname = latestNonPresence.senderNickname
                        )
                        database.roomDao().updateLastMessagePreviewOnlyForAccount(room.accountJid, room.jid, previewText, latestNonPresence.timestamp)
                    } else if (bodyIsPresence) {
                        database.roomDao().updateLastMessagePreviewOnlyForAccount(room.accountJid, room.jid, "", room.lastMessageTime)
                    }
                }
                if (room.unreadCount > 0) {
                    val nonSystemIncomingCount = database.messageDao().getNonSystemIncomingMessageCountSyncForAccount(room.accountJid, room.jid)
                    if (nonSystemIncomingCount <= 0) {
                        database.roomDao().resetUnreadCountForAccount(room.accountJid, room.jid)
                    } else if (room.unreadCount > nonSystemIncomingCount) {
                        database.roomDao().setUnreadCountForAccount(room.accountJid, room.jid, nonSystemIncomingCount)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "Sanitize room previews warning: ${e.message}")
        }
    }

    private suspend fun cleanupLeakedInternalMessages() {
        try {
            val deletedCount = database.messageDao().deleteInternalControlMessages()
            val allRooms = database.roomDao().getAllRoomsList()
            allRooms.forEach { room ->
                if (isInternalControlPayload(null, room.lastMessageText)) {
                    val latestReal = database.messageDao().getLatestNonPresenceMessageSyncForAccount(room.accountJid, room.jid)
                    if (latestReal != null) {
                        val previewText = formatRoomPreviewText(
                            messageType = latestReal.messageType,
                            body = latestReal.body,
                            fileName = latestReal.fileName,
                            senderNickname = latestReal.senderNickname
                        )
                        database.roomDao().updateLastMessagePreviewOnlyForAccount(room.accountJid, room.jid, previewText, latestReal.timestamp)
                    } else {
                        database.roomDao().updateLastMessagePreviewOnlyForAccount(room.accountJid, room.jid, "", room.lastMessageTime)
                    }
                }
                val nonSystemIncomingCount = database.messageDao().getNonSystemIncomingMessageCountSyncForAccount(room.accountJid, room.jid)
                if (room.unreadCount > nonSystemIncomingCount) {
                    database.roomDao().setUnreadCountForAccount(room.accountJid, room.jid, nonSystemIncomingCount.coerceAtLeast(0))
                }
            }
            if (deletedCount > 0) {
                Log.i("XmppRepository", "Cleaned up $deletedCount leaked internal control message(s)")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("XmppRepository", "Cleanup leaked internal messages warning: ${e.message}")
        }
    }

    suspend fun joinRoom(
        roomJid: String,
        name: String,
        nickname: String,
        topic: String = "",
        password: String = "",
        isAutoRejoin: Boolean = false,
        accountJid: String? = null,
        saveToBookmarks: Boolean = false,
        autoJoin: Boolean? = null
    ): Result<Unit> {
        val normRoom = normalizeBareJid(roomJid)
        if (normRoom.isBlank()) {
            return Result.failure(IllegalArgumentException("Format JID room tidak valid."))
        }
        val acct = resolveAccountForRoom(normRoom, accountJid)
        val session = resolveSession(acct, normRoom)
        val existing = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, normRoom)
                ?: database.roomDao().getRoomByJidForAccount("", normRoom)
        } else {
            database.roomDao().getRoomByJid(normRoom)
        }
        val existingConfig = if (acct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigSyncForAccount(acct, normRoom)
                ?: database.roomConfigDao().getRoomConfigSyncForAccount("", normRoom)
        } else {
            database.roomConfigDao().getRoomConfigSync(normRoom)
        }
        val canonicalRoomJid = existing?.jid ?: existingConfig?.roomJid ?: normRoom
        val (detectedMuc, mucDetectSource) = detectMucJidWithSource(canonicalRoomJid, accountJid = acct)
        val initialIsGroup = existing?.isGroupChat ?: existingConfig?.isGroupChat ?: detectedMuc
        val resolvedAutoJoin = autoJoin ?: when {
            existingConfig != null && existing != null -> existingConfig.isAutoJoin && existing.isAutoJoin
            existingConfig != null -> existingConfig.isAutoJoin
            existing != null -> existing.isAutoJoin
            else -> !isAutoRejoin && initialIsGroup && saveToBookmarks
        }
        val resolvedBookmarked = (existing?.isBookmarked == true) ||
            (existingConfig?.isBookmarked == true) ||
            saveToBookmarks
        val cleanNick = nickname.trim().ifBlank {
            existingConfig?.nickname?.takeIf { it.isNotBlank() }
                ?: existing?.myNickname?.takeIf { it.isNotBlank() }
                ?: session.accountModel.nickname.ifBlank { session.accountModel.username.ifBlank { "User" } }
        }
        if (!isAutoRejoin) {
            session.manuallyLeftRooms.remove(normRoom)
        }
        val roomEntity = existing?.copy(
            isJoined = existing.isJoined,
            myNickname = cleanNick,
            topic = if (topic.isNotBlank()) topic else existing.topic,
            password = if (password.isNotBlank()) LocalSecretCipher.encrypt(password) else existing.password,
            isBookmarked = resolvedBookmarked,
            isAutoJoin = resolvedAutoJoin
        ) ?: RoomEntity(
            jid = canonicalRoomJid,
            name = if (name.isNotBlank()) name else "# " + canonicalRoomJid.substringBefore("@"),
            topic = topic,
            myNickname = cleanNick,
            occupantCount = 1,
            unreadCount = 0,
            lastMessageText = getAppStrings(currentAppLanguage).sysJustJoined,
            lastMessageTime = System.currentTimeMillis(),
            isJoined = false,
            isBookmarked = resolvedBookmarked,
            myRole = OccupantRole.MEMBER,
            myAffiliation = OccupantAffiliation.MEMBER,
            colorHex = randomColorForRoom(canonicalRoomJid),
            password = if (password.isNotBlank()) LocalSecretCipher.encrypt(password) else null,
            isAutoJoin = resolvedAutoJoin,
            isGroupChat = initialIsGroup,
            accountJid = acct
        )
        database.roomDao().insertOrUpdateRoom(roomEntity)
        val cacheKey = compositeRoomKey(acct, normRoom)
        roomGroupChatCache[cacheKey] = roomEntity.isGroupChat

        // Persist room configuration
        val config = existingConfig?.copy(
            roomName = if (name.isNotBlank()) name else existingConfig.roomName,
            nickname = cleanNick,
            password = if (password.isNotBlank()) LocalSecretCipher.encrypt(password) else existingConfig.password,
            subject = if (topic.isNotBlank()) topic else existingConfig.subject,
            isBookmarked = resolvedBookmarked,
            isAutoJoin = resolvedAutoJoin,
            lastJoinedAt = System.currentTimeMillis()
        ) ?: RoomConfigEntity(
            roomJid = canonicalRoomJid,
            roomName = if (name.isNotBlank()) name else "# " + canonicalRoomJid.substringBefore("@"),
            nickname = cleanNick,
            password = if (password.isNotBlank()) LocalSecretCipher.encrypt(password) else null,
            isBookmarked = resolvedBookmarked,
            isAutoJoin = resolvedAutoJoin,
            notificationsEnabled = true,
            subject = topic,
            colorHex = randomColorForRoom(canonicalRoomJid),
            lastJoinedAt = System.currentTimeMillis(),
            isGroupChat = initialIsGroup,
            accountJid = acct
        )
        database.roomConfigDao().insertOrUpdateConfig(config)
        roomConfigGroupChatCache[cacheKey] = config.isGroupChat

        // Join via Smack MUC only if connection is authenticated
        if (!session.smackConnectionManager.isAuthenticated()) {
            Log.w("XmppRepository", "[$acct] Cannot join room $roomJid: XMPP connection is not authenticated.")
            if (acct.isNotBlank()) {
                database.roomDao().updateJoinStatusForAccount(acct, roomJid, false)
            } else {
                database.roomDao().updateJoinStatus(roomJid, false)
            }
            return Result.failure(IllegalStateException("Belum terhubung dan terautentikasi ke server XMPP."))
        }

        val rejoinSinceMs = if (isAutoRejoin) {
            val latestLocalTs = if (acct.isNotBlank()) {
                database.messageDao().getLatestMessageTimestampForAccount(acct, roomJid)
            } else {
                database.messageDao().getLatestMessageTimestamp(roomJid)
            }
            val sevenDaysAgo = System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
            latestLocalTs?.takeIf { it > 0L && it >= sevenDaysAgo }
        } else null

        val mucResult = session.smackMucManager.joinRoom(
            roomJid = roomJid,
            nickname = cleanNick,
            password = password,
            isAutoRejoin = isAutoRejoin,
            historySinceMs = rejoinSinceMs
        )
        if (mucResult.isFailure) {
            val exception = mucResult.exceptionOrNull() ?: IllegalStateException("Gagal bergabung ke room $roomJid")
            if (acct.isNotBlank()) {
                database.roomDao().updateJoinStatusForAccount(acct, roomJid, false)
            } else {
                database.roomDao().updateJoinStatus(roomJid, false)
            }
            Log.w("XmppRepository", "[$acct] Failed joining room $roomJid; marked isJoined=false: ${exception.message}")

            // If it's not a MUC service, disable auto-join to prevent infinite loop on reconnection
            if (exception.cause is org.jivesoftware.smackx.muc.MultiUserChatException.NotAMucServiceException) {
                Log.i("XmppRepository", "[$acct] Disabling auto-join for non-MUC JID: $roomJid")
                if (acct.isNotBlank()) {
                    database.roomDao().updateGroupChatStatusForAccount(acct, roomJid, false)
                    database.roomConfigDao().updateGroupChatStatusForAccount(acct, roomJid, false)
                } else {
                    database.roomDao().updateGroupChatStatus(roomJid, false)
                    database.roomConfigDao().updateGroupChatStatus(roomJid, false)
                }
                roomGroupChatCache[cacheKey] = false
                roomConfigGroupChatCache[cacheKey] = false
                updateRoomAutoJoin(roomJid, false, acct)
            }
            return Result.failure(exception)
        } else {
            val actualNick = mucResult.getOrNull()?.nickname?.toString()?.takeIf { it.isNotBlank() }
                ?: session.smackMucManager.getRoomNickname(roomJid)
            if (!actualNick.isNullOrBlank() && actualNick != cleanNick) {
                Log.i("XmppRepository", "[$acct] Server assigned nickname '$actualNick' (requested '$cleanNick') in $roomJid; syncing DB.")
                if (acct.isNotBlank()) {
                    database.roomDao().updateNicknameForAccount(acct, roomJid, actualNick)
                } else {
                    database.roomDao().updateNickname(roomJid, actualNick)
                }
            }
            if (acct.isNotBlank()) {
                database.roomDao().updateJoinStatusForAccount(acct, roomJid, true)
            } else {
                database.roomDao().updateJoinStatus(roomJid, true)
            }
            if (!roomEntity.isGroupChat) {
                if (acct.isNotBlank()) {
                    database.roomDao().updateGroupChatStatusForAccount(acct, roomJid, true)
                } else {
                    database.roomDao().updateGroupChatStatus(roomJid, true)
                }
                roomGroupChatCache[cacheKey] = true
            }
            if (!config.isGroupChat) {
                if (acct.isNotBlank()) {
                    database.roomConfigDao().updateGroupChatStatusForAccount(acct, roomJid, true)
                } else {
                    database.roomConfigDao().updateGroupChatStatus(roomJid, true)
                }
                roomConfigGroupChatCache[cacheKey] = true
            }
            val domain = normRoom.substringAfter("@", "")
            if (domain.isNotBlank()) {
                mucDomainDiscoCache[domain] = true
            }
            val joinHistCountAfterJoin = session.smackMucManager.getJoinHistoryCount(roomJid)
            Log.i(
                "XmppRepository",
                "[$acct] Joined room $roomJid (isAutoRejoin=$isAutoRejoin, isMuc=$detectedMuc via $mucDetectSource, initialJoinHistory=$joinHistCountAfterJoin)"
            )
            val liveCount = session.smackMucManager.getRoomOccupantsCount(roomJid)
            if (liveCount > 0) {
                if (acct.isNotBlank()) {
                    database.roomDao().updateOccupantCountForAccount(acct, roomJid, liveCount)
                } else {
                    database.roomDao().updateOccupantCount(roomJid, liveCount)
                }
            }
            // Check MAM support on the joined MUC room; only sync MAM if supported, otherwise rely on join history
            scope.launch {
                try {
                    kotlinx.coroutines.delay(1500)
                    val joinHistoryCount = session.smackMucManager.getJoinHistoryCount(roomJid)
                    val mamSupported = session.smackMucManager.isMucMamSupported(roomJid)
                    if (mamSupported) {
                        Log.i(
                            "XmppRepository",
                            "[$acct] [RoomHistorySummary] room=$roomJid isMuc=true (source=activeMucs/$mucDetectSource) mamSupported=true joinHistory=$joinHistoryCount action=START_MAM_SYNC"
                        )
                        syncMamHistory(roomJid, limit = 100, accountJid = acct)
                    } else {
                        Log.i(
                            "XmppRepository",
                            "[$acct] [RoomHistorySummary] room=$roomJid isMuc=true (source=activeMucs/$mucDetectSource) mamSupported=false joinHistory=$joinHistoryCount mamFetched=0 mamInserted=0 skippedReason=MAM_NOT_SUPPORTED (mengandalkan history join)"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acct] Post-join MAM check/sync failed for $roomJid: ${e.message}")
                }
            }
            return Result.success(Unit)
        }
    }

    suspend fun leaveRoom(roomJid: String, nickname: String, accountJid: String? = null) = withContext(Dispatchers.IO) {
        val cleanRoom = roomJid.trim()
        if (cleanRoom.isBlank()) return@withContext
        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val session = resolveSession(acct, cleanRoom)
        val normRoom = normalizeBareJid(cleanRoom)
        if (normRoom.isNotBlank()) {
            session.manuallyLeftRooms.add(normRoom)
        }

        val existing = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
        } else {
            database.roomDao().getRoomByJid(cleanRoom)
        }
        val existingConfig = if (acct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
        } else {
            database.roomConfigDao().getRoomConfigSync(cleanRoom)
        }
        val isBookmarked = (existing?.isBookmarked == true) || (existingConfig?.isBookmarked == true)
        if (existing != null) {
            if (isBookmarked) {
                database.roomDao().insertOrUpdateRoom(
                    existing.copy(
                        isJoined = false,
                        isBookmarked = true,
                        occupantCount = 0
                    )
                )
            } else {
                if (acct.isNotBlank()) {
                    database.roomDao().deleteRoomForAccount(acct, cleanRoom)
                    database.roomConfigDao().deleteConfigForAccount(acct, cleanRoom)
                } else {
                    database.roomDao().deleteRoom(cleanRoom)
                    database.roomConfigDao().deleteConfig(cleanRoom)
                }
            }
        } else {
            if (acct.isNotBlank()) {
                database.roomDao().updateJoinStatusForAccount(acct, cleanRoom, false)
            } else {
                database.roomDao().updateJoinStatus(cleanRoom, false)
            }
        }

        try {
            session.smackMucManager.leaveRoom(cleanRoom)
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$acct] Error leaving MUC $cleanRoom: ${e.message}")
        } finally {
            refreshAggregateOccupants()
        }
    }

    suspend fun deleteRoom(roomJid: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        try {
            val nick = session.accountModel.nickname.ifBlank { currentAccount.value.nickname.ifBlank { "User" } }
            leaveRoom(roomJid, nick, acct)
        } catch (_: Exception) {}

        try {
            removeSavedRoom(roomJid, acct)
        } catch (_: Exception) {}

        if (acct.isNotBlank()) {
            database.roomDao().deleteRoomForAccount(acct, roomJid)
            database.roomConfigDao().deleteConfigForAccount(acct, roomJid)
            database.messageDao().clearRoomMessagesForAccount(acct, roomJid)
        } else {
            database.roomDao().deleteRoom(roomJid)
            database.roomConfigDao().deleteConfig(roomJid)
            database.messageDao().clearRoomMessages(roomJid)
        }
    }

    /**
     * Automatically rejoins rooms configured with isAutoJoin = true or saved in Room database using persisted credentials.
     */
    suspend fun autoJoinConfiguredRooms(
        accountJid: String? = null,
        force: Boolean = false
    ) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val session = resolveSession(accountJid)
        val acct = session.accountJid
        session.autoJoinMutex.withLock {
            if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                Log.w("XmppRepository", "[$acct] Skipping auto-join: XMPP connection is not authenticated.")
                return@withLock
            }
            val elapsedSinceLastJoin = System.currentTimeMillis() - session.lastAutoJoinCompletedAtMs
            if (!force && session.lastAutoJoinCompletedAtMs > 0L && elapsedSinceLastJoin < 5_000L) {
                Log.d("XmppRepository", "[$acct] Skipping duplicate auto-join within cooldown (${elapsedSinceLastJoin}ms).")
                return@withLock
            }
            Log.i("XmppRepository", "[$acct] Starting auto-join for configured rooms...")
            runCatching { _autoJoinEvents.emit(AppRes.str(context, "room_loading_in_progress")) }
            val allConfigs = if (acct.isNotBlank()) {
                database.roomConfigDao().getAllRoomConfigsListForAccount(acct)
            } else {
                database.roomConfigDao().getAllRoomConfigsList()
            }
            val configByNormJid = allConfigs.associateBy { normalizeBareJid(it.roomJid) }
            val autoJoinConfigs = allConfigs.filter { it.isAutoJoin && it.isGroupChat }
            val savedRooms = if (acct.isNotBlank()) {
                database.roomDao().getAllRoomsListForAccount(acct)
            } else {
                database.roomDao().getAllRoomsList()
            }
            val roomByNormJid = savedRooms.associateBy { normalizeBareJid(it.jid) }

            val defaultNick = session.accountModel.nickname
                .ifBlank { session.accountModel.username }
                .ifBlank { acct.substringBefore("@").ifBlank { "User" } }

            val roomsToJoin = linkedMapOf<String, Triple<String, String, String?>>() // normalized jid -> (name, nick, pass)
            val originalJidByNorm = mutableMapOf<String, String>()

            for (cfg in autoJoinConfigs) {
                val norm = normalizeBareJid(cfg.roomJid)
                if (norm.isBlank() || session.manuallyLeftRooms.contains(norm)) continue
                val matchingRoom = roomByNormJid[norm]
                if (matchingRoom != null && (!matchingRoom.isAutoJoin || !matchingRoom.isGroupChat)) {
                    continue
                }
                val nick = matchingRoom?.myNickname?.takeIf { it.isNotBlank() }
                    ?: cfg.nickname.ifBlank { defaultNick }
                roomsToJoin[norm] = Triple(cfg.roomName, nick, LocalSecretCipher.decryptNullable(cfg.password))
                originalJidByNorm.putIfAbsent(norm, cfg.roomJid)
            }

            for (room in savedRooms) {
                if (!room.isGroupChat) continue
                val norm = normalizeBareJid(room.jid)
                if (norm.isBlank() || session.manuallyLeftRooms.contains(norm)) continue
                val existingConfig = configByNormJid[norm]
                val allowFromRoom = if (existingConfig != null) {
                    existingConfig.isAutoJoin && room.isAutoJoin && existingConfig.isGroupChat
                } else {
                    room.isAutoJoin
                }
                if (!roomsToJoin.containsKey(norm) && allowFromRoom) {
                    val nick = room.myNickname.ifBlank { defaultNick }
                    roomsToJoin[norm] = Triple(room.name, nick, LocalSecretCipher.decryptNullable(room.password))
                    originalJidByNorm.putIfAbsent(norm, room.jid)
                }
            }

            if (roomsToJoin.isEmpty()) {
                Log.d("XmppRepository", "[$acct] No rooms configured for auto-join.")
                return@withLock
            }

            val joinedNames = java.util.Collections.synchronizedList(mutableListOf<String>())

            for ((norm, data) in roomsToJoin) {
                if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                    Log.w("XmppRepository", "[$acct] Stopping auto-join mid-loop: connection lost.")
                    break
                }
                if (session.manuallyLeftRooms.contains(norm)) continue
                val jid = originalJidByNorm[norm] ?: norm
                if (session.smackMucManager.isRoomJoined(jid)) {
                    Log.d("XmppRepository", "[$acct] Skipping auto-join for already-joined room $jid")
                    continue
                }
                val (name, nick, pass) = data
                try {
                    Log.d("XmppRepository", "[$acct] Attempting auto-join for $jid as $nick (isAutoRejoin=true)...")
                    val res = joinRoom(
                        roomJid = jid,
                        name = name,
                        nickname = nick,
                        password = pass.orEmpty(),
                        isAutoRejoin = true,
                        accountJid = acct
                    )
                    if (res.isSuccess) {
                        joinedNames.add(name.ifBlank { jid.substringBefore("@") })
                        Log.i("XmppRepository", "[$acct] Successfully auto-joined $jid")
                    } else {
                        val err = res.exceptionOrNull()
                        val errMsg = err?.message.orEmpty()
                        Log.w("XmppRepository", "[$acct] Auto-join failed for $jid: $errMsg")
                        val isConflict = (err?.cause as? org.jivesoftware.smack.XMPPException.XMPPErrorException)
                            ?.stanzaError?.condition == org.jivesoftware.smack.packet.StanzaError.Condition.conflict
                        if (isConflict) {
                            val roomLabel = name.ifBlank { jid.substringBefore("@") }
                            _autoJoinEvents.emit("$roomLabel: $errMsg")
                        }
                    }
                    kotlinx.coroutines.delay(700L + kotlin.random.Random.nextLong(100L, 300L))
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acct] Auto-join Exception for $jid: ${e.message}")
                }
            }

            session.lastAutoJoinCompletedAtMs = System.currentTimeMillis()
            if (joinedNames.isNotEmpty()) {
                val namesStr = joinedNames.distinct().joinToString(", ")
                _autoJoinEvents.emit("Berhasil bergabung otomatis ke room: $namesStr")
                Log.i("XmppRepository", "[$acct] Auto-join completed for: $namesStr")
            }
        }
    }

    /**
     * Verifies MUC room memberships against auto-join configs and rejoins any unjoined room.
     * Bypasses the 5-second lastAutoJoinCompletedAtMs cooldown by design.
     */
    suspend fun verifyRoomMemberships(
        reason: String = "manual",
        accountJid: String? = null
    ) = withContext(Dispatchers.IO) {
        val targetSessions = if (!accountJid.isNullOrBlank()) {
            listOfNotNull(sessions[normalizeBareJid(accountJid)])
        } else {
            sessions.values.toList()
        }
        for (session in targetSessions) {
            val acct = session.accountJid
            val now = System.currentTimeMillis()
            val recentlyAutoJoined = reason != "manual" &&
                (now - session.lastAutoJoinCompletedAtMs) < 5_000L
            if (!session.smackConnectionManager.isAuthenticated() ||
                session.smackConnectionManager.connectionStatus.value != ConnectionStatus.CONNECTED ||
                session.autoJoinMutex.isLocked ||
                session.postConnectJoinJob?.isActive == true ||
                recentlyAutoJoined
            ) {
                continue
            }
            if (!session.verifyMembershipMutex.tryLock()) {
                continue
            }
            try {
                if (!session.smackConnectionManager.isAuthenticated() ||
                    session.smackConnectionManager.connectionStatus.value != ConnectionStatus.CONNECTED ||
                    session.autoJoinMutex.isLocked ||
                    session.postConnectJoinJob?.isActive == true
                ) {
                    continue
                }

                val autoJoinConfigs = if (acct.isNotBlank()) {
                    database.roomConfigDao().getAutoJoinRoomConfigsListForAccount(acct)
                } else {
                    database.roomConfigDao().getAutoJoinRoomConfigsList()
                }
                if (autoJoinConfigs.isEmpty()) continue

                val roomByNormJid = (if (acct.isNotBlank()) {
                    database.roomDao().getAllRoomsListForAccount(acct)
                } else {
                    database.roomDao().getAllRoomsList()
                }).associateBy { normalizeBareJid(it.jid) }

                val defaultNick = session.accountModel.nickname
                    .ifBlank { session.accountModel.username.ifBlank { acct.substringBefore("@").ifBlank { "User" } } }
                val processedJids = mutableSetOf<String>()
                var attempts = 0
                val maxAttemptsPerCycle = 3
                var needsInterRoomDelay = false

                for (cfg in autoJoinConfigs) {
                    if (attempts >= maxAttemptsPerCycle) {
                        Log.i(
                            "XmppRepository",
                            "[$acct] verifyRoomMemberships: reached max $maxAttemptsPerCycle rejoin attempts for cycle (reason=$reason)."
                        )
                        break
                    }
                    if (!session.smackConnectionManager.isAuthenticated() ||
                        session.smackConnectionManager.connectionStatus.value != ConnectionStatus.CONNECTED ||
                        session.autoJoinMutex.isLocked
                    ) {
                        Log.i(
                            "XmppRepository",
                            "[$acct] verifyRoomMemberships: stopping mid-cycle because connection/autoJoin state changed (reason=$reason)."
                        )
                        break
                    }

                    if (!cfg.isAutoJoin || !cfg.isGroupChat) continue
                    val jid = cfg.roomJid.trim()
                    val normJid = normalizeBareJid(jid)
                    if (normJid.isBlank() || !processedJids.add(normJid)) continue
                    if (session.manuallyLeftRooms.contains(normJid)) continue
                    val matchingRoom = roomByNormJid[normJid]
                    if (matchingRoom != null && (!matchingRoom.isAutoJoin || !matchingRoom.isGroupChat)) {
                        continue
                    }

                    var needsRejoin = !session.smackMucManager.isRoomJoined(jid)
                    if (!needsRejoin) {
                        val selfPingOutcome = session.smackMucManager.performMucSelfPing(jid)
                        if (selfPingOutcome == com.ndregil.inchat.data.network.MultiUserChatManager.Companion.SelfPingOutcome.NOT_IN_ROOM) {
                            Log.w("XmppRepository", "[$acct] XEP-0410 Self-Ping detected silent eviction from $jid; marking for immediate rejoin.")
                            needsRejoin = true
                        }
                    }

                    if (needsRejoin) {
                        if (needsInterRoomDelay) {
                            kotlinx.coroutines.delay(800L)
                            if (!session.smackConnectionManager.isAuthenticated() ||
                                session.smackConnectionManager.connectionStatus.value != ConnectionStatus.CONNECTED ||
                                session.autoJoinMutex.isLocked
                            ) {
                                break
                            }
                        }
                        if (session.manuallyLeftRooms.contains(normJid)) continue
                        attempts++
                        needsInterRoomDelay = true
                        val nick = cfg.nickname.ifBlank { defaultNick }
                        Log.i(
                            "XmppRepository",
                            "[$acct] verifyRoomMemberships: re-joining room $jid (reason=$reason, attempt=$attempts/$maxAttemptsPerCycle)"
                        )
                        val res = try {
                            joinRoom(
                                roomJid = jid,
                                name = cfg.roomName,
                                nickname = nick,
                                password = LocalSecretCipher.decryptNullable(cfg.password).orEmpty(),
                                isAutoRejoin = true,
                                accountJid = acct
                            )
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$acct] verifyRoomMemberships ($reason): joinRoom error for $jid: ${e.message}")
                            Result.failure(e)
                        }
                        if (acct.isNotBlank()) {
                            database.roomDao().updateJoinStatusForAccount(acct, jid, res.isSuccess)
                        } else {
                            database.roomDao().updateJoinStatus(jid, res.isSuccess)
                        }
                    }
                }
            } finally {
                session.verifyMembershipMutex.unlock()
            }
        }
    }

    private suspend fun deduplicateAndInsertMamMessages(
        accountJid: String,
        canonicalRoomJid: String,
        xmppMessages: List<XmppMessage>,
        updateRoomLastMessage: Boolean
    ): Int {
        val session = resolveSession(accountJid, canonicalRoomJid)
        val acct = normalizeBareJid(accountJid).ifBlank { session.accountJid }
        return session.incomingMessageMutex.withLock {
            if (xmppMessages.isEmpty()) return@withLock 0

            val candidateIds = xmppMessages.mapNotNull { it.id.ifBlank { null } }.distinct()
            val candidateServerIds = xmppMessages.mapNotNull { it.serverMsgId?.ifBlank { null } }.distinct()

            val existingIds = if (acct.isNotBlank()) {
                database.messageDao().getExistingIdsForAccount(acct, candidateIds).toHashSet()
            } else {
                database.messageDao().getExistingIds(candidateIds).toHashSet()
            }
            val existingServerIds = if (acct.isNotBlank()) {
                database.messageDao().getExistingServerIdsForAccount(acct, canonicalRoomJid, candidateServerIds).toHashSet()
            } else {
                database.messageDao().getExistingServerIds(canonicalRoomJid, candidateServerIds).toHashSet()
            }

            val toUpsert = mutableListOf<MessageEntity>()
            val toInsert = mutableListOf<MessageEntity>()
            val seenIds = mutableSetOf<String>()
            val seenServerIds = mutableSetOf<String>()

            for (msg in xmppMessages) {
                if (isInternalControlPayload(null, msg.body)) continue
                if (!seenIds.add(msg.id)) continue
                val srvId = msg.serverMsgId?.ifBlank { null }
                if (srvId != null && !seenServerIds.add(srvId)) continue

                val matchesExistingId = msg.id in existingIds
                val matchesExistingServerId = srvId != null && srvId in existingServerIds

                if (matchesExistingId || matchesExistingServerId) {
                    if (msg.isEncrypted && msg.messageType != MessageType.OMEMO_DECRYPT_FAILED) {
                        val existingEntity = (if (matchesExistingId) {
                            if (acct.isNotBlank()) database.messageDao().getMessageByIdSyncForAccount(acct, msg.id)
                            else database.messageDao().getMessageByIdSync(msg.id)
                        } else null)
                            ?: (if (srvId != null) {
                                if (acct.isNotBlank()) database.messageDao().getMessageByServerIdSyncForAccount(acct, canonicalRoomJid, srvId)
                                else database.messageDao().getMessageByServerIdSync(canonicalRoomJid, srvId)
                            } else null)
                        if (existingEntity != null &&
                            (!existingEntity.isEncrypted ||
                                existingEntity.messageType == MessageType.OMEMO_DECRYPT_FAILED ||
                                OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(existingEntity.messageType, existingEntity.body)) &&
                            !existingEntity.isMine
                        ) {
                            toUpsert.add(
                                msg.copy(
                                    id = existingEntity.id,
                                    roomJid = canonicalRoomJid,
                                    timestamp = maxOf(existingEntity.timestamp, msg.timestamp),
                                    accountJid = acct
                                ).toEntity(acct)
                            )
                        }
                    }
                    continue
                }

                val hasExplicitId = srvId != null || !msg.stanzaId.isNullOrBlank()
                if (!hasExplicitId && msg.messageType != MessageType.OMEMO_DECRYPT_FAILED) {
                    val contentDedupWindowMs = 5_000L
                    if (msg.isMine) {
                        val recentMine = if (acct.isNotBlank()) {
                            database.messageDao().findRecentOutgoingMessageForAccount(acct, canonicalRoomJid, msg.body)
                        } else {
                            database.messageDao().findRecentOutgoingMessage(canonicalRoomJid, msg.body)
                        }
                        if (recentMine != null && kotlin.math.abs(recentMine.timestamp - msg.timestamp) < contentDedupWindowMs) {
                            continue
                        }
                        val fileUrl = msg.fileUrl
                        if (!fileUrl.isNullOrBlank()) {
                            val recentByUrl = if (acct.isNotBlank()) {
                                database.messageDao().findRecentOutgoingByFileUrlForAccount(acct, canonicalRoomJid, fileUrl)
                            } else {
                                database.messageDao().findRecentOutgoingByFileUrl(canonicalRoomJid, fileUrl)
                            }
                            if (recentByUrl != null && kotlin.math.abs(recentByUrl.timestamp - msg.timestamp) < contentDedupWindowMs) {
                                continue
                            }
                        }
                    }
                    val recentSame = if (acct.isNotBlank()) {
                        database.messageDao().findRecentMessageForAccount(acct, canonicalRoomJid, msg.body, msg.isMine)
                    } else {
                        database.messageDao().findRecentMessage(canonicalRoomJid, msg.body, msg.isMine)
                    }
                    if (recentSame != null && kotlin.math.abs(recentSame.timestamp - msg.timestamp) < contentDedupWindowMs) {
                        continue
                    }
                }
                if (!msg.isMine && hasExplicitId && msg.messageType != MessageType.OMEMO_DECRYPT_FAILED) {
                    val fcmPlaceholder = if (acct.isNotBlank()) {
                        database.messageDao().findFcmPlaceholderMessageForAccount(
                            accountJid = acct,
                            roomJid = canonicalRoomJid,
                            body = msg.body,
                            timestamp = msg.timestamp,
                            windowMs = 60_000L
                        )
                    } else {
                        database.messageDao().findFcmPlaceholderMessage(
                            roomJid = canonicalRoomJid,
                            body = msg.body,
                            timestamp = msg.timestamp,
                            windowMs = 60_000L
                        )
                    }
                    if (fcmPlaceholder != null) {
                        val canonicalId = msg.id.takeIf { it.isNotBlank() && !it.startsWith("fcm_") }
                            ?: msg.stanzaId?.takeIf { it.isNotBlank() }
                            ?: srvId
                            ?: fcmPlaceholder.id
                        val canonicalServerMsgId = srvId ?: msg.stanzaId ?: fcmPlaceholder.serverMsgId
                        database.withTransaction {
                            if (canonicalId != fcmPlaceholder.id) {
                                if (acct.isNotBlank()) {
                                    database.messageDao().upgradeFcmMessageIdsForAccount(acct, fcmPlaceholder.id, canonicalId, canonicalServerMsgId)
                                } else {
                                    database.messageDao().upgradeFcmMessageIds(fcmPlaceholder.id, canonicalId, canonicalServerMsgId)
                                }
                            }
                            toUpsert.add(
                                msg.copy(
                                    id = canonicalId,
                                    roomJid = canonicalRoomJid,
                                    serverMsgId = canonicalServerMsgId,
                                    translatedBody = fcmPlaceholder.translatedBody ?: msg.translatedBody,
                                    translationLanguage = fcmPlaceholder.translationLanguage ?: msg.translationLanguage,
                                    accountJid = acct
                                ).toEntity(acct)
                            )
                        }
                        continue
                    }
                }
                toInsert.add(msg.copy(roomJid = canonicalRoomJid, accountJid = acct).toEntity(acct))
            }

            if (toInsert.isNotEmpty() || toUpsert.isNotEmpty()) {
                val allChanged = toInsert + toUpsert
                val latest = if (updateRoomLastMessage) {
                    allChanged
                        .filterNot { isPresenceEventType(it.messageType) || it.messageType == MessageType.CALL_SIGNALLING }
                        .maxByOrNull { it.timestamp }
                } else null
                database.withTransaction {
                    if (toInsert.isNotEmpty()) {
                        database.messageDao().insertAll(toInsert)
                    }
                    toUpsert.forEach { entity ->
                        database.messageDao().upsertMessage(entity)
                    }
                    if (latest != null) {
                        val previewText = when (latest.messageType) {
                            MessageType.OMEMO_DECRYPT_FAILED -> OmemoEncryptionManager.ENCRYPTED_PREVIEW_MARKER
                            MessageType.FILE -> "[Berkas] ${latest.fileName ?: "Lampiran"}"
                            MessageType.VOICE -> "[Pesan Suara]"
                            else -> latest.body
                        }
                        if (acct.isNotBlank()) {
                            database.roomDao().updateLastMessageForAccount(acct, canonicalRoomJid, previewText, latest.timestamp, 0)
                        } else {
                            database.roomDao().updateLastMessage(canonicalRoomJid, previewText, latest.timestamp, 0)
                        }
                    }
                }
            }
            toInsert.size + toUpsert.size
        }
    }

    private suspend fun parseMamSmackMessage(
        accountJid: String,
        smackMsg: org.jivesoftware.smack.packet.Message,
        canonicalJid: String,
        isGroup: Boolean,
        myNickname: String,
        myJid: String,
        existingMsg: MessageEntity?,
        existingId: String?,
        serverMsgId: String?,
        isEncryptedMsg: Boolean,
        isOmemoDecryptFailed: Boolean,
        body: String,
        mamTimestamp: java.util.Date? = null
    ): XmppMessage {
        val session = resolveSession(accountJid, canonicalJid)
        val acct = normalizeBareJid(accountJid).ifBlank { session.accountJid }
        val fromJid = smackMsg.from
        val mucUserRealJid = if (isGroup) {
            try {
                org.jivesoftware.smackx.muc.packet.MUCUser.from(smackMsg)?.item?.jid?.toString()?.trim()?.takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            }
        } else null
        val myBare = myJid.trim().substringBefore("/").lowercase()
        val isMine = if (isGroup) {
            val mucNick = fromJid?.resourceOrNull?.toString()
                ?: fromJid?.asBareJid()?.toString()?.substringBefore("@")
                ?: "User"
            (mucUserRealJid != null && myBare.isNotBlank() &&
                mucUserRealJid.substringBefore("/").equals(myBare, ignoreCase = true)) ||
                mucNick.equals(myNickname, ignoreCase = true)
        } else {
            fromJid?.asBareJid()?.toString()?.equals(myBare, ignoreCase = true) == true
        }
        val senderNick = if (isGroup) {
            fromJid?.resourceOrNull?.toString()
                ?: fromJid?.asBareJid()?.toString()?.substringBefore("@")
                ?: "User"
        } else if (isMine) {
            myNickname.ifBlank { session.accountModel.username.ifBlank { "Saya" } }
        } else {
            resolveDirectContactName(fromJid?.asBareJid()?.toString() ?: canonicalJid, accountJid = acct)
        }

        val delayInfo = DelayInformationManager.getDelayInformation(smackMsg)
        val timestamp = mamTimestamp?.time
            ?: delayInfo?.stamp?.time
            ?: existingMsg?.timestamp
            ?: System.currentTimeMillis()

        val oobUrl = if (!isOmemoDecryptFailed) {
            try {
                val oobExt = smackMsg.extensions.firstOrNull {
                    it.elementName == "x" && it.namespace == "jabber:x:oob"
                }
                when (oobExt) {
                    is org.jivesoftware.smack.packet.StandardExtensionElement ->
                        oobExt.getFirstElement("url")?.text?.trim()?.takeIf { it.isNotBlank() }
                    null -> null
                    else -> {
                        val rawOobXml = oobExt.toXML(null as org.jivesoftware.smack.packet.XmlEnvironment?).toString()
                        Regex("""<url>([^<]+)</url>""", RegexOption.IGNORE_CASE)
                            .find(rawOobXml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                    }
                }
            } catch (_: Throwable) {
                null
            }
        } else null

        val parsedReply = if (!isOmemoDecryptFailed) {
            com.ndregil.inchat.data.network.Xep0461ReplyHelper.parseReplyFromMessage(smackMsg, body)
        } else {
            com.ndregil.inchat.data.network.Xep0461ReplyHelper.ParsedReply(null, null, null, null, body)
        }
        val cleanBody = if (parsedReply.replyToMessageId != null) {
            parsedReply.cleanBody.ifBlank { oobUrl ?: body }
        } else {
            body.ifBlank { oobUrl ?: "" }
        }

        val urls = if (!isOmemoDecryptFailed) {
            com.ndregil.inchat.util.MediaUrlUtils.extractUrls(cleanBody)
        } else emptyList()
        val bodyImageUrl = urls.firstOrNull { com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(it) }
        val bodyFirstUrl = urls.firstOrNull()
        val isOobImage = oobUrl != null && com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(oobUrl)
        val isVoice = !isOmemoDecryptFailed && (
            cleanBody.contains("🎤 Pesan Suara", ignoreCase = true) ||
                cleanBody.contains("🎤 Voice", ignoreCase = true) ||
                (cleanBody.trimStart().startsWith("🎤") && bodyFirstUrl != null) ||
                urls.any { com.ndregil.inchat.util.MediaUrlUtils.isVoiceOrAudioUrl(it) }
            )
        val isImage = !isOmemoDecryptFailed && (isOobImage || bodyImageUrl != null)
        val isFile = !isOmemoDecryptFailed && (
            isImage ||
                oobUrl != null ||
                (isEncryptedMsg && !isVoice && bodyFirstUrl != null && !cleanBody.contains("maps.google.com"))
            )
        val fileUrl = oobUrl ?: bodyImageUrl ?: if (isVoice || isFile) bodyFirstUrl else null
        val inferredFileName = if (isFile && !fileUrl.isNullOrBlank()) {
            fileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                .takeIf { it.isNotBlank() }
                ?: AppRes.str(context, "omemo_default_attachment_name")
        } else null
        val voiceDuration = if (isVoice) {
            Regex("\\((\\d+)[a-zA-Z]{0,5}\\)").find(cleanBody)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
        } else null

        val cleanExplicitId = existingId?.trim()?.ifBlank { null }
        val stanzaId = existingMsg?.id
            ?: cleanExplicitId
            ?: serverMsgId?.let { "mam_$it" }
            ?: "${canonicalJid}_${timestamp}_${senderNick.hashCode()}_${cleanBody.hashCode()}"

        val resolvedSenderJid = mucUserRealJid ?: fromJid?.toString() ?: canonicalJid
        val resolvedMyJid = session.accountModel.jid.ifBlank { acct }
        val mamAvatarKey = if (isMine && resolvedMyJid.isNotBlank()) resolvedMyJid else resolvedSenderJid
        val mamCaps = if (isMine) {
            buildOwnClientCaps(acct)
        } else {
            (if (isMucJid(canonicalJid, acct) && senderNick.isNotBlank()) {
                session.smackMucManager.getOccupantCaps(canonicalJid, senderNick)
            } else null)
                ?: ClientRegistryManager.getCachedCaps(resolvedSenderJid)
                ?: com.ndregil.inchat.data.model.ClientCaps.resolveFor("", resolvedSenderJid)
        }

        return XmppMessage(
            id = stanzaId,
            roomJid = canonicalJid,
            senderJid = resolvedSenderJid,
            senderNickname = senderNick,
            avatarKey = mamAvatarKey,
            senderClientCaps = mamCaps,
            body = cleanBody,
            timestamp = timestamp,
            isMine = isMine,
            messageType = when {
                isOmemoDecryptFailed -> MessageType.OMEMO_DECRYPT_FAILED
                isVoice -> MessageType.VOICE
                isFile -> MessageType.FILE
                smackMsg.type == org.jivesoftware.smack.packet.Message.Type.groupchat -> MessageType.GROUPCHAT
                else -> MessageType.CHAT
            },
            status = DeliveryStatus.DELIVERED,
            replyToMessageId = parsedReply.replyToMessageId,
            replyToSender = parsedReply.replyToSender,
            replyToText = parsedReply.replyToText,
            isHistory = true,
            fileUrl = fileUrl,
            fileMimeType = when {
                isImage -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferImageMimeType(it) } ?: "image/*"
                isVoice -> "audio/mp4"
                isFile -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferFileMimeType(it) } ?: "application/octet-stream"
                else -> null
            },
            fileName = inferredFileName,
            voiceDurationSeconds = voiceDuration,
            isEncrypted = isEncryptedMsg,
            serverMsgId = serverMsgId,
            stanzaId = cleanExplicitId,
            accountJid = acct
        )
    }

    suspend fun syncMamHistory(
        roomJid: String,
        limit: Int = 100,
        recheckAfterOmemo: Boolean = false,
        accountJid: String? = null
    ): Boolean {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        val canonicalJid = (if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, roomJid)
        } else {
            database.roomDao().getRoomByJid(roomJid)
        })?.jid ?: roomJid.trim()
        if (!session.smackConnectionManager.isConnected()) {
            Log.i("XmppRepository", "[$acct] [RoomHistorySummary] room=$canonicalJid mamSynced=0 skippedReason=NOT_CONNECTED")
            return false
        }

        val jobKey = compositeRoomKey(acct, canonicalJid)

        if (!session.activeMamSyncRooms.add(jobKey)) {
            if (recheckAfterOmemo) {
                session.pendingPostOmemoMamSync.add(jobKey)
            }
            Log.d(
                "XmppRepository",
                "[$acct] [RoomHistorySummary] room=$canonicalJid skippedReason=ALREADY_SYNCING (recheckAfterOmemo=$recheckAfterOmemo)"
            )
            return false
        }

        var jobStarted = false
        var success = false
        try {
            val roomMutex = session.mamSyncMutexes.getOrPut(jobKey) { Mutex() }
            val passSuccessRef = java.util.concurrent.atomic.AtomicBoolean(false)
            val job = scope.launch(Dispatchers.IO) {
                var passSuccess = false
                try {
                    withTimeout(MAM_SYNC_TOTAL_TIMEOUT_MS) {
                        roomMutex.withLock {
                            var recheckPassesRemaining = 1
                            var shouldRun = true
                            while (shouldRun) {
                                session.pendingPostOmemoMamSync.remove(jobKey)
                                runMamSyncPass(session, canonicalJid, limit)
                                shouldRun = recheckPassesRemaining > 0 &&
                                    session.pendingPostOmemoMamSync.remove(jobKey) &&
                                    session.smackConnectionManager.isConnected()
                                if (shouldRun) {
                                    recheckPassesRemaining--
                                }
                            }
                        }
                    }
                    passSuccess = true
                } catch (e: TimeoutCancellationException) {
                    Log.w("XmppRepository", "[$acct] MAM Sync timed out after ${MAM_SYNC_TOTAL_TIMEOUT_MS / 1000}s for $canonicalJid; ending pass gracefully.")
                    passSuccess = false
                } catch (e: CancellationException) {
                    passSuccess = false
                    throw e
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acct] MAM Sync exception for $canonicalJid: ${e.message}")
                    passSuccess = false
                } finally {
                    passSuccessRef.set(passSuccess)
                    session.activeMamSyncRooms.remove(jobKey)
                    session.pendingPostOmemoMamSync.remove(jobKey)
                    session.mamSyncJobs.remove(jobKey)
                }
            }
            session.mamSyncJobs[jobKey] = job
            jobStarted = true
            job.join()
            success = passSuccessRef.get() && !job.isCancelled
        } catch (e: Exception) {
            success = false
        } finally {
            if (!jobStarted) {
                session.activeMamSyncRooms.remove(jobKey)
                session.pendingPostOmemoMamSync.remove(jobKey)
                session.mamSyncJobs.remove(jobKey)
            }
        }
        return success
    }

    private suspend fun runMamSyncPass(session: XmppAccountSession, canonicalJid: String, limit: Int) {
        val acct = session.accountJid
        val (isGroup, mucSource) = detectMucJidWithSource(canonicalJid, accountJid = acct)
        val joinHistoryCount = if (isGroup) session.smackMucManager.getJoinHistoryCount(canonicalJid) else 0
        val mamSupported = if (isGroup) {
            session.smackMucManager.isMucMamSupported(canonicalJid)
        } else {
            session.smackMucManager.isPersonalMamSupported()
        }
        if (!mamSupported) {
            Log.i(
                "XmppRepository",
                "[$acct] [RoomHistorySummary] room=$canonicalJid isMuc=$isGroup (source=$mucSource) mamSupported=false joinHistory=$joinHistoryCount mamFetched=0 mamInserted=0 skippedReason=MAM_NOT_SUPPORTED"
            )
            return
        }

        val cutoffTimestamp = (System.currentTimeMillis() - OMEMO_RETRY_WINDOW_MS).coerceAtLeast(0L)
        val latestTimestamp = (if (acct.isNotBlank()) {
            database.messageDao().getLatestMessageTimestampForAccount(acct, canonicalJid)
        } else {
            database.messageDao().getLatestMessageTimestamp(canonicalJid)
        }) ?: 0L
        val earliestFailedTs = if (acct.isNotBlank()) {
            database.messageDao().getEarliestOmemoDecryptFailedTimestampForAccount(acct, canonicalJid, cutoffTimestamp)
        } else {
            database.messageDao().getEarliestOmemoDecryptFailedTimestamp(canonicalJid, cutoffTimestamp)
        }
        val localCount = if (acct.isNotBlank()) {
            database.messageDao().getMessageCountSyncForAccount(acct, canonicalJid)
        } else {
            database.messageDao().getMessageCountSync(canonicalJid)
        }
        val nonSystemCount = if (acct.isNotBlank()) {
            database.messageDao().getNonSystemMessageCountSyncForAccount(acct, canonicalJid)
        } else {
            database.messageDao().getNonSystemMessageCountSync(canonicalJid)
        }
        val incomingNonSystemCount = if (!isGroup) {
            if (acct.isNotBlank()) {
                database.messageDao().getNonSystemIncomingMessageCountSyncForAccount(acct, canonicalJid)
            } else {
                database.messageDao().getNonSystemIncomingMessageCountSync(canonicalJid)
            }
        } else 0
        val forceInitialLoad = if (isGroup) {
            localCount < 20 || nonSystemCount == 0
        } else {
            localCount == 0 || (incomingNonSystemCount == 0 && nonSystemCount < 5)
        }
        val effectiveSince = if (forceInitialLoad) {
            0L
        } else if (earliestFailedTs != null && earliestFailedTs > 0L) {
            minOf(latestTimestamp, (earliestFailedTs - 60_000L).coerceAtLeast(cutoffTimestamp))
        } else {
            latestTimestamp
        }
        Log.i(
            "XmppRepository",
            "[$acct] Starting MAM Sync for $canonicalJid (isMuc=$isGroup source=$mucSource, localCount=$localCount, nonSystemCount=$nonSystemCount, forceInitialLoad=$forceInitialLoad, since=${java.util.Date(effectiveSince)}, limit=$limit)"
        )

        val roomEntity = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, canonicalJid)
        } else {
            database.roomDao().getRoomByJid(canonicalJid)
        }
        val liveNick = session.smackMucManager.getMultiUserChat(canonicalJid)?.nickname?.toString()?.takeIf { it.isNotBlank() }
        val myNickname = liveNick
            ?: roomEntity?.myNickname?.takeIf { it.isNotBlank() }
            ?: session.accountModel.nickname
        val myJid = session.accountModel.jid.ifBlank { acct }

        val processedStanzaIdsInPass = HashSet<String>()
        val processedServerIdsInPass = HashSet<String>()
        val processedDbIdsInPass = HashSet<String>()
        var mamFetchedCount = 0
        var mamInsertedCount = 0

        val result = session.smackMucManager.fetchMamHistoryWithTimestamps(
            roomJid = canonicalJid,
            since = effectiveSince,
            before = 0L,
            limit = limit,
            isMucHint = isGroup,
            onChunkReady = { smackChunk ->
                if (smackChunk.isNotEmpty()) {
                    mamFetchedCount += smackChunk.size
                    val xmppMessages = mutableListOf<XmppMessage>()
                    try {
                        smackChunk.forEach { (smackMsg, mamStamp) ->
                            try {
                                val omemoExt = smackMsg.getExtension("encrypted", "eu.siacs.conversations.axolotl")
                                    as? org.jivesoftware.smackx.omemo.element.OmemoElement
                                if (omemoExt != null && omemoExt.isKeyTransportElement) {
                                    return@forEach
                                }
                                val omemo2MamExt = smackMsg.getExtension<org.jivesoftware.smack.packet.ExtensionElement>(
                                    "encrypted",
                                    "urn:xmpp:omemo:2"
                                )
                                if (omemo2MamExt != null && smackMsg.body.isNullOrBlank()) {
                                    val xml = try {
                                        omemo2MamExt.toXML(null as org.jivesoftware.smack.packet.XmlEnvironment?).toString()
                                    } catch (_: Throwable) { "" }
                                    if (!xml.contains("<payload", ignoreCase = true)) {
                                        return@forEach
                                    }
                                }

                                val existingId = smackMsg.stanzaId?.trim()?.ifBlank { null }
                                val serverMsgId = try {
                                    org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(smackMsg)?.id?.trim()?.ifBlank { null }
                                } catch (_: Throwable) {
                                    null
                                }
                                if ((existingId != null && existingId in processedStanzaIdsInPass) ||
                                    (serverMsgId != null && serverMsgId in processedServerIdsInPass)
                                ) {
                                    return@forEach
                                }
                                if (existingId != null) processedStanzaIdsInPass.add(existingId)
                                if (serverMsgId != null) processedServerIdsInPass.add(serverMsgId)

                                val existingMsg = (existingId?.let {
                                    if (acct.isNotBlank()) database.messageDao().getMessageByIdSyncForAccount(acct, it)
                                    else database.messageDao().getMessageByIdSync(it)
                                })
                                    ?: (serverMsgId?.let {
                                        if (acct.isNotBlank()) database.messageDao().getMessageByServerIdSyncForAccount(acct, canonicalJid, it)
                                        else database.messageDao().getMessageByServerIdSync(canonicalJid, it)
                                    })
                                if (existingMsg != null && !processedDbIdsInPass.add(existingMsg.id)) {
                                    return@forEach
                                }

                                val retryTrackingKey = existingId ?: existingMsg?.id ?: serverMsgId?.let { "mam_$it" }
                                val retryExhausted = retryTrackingKey != null &&
                                    (session.omemoDecryptFailureCounts[retryTrackingKey] ?: 0) >= MAX_OMEMO_DECRYPT_ATTEMPTS_PER_SESSION
                                val isWithinRetryWindow = existingMsg == null || existingMsg.timestamp >= cutoffTimestamp

                                val isExistingPlaceholder = existingMsg != null &&
                                    isWithinRetryWindow &&
                                    !retryExhausted &&
                                    (
                                        !existingMsg.isEncrypted ||
                                            existingMsg.status == DeliveryStatus.FAILED ||
                                            OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(existingMsg.messageType, existingMsg.body)
                                    )
                                if (omemoExt != null && ((existingMsg != null && !isExistingPlaceholder) || retryExhausted)) {
                                    return@forEach
                                }

                                var isEncryptedMsg = false
                                var isOmemoDecryptFailed = false
                                val body = if (omemoExt != null && !isGroup) {
                                    val decrypted = omemoEncryptionManager.tryDecryptStanza(smackMsg, acct)
                                    if (decrypted.isSuccess) {
                                        if (retryTrackingKey != null) {
                                            session.omemoDecryptFailureCounts.remove(retryTrackingKey)
                                        }
                                        isEncryptedMsg = true
                                        decrypted.getOrThrow()
                                    } else {
                                        if (existingId == null && serverMsgId == null) {
                                            Log.w(
                                                "XmppRepository",
                                                "[$acct] Skipping OMEMO decrypt-failed MAM stanza without stanzaId/serverMsgId in $canonicalJid (from=${smackMsg.from})"
                                            )
                                            return@forEach
                                        }
                                        if (retryTrackingKey != null) {
                                            session.omemoDecryptFailureCounts.merge(retryTrackingKey, 1, Int::plus)
                                        }
                                        if (existingMsg != null) {
                                            return@forEach
                                        }
                                        isOmemoDecryptFailed = true
                                        ""
                                    }
                                } else {
                                    smackMsg.body ?: return@forEach
                                }

                                if (isInternalControlPayload(smackMsg.subject, body)) {
                                    return@forEach
                                }

                                xmppMessages.add(
                                    parseMamSmackMessage(
                                        accountJid = acct,
                                        smackMsg = smackMsg,
                                        canonicalJid = canonicalJid,
                                        isGroup = isGroup,
                                        myNickname = myNickname,
                                        myJid = myJid,
                                        existingMsg = existingMsg,
                                        existingId = existingId,
                                        serverMsgId = serverMsgId,
                                        isEncryptedMsg = isEncryptedMsg,
                                        isOmemoDecryptFailed = isOmemoDecryptFailed,
                                        body = body,
                                        mamTimestamp = mamStamp
                                    )
                                )
                            } catch (e: Exception) {
                                Log.w("XmppRepository", "[$acct] Error parsing MAM message in chunk: ${e.message}", e)
                            }
                        }

                        if (xmppMessages.isNotEmpty()) {
                            withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                                mamInsertedCount += deduplicateAndInsertMamMessages(
                                    accountJid = acct,
                                    canonicalRoomJid = canonicalJid,
                                    xmppMessages = xmppMessages,
                                    updateRoomLastMessage = true
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acct] Error saving MAM chunk in pipeline: ${e.message}", e)
                    }
                }
            }
        )
        val skippedReason = result.exceptionOrNull()?.let { "MAM_QUERY_FAILED:${it.message}" } ?: "none"
        result.onFailure { e ->
            Log.w("XmppRepository", "[$acct] MAM Sync pass failed for $canonicalJid: ${e.message}")
        }
        Log.i(
            "XmppRepository",
            "[$acct] [RoomHistorySummary] room=$canonicalJid isMuc=$isGroup (source=$mucSource) mamSupported=$mamSupported joinHistory=$joinHistoryCount mamFetched=$mamFetchedCount mamInserted=$mamInsertedCount forceInitialLoad=$forceInitialLoad skippedReason=$skippedReason"
        )
    }

    suspend fun loadOlderMamHistory(roomJid: String, limit: Int = 100, accountJid: String? = null): Int {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        if (!session.smackConnectionManager.isConnected()) return 0

        val canonicalJid = (if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, roomJid)
        } else {
            database.roomDao().getRoomByJid(roomJid)
        })?.jid ?: roomJid.trim()
        val cutoffTimestamp = (System.currentTimeMillis() - OMEMO_RETRY_WINDOW_MS).coerceAtLeast(0L)
        val earliestTimestamp = (if (acct.isNotBlank()) {
            database.messageDao().getEarliestMessageTimestampForAccount(acct, canonicalJid)
        } else {
            database.messageDao().getEarliestMessageTimestamp(canonicalJid)
        }) ?: 0L
        val (isGroup, mucSource) = detectMucJidWithSource(canonicalJid, accountJid = acct)
        val mamSupported = if (isGroup) {
            session.smackMucManager.isMucMamSupported(canonicalJid)
        } else {
            session.smackMucManager.isPersonalMamSupported()
        }
        if (!mamSupported) {
            Log.i("XmppRepository", "[$acct] Skipping older MAM Sync for $canonicalJid: MAM not supported")
            return 0
        }
        Log.i(
            "XmppRepository",
            "[$acct] Starting older MAM Sync for $canonicalJid (isMuc=$isGroup source=$mucSource) before ${java.util.Date(earliestTimestamp)} (limit=$limit)"
        )

        val beforeParam = if (earliestTimestamp > 0L) earliestTimestamp - 1 else 0L
        val result = session.smackMucManager.fetchMamHistoryWithTimestamps(
            roomJid = canonicalJid,
            since = 0L,
            before = beforeParam,
            limit = limit,
            isMucHint = isGroup
        )
        var countAdded = 0
        result.onSuccess { messagePairs ->
            if (messagePairs.isEmpty()) {
                Log.d("XmppRepository", "[$acct] No older MAM messages found for $canonicalJid")
                return@onSuccess
            }

            Log.i("XmppRepository", "[$acct] Processing ${messagePairs.size} older MAM messages for $canonicalJid")
            val roomEntity = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, canonicalJid)
            } else {
                database.roomDao().getRoomByJid(canonicalJid)
            }
            val liveNick = session.smackMucManager.getMultiUserChat(canonicalJid)?.nickname?.toString()?.takeIf { it.isNotBlank() }
            val myNickname = liveNick
                ?: roomEntity?.myNickname?.takeIf { it.isNotBlank() }
                ?: session.accountModel.nickname
            val myJid = session.accountModel.jid.ifBlank { acct }

            val xmppMessages = mutableListOf<XmppMessage>()
            val processedStanzaIdsInPass = HashSet<String>()
            val processedServerIdsInPass = HashSet<String>()
            val processedDbIdsInPass = HashSet<String>()
            try {
                messagePairs.forEach { (smackMsg, mamStamp) ->
                    try {
                        val omemoExt = smackMsg.getExtension("encrypted", "eu.siacs.conversations.axolotl")
                            as? org.jivesoftware.smackx.omemo.element.OmemoElement
                        if (omemoExt != null && omemoExt.isKeyTransportElement) {
                            return@forEach
                        }

                        val existingId = smackMsg.stanzaId?.trim()?.ifBlank { null }
                        val serverMsgId = try {
                            org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(smackMsg)?.id?.trim()?.ifBlank { null }
                        } catch (_: Throwable) {
                            null
                        }
                        if ((existingId != null && existingId in processedStanzaIdsInPass) ||
                            (serverMsgId != null && serverMsgId in processedServerIdsInPass)
                        ) {
                            return@forEach
                        }
                        if (existingId != null) processedStanzaIdsInPass.add(existingId)
                        if (serverMsgId != null) processedServerIdsInPass.add(serverMsgId)

                        val existingMsg = (existingId?.let {
                            if (acct.isNotBlank()) database.messageDao().getMessageByIdSyncForAccount(acct, it)
                            else database.messageDao().getMessageByIdSync(it)
                        })
                            ?: (serverMsgId?.let {
                                if (acct.isNotBlank()) database.messageDao().getMessageByServerIdSyncForAccount(acct, canonicalJid, it)
                                else database.messageDao().getMessageByServerIdSync(canonicalJid, it)
                            })
                        if (existingMsg != null && !processedDbIdsInPass.add(existingMsg.id)) {
                            return@forEach
                        }

                        val retryTrackingKey = existingId ?: existingMsg?.id ?: serverMsgId?.let { "mam_$it" }
                        val retryExhausted = retryTrackingKey != null &&
                            (session.omemoDecryptFailureCounts[retryTrackingKey] ?: 0) >= MAX_OMEMO_DECRYPT_ATTEMPTS_PER_SESSION
                        val isWithinRetryWindow = existingMsg == null || existingMsg.timestamp >= cutoffTimestamp

                        val isExistingPlaceholder = existingMsg != null &&
                            isWithinRetryWindow &&
                            !retryExhausted &&
                            (
                                !existingMsg.isEncrypted ||
                                    existingMsg.status == DeliveryStatus.FAILED ||
                                    OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(existingMsg.messageType, existingMsg.body)
                            )
                        if (omemoExt != null && ((existingMsg != null && !isExistingPlaceholder) || retryExhausted)) {
                            return@forEach
                        }

                        var isEncryptedMsg = false
                        var isOmemoDecryptFailed = false
                        val body = if (omemoExt != null && !isGroup) {
                            val decrypted = omemoEncryptionManager.tryDecryptStanza(smackMsg, acct)
                            if (decrypted.isSuccess) {
                                if (retryTrackingKey != null) {
                                    session.omemoDecryptFailureCounts.remove(retryTrackingKey)
                                }
                                isEncryptedMsg = true
                                decrypted.getOrThrow()
                            } else {
                                if (existingId == null && serverMsgId == null) {
                                    Log.w(
                                        "XmppRepository",
                                        "[$acct] Skipping OMEMO decrypt-failed older MAM stanza without stanzaId/serverMsgId in $canonicalJid (from=${smackMsg.from})"
                                    )
                                    return@forEach
                                }
                                if (retryTrackingKey != null) {
                                    session.omemoDecryptFailureCounts.merge(retryTrackingKey, 1, Int::plus)
                                }
                                if (existingMsg != null) {
                                    return@forEach
                                }
                                isOmemoDecryptFailed = true
                                ""
                            }
                        } else {
                            smackMsg.body ?: return@forEach
                        }

                        if (isInternalControlPayload(smackMsg.subject, body)) {
                            return@forEach
                        }

                        xmppMessages.add(
                            parseMamSmackMessage(
                                accountJid = acct,
                                smackMsg = smackMsg,
                                canonicalJid = canonicalJid,
                                isGroup = isGroup,
                                myNickname = myNickname,
                                myJid = myJid,
                                existingMsg = existingMsg,
                                existingId = existingId,
                                serverMsgId = serverMsgId,
                                isEncryptedMsg = isEncryptedMsg,
                                isOmemoDecryptFailed = isOmemoDecryptFailed,
                                body = body,
                                mamTimestamp = mamStamp
                            )
                        )

                        if (xmppMessages.size >= 50) {
                            val chunkAdded = deduplicateAndInsertMamMessages(
                                accountJid = acct,
                                canonicalRoomJid = canonicalJid,
                                xmppMessages = xmppMessages.toList(),
                                updateRoomLastMessage = false
                            )
                            countAdded += chunkAdded
                            xmppMessages.clear()
                        }
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acct] Error parsing older MAM message: ${e.message}", e)
                    }
                }

                if (xmppMessages.isNotEmpty()) {
                    countAdded += deduplicateAndInsertMamMessages(
                        accountJid = acct,
                        canonicalRoomJid = canonicalJid,
                        xmppMessages = xmppMessages,
                        updateRoomLastMessage = false
                    )
                    xmppMessages.clear()
                }
            } finally {
                if (xmppMessages.isNotEmpty()) {
                    try {
                        withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                            val partialAdded = deduplicateAndInsertMamMessages(
                                accountJid = acct,
                                canonicalRoomJid = canonicalJid,
                                xmppMessages = xmppMessages,
                                updateRoomLastMessage = false
                            )
                            if (countAdded == 0) countAdded = partialAdded
                        }
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acct] Error saving accumulated older MAM messages in finally: ${e.message}")
                    }
                }
            }
        }
        return countAdded
    }

    fun getRoomConfig(roomJid: String, accountJid: String? = null): Flow<RoomConfigEntity?> {
        val cleanAcct = normalizeBareJid(accountJid).ifBlank {
            activeSelectedRoomPair?.takeIf { it.second.equals(roomJid.trim(), ignoreCase = true) }?.first.orEmpty()
        }
        return (if (cleanAcct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigForAccount(cleanAcct, roomJid)
        } else {
            database.roomConfigDao().getRoomConfig(roomJid)
        }).map { it?.withDecryptedPassword() }
    }

    suspend fun getRoomConfigSync(roomJid: String, accountJid: String? = null): RoomConfigEntity? {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        return (if (acct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigSyncForAccount(acct, roomJid)
        } else {
            database.roomConfigDao().getRoomConfigSync(roomJid)
        })?.withDecryptedPassword()
    }

    suspend fun saveRoomConfig(config: RoomConfigEntity) {
        val acct = normalizeBareJid(config.accountJid).ifBlank { resolveAccountForRoom(config.roomJid) }
        val scopedConfig = (if (config.accountJid != acct && acct.isNotBlank()) config.copy(accountJid = acct) else config).let {
            it.copy(password = LocalSecretCipher.encryptNullable(it.password))
        }
        database.roomConfigDao().insertOrUpdateConfig(scopedConfig)
        if (acct.isNotBlank()) {
            database.roomDao().updateAutoJoinForAccount(acct, scopedConfig.roomJid, scopedConfig.isAutoJoin)
            if (scopedConfig.password != null) {
                database.roomDao().updatePasswordForAccount(acct, scopedConfig.roomJid, scopedConfig.password)
            }
        } else {
            database.roomDao().updateAutoJoin(scopedConfig.roomJid, scopedConfig.isAutoJoin)
            if (scopedConfig.password != null) {
                database.roomDao().updatePassword(scopedConfig.roomJid, scopedConfig.password)
            }
        }
    }

    suspend fun toggleSaveRoom(roomJid: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        val normRoom = normalizeBareJid(roomJid)
        session.bookmarkSyncMutex.withLock {
            val room = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, roomJid)
                    ?: database.roomDao().getRoomByJidForAccount("", roomJid)
            } else {
                database.roomDao().getRoomByJid(roomJid)
            }
            val config = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, roomJid)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", roomJid)
            } else {
                database.roomConfigDao().getRoomConfigSync(roomJid)
            }
            val targetAcct = room?.accountJid?.takeIf { it.isNotBlank() }
                ?: config?.accountJid?.takeIf { it.isNotBlank() }
                ?: acct
            val isCurrentlyBookmarked = (room?.isBookmarked == true) || (config?.isBookmarked == true)
            val newBookmarkState = !isCurrentlyBookmarked
            val resolvedAutoJoin = if (!newBookmarkState) {
                false
            } else {
                when {
                    config != null && room != null -> config.isAutoJoin && room.isAutoJoin
                    config != null -> config.isAutoJoin
                    room != null -> room.isAutoJoin
                    else -> true
                }
            }
            if (normRoom.isNotBlank()) {
                session.recentLocalBookmarkAutoJoin[normRoom] = System.currentTimeMillis() to resolvedAutoJoin
            }

            if (room != null) {
                database.roomDao().updateBookmarkForAccount(room.accountJid, room.jid, newBookmarkState)
                if (!newBookmarkState) {
                    database.roomDao().updateAutoJoinForAccount(room.accountJid, room.jid, false)
                }
            }

            if (config != null) {
                database.roomConfigDao().updateBookmarkForAccount(config.accountJid, config.roomJid, newBookmarkState)
                if (!newBookmarkState) {
                    database.roomConfigDao().updateAutoJoinForAccount(config.accountJid, config.roomJid, false)
                }
            } else {
                val newConfig = RoomConfigEntity(
                    roomJid = roomJid,
                    roomName = room?.name ?: roomJid.substringBefore("@"),
                    nickname = room?.myNickname?.takeIf { it.isNotBlank() } ?: session.accountModel.nickname,
                    isAutoJoin = resolvedAutoJoin,
                    isBookmarked = newBookmarkState,
                    isGroupChat = room?.isGroupChat ?: isMucJid(roomJid, targetAcct),
                    accountJid = targetAcct
                )
                database.roomConfigDao().insertOrUpdateConfig(newConfig)
            }

            val isGroup = room?.isGroupChat ?: config?.isGroupChat ?: isMucJid(roomJid, targetAcct)
            if (isGroup) {
                if (newBookmarkState) {
                    removePendingBookmarkOp("pending_bm_del", targetAcct, roomJid)
                    if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                        val pass = LocalSecretCipher.decryptNullable(config?.password) ?: LocalSecretCipher.decryptNullable(room?.password)
                        val res = session.smackMucManager.saveBookmark(
                            roomJid = roomJid,
                            name = room?.name ?: roomJid.substringBefore("@"),
                            nickname = room?.myNickname?.takeIf { it.isNotBlank() }
                                ?: config?.nickname?.takeIf { it.isNotBlank() }
                                ?: session.accountModel.nickname,
                            password = pass,
                            autoJoin = resolvedAutoJoin
                        )
                        if (res.isFailure) {
                            addPendingBookmarkOp("pending_bm_upsert", targetAcct, roomJid)
                        } else {
                            removePendingBookmarkOp("pending_bm_upsert", targetAcct, roomJid)
                        }
                    } else {
                        addPendingBookmarkOp("pending_bm_upsert", targetAcct, roomJid)
                    }
                } else {
                    removePendingBookmarkOp("pending_bm_upsert", targetAcct, roomJid)
                    if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                        val res = session.smackMucManager.removeBookmark(roomJid)
                        if (res.isFailure) {
                            addPendingBookmarkOp("pending_bm_del", targetAcct, roomJid)
                        } else {
                            removePendingBookmarkOp("pending_bm_del", targetAcct, roomJid)
                        }
                    } else {
                        addPendingBookmarkOp("pending_bm_del", targetAcct, roomJid)
                    }
                }
            }
        }
    }

    suspend fun saveRoom(
        roomJid: String,
        roomName: String,
        nickname: String,
        topic: String = "",
        password: String? = null,
        accountJid: String? = null,
        isAutoJoin: Boolean? = null,
        assumeGroupChat: Boolean = false
    ): Result<Unit> {
        val cleanJid = roomJid.trim().substringBefore("/")
        if (cleanJid.isBlank() || !cleanJid.contains("@") || cleanJid.contains(" ")) {
            return Result.failure(IllegalArgumentException("Format JID room tidak valid."))
        }
        val validBareJid = try {
            org.jxmpp.jid.impl.JidCreate.entityBareFrom(cleanJid).toString()
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("Format JID room tidak valid."))
        }

        val acct = resolveAccountForRoom(validBareJid, accountJid)
        val session = resolveSession(acct, validBareJid)
        val name = if (roomName.isNotBlank()) roomName.trim() else "# " + validBareJid.substringBefore("@")
        val nick = if (nickname.isNotBlank()) nickname.trim() else session.accountModel.nickname.ifBlank { session.accountModel.username.ifBlank { "User" } }
        val cleanPassword = password?.trim()?.takeIf { it.isNotEmpty() }
        val normValid = normalizeBareJid(validBareJid)

        return session.bookmarkSyncMutex.withLock {
            val existingConfig = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, validBareJid)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", validBareJid)
            } else {
                database.roomConfigDao().getRoomConfigSync(validBareJid)
            }
            val existingRoom = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, validBareJid)
                    ?: database.roomDao().getRoomByJidForAccount("", validBareJid)
            } else {
                database.roomDao().getRoomByJid(validBareJid)
            }
            val targetAcct = existingRoom?.accountJid?.takeIf { it.isNotBlank() }
                ?: existingConfig?.accountJid?.takeIf { it.isNotBlank() }
                ?: acct
            val isGroup = existingRoom?.isGroupChat
                ?: existingConfig?.isGroupChat
                ?: if (assumeGroupChat) true else detectMucJidWithSource(validBareJid, accountJid = targetAcct).first
            if (!isGroup) {
                return@withLock Result.failure(IllegalArgumentException("Hanya room grup MUC yang dapat disimpan ke bookmark."))
            }
            val resolvedAutoJoin = isAutoJoin ?: when {
                existingConfig != null && existingRoom != null -> existingConfig.isAutoJoin && existingRoom.isAutoJoin
                existingConfig != null -> existingConfig.isAutoJoin
                existingRoom != null -> existingRoom.isAutoJoin
                else -> true
            }
            val prevRecent = if (normValid.isNotBlank()) session.recentLocalBookmarkAutoJoin[normValid] else null
            if (normValid.isNotBlank()) {
                session.recentLocalBookmarkAutoJoin[normValid] = System.currentTimeMillis() to resolvedAutoJoin
            }
            val finalPassword = cleanPassword ?: LocalSecretCipher.decryptNullable(existingConfig?.password) ?: LocalSecretCipher.decryptNullable(existingRoom?.password)
            val encryptedFinalPassword = LocalSecretCipher.encryptNullable(finalPassword)
            val isOnlineAuth = session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()
            if (isGroup && isOnlineAuth) {
                val saveRes = session.smackMucManager.saveBookmark(
                    roomJid = validBareJid,
                    name = name,
                    nickname = nick,
                    password = finalPassword,
                    autoJoin = resolvedAutoJoin
                )
                if (saveRes.isFailure) {
                    if (normValid.isNotBlank()) {
                        if (prevRecent != null) session.recentLocalBookmarkAutoJoin[normValid] = prevRecent
                        else session.recentLocalBookmarkAutoJoin.remove(normValid)
                    }
                    return@withLock Result.failure(saveRes.exceptionOrNull() ?: IllegalStateException("Gagal menyimpan bookmark ke server."))
                }
                removePendingBookmarkOp("pending_bm_del", targetAcct, validBareJid)
                removePendingBookmarkOp("pending_bm_upsert", targetAcct, validBareJid)
            } else if (isGroup) {
                removePendingBookmarkOp("pending_bm_del", targetAcct, validBareJid)
                addPendingBookmarkOp("pending_bm_upsert", targetAcct, validBareJid)
            }

            val config = (existingConfig ?: RoomConfigEntity(
                roomJid = validBareJid,
                roomName = name,
                nickname = nick,
                password = encryptedFinalPassword,
                subject = topic,
                isBookmarked = true,
                isAutoJoin = resolvedAutoJoin,
                isGroupChat = isGroup,
                accountJid = targetAcct
            )).copy(
                roomName = name,
                nickname = nick,
                password = encryptedFinalPassword,
                subject = if (topic.isNotBlank()) topic else (existingConfig?.subject ?: ""),
                isBookmarked = true,
                isAutoJoin = resolvedAutoJoin,
                isGroupChat = isGroup
            )
            database.roomConfigDao().insertOrUpdateConfig(config)
            val cacheKey = compositeRoomKey(config.accountJid, validBareJid)
            roomConfigGroupChatCache[cacheKey] = isGroup
            session.smackAvatarManager.getAvatar(validBareJid)

            if (existingRoom != null) {
                database.roomDao().insertOrUpdateRoom(
                    existingRoom.copy(
                        name = name,
                        topic = if (topic.isNotBlank()) topic else existingRoom.topic,
                        myNickname = nick,
                        password = encryptedFinalPassword,
                        isBookmarked = true,
                        isAutoJoin = resolvedAutoJoin,
                        isGroupChat = isGroup
                    )
                )
            } else {
                val newRoom = RoomEntity(
                    jid = validBareJid,
                    name = name,
                    topic = topic.ifBlank { "Ruangan Tersimpan" },
                    myNickname = nick,
                    occupantCount = 1,
                    unreadCount = 0,
                    lastMessageText = "Ruangan disimpan ke favorit",
                    lastMessageTime = System.currentTimeMillis(),
                    isJoined = false,
                    isBookmarked = true,
                    myRole = OccupantRole.PARTICIPANT,
                    myAffiliation = OccupantAffiliation.MEMBER,
                    colorHex = randomColorForRoom(validBareJid),
                    password = encryptedFinalPassword,
                    isAutoJoin = resolvedAutoJoin,
                    isGroupChat = isGroup,
                    accountJid = targetAcct
                )
                database.roomDao().insertOrUpdateRoom(newRoom)
            }
            roomGroupChatCache[cacheKey] = isGroup
            Result.success(Unit)
        }
    }

    suspend fun ensureDirectChatRoom(
        contactJid: String,
        displayName: String,
        myNickname: String,
        accountJid: String? = null
    ) = withContext(Dispatchers.IO) {
        val cleanJid = contactJid.substringBefore("/").trim()
        if (cleanJid.isBlank()) return@withContext
        val acct = resolveAccountForRoom(cleanJid, accountJid)
        val session = resolveSession(acct, cleanJid)
        val name = displayName.trim().ifBlank { cleanJid.substringBefore("@") }
        val nick = myNickname.trim().ifBlank { session.accountModel.nickname.ifBlank { "User" } }

        val existingRoom = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, cleanJid)
        } else {
            database.roomDao().getRoomByJid(cleanJid)
        }
        if (existingRoom != null) {
            if (existingRoom.name != name && name.isNotBlank()) {
                database.roomDao().insertOrUpdateRoom(existingRoom.copy(name = name, myNickname = nick))
            }
        } else {
            val newRoom = RoomEntity(
                jid = cleanJid,
                name = name,
                topic = "Obrolan Langsung (1-on-1)",
                myNickname = nick,
                occupantCount = 2,
                unreadCount = 0,
                lastMessageText = "",
                lastMessageTime = System.currentTimeMillis(),
                isJoined = true,
                isBookmarked = false,
                myRole = OccupantRole.MEMBER,
                myAffiliation = OccupantAffiliation.MEMBER,
                colorHex = randomColorForRoom(cleanJid),
                isAutoJoin = false,
                isGroupChat = false,
                accountJid = acct
            )
            database.roomDao().insertOrUpdateRoom(newRoom)
        }
    }

    suspend fun removeSavedRoom(roomJid: String, accountJid: String? = null): Result<Unit> {
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isBlank()) {
            return Result.failure(IllegalArgumentException("JID room tidak valid."))
        }
        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val session = resolveSession(acct, cleanRoom)
        return session.bookmarkSyncMutex.withLock {
            val existingRoom = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                    ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
            } else {
                database.roomDao().getRoomByJid(cleanRoom)
            }
            val existingConfig = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
            } else {
                database.roomConfigDao().getRoomConfigSync(cleanRoom)
            }
            val isGroup = existingRoom?.isGroupChat ?: existingConfig?.isGroupChat ?: isMucJid(cleanRoom, acct)
            val targetAcct = existingRoom?.accountJid?.takeIf { it.isNotBlank() } ?: existingConfig?.accountJid?.takeIf { it.isNotBlank() } ?: acct
            session.recentLocalBookmarkAutoJoin[cleanRoom] = System.currentTimeMillis() to false
            if (targetAcct.isNotBlank()) {
                database.roomDao().updateBookmarkForAccount(targetAcct, cleanRoom, false)
                database.roomDao().updateAutoJoinForAccount(targetAcct, cleanRoom, false)
                database.roomConfigDao().updateBookmarkForAccount(targetAcct, cleanRoom, false)
                database.roomConfigDao().updateAutoJoinForAccount(targetAcct, cleanRoom, false)
                if (existingRoom != null && !existingRoom.accountJid.equals(targetAcct, ignoreCase = true)) {
                    database.roomDao().updateBookmarkForAccount(existingRoom.accountJid, cleanRoom, false)
                    database.roomDao().updateAutoJoinForAccount(existingRoom.accountJid, cleanRoom, false)
                }
                if (existingConfig != null && !existingConfig.accountJid.equals(targetAcct, ignoreCase = true)) {
                    database.roomConfigDao().updateBookmarkForAccount(existingConfig.accountJid, cleanRoom, false)
                    database.roomConfigDao().updateAutoJoinForAccount(existingConfig.accountJid, cleanRoom, false)
                }
            } else {
                database.roomDao().updateBookmarkForAccount("", cleanRoom, false)
                database.roomDao().updateAutoJoinForAccount("", cleanRoom, false)
                database.roomConfigDao().updateBookmarkForAccount("", cleanRoom, false)
                database.roomConfigDao().updateAutoJoinForAccount("", cleanRoom, false)
            }

            if (isGroup) {
                removePendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
                if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                    val res = session.smackMucManager.removeBookmark(cleanRoom)
                    if (res.isFailure) {
                        addPendingBookmarkOp("pending_bm_del", targetAcct, cleanRoom)
                        return@withLock Result.failure(res.exceptionOrNull() ?: IllegalStateException("Gagal menghapus bookmark dari server."))
                    } else {
                        removePendingBookmarkOp("pending_bm_del", targetAcct, cleanRoom)
                    }
                } else {
                    addPendingBookmarkOp("pending_bm_del", targetAcct, cleanRoom)
                }
            }
            Result.success(Unit)
        }
    }

    private fun isBookmarkStorageUnsupportedError(error: Throwable?): Boolean {
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is org.jivesoftware.smack.XMPPException.XMPPErrorException) {
                val cond = cur.stanzaError?.condition
                if (cond == org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable ||
                    cond == org.jivesoftware.smack.packet.StanzaError.Condition.feature_not_implemented
                ) {
                    return true
                }
            }
            cur = cur.cause
        }
        return false
    }

    private fun isTransientBookmarkSyncError(error: Throwable?): Boolean {
        var cur: Throwable? = error
        while (cur != null) {
            if (cur is org.jivesoftware.smack.SmackException.NoResponseException ||
                cur is org.jivesoftware.smack.SmackException.NotConnectedException ||
                cur is org.jivesoftware.smack.SmackException.NotLoggedInException ||
                cur is java.io.IOException ||
                cur is java.util.concurrent.TimeoutException ||
                cur is InterruptedException
            ) {
                return true
            }
            if (cur is IllegalStateException) {
                val msg = cur.message.orEmpty()
                if (msg.contains("No active XMPP connection", ignoreCase = true) ||
                    msg.contains("User not authenticated", ignoreCase = true)
                ) {
                    return true
                }
            }
            cur = cur.cause
        }
        return false
    }

    suspend fun updateRoomAutoJoin(roomJid: String, isAutoJoin: Boolean, accountJid: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isBlank()) return@withContext Result.failure(IllegalArgumentException("JID room tidak valid."))
        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val initialSession = resolveSession(acct, cleanRoom)

        initialSession.bookmarkSyncMutex.withLock {
            val existingRoom = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                    ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
            } else {
                database.roomDao().getRoomByJid(cleanRoom)
            }
            val existingConfig = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
            } else {
                database.roomConfigDao().getRoomConfigSync(cleanRoom)
            }
            val targetAcct = existingRoom?.accountJid?.takeIf { it.isNotBlank() }
                ?: existingConfig?.accountJid?.takeIf { it.isNotBlank() }
                ?: acct
            val session = if (targetAcct.equals(initialSession.accountJid, ignoreCase = true)) {
                initialSession
            } else {
                resolveSession(targetAcct, cleanRoom)
            }

            val isBookmarked = (existingConfig?.isBookmarked == true) ||
                (existingRoom?.isBookmarked == true) ||
                (existingConfig == null && existingRoom == null)
            val isGroup = existingRoom?.isGroupChat ?: existingConfig?.isGroupChat ?: isMucJid(cleanRoom, targetAcct)

            val prevRecent = session.recentLocalBookmarkAutoJoin[cleanRoom]
            session.recentLocalBookmarkAutoJoin[cleanRoom] = System.currentTimeMillis() to isAutoJoin

            if (isBookmarked && isGroup) {
                removePendingBookmarkOp("pending_bm_del", targetAcct, cleanRoom)
                if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                    val res = session.smackMucManager.saveBookmark(
                        roomJid = cleanRoom,
                        name = existingConfig?.roomName?.takeIf { it.isNotBlank() }
                            ?: existingRoom?.name?.takeIf { it.isNotBlank() }
                            ?: cleanRoom.substringBefore("@"),
                        nickname = existingConfig?.nickname?.takeIf { it.isNotBlank() }
                            ?: existingRoom?.myNickname?.takeIf { it.isNotBlank() }
                            ?: session.accountModel.nickname,
                        password = LocalSecretCipher.decryptNullable(existingConfig?.password) ?: LocalSecretCipher.decryptNullable(existingRoom?.password),
                        autoJoin = isAutoJoin
                    )
                    if (res.isFailure) {
                        val err = res.exceptionOrNull()
                        when {
                            isBookmarkStorageUnsupportedError(err) -> {
                                removePendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
                            }
                            isTransientBookmarkSyncError(err) -> {
                                // Network/timeout failure while toggling: persist local Auto-Join state now and retry on reconnect.
                                addPendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
                            }
                            else -> {
                                if (prevRecent != null) session.recentLocalBookmarkAutoJoin[cleanRoom] = prevRecent
                                else session.recentLocalBookmarkAutoJoin.remove(cleanRoom)
                                return@withLock Result.failure(err ?: IllegalStateException("Gagal memperbarui auto-join di server."))
                            }
                        }
                    } else {
                        removePendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
                    }
                } else {
                    addPendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
                }
            }

            if (existingConfig != null) {
                database.roomConfigDao().updateAutoJoinForAccount(existingConfig.accountJid, existingConfig.roomJid, isAutoJoin)
                if (!existingConfig.roomJid.equals(cleanRoom, ignoreCase = true)) {
                    database.roomConfigDao().updateAutoJoinForAccount(existingConfig.accountJid, cleanRoom, isAutoJoin)
                }
                if (targetAcct.isNotBlank() && !existingConfig.accountJid.equals(targetAcct, ignoreCase = true)) {
                    database.roomConfigDao().updateAutoJoinForAccount(targetAcct, cleanRoom, isAutoJoin)
                }
            } else {
                database.roomConfigDao().insertOrUpdateConfig(
                    RoomConfigEntity(
                        roomJid = cleanRoom,
                        roomName = existingRoom?.name ?: cleanRoom.substringBefore("@"),
                        nickname = existingRoom?.myNickname?.ifBlank { session.accountModel.nickname }
                            ?: session.accountModel.nickname,
                        password = existingRoom?.password,
                        isAutoJoin = isAutoJoin,
                        isBookmarked = isBookmarked,
                        colorHex = existingRoom?.colorHex ?: randomColorForRoom(cleanRoom),
                        isGroupChat = isGroup,
                        accountJid = targetAcct
                    )
                )
            }
            if (targetAcct.isNotBlank()) {
                database.roomConfigDao().updateAutoJoinForAccount("", cleanRoom, isAutoJoin)
            }

            if (existingRoom != null) {
                database.roomDao().updateAutoJoinForAccount(existingRoom.accountJid, existingRoom.jid, isAutoJoin)
                if (!existingRoom.jid.equals(cleanRoom, ignoreCase = true)) {
                    database.roomDao().updateAutoJoinForAccount(existingRoom.accountJid, cleanRoom, isAutoJoin)
                }
                if (targetAcct.isNotBlank() && !existingRoom.accountJid.equals(targetAcct, ignoreCase = true)) {
                    database.roomDao().updateAutoJoinForAccount(targetAcct, cleanRoom, isAutoJoin)
                }
            }
            if (targetAcct.isNotBlank()) {
                database.roomDao().updateAutoJoinForAccount("", cleanRoom, isAutoJoin)
            }

            Result.success(Unit)
        }
    }

    suspend fun updateRoomPassword(roomJid: String, password: String?, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val encrypted = LocalSecretCipher.encryptNullable(password)
        if (acct.isNotBlank()) {
            database.roomConfigDao().updatePasswordForAccount(acct, roomJid, encrypted)
            database.roomDao().updatePasswordForAccount(acct, roomJid, encrypted)
        } else {
            database.roomConfigDao().updatePassword(roomJid, encrypted)
            database.roomDao().updatePassword(roomJid, encrypted)
        }
    }

    suspend fun configureRoom(
        roomJid: String,
        roomName: String? = null,
        description: String? = null,
        subject: String? = null,
        isPersistent: Boolean = true,
        isPublic: Boolean = true,
        isMembersOnly: Boolean = false,
        isModerated: Boolean = false,
        allowSubjectChange: Boolean = true,
        password: String? = null,
        maxUsers: Int? = null,
        enableLogging: Boolean = true,
        allowInvites: Boolean = true,
        whois: String? = null,
        accountJid: String? = null
    ): Result<Unit> {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        val result = session.smackMucManager.configureRoom(
            roomJid = roomJid,
            roomName = roomName,
            description = description,
            subject = subject,
            isPersistent = isPersistent,
            isPublic = isPublic,
            isMembersOnly = isMembersOnly,
            isModerated = isModerated,
            allowSubjectChange = allowSubjectChange,
            password = password,
            maxUsers = maxUsers,
            enableLogging = enableLogging,
            allowInvites = allowInvites,
            whois = whois
        )
        if (result.isSuccess) {
            val existing = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, roomJid)
            } else {
                database.roomDao().getRoomByJid(roomJid)
            }
            if (existing != null) {
                database.roomDao().insertOrUpdateRoom(
                    existing.copy(
                        name = roomName ?: existing.name,
                        topic = subject ?: existing.topic,
                        password = password?.ifBlank { null }
                    )
                )
            }
        }
        return result
    }

    suspend fun getRoomInfo(roomJid: String, accountJid: String? = null): Result<org.jivesoftware.smackx.muc.RoomInfo> {
        return resolveSession(accountJid, roomJid).smackMucManager.getRoomInfo(roomJid)
    }

    suspend fun getRoomConfiguration(roomJid: String, accountJid: String? = null): Result<com.ndregil.inchat.data.model.RoomServerConfig> {
        return resolveSession(accountJid, roomJid).smackMucManager.getRoomConfiguration(roomJid)
    }

    data class RoomNicknameResult(
        val nickname: String,
        val appliedLive: Boolean
    )

    suspend fun updateRoomNickname(
        roomJid: String,
        nickname: String,
        accountJid: String? = null
    ): Result<String> = updateRoomNicknameWithStatus(
        roomJid = roomJid,
        nickname = nickname,
        accountJid = accountJid,
        syncBookmark = false
    ).map { it.nickname }

    suspend fun updateRoomNicknameWithStatus(
        roomJid: String,
        nickname: String,
        accountJid: String? = null,
        syncBookmark: Boolean = false
    ): Result<RoomNicknameResult> = withContext(Dispatchers.IO) {
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("JID room tidak valid."))
        }
        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val session = resolveSession(acct, cleanRoom)
        val strings = com.ndregil.inchat.ui.i18n.getAppStrings(session.smackMucManager.activeLanguageCode)
        val cleanNick = nickname.trim()
        if (cleanNick.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException(strings.bookmarkNickEmptyError))
        }
        if (cleanNick.contains('/') || cleanNick.any { it.isISOControl() }) {
            return@withContext Result.failure(IllegalArgumentException(strings.nicknameInvalidError))
        }
        try {
            org.jxmpp.jid.parts.Resourcepart.from(cleanNick)
        } catch (_: Exception) {
            return@withContext Result.failure(IllegalArgumentException(strings.nicknameInvalidError))
        }

        val isOnlineAuth = session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()
        val isJoined = session.smackMucManager.isRoomJoined(cleanRoom)
        val appliedLive = isOnlineAuth && isJoined

        val confirmedNick = if (appliedLive) {
            val changeResult = session.smackMucManager.changeNickname(cleanRoom, cleanNick)
            if (changeResult.isFailure) {
                return@withContext Result.failure(changeResult.exceptionOrNull() ?: IllegalStateException("Failed to change nickname."))
            }
            changeResult.getOrNull()?.takeIf { it.isNotBlank() } ?: cleanNick
        } else {
            cleanNick
        }

        val existingRoom = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
        } else {
            database.roomDao().getRoomByJid(cleanRoom)
        }
        val existingCfg = if (acct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
        } else {
            database.roomConfigDao().getRoomConfigSync(cleanRoom)
        }

        val isGroup = existingRoom?.isGroupChat ?: existingCfg?.isGroupChat ?: isMucJid(cleanRoom, acct)
        val isBookmarked = existingRoom?.isBookmarked == true || existingCfg?.isBookmarked == true
        val effectiveAutoJoin = when {
            existingRoom != null && existingCfg != null -> existingRoom.isAutoJoin && existingCfg.isAutoJoin
            existingCfg != null -> existingCfg.isAutoJoin
            existingRoom != null -> existingRoom.isAutoJoin
            else -> false
        }

        if (syncBookmark || !isBookmarked) {
            if (existingCfg != null) {
                database.roomConfigDao().insertOrUpdateConfig(existingCfg.copy(nickname = confirmedNick))
            } else if (existingRoom != null) {
                database.roomConfigDao().insertOrUpdateConfig(
                    RoomConfigEntity(
                        roomJid = existingRoom.jid,
                        roomName = existingRoom.name.ifBlank { cleanRoom.substringBefore("@") },
                        nickname = confirmedNick,
                        password = existingRoom.password,
                        isAutoJoin = effectiveAutoJoin,
                        notificationsEnabled = true,
                        subject = existingRoom.topic,
                        isBookmarked = isBookmarked,
                        colorHex = existingRoom.colorHex,
                        bubbleTheme = existingRoom.bubbleTheme,
                        wallpaperStyle = existingRoom.wallpaperStyle,
                        isGroupChat = isGroup,
                        accountJid = existingRoom.accountJid.ifBlank { acct }
                    )
                )
            } else if (acct.isNotBlank()) {
                database.roomConfigDao().updateNicknameForAccount(acct, cleanRoom, confirmedNick)
            } else {
                database.roomConfigDao().updateNickname(cleanRoom, confirmedNick)
            }
        }

        if (existingRoom != null) {
            database.roomDao().insertOrUpdateRoom(existingRoom.copy(myNickname = confirmedNick))
        } else if (acct.isNotBlank()) {
            database.roomDao().updateNicknameForAccount(acct, cleanRoom, confirmedNick)
        } else {
            database.roomDao().updateNickname(cleanRoom, confirmedNick)
        }

        if (syncBookmark && isBookmarked && isGroup) {
            val targetName = existingCfg?.roomName?.takeIf { it.isNotBlank() }
                ?: existingRoom?.name?.takeIf { it.isNotBlank() }
                ?: cleanRoom.substringBefore("@")
            val targetPass = LocalSecretCipher.decryptNullable(existingCfg?.password) ?: LocalSecretCipher.decryptNullable(existingRoom?.password)
            if (isOnlineAuth) {
                scope.launch(Dispatchers.IO) {
                    session.bookmarkSyncMutex.withLock {
                        val latestRoom = if (acct.isNotBlank()) {
                            database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                                ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
                        } else {
                            database.roomDao().getRoomByJid(cleanRoom)
                        }
                        val latestCfg = if (acct.isNotBlank()) {
                            database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                                ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
                        } else {
                            database.roomConfigDao().getRoomConfigSync(cleanRoom)
                        }
                        val latestAutoJoin = when {
                            latestRoom != null && latestCfg != null -> latestRoom.isAutoJoin && latestCfg.isAutoJoin
                            latestCfg != null -> latestCfg.isAutoJoin
                            latestRoom != null -> latestRoom.isAutoJoin
                            else -> effectiveAutoJoin
                        }
                        val saveRes = session.smackMucManager.saveBookmark(
                            roomJid = cleanRoom,
                            name = targetName,
                            nickname = confirmedNick,
                            password = targetPass,
                            autoJoin = latestAutoJoin
                        )
                        if (saveRes.isFailure) {
                            addPendingBookmarkOp("pending_bm_upsert", acct, cleanRoom)
                        } else {
                            removePendingBookmarkOp("pending_bm_upsert", acct, cleanRoom)
                        }
                    }
                }
            } else {
                addPendingBookmarkOp("pending_bm_upsert", acct, cleanRoom)
            }
        }

        Result.success(RoomNicknameResult(nickname = confirmedNick, appliedLive = appliedLive))
    }

    suspend fun updateRoomThemeAndWallpaper(roomJid: String, bubbleTheme: String, wallpaperStyle: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        if (acct.isNotBlank()) {
            database.roomConfigDao().updateThemeAndWallpaperForAccount(acct, roomJid, bubbleTheme, wallpaperStyle)
            database.roomDao().updateThemeAndWallpaperForAccount(acct, roomJid, bubbleTheme, wallpaperStyle)
        } else {
            database.roomConfigDao().updateThemeAndWallpaper(roomJid, bubbleTheme, wallpaperStyle)
            database.roomDao().updateThemeAndWallpaper(roomJid, bubbleTheme, wallpaperStyle)
        }
    }

    suspend fun updateRoomColor(roomJid: String, colorHex: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        if (acct.isNotBlank()) {
            database.roomConfigDao().updateColorForAccount(acct, roomJid, colorHex)
            database.roomDao().updateColorForAccount(acct, roomJid, colorHex)
        } else {
            database.roomConfigDao().updateColor(roomJid, colorHex)
            database.roomDao().updateColor(roomJid, colorHex)
        }
    }

    suspend fun updateBookmarkPassword(roomJid: String, password: String?, accountJid: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("JID room tidak valid."))
        }
        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val session = resolveSession(acct, cleanRoom)
        val cleanPass = password?.trim()?.takeIf { it.isNotEmpty() }

        session.bookmarkSyncMutex.withLock {
            val existingRoom = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                    ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
            } else {
                database.roomDao().getRoomByJid(cleanRoom)
            }
            val existingCfg = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
            } else {
                database.roomConfigDao().getRoomConfigSync(cleanRoom)
            }
            val targetAcct = existingRoom?.accountJid?.takeIf { it.isNotBlank() } ?: existingCfg?.accountJid?.takeIf { it.isNotBlank() } ?: acct
            val isGroup = existingRoom?.isGroupChat ?: existingCfg?.isGroupChat ?: isMucJid(cleanRoom, targetAcct)
            val effectiveAutoJoin = when {
                existingRoom != null && existingCfg != null -> existingRoom.isAutoJoin && existingCfg.isAutoJoin
                existingCfg != null -> existingCfg.isAutoJoin
                existingRoom != null -> existingRoom.isAutoJoin
                else -> false
            }

            val isOnlineAuth = session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()
            if (isGroup && isOnlineAuth) {
                val saveRes = session.smackMucManager.saveBookmark(
                    roomJid = cleanRoom,
                    name = existingCfg?.roomName?.takeIf { it.isNotBlank() } ?: existingRoom?.name ?: cleanRoom.substringBefore("@"),
                    nickname = existingCfg?.nickname?.takeIf { it.isNotBlank() }
                        ?: existingRoom?.myNickname?.takeIf { it.isNotBlank() }
                        ?: session.accountModel.nickname,
                    password = cleanPass,
                    autoJoin = effectiveAutoJoin
                )
                if (saveRes.isFailure) {
                    return@withLock Result.failure(saveRes.exceptionOrNull() ?: IllegalStateException("Gagal menyimpan bookmark ke server."))
                }
                removePendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
            } else if (isGroup) {
                addPendingBookmarkOp("pending_bm_upsert", targetAcct, cleanRoom)
            }

            val encryptedCleanPass = LocalSecretCipher.encryptNullable(cleanPass)
            if (existingCfg != null) {
                database.roomConfigDao().updatePasswordForAccount(existingCfg.accountJid, cleanRoom, encryptedCleanPass)
                if (targetAcct.isNotBlank() && !existingCfg.accountJid.equals(targetAcct, ignoreCase = true)) {
                    database.roomConfigDao().updatePasswordForAccount(targetAcct, cleanRoom, encryptedCleanPass)
                }
            } else {
                database.roomConfigDao().insertOrUpdateConfig(
                    RoomConfigEntity(
                        roomJid = cleanRoom,
                        roomName = existingRoom?.name ?: cleanRoom.substringBefore("@"),
                        nickname = existingRoom?.myNickname?.ifBlank { session.accountModel.nickname } ?: session.accountModel.nickname,
                        password = encryptedCleanPass,
                        isAutoJoin = effectiveAutoJoin,
                        isBookmarked = existingRoom?.isBookmarked ?: true,
                        colorHex = existingRoom?.colorHex ?: randomColorForRoom(cleanRoom),
                        isGroupChat = isGroup,
                        accountJid = targetAcct
                    )
                )
            }

            if (existingRoom != null) {
                database.roomDao().updatePasswordForAccount(existingRoom.accountJid, cleanRoom, encryptedCleanPass)
                if (targetAcct.isNotBlank() && !existingRoom.accountJid.equals(targetAcct, ignoreCase = true)) {
                    database.roomDao().updatePasswordForAccount(targetAcct, cleanRoom, encryptedCleanPass)
                }
            }
            Result.success(Unit)
        }
    }

    suspend fun updateBookmarkRoomNameAndNick(
        roomJid: String,
        newName: String,
        newNick: String,
        accountJid: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("JID room tidak valid."))
        }
        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val session = resolveSession(acct, cleanRoom)
        val strings = com.ndregil.inchat.ui.i18n.getAppStrings(session.smackMucManager.activeLanguageCode)
        val cleanName = newName.trim()
        val cleanNick = newNick.trim()

        if (cleanNick.isNotBlank()) {
            if (cleanNick.contains('/') || cleanNick.any { it.isISOControl() }) {
                return@withContext Result.failure(IllegalArgumentException(strings.nicknameInvalidError))
            }
            try {
                org.jxmpp.jid.parts.Resourcepart.from(cleanNick)
            } catch (_: Exception) {
                return@withContext Result.failure(IllegalArgumentException(strings.nicknameInvalidError))
            }
        }

        session.bookmarkSyncMutex.withLock {
            val existingRoom = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                    ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
            } else {
                database.roomDao().getRoomByJid(cleanRoom)
            }
            val existingCfg = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
            } else {
                database.roomConfigDao().getRoomConfigSync(cleanRoom)
            }

            val isGroup = existingRoom?.isGroupChat ?: existingCfg?.isGroupChat ?: isMucJid(cleanRoom, acct)
            val effectiveAutoJoin = when {
                existingRoom != null && existingCfg != null -> existingRoom.isAutoJoin && existingCfg.isAutoJoin
                existingCfg != null -> existingCfg.isAutoJoin
                existingRoom != null -> existingRoom.isAutoJoin
                else -> false
            }

            val targetName = cleanName.ifBlank {
                existingCfg?.roomName?.takeIf { it.isNotBlank() }
                    ?: existingRoom?.name?.takeIf { it.isNotBlank() }
                    ?: cleanRoom.substringBefore("@")
            }
            val targetNick = cleanNick.ifBlank {
                existingCfg?.nickname?.takeIf { it.isNotBlank() }
                    ?: existingRoom?.myNickname?.takeIf { it.isNotBlank() }
                    ?: session.accountModel.nickname.ifBlank { session.accountModel.username.ifBlank { "User" } }
            }

            val resolvedConfigName = if (cleanName.isNotBlank()) {
                cleanName
            } else {
                existingCfg?.roomName?.takeIf { it.isNotBlank() } ?: targetName
            }
            val resolvedConfigNick = if (cleanNick.isNotBlank()) {
                cleanNick
            } else {
                existingCfg?.nickname?.takeIf { it.isNotBlank() } ?: targetNick
            }

            val updatedCfg = (existingCfg ?: RoomConfigEntity(
                roomJid = existingRoom?.jid ?: cleanRoom,
                roomName = resolvedConfigName,
                nickname = resolvedConfigNick,
                password = existingRoom?.password,
                isAutoJoin = effectiveAutoJoin,
                notificationsEnabled = true,
                subject = existingRoom?.topic.orEmpty(),
                isBookmarked = true,
                colorHex = existingRoom?.colorHex ?: randomColorForRoom(cleanRoom),
                bubbleTheme = existingRoom?.bubbleTheme ?: "dregil-theme",
                wallpaperStyle = existingRoom?.wallpaperStyle ?: "default",
                isGroupChat = isGroup,
                accountJid = existingRoom?.accountJid?.takeIf { it.isNotBlank() } ?: acct
            )).copy(
                roomName = resolvedConfigName,
                nickname = resolvedConfigNick,
                isBookmarked = true
            )
            database.roomConfigDao().insertOrUpdateConfig(updatedCfg)
            roomConfigGroupChatCache[compositeRoomKey(updatedCfg.accountJid, cleanRoom)] = updatedCfg.isGroupChat

            // Only keep bookmark metadata in sync on room row; do NOT overwrite active room's myNickname.
            if (existingRoom != null && (cleanName.isNotBlank() || !existingRoom.isBookmarked)) {
                database.roomDao().insertOrUpdateRoom(
                    existingRoom.copy(
                        name = if (cleanName.isNotBlank()) cleanName else existingRoom.name,
                        isBookmarked = true
                    )
                )
            }

            // Sync bookmark update to XMPP server (XEP-0048/XEP-0402) asynchronously without blocking local save.
            if (isGroup) {
                val bmAcct = updatedCfg.accountJid.ifBlank { acct }
                val bmPass = LocalSecretCipher.decryptNullable(updatedCfg.password) ?: LocalSecretCipher.decryptNullable(existingRoom?.password)
                val isOnlineAuth = session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()
                if (isOnlineAuth) {
                    removePendingBookmarkOp("pending_bm_del", bmAcct, cleanRoom)
                    scope.launch(Dispatchers.IO) {
                        session.bookmarkSyncMutex.withLock {
                            val latestRoom = if (acct.isNotBlank()) {
                                database.roomDao().getRoomByJidForAccount(acct, cleanRoom)
                                    ?: database.roomDao().getRoomByJidForAccount("", cleanRoom)
                            } else {
                                database.roomDao().getRoomByJid(cleanRoom)
                            }
                            val latestCfg = if (acct.isNotBlank()) {
                                database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
                                    ?: database.roomConfigDao().getRoomConfigSyncForAccount("", cleanRoom)
                            } else {
                                database.roomConfigDao().getRoomConfigSync(cleanRoom)
                            }
                            val latestAutoJoin = when {
                                latestRoom != null && latestCfg != null -> latestRoom.isAutoJoin && latestCfg.isAutoJoin
                                latestCfg != null -> latestCfg.isAutoJoin
                                latestRoom != null -> latestRoom.isAutoJoin
                                else -> effectiveAutoJoin
                            }
                            val saveRes = session.smackMucManager.saveBookmark(
                                roomJid = cleanRoom,
                                name = resolvedConfigName,
                                nickname = resolvedConfigNick,
                                password = bmPass,
                                autoJoin = latestAutoJoin
                            )
                            if (saveRes.isFailure) {
                                addPendingBookmarkOp("pending_bm_upsert", bmAcct, cleanRoom)
                            } else {
                                removePendingBookmarkOp("pending_bm_upsert", bmAcct, cleanRoom)
                            }
                        }
                    }
                } else {
                    removePendingBookmarkOp("pending_bm_del", bmAcct, cleanRoom)
                    addPendingBookmarkOp("pending_bm_upsert", bmAcct, cleanRoom)
                }
            }

            Result.success(Unit)
        }
    }

    suspend fun getRoomEntity(roomJid: String, accountJid: String? = null): com.ndregil.inchat.data.local.entity.RoomEntity? {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        return if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, roomJid)
        } else {
            database.roomDao().getRoomByJid(roomJid)
        }
    }

    suspend fun clearRoomChatHistory(roomJid: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        if (acct.isNotBlank()) {
            database.messageDao().clearRoomMessagesForAccount(acct, roomJid)
            val room = database.roomDao().getRoomByJidForAccount(acct, roomJid)
            if (room != null) {
                if (!room.isGroupChat && !room.isBookmarked) {
                    database.roomDao().deleteRoomForAccount(acct, roomJid)
                } else {
                    database.roomDao().updateLastMessageForAccount(acct, roomJid, "", 0L, 0)
                    database.roomDao().resetUnreadCountForAccount(acct, roomJid)
                }
            }
        } else {
            database.messageDao().clearRoomMessages(roomJid)
            val room = database.roomDao().getRoomByJid(roomJid)
            if (room != null) {
                if (!room.isGroupChat && !room.isBookmarked) {
                    database.roomDao().deleteRoom(roomJid)
                } else {
                    database.roomDao().updateLastMessage(roomJid, "", 0L, 0)
                    database.roomDao().resetUnreadCount(roomJid)
                }
            }
        }
    }

    suspend fun closeConversation(roomJid: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        if (acct.isNotBlank()) {
            val room = database.roomDao().getRoomByJidForAccount(acct, roomJid)
            if (room != null) {
                if (!room.isGroupChat && !room.isBookmarked) {
                    database.roomDao().deleteRoomForAccount(acct, roomJid)
                } else {
                    database.roomDao().updateLastMessageForAccount(acct, roomJid, "", 0L, 0)
                    database.roomDao().resetUnreadCountForAccount(acct, roomJid)
                }
            }
        } else {
            val room = database.roomDao().getRoomByJid(roomJid)
            if (room != null) {
                if (!room.isGroupChat && !room.isBookmarked) {
                    database.roomDao().deleteRoom(roomJid)
                } else {
                    database.roomDao().updateLastMessage(roomJid, "", 0L, 0)
                    database.roomDao().resetUnreadCount(roomJid)
                }
            }
        }
    }

    fun searchRoomChatHistory(roomJid: String, query: String, accountJid: String? = null): Flow<List<XmppMessage>> {
        val cleanAcct = normalizeBareJid(accountJid).ifBlank {
            activeSelectedRoomPair?.takeIf { it.second.equals(roomJid.trim(), ignoreCase = true) }?.first.orEmpty()
        }
        val flow = if (cleanAcct.isNotBlank()) {
            database.messageDao().searchMessagesForAccount(cleanAcct, roomJid, query)
        } else {
            database.messageDao().searchMessages(roomJid, query)
        }
        return flow.map { list ->
            list.map { it.toModel() }
        }
    }

    suspend fun updateMessageDeliveryStatus(messageId: String, status: DeliveryStatus, accountJid: String? = null) {
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            database.messageDao().updateMessageStatusForAccount(cleanAcct, messageId, status)
        } else {
            database.messageDao().updateMessageStatus(messageId, status)
        }
    }

    suspend fun deleteMessageById(id: String, accountJid: String? = null) = withContext(Dispatchers.IO) {
        try {
            val cleanAcct = normalizeBareJid(accountJid)
            if (cleanAcct.isNotBlank()) {
                database.messageDao().deleteMessageForAccount(cleanAcct, id)
            } else {
                database.messageDao().deleteMessage(id)
            }
        } catch (e: Exception) {
            Log.w("XmppRepository", "Failed to delete message $id: ${e.message}")
        }
    }

    suspend fun sendMessage(
        roomJid: String,
        text: String,
        myNickname: String,
        replyToMessageId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null,
        allowPlaintextOnce: Boolean = false,
        replyToTargetJid: String? = null,
        accountJid: String? = null
    ): SendMessageOutcome = withContext(Dispatchers.IO) {
        val rawCleanJid = roomJid.trim()
        if (rawCleanJid.isBlank() || text.isBlank()) return@withContext SendMessageOutcome.Failed("Pesan kosong.", null)
        val acct = resolveAccountForRoom(rawCleanJid, accountJid)
        val session = resolveSession(acct, rawCleanJid)
        val cleanJid = (if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, rawCleanJid)
        } else {
            database.roomDao().getRoomByJid(rawCleanJid)
        })?.jid ?: rawCleanJid

        val myJid = session.accountModel.jid.ifBlank { acct }
        val isGroup = isMucJid(cleanJid, acct)
        val bareTargetJid = if (!isGroup) omemoEncryptionManager.toBareJid(cleanJid) else cleanJid
        val urls = com.ndregil.inchat.util.MediaUrlUtils.extractUrls(text)
        val standaloneImageUrl = urls.firstOrNull { com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(it) }
        val isStandaloneUrl = text.trim().startsWith("http", ignoreCase = true) && urls.size == 1 && !text.trim().contains(Regex("\\s"))
        val stanzaId = java.util.UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        val isImage = standaloneImageUrl != null

        val isOmemoActive = !isGroup && !allowPlaintextOnce && omemoEncryptionManager.isOmemoEnabledFor(bareTargetJid, acct)

        val cleanBodyForStorage = if (!replyToSender.isNullOrBlank() || !replyToText.isNullOrBlank() || !replyToMessageId.isNullOrBlank()) {
            val noLegacy = text.replace(Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*"""), "")
                .replace(Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+"""), "")
                .trim()
            if (noLegacy.isNotBlank()) noLegacy else text
        } else text

        val initialMsg = XmppMessage(
            id = stanzaId,
            roomJid = cleanJid,
            senderJid = myJid,
            senderNickname = myNickname,
            avatarKey = myJid,
            senderClientCaps = buildOwnClientCaps(acct),
            body = cleanBodyForStorage,
            timestamp = timestamp,
            isMine = true,
            messageType = when {
                isImage && isStandaloneUrl -> MessageType.FILE
                isGroup -> MessageType.GROUPCHAT
                else -> MessageType.CHAT
            },
            status = DeliveryStatus.SENDING,
            replyToMessageId = replyToMessageId,
            replyToSender = replyToSender,
            replyToText = replyToText,
            fileUrl = standaloneImageUrl ?: if (isStandaloneUrl) urls.firstOrNull() else null,
            fileMimeType = when {
                standaloneImageUrl != null -> com.ndregil.inchat.util.MediaUrlUtils.inferImageMimeType(standaloneImageUrl)
                isStandaloneUrl -> "application/octet-stream"
                else -> null
            },
            fileName = if (isStandaloneUrl) "Lampiran" else null,
            isEncrypted = false,
            stanzaId = stanzaId,
            accountJid = acct
        )

        session.incomingMessageMutex.withLock {
            try {
                database.messageDao().insertMessage(initialMsg.toEntity(acct))
                val existing = if (acct.isNotBlank()) {
                    database.roomDao().getRoomByJidForAccount(acct, cleanJid)
                } else {
                    database.roomDao().getRoomByJid(cleanJid)
                }
                val previewText = if (isImage && isStandaloneUrl) "[Gambar] $cleanBodyForStorage" else cleanBodyForStorage
                if (existing != null) {
                    if (acct.isNotBlank()) {
                        database.roomDao().updateLastMessageForAccount(acct, cleanJid, previewText, timestamp, 0)
                    } else {
                        database.roomDao().updateLastMessage(cleanJid, previewText, timestamp, 0)
                    }
                } else {
                    val existingCfgAutoJoin = if (isGroup) {
                        val cfg = if (acct.isNotBlank()) {
                            database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanJid)
                        } else {
                            database.roomConfigDao().getRoomConfigSync(cleanJid)
                        }
                        cfg?.isAutoJoin ?: false
                    } else false
                    val newRoom = RoomEntity(
                        jid = cleanJid,
                        name = cleanJid.substringBefore("@"),
                        topic = if (isGroup) "Ruangan MUC" else "Obrolan Langsung (1-on-1)",
                        myNickname = myNickname,
                        occupantCount = if (isGroup) 1 else 2,
                        unreadCount = 0,
                        lastMessageText = previewText,
                        lastMessageTime = timestamp,
                        isJoined = true,
                        isBookmarked = false,
                        myRole = if (isGroup) OccupantRole.PARTICIPANT else OccupantRole.MEMBER,
                        myAffiliation = OccupantAffiliation.MEMBER,
                        colorHex = randomColorForRoom(cleanJid),
                        isAutoJoin = existingCfgAutoJoin,
                        isGroupChat = isGroup,
                        accountJid = acct
                    )
                    database.roomDao().insertOrUpdateRoom(newRoom)
                }
            } catch (e: Exception) {
                Log.e("XmppRepository", "[$acct] Failed optimistic local insert for $cleanJid: ${e.message}")
            }
        }

        var textToSend = cleanBodyForStorage
        var targetLangCode: String? = null
        try {
            val prefs = translationPreferences.first()
            if (!isStandaloneUrl && prefs.translateOutgoing) {
                val outgoingTarget = prefs.outgoingLanguageCode?.takeIf { it.isNotBlank() } ?: prefs.targetLanguageCode
                val translated = translationService.translateText(
                    text = text,
                    targetLangCode = outgoingTarget,
                    skipHeuristics = true
                )
                translationAttempted["${acct}|$stanzaId"] = outgoingTarget
                if (!translated.isNullOrBlank()) {
                    textToSend = translated
                    targetLangCode = outgoingTarget
                }
            }
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$acct] Failed to translate outgoing message: ${e.message}")
        }

        if (textToSend != text && targetLangCode != null) {
            try {
                if (acct.isNotBlank()) {
                    database.messageDao().updateMessageTranslationForAccount(acct, stanzaId, textToSend, targetLangCode)
                } else {
                    database.messageDao().updateMessageTranslation(stanzaId, textToSend, targetLangCode)
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acct] Failed to pre-update outgoing translation: ${e.message}")
            }
        }

        val isUrlFinal = textToSend.trim().startsWith("http", ignoreCase = true)
        val replyWire = com.ndregil.inchat.data.network.Xep0461ReplyHelper.buildReplyWireBody(
            cleanBody = textToSend,
            replyToMessageId = replyToMessageId,
            replyToSender = replyToSender,
            replyToText = replyToText,
            useMentionFallback = cleanJid.equals(JELAJAH_MUC_JID, ignoreCase = true)
        )

        if (isOmemoActive && !isGroup) {
            val connection = if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                session.smackConnectionManager.getRawConnection()
            } else null

            if (connection == null) {
                val reason = "Koneksi XMPP terputus. Pesan OMEMO tidak dikirim dalam teks biasa."
                if (acct.isNotBlank()) {
                    database.messageDao().updateMessageFailureForAccount(
                        acct, stanzaId, DeliveryStatus.FAILED, false, cleanBodyForStorage
                    )
                    database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: $cleanBodyForStorage", timestamp, 0)
                } else {
                    database.messageDao().updateMessageFailure(
                        stanzaId, DeliveryStatus.FAILED, false, cleanBodyForStorage
                    )
                    database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: $cleanBodyForStorage", timestamp, 0)
                }
                _autoJoinEvents.emit("Gagal OMEMO: $reason")
                checkAndReconnectIfNeeded(targetAccountJid = acct)
                return@withContext SendMessageOutcome.Failed(reason, stanzaId)
            }

            val encRes = omemoEncryptionManager.encryptDirectMessage(
                targetBareJidStr = bareTargetJid,
                plaintext = replyWire.wireBody,
                stanzaId = stanzaId,
                accountJid = acct
            )

            if (encRes.isSuccess) {
                return@withContext try {
                    val encStanza = encRes.getOrNull()!!.apply {
                        com.ndregil.inchat.data.network.Xep0461ReplyHelper.attachReplyExtensions(
                            message = this,
                            replyToMessageId = replyToMessageId,
                            replyToTargetJid = replyToTargetJid ?: bareTargetJid,
                            fallbackEndCodePoints = replyWire.fallbackEndCodePoints
                        )
                        if (!hasExtension("markable", "urn:xmpp:chat-markers:0")) {
                            addExtension(
                                org.jivesoftware.smack.packet.StandardExtensionElement
                                    .builder("markable", "urn:xmpp:chat-markers:0")
                                    .build()
                            )
                        }
                        session.chatStateManager.attachActiveStateToOutgoingMessage(this)
                    }
                    connection.sendStanza(encStanza)
                    session.chatStateManager.notifyMessageSent(cleanJid)
                    if (acct.isNotBlank()) {
                        database.messageDao().updateMessageStatusAndEncryptedForAccount(acct, stanzaId, DeliveryStatus.SENT, true)
                    } else {
                        database.messageDao().updateMessageStatusAndEncrypted(stanzaId, DeliveryStatus.SENT, true)
                    }
                    Log.i("XmppRepository", "[$acct] Sent 1-on-1 OMEMO encrypted stanza to $bareTargetJid (id=$stanzaId)")
                    SendMessageOutcome.Sent
                } catch (e: Exception) {
                    val reason = "Gagal mengirim stanza OMEMO: ${e.message ?: "kesalahan jaringan"}"
                    Log.e("XmppRepository", "[$acct] Failed sending OMEMO stanza to $bareTargetJid: $reason", e)
                    if (acct.isNotBlank()) {
                        database.messageDao().updateMessageFailureForAccount(
                            acct, stanzaId, DeliveryStatus.FAILED, false, cleanBodyForStorage
                        )
                        database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: $cleanBodyForStorage", timestamp, 0)
                    } else {
                        database.messageDao().updateMessageFailure(
                            stanzaId, DeliveryStatus.FAILED, false, cleanBodyForStorage
                        )
                        database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: $cleanBodyForStorage", timestamp, 0)
                    }
                    _autoJoinEvents.emit("Gagal OMEMO: $reason")
                    SendMessageOutcome.Failed(reason, stanzaId)
                }
            } else {
                val ex = encRes.exceptionOrNull()
                val reason = omemoEncryptionManager.resolveExceptionMessage(ex)
                Log.w("XmppRepository", "[$acct] OMEMO encryption blocked/failed for $bareTargetJid (NO plaintext fallback): $reason")
                if (acct.isNotBlank()) {
                    database.messageDao().updateMessageFailureForAccount(
                        acct, stanzaId, DeliveryStatus.FAILED, false, cleanBodyForStorage
                    )
                    database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: $cleanBodyForStorage", timestamp, 0)
                } else {
                    database.messageDao().updateMessageFailure(
                        stanzaId, DeliveryStatus.FAILED, false, cleanBodyForStorage
                    )
                    database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: $cleanBodyForStorage", timestamp, 0)
                }
                return@withContext when (ex) {
                    is OmemoUnsupportedContactException -> SendMessageOutcome.OmemoUnsupported(reason, stanzaId)
                    is OmemoUndecidedDevicesException -> SendMessageOutcome.OmemoUndecidedDevices(
                        targetBareJid = ex.targetBareJid,
                        devices = ex.devices,
                        reason = reason,
                        failedMessageId = stanzaId
                    )
                    else -> {
                        _autoJoinEvents.emit("Gagal OMEMO: $reason")
                        SendMessageOutcome.Failed(reason, stanzaId)
                    }
                }
            }
        }

        var isSentSuccessfully = false

        if (!isSentSuccessfully && session.smackConnectionManager.isConnected() && session.smackMucManager.isRoomJoined(cleanJid)) {
            val sendRes = session.smackMucManager.sendMessage(
                roomJid = cleanJid,
                body = replyWire.wireBody,
                stanzaId = stanzaId,
                oobUrl = if (isUrlFinal && isStandaloneUrl) textToSend.trim() else null,
                replyToMessageId = replyToMessageId,
                replyToTargetJid = replyToTargetJid,
                replyFallbackEnd = replyWire.fallbackEndCodePoints
            )
            isSentSuccessfully = sendRes.isSuccess
            if (isSentSuccessfully) {
                session.chatStateManager.notifyMessageSent(cleanJid)
            } else {
                Log.w("XmppRepository", "[$acct] Failed to send MUC message to $cleanJid: ${sendRes.exceptionOrNull()?.message}")
            }
        }

        if (!isSentSuccessfully && !isGroup && session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
            try {
                val conn = session.smackConnectionManager.getRawConnection()
                if (conn != null) {
                    val targetJid = org.jxmpp.jid.impl.JidCreate.from(bareTargetJid)
                    val msgStanza = org.jivesoftware.smack.packet.Message(targetJid, org.jivesoftware.smack.packet.Message.Type.chat).apply {
                        body = replyWire.wireBody
                        setStanzaId(stanzaId)
                        if (isUrlFinal && isStandaloneUrl) {
                            val oob = org.jivesoftware.smack.packet.StandardExtensionElement
                                .builder("x", "jabber:x:oob")
                                .addElement("url", textToSend.trim())
                                .build()
                            addExtension(oob)
                        }
                        com.ndregil.inchat.data.network.Xep0461ReplyHelper.attachReplyExtensions(
                            message = this,
                            replyToMessageId = replyToMessageId,
                            replyToTargetJid = replyToTargetJid ?: bareTargetJid,
                            fallbackEndCodePoints = replyWire.fallbackEndCodePoints
                        )
                        if (!hasExtension(
                                org.jivesoftware.smackx.receipts.DeliveryReceiptRequest.ELEMENT,
                                org.jivesoftware.smackx.receipts.DeliveryReceipt.NAMESPACE
                            )
                        ) {
                            org.jivesoftware.smackx.receipts.DeliveryReceiptRequest.addTo(this)
                        }
                        if (!hasExtension("markable", "urn:xmpp:chat-markers:0")) {
                            addExtension(
                                org.jivesoftware.smack.packet.StandardExtensionElement
                                    .builder("markable", "urn:xmpp:chat-markers:0")
                                    .build()
                            )
                        }
                        session.chatStateManager.attachActiveStateToOutgoingMessage(this)
                    }
                    conn.sendStanza(msgStanza)
                    session.chatStateManager.notifyMessageSent(cleanJid)
                    isSentSuccessfully = true
                    Log.i("XmppRepository", "[$acct] Sent 1-on-1 direct XMPP stanza to $bareTargetJid (id=$stanzaId)")
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acct] Failed to send 1-on-1 direct stanza to $bareTargetJid: ${e.message}")
            }
        }

        try {
            if (acct.isNotBlank()) {
                database.messageDao().updateMessageStatusIfSendingForAccount(
                    acct,
                    stanzaId,
                    if (isSentSuccessfully) DeliveryStatus.SENT else DeliveryStatus.FAILED
                )
            } else {
                database.messageDao().updateMessageStatusIfSending(
                    stanzaId,
                    if (isSentSuccessfully) DeliveryStatus.SENT else DeliveryStatus.FAILED
                )
            }
            if (!isSentSuccessfully) {
                checkAndReconnectIfNeeded(targetAccountJid = acct)
            }
        } catch (e: Exception) {
            Log.e("XmppRepository", "[$acct] Failed updating status for $stanzaId: ${e.message}")
        }

        return@withContext if (isSentSuccessfully) {
            SendMessageOutcome.Sent
        } else {
            SendMessageOutcome.Failed("Gagal mengirim pesan ke $cleanJid", stanzaId)
        }
    }

    /**
     * Applies an incoming XEP-0308 message correction only after verifying the sender identity
     * matches the original stored message author (preventing spoofing).
     */
    private suspend fun applyIncomingMessageCorrection(
        session: XmppAccountSession,
        roomJid: String,
        senderJid: String,
        senderNickname: String,
        isMineSender: Boolean,
        originalId: String,
        newBody: String,
        correctionTimestamp: Long
    ) {
        val acct = session.accountJid
        val cleanRoom = normalizeBareJid(roomJid)
        val trimmedNewBody = newBody.trim()
        if (cleanRoom.isBlank() || originalId.isBlank() || trimmedNewBody.isBlank()) return

        session.incomingMessageMutex.withLock {
            try {
                val existing = if (acct.isNotBlank()) {
                    database.messageDao().getMessageByAnyIdSyncForAccount(acct, cleanRoom, originalId)
                } else {
                    database.messageDao().getMessageByAnyIdSync(cleanRoom, originalId)
                } ?: return@withLock

                val senderBare = normalizeBareJid(senderJid)
                val existingBare = normalizeBareJid(existing.senderJid)
                val senderVerified = when {
                    isMineSender && existing.isMine -> true
                    !isMineSender && !existing.isMine && senderNickname.isNotBlank() &&
                        existing.senderNickname.equals(senderNickname, ignoreCase = true) -> true
                    !isMineSender && !existing.isMine && senderBare.isNotBlank() &&
                        existingBare.isNotBlank() && senderBare == existingBare -> true
                    else -> false
                }
                if (!senderVerified) {
                    Log.w(
                        "XmppRepository",
                        "[$acct] Rejected XEP-0308 correction for $originalId in $cleanRoom: sender mismatch ($senderJid vs ${existing.senderJid})"
                    )
                    return@withLock
                }

                if (acct.isNotBlank()) {
                    database.messageDao().updateMessageEditedBodyForAccount(acct, cleanRoom, existing.id, trimmedNewBody, correctionTimestamp)
                } else {
                    database.messageDao().updateMessageEditedBody(cleanRoom, existing.id, trimmedNewBody, correctionTimestamp)
                }
                Log.i("XmppRepository", "[$acct] Applied XEP-0308 correction to ${existing.id} in $cleanRoom")
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acct] Error applying XEP-0308 correction: ${e.message}")
            }
        }
    }

    /**
     * XEP-0308: Sends a correction for an existing outgoing message and updates local Room DB.
     */
    suspend fun editMessage(
        roomJid: String,
        targetMessage: XmppMessage,
        newBody: String,
        accountJid: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedNewBody = newBody.trim()
        if (trimmedNewBody.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Isi pesan tidak boleh kosong."))
        }
        val acct = resolveAccountForRoom(roomJid, accountJid ?: targetMessage.accountJid)
        val session = resolveSession(acct, roomJid)
        val cleanRoom = normalizeBareJid(roomJid)
        val targetId = targetMessage.stanzaId?.takeIf { it.isNotBlank() } ?: targetMessage.id
        val newStanzaId = java.util.UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val isGroup = isMucJid(cleanRoom, acct)

        val sendResult: Result<Unit> = if (isGroup) {
            session.smackMucManager.sendMessageCorrection(cleanRoom, targetId, trimmedNewBody, newStanzaId)
        } else {
            val bareTargetJid = omemoEncryptionManager.toBareJid(cleanRoom)
            val isOmemo = targetMessage.isEncrypted || omemoEncryptionManager.isOmemoEnabledFor(bareTargetJid, acct)
            val conn = session.smackConnectionManager.getRawConnection()
            if (conn == null || !conn.isAuthenticated) {
                Result.failure(IllegalStateException("XMPP tidak terhubung."))
            } else if (isOmemo) {
                val encRes = omemoEncryptionManager.encryptDirectMessage(
                    targetBareJidStr = bareTargetJid,
                    plaintext = trimmedNewBody,
                    stanzaId = newStanzaId,
                    accountJid = acct
                )
                encRes.mapCatching { encStanza ->
                    encStanza.addExtension(
                        org.jivesoftware.smack.packet.StandardExtensionElement
                            .builder("replace", com.ndregil.inchat.data.network.MucMessageListener.NS_MESSAGE_CORRECT)
                            .addAttribute("id", targetId)
                            .build()
                    )
                    session.chatStateManager.attachActiveStateToOutgoingMessage(encStanza)
                    conn.sendStanza(encStanza)
                }
            } else {
                runCatching {
                    val targetJid = org.jxmpp.jid.impl.JidCreate.from(bareTargetJid)
                    val msg = org.jivesoftware.smack.packet.Message(targetJid, org.jivesoftware.smack.packet.Message.Type.chat).apply {
                        body = trimmedNewBody
                        setStanzaId(newStanzaId)
                        addExtension(
                            org.jivesoftware.smack.packet.StandardExtensionElement
                                .builder("replace", com.ndregil.inchat.data.network.MucMessageListener.NS_MESSAGE_CORRECT)
                                .addAttribute("id", targetId)
                                .build()
                        )
                        session.chatStateManager.attachActiveStateToOutgoingMessage(this)
                    }
                    conn.sendStanza(msg)
                }
            }
        }

        if (sendResult.isSuccess) {
            if (acct.isNotBlank()) {
                database.messageDao().updateMessageEditedBodyForAccount(acct, cleanRoom, targetMessage.id, trimmedNewBody, now)
            } else {
                database.messageDao().updateMessageEditedBody(cleanRoom, targetMessage.id, trimmedNewBody, now)
            }
            session.chatStateManager.notifyMessageSent(cleanRoom)
        }
        sendResult
    }

    fun onUserTypingChanged(roomJid: String, isComposing: Boolean, accountJid: String? = null) {
        val acct = normalizeBareJid(accountJid).ifBlank { resolveSession(null, roomJid).accountJid }
        val session = resolveSession(acct, roomJid)
        val isGroup = roomGroupChatCache[compositeRoomKey(acct, roomJid)] == true ||
            session.smackMucManager.isRoomInActiveMucs(roomJid) ||
            session.smackMucManager.isRoomJoined(roomJid)
        session.chatStateManager.onUserTypingChanged(roomJid, isComposing, isGroup)
    }

    suspend fun sendDirectMucInvite(
        targetJid: String,
        roomJid: String,
        password: String? = null,
        reason: String? = null,
        isContinue: Boolean = false,
        accountJid: String? = null
    ): Result<Unit> {
        val cleanTarget = targetJid.trim().substringBefore("/")
        val cleanRoom = roomJid.trim().substringBefore("/")
        if (!com.ndregil.inchat.data.network.Xep0249DirectInviteManager.isValidBareJid(cleanTarget) ||
            !com.ndregil.inchat.data.network.Xep0249DirectInviteManager.isValidBareJid(cleanRoom)
        ) {
            return Result.failure(IllegalArgumentException("JID target atau JID room tidak valid."))
        }

        val acct = resolveAccountForRoom(cleanRoom, accountJid)
        val session = resolveSession(acct, cleanRoom)
        val effectivePassword = password?.takeIf { it.isNotBlank() } ?: run {
            val cfg = if (acct.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanRoom)
            } else {
                database.roomConfigDao().getRoomConfigSync(cleanRoom)
            }
            LocalSecretCipher.decryptNullable(cfg?.password)
        }

        val isJoined = session.smackMucManager.isRoomJoined(cleanRoom)
        val membersOnly = if (isJoined) session.smackMucManager.isRoomMembersOnly(cleanRoom) else null

        // XMPP best practice:
        // - Members-only rooms require XEP-0045 mediated invites so the room grants membership.
        // - Open/password-protected rooms use XEP-0249 direct invites (carrying the password if set).
        if (isJoined && (membersOnly == true || (membersOnly == null && effectivePassword.isNullOrBlank()))) {
            val mediatedResult = session.smackMucManager.sendMediatedInvite(
                roomJid = cleanRoom,
                targetJid = cleanTarget,
                reason = reason
            )
            if (mediatedResult.isSuccess) return mediatedResult
            if (membersOnly == true) {
                return mediatedResult
            }
        }

        return session.directInviteManager.sendDirectInvite(
            targetJid = cleanTarget,
            roomJid = cleanRoom,
            password = effectivePassword,
            reason = reason,
            isContinue = isContinue
        )
    }

    suspend fun acceptDirectMucInvite(invite: com.ndregil.inchat.data.model.DirectMucInvite): Result<Unit> {
        val session = resolveSession(invite.accountJid, invite.roomJid)
        val defaultNick = session.accountModel.nickname
            .ifBlank { session.accountModel.username.ifBlank { session.accountJid.substringBefore("@") } }
        return joinRoom(
            roomJid = invite.roomJid,
            name = invite.roomJid.substringBefore("@"),
            nickname = defaultNick,
            password = invite.password.orEmpty(),
            isAutoRejoin = false,
            accountJid = session.accountJid
        ).onSuccess {
            session.directInviteManager.dismissInvite(invite.id)
        }.map { Unit }
    }

    fun declineDirectMucInvite(inviteId: String, accountJid: String? = null) {
        val targetSessions = if (!accountJid.isNullOrBlank()) {
            listOfNotNull(getSession(accountJid))
        } else {
            sessions.values.toList()
        }
        targetSessions.forEach { session ->
            val pending = session.directInviteManager.getPendingInviteById(inviteId)
            session.directInviteManager.dismissInvite(inviteId)
            if (pending != null && pending.isMediated) {
                scope.launch(Dispatchers.IO) {
                    session.directInviteManager.sendMediatedDecline(
                        roomJid = pending.roomJid,
                        inviterJid = pending.fromJid
                    )
                }
            }
        }
    }

    suspend fun sendFileViaJingleP2p(
        peerJid: String,
        fileUri: android.net.Uri,
        fileName: String? = null,
        mimeType: String? = null,
        accountJid: String? = null
    ): Result<String> {
        val acct = resolveAccountForRoom(peerJid, accountJid)
        val session = resolveSession(acct, peerJid)
        val result = session.jingleFileTransferManager.sendFileViaJingle(
            peerJid = peerJid,
            fileUri = fileUri,
            explicitFileName = fileName,
            explicitMimeType = mimeType
        )
        if (result.isSuccess) {
            val barePeer = normalizeBareJid(peerJid)
            val myNick = session.accountModel.nickname.ifBlank { session.accountModel.username }
            val previewName = fileName ?: fileUri.lastPathSegment ?: "File P2P"
            val outgoingMsg = XmppMessage(
                id = "jingle_${result.getOrNull()}",
                roomJid = barePeer,
                senderJid = session.accountModel.jid.ifBlank { acct },
                senderNickname = myNick,
                avatarKey = session.accountModel.jid.ifBlank { acct },
                body = "📤 P2P Jingle: $previewName",
                timestamp = System.currentTimeMillis(),
                isMine = true,
                messageType = MessageType.FILE,
                status = DeliveryStatus.SENDING,
                fileUrl = fileUri.toString(),
                fileMimeType = mimeType ?: "application/octet-stream",
                fileName = previewName,
                accountJid = acct
            )
            processIncomingMessage(outgoingMsg, acct)
        }
        return result
    }

    fun acceptJingleFileTransfer(sid: String, accountJid: String? = null) {
        val session = if (!accountJid.isNullOrBlank()) getSession(accountJid) else {
            sessions.values.firstOrNull { s -> s.jingleFileTransferManager.transfers.value.any { it.sid == sid } }
        }
        session?.jingleFileTransferManager?.acceptTransfer(sid)
    }

    fun declineJingleFileTransfer(sid: String, accountJid: String? = null) {
        val session = if (!accountJid.isNullOrBlank()) getSession(accountJid) else {
            sessions.values.firstOrNull { s -> s.jingleFileTransferManager.transfers.value.any { it.sid == sid } }
        }
        session?.jingleFileTransferManager?.declineTransfer(sid)
    }

    fun dismissJingleFileTransfer(sid: String, accountJid: String? = null) {
        val session = if (!accountJid.isNullOrBlank()) getSession(accountJid) else {
            sessions.values.firstOrNull { s -> s.jingleFileTransferManager.transfers.value.any { it.sid == sid } }
        }
        session?.jingleFileTransferManager?.dismissTransfer(sid)
    }

    suspend fun savePrivatePreferences(
        note: String,
        pinnedRooms: List<String>,
        accountJid: String? = null
    ): Result<Unit> {
        val session = resolveSession(accountJid)
        return session.privateStorageManager.savePreferences(
            com.ndregil.inchat.data.network.Xep0049PrivateStorageManager.InChatPrivatePrefsData(
                customNote = note,
                pinnedRooms = pinnedRooms
            ),
            mirrorToXep0223PubSub = true
        )
    }

    suspend fun loadPrivatePreferences(
        accountJid: String? = null
    ): Result<com.ndregil.inchat.data.network.Xep0049PrivateStorageManager.InChatPrivatePrefsData> {
        val session = resolveSession(accountJid)
        return session.privateStorageManager.loadPreferences()
    }

    suspend fun querySoftwareVersion(targetJid: String): Result<com.ndregil.inchat.data.model.ClientCaps> {
        return querySoftwareVersion(targetJid, false, null)
    }

    suspend fun querySoftwareVersion(
        targetJid: String,
        forceRefresh: Boolean,
        accountJid: String? = null
    ): Result<com.ndregil.inchat.data.model.ClientCaps> {
        val cleanTarget = targetJid.trim()
        val roomOrTargetBare = cleanTarget.substringBefore("/")
        val strings = getAppStrings(currentAppLanguage)
        val session = resolveExplicitSessionOrNull(accountJid, roomOrTargetBare)
            ?: return Result.failure(IllegalStateException(strings.repoAccountNotConnectedError))
        val primary = session.smackConnectionManager.querySoftwareVersion(cleanTarget, forceRefresh)

        val primaryCaps = primary.getOrNull()
        val primaryErr = primary.exceptionOrNull() as? com.ndregil.inchat.data.model.VersionQueryException
        val shouldTryNonAnonMucAlt = cleanTarget.contains("/") &&
            primaryErr?.reason != com.ndregil.inchat.data.model.VersionQueryErrorReason.DISCONNECTED &&
            primaryErr?.reason != com.ndregil.inchat.data.model.VersionQueryErrorReason.INVALID_JID &&
            (primary.isFailure || primaryCaps?.source != com.ndregil.inchat.data.model.ClientCapsSource.VERSION)

        if (shouldTryNonAnonMucAlt) {
            val roomBare = cleanTarget.substringBefore("/")
            val targetNick = cleanTarget.substringAfter("/")
            val occupants = session.smackMucManager.getOccupants(roomBare)
            val matchedOccupant = occupants.firstOrNull { occ ->
                occ.fullJid.equals(cleanTarget, ignoreCase = true) ||
                    occ.nickname == targetNick
            } ?: occupants.firstOrNull { occ ->
                occ.nickname.equals(targetNick, ignoreCase = true)
            }
            val realFullJid = matchedOccupant?.jid?.trim().orEmpty()
            if (realFullJid.contains("@") &&
                realFullJid.contains("/") &&
                !realFullJid.equals(cleanTarget, ignoreCase = true) &&
                !realFullJid.startsWith("$roomBare/", ignoreCase = true)
            ) {
                val alt = session.smackConnectionManager.querySoftwareVersion(realFullJid, forceRefresh)
                val altCaps = alt.getOrNull()
                if (alt.isSuccess && (primary.isFailure || altCaps?.source == com.ndregil.inchat.data.model.ClientCapsSource.VERSION)) {
                    return alt
                }
            }
        }

        return primary
    }

    suspend fun loadVCard(targetJid: String, accountJid: String? = null): org.jivesoftware.smackx.vcardtemp.packet.VCard? {
        return resolveSession(accountJid, targetJid).smackConnectionManager.loadVCard(targetJid)
    }

    suspend fun loadOwnVCardProfile(accountJid: String): Result<com.ndregil.inchat.data.model.XmppVCardProfile> {
        val cleanJid = normalizeBareJid(accountJid)
        val session = sessions[cleanJid]
            ?: return Result.failure(IllegalStateException("Account $cleanJid is not connected"))
        return session.smackConnectionManager.loadOwnVCardProfile()
    }

    suspend fun saveOwnVCardProfile(
        accountJid: String,
        profile: com.ndregil.inchat.data.model.XmppVCardProfile,
        newAvatarBytes: ByteArray? = null,
        removeAvatar: Boolean = false
    ): Result<Unit> {
        val cleanJid = normalizeBareJid(accountJid)
        val session = sessions[cleanJid]
            ?: return Result.failure(IllegalStateException("Account $cleanJid is not connected"))

        val vCardResult = session.smackConnectionManager.saveOwnVCardProfile(
            profile = profile,
            avatarBytesOverride = null,
            removeAvatar = removeAvatar && newAvatarBytes == null
        )
        if (vCardResult.isFailure) {
            return vCardResult
        }

        if (newAvatarBytes != null && newAvatarBytes.isNotEmpty()) {
            val avatarResult = session.smackAvatarManager.publishAvatar(newAvatarBytes)
            if (avatarResult.isFailure) {
                return avatarResult
            }
        } else if (removeAvatar) {
            session.smackAvatarManager.removeOwnAvatar(skipVCardSave = true)
        }

        val newNick = profile.nickname.trim()
        if (newNick.isNotBlank()) {
            try {
                val existing = database.accountDao().getAccountByJidSync(cleanJid)
                if (existing != null && existing.nickname != newNick) {
                    database.accountDao().saveAccount(existing.copy(nickname = newNick))
                }
                session.accountModel = session.accountModel.copy(nickname = newNick)
                if (normalizeBareJid(_currentAccount.value.jid) == cleanJid) {
                    _currentAccount.value = _currentAccount.value.copy(nickname = newNick)
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$cleanJid] Failed updating cached nickname after vCard save: ${e.message}")
            }
        }

        return Result.success(Unit)
    }

    suspend fun sendWhisper(
        roomJid: String,
        targetNickname: String,
        text: String,
        myNickname: String,
        accountJid: String? = null
    ) {
        sendWhisperWithOutcome(roomJid, targetNickname, text, myNickname, accountJid)
    }

    suspend fun sendWhisperWithOutcome(
        roomJid: String,
        targetNickname: String,
        text: String,
        myNickname: String,
        accountJid: String? = null
    ): SendMessageOutcome {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        var textToSend = text
        var targetLangCode: String? = null
        try {
            val prefs = translationPreferences.first()
            if (prefs.translateOutgoing && !com.ndregil.inchat.data.network.TranslationService.isStandaloneNonTranslatableLink(text)) {
                val outgoingTarget = prefs.outgoingLanguageCode?.takeIf { it.isNotBlank() } ?: prefs.targetLanguageCode
                val translated = translationService.translateText(
                    text = text,
                    targetLangCode = outgoingTarget,
                    skipHeuristics = true
                )
                if (!translated.isNullOrBlank()) {
                    textToSend = translated
                    targetLangCode = outgoingTarget
                }
            }
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$acct] Failed to translate outgoing whisper: ${e.message}")
        }

        val isSentSuccessfully = if (session.smackConnectionManager.isConnected() && session.smackMucManager.isRoomJoined(roomJid)) {
            try {
                session.smackMucManager.sendWhisper(roomJid, targetNickname, textToSend).isSuccess
            } catch (e: Exception) {
                false
            }
        } else {
            false
        }

        val myJid = session.accountModel.jid.ifBlank { acct }
        val msgId = "whisper_${java.util.UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val msg = XmppMessage(
            id = msgId,
            roomJid = roomJid,
            senderJid = "$roomJid/$myNickname",
            senderNickname = myNickname,
            body = text,
            timestamp = now,
            isMine = true,
            messageType = MessageType.WHISPER,
            status = if (isSentSuccessfully) DeliveryStatus.SENT else DeliveryStatus.FAILED,
            recipientNickname = targetNickname,
            avatarKey = myJid,
            senderClientCaps = buildOwnClientCaps(acct),
            translatedBody = if (textToSend != text && targetLangCode != null) textToSend else null,
            translationLanguage = if (textToSend != text && targetLangCode != null) targetLangCode else null,
            accountJid = acct
        )
        database.messageDao().insertMessage(msg.toEntity(acct))

        try {
            val existing = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, roomJid)
            } else {
                database.roomDao().getRoomByJid(roomJid)
            }
            if (existing != null) {
                if (acct.isNotBlank()) {
                    database.roomDao().updateLastMessageForAccount(
                        acct, roomJid, "[Bisikan ke @$targetNickname] $textToSend", msg.timestamp, 0
                    )
                } else {
                    database.roomDao().updateLastMessage(
                        roomJid, "[Bisikan ke @$targetNickname] $textToSend", msg.timestamp, 0
                    )
                }
            } else {
                val cfg = if (acct.isNotBlank()) {
                    database.roomConfigDao().getRoomConfigSyncForAccount(acct, roomJid)
                } else {
                    database.roomConfigDao().getRoomConfigSync(roomJid)
                }
                val newRoom = RoomEntity(
                    jid = roomJid,
                    name = roomJid.substringBefore("@"),
                    topic = "Ruangan MUC",
                    myNickname = myNickname,
                    occupantCount = 1,
                    unreadCount = 0,
                    lastMessageText = "[Bisikan ke @$targetNickname] $textToSend",
                    lastMessageTime = msg.timestamp,
                    isJoined = true,
                    isBookmarked = cfg?.isBookmarked ?: false,
                    myRole = OccupantRole.PARTICIPANT,
                    myAffiliation = OccupantAffiliation.MEMBER,
                    colorHex = randomColorForRoom(roomJid),
                    isAutoJoin = cfg?.isAutoJoin ?: false,
                    isGroupChat = true,
                    accountJid = acct
                )
                database.roomDao().insertOrUpdateRoom(newRoom)
            }
        } catch (e: Exception) {
            Log.e("XmppRepository", "[$acct] Failed to update room last message for whisper: ${e.message}")
        }

        return if (isSentSuccessfully) {
            SendMessageOutcome.Sent
        } else {
            SendMessageOutcome.Failed("Gagal mengirim bisikan ke @$targetNickname", msgId)
        }
    }

    suspend fun updateRoomTopic(roomJid: String, newTopic: String, myNickname: String, accountJid: String? = null) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        if (acct.isNotBlank()) {
            database.roomDao().updateTopicForAccount(acct, roomJid, newTopic)
        } else {
            database.roomDao().updateTopic(roomJid, newTopic)
        }

        if (session.smackConnectionManager.isConnected() && session.smackMucManager.isRoomJoined(roomJid)) {
            try {
                session.smackMucManager.changeSubject(roomJid, newTopic)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun sendWhisperFile(
        roomJid: String,
        targetNickname: String,
        uri: android.net.Uri,
        fileName: String,
        fileSize: Long,
        mimeType: String,
        myNickname: String,
        description: String = "",
        accountJid: String? = null
    ): SendMessageOutcome = withContext(Dispatchers.IO) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        val connection = if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
            session.smackConnectionManager.getRawConnection()
        } else null
        if (connection == null || !session.smackMucManager.isRoomJoined(roomJid)) {
            val reason = "Tidak terhubung ke ruangan XMPP."
            _autoJoinEvents.emit(reason)
            return@withContext SendMessageOutcome.Failed(reason, null)
        }

        val uploadResult = try {
            smackFileUploadManager.uploadFileDetailed(
                connection = connection,
                uri = uri,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = mimeType
            )
        } catch (e: Exception) {
            Result.failure(e)
        }

        uploadResult.fold(
            onSuccess = { uploaded ->
                val url = uploaded.url
                val trimmedDesc = description.trim()
                val bodyText = if (trimmedDesc.isNotBlank()) "$trimmedDesc\n$url" else url
                val msgId = "whisper_file_${java.util.UUID.randomUUID()}"
                val now = System.currentTimeMillis()
                val myJid = session.accountModel.jid.ifBlank { acct }
                val isSent = try {
                    session.smackMucManager.sendWhisper(
                        roomJid = roomJid,
                        targetNickname = targetNickname,
                        body = bodyText,
                        stanzaId = msgId,
                        oobUrl = url
                    ).isSuccess
                } catch (_: Exception) {
                    false
                }

                val msg = XmppMessage(
                    id = msgId,
                    roomJid = roomJid,
                    senderJid = "$roomJid/$myNickname",
                    senderNickname = myNickname,
                    body = bodyText,
                    timestamp = now,
                    isMine = true,
                    messageType = MessageType.WHISPER,
                    status = if (isSent) DeliveryStatus.SENT else DeliveryStatus.FAILED,
                    recipientNickname = targetNickname,
                    avatarKey = myJid,
                    senderClientCaps = buildOwnClientCaps(acct),
                    fileUrl = url,
                    fileName = uploaded.fileName,
                    fileMimeType = uploaded.mimeType,
                    fileSize = uploaded.fileSize,
                    stanzaId = msgId,
                    accountJid = acct
                )
                database.messageDao().insertMessage(msg.toEntity(acct))
                val preview = if (trimmedDesc.isNotBlank()) {
                    "[Bisikan ke @$targetNickname] [Berkas] ${uploaded.fileName}: $trimmedDesc"
                } else {
                    "[Bisikan ke @$targetNickname] [Berkas] ${uploaded.fileName}"
                }
                runCatching {
                    if (acct.isNotBlank()) {
                        database.roomDao().updateLastMessageForAccount(acct, roomJid, preview, now, 0)
                    } else {
                        database.roomDao().updateLastMessage(roomJid, preview, now, 0)
                    }
                }
                if (isSent) {
                    SendMessageOutcome.Sent
                } else {
                    val reason = "Gagal mengirim lampiran bisikan."
                    _autoJoinEvents.emit(reason)
                    SendMessageOutcome.Failed(reason, msgId)
                }
            },
            onFailure = { err ->
                val reason = err.message ?: "Gagal mengunggah lampiran bisikan."
                Log.w("XmppRepository", "[$acct] Failed uploading whisper file: $reason")
                _autoJoinEvents.emit(reason)
                SendMessageOutcome.Failed(reason, null)
            }
        )
    }

    suspend fun sendWhisperVoice(
        roomJid: String,
        targetNickname: String,
        audioFile: java.io.File,
        durationSeconds: Int,
        myNickname: String,
        accountJid: String? = null
    ): SendMessageOutcome = withContext(Dispatchers.IO) {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        val connection = if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
            session.smackConnectionManager.getRawConnection()
        } else null
        if (connection == null || !session.smackMucManager.isRoomJoined(roomJid)) {
            runCatching { audioFile.delete() }
            val reason = "Tidak terhubung ke ruangan XMPP."
            _autoJoinEvents.emit(reason)
            return@withContext SendMessageOutcome.Failed(reason, null)
        }

        val fileName = audioFile.name
        val fileSize = audioFile.length()
        val mimeType = "audio/mp4"
        val uploadResult = try {
            smackFileUploadManager.uploadFile(
                connection,
                android.net.Uri.fromFile(audioFile),
                fileName,
                fileSize,
                mimeType
            )
        } catch (e: Exception) {
            Result.failure(e)
        }

        val outcome = uploadResult.fold(
            onSuccess = { uploadedUrl ->
                val msgId = "whisper_voice_${java.util.UUID.randomUUID()}"
                val now = System.currentTimeMillis()
                val body = "🎤 Pesan Suara (${durationSeconds}d)\n$uploadedUrl"
                val myJid = session.accountModel.jid.ifBlank { acct }
                val isSent = try {
                    session.smackMucManager.sendWhisper(
                        roomJid = roomJid,
                        targetNickname = targetNickname,
                        body = body,
                        stanzaId = msgId,
                        oobUrl = uploadedUrl
                    ).isSuccess
                } catch (_: Exception) {
                    false
                }

                val msg = XmppMessage(
                    id = msgId,
                    roomJid = roomJid,
                    senderJid = "$roomJid/$myNickname",
                    senderNickname = myNickname,
                    body = body,
                    timestamp = now,
                    isMine = true,
                    messageType = MessageType.WHISPER,
                    status = if (isSent) DeliveryStatus.SENT else DeliveryStatus.FAILED,
                    recipientNickname = targetNickname,
                    avatarKey = myJid,
                    senderClientCaps = buildOwnClientCaps(acct),
                    fileUrl = uploadedUrl,
                    fileName = fileName,
                    fileMimeType = mimeType,
                    fileSize = fileSize,
                    voiceDurationSeconds = durationSeconds,
                    stanzaId = msgId,
                    accountJid = acct
                )
                database.messageDao().insertMessage(msg.toEntity(acct))
                runCatching {
                    val preview = "[Bisikan ke @$targetNickname] [Pesan Suara]"
                    if (acct.isNotBlank()) {
                        database.roomDao().updateLastMessageForAccount(acct, roomJid, preview, now, 0)
                    } else {
                        database.roomDao().updateLastMessage(roomJid, preview, now, 0)
                    }
                }
                if (isSent) {
                    SendMessageOutcome.Sent
                } else {
                    val reason = "Gagal mengirim pesan suara bisikan."
                    _autoJoinEvents.emit(reason)
                    SendMessageOutcome.Failed(reason, msgId)
                }
            },
            onFailure = { err ->
                val reason = err.message ?: "Gagal mengunggah pesan suara bisikan."
                Log.w("XmppRepository", "[$acct] Failed uploading whisper voice: $reason")
                _autoJoinEvents.emit(reason)
                SendMessageOutcome.Failed(reason, null)
            }
        )
        runCatching { audioFile.delete() }
        outcome
    }

    suspend fun sendFile(
        roomJid: String,
        uri: android.net.Uri,
        fileName: String,
        fileSize: Long,
        mimeType: String,
        myNickname: String,
        description: String = "",
        allowPlaintextOnce: Boolean = false,
        replyToMessageId: String? = null,
        replyToSender: String? = null,
        replyToText: String? = null,
        replyToTargetJid: String? = null,
        accountJid: String? = null
    ): SendMessageOutcome = withContext(Dispatchers.IO) {
        val rawCleanJid = roomJid.trim()
        if (rawCleanJid.isBlank()) return@withContext SendMessageOutcome.Failed("JID tujuan kosong.", null)
        val acct = resolveAccountForRoom(rawCleanJid, accountJid)
        val session = resolveSession(acct, rawCleanJid)
        val existingDbRoom = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, rawCleanJid)
        } else {
            database.roomDao().getRoomByJid(rawCleanJid)
        }
        val cleanJid = existingDbRoom?.jid ?: rawCleanJid
        val isGroup = isMucJid(cleanJid, acct) || session.smackMucManager.isRoomJoined(cleanJid)
        val bareTargetJid = if (!isGroup) omemoEncryptionManager.toBareJid(cleanJid) else cleanJid
        val isOmemoActive = !isGroup && !allowPlaintextOnce && omemoEncryptionManager.isOmemoEnabledFor(bareTargetJid, acct)

        val stanzaId = "file_${java.util.UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val myJidFallback = acct.ifBlank { session.accountModel.jid.ifBlank { currentAccount.value.jid } }
        val displayNickFallback = myNickname.ifBlank {
            session.accountModel.nickname.ifBlank {
                session.accountModel.username.ifBlank { myJidFallback.substringBefore("@") }
            }
        }

        suspend fun recordFailedFileMessage(reason: String) {
            val trimmedDesc = description.trim()
            val label = if (trimmedDesc.isNotBlank()) "[Berkas] $fileName: $trimmedDesc" else "[Berkas] $fileName"
            val failedMsg = XmppMessage(
                id = stanzaId,
                roomJid = cleanJid,
                senderJid = myJidFallback,
                senderNickname = displayNickFallback,
                avatarKey = myJidFallback,
                senderClientCaps = buildOwnClientCaps(acct),
                body = label,
                timestamp = now,
                isMine = true,
                messageType = MessageType.FILE,
                status = DeliveryStatus.FAILED,
                fileName = fileName,
                fileMimeType = mimeType,
                fileSize = fileSize,
                isEncrypted = false,
                accountJid = acct
            )
            session.incomingMessageMutex.withLock {
                database.messageDao().insertMessage(failedMsg.toEntity(acct))
                val existingRoom = if (acct.isNotBlank()) {
                    database.roomDao().getRoomByJidForAccount(acct, cleanJid)
                } else {
                    database.roomDao().getRoomByJid(cleanJid)
                }
                if (existingRoom != null) {
                    if (acct.isNotBlank()) {
                        database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: [Berkas] $fileName", now, 0)
                    } else {
                        database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: [Berkas] $fileName", now, 0)
                    }
                }
            }
        }

        if (!session.smackConnectionManager.isConnected()) {
            val reason = "Tidak terhubung ke server XMPP."
            Log.e("XmppRepository", "[$acct] Gagal upload: $reason")
            if (isOmemoActive) {
                recordFailedFileMessage(reason)
            } else {
                _autoJoinEvents.emit("Gagal mengirim berkas: tidak terhubung ke server XMPP.")
            }
            return@withContext SendMessageOutcome.Failed(reason, if (isOmemoActive) stanzaId else null)
        }

        val connection = session.smackConnectionManager.getRawConnection()
        if (connection == null || !connection.isAuthenticated) {
            val reason = "Sesi XMPP belum terautentikasi."
            if (isOmemoActive) {
                recordFailedFileMessage(reason)
            } else {
                _autoJoinEvents.emit("Gagal mengirim berkas: sesi XMPP belum terautentikasi.")
            }
            return@withContext SendMessageOutcome.Failed(reason, if (isOmemoActive) stanzaId else null)
        }

        // Jalur ketat OMEMO: periksa perangkat OMEMO kontak SEBELUM mengunggah berkas agar berkas tidak diunggah/dikirim polos
        if (isOmemoActive) {
            when (val support = omemoEncryptionManager.checkOmemoSupport(bareTargetJid, forceRefresh = true, accountJid = acct)) {
                is OmemoSupportResult.Unsupported -> {
                    val reason = omemoEncryptionManager.resolveSupportMessage(support)
                    recordFailedFileMessage(reason)
                    return@withContext SendMessageOutcome.OmemoUnsupported(reason, stanzaId)
                }
                is OmemoSupportResult.Error -> {
                    val reason = omemoEncryptionManager.resolveSupportMessage(support)
                    recordFailedFileMessage(reason)
                    _autoJoinEvents.emit("Berkas tidak dikirim (OMEMO): $reason")
                    return@withContext SendMessageOutcome.Failed(reason, stanzaId)
                }
                is OmemoSupportResult.Supported -> Unit
            }
        }

        _isUploadingFile.value = true
        try {
            val uploadResult = smackFileUploadManager.uploadFileDetailed(
                connection = connection,
                uri = uri,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = mimeType
            )

            uploadResult.fold(
                onSuccess = { uploaded ->
                    val url = uploaded.url
                    val trimmedDesc = description.trim()
                    val bodyText = if (trimmedDesc.isNotBlank()) "$trimmedDesc\n$url" else url
                    val myJid = connection.user?.asBareJid()?.toString() ?: myJidFallback
                    val displayNick = displayNickFallback

                    val msg = XmppMessage(
                        id = stanzaId,
                        roomJid = cleanJid,
                        senderJid = myJid,
                        senderNickname = displayNick,
                        avatarKey = myJid,
                        senderClientCaps = buildOwnClientCaps(acct),
                        body = bodyText,
                        timestamp = now,
                        isMine = true,
                        messageType = MessageType.FILE,
                        status = DeliveryStatus.SENDING,
                        replyToMessageId = replyToMessageId,
                        replyToSender = replyToSender,
                        replyToText = replyToText,
                        fileUrl = url,
                        fileName = uploaded.fileName,
                        fileMimeType = uploaded.mimeType,
                        fileSize = uploaded.fileSize,
                        isEncrypted = false,
                        stanzaId = stanzaId,
                        accountJid = acct
                    )

                    val previewText = if (trimmedDesc.isNotBlank()) {
                        "[Berkas] ${uploaded.fileName}: $trimmedDesc"
                    } else {
                        "[Berkas] ${uploaded.fileName}"
                    }

                    session.incomingMessageMutex.withLock {
                        database.messageDao().insertMessage(msg.toEntity(acct))
                        val existingRoom = if (acct.isNotBlank()) {
                            database.roomDao().getRoomByJidForAccount(acct, cleanJid)
                        } else {
                            database.roomDao().getRoomByJid(cleanJid)
                        }
                        if (existingRoom != null) {
                            if (acct.isNotBlank()) {
                                database.roomDao().updateLastMessageForAccount(acct, cleanJid, previewText, now, 0)
                            } else {
                                database.roomDao().updateLastMessage(cleanJid, previewText, now, 0)
                            }
                        } else {
                            val existingCfgAutoJoin = if (isGroup) {
                                val cfg = if (acct.isNotBlank()) {
                                    database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanJid)
                                } else {
                                    database.roomConfigDao().getRoomConfigSync(cleanJid)
                                }
                                cfg?.isAutoJoin ?: false
                            } else false
                            database.roomDao().insertOrUpdateRoom(
                                RoomEntity(
                                    jid = cleanJid,
                                    name = cleanJid.substringBefore("@"),
                                    topic = if (isGroup) "Ruangan MUC" else "Obrolan Langsung (1-on-1)",
                                    myNickname = displayNick,
                                    occupantCount = if (isGroup) 1 else 2,
                                    unreadCount = 0,
                                    lastMessageText = previewText,
                                    lastMessageTime = now,
                                    isJoined = if (isGroup) session.smackMucManager.isRoomJoined(cleanJid) else true,
                                    isBookmarked = false,
                                    myRole = if (isGroup) OccupantRole.PARTICIPANT else OccupantRole.MEMBER,
                                    myAffiliation = OccupantAffiliation.MEMBER,
                                    colorHex = randomColorForRoom(cleanJid),
                                    isAutoJoin = existingCfgAutoJoin,
                                    isGroupChat = isGroup,
                                    accountJid = acct
                                )
                            )
                        }
                    }

                    val fileReplyWire = com.ndregil.inchat.data.network.Xep0461ReplyHelper.buildReplyWireBody(
                        cleanBody = bodyText,
                        replyToMessageId = replyToMessageId,
                        replyToSender = replyToSender,
                        replyToText = replyToText,
                        useMentionFallback = cleanJid.equals(JELAJAH_MUC_JID, ignoreCase = true)
                    )
                    if (isOmemoActive && !isGroup) {
                        val encRes = omemoEncryptionManager.encryptDirectMessage(
                            targetBareJidStr = bareTargetJid,
                            plaintext = fileReplyWire.wireBody,
                            stanzaId = stanzaId,
                            accountJid = acct
                        )
                        if (encRes.isSuccess) {
                            try {
                                val encStanza = encRes.getOrNull()!!.apply {
                                    com.ndregil.inchat.data.network.Xep0461ReplyHelper.attachReplyExtensions(
                                        message = this,
                                        replyToMessageId = replyToMessageId,
                                        replyToTargetJid = replyToTargetJid ?: bareTargetJid,
                                        fallbackEndCodePoints = fileReplyWire.fallbackEndCodePoints
                                    )
                                    if (!hasExtension("markable", "urn:xmpp:chat-markers:0")) {
                                        addExtension(
                                            org.jivesoftware.smack.packet.StandardExtensionElement
                                                .builder("markable", "urn:xmpp:chat-markers:0")
                                                .build()
                                        )
                                    }
                                }
                                connection.sendStanza(encStanza)
                                if (acct.isNotBlank()) {
                                    database.messageDao().updateMessageStatusAndEncryptedForAccount(acct, stanzaId, DeliveryStatus.SENT, true)
                                } else {
                                    database.messageDao().updateMessageStatusAndEncrypted(stanzaId, DeliveryStatus.SENT, true)
                                }
                                return@fold SendMessageOutcome.Sent
                            } catch (e: Exception) {
                                val reason = "Gagal mengirim berkas OMEMO: ${e.message ?: "kesalahan jaringan"}"
                                if (acct.isNotBlank()) {
                                    database.messageDao().updateMessageFailureForAccount(
                                        acct,
                                        stanzaId,
                                        DeliveryStatus.FAILED,
                                        false,
                                        bodyText
                                    )
                                    database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: [Berkas] ${uploaded.fileName}", now, 0)
                                } else {
                                    database.messageDao().updateMessageFailure(
                                        stanzaId,
                                        DeliveryStatus.FAILED,
                                        false,
                                        bodyText
                                    )
                                    database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: [Berkas] ${uploaded.fileName}", now, 0)
                                }
                                _autoJoinEvents.emit("Gagal OMEMO: $reason")
                                return@fold SendMessageOutcome.Failed(reason, stanzaId)
                            }
                        } else {
                            val ex = encRes.exceptionOrNull()
                            val reason = omemoEncryptionManager.resolveExceptionMessage(ex)
                            if (acct.isNotBlank()) {
                                database.messageDao().updateMessageFailureForAccount(
                                    acct,
                                    stanzaId,
                                    DeliveryStatus.FAILED,
                                    false,
                                    bodyText
                                )
                                database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: [Berkas] ${uploaded.fileName}", now, 0)
                            } else {
                                database.messageDao().updateMessageFailure(
                                    stanzaId,
                                    DeliveryStatus.FAILED,
                                    false,
                                    bodyText
                                )
                                database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: [Berkas] ${uploaded.fileName}", now, 0)
                            }
                            return@fold when (ex) {
                                is OmemoUnsupportedContactException -> SendMessageOutcome.OmemoUnsupported(reason, stanzaId)
                                is OmemoUndecidedDevicesException -> SendMessageOutcome.OmemoUndecidedDevices(
                                    targetBareJid = ex.targetBareJid,
                                    devices = ex.devices,
                                    reason = reason,
                                    failedMessageId = stanzaId
                                )
                                else -> {
                                    _autoJoinEvents.emit("Gagal OMEMO: $reason")
                                    SendMessageOutcome.Failed(reason, stanzaId)
                                }
                            }
                        }
                    }

                    var sentSuccessfully = false
                    var failureReason = "Gagal mengirim berkas."
                    if (session.smackMucManager.isRoomJoined(cleanJid)) {
                        val sendRes = session.smackMucManager.sendMessage(
                            roomJid = cleanJid,
                            body = fileReplyWire.wireBody,
                            stanzaId = stanzaId,
                            oobUrl = url,
                            replyToMessageId = replyToMessageId,
                            replyToTargetJid = replyToTargetJid,
                            replyFallbackEnd = fileReplyWire.fallbackEndCodePoints
                        )
                        sentSuccessfully = sendRes.isSuccess
                        if (!sentSuccessfully) {
                            failureReason = sendRes.exceptionOrNull()?.message ?: "Gagal mengirim ke room"
                            Log.e("XmppRepository", "[$acct] Gagal mengirim URL file ke MUC: $failureReason")
                            _autoJoinEvents.emit("Berkas terunggah, namun gagal dikirim ke room: $failureReason")
                        }
                    } else if (!isMucJid(cleanJid, acct)) {
                        try {
                            val targetJid = org.jxmpp.jid.impl.JidCreate.from(bareTargetJid)
                            val directMsg = org.jivesoftware.smack.packet.Message(
                                targetJid,
                                org.jivesoftware.smack.packet.Message.Type.chat
                            ).apply {
                                body = fileReplyWire.wireBody
                                setStanzaId(stanzaId)
                                addExtension(
                                    org.jivesoftware.smack.packet.StandardExtensionElement
                                        .builder("x", "jabber:x:oob")
                                        .addElement("url", url)
                                        .build()
                                )
                                com.ndregil.inchat.data.network.Xep0461ReplyHelper.attachReplyExtensions(
                                    message = this,
                                    replyToMessageId = replyToMessageId,
                                    replyToTargetJid = replyToTargetJid ?: bareTargetJid,
                                    fallbackEndCodePoints = fileReplyWire.fallbackEndCodePoints
                                )
                                org.jivesoftware.smackx.receipts.DeliveryReceiptRequest.addTo(this)
                                if (!hasExtension("markable", "urn:xmpp:chat-markers:0")) {
                                    addExtension(
                                        org.jivesoftware.smack.packet.StandardExtensionElement
                                            .builder("markable", "urn:xmpp:chat-markers:0")
                                            .build()
                                    )
                                }
                            }
                            connection.sendStanza(directMsg)
                            sentSuccessfully = true
                        } catch (e: Exception) {
                            failureReason = e.localizedMessage ?: "Kesalahan tidak diketahui"
                            Log.e("XmppRepository", "[$acct] Gagal mengirim URL file ke kontak: ${e.message}")
                            _autoJoinEvents.emit("Gagal mengirim berkas ke kontak: $failureReason")
                        }
                    } else {
                        failureReason = "Anda belum bergabung ke room $cleanJid."
                        _autoJoinEvents.emit("Berkas terunggah, tetapi Anda belum bergabung ke room $cleanJid.")
                    }

                    if (acct.isNotBlank()) {
                        database.messageDao().updateMessageStatusIfSendingForAccount(
                            acct,
                            stanzaId,
                            if (sentSuccessfully) DeliveryStatus.SENT else DeliveryStatus.FAILED
                        )
                    } else {
                        database.messageDao().updateMessageStatusIfSending(
                            stanzaId,
                            if (sentSuccessfully) DeliveryStatus.SENT else DeliveryStatus.FAILED
                        )
                    }
                    if (sentSuccessfully) SendMessageOutcome.Sent else SendMessageOutcome.Failed(failureReason, stanzaId)
                },
                onFailure = { error ->
                    val errMsg = error.localizedMessage ?: "Kesalahan tidak diketahui"
                    Log.e("XmppRepository", "[$acct] XEP-0363 Upload failed: $errMsg", error)
                    if (isOmemoActive) {
                        recordFailedFileMessage("Gagal mengunggah berkas: $errMsg")
                    } else {
                        _autoJoinEvents.emit("Gagal mengunggah berkas: $errMsg")
                    }
                    SendMessageOutcome.Failed("Gagal mengunggah berkas: $errMsg", if (isOmemoActive) stanzaId else null)
                }
            )
        } finally {
            _isUploadingFile.value = false
        }
    }

    suspend fun sendVoiceMessage(
        roomJid: String,
        audioFile: java.io.File,
        durationSeconds: Int,
        myNickname: String,
        allowPlaintextOnce: Boolean = false,
        accountJid: String? = null
    ): SendMessageOutcome = withContext(Dispatchers.IO) {
        val rawCleanJid = roomJid.trim()
        val acct = resolveAccountForRoom(rawCleanJid, accountJid)
        val session = resolveSession(acct, rawCleanJid)
        val existingDbRoom = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, rawCleanJid)
        } else {
            database.roomDao().getRoomByJid(rawCleanJid)
        }
        val cleanJid = existingDbRoom?.jid ?: rawCleanJid
        val isGroup = isMucJid(cleanJid, acct) || session.smackMucManager.isRoomJoined(cleanJid)
        val bareTargetJid = if (!isGroup) omemoEncryptionManager.toBareJid(cleanJid) else cleanJid
        val isOmemoActive = !isGroup && !allowPlaintextOnce && omemoEncryptionManager.isOmemoEnabledFor(bareTargetJid, acct)

        val fileName = audioFile.name
        val fileSize = audioFile.length()
        val mimeType = "audio/mp4"
        val msgId = "voice_${java.util.UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val myJidFallback = acct.ifBlank { session.accountModel.jid.ifBlank { currentAccount.value.jid } }

        suspend fun insertFailedVoice(reason: String, url: String = "file://${audioFile.absolutePath}") {
            val baseLabel = "🎤 Pesan Suara (${durationSeconds}d)"
            val failedPreview = if (isOmemoActive) "⚠️ Gagal OMEMO: [Pesan Suara]" else "⚠️ Gagal: [Pesan Suara]"
            val failedMsg = XmppMessage(
                id = msgId,
                roomJid = cleanJid,
                senderJid = myJidFallback,
                senderNickname = myNickname,
                avatarKey = myJidFallback,
                senderClientCaps = buildOwnClientCaps(acct),
                body = baseLabel,
                timestamp = now,
                isMine = true,
                messageType = MessageType.VOICE,
                status = DeliveryStatus.FAILED,
                fileUrl = url,
                fileName = fileName,
                fileMimeType = mimeType,
                fileSize = fileSize,
                voiceDurationSeconds = durationSeconds,
                isEncrypted = false,
                accountJid = acct
            )
            session.incomingMessageMutex.withLock {
                database.messageDao().insertMessage(failedMsg.toEntity(acct))
                if (acct.isNotBlank()) {
                    database.roomDao().updateLastMessageForAccount(acct, cleanJid, failedPreview, now, 0)
                } else {
                    database.roomDao().updateLastMessage(cleanJid, failedPreview, now, 0)
                }
            }
        }

        val connection = if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
            session.smackConnectionManager.getRawConnection()
        } else null

        if (isOmemoActive) {
            if (connection == null) {
                val reason = "Koneksi XMPP terputus. Pesan suara OMEMO tidak dikirim."
                insertFailedVoice(reason)
                return@withContext SendMessageOutcome.Failed(reason, msgId)
            }
            when (val support = omemoEncryptionManager.checkOmemoSupport(bareTargetJid, forceRefresh = true, accountJid = acct)) {
                is OmemoSupportResult.Unsupported -> {
                    val reason = omemoEncryptionManager.resolveSupportMessage(support)
                    insertFailedVoice(reason)
                    return@withContext SendMessageOutcome.OmemoUnsupported(reason, msgId)
                }
                is OmemoSupportResult.Error -> {
                    val reason = omemoEncryptionManager.resolveSupportMessage(support)
                    insertFailedVoice(reason)
                    _autoJoinEvents.emit("Pesan suara tidak dikirim (OMEMO): $reason")
                    return@withContext SendMessageOutcome.Failed(reason, msgId)
                }
                is OmemoSupportResult.Supported -> Unit
            }
        }

        var finalUrl = "file://${audioFile.absolutePath}"
        var uploadFailedReason: String? = null
        if (connection != null) {
            val uploadResult = smackFileUploadManager.uploadFile(
                connection,
                android.net.Uri.fromFile(audioFile),
                fileName,
                fileSize,
                mimeType
            )
            uploadResult.onSuccess { uploadedUrl ->
                finalUrl = uploadedUrl
            }.onFailure {
                uploadFailedReason = it.message ?: "Gagal mengunggah pesan suara"
                Log.w("XmppRepository", "[$acct] XEP-0363 voice upload failed: ${it.message}")
            }
        } else {
            uploadFailedReason = "Koneksi XMPP terputus."
        }

        if (!finalUrl.startsWith("http", ignoreCase = true)) {
            val reason = uploadFailedReason ?: "Gagal mengunggah pesan suara ke server XEP-0363."
            insertFailedVoice(reason)
            _autoJoinEvents.emit(
                if (isOmemoActive) "Pesan suara tidak dikirim (OMEMO): $reason"
                else "Gagal mengunggah pesan suara: $reason"
            )
            return@withContext SendMessageOutcome.Failed(reason, msgId)
        }

        val body = "🎤 Pesan Suara (${durationSeconds}d)\n$finalUrl"
        val myJid = connection?.user?.asBareJid()?.toString() ?: myJidFallback.ifBlank { "$cleanJid/$myNickname" }

        val msg = XmppMessage(
            id = msgId,
            roomJid = cleanJid,
            senderJid = myJid,
            senderNickname = myNickname,
            avatarKey = myJid,
            senderClientCaps = buildOwnClientCaps(acct),
            body = body,
            timestamp = now,
            isMine = true,
            messageType = MessageType.VOICE,
            status = DeliveryStatus.SENDING,
            fileUrl = finalUrl,
            fileName = fileName,
            fileMimeType = mimeType,
            fileSize = fileSize,
            voiceDurationSeconds = durationSeconds,
            isEncrypted = false,
            stanzaId = msgId,
            accountJid = acct
        )

        session.incomingMessageMutex.withLock {
            database.messageDao().insertMessage(msg.toEntity(acct))
            if (acct.isNotBlank()) {
                database.roomDao().updateLastMessageForAccount(acct, cleanJid, "[Pesan Suara]", now, 0)
            } else {
                database.roomDao().updateLastMessage(cleanJid, "[Pesan Suara]", now, 0)
            }
        }

        if (isOmemoActive && !isGroup) {
            if (connection == null || !connection.isAuthenticated) {
                val reason = "Koneksi XMPP terputus. Pesan suara OMEMO tidak dikirim."
                if (acct.isNotBlank()) {
                    database.messageDao().updateMessageFailureForAccount(acct, msgId, DeliveryStatus.FAILED, false, body)
                    database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: [Pesan Suara]", now, 0)
                } else {
                    database.messageDao().updateMessageFailure(msgId, DeliveryStatus.FAILED, false, body)
                    database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: [Pesan Suara]", now, 0)
                }
                _autoJoinEvents.emit("Gagal OMEMO: $reason")
                return@withContext SendMessageOutcome.Failed(reason, msgId)
            }
            val encRes = omemoEncryptionManager.encryptDirectMessage(
                targetBareJidStr = bareTargetJid,
                plaintext = body,
                stanzaId = msgId,
                accountJid = acct
            )
            return@withContext if (encRes.isSuccess) {
                try {
                    val encStanza = encRes.getOrNull()!!.apply {
                        if (!hasExtension("markable", "urn:xmpp:chat-markers:0")) {
                            addExtension(
                                org.jivesoftware.smack.packet.StandardExtensionElement
                                    .builder("markable", "urn:xmpp:chat-markers:0")
                                    .build()
                            )
                        }
                    }
                    connection.sendStanza(encStanza)
                    if (acct.isNotBlank()) {
                        database.messageDao().updateMessageStatusAndEncryptedForAccount(acct, msgId, DeliveryStatus.SENT, true)
                    } else {
                        database.messageDao().updateMessageStatusAndEncrypted(msgId, DeliveryStatus.SENT, true)
                    }
                    SendMessageOutcome.Sent
                } catch (e: Exception) {
                    val reason = "Gagal mengirim pesan suara OMEMO: ${e.message ?: "kesalahan jaringan"}"
                    if (acct.isNotBlank()) {
                        database.messageDao().updateMessageFailureForAccount(acct, msgId, DeliveryStatus.FAILED, false, body)
                        database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: [Pesan Suara]", now, 0)
                    } else {
                        database.messageDao().updateMessageFailure(msgId, DeliveryStatus.FAILED, false, body)
                        database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: [Pesan Suara]", now, 0)
                    }
                    _autoJoinEvents.emit("Gagal OMEMO: $reason")
                    SendMessageOutcome.Failed(reason, msgId)
                }
            } else {
                val ex = encRes.exceptionOrNull()
                val reason = omemoEncryptionManager.resolveExceptionMessage(ex)
                if (acct.isNotBlank()) {
                    database.messageDao().updateMessageFailureForAccount(acct, msgId, DeliveryStatus.FAILED, false, body)
                    database.roomDao().updateLastMessageForAccount(acct, cleanJid, "⚠️ Gagal OMEMO: [Pesan Suara]", now, 0)
                } else {
                    database.messageDao().updateMessageFailure(msgId, DeliveryStatus.FAILED, false, body)
                    database.roomDao().updateLastMessage(cleanJid, "⚠️ Gagal OMEMO: [Pesan Suara]", now, 0)
                }
                when (ex) {
                    is OmemoUnsupportedContactException -> SendMessageOutcome.OmemoUnsupported(reason, msgId)
                    is OmemoUndecidedDevicesException -> SendMessageOutcome.OmemoUndecidedDevices(
                        targetBareJid = ex.targetBareJid,
                        devices = ex.devices,
                        reason = reason,
                        failedMessageId = msgId
                    )
                    else -> {
                        _autoJoinEvents.emit("Gagal OMEMO: $reason")
                        SendMessageOutcome.Failed(reason, msgId)
                    }
                }
            }
        }

        var sentOk = false
        val oobHttpUrl = finalUrl.takeIf { it.startsWith("http", ignoreCase = true) }
        if (session.smackMucManager.isRoomJoined(cleanJid)) {
            val res = session.smackMucManager.sendMessage(
                roomJid = cleanJid,
                body = body,
                stanzaId = msgId,
                oobUrl = oobHttpUrl
            )
            sentOk = res.isSuccess
        } else if (!isMucJid(cleanJid, acct) && connection != null && connection.isAuthenticated) {
            try {
                val targetJid = org.jxmpp.jid.impl.JidCreate.from(bareTargetJid)
                val directMsg = org.jivesoftware.smack.packet.Message(targetJid, org.jivesoftware.smack.packet.Message.Type.chat).apply {
                    this.body = body
                    setStanzaId(msgId)
                    if (oobHttpUrl != null) {
                        addExtension(
                            org.jivesoftware.smack.packet.StandardExtensionElement
                                .builder("x", "jabber:x:oob")
                                .addElement("url", oobHttpUrl)
                                .build()
                        )
                    }
                    org.jivesoftware.smackx.receipts.DeliveryReceiptRequest.addTo(this)
                    if (!hasExtension("markable", "urn:xmpp:chat-markers:0")) {
                        addExtension(
                            org.jivesoftware.smack.packet.StandardExtensionElement
                                .builder("markable", "urn:xmpp:chat-markers:0")
                                .build()
                        )
                    }
                }
                connection.sendStanza(directMsg)
                sentOk = true
            } catch (e: Exception) {
                Log.e("XmppRepository", "[$acct] Gagal mengirim voice message ke kontak: ${e.message}")
            }
        }
        if (acct.isNotBlank()) {
            database.messageDao().updateMessageStatusIfSendingForAccount(
                acct,
                msgId,
                if (sentOk) DeliveryStatus.SENT else DeliveryStatus.FAILED
            )
        } else {
            database.messageDao().updateMessageStatusIfSending(
                msgId,
                if (sentOk) DeliveryStatus.SENT else DeliveryStatus.FAILED
            )
        }
        return@withContext if (sentOk) {
            SendMessageOutcome.Sent
        } else {
            SendMessageOutcome.Failed("Gagal mengirim pesan suara", msgId)
        }
    }

    suspend fun initiateCall(
        roomJid: String,
        callType: String,
        myNickname: String,
        targetNickname: String? = null,
        accountJid: String? = null
    ): Result<Unit> {
        val acct = resolveAccountForRoom(roomJid, accountJid)
        val session = resolveSession(acct, roomJid)
        if (!isMucJid(roomJid, acct)) {
            val room = if (acct.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(acct, roomJid)
            } else {
                database.roomDao().getRoomByJid(roomJid)
            }
            val contactName = room?.name?.takeIf { it.isNotBlank() } ?: roomJid.substringBefore("@")
            return initiate1on1Call(roomJid, contactName, callType, acct)
        }

        val strings = getAppStrings(currentAppLanguage)
        if (!session.smackConnectionManager.isConnected()) {
            return Result.failure(IllegalStateException(strings.repoAccountNotConnectedError))
        }

        val cleanTargetNick = targetNickname?.trim()?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException(AppRes.str(context, "call_group_unsupported")))

        if (sessions.values.any {
                it.smackCallManager.currentCall.value?.let { c ->
                    c.state != com.ndregil.inchat.data.model.CallState.ENDED
                } == true
            }
        ) {
            return Result.failure(IllegalStateException(strings.repoActiveCallExistsError))
        }

        val normalizedLabel = if (callType.equals("Video", ignoreCase = true)) "Video" else "Audio"
        val localizedTypeLabel = if (normalizedLabel == "Video") strings.callVideoLabel else strings.callVoice
        val matchedOccupant = session.smackMucManager.getOccupants(roomJid)
            .firstOrNull { it.nickname.equals(cleanTargetNick, ignoreCase = true) }
        val occupantRealBareJid = matchedOccupant?.jid?.trim()?.substringBefore("/")
            ?.takeIf { it.contains("@") && !isMucJid(it, acct) }
        if (!occupantRealBareJid.isNullOrBlank()) {
            return initiate1on1Call(occupantRealBareJid, cleanTargetNick, normalizedLabel, acct)
        }

        val targetJid = "$roomJid/$cleanTargetNick"
        val callResult = session.smackCallManager.initiateCall(targetJid, cleanTargetNick, normalizedLabel)

        if (callResult.isSuccess && session.smackMucManager.isRoomJoined(roomJid)) {
            try {
                session.smackMucManager.sendMessage(
                    roomJid,
                    String.format(strings.repoStartingCallChatFormat, localizedTypeLabel, cleanTargetNick)
                )
            } catch (_: Exception) {
            }
        }
        return callResult
    }

    suspend fun initiate1on1Call(
        targetJid: String,
        nickname: String,
        callType: String,
        accountJid: String? = null
    ): Result<Unit> {
        val strings = getAppStrings(currentAppLanguage)
        val session = resolveExplicitSessionOrNull(accountJid, targetJid)
            ?: return Result.failure(IllegalStateException(strings.repoAccountNotConnectedError))
        if (!session.smackConnectionManager.isConnected()) {
            return Result.failure(IllegalStateException(strings.repoAccountNotConnectedError))
        }
        if (sessions.values.any {
                it.smackCallManager.currentCall.value?.let { c ->
                    c.state != com.ndregil.inchat.data.model.CallState.ENDED
                } == true
            }
        ) {
            return Result.failure(IllegalStateException(strings.repoActiveCallExistsError))
        }
        return session.smackCallManager.initiateCall(targetJid, nickname, callType)
    }

    fun acceptCallById(callId: String? = null, accountJid: String? = null): Boolean {
        val targetSession = findCallSession(callId, accountJid) ?: return false
        val call = targetSession.smackCallManager.currentCall.value ?: return false
        if (!callId.isNullOrBlank() && call.callId != callId) return false
        val acct = normalizeBareJid(accountJid ?: targetSession.accountJid)
        if (acct.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                runCatching { focusAccount(acct) }
            }
        }
        targetSession.smackCallManager.acceptCall()
        refreshAggregateCalls()
        return true
    }

    fun rejectCallById(callId: String? = null, accountJid: String? = null): Boolean {
        val targetSession = findCallSession(callId, accountJid) ?: return false
        val call = targetSession.smackCallManager.currentCall.value ?: return false
        if (!callId.isNullOrBlank() && call.callId != callId) return false
        targetSession.smackCallManager.rejectCall()
        refreshAggregateCalls()
        return true
    }

    private fun findCallSession(callId: String?, accountJid: String?): XmppAccountSession? {
        if (!callId.isNullOrBlank()) {
            sessions.values.firstOrNull { it.smackCallManager.currentCall.value?.callId == callId }?.let { return it }
        }
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            sessions[cleanAcct]?.takeIf { it.smackCallManager.currentCall.value != null }?.let { return it }
        }
        return activeCallSession()
    }

    suspend fun sendFileToContact(
        targetJid: String,
        uri: android.net.Uri,
        fileName: String? = null,
        fileSize: Long = 0L,
        mimeType: String? = null,
        description: String = "",
        allowPlaintextOnce: Boolean = false,
        accountJid: String? = null
    ): SendMessageOutcome = withContext(Dispatchers.IO) {
        val cleanTarget = targetJid.trim().substringBefore("/")
        if (cleanTarget.isBlank()) return@withContext SendMessageOutcome.Failed("JID kontak kosong.", null)
        val acct = resolveAccountForRoom(cleanTarget, accountJid)
        val session = resolveExplicitSessionOrNull(acct, cleanTarget)
            ?: return@withContext SendMessageOutcome.Failed(getAppStrings(currentAppLanguage).repoAccountNotConnectedError, null)
        val myNick = session.accountModel.nickname.ifBlank {
            session.accountModel.username.ifBlank { "User" }
        }
        val contactName = session.smackRosterManager.contacts.value.find {
            it.jid.equals(cleanTarget, ignoreCase = true)
        }?.displayName ?: rosterContacts.value.find {
            it.jid.equals(cleanTarget, ignoreCase = true) &&
                (acct.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
        }?.displayName ?: cleanTarget.substringBefore("@")

        ensureDirectChatRoom(
            contactJid = cleanTarget,
            displayName = contactName,
            myNickname = myNick,
            accountJid = acct
        )

        val meta = smackFileUploadManager.resolveUriMetadata(
            uri = uri,
            suggestedName = fileName,
            suggestedSize = fileSize,
            suggestedMimeType = mimeType
        )
        sendFile(
            roomJid = cleanTarget,
            uri = uri,
            fileName = meta.fileName,
            fileSize = meta.fileSize,
            mimeType = meta.mimeType,
            myNickname = myNick,
            description = description,
            allowPlaintextOnce = allowPlaintextOnce,
            accountJid = acct
        )
    }

    suspend fun exportBackup(targetUri: android.net.Uri? = null, passphrase: String = ""): Result<String> {
        return backupManager.exportBackup(targetUri, passphrase)
    }

    suspend fun importBackup(sourceUri: android.net.Uri, passphrase: String = ""): Result<String> {
        return backupManager.importBackup(sourceUri, passphrase)
    }

    suspend fun queryDirectory(accountJid: String? = null): List<PublicDirectoryRoom> {
        val discoRooms = resolveSession(accountJid).smackDiscoManager.discoverRooms().getOrNull()
        return discoRooms?.map { it.toPublicDirectoryRoom() } ?: emptyList()
    }

    suspend fun discoverRooms(
        query: String = "",
        serviceJid: String? = null,
        accountJid: String? = null
    ): List<DiscoveredRoom> {
        return discoverRoomsPaged(
            query = query,
            page = 1,
            pageUrl = null,
            serviceJid = serviceJid,
            accountJid = accountJid
        ).rooms
    }

    suspend fun discoverRoomsPaged(
        query: String = "",
        page: Int = 1,
        pageUrl: String? = null,
        serviceJid: String? = null,
        accountJid: String? = null,
        forceRefresh: Boolean = false
    ): com.ndregil.inchat.data.network.JabberNetworkSearchManager.PagedDirectoryResult {
        val safePage = page.coerceAtLeast(1)
        // 1. If a specific query is provided, or if we want global discovery, use search.jabber.network
        if (query.isNotBlank() || serviceJid == null) {
            val searchResult = jabberSearchManager.searchRoomsPaged(
                query = query,
                page = safePage,
                pageUrl = pageUrl,
                forceRefresh = forceRefresh
            ).getOrNull()
            if (searchResult != null) {
                return searchResult
            }
            if (query.isNotBlank() || serviceJid == null || safePage > 1) {
                return com.ndregil.inchat.data.network.JabberNetworkSearchManager.PagedDirectoryResult(
                    rooms = emptyList(),
                    currentPage = safePage,
                    hasNextPage = false
                )
            }
        }

        // 2. Fallback to traditional XEP-0030 Service Discovery on the server only when explicitly querying a service JID
        val result = resolveSession(accountJid).smackDiscoManager.discoverRooms(serviceJid)
        return com.ndregil.inchat.data.network.JabberNetworkSearchManager.PagedDirectoryResult(
            rooms = result.getOrElse { emptyList() },
            currentPage = 1,
            hasNextPage = false
        )
    }

    suspend fun discoverServerRooms(serviceJid: String? = null, accountJid: String? = null): List<DiscoveredRoom> {
        val result = resolveSession(accountJid).smackDiscoManager.discoverRooms(serviceJid)
        return result.getOrElse { emptyList() }
    }

    suspend fun discoServer(targetJid: String, node: String? = null, accountJid: String? = null): ServerDiscoResult {
        return resolveSession(accountJid).smackDiscoManager.discoServer(targetJid, node)
    }

    suspend fun loadRosterContacts(accountJid: String? = null): List<RosterContact> {
        if (!accountJid.isNullOrBlank()) {
            val session = resolveExplicitSessionOrNull(accountJid) ?: return emptyList()
            val contacts = session.smackRosterManager.loadContacts(forceReload = true)
                .getOrElse { session.smackRosterManager.contacts.value }
            refreshAggregateRosters()
            return contacts
        }
        val activeSessions = sessions.values.toList()
        for (session in activeSessions) {
            if (session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                session.smackRosterManager.loadContacts(forceReload = true)
            }
        }
        refreshAggregateRosters()
        return rosterContacts.value
    }

    suspend fun addRosterContact(
        jid: String,
        name: String,
        group: String? = null,
        accountJid: String? = null
    ): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val result = session.smackRosterManager.addContact(
            jidString = jid,
            name = name,
            groupName = group
        )
        refreshAggregateRosters()
        return result
    }

    suspend fun resendSubscriptionRequest(jid: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        return session.smackRosterManager.sendSubscriptionRequest(jid)
    }

    suspend fun removeRosterContact(jid: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val acct = session.accountJid
        val result = session.smackRosterManager.removeContact(jid)
        if (result.isSuccess) {
            try {
                val bareJid = normalizeBareJid(jid)
                if (acct.isNotBlank()) {
                    database.contactDao().deleteContactForAccount(acct, bareJid)
                    if (bareJid != jid.trim()) {
                        database.contactDao().deleteContactForAccount(acct, jid.trim())
                    }
                } else {
                    database.contactDao().deleteContact(bareJid)
                    if (bareJid != jid.trim()) {
                        database.contactDao().deleteContact(jid.trim())
                    }
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "Error deleting contact from database: ${e.message}")
            }
            refreshAggregateRosters()
            refreshAggregatePendingSubscriptions()
        }
        return result
    }

    suspend fun renameRosterContact(jid: String, newName: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val result = session.smackRosterManager.renameContact(jid, newName)
        refreshAggregateRosters()
        return result
    }

    suspend fun addRosterContactToGroup(jid: String, group: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val result = session.smackRosterManager.addContactToGroup(jid, group)
        refreshAggregateRosters()
        return result
    }

    suspend fun acceptSubscriptionRequest(jid: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val result = session.smackRosterManager.acceptSubscriptionRequest(jid)
        refreshAggregateRosters()
        refreshAggregatePendingSubscriptions()
        return result
    }

    suspend fun blockContact(jid: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val result = session.blockedContactsManager.blockContact(jid)
        refreshAggregateBlockedJids()
        return result
    }

    suspend fun unblockContact(jid: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val result = session.blockedContactsManager.unblockContact(jid)
        refreshAggregateBlockedJids()
        return result
    }

    fun isContactBlocked(jid: String, accountJid: String? = null): Boolean {
        return if (!accountJid.isNullOrBlank()) {
            resolveExplicitSessionOrNull(accountJid)?.blockedContactsManager?.isBlocked(jid) == true
        } else {
            resolveSession(null, jid).blockedContactsManager.isBlocked(jid) ||
                sessions.values.any { it.blockedContactsManager.isBlocked(jid) }
        }
    }

    // --- STORIES / STATUS (WhatsApp-style ephemeral updates) ---
    private val storyExpiryTicker: Flow<Long> = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(System.currentTimeMillis())
            kotlinx.coroutines.delay(60_000L)
        }
    }

    val stories: Flow<List<com.ndregil.inchat.data.model.UserStory>> = combine(
        database.storyDao().getActiveStories(System.currentTimeMillis() - 24 * 60 * 60 * 1000L),
        database.storyDao().getAllStoryViewers(),
        allAvatarUpdates.onStart { emit("") },
        storyExpiryTicker
    ) { entities, allViewers, _, nowMs ->
        val contacts = rosterContacts.value
        val expiryCutoff = nowMs - 24L * 60L * 60L * 1000L
        entities.filter { it.timestamp >= expiryCutoff }.map { entity ->
            val avatar = getAvatarForAccount(entity.accountJid, entity.senderJid)
            val viewers = allViewers
                .asSequence()
                .filter { it.storyId == entity.id }
                .distinctBy { it.viewerJid.trim().substringBefore("/").lowercase() }
                .map { viewerEntity ->
                    val cleanJid = viewerEntity.viewerJid.trim().substringBefore("/").lowercase()
                    val viewerAvatar = getAvatarForAccount(entity.accountJid, cleanJid)
                    val contact = contacts.find {
                        (entity.accountJid.isBlank() || it.accountJid.equals(entity.accountJid, ignoreCase = true)) &&
                            it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true)
                    } ?: contacts.find {
                        it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true)
                    }
                    val resolvedName = contact?.displayName?.takeIf { it.isNotBlank() }
                        ?: viewerEntity.viewerName.ifBlank { cleanJid.substringBefore("@") }
                    viewerEntity.toModel(viewerAvatar).copy(
                        viewerJid = cleanJid,
                        viewerName = resolvedName
                    )
                }
                .sortedByDescending { it.viewedAt }
                .toList()
            entity.toModel(avatar, viewers)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Sends a notification to the story owner that the user has viewed their status update.
     */
    suspend fun sendStoryViewedNotification(story: com.ndregil.inchat.data.model.UserStory) = withContext(Dispatchers.IO) {
        try {
            if (story.isMine) return@withContext
            val session = resolveExplicitSessionOrNull(story.accountJid.takeIf { it.isNotBlank() }, story.senderJid)
                ?: return@withContext
            val conn = session.smackConnectionManager.getRawConnection() ?: return@withContext
            if (!session.smackConnectionManager.isConnected()) return@withContext

            val myJid = session.accountJid
                .ifBlank { session.accountModel.jid }
                .ifBlank { conn.user?.asBareJid()?.toString() ?: "" }
                .trim()
                .substringBefore("/")
                .lowercase()
            if (myJid.isBlank()) return@withContext

            val targetBareJid = story.senderJid.trim().substringBefore("/").lowercase()
            if (targetBareJid.isBlank() || targetBareJid.equals(myJid, ignoreCase = true)) return@withContext

            if (story.viewers.any { it.viewerJid.trim().substringBefore("/").lowercase() == myJid }) {
                return@withContext
            }

            val myNick = session.accountModel.nickname.ifBlank { myJid.substringBefore("@") }

            val viewJson = org.json.JSONObject().apply {
                put("storyId", story.id)
                put("viewerJid", myJid)
                put("viewerName", myNick)
                put("timestamp", System.currentTimeMillis())
            }.toString()

            val msg = org.jivesoftware.smack.packet.Message(
                org.jxmpp.jid.impl.JidCreate.from(targetBareJid),
                org.jivesoftware.smack.packet.Message.Type.chat
            ).apply {
                subject = "INCHAT_STORY_VIEW"
                body = "[STORY_VIEWED] $viewJson"
                attachInternalControlHints(this)
            }
            conn.sendStanza(msg)
            val logXml = try { msg.toXML().toString() } catch (_: Throwable) { "" }
            Log.i("XmppRepository", "[$myJid] Sent story viewed notification to $targetBareJid for story ${story.id} with stanza: $logXml")
        } catch (e: Exception) {
            Log.w("XmppRepository", "Failed to send story viewed notification: ${e.message}")
        }
    }

    private fun openUriInputStream(uri: android.net.Uri): java.io.InputStream? {
        return try {
            context.contentResolver.openInputStream(uri)
        } catch (_: Exception) {
            null
        } ?: if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val file = java.io.File(uri.path!!)
            if (file.exists()) java.io.FileInputStream(file) else null
        } else {
            null
        }
    }

    private fun prepareStoryImageFile(mediaUri: android.net.Uri, targetFile: java.io.File): Boolean {
        return try {
            val orientation = try {
                openUriInputStream(mediaUri)?.use { exifStream ->
                    android.media.ExifInterface(exifStream).getAttributeInt(
                        android.media.ExifInterface.TAG_ORIENTATION,
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: android.media.ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                android.media.ExifInterface.ORIENTATION_NORMAL
            }

            val boundsOpts = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            openUriInputStream(mediaUri)?.use { stream ->
                android.graphics.BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            val maxEdge = 1440
            if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                var sampleSize = 1
                var halfW = boundsOpts.outWidth
                var halfH = boundsOpts.outHeight
                while ((halfW / sampleSize) > maxEdge * 2 || (halfH / sampleSize) > maxEdge * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val decoded = openUriInputStream(mediaUri)?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
                if (decoded != null) {
                    val matrix = android.graphics.Matrix()
                    when (orientation) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                        android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                        android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                        android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                            matrix.postRotate(90f)
                            matrix.postScale(-1f, 1f)
                        }
                        android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                            matrix.postRotate(270f)
                            matrix.postScale(-1f, 1f)
                        }
                    }

                    val rotated = if (!matrix.isIdentity) {
                        android.graphics.Bitmap.createBitmap(
                            decoded, 0, 0, decoded.width, decoded.height, matrix, true
                        ).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }

                    val longest = maxOf(rotated.width, rotated.height)
                    val finalBitmap = if (longest > maxEdge) {
                        val scale = maxEdge.toFloat() / longest.toFloat()
                        val targetW = (rotated.width * scale).toInt().coerceAtLeast(1)
                        val targetH = (rotated.height * scale).toInt().coerceAtLeast(1)
                        android.graphics.Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
                            if (it !== rotated) rotated.recycle()
                        }
                    } else {
                        rotated
                    }

                    targetFile.outputStream().use { out ->
                        finalBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
                        out.flush()
                    }
                    if (targetFile.length() > 1_200_000L) {
                        targetFile.outputStream().use { out ->
                            finalBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, out)
                            out.flush()
                        }
                    }
                    finalBitmap.recycle()
                    if (targetFile.exists() && targetFile.length() > 0L) {
                        return true
                    }
                }
            }

            // Fallback: copy raw stream if BitmapFactory could not decode
            openUriInputStream(mediaUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }
            targetFile.exists() && targetFile.length() > 0L
        } catch (e: Exception) {
            Log.w("XmppRepository", "prepareStoryImageFile failed: ${e.message}", e)
            false
        }
    }

    private fun resolveStoryVideoMetadata(mediaUri: android.net.Uri): Triple<Boolean, String, String> {
        val resolverMime = try {
            context.contentResolver.getType(mediaUri)?.takeIf { it.isNotBlank() && it != "*/*" }
        } catch (_: Exception) {
            null
        }
        var displayName: String? = null
        try {
            context.contentResolver.query(
                mediaUri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        displayName = cursor.getString(idx)
                    }
                }
            }
        } catch (_: Exception) {
        }

        val candidateName = displayName ?: mediaUri.lastPathSegment ?: mediaUri.toString()
        val isVideo = com.ndregil.inchat.util.MediaUrlUtils.isKnownVideoUrl(candidateName, resolverMime)
        if (!isVideo) {
            return Triple(false, resolverMime ?: "image/jpeg", "jpg")
        }

        val extFromName = candidateName.substringAfterLast('.', "")
            .takeIf { candidateName.contains('.') && it.isNotBlank() && it.length <= 10 }
            ?.lowercase(java.util.Locale.ROOT)
        val mime = resolverMime?.takeIf { it.startsWith("video/", ignoreCase = true) }
            ?: extFromName?.let { android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
                ?.takeIf { it.startsWith("video/", ignoreCase = true) }
            ?: "video/mp4"
        val ext = extFromName
            ?: android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.takeIf { it.isNotBlank() }
            ?: "mp4"
        return Triple(true, mime, ext)
    }

    private fun prepareStoryVideoFile(mediaUri: android.net.Uri, targetFile: java.io.File): Boolean {
        return try {
            openUriInputStream(mediaUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    output.flush()
                }
            }
            targetFile.exists() && targetFile.length() > 0L
        } catch (e: Exception) {
            Log.w("XmppRepository", "prepareStoryVideoFile failed: ${e.message}", e)
            false
        }
    }

    suspend fun publishStory(
        text: String,
        mediaUri: android.net.Uri? = null,
        backgroundColorHex: String = "#0284C7",
        accountJid: String? = null
    ): Result<com.ndregil.inchat.data.model.UserStory> = withContext(Dispatchers.IO) {
        try {
            val session = resolveExplicitSessionOrNull(accountJid)
                ?: return@withContext Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
            val acct = session.accountJid.ifBlank { normalizeBareJid(session.accountModel.jid) }
            val myJid = acct.ifBlank { currentAccount.value.jid }
            val myNick = session.accountModel.nickname.ifBlank { myJid.substringBefore("@") }
            val storyId = java.util.UUID.randomUUID().toString()
            val now = System.currentTimeMillis()

            var mediaUrl: String? = null
            var remoteMediaUrl: String? = null
            var mediaType = com.ndregil.inchat.data.model.StoryMediaType.TEXT

            if (mediaUri != null) {
                val storiesDir = java.io.File(context.filesDir, "stories").apply { mkdirs() }
                val (isVideo, detectedMime, videoExt) = resolveStoryVideoMetadata(mediaUri)

                val fileName = if (isVideo) "story_${storyId}.$videoExt" else "story_${storyId}.jpg"
                val uploadMime = if (isVideo) detectedMime else "image/jpeg"
                val localFile = java.io.File(storiesDir, fileName)

                val prepared = if (isVideo) {
                    prepareStoryVideoFile(mediaUri, localFile)
                } else {
                    prepareStoryImageFile(mediaUri, localFile)
                }

                if (!prepared || !localFile.exists() || localFile.length() <= 0L) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            if (isVideo) {
                                "Gagal memproses video dari kamera atau galeri."
                            } else {
                                "Gagal memproses gambar dari kamera atau galeri."
                            }
                        )
                    )
                }

                mediaUrl = localFile.absolutePath
                mediaType = if (isVideo) {
                    com.ndregil.inchat.data.model.StoryMediaType.VIDEO
                } else {
                    com.ndregil.inchat.data.model.StoryMediaType.IMAGE
                }
                Log.i(
                    "XmppRepository",
                    "[$acct] Saved local story ${mediaType.name} to: ${localFile.absolutePath} (${localFile.length()} bytes)"
                )

                // 2. Try uploading prepared localFile via XEP-0363 HTTP File Upload so remote contacts can view it
                try {
                    val conn = session.smackConnectionManager.getRawConnection()
                    if (conn != null && session.smackConnectionManager.isConnected()) {
                        val uploadUri = android.net.Uri.fromFile(localFile)
                        val uploadResult = smackFileUploadManager.uploadFile(
                            conn,
                            uploadUri,
                            fileName,
                            localFile.length(),
                            uploadMime
                        )
                        val uploadedUrl = uploadResult.getOrNull()
                        if (!uploadedUrl.isNullOrBlank()) {
                            mediaUrl = uploadedUrl
                            remoteMediaUrl = uploadedUrl
                            Log.i("XmppRepository", "[$acct] Uploaded story ${mediaType.name} via XEP-0363: $uploadedUrl")
                        } else {
                            Log.w("XmppRepository", "[$acct] XEP-0363 story upload failed: ${uploadResult.exceptionOrNull()?.message}")
                        }
                    }
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$acct] XEP-0363 remote upload for story failed or not supported: ${e.message}")
                }
            }

            val story = com.ndregil.inchat.data.model.UserStory(
                id = storyId,
                senderJid = myJid,
                senderName = myNick,
                text = text,
                mediaUrl = mediaUrl,
                mediaType = mediaType,
                backgroundColorHex = backgroundColorHex,
                timestamp = now,
                isMine = true,
                isViewed = true,
                accountJid = acct
            )

            // Save to local database
            database.storyDao().insertOrUpdateStory(
                com.ndregil.inchat.data.local.entity.StoryEntity.fromModel(story, accountJid = acct)
            )

            // Also broadcast presence status message if text is present
            if (text.isNotBlank()) {
                updateUserPresence(session.userPresence.value, text, accountJid = acct)
            }

            // Broadcast story announcement to online roster contacts via XMPP Message
            val conn = session.smackConnectionManager.getRawConnection()
            if (conn != null && session.smackConnectionManager.isConnected() &&
                (mediaType == com.ndregil.inchat.data.model.StoryMediaType.TEXT || remoteMediaUrl != null || text.isNotBlank())
            ) {
                val broadcastType = if (
                    (mediaType == com.ndregil.inchat.data.model.StoryMediaType.IMAGE ||
                        mediaType == com.ndregil.inchat.data.model.StoryMediaType.VIDEO) &&
                    remoteMediaUrl == null
                ) {
                    com.ndregil.inchat.data.model.StoryMediaType.TEXT
                } else {
                    mediaType
                }
                val storyJson = org.json.JSONObject().apply {
                    put("id", storyId)
                    put("senderName", myNick)
                    put("text", text)
                    if (remoteMediaUrl != null) put("mediaUrl", remoteMediaUrl)
                    put("mediaType", broadcastType.name)
                    put("bgColor", backgroundColorHex)
                    put("timestamp", now)
                }.toString()

                val contacts = session.smackRosterManager.contacts.value.ifEmpty {
                    rosterContacts.value.filter { it.accountJid.equals(acct, ignoreCase = true) }
                }
                contacts.forEach { contact ->
                    try {
                        val msg = org.jivesoftware.smack.packet.Message(
                            org.jxmpp.jid.impl.JidCreate.from(contact.jid),
                            org.jivesoftware.smack.packet.Message.Type.chat
                        )
                        msg.subject = "INCHAT_STORY"
                        msg.body = "[STORY_UPDATE]$storyJson"
                        attachInternalControlHints(msg)
                        conn.sendStanza(msg)
                    } catch (e: Exception) {
                        Log.w("XmppRepository", "[$acct] Could not send story to ${contact.jid}: ${e.message}")
                    }
                }
            }

            // Also publish story to personal PEP PubSub node ("urn:inchat:feed") so contacts can retrieve past posts
            val pepFeedPost = com.ndregil.inchat.ui.model.FeedPost(
                id = storyId,
                authorJid = myJid.trim().substringBefore("/").lowercase(),
                authorName = myNick,
                text = text,
                timestamp = now,
                mediaUrl = remoteMediaUrl ?: mediaUrl,
                mediaType = when (mediaType) {
                    com.ndregil.inchat.data.model.StoryMediaType.IMAGE -> com.ndregil.inchat.ui.model.FeedMediaType.IMAGE
                    com.ndregil.inchat.data.model.StoryMediaType.VIDEO -> com.ndregil.inchat.ui.model.FeedMediaType.VIDEO
                    com.ndregil.inchat.data.model.StoryMediaType.TEXT -> com.ndregil.inchat.ui.model.FeedMediaType.TEXT
                },
                backgroundColorHex = backgroundColorHex,
                source = com.ndregil.inchat.ui.model.FeedSource.STORY
            )
            _pepFeedPosts.value = (listOf(pepFeedPost) + _pepFeedPosts.value).distinctBy { it.id }.sortedByDescending { it.timestamp }
            if (conn != null && session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                scope.launch(Dispatchers.IO) {
                    val pepUrl = if (mediaType == com.ndregil.inchat.data.model.StoryMediaType.TEXT) null else remoteMediaUrl
                    pubSubFeedManager.publishToPersonalPep(conn, pepFeedPost.copy(mediaUrl = pepUrl))
                }
            }

            Result.success(story)
        } catch (e: Exception) {
            Log.e("XmppRepository", "Failed to publish story: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(storyId: String, accountJid: String? = null) {
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            database.storyDao().markStoryViewedForAccount(cleanAcct, storyId)
        } else {
            database.storyDao().markStoryViewed(storyId)
        }
    }

    suspend fun deleteStory(storyId: String, accountJid: String? = null) {
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            database.storyDao().deleteStoryForAccount(cleanAcct, storyId)
        } else {
            database.storyDao().deleteStory(storyId)
        }
        database.storyDao().deleteViewersForStory(storyId)
        _pepFeedPosts.value = _pepFeedPosts.value.filterNot { it.id == storyId }
    }

    // --- XMPP Feed (Beranda PEP/Stories & Jelajah Public MUC) ---

    private fun loadFeedStateForAccount(jid: String) {
        val cleanJid = jid.trim().substringBefore("/").lowercase()
        _followedFeedJids.value = pubSubFeedManager.loadFollowedJids(cleanJid)
        _feedInteractions.value = pubSubFeedManager.loadInteractions(cleanJid)
    }

    suspend fun ensureJelajahMucJoinedAndAutoJoin(
        forceMamRefresh: Boolean = false,
        accountJid: String? = null
    ) = withContext(Dispatchers.IO) {
        val session = resolveSession(accountJid, JELAJAH_MUC_JID)
        val acct = session.accountJid
        session.jelajahJoinMutex.withLock {
            try {
                val roomJid = JELAJAH_MUC_JID
                val account = session.accountModel.takeIf { it.jid.isNotBlank() } ?: currentAccount.value
                val resolvedNick = account.nickname.ifBlank {
                    account.username.ifBlank { account.jid.substringBefore("@").ifBlank { "InChatUser" } }
                }

                val existingRoom = if (acct.isNotBlank()) {
                    database.roomDao().getRoomByJidForAccount(acct, roomJid)
                        ?: database.roomDao().getRoomByJidForAccount("", roomJid)
                } else {
                    database.roomDao().getRoomByJid(roomJid)
                }
                val existingConfig = if (acct.isNotBlank()) {
                    database.roomConfigDao().getRoomConfigSyncForAccount(acct, roomJid)
                        ?: database.roomConfigDao().getRoomConfigSyncForAccount("", roomJid)
                } else {
                    database.roomConfigDao().getRoomConfigSync(roomJid)
                }
                val explicitAutoJoinOff = (existingConfig != null && !existingConfig.isAutoJoin) ||
                    (existingRoom != null && !existingRoom.isAutoJoin)
                val desiredAutoJoin = !explicitAutoJoinOff
                val needBookmarkSync = !explicitAutoJoinOff && (existingConfig?.isAutoJoin != true || existingRoom?.isAutoJoin != true)

                if (existingConfig == null) {
                    database.roomConfigDao().insertOrUpdateConfig(
                        RoomConfigEntity(
                            roomJid = roomJid,
                            roomName = existingRoom?.name ?: "# inchat",
                            nickname = resolvedNick,
                            isAutoJoin = desiredAutoJoin,
                            notificationsEnabled = true,
                            notificationMode = 1,
                            subject = existingRoom?.topic.orEmpty(),
                            isBookmarked = existingRoom?.isBookmarked ?: true,
                            colorHex = randomColorForRoom(roomJid),
                            isGroupChat = true,
                            accountJid = acct
                        )
                    )
                } else {
                    val upgradeLegacyMuted = existingConfig.notificationMode == 2 && !existingConfig.notificationsEnabled
                    if (existingConfig.isAutoJoin != desiredAutoJoin || !existingConfig.isGroupChat || upgradeLegacyMuted) {
                        database.roomConfigDao().insertOrUpdateConfig(
                            existingConfig.copy(
                                isAutoJoin = desiredAutoJoin,
                                isGroupChat = true,
                                notificationsEnabled = if (upgradeLegacyMuted) true else existingConfig.notificationsEnabled,
                                notificationMode = if (upgradeLegacyMuted) 1 else existingConfig.notificationMode
                            )
                        )
                    }
                }

                if (existingRoom == null) {
                    database.roomDao().insertOrUpdateRoom(
                        RoomEntity(
                            jid = roomJid,
                            name = "# inchat",
                            topic = "",
                            myNickname = resolvedNick,
                            occupantCount = 1,
                            unreadCount = 0,
                            lastMessageText = "",
                            lastMessageTime = System.currentTimeMillis(),
                            isJoined = false,
                            isBookmarked = existingConfig?.isBookmarked ?: true,
                            myRole = OccupantRole.PARTICIPANT,
                            myAffiliation = OccupantAffiliation.MEMBER,
                            colorHex = randomColorForRoom(roomJid),
                            isAutoJoin = desiredAutoJoin,
                            isGroupChat = true,
                            accountJid = acct
                        )
                    )
                } else if (existingRoom.isAutoJoin != desiredAutoJoin || !existingRoom.isGroupChat) {
                    database.roomDao().insertOrUpdateRoom(
                        existingRoom.copy(
                            isAutoJoin = desiredAutoJoin,
                            isGroupChat = true
                        )
                    )
                }

                val cacheKey = compositeRoomKey(acct, roomJid)
                roomGroupChatCache[cacheKey] = true
                roomConfigGroupChatCache[cacheKey] = true

                if (!session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                    return@withLock
                }

                if (needBookmarkSync) {
                    session.smackMucManager.saveBookmark(
                        roomJid = roomJid,
                        name = existingConfig?.roomName ?: existingRoom?.name ?: "# inchat",
                        nickname = existingConfig?.nickname?.takeIf { it.isNotBlank() } ?: resolvedNick,
                        password = LocalSecretCipher.decryptNullable(existingConfig?.password) ?: LocalSecretCipher.decryptNullable(existingRoom?.password),
                        autoJoin = desiredAutoJoin
                    )
                }

                val wasJoined = session.smackMucManager.isRoomJoined(roomJid)
                if (!wasJoined) {
                    val targetNick = existingConfig?.nickname?.takeIf { it.isNotBlank() }
                        ?: existingRoom?.myNickname?.takeIf { it.isNotBlank() }
                        ?: resolvedNick
                    val targetPass = LocalSecretCipher.decryptNullable(existingConfig?.password) ?: LocalSecretCipher.decryptNullable(existingRoom?.password).orEmpty()
                    val joinRes = joinRoom(
                        roomJid = roomJid,
                        name = existingRoom?.name ?: "# inchat",
                        nickname = targetNick,
                        topic = existingRoom?.topic.orEmpty(),
                        password = targetPass,
                        isAutoRejoin = false,
                        accountJid = acct
                    )
                    if (joinRes.isFailure) {
                        _exploreFeedStatus.value = "Tidak dapat memuat feed Jelajah saat ini."
                        return@withLock
                    }
                    if (acct.isNotBlank()) {
                        database.roomConfigDao().updateAutoJoinForAccount(acct, roomJid, desiredAutoJoin)
                        database.roomDao().updateAutoJoinForAccount(acct, roomJid, desiredAutoJoin)
                    } else {
                        database.roomConfigDao().updateAutoJoin(roomJid, desiredAutoJoin)
                        database.roomDao().updateAutoJoin(roomJid, desiredAutoJoin)
                    }
                }

                _exploreFeedStatus.value = null

                var topic = session.smackMucManager.getRoomSubject(roomJid)
                if (topic.isNullOrBlank()) {
                    val info = session.smackMucManager.getRoomInfo(roomJid).getOrNull()
                    topic = info?.subject?.trim()?.takeIf { it.isNotBlank() }
                        ?: info?.description?.trim()?.takeIf { it.isNotBlank() }
                }
                if (!topic.isNullOrBlank()) {
                    if (acct.isNotBlank()) {
                        database.roomDao().updateTopicForAccount(acct, roomJid, topic)
                        database.roomConfigDao().updateSubjectForAccount(acct, roomJid, topic)
                    } else {
                        database.roomDao().updateTopic(roomJid, topic)
                        database.roomConfigDao().updateSubject(roomJid, topic)
                    }
                }

                if (wasJoined && forceMamRefresh && session.smackMucManager.isMucMamSupported(roomJid)) {
                    syncMamHistory(roomJid, limit = 100, accountJid = acct)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$acct] ensureJelajahMucJoinedAndAutoJoin error: ${e.message}")
                _exploreFeedStatus.value = "Tidak dapat memuat feed Jelajah saat ini."
            }
        }
    }

    suspend fun refreshJelajahMuc(accountJid: String? = null) = withContext(Dispatchers.IO) {
        val session = resolveSession(accountJid, JELAJAH_MUC_JID)
        val myJid = session.accountJid.ifBlank { currentAccount.value.jid.trim().substringBefore("/").lowercase() }
        loadFeedStateForAccount(myJid)
        _isRefreshingFeed.value = true
        try {
            ensureJelajahMucJoinedAndAutoJoin(forceMamRefresh = true, accountJid = myJid)
        } finally {
            _isRefreshingFeed.value = false
        }
    }

    suspend fun refreshFeed(accountJid: String? = null) = withContext(Dispatchers.IO) {
        val session = resolveSession(accountJid)
        val myJid = session.accountJid.ifBlank { currentAccount.value.jid.trim().substringBefore("/").lowercase() }
        loadFeedStateForAccount(myJid)

        val conn = session.smackConnectionManager.getRawConnection()
        if (conn == null || !session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
            return@withContext
        }

        _isRefreshingFeed.value = true
        try {
            // 1. Fetch real PEP posts from self + roster contacts + followed authors (no fake/demo items)
            val contactsForAccount = session.smackRosterManager.contacts.value.ifEmpty {
                rosterContacts.value.filter { it.accountJid.equals(myJid, ignoreCase = true) }
            }
            val targetJids = (contactsForAccount.map { it.jid } + _followedFeedJids.value).distinct()
            val fetchedPepPosts = pubSubFeedManager.fetchContactsAndMyPepPosts(
                connection = conn,
                myBareJid = myJid,
                targetBareJids = targetJids
            )
            if (fetchedPepPosts.isNotEmpty()) {
                val cutoff24h = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
                val existingStories = if (myJid.isNotBlank()) {
                    database.storyDao().getAllStoriesForAccount(myJid).first().associateBy { it.id }
                } else {
                    database.storyDao().getAllStories().first().associateBy { it.id }
                }
                fetchedPepPosts.forEach { post ->
                    if (post.timestamp >= cutoff24h && !existingStories.containsKey(post.id)) {
                        val storyType = when (post.mediaType) {
                            com.ndregil.inchat.ui.model.FeedMediaType.IMAGE -> com.ndregil.inchat.data.model.StoryMediaType.IMAGE
                            com.ndregil.inchat.ui.model.FeedMediaType.VIDEO -> com.ndregil.inchat.data.model.StoryMediaType.VIDEO
                            else -> com.ndregil.inchat.data.model.StoryMediaType.TEXT
                        }
                        val cleanAuthor = post.authorJid.trim().substringBefore("/").lowercase()
                        val contact = contactsForAccount.find {
                            it.jid.trim().substringBefore("/").equals(cleanAuthor, ignoreCase = true)
                        }
                        val resolvedName = contact?.displayName?.takeIf { it.isNotBlank() } ?: post.authorName
                        val isMine = myJid.isNotBlank() && cleanAuthor.equals(myJid, ignoreCase = true)
                        database.storyDao().insertOrUpdateStory(
                            com.ndregil.inchat.data.local.entity.StoryEntity(
                                id = post.id,
                                senderJid = cleanAuthor,
                                senderName = resolvedName,
                                text = post.text,
                                mediaUrl = post.mediaUrl,
                                mediaType = storyType.name,
                                backgroundColorHex = post.backgroundColorHex ?: "#0284C7",
                                timestamp = post.timestamp,
                                isMine = isMine,
                                isViewed = isMine,
                                accountJid = myJid
                            )
                        )
                    }
                }
                _pepFeedPosts.value = (_pepFeedPosts.value + fetchedPepPosts)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestamp }
            }

            // 2. Refresh Jelajah public MUC room only if user has already joined / enabled auto-join for it
            val jelajahCfg = if (myJid.isNotBlank()) {
                database.roomConfigDao().getRoomConfigSyncForAccount(myJid, JELAJAH_MUC_JID)
            } else {
                database.roomConfigDao().getRoomConfigSync(JELAJAH_MUC_JID)
            }
            val jelajahDb = if (myJid.isNotBlank()) {
                database.roomDao().getRoomByJidForAccount(myJid, JELAJAH_MUC_JID)
            } else {
                database.roomDao().getRoomByJid(JELAJAH_MUC_JID)
            }
            if (session.smackMucManager.isRoomJoined(JELAJAH_MUC_JID) || jelajahCfg?.isAutoJoin == true || jelajahDb?.isAutoJoin == true) {
                ensureJelajahMucJoinedAndAutoJoin(forceMamRefresh = true, accountJid = myJid)
            }
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$myJid] refreshFeed error: ${e.message}")
        } finally {
            _isRefreshingFeed.value = false
        }
    }

    private fun initGoogleAdminAuthObserver() {
        try {
            val auth = FirebaseAuth.getInstance()
            auth.addAuthStateListener(firebaseAuthListener)
            updateGoogleAdminState(auth.currentUser)
        } catch (t: Throwable) {
            Log.w("XmppRepository", "Failed to initialize Google Admin auth listener: ${t.message}")
        }
    }

    private fun initCurrentUserBanObserver() {
        scope.launch {
            currentAccount
                .map { normalizeBanJid(it.jid) }
                .distinctUntilChanged()
                .collect { cleanJid ->
                    currentUserBanListener?.remove()
                    currentUserBanListener = null
                    val db = getFirestoreOrNull()
                    if (db == null || cleanJid.length < 3 || !cleanJid.matches(VALID_JID_DOC_REGEX)) {
                        _currentUserJelajahBan.value = null
                    } else {
                        try {
                            currentUserBanListener = db.collection("jelajah_banned")
                                .document(cleanJid)
                                .addSnapshotListener { doc, error ->
                                    if (error != null) {
                                        FirestoreErrorHandler.handleFirestoreError(
                                            error,
                                            OperationType.GET,
                                            "jelajah_banned/$cleanJid"
                                        )
                                        return@addSnapshotListener
                                    }
                                    if (doc != null && doc.exists()) {
                                        _currentUserJelajahBan.value = JelajahBannedUser(
                                            jid = doc.getString("jid") ?: doc.id,
                                            reason = doc.getString("reason") ?: "",
                                            bannedByUid = doc.getString("bannedByUid") ?: "",
                                            bannedByEmail = doc.getString("bannedByEmail"),
                                            bannedAtMs = doc.getTimestamp("bannedAt")?.toDate()?.time ?: 0L
                                        )
                                    } else {
                                        _currentUserJelajahBan.value = null
                                    }
                                }
                        } catch (t: Throwable) {
                            Log.w("XmppRepository", "Failed to observe ban status for $cleanJid: ${t.message}")
                        }
                    }
                }
        }
    }

    private suspend fun checkRegistryAdmin(
        uid: String,
        normalizedEmail: String,
        forceServer: Boolean
    ): Boolean {
        val db = getFirestoreOrNull() ?: return false
        val source = if (forceServer) Source.SERVER else Source.DEFAULT
        var isRegistryAdmin = try {
            if (uid.matches(VALID_JID_DOC_REGEX)) {
                db.collection("jelajah_admins").document(uid).get(source).await().exists()
            } else {
                false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "jelajah_admins/$uid")
            false
        }

        if (!isRegistryAdmin && normalizedEmail.isNotBlank() && normalizedEmail.matches(VALID_JID_DOC_REGEX)) {
            isRegistryAdmin = try {
                db.collection("jelajah_admins").document(normalizedEmail).get(source).await().exists()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, "jelajah_admins/$normalizedEmail")
                false
            }
        }
        return isRegistryAdmin
    }

    private fun updateGoogleAdminState(user: FirebaseUser?) {
        if (user == null) {
            detachAdminModerationListeners()
            detachOwnerAdminRegistryListener()
            _jelajahReports.value = emptyList()
            _jelajahBannedUsers.value = emptyList()
            _jelajahAdmins.value = emptyList()
            _googleAdminState.value = GoogleAdminState()
            return
        }

        val normalizedEmail = user.email?.trim()?.lowercase().orEmpty()
        val isVerified = user.isEmailVerified
        val isOwnerAccount = isVerified && normalizedEmail == JELAJAH_OWNER_ADMIN_EMAIL.lowercase()

        if (!isVerified) {
            detachAdminModerationListeners()
            detachOwnerAdminRegistryListener()
            _jelajahReports.value = emptyList()
            _jelajahBannedUsers.value = emptyList()
            _jelajahAdmins.value = emptyList()
            _googleAdminState.value = GoogleAdminState()
            scope.launch {
                signOutGoogleAdmin(context)
            }
            return
        }

        if (isOwnerAccount) {
            _googleAdminState.value = GoogleAdminState(
                isSignedIn = true,
                uid = user.uid,
                email = user.email,
                displayName = user.displayName,
                photoUrl = user.photoUrl?.toString(),
                isEmailVerified = true,
                isAdmin = true,
                isOwner = true,
                isCheckingAdminRole = false
            )
            attachAdminModerationListeners()
            attachOwnerAdminRegistryListener()
            return
        }

        detachOwnerAdminRegistryListener()
        _jelajahAdmins.value = emptyList()
        _googleAdminState.value = GoogleAdminState(isCheckingAdminRole = true)

        val uid = user.uid
        scope.launch(Dispatchers.IO) {
            val isRegistryAdmin = checkRegistryAdmin(uid, normalizedEmail, forceServer = false)

            val stillSameUser = runCatching {
                val cur = FirebaseAuth.getInstance().currentUser
                cur != null && cur.uid == uid && cur.isEmailVerified
            }.getOrDefault(false)
            if (!stillSameUser) return@launch

            if (isRegistryAdmin) {
                _googleAdminState.value = GoogleAdminState(
                    isSignedIn = true,
                    uid = user.uid,
                    email = user.email,
                    displayName = user.displayName,
                    photoUrl = user.photoUrl?.toString(),
                    isEmailVerified = true,
                    isAdmin = true,
                    isOwner = false,
                    isCheckingAdminRole = false
                )
                attachAdminModerationListeners()
            } else {
                signOutGoogleAdmin(context)
            }
        }
    }

    suspend fun verifyGoogleAdminSignIn(rejectedMessage: String): Result<Unit> {
        isVerifyingGoogleAdminSignIn = true
        try {
            val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            if (currentUser == null) {
                signOutGoogleAdmin(context)
                return Result.failure(IllegalStateException(rejectedMessage))
            }
            try {
                currentUser.reload().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "Firebase user reload warning: ${e.message}")
            }
            val freshUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: currentUser
            val normalizedEmail = freshUser.email?.trim()?.lowercase().orEmpty()
            if (!freshUser.isEmailVerified) {
                signOutGoogleAdmin(context)
                return Result.failure(IllegalAccessException(rejectedMessage))
            }

            val isOwnerAccount = normalizedEmail == JELAJAH_OWNER_ADMIN_EMAIL.lowercase()
            if (isOwnerAccount) {
                _googleAdminState.value = GoogleAdminState(
                    isSignedIn = true,
                    uid = freshUser.uid,
                    email = freshUser.email,
                    displayName = freshUser.displayName,
                    photoUrl = freshUser.photoUrl?.toString(),
                    isEmailVerified = true,
                    isAdmin = true,
                    isOwner = true,
                    isCheckingAdminRole = false
                )
                attachAdminModerationListeners()
                attachOwnerAdminRegistryListener()
                return Result.success(Unit)
            }

            val isRegistryAdmin = withContext(Dispatchers.IO) {
                checkRegistryAdmin(freshUser.uid, normalizedEmail, forceServer = true)
            }
            if (isRegistryAdmin) {
                detachOwnerAdminRegistryListener()
                _jelajahAdmins.value = emptyList()
                _googleAdminState.value = GoogleAdminState(
                    isSignedIn = true,
                    uid = freshUser.uid,
                    email = freshUser.email,
                    displayName = freshUser.displayName,
                    photoUrl = freshUser.photoUrl?.toString(),
                    isEmailVerified = true,
                    isAdmin = true,
                    isOwner = false,
                    isCheckingAdminRole = false
                )
                attachAdminModerationListeners()
                return Result.success(Unit)
            }

            signOutGoogleAdmin(context)
            return Result.failure(IllegalAccessException(rejectedMessage))
        } finally {
            isVerifyingGoogleAdminSignIn = false
        }
    }

    suspend fun refreshGoogleAdminState() {
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (user != null) {
            try {
                user.reload().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("XmppRepository", "Firebase user reload warning: ${e.message}")
            }
        }
        updateGoogleAdminState(runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull())
    }

    suspend fun signOutGoogleAdmin(context: android.content.Context) {
        detachAdminModerationListeners()
        detachOwnerAdminRegistryListener()
        _jelajahReports.value = emptyList()
        _jelajahBannedUsers.value = emptyList()
        _jelajahAdmins.value = emptyList()
        _googleAdminState.value = GoogleAdminState()
        GoogleAdminAuthHelper.signOutGoogle(context)
    }

    private fun attachAdminModerationListeners() {
        if (!_googleAdminState.value.isAdmin) return
        val db = getFirestoreOrNull() ?: return
        if (jelajahReportsListener == null) {
            try {
                jelajahReportsListener = db.collection("jelajah_reports")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(100)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            FirestoreErrorHandler.handleFirestoreError(
                                error,
                                OperationType.LIST,
                                "jelajah_reports"
                            )
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            _jelajahReports.value = snapshot.documents.mapNotNull { doc ->
                                try {
                                    JelajahReport(
                                        id = doc.id,
                                        postId = doc.getString("postId") ?: "",
                                        commentId = doc.getString("commentId"),
                                        postAuthorJid = doc.getString("postAuthorJid") ?: "",
                                        postAuthorName = doc.getString("postAuthorName") ?: "",
                                        postSnippet = doc.getString("postSnippet") ?: "",
                                        reporterJid = doc.getString("reporterJid") ?: "",
                                        reason = doc.getString("reason") ?: "",
                                        status = doc.getString("status") ?: "OPEN",
                                        createdAtMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                                        resolvedByUid = doc.getString("resolvedByUid")
                                    )
                                } catch (_: Exception) { null }
                            }
                        }
                    }
            } catch (t: Throwable) {
                Log.w("XmppRepository", "Failed to attach jelajah_reports listener: ${t.message}")
            }
        }

        if (jelajahBannedListListener == null) {
            try {
                jelajahBannedListListener = db.collection("jelajah_banned")
                    .orderBy("bannedAt", Query.Direction.DESCENDING)
                    .limit(200)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            FirestoreErrorHandler.handleFirestoreError(
                                error,
                                OperationType.LIST,
                                "jelajah_banned"
                            )
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            _jelajahBannedUsers.value = snapshot.documents.mapNotNull { doc ->
                                try {
                                    JelajahBannedUser(
                                        jid = doc.getString("jid") ?: doc.id,
                                        reason = doc.getString("reason") ?: "",
                                        bannedByUid = doc.getString("bannedByUid") ?: "",
                                        bannedByEmail = doc.getString("bannedByEmail"),
                                        bannedAtMs = doc.getTimestamp("bannedAt")?.toDate()?.time ?: 0L
                                    )
                                } catch (_: Exception) { null }
                            }
                        }
                    }
            } catch (t: Throwable) {
                Log.w("XmppRepository", "Failed to attach jelajah_banned listener: ${t.message}")
            }
        }
    }

    private fun detachAdminModerationListeners() {
        jelajahReportsListener?.remove()
        jelajahReportsListener = null
        jelajahBannedListListener?.remove()
        jelajahBannedListListener = null
    }

    private fun attachOwnerAdminRegistryListener() {
        if (!_googleAdminState.value.isOwner) return
        val db = getFirestoreOrNull() ?: return
        if (jelajahAdminsListener == null) {
            try {
                jelajahAdminsListener = db.collection("jelajah_admins")
                    .orderBy("addedAt", Query.Direction.DESCENDING)
                    .limit(100)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            FirestoreErrorHandler.handleFirestoreError(
                                error,
                                OperationType.LIST,
                                "jelajah_admins"
                            )
                            return@addSnapshotListener
                        }
                        if (snapshot != null) {
                            _jelajahAdmins.value = snapshot.documents.mapNotNull { doc ->
                                try {
                                    JelajahAdminEntry(
                                        id = doc.id,
                                        email = doc.getString("email") ?: doc.id,
                                        displayName = doc.getString("displayName") ?: doc.id,
                                        addedByUid = doc.getString("addedByUid") ?: "",
                                        addedAtMs = doc.getTimestamp(
                                            "addedAt",
                                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                        )?.toDate()?.time ?: 0L
                                    )
                                } catch (_: Exception) {
                                    null
                                }
                            }
                        }
                    }
            } catch (t: Throwable) {
                Log.w("XmppRepository", "Failed to attach jelajah_admins listener: ${t.message}")
            }
        }
    }

    private fun detachOwnerAdminRegistryListener() {
        jelajahAdminsListener?.remove()
        jelajahAdminsListener = null
    }

    private fun normalizeBanJid(rawJid: String): String {
        return rawJid.trim().substringBefore("/").lowercase()
    }

    private fun initFirestoreJelajahListener() {
        val db = getFirestoreOrNull() ?: return
        try {
            db.collection("jelajah_posts")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(100)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, "jelajah_posts")
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val posts = snapshot.documents.mapNotNull { doc ->
                            try {
                                val id = doc.id
                                val authorJid = doc.getString("authorJid") ?: ""
                                val authorName = doc.getString("authorName") ?: ""
                                val authorUid = doc.getString("authorUid")
                                val text = doc.getString("text") ?: ""
                                val mediaUrl = doc.getString("mediaUrl")
                                val mediaTypeStr = doc.getString("mediaType") ?: "TEXT"
                                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                                val likes = (doc.get("likes") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                                val commentsRaw = (doc.get("comments") as? List<*>)
                                    ?.mapNotNull { it as? Map<*, *> } ?: emptyList()

                                val myJid = currentAccount.value.jid.trim().substringBefore("/").lowercase()

                                val comments = commentsRaw.mapNotNull { cMap ->
                                    try {
                                        val commentLikes = (cMap["likes"] as? List<*>)
                                            ?.filterIsInstance<String>() ?: emptyList()
                                        val cMediaTypeStr = (cMap["mediaType"] as? String) ?: "TEXT"
                                        com.ndregil.inchat.ui.model.FeedComment(
                                            id = cMap["id"] as? String ?: java.util.UUID.randomUUID().toString(),
                                            authorJid = cMap["authorJid"] as? String ?: "",
                                            authorName = cMap["authorName"] as? String ?: "",
                                            text = cMap["text"] as? String ?: "",
                                            timestamp = (cMap["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                            mediaUrl = cMap["mediaUrl"] as? String,
                                            mediaType = when (cMediaTypeStr.uppercase()) {
                                                "IMAGE" -> com.ndregil.inchat.ui.model.FeedMediaType.IMAGE
                                                "VIDEO" -> com.ndregil.inchat.ui.model.FeedMediaType.VIDEO
                                                "FILE" -> com.ndregil.inchat.ui.model.FeedMediaType.FILE
                                                else -> com.ndregil.inchat.ui.model.FeedMediaType.TEXT
                                            },
                                            fileName = cMap["fileName"] as? String,
                                            fileMimeType = cMap["fileMimeType"] as? String,
                                            likesCount = commentLikes.size,
                                            isLiked = myJid.isNotBlank() && commentLikes.contains(myJid),
                                            parentCommentId = cMap["parentCommentId"] as? String,
                                            replyToAuthorName = cMap["replyToNickname"] as? String,
                                            senderNickname = cMap["senderNickname"] as? String ?: (cMap["authorName"] as? String)
                                        )
                                    } catch (_: Exception) { null }
                                }

                                val avatarBytes = getAvatarForAccount(null, authorJid)

                                com.ndregil.inchat.ui.model.FeedPost(
                                    id = id,
                                    authorJid = authorJid,
                                    authorName = authorName,
                                    authorAvatar = avatarBytes,
                                    text = text,
                                    mediaUrl = mediaUrl,
                                    mediaType = when (mediaTypeStr.uppercase()) {
                                        "IMAGE" -> com.ndregil.inchat.ui.model.FeedMediaType.IMAGE
                                        "VIDEO" -> com.ndregil.inchat.ui.model.FeedMediaType.VIDEO
                                        "FILE" -> com.ndregil.inchat.ui.model.FeedMediaType.FILE
                                        else -> com.ndregil.inchat.ui.model.FeedMediaType.TEXT
                                    },
                                    source = FeedSource.PUBSUB,
                                    timestamp = timestamp,
                                    likesCount = likes.size,
                                    isLiked = myJid.isNotBlank() && likes.contains(myJid),
                                    comments = comments,
                                    authorUid = authorUid
                                )
                            } catch (_: Exception) { null }
                        }
                        _firestoreJelajahPosts.value = posts
                    }
                }
        } catch (t: Throwable) {
            Log.w("XmppRepository", "Failed to initialize Firestore jelajah listener: ${t.message}")
        }
    }

    suspend fun publishJelajahMucPost(
        text: String,
        mediaUri: android.net.Uri? = null,
        accountJid: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank() && mediaUri == null) {
            return@withContext Result.failure(
                Exception("Isi postingan atau lampiran media tidak boleh kosong.")
            )
        }
        _isPublishingExplorePost.value = true
        val postId = java.util.UUID.randomUUID().toString()
        try {
            val session = resolveSession(accountJid)
            val account = session.accountModel.takeIf { it.jid.isNotBlank() } ?: currentAccount.value
            val rawJid = session.accountJid.ifBlank {
                account.jid.ifBlank {
                    if (account.username.isNotBlank() && account.domain.isNotBlank()) "${account.username}@${account.domain}" else ""
                }
            }
            val myJid = rawJid.trim().substringBefore("/").lowercase()
            if (myJid.isBlank()) {
                return@withContext Result.failure(
                    Exception("Hubungkan akun XMPP Anda terlebih dahulu sebelum memposting ke Jelajah.")
                )
            }
            val activeBan = _jelajahBannedUsers.value.find { it.jid.equals(myJid, ignoreCase = true) }
                ?: _currentUserJelajahBan.value?.takeIf { it.jid.isBlank() || it.jid.equals(myJid, ignoreCase = true) }
            if (activeBan != null && !_googleAdminState.value.isAdmin) {
                return@withContext Result.failure(
                    Exception("Akun Anda sedang diblokir dari Jelajah (${activeBan.reason.ifBlank { "Melanggar aturan" }}).")
                )
            }
            val myName = account.nickname.ifBlank {
                account.username.ifBlank { myJid.substringBefore("@").ifBlank { "InChatUser" } }
            }.take(128)

            var uploadedUrl: String? = null
            var mediaTypeStr = "TEXT"
            if (mediaUri != null) {
                val conn = session.smackConnectionManager.getRawConnection()
                if (conn == null || !session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                    return@withContext Result.failure(
                        Exception("Harus terhubung ke server XMPP untuk mengunggah media Jelajah.")
                    )
                }
                val uploaded = try {
                    val meta = smackFileUploadManager.resolveUriMetadata(mediaUri)
                    val uploadRes = smackFileUploadManager.uploadFileDetailed(
                        connection = conn,
                        uri = mediaUri,
                        fileName = meta.fileName,
                        fileSize = meta.fileSize,
                        mimeType = meta.mimeType
                    )
                    uploadRes.getOrElse { ex ->
                        return@withContext Result.failure(
                            Exception(ex.message ?: "Gagal mengunggah media postingan Jelajah.")
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("XmppRepository", "[$myJid] Upload media for Firestore jelajah post failed: ${e.message}")
                    return@withContext Result.failure(
                        Exception(e.message ?: "Gagal mengunggah media postingan Jelajah.")
                    )
                }
                uploadedUrl = uploaded.url
                mediaTypeStr = when {
                    uploaded.mimeType.startsWith("video", ignoreCase = true) -> "VIDEO"
                    uploaded.mimeType.startsWith("image", ignoreCase = true) -> "IMAGE"
                    else -> "FILE"
                }
            }

            val firebaseUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
            val postMap = hashMapOf<String, Any?>(
                "id" to postId,
                "authorJid" to myJid,
                "authorName" to myName,
                "text" to cleanText.take(5000),
                "mediaUrl" to uploadedUrl,
                "mediaType" to mediaTypeStr,
                "timestamp" to System.currentTimeMillis(),
                "likes" to emptyList<String>(),
                "comments" to emptyList<Map<String, Any>>()
            )
            if (!firebaseUid.isNullOrBlank()) {
                postMap["authorUid"] = firebaseUid
            }

            val db = getFirestoreOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
            db.collection("jelajah_posts").document(postId).set(postMap).await()
            _exploreFeedStatus.value = null
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "jelajah_posts/$postId"))
        } finally {
            _isPublishingExplorePost.value = false
        }
    }

    fun toggleLikeFeedPost(post: com.ndregil.inchat.ui.model.FeedPost, accountJid: String? = null) {
        scope.launch(Dispatchers.IO) {
            val session = resolveSession(accountJid, post.roomJid)
            val myJid = session.accountJid.ifBlank { currentAccount.value.jid.trim().substringBefore("/").lowercase() }
            val isFirestorePost = post.source == FeedSource.PUBSUB || _firestoreJelajahPosts.value.any { it.id == post.id }
            if (isFirestorePost) {
                if (myJid.isBlank()) return@launch
                val activeBan = _jelajahBannedUsers.value.find { it.jid.equals(myJid, ignoreCase = true) }
                    ?: _currentUserJelajahBan.value?.takeIf { it.jid.isBlank() || it.jid.equals(myJid, ignoreCase = true) }
                if (activeBan != null && !_googleAdminState.value.isAdmin) return@launch
                val db = getFirestoreOrNull() ?: return@launch
                try {
                    val docRef = db.collection("jelajah_posts").document(post.id)
                    var targetAuthorBare = ""
                    db.runTransaction { transaction ->
                        val snapshot = transaction.get(docRef)
                        targetAuthorBare = (snapshot.getString("authorJid") ?: "").trim().substringBefore("/").lowercase()
                        val likes = (snapshot.get("likes") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                        val newLikes = if (likes.contains(myJid)) likes - myJid else likes + myJid
                        transaction.update(docRef, "likes", newLikes)
                    }.await()

                    val conn = session.smackConnectionManager.getRawConnection()
                    if (conn != null && session.smackConnectionManager.isConnected() &&
                        targetAuthorBare.isNotBlank() && targetAuthorBare.contains("@") &&
                        !targetAuthorBare.equals(myJid, ignoreCase = true)
                    ) {
                        try {
                            val payload = org.json.JSONObject().apply {
                                put("postId", post.id)
                                put("liked", true)
                                put("timestamp", System.currentTimeMillis())
                            }.toString()
                            val msg = org.jivesoftware.smack.packet.Message(
                                org.jxmpp.jid.impl.JidCreate.from(targetAuthorBare),
                                org.jivesoftware.smack.packet.Message.Type.chat
                            ).apply {
                                subject = "INCHAT_FEED_LIKE"
                                body = "[FEED_LIKE]$payload"
                                attachInternalControlHints(this)
                            }
                            conn.sendStanza(msg)
                        } catch (_: Exception) {}
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "jelajah_posts/${post.id}")
                }
                return@launch
            }
            val currentMap = _feedInteractions.value.toMutableMap()
            val existing = currentMap[post.id] ?: com.ndregil.inchat.data.network.FeedEngagement()
            val newLiked = !existing.isLiked
            val newCount = if (newLiked) existing.likesCount + 1 else (existing.likesCount - 1).coerceAtLeast(0)
            currentMap[post.id] = existing.copy(isLiked = newLiked, likesCount = newCount)
            _feedInteractions.value = currentMap
            pubSubFeedManager.saveInteractions(myJid, currentMap)

            // Notify author via XMPP stanza if not own post and target is a real user JID (not a MUC room JID)
            val targetBare = post.authorJid.trim().substringBefore("/").lowercase()
            val conn = session.smackConnectionManager.getRawConnection()
            if (conn != null && session.smackConnectionManager.isConnected() &&
                targetBare.isNotBlank() && targetBare.contains("@") &&
                !targetBare.equals(myJid, ignoreCase = true) &&
                !targetBare.equals(JELAJAH_MUC_JID, ignoreCase = true) &&
                !isMucJid(targetBare, myJid)
            ) {
                try {
                    val payload = org.json.JSONObject().apply {
                        put("postId", post.id)
                        put("liked", newLiked)
                        put("timestamp", System.currentTimeMillis())
                    }.toString()
                    val msg = org.jivesoftware.smack.packet.Message(
                        org.jxmpp.jid.impl.JidCreate.from(targetBare),
                        org.jivesoftware.smack.packet.Message.Type.chat
                    ).apply {
                        subject = "INCHAT_FEED_LIKE"
                        body = "[FEED_LIKE]$payload"
                        attachInternalControlHints(this)
                    }
                    conn.sendStanza(msg)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun addFeedComment(
        post: com.ndregil.inchat.ui.model.FeedPost,
        text: String,
        mediaUri: android.net.Uri? = null,
        parentCommentId: String? = null,
        replyToAuthorName: String? = null,
        replyTargetJid: String? = null,
        replyTargetMessageId: String? = null,
        replyToTargetNick: String? = null,
        accountJid: String? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isBlank() && mediaUri == null) return

        val isFirestorePost = post.source == FeedSource.PUBSUB || _firestoreJelajahPosts.value.any { it.id == post.id }
        if (isFirestorePost) {
            scope.launch(Dispatchers.IO) {
                _isSendingFeedComment.value = true
                _feedCommentError.value = null
                try {
                    val session = resolveSession(accountJid)
                    val account = session.accountModel.takeIf { it.jid.isNotBlank() } ?: currentAccount.value
                    val rawJid = session.accountJid.ifBlank {
                        account.jid.ifBlank {
                            if (account.username.isNotBlank() && account.domain.isNotBlank()) "${account.username}@${account.domain}" else ""
                        }
                    }
                    val myJid = rawJid.trim().substringBefore("/").lowercase()
                    if (myJid.isBlank()) {
                        _feedCommentError.value = "Hubungkan akun XMPP terlebih dahulu untuk mengirim komentar."
                        return@launch
                    }
                    val activeBan = _jelajahBannedUsers.value.find { it.jid.equals(myJid, ignoreCase = true) }
                        ?: _currentUserJelajahBan.value?.takeIf { it.jid.isBlank() || it.jid.equals(myJid, ignoreCase = true) }
                    if (activeBan != null && !_googleAdminState.value.isAdmin) {
                        _feedCommentError.value = "Akun Anda sedang diblokir dari Jelajah (${activeBan.reason.ifBlank { "Melanggar aturan" }})."
                        return@launch
                    }
                    val myName = account.nickname.ifBlank {
                        account.username.ifBlank { myJid.substringBefore("@").ifBlank { "InChatUser" } }
                    }.take(128)

                    var commentMediaUrl: String? = null
                    var commentMediaTypeStr = "TEXT"
                    var commentFileName: String? = null
                    var commentMime: String? = null

                    if (mediaUri != null) {
                        val conn = session.smackConnectionManager.getRawConnection()
                        if (conn == null || !session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                            _feedCommentError.value = "Harus terhubung ke server XMPP untuk mengirim lampiran komentar."
                            return@launch
                        }
                        val uploaded = try {
                            val meta = smackFileUploadManager.resolveUriMetadata(mediaUri)
                            val uploadRes = smackFileUploadManager.uploadFileDetailed(
                                connection = conn,
                                uri = mediaUri,
                                fileName = meta.fileName,
                                fileSize = meta.fileSize,
                                mimeType = meta.mimeType
                            )
                            uploadRes.getOrElse { ex ->
                                _feedCommentError.value = ex.message ?: "Gagal mengunggah lampiran komentar."
                                return@launch
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w("XmppRepository", "[$myJid] Upload comment media failed: ${e.message}")
                            _feedCommentError.value = e.message ?: "Gagal mengunggah lampiran komentar."
                            return@launch
                        }
                        commentMediaUrl = uploaded.url
                        commentFileName = uploaded.fileName
                        commentMime = uploaded.mimeType
                        commentMediaTypeStr = when {
                            uploaded.mimeType.startsWith("video", ignoreCase = true) -> "VIDEO"
                            uploaded.mimeType.startsWith("image", ignoreCase = true) -> "IMAGE"
                            else -> "FILE"
                        }
                    }

                    val targetNick = replyToTargetNick?.takeIf { it.isNotBlank() } ?: replyToAuthorName
                    val formattedText = if (!targetNick.isNullOrBlank() && cleanText.isNotBlank()) {
                        "@$targetNick $cleanText"
                    } else if (!targetNick.isNullOrBlank()) {
                        "@$targetNick"
                    } else {
                        cleanText
                    }

                    val commentId = java.util.UUID.randomUUID().toString()
                    val commentMap = mutableMapOf<String, Any>(
                        "id" to commentId,
                        "authorJid" to myJid,
                        "authorName" to myName,
                        "senderNickname" to myName,
                        "text" to formattedText.take(5000),
                        "timestamp" to System.currentTimeMillis(),
                        "likes" to emptyList<String>(),
                        "mediaType" to commentMediaTypeStr
                    )
                    if (!targetNick.isNullOrBlank()) {
                        commentMap["replyToNickname"] = targetNick
                    }
                    if (!parentCommentId.isNullOrBlank()) {
                        commentMap["parentCommentId"] = parentCommentId
                    }
                    if (!commentMediaUrl.isNullOrBlank()) {
                        commentMap["mediaUrl"] = commentMediaUrl
                        commentFileName?.let { commentMap["fileName"] = it }
                        commentMime?.let { commentMap["fileMimeType"] = it }
                    }

                    val db = getFirestoreOrNull() ?: run {
                        _feedCommentError.value = "Layanan cloud Jelajah tidak tersedia."
                        return@launch
                    }
                    val docRef = db.collection("jelajah_posts").document(post.id)
                    var targetAuthorBare = ""
                    db.runTransaction { transaction ->
                        val snapshot = transaction.get(docRef)
                        targetAuthorBare = (snapshot.getString("authorJid") ?: "").trim().substringBefore("/").lowercase()
                        val comments = (snapshot.get("comments") as? List<*>)
                            ?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                        transaction.update(docRef, "comments", comments + commentMap)
                    }.await()

                    val conn = session.smackConnectionManager.getRawConnection()
                    if (conn != null && session.smackConnectionManager.isConnected() &&
                        targetAuthorBare.isNotBlank() && targetAuthorBare.contains("@") &&
                        !targetAuthorBare.equals(myJid, ignoreCase = true)
                    ) {
                        try {
                            val payload = org.json.JSONObject().apply {
                                put("postId", post.id)
                                put("commentId", commentId)
                                put("authorName", myName)
                                put("text", cleanText)
                                put("timestamp", System.currentTimeMillis())
                                if (!commentMediaUrl.isNullOrBlank()) put("mediaUrl", commentMediaUrl)
                                put("mediaType", commentMediaTypeStr)
                                if (!commentFileName.isNullOrBlank()) put("fileName", commentFileName)
                                if (!commentMime.isNullOrBlank()) put("fileMimeType", commentMime)
                                if (!parentCommentId.isNullOrBlank()) put("parentCommentId", parentCommentId)
                                if (!targetNick.isNullOrBlank()) put("replyToAuthorName", targetNick)
                            }.toString()
                            val msg = org.jivesoftware.smack.packet.Message(
                                org.jxmpp.jid.impl.JidCreate.from(targetAuthorBare),
                                org.jivesoftware.smack.packet.Message.Type.chat
                            ).apply {
                                subject = "INCHAT_FEED_COMMENT"
                                body = "[FEED_COMMENT]$payload"
                                attachInternalControlHints(this)
                            }
                            conn.sendStanza(msg)
                        } catch (_: Exception) {}
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val mapped = FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "jelajah_posts/${post.id}")
                    _feedCommentError.value = mapped.message ?: "Gagal mengirim komentar"
                } finally {
                    _isSendingFeedComment.value = false
                }
            }
            return
        }

        val targetRoomJid = post.roomJid?.trim()?.takeIf { it.isNotBlank() }
        if (targetRoomJid != null) {
            scope.launch(Dispatchers.IO) {
                _isSendingFeedComment.value = true
                _feedCommentError.value = null
                try {
                    val acct = resolveAccountForRoom(targetRoomJid, accountJid)
                    val session = resolveSession(acct, targetRoomJid)
                    if (targetRoomJid.equals(JELAJAH_MUC_JID, ignoreCase = true) && !session.smackMucManager.isRoomJoined(targetRoomJid)) {
                        ensureJelajahMucJoinedAndAutoJoin(forceMamRefresh = false, accountJid = acct)
                    }
                    if (!session.smackMucManager.isRoomJoined(targetRoomJid)) {
                        _feedCommentError.value = _exploreFeedStatus.value ?: "Gagal mengirim komentar ke Jelajah. Pastikan koneksi terhubung."
                        return@launch
                    }

                    val roomCfg = if (acct.isNotBlank()) {
                        database.roomConfigDao().getRoomConfigSyncForAccount(acct, targetRoomJid)
                    } else {
                        database.roomConfigDao().getRoomConfigSync(targetRoomJid)
                    }
                    val roomEntity = if (acct.isNotBlank()) {
                        database.roomDao().getRoomByJidForAccount(acct, targetRoomJid)
                    } else {
                        database.roomDao().getRoomByJid(targetRoomJid)
                    }
                    val acctModel = session.accountModel.takeIf { it.jid.isNotBlank() } ?: currentAccount.value
                    val myNick = roomCfg?.nickname?.takeIf { it.isNotBlank() }
                        ?: roomEntity?.myNickname?.takeIf { it.isNotBlank() }
                        ?: acctModel.nickname.ifBlank {
                            acctModel.username.ifBlank {
                                acctModel.jid.substringBefore("@").ifBlank { "InChatUser" }
                            }
                        }

                    val exactReplyId = replyTargetMessageId?.trim()?.takeIf { it.isNotBlank() }
                        ?: parentCommentId?.trim()?.takeIf { it.isNotBlank() }
                        ?: post.id
                    val targetComment = if (exactReplyId != post.id) {
                        post.comments.find { it.id == exactReplyId }
                    } else null
                    val isReplyingToComment = targetComment != null ||
                        (!replyTargetMessageId.isNullOrBlank() && replyTargetMessageId != post.id)
                    val targetMentionNick = if (isReplyingToComment) {
                        replyToTargetNick?.trim()?.takeIf { it.isNotBlank() }
                            ?: targetComment?.senderNickname?.trim()?.takeIf { it.isNotBlank() }
                            ?: replyToAuthorName?.trim()?.takeIf { it.isNotBlank() }
                            ?: targetComment?.authorName?.trim()?.takeIf { it.isNotBlank() }
                    } else null
                    val targetSenderName = targetMentionNick
                        ?: replyToAuthorName?.trim()?.takeIf { it.isNotBlank() }
                        ?: targetComment?.authorName
                        ?: post.senderNickname?.trim()?.takeIf { it.isNotBlank() }
                        ?: post.authorName
                    val targetSnippet = if (targetComment != null) {
                        targetComment.text.ifBlank { targetComment.fileName ?: "Lampiran" }
                    } else {
                        post.text.ifBlank { post.fileName ?: "Lampiran" }
                    }
                    val targetOccupantOrJid = replyTargetJid?.trim()?.takeIf { it.isNotBlank() }
                        ?: targetComment?.authorJid?.trim()?.takeIf { it.isNotBlank() }
                        ?: post.authorJid.trim().takeIf { it.isNotBlank() }

                    val outcome = if (mediaUri != null) {
                        val meta = smackFileUploadManager.resolveUriMetadata(mediaUri)
                        sendFile(
                            roomJid = targetRoomJid,
                            uri = mediaUri,
                            fileName = meta.fileName,
                            fileSize = meta.fileSize,
                            mimeType = meta.mimeType,
                            myNickname = myNick,
                            description = cleanText,
                            replyToMessageId = exactReplyId,
                            replyToSender = targetSenderName,
                            replyToText = targetSnippet,
                            replyToTargetJid = targetOccupantOrJid,
                            accountJid = acct
                        )
                    } else {
                        sendMessage(
                            roomJid = targetRoomJid,
                            text = cleanText,
                            myNickname = myNick,
                            replyToMessageId = exactReplyId,
                            replyToSender = targetSenderName,
                            replyToText = targetSnippet,
                            replyToTargetJid = targetOccupantOrJid,
                            accountJid = acct
                        )
                    }

                    if (outcome is SendMessageOutcome.Failed) {
                        _feedCommentError.value = outcome.reason
                    }
                } catch (e: Exception) {
                    _feedCommentError.value = e.message ?: "Gagal mengirim komentar."
                } finally {
                    _isSendingFeedComment.value = false
                }
            }
            return
        }

        scope.launch(Dispatchers.IO) {
            _isSendingFeedComment.value = true
            _feedCommentError.value = null
            try {
                val session = resolveSession(accountJid)
                val account = session.accountModel.takeIf { it.jid.isNotBlank() } ?: currentAccount.value
                val myJid = session.accountJid.ifBlank {
                    account.jid.ifBlank { "${account.username}@${account.domain}" }
                        .trim().substringBefore("/").lowercase()
                }
                val myNick = account.nickname.ifBlank {
                    account.username.ifBlank { myJid.substringBefore("@") }
                }

                val conn = session.smackConnectionManager.getRawConnection()
                var remoteUrl: String? = null
                var uploadedFileName: String? = null
                var uploadedMime: String? = null
                var commentMediaType = com.ndregil.inchat.ui.model.FeedMediaType.TEXT

                if (mediaUri != null) {
                    if (conn == null || !session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
                        _feedCommentError.value = "Harus terhubung ke server XMPP untuk mengirim lampiran komentar."
                        return@launch
                    }
                    val meta = smackFileUploadManager.resolveUriMetadata(mediaUri)
                    val uploadRes = smackFileUploadManager.uploadFileDetailed(
                        connection = conn,
                        uri = mediaUri,
                        fileName = meta.fileName,
                        fileSize = meta.fileSize,
                        mimeType = meta.mimeType
                    )
                    val uploaded = uploadRes.getOrElse { ex ->
                        _feedCommentError.value = ex.message ?: "Gagal mengunggah lampiran komentar ke server XMPP."
                        return@launch
                    }
                    remoteUrl = uploaded.url
                    uploadedFileName = uploaded.fileName
                    uploadedMime = uploaded.mimeType
                    commentMediaType = when {
                        com.ndregil.inchat.util.MediaUrlUtils.isKnownVideoUrl(uploaded.url, uploaded.mimeType) ->
                            com.ndregil.inchat.ui.model.FeedMediaType.VIDEO
                        com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(uploaded.url, uploaded.mimeType) ->
                            com.ndregil.inchat.ui.model.FeedMediaType.IMAGE
                        else -> com.ndregil.inchat.ui.model.FeedMediaType.FILE
                    }
                }

                val now = System.currentTimeMillis()
                val commentId = "comment-${java.util.UUID.randomUUID()}"
                val cleanParentId = parentCommentId?.trim()?.takeIf { it.isNotBlank() }
                val cleanReplyToName = replyToAuthorName?.trim()?.takeIf { it.isNotBlank() }
                val comment = com.ndregil.inchat.ui.model.FeedComment(
                    id = commentId,
                    authorJid = myJid,
                    authorName = myNick,
                    text = cleanText,
                    timestamp = now,
                    mediaUrl = remoteUrl,
                    mediaType = commentMediaType,
                    fileName = uploadedFileName,
                    fileMimeType = uploadedMime,
                    parentCommentId = cleanParentId,
                    replyToAuthorName = cleanReplyToName
                )

                val currentMap = _feedInteractions.value.toMutableMap()
                val existing = currentMap[post.id] ?: com.ndregil.inchat.data.network.FeedEngagement()
                currentMap[post.id] = existing.copy(comments = existing.comments + comment)
                _feedInteractions.value = currentMap
                pubSubFeedManager.saveInteractions(myJid, currentMap)

                if (conn != null && session.smackConnectionManager.isConnected()) {
                    val recipients = listOfNotNull(
                        post.authorJid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() && it.contains("@") },
                        replyTargetJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() && it.contains("@") }
                    ).distinct().filterNot { it.equals(myJid, ignoreCase = true) }

                    if (recipients.isNotEmpty()) {
                        val payload = org.json.JSONObject().apply {
                            put("postId", post.id)
                            put("commentId", commentId)
                            put("authorName", myNick)
                            put("text", cleanText)
                            put("timestamp", now)
                            if (!remoteUrl.isNullOrBlank()) put("mediaUrl", remoteUrl)
                            put("mediaType", commentMediaType.name)
                            if (!uploadedFileName.isNullOrBlank()) put("fileName", uploadedFileName)
                            if (!uploadedMime.isNullOrBlank()) put("fileMimeType", uploadedMime)
                            if (!cleanParentId.isNullOrBlank()) put("parentCommentId", cleanParentId)
                            if (!cleanReplyToName.isNullOrBlank()) put("replyToAuthorName", cleanReplyToName)
                        }.toString()

                        recipients.forEach { recipientBare ->
                            try {
                                val msg = org.jivesoftware.smack.packet.Message(
                                    org.jxmpp.jid.impl.JidCreate.from(recipientBare),
                                    org.jivesoftware.smack.packet.Message.Type.chat
                                ).apply {
                                    subject = "INCHAT_FEED_COMMENT"
                                    body = "[FEED_COMMENT]$payload"
                                    attachInternalControlHints(this)
                                }
                                conn.sendStanza(msg)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            } finally {
                _isSendingFeedComment.value = false
            }
        }
    }

    fun toggleLikeFeedComment(
        post: com.ndregil.inchat.ui.model.FeedPost,
        comment: com.ndregil.inchat.ui.model.FeedComment,
        accountJid: String? = null
    ) {
        scope.launch(Dispatchers.IO) {
            val session = resolveSession(accountJid, post.roomJid)
            val myJid = session.accountJid.ifBlank { currentAccount.value.jid.trim().substringBefore("/").lowercase() }
            val isFirestorePost = post.source == FeedSource.PUBSUB || _firestoreJelajahPosts.value.any { it.id == post.id }
            if (isFirestorePost) {
                if (myJid.isBlank()) return@launch
                val activeBan = _jelajahBannedUsers.value.find { it.jid.equals(myJid, ignoreCase = true) }
                    ?: _currentUserJelajahBan.value?.takeIf { it.jid.isBlank() || it.jid.equals(myJid, ignoreCase = true) }
                if (activeBan != null && !_googleAdminState.value.isAdmin) return@launch
                val db = getFirestoreOrNull() ?: return@launch
                try {
                    val docRef = db.collection("jelajah_posts").document(post.id)
                    db.runTransaction { transaction ->
                        val snapshot = transaction.get(docRef)
                        val comments = (snapshot.get("comments") as? List<*>)
                            ?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                        val updatedComments = comments.map { cMap ->
                            if (cMap["id"] == comment.id) {
                                val currentLikes = (cMap["likes"] as? List<*>)
                                    ?.filterIsInstance<String>() ?: emptyList()
                                val newLikes = if (currentLikes.contains(myJid)) currentLikes - myJid else currentLikes + myJid
                                val mutableCMap = cMap.toMutableMap()
                                mutableCMap["likes"] = newLikes
                                mutableCMap
                            } else {
                                cMap
                            }
                        }
                        transaction.update(docRef, "comments", updatedComments)
                    }.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "jelajah_posts/${post.id}")
                }
                return@launch
            }

            val currentMap = _feedInteractions.value.toMutableMap()
            val existing = currentMap[post.id] ?: com.ndregil.inchat.data.network.FeedEngagement()
            val targetComment = existing.comments.find { it.id == comment.id } ?: comment
            val newLiked = !targetComment.isLiked
            val newCount = if (newLiked) targetComment.likesCount + 1 else (targetComment.likesCount - 1).coerceAtLeast(0)
            val updatedComments = existing.comments.map { c ->
                if (c.id == comment.id) c.copy(isLiked = newLiked, likesCount = newCount) else c
            }
            currentMap[post.id] = existing.copy(comments = updatedComments)
            _feedInteractions.value = currentMap
            pubSubFeedManager.saveInteractions(myJid, currentMap)

            val conn = session.smackConnectionManager.getRawConnection()
            if (conn != null && session.smackConnectionManager.isConnected()) {
                val recipients = listOf(
                    comment.authorJid.trim().substringBefore("/").lowercase(),
                    post.authorJid.trim().substringBefore("/").lowercase()
                ).distinct().filter {
                    it.isNotBlank() &&
                        it.contains("@") &&
                        !it.equals(myJid, ignoreCase = true) &&
                        !it.equals(JELAJAH_MUC_JID, ignoreCase = true) &&
                        !isMucJid(it, myJid)
                }

                if (recipients.isNotEmpty()) {
                    val payload = org.json.JSONObject().apply {
                        put("postId", post.id)
                        put("commentId", comment.id)
                        put("liked", newLiked)
                        put("timestamp", System.currentTimeMillis())
                    }.toString()
                    recipients.forEach { recipientBare ->
                        try {
                            val msg = org.jivesoftware.smack.packet.Message(
                                org.jxmpp.jid.impl.JidCreate.from(recipientBare),
                                org.jivesoftware.smack.packet.Message.Type.chat
                            ).apply {
                                subject = "INCHAT_FEED_COMMENT_LIKE"
                                body = "[FEED_COMMENT_LIKE]$payload"
                                attachInternalControlHints(this)
                            }
                            conn.sendStanza(msg)
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }

    fun incrementShareFeedPost(postId: String) {
        scope.launch(Dispatchers.IO) {
            val myJid = currentAccount.value.jid.trim().substringBefore("/").lowercase()
            val currentMap = _feedInteractions.value.toMutableMap()
            val existing = currentMap[postId] ?: com.ndregil.inchat.data.network.FeedEngagement()
            currentMap[postId] = existing.copy(sharesCount = existing.sharesCount + 1)
            _feedInteractions.value = currentMap
            pubSubFeedManager.saveInteractions(myJid, currentMap)
        }
    }

    suspend fun deleteJelajahPost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            db.collection("jelajah_posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "jelajah_posts/$postId"))
        }
    }

    suspend fun deleteJelajahComment(postId: String, commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            val docRef = db.collection("jelajah_posts").document(postId)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                val comments = (snapshot.get("comments") as? List<*>)
                    ?.mapNotNull { it as? Map<*, *> } ?: emptyList()
                val updated = comments.filterNot { (it["id"] as? String) == commentId }
                transaction.update(docRef, "comments", updated)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "jelajah_posts/$postId"))
        }
    }

    suspend fun banJelajahUser(targetJid: String, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        val banId = normalizeBanJid(targetJid)
        if (banId.length < 3 || !banId.matches(VALID_JID_DOC_REGEX)) {
            return@withContext Result.failure(Exception("JID pengguna tidak valid untuk diblokir."))
        }
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return@withContext Result.failure(Exception("Silakan masuk dengan akun Google Admin terlebih dahulu."))
        if (!_googleAdminState.value.isAdmin) {
            return@withContext Result.failure(Exception("Hanya Admin Jelajah terverifikasi yang dapat memblokir pengguna."))
        }
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            val data = hashMapOf<String, Any?>(
                "jid" to banId,
                "reason" to reason.trim().ifBlank { "Melanggar aturan komunitas Jelajah" }.take(500),
                "bannedByUid" to currentUser.uid,
                "bannedByEmail" to currentUser.email,
                "bannedAt" to FieldValue.serverTimestamp()
            )
            db.collection("jelajah_banned").document(banId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "jelajah_banned/$banId"))
        }
    }

    suspend fun unbanJelajahUser(targetJid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val banId = normalizeBanJid(targetJid)
        if (banId.length < 3 || !banId.matches(VALID_JID_DOC_REGEX)) {
            return@withContext Result.failure(Exception("JID pengguna tidak valid."))
        }
        if (!_googleAdminState.value.isAdmin) {
            return@withContext Result.failure(Exception("Hanya Admin Jelajah terverifikasi yang dapat membuka blokir."))
        }
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            db.collection("jelajah_banned").document(banId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "jelajah_banned/$banId"))
        }
    }

    suspend fun reportJelajahContent(
        post: com.ndregil.inchat.ui.model.FeedPost,
        reason: String,
        comment: com.ndregil.inchat.ui.model.FeedComment? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val myJid = normalizeBanJid(currentAccount.value.jid)
        if (myJid.isBlank()) {
            return@withContext Result.failure(Exception("Hubungkan akun XMPP terlebih dahulu untuk mengirim laporan."))
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            return@withContext Result.failure(Exception("Alasan laporan minimal 3 karakter."))
        }
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        val reportId = java.util.UUID.randomUUID().toString()
        try {
            val targetAuthorJid = normalizeBanJid(comment?.authorJid ?: post.authorJid).ifBlank { "unknown" }
            val targetAuthorName = (comment?.authorName ?: post.authorName).ifBlank { "Pengguna" }.take(128)
            val snippet = (comment?.text ?: post.text).ifBlank {
                comment?.fileName ?: post.fileName ?: "[Media]"
            }.take(500)
            val reportMap = hashMapOf<String, Any>(
                "postId" to post.id,
                "postAuthorJid" to targetAuthorJid,
                "postAuthorName" to targetAuthorName,
                "postSnippet" to snippet,
                "reporterJid" to myJid,
                "reason" to cleanReason.take(500),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (comment != null && comment.id.isNotBlank()) {
                reportMap["commentId"] = comment.id.take(128)
            }
            db.collection("jelajah_reports").document(reportId).set(reportMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "jelajah_reports/$reportId"))
        }
    }

    suspend fun updateJelajahReportStatus(reportId: String, newStatus: String): Result<Unit> = withContext(Dispatchers.IO) {
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (currentUser == null || !_googleAdminState.value.isAdmin) {
            return@withContext Result.failure(Exception("Hanya Admin Jelajah terverifikasi yang dapat memperbarui laporan."))
        }
        val statusUpper = newStatus.trim().uppercase()
        if (statusUpper !in setOf("OPEN", "RESOLVED", "DISMISSED")) {
            return@withContext Result.failure(Exception("Status laporan tidak valid."))
        }
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            db.collection("jelajah_reports").document(reportId)
                .update(
                    mapOf(
                        "status" to statusUpper,
                        "resolvedByUid" to currentUser.uid
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, "jelajah_reports/$reportId"))
        }
    }

    suspend fun deleteJelajahReport(reportId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!_googleAdminState.value.isAdmin) {
            return@withContext Result.failure(Exception("Hanya Admin Jelajah terverifikasi yang dapat menghapus laporan."))
        }
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            db.collection("jelajah_reports").document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "jelajah_reports/$reportId"))
        }
    }

    suspend fun addJelajahAdmin(rawEmail: String, rawDisplayName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (currentUser == null ||
            !currentUser.isEmailVerified ||
            !currentUser.email.equals(JELAJAH_OWNER_ADMIN_EMAIL, ignoreCase = true) ||
            !_googleAdminState.value.isOwner
        ) {
            return@withContext Result.failure(Exception("Hanya akun Owner terverifikasi yang dapat menambah admin."))
        }

        val cleanEmail = rawEmail.trim().lowercase()
        if (cleanEmail.length < 5 || cleanEmail.length > 256 ||
            !cleanEmail.matches(VALID_EMAIL_REGEX) ||
            !cleanEmail.matches(VALID_JID_DOC_REGEX)
        ) {
            return@withContext Result.failure(Exception("Masukkan alamat email Google yang valid."))
        }
        if (cleanEmail == JELAJAH_OWNER_ADMIN_EMAIL.lowercase()) {
            return@withContext Result.failure(Exception("Email Owner sudah memiliki akses penuh secara permanen."))
        }
        val cleanDisplayName = rawDisplayName.trim()
            .ifBlank { cleanEmail.substringBefore("@").ifBlank { "Admin" } }
            .take(128)
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))

        try {
            val data = hashMapOf<String, Any>(
                "email" to cleanEmail,
                "displayName" to cleanDisplayName,
                "addedByUid" to currentUser.uid,
                "addedAt" to FieldValue.serverTimestamp()
            )
            db.collection("jelajah_admins").document(cleanEmail).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "jelajah_admins/$cleanEmail"))
        }
    }

    suspend fun removeJelajahAdmin(adminDocId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        val isVerifiedOwner = currentUser != null &&
            currentUser.isEmailVerified &&
            currentUser.email.equals(JELAJAH_OWNER_ADMIN_EMAIL, ignoreCase = true) &&
            _googleAdminState.value.isOwner
        if (!isVerifiedOwner) {
            return@withContext Result.failure(Exception("Hanya akun Owner terverifikasi yang dapat menghapus admin."))
        }

        val cleanDocId = adminDocId.trim()
        if (cleanDocId.length < 3 || cleanDocId.length > 256 || !cleanDocId.matches(VALID_JID_DOC_REGEX)) {
            return@withContext Result.failure(Exception("ID admin tidak valid."))
        }
        if (cleanDocId.equals(JELAJAH_OWNER_ADMIN_EMAIL, ignoreCase = true)) {
            return@withContext Result.failure(Exception("Akun Owner tidak dapat dihapus."))
        }
        val db = getFirestoreOrNull()
            ?: return@withContext Result.failure(IllegalStateException("Layanan cloud Jelajah tidak tersedia."))
        try {
            db.collection("jelajah_admins").document(cleanDocId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "jelajah_admins/$cleanDocId"))
        }
    }

    fun toggleFollowFeedAuthor(authorJid: String, accountJid: String? = null) {
        val cleanTarget = authorJid.trim().substringBefore("/").lowercase()
        val session = resolveSession(accountJid)
        val myJid = session.accountJid.ifBlank { currentAccount.value.jid.trim().substringBefore("/").lowercase() }
        if (cleanTarget.isBlank() ||
            cleanTarget.equals(JELAJAH_MUC_JID, ignoreCase = true) ||
            isMucJid(cleanTarget, myJid)
        ) return
        scope.launch(Dispatchers.IO) {
            val current = _followedFeedJids.value.toMutableSet()
            val nowFollowing = if (current.contains(cleanTarget)) {
                current.remove(cleanTarget)
                false
            } else {
                current.add(cleanTarget)
                true
            }
            _followedFeedJids.value = current
            pubSubFeedManager.saveFollowedJids(myJid, current)

            if (nowFollowing) {
                val conn = session.smackConnectionManager.getRawConnection()
                if (conn != null && session.smackConnectionManager.isConnected() && session.smackConnectionManager.isAuthenticated()) {
                    val pepPosts = pubSubFeedManager.fetchContactsAndMyPepPosts(conn, myJid, listOf(cleanTarget))
                    if (pepPosts.isNotEmpty()) {
                        _pepFeedPosts.value = (_pepFeedPosts.value + pepPosts)
                            .distinctBy { it.id }
                            .sortedByDescending { it.timestamp }
                    }
                }
            }
        }
    }

    // --- XEP-0055 Jabber User Search (Temukan Tab) ---

    suspend fun discoverXep0055Services(accountJid: String? = null) = withContext(Dispatchers.IO) {
        val session = resolveSession(accountJid)
        val conn = session.smackConnectionManager.getRawConnection()
        if (conn == null || !session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
            _xep0055State.value = _xep0055State.value.copy(
                isDiscoveringServices = false,
                hasCompletedDiscovery = false,
                errorMessage = "Hubungkan akun XMPP Anda terlebih dahulu untuk menggunakan fitur pencarian."
            )
            return@withContext
        }
        val domain = conn.xmppServiceDomain?.toString()?.trim()?.lowercase().orEmpty()
        _xep0055State.value = _xep0055State.value.copy(
            currentServerDomain = domain,
            isDiscoveringServices = true,
            errorMessage = null
        )
        try {
            val services = xep0055SearchManager.discoverSearchServices(conn)
            val currentActive = _xep0055State.value.activeService
            val nextActive = when {
                currentActive.isNotBlank() && services.any { it.equals(currentActive, ignoreCase = true) } -> currentActive
                services.isNotEmpty() -> services.first()
                else -> ""
            }
            _xep0055State.value = _xep0055State.value.copy(
                discoveredServices = services,
                activeService = nextActive,
                currentServerDomain = domain,
                results = if (services.isEmpty()) emptyList() else _xep0055State.value.results,
                hasSearched = if (services.isEmpty()) false else _xep0055State.value.hasSearched,
                hasCompletedDiscovery = true,
                isDiscoveringServices = false,
                errorMessage = null
            )
        } catch (e: Exception) {
            _xep0055State.value = _xep0055State.value.copy(
                discoveredServices = emptyList(),
                activeService = "",
                isDiscoveringServices = false,
                hasCompletedDiscovery = true,
                currentServerDomain = domain,
                errorMessage = e.localizedMessage ?: "Gagal mendeteksi layanan jabber:iq:search."
            )
        }
    }

    suspend fun searchUsersXep0055(
        query: String,
        serviceDomain: String? = null,
        accountJid: String? = null
    ) = withContext(Dispatchers.IO) {
        val trimmedQuery = query.trim()
        val session = resolveSession(accountJid)
        val conn = session.smackConnectionManager.getRawConnection()
        if (conn == null || !session.smackConnectionManager.isConnected() || !session.smackConnectionManager.isAuthenticated()) {
            _xep0055State.value = _xep0055State.value.copy(
                isSearching = false,
                errorMessage = "Belum terhubung ke server XMPP."
            )
            return@withContext
        }
        val domain = conn.xmppServiceDomain?.toString()?.trim()?.lowercase().orEmpty()
        val effectiveService = serviceDomain?.trim()?.takeIf { it.isNotBlank() }
            ?: _xep0055State.value.activeService.takeIf { it.isNotBlank() }

        _xep0055State.value = _xep0055State.value.copy(
            isSearching = true,
            errorMessage = null,
            lastQuery = trimmedQuery,
            currentServerDomain = domain,
            activeService = effectiveService ?: _xep0055State.value.activeService
        )

        val result = xep0055SearchManager.searchUsers(
            conn = conn,
            rawQuery = trimmedQuery,
            preferredService = effectiveService
        )

        result.onSuccess { (usedService, detectedFormat, users) ->
            val myBareJid = session.accountJid.ifBlank { currentAccount.value.jid.trim().substringBefore("/").lowercase() }
            val filtered = users.filterNot { myBareJid.isNotBlank() && it.jid.equals(myBareJid, ignoreCase = true) }
            val updatedServices = (_xep0055State.value.discoveredServices + usedService)
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .distinct()
            _xep0055State.value = _xep0055State.value.copy(
                discoveredServices = updatedServices,
                activeService = usedService,
                currentServerDomain = domain,
                detectedFormFormat = detectedFormat,
                results = filtered,
                isSearching = false,
                hasSearched = true,
                errorMessage = null
            )
        }.onFailure { err ->
            _xep0055State.value = _xep0055State.value.copy(
                isSearching = false,
                hasSearched = true,
                currentServerDomain = domain,
                results = emptyList(),
                errorMessage = err.localizedMessage ?: "Pencarian jabber:iq:search gagal."
            )
        }
    }

    fun selectXep0055Service(serviceDomain: String) {
        val clean = serviceDomain.trim().removePrefix("xmpp:").substringBefore("/").lowercase()
        if (clean.isNotBlank()) {
            _xep0055State.value = _xep0055State.value.copy(
                activeService = clean,
                errorMessage = null
            )
        }
    }

    fun clearXep0055Error() {
        _xep0055State.value = _xep0055State.value.copy(errorMessage = null)
    }

    suspend fun rejectSubscriptionRequest(jid: String, accountJid: String? = null): Result<Unit> {
        val session = resolveExplicitSessionOrNull(accountJid, jid)
            ?: return Result.failure(IllegalStateException(getAppStrings(currentAppLanguage).repoAccountNotConnectedError))
        val res = session.smackRosterManager.rejectSubscriptionRequest(jid)
        refreshAggregateRosters()
        refreshAggregatePendingSubscriptions()
        return res
    }

    fun getContactPresence(jid: String, accountJid: String? = null): UserPresence {
        return resolveExplicitSessionOrNull(accountJid, jid)?.smackRosterManager?.getContactPresence(jid)
            ?: UserPresence.OFFLINE
    }

    fun refreshRoomOccupants(roomJid: String, accountJid: String? = null) {
        val session = resolveSession(accountJid, roomJid)
        session.smackMucManager.refreshOccupants(roomJid)
        val liveCount = session.smackMucManager.getRoomOccupantsCount(roomJid)
        if (liveCount > 0) {
            val acct = session.accountJid
            scope.launch(Dispatchers.IO) {
                if (acct.isNotBlank()) {
                    database.roomDao().updateOccupantCountForAccount(acct, roomJid, liveCount)
                } else {
                    database.roomDao().updateOccupantCount(roomJid, liveCount)
                }
            }
        }
    }

    suspend fun refreshAllRoomOccupantCounts(accountJid: String? = null) = withContext(Dispatchers.IO) {
        try {
            val cleanAcct = normalizeBareJid(accountJid)
            val rooms = if (cleanAcct.isNotBlank()) {
                database.roomDao().getAllRoomsListForAccount(cleanAcct)
            } else {
                database.roomDao().getAllRoomsList()
            }.filter { it.isGroupChat }
            for (room in rooms) {
                val acct = normalizeBareJid(room.accountJid)
                val session = if (acct.isNotBlank()) sessions[acct] else resolveSession(null, room.jid)
                if (session == null) continue
                val liveCount = session.smackMucManager.getRoomOccupantsCount(room.jid)
                if (liveCount > 0) {
                    if (acct.isNotBlank()) {
                        database.roomDao().updateOccupantCountForAccount(acct, room.jid, liveCount)
                    } else {
                        database.roomDao().updateOccupantCount(room.jid, liveCount)
                    }
                } else if (session.smackConnectionManager.isConnected()) {
                    val queried = session.smackMucManager.queryRoomOccupantsCount(room.jid)
                    if (queried > 0) {
                        if (acct.isNotBlank()) {
                            database.roomDao().updateOccupantCountForAccount(acct, room.jid, queried)
                        } else {
                            database.roomDao().updateOccupantCount(room.jid, queried)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("XmppRepository", "Error refreshing room occupant counts: ${e.message}")
        }
    }

    suspend fun updateUserPresence(presence: UserPresence, statusMessage: String, accountJid: String? = null) {
        val cleanTarget = normalizeBareJid(accountJid)
        val targets = if (cleanTarget.isNotBlank()) {
            listOfNotNull(sessions[cleanTarget])
        } else {
            sessions.values.toList().ifEmpty { listOf(focusedSession()) }
        }
        val persistedJids = if (cleanTarget.isNotBlank()) {
            listOf(cleanTarget)
        } else {
            targets.map { normalizeBareJid(it.accountJid) }.filter { it.isNotBlank() }
        }
        persistedJids.forEach { jid ->
            try {
                val existing = database.accountDao().getAccountByJidSync(jid)
                if (existing != null && existing.statusMessage != statusMessage) {
                    database.accountDao().saveAccount(existing.copy(statusMessage = statusMessage))
                }
            } catch (e: Exception) {
                Log.w("XmppRepository", "[$jid] Failed persisting status message: ${e.message}")
            }
        }
        targets.forEach { session ->
            session.userPresence.value = presence
            session.userStatusMessage.value = statusMessage
            session.accountModel = session.accountModel.copy(statusMessage = statusMessage)
            try {
                session.smackConnectionManager.updatePresence(presence, statusMessage)
            } catch (_: Exception) {
            }
            try {
                session.smackMucManager.updatePresenceInRooms(presence, statusMessage)
            } catch (_: Exception) {
            }
        }
        val focusedJid = focusedSessionOrNull()?.accountJid
        if (cleanTarget.isBlank() || focusedJid == null || cleanTarget.equals(focusedJid, ignoreCase = true)) {
            _userPresence.value = presence
            _userStatusMessage.value = statusMessage
            if (_currentAccount.value.jid.isNotBlank() &&
                (cleanTarget.isBlank() || normalizeBareJid(_currentAccount.value.jid).equals(cleanTarget, ignoreCase = true))
            ) {
                _currentAccount.value = _currentAccount.value.copy(statusMessage = statusMessage)
            }
        }
        lastUserActivityMs = System.currentTimeMillis()
        if (cleanTarget.isNotBlank()) {
            autoStatusApplied.remove(cleanTarget)
            autoStatusRestorePresence.remove(cleanTarget)
            autoStatusRestoreMessage.remove(cleanTarget)
        } else {
            autoStatusApplied.clear()
            autoStatusRestorePresence.clear()
            autoStatusRestoreMessage.clear()
        }
        refreshAggregateConnectionStates()
    }

    private fun autoStatusPrefs() =
        context.getSharedPreferences("inchat_auto_status_prefs", android.content.Context.MODE_PRIVATE)

    private fun loadAutoStatusConfigs() {
        try {
            val all = autoStatusPrefs().all
            val loaded = mutableMapOf<String, com.ndregil.inchat.data.model.AutoStatusConfig>()
            for ((key, raw) in all) {
                val cleanKey = normalizeBareJid(key)
                if (cleanKey.isBlank()) continue
                val parts = (raw as? String)?.split("|") ?: continue
                if (parts.size != 4) continue
                val parsed = com.ndregil.inchat.data.model.AutoStatusConfig(
                    enabled = parts[0] == "1" || parts[0].equals("true", ignoreCase = true),
                    awayMinutes = parts[1].toIntOrNull() ?: 5,
                    xaMinutes = parts[2].toIntOrNull() ?: 15,
                    dndMinutes = parts[3].toIntOrNull() ?: 30
                ).normalized()
                loaded[cleanKey] = parsed
            }
            _autoStatusConfigs.value = loaded
        } catch (e: Exception) {
            Log.w("XmppRepository", "Failed loading auto-status configs: ${e.message}")
        }
    }

    fun getAutoStatusConfig(accountJid: String): com.ndregil.inchat.data.model.AutoStatusConfig {
        val clean = normalizeBareJid(accountJid)
        return _autoStatusConfigs.value[clean] ?: com.ndregil.inchat.data.model.AutoStatusConfig()
    }

    fun setAutoStatusConfig(accountJid: String, config: com.ndregil.inchat.data.model.AutoStatusConfig) {
        val clean = normalizeBareJid(accountJid)
        if (clean.isBlank()) return
        val normalized = config.normalized()
        try {
            autoStatusPrefs().edit()
                .putString(
                    clean,
                    "${if (normalized.enabled) "1" else "0"}|${normalized.awayMinutes}|${normalized.xaMinutes}|${normalized.dndMinutes}"
                )
                .apply()
        } catch (e: Exception) {
            Log.w("XmppRepository", "[$clean] Failed saving auto-status config: ${e.message}")
        }
        _autoStatusConfigs.value = _autoStatusConfigs.value.toMutableMap().apply {
            put(clean, normalized)
        }
        if (!normalized.enabled && autoStatusApplied.containsKey(clean)) {
            scope.launch(Dispatchers.IO) {
                restoreAutoStatusForJid(clean)
            }
        }
    }

    fun notifyUserActivity() {
        lastUserActivityMs = System.currentTimeMillis()
        if (autoStatusApplied.isEmpty()) return
        val activeIdleJids = autoStatusApplied.keys.toList()
        scope.launch(Dispatchers.IO) {
            activeIdleJids.forEach { jid ->
                restoreAutoStatusForJid(jid)
            }
        }
    }

    private suspend fun restoreAutoStatusForJid(cleanJid: String) {
        val applied = autoStatusApplied.remove(cleanJid) ?: return
        val restoreTo = autoStatusRestorePresence.remove(cleanJid) ?: UserPresence.ONLINE
        val restoreMsg = autoStatusRestoreMessage.remove(cleanJid)
        val session = sessions[cleanJid] ?: return
        if (session.smackConnectionManager.connectionStatus.value != ConnectionStatus.CONNECTED) return
        if (session.userPresence.value != applied) return
        applyLiveAutoPresence(session, restoreTo, restoreMsg ?: session.userStatusMessage.value)
    }

    private fun formatAutoStatusMessage(presence: UserPresence, sinceMs: Long): String {
        val label = when (presence) {
            UserPresence.AWAY -> "Away"
            UserPresence.XA -> "XA"
            UserPresence.DND -> "DND"
            else -> presence.name
        }
        val timeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(sinceMs))
        return "Autostatus $label since: $timeStr"
    }

    private suspend fun applyLiveAutoPresence(
        session: XmppAccountSession,
        presence: UserPresence,
        statusMessageOverride: String? = null
    ) {
        val statusMsg = statusMessageOverride ?: session.userStatusMessage.value
        session.userPresence.value = presence
        session.userStatusMessage.value = statusMsg
        try {
            session.smackConnectionManager.updatePresence(presence, statusMsg)
        } catch (_: Exception) {
        }
        try {
            session.smackMucManager.updatePresenceInRooms(presence, statusMsg)
        } catch (_: Exception) {
        }
        val focusedJid = focusedSessionOrNull()?.accountJid
        if (focusedJid != null && normalizeBareJid(session.accountJid).equals(focusedJid, ignoreCase = true)) {
            _userPresence.value = presence
            _userStatusMessage.value = statusMsg
        }
        refreshAggregateConnectionStates()
    }

    private fun startAutoStatusMonitor() {
        scope.launch(Dispatchers.IO) {
            while (true) {
                kotlinx.coroutines.delay(15_000L)
                val configs = _autoStatusConfigs.value
                if (configs.isEmpty()) continue
                val activitySnapshotMs = lastUserActivityMs
                val idleMinutes = (System.currentTimeMillis() - activitySnapshotMs).coerceAtLeast(0L) / 60_000L
                for ((cleanJid, config) in configs) {
                    if (!config.enabled) continue
                    val session = sessions[cleanJid] ?: continue
                    if (session.smackConnectionManager.connectionStatus.value != ConnectionStatus.CONNECTED) continue
                    val current = session.userPresence.value
                    val alreadyApplied = autoStatusApplied[cleanJid]
                    if (alreadyApplied == null && current != UserPresence.ONLINE && current != UserPresence.CHAT) {
                        continue
                    }
                    val target = when {
                        idleMinutes >= config.dndMinutes -> UserPresence.DND
                        idleMinutes >= config.xaMinutes -> UserPresence.XA
                        idleMinutes >= config.awayMinutes -> UserPresence.AWAY
                        else -> null
                    }
                    if (target != null && target != current) {
                        if (alreadyApplied == null) {
                            autoStatusRestorePresence[cleanJid] = current
                            autoStatusRestoreMessage[cleanJid] = session.userStatusMessage.value
                        }
                        autoStatusApplied[cleanJid] = target
                        applyLiveAutoPresence(
                            session,
                            target,
                            formatAutoStatusMessage(target, activitySnapshotMs)
                        )
                    }
                }
            }
        }
    }

    fun sendRawStanza(xml: String, accountJid: String? = null) {
        resolveSession(accountJid).smackConnectionManager.sendRawStanza(xml)
    }

    suspend fun grantNone(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.grantNone(roomJid, jid)
    suspend fun grantModerator(roomJid: String, nickname: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.grantModerator(roomJid, nickname)
    suspend fun revokeModerator(roomJid: String, nickname: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.revokeModerator(roomJid, nickname)
    suspend fun grantMembership(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.grantMembership(roomJid, jid)
    suspend fun revokeMembership(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.revokeMembership(roomJid, jid)
    suspend fun grantAdmin(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.grantAdmin(roomJid, jid)
    suspend fun revokeAdmin(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.revokeAdmin(roomJid, jid)
    suspend fun grantOwnership(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.grantOwnership(roomJid, jid)
    suspend fun revokeOwnership(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.revokeOwnership(roomJid, jid)
    suspend fun grantVoice(roomJid: String, nickname: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.grantVoice(roomJid, nickname)
    suspend fun revokeVoice(roomJid: String, nickname: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.revokeVoice(roomJid, nickname)
    suspend fun banUser(roomJid: String, jid: String, reason: String?, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.banUser(roomJid, jid, reason)
    suspend fun unbanUser(roomJid: String, jid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.unbanUser(roomJid, jid)
    suspend fun kickParticipant(roomJid: String, nickname: String, reason: String?, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.kickParticipant(roomJid, nickname, reason)

    suspend fun getOwners(roomJid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.getOwners(roomJid)
    suspend fun getAdmins(roomJid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.getAdmins(roomJid)
    suspend fun getMembers(roomJid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.getMembers(roomJid)
    suspend fun getOutcasts(roomJid: String, accountJid: String? = null) =
        resolveSession(accountJid, roomJid).smackMucManager.getOutcasts(roomJid)

    private fun isMucDomainHeuristic(domain: String): Boolean {
        return domain.contains("conference", ignoreCase = true) ||
            domain.contains("muc.", ignoreCase = true) ||
            domain.contains("chat.", ignoreCase = true) ||
            domain.contains("rooms.", ignoreCase = true)
    }

    private suspend fun queryDomainIsConference(
        conn: org.jivesoftware.smack.XMPPConnection,
        domain: String
    ): Boolean? = withTimeoutOrNull(4_000L) {
        try {
            val discoManager = org.jivesoftware.smackx.disco.ServiceDiscoveryManager.getInstanceFor(conn)
            val info = discoManager.discoverInfo(JidCreate.domainBareFrom(domain))
            info.identities.any { it.category.equals("conference", ignoreCase = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("XmppRepository", "Disco#info conference check failed for domain $domain: ${e.message}")
            null
        }
    }

    private suspend fun detectMucJidWithSource(
        jid: String,
        allowNetworkDisco: Boolean = true,
        accountJid: String? = null
    ): Pair<Boolean, String> {
        val cleanBare = jid.trim().substringBefore("/").lowercase()
        if (cleanBare.isBlank() || !cleanBare.contains("@")) {
            return false to "invalid_jid"
        }
        val acct = normalizeBareJid(accountJid)
        // (a) Room ada di activeMucs / smackMucManager.isRoomJoined
        val inActiveMucs = if (acct.isNotBlank()) {
            val s = sessions[acct]
            s != null && (s.smackMucManager.isRoomInActiveMucs(cleanBare) || s.smackMucManager.isRoomJoined(cleanBare))
        } else {
            sessions.values.any { it.smackMucManager.isRoomInActiveMucs(cleanBare) || it.smackMucManager.isRoomJoined(cleanBare) }
        }
        if (inActiveMucs) {
            return true to "activeMucs/isRoomJoined"
        }
        // (b) RoomEntity.isGroupChat / RoomConfigEntity.isGroupChat tersimpan
        val roomEntity = if (acct.isNotBlank()) {
            database.roomDao().getRoomByJidForAccount(acct, cleanBare)
        } else {
            database.roomDao().getRoomByJid(cleanBare)
        }
        if (roomEntity != null) {
            val resolvedAcct = acct.ifBlank { normalizeBareJid(roomEntity.accountJid) }
            roomGroupChatCache[compositeRoomKey(resolvedAcct, cleanBare)] = roomEntity.isGroupChat
            if (roomEntity.isGroupChat) {
                return true to "RoomEntity(isGroupChat=true)"
            }
        }
        val roomConfig = if (acct.isNotBlank()) {
            database.roomConfigDao().getRoomConfigSyncForAccount(acct, cleanBare)
        } else {
            database.roomConfigDao().getRoomConfigSync(cleanBare)
        }
        if (roomConfig != null) {
            val resolvedAcct = acct.ifBlank { normalizeBareJid(roomConfig.accountJid) }
            roomConfigGroupChatCache[compositeRoomKey(resolvedAcct, cleanBare)] = roomConfig.isGroupChat
            if (roomConfig.isGroupChat) {
                return true to "RoomConfigEntity(isGroupChat=true)"
            }
        }
        if (roomEntity != null && !roomEntity.isGroupChat) {
            return false to "RoomEntity(isGroupChat=false)"
        }
        if (roomConfig != null && !roomConfig.isGroupChat) {
            return false to "RoomConfigEntity(isGroupChat=false)"
        }
        // (c) Service Discovery identity category "conference" dengan cache per domain
        val domain = cleanBare.substringAfter("@", "")
        if (domain.isNotBlank()) {
            mucDomainDiscoCache[domain]?.let { cached ->
                return cached to "discoCache($domain=$cached)"
            }
            if (allowNetworkDisco) {
                val conn = if (acct.isNotBlank()) {
                    sessions[acct]?.smackConnectionManager?.getRawConnection()
                } else {
                    sessions.values.firstOrNull {
                        it.smackConnectionManager.isConnected() && it.smackConnectionManager.isAuthenticated()
                    }?.smackConnectionManager?.getRawConnection()
                }
                if (conn != null && conn.isConnected && conn.isAuthenticated) {
                    val discoResult = queryDomainIsConference(conn, domain)
                    if (discoResult != null) {
                        mucDomainDiscoCache[domain] = discoResult
                        return discoResult to "disco#info($domain category=conference -> $discoResult)"
                    }
                }
            }
        }
        // (d) Fallback terakhir: heuristik nama domain
        val heuristic = isMucDomainHeuristic(domain)
        return heuristic to "domainHeuristicFallback($domain -> $heuristic)"
    }

    fun isMucJid(jid: String, accountJid: String? = null): Boolean {
        val cleanBare = jid.trim().substringBefore("/").lowercase()
        if (cleanBare.isBlank() || !cleanBare.contains("@")) return false
        val acct = normalizeBareJid(accountJid)
        if ((acct.isNotBlank() && cleanBare == acct) || sessions.containsKey(cleanBare)) {
            return false
        }
        // (a) Room ada di activeMucs / smackMucManager.isRoomJoined
        val inActiveMucs = if (acct.isNotBlank()) {
            val s = sessions[acct]
            s != null && (s.smackMucManager.isRoomInActiveMucs(cleanBare) || s.smackMucManager.isRoomJoined(cleanBare))
        } else {
            sessions.values.any { it.smackMucManager.isRoomInActiveMucs(cleanBare) || it.smackMucManager.isRoomJoined(cleanBare) }
        }
        if (inActiveMucs) {
            return true
        }
        // (b) RoomEntity.isGroupChat / RoomConfigEntity.isGroupChat tersimpan di cache DB
        val cachedGroup = if (acct.isNotBlank()) {
            roomGroupChatCache[compositeRoomKey(acct, cleanBare)]
        } else {
            roomGroupChatCache.entries.firstOrNull { it.key.endsWith("|$cleanBare") }?.value
        }
        val cachedConfigGroup = if (acct.isNotBlank()) {
            roomConfigGroupChatCache[compositeRoomKey(acct, cleanBare)]
        } else {
            roomConfigGroupChatCache.entries.firstOrNull { it.key.endsWith("|$cleanBare") }?.value
        }
        cachedGroup?.let { isGroup ->
            if (isGroup) return true
            if (cachedConfigGroup == true) return true
            return false
        }
        cachedConfigGroup?.let { return it }
        // (c) Service Discovery identity category "conference" per domain (cache + async refresh)
        val domain = cleanBare.substringAfter("@", "")
        if (domain.isNotBlank()) {
            mucDomainDiscoCache[domain]?.let { return it }
            if (mucDomainDiscoInFlight.add(domain)) {
                scope.launch(Dispatchers.IO) {
                    try {
                        val conn = if (acct.isNotBlank()) {
                            sessions[acct]?.smackConnectionManager?.getRawConnection()
                        } else {
                            sessions.values.firstOrNull {
                                it.smackConnectionManager.isConnected() && it.smackConnectionManager.isAuthenticated()
                            }?.smackConnectionManager?.getRawConnection()
                        }
                        if (conn != null && conn.isConnected && conn.isAuthenticated) {
                            queryDomainIsConference(conn, domain)?.let { res ->
                                mucDomainDiscoCache[domain] = res
                            }
                        }
                    } finally {
                        mucDomainDiscoInFlight.remove(domain)
                    }
                }
            }
        }
        // (d) Fallback terakhir: heuristik nama domain
        return isMucDomainHeuristic(domain)
    }

    fun isRoomJoined(roomJid: String, accountJid: String? = null): Boolean {
        val cleanRoom = normalizeBareJid(roomJid)
        if (cleanRoom.isBlank()) return false
        val cleanAcct = normalizeBareJid(accountJid)
        if (cleanAcct.isNotBlank()) {
            return sessions[cleanAcct]?.smackMucManager?.isRoomJoined(cleanRoom) == true
        }
        return resolveSession(null, cleanRoom).smackMucManager.isRoomJoined(cleanRoom)
    }

    fun hookMucMessageListener(
        roomJid: String,
        accountJid: String? = null,
        onMessage: (XmppMessage) -> Unit
    ): com.ndregil.inchat.data.network.MucMessageListener? {
        return resolveSession(accountJid, roomJid).smackMucManager.hookMessageListener(roomJid, onMessage)
    }

    suspend fun discoverItems(
        domain: String,
        accountJid: String? = null
    ): Result<List<com.ndregil.inchat.data.model.DiscoveredItem>> {
        return resolveSession(accountJid, domain).smackDiscoManager.discoverItems(domain)
    }

    suspend fun discoverInfo(
        targetJid: String,
        accountJid: String? = null
    ): Result<org.jivesoftware.smackx.disco.packet.DiscoverInfo> {
        return resolveSession(accountJid, targetJid).smackDiscoManager.discoverInfo(targetJid)
    }

    private fun attachInternalControlHints(message: org.jivesoftware.smack.packet.Message) {
        try {
            message.addExtension(
                org.jivesoftware.smack.packet.StandardExtensionElement
                    .builder("no-permanent-store", "urn:xmpp:hints")
                    .build()
            )
            message.addExtension(
                org.jivesoftware.smack.packet.StandardExtensionElement
                    .builder("no-copy", "urn:xmpp:hints")
                    .build()
            )
        } catch (_: Throwable) {
        }
    }

    private fun randomColorForRoom(roomJid: String): String {
        val colors = listOf("#0284C7", "#0D9488", "#7C3AED", "#D97706", "#DC2626", "#2563EB", "#059669")
        val index = kotlin.math.abs(roomJid.hashCode()) % colors.size
        return colors[index]
    }
}

private fun XmppAccount.toEntity(
    password: String = "",
    isActive: Boolean = this.isActive,
    lastActiveTime: Long = this.lastActiveTime
): AccountEntity = AccountEntity(
    jid = jid,
    username = username,
    domain = domain,
    nickname = nickname,
    host = host,
    port = port,
    useTls = useTls,
    statusMessage = statusMessage,
    password = LocalSecretCipher.encrypt(password),
    isActive = isActive,
    lastActiveTime = lastActiveTime
)

private fun RoomConfigEntity.withDecryptedPassword(): RoomConfigEntity =
    copy(password = LocalSecretCipher.decryptNullable(password))

private fun RoomEntity.toModel(): XmppRoom = XmppRoom(
    jid = jid,
    name = name,
    topic = topic,
    myNickname = myNickname,
    occupantCount = occupantCount,
    unreadCount = unreadCount,
    lastMessageText = lastMessageText,
    lastMessageTime = lastMessageTime,
    isJoined = isJoined,
    isBookmarked = isBookmarked,
    myRole = myRole,
    myAffiliation = myAffiliation,
    colorHex = colorHex,
    isAutoJoin = isAutoJoin,
    bubbleTheme = bubbleTheme,
    wallpaperStyle = wallpaperStyle,
    isGroupChat = isGroupChat,
    password = LocalSecretCipher.decryptNullable(password),
    accountJid = accountJid
)

private fun MessageEntity.toModel(): XmppMessage = XmppMessage(
    id = id,
    roomJid = roomJid,
    senderJid = senderJid,
    senderNickname = senderNickname,
    body = body,
    timestamp = timestamp,
    isMine = isMine,
    messageType = messageType,
    status = status,
    recipientNickname = recipientNickname,
    fileUrl = fileUrl,
    fileMimeType = fileMimeType,
    fileName = fileName,
    fileSize = fileSize,
    replyToMessageId = replyToMessageId,
    replyToSender = replyToSender,
    replyToText = replyToText,
    voiceDurationSeconds = voiceDurationSeconds,
    translatedBody = translatedBody,
    translationLanguage = translationLanguage,
    isEncrypted = isEncrypted,
    serverMsgId = serverMsgId,
    isEdited = isEdited,
    editedAt = editedAt,
    accountJid = accountJid
)

private fun XmppMessage.toEntity(overrideAccountJid: String = accountJid): MessageEntity = MessageEntity(
    id = id,
    roomJid = roomJid,
    senderJid = senderJid,
    senderNickname = senderNickname,
    body = body,
    timestamp = timestamp,
    isMine = isMine,
    messageType = messageType,
    status = status,
    recipientNickname = recipientNickname,
    fileUrl = fileUrl,
    fileMimeType = fileMimeType,
    fileName = fileName,
    fileSize = fileSize,
    replyToMessageId = replyToMessageId,
    replyToSender = replyToSender,
    replyToText = replyToText,
    voiceDurationSeconds = voiceDurationSeconds,
    translatedBody = translatedBody,
    translationLanguage = translationLanguage,
    isEncrypted = isEncrypted,
    serverMsgId = serverMsgId,
    isEdited = isEdited,
    editedAt = editedAt,
    accountJid = overrideAccountJid
)

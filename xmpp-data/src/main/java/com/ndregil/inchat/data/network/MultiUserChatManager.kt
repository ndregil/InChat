package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.PublicDirectoryRoom
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.RoomServerConfig
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.ui.i18n.AppStrings
import com.ndregil.inchat.ui.i18n.getAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smack.MessageListener
import org.jivesoftware.smack.PresenceListener
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.Presence
import org.jivesoftware.smack.packet.PresenceBuilder
import org.jivesoftware.smackx.muc.MUCAffiliation
import org.jivesoftware.smackx.muc.MUCRole
import org.jivesoftware.smackx.muc.MultiUserChat
import org.jivesoftware.smackx.muc.MultiUserChatManager as SmackMultiUserChatManager
import org.jivesoftware.smackx.muc.Occupant
import org.jivesoftware.smackx.muc.ParticipantStatusListener
import org.jivesoftware.smackx.muc.RoomInfo
import org.jivesoftware.smackx.muc.SubjectUpdatedListener
import org.jivesoftware.smackx.bookmarks.BookmarkManager
import org.jivesoftware.smackx.bookmarks.BookmarkedConference
import org.jxmpp.jid.BareJid
import org.jxmpp.jid.EntityBareJid
import org.jxmpp.jid.EntityFullJid
import org.jxmpp.jid.Jid
import org.jxmpp.jid.impl.JidCreate
import org.jxmpp.jid.parts.Resourcepart
import org.jivesoftware.smack.packet.StanzaError
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import org.jivesoftware.smackx.mam.MamManager
import org.jivesoftware.smackx.mam.MamManager.MamQuery
import java.util.Date

/**
 * Manager class responsible for handling Multi-User Chat (MUC) operations:
 * - Joining existing MUC rooms with nickname and enter configuration
 * - Creating and configuring new MUC rooms (XEP-0045)
 * - Leaving MUC rooms
 * - Configuring room options (title, topic, persistence, password)
 * - Sending groupchat messages and private whispers
 * - Managing occupant rosters and presence in rooms
 * - Updating and listening to room subject/topic changes
 * - Discovering hosted public MUC rooms
 */
private val Jid.resourceOrNull: Resourcepart?
    get() = (this as? org.jxmpp.jid.FullJid)?.resourcepart

/**
 * Parses either a user bare JID (e.g. "user@domain.tld") or a server/domain JID
 * (e.g. "domain.tld" or "@domain.tld") into a [BareJid] for XEP-0045 affiliation stanzas.
 */
fun parseMucAffiliationJid(raw: String): BareJid {
    val trimmed = raw.trim()
    val normalized = if (trimmed.startsWith("@") && !trimmed.drop(1).contains("@")) {
        trimmed.drop(1).trim()
    } else {
        trimmed
    }
    require(normalized.isNotBlank()) { "JID or server domain must not be blank" }
    return JidCreate.from(normalized).asBareJid()
}

class MultiUserChatManager(
    private val connectionManager: XmppConnectionManager,
    private val avatarManager: XmppAvatarManager,
    private val scope: kotlinx.coroutines.CoroutineScope
) {
    var activeLanguageCode: String = "system"

    private fun getCurrentStrings(): AppStrings {
        return getAppStrings(activeLanguageCode)
    }

    companion object {
        private const val TAG = "MultiUserChatManager"
        private const val DEFAULT_HISTORY_STANZAS = 100
        private const val AUTO_REJOIN_HISTORY_STANZAS = 20

        const val LARGE_ROOM_AUTO_PROBE_THRESHOLD = 50
        const val LARGE_ROOM_DEBOUNCE_THRESHOLD = 100
        const val OCCUPANT_DEBOUNCE_NORMAL_MS = 400L
        const val OCCUPANT_DEBOUNCE_LARGE_MS = 800L
        const val INITIAL_JOIN_GRACE_MS = 2000L

        fun shouldAutoProbePeerCaps(
            isInitialJoinWindow: Boolean,
            occupantCount: Int
        ): Boolean {
            return !isInitialJoinWindow && occupantCount <= LARGE_ROOM_AUTO_PROBE_THRESHOLD
        }

        fun computeOccupantUpdateDelayMs(occupantCount: Int): Long {
            return if (occupantCount >= LARGE_ROOM_DEBOUNCE_THRESHOLD) {
                OCCUPANT_DEBOUNCE_LARGE_MS
            } else {
                OCCUPANT_DEBOUNCE_NORMAL_MS
            }
        }

        fun isInInitialJoinWindow(
            isFlaggedJoining: Boolean,
            joinedAtMs: Long?,
            nowMs: Long,
            graceMs: Long = INITIAL_JOIN_GRACE_MS
        ): Boolean {
            if (isFlaggedJoining) return true
            return joinedAtMs != null && (nowMs - joinedAtMs) in 0L..graceMs
        }

        fun shouldSuppressSystemJoin(
            isInitialJoinWindow: Boolean,
            isAlreadyPresent: Boolean
        ): Boolean {
            return isInitialJoinWindow || isAlreadyPresent
        }

        fun findRoomsMatchingBareJid(
            roomOccupants: Map<String, List<RoomOccupant>>,
            updatedBare: String
        ): Set<String> {
            val target = updatedBare.trim().lowercase().substringBefore("/")
            if (target.isBlank()) return emptySet()
            val matched = mutableSetOf<String>()
            val seenRooms = mutableSetOf<String>()
            roomOccupants.forEach { (key, occupants) ->
                val normRoom = key.trim().lowercase()
                if (!seenRooms.add(normRoom)) return@forEach
                val roomBare = normRoom.substringBefore("/")
                val isMatch = roomBare == target || occupants.any { occ ->
                    occ.jid.trim().lowercase().substringBefore("/") == target ||
                        occ.avatarKey.trim().lowercase().substringBefore("/") == target
                }
                if (isMatch) {
                    matched.add(normRoom)
                }
            }
            return matched
        }

        enum class SelfPingOutcome {
            JOINED,
            NOT_IN_ROOM,
            INDETERMINATE
        }

        fun classifyMucSelfPingCondition(condition: StanzaError.Condition?): SelfPingOutcome {
            return when (condition) {
                StanzaError.Condition.service_unavailable,
                StanzaError.Condition.feature_not_implemented -> SelfPingOutcome.JOINED
                StanzaError.Condition.item_not_found,
                StanzaError.Condition.not_acceptable,
                StanzaError.Condition.registration_required,
                StanzaError.Condition.forbidden -> SelfPingOutcome.NOT_IN_ROOM
                else -> SelfPingOutcome.INDETERMINATE
            }
        }

        fun enrichMucAffiliateEntry(
            roomJid: String,
            affiliationName: String,
            rawJid: String?,
            rawNick: String?,
            rawRole: String?,
            liveOccupants: List<RoomOccupant>
        ): com.ndregil.inchat.data.model.MucAffiliate {
            val roomBare = roomJid.trim().substringBefore("/").lowercase()
            val cleanJid = rawJid?.trim().orEmpty()
            val cleanNick = rawNick?.trim()?.takeIf { it.isNotBlank() }
            val matchedOcc = when {
                cleanNick != null -> liveOccupants.firstOrNull { it.nickname.equals(cleanNick, ignoreCase = true) }
                cleanJid.isNotBlank() -> {
                    val bareTarget = cleanJid.substringBefore("/").lowercase()
                    liveOccupants.firstOrNull { occ ->
                        val occBare = occ.jid.trim().substringBefore("/").lowercase()
                        occBare.isNotBlank() && occBare != roomBare && occBare == bareTarget
                    }
                }
                else -> null
            }
            val resolvedJid = cleanJid.ifBlank {
                val occJid = matchedOcc?.jid?.trim().orEmpty()
                if (occJid.isNotBlank() && !occJid.substringBefore("/").equals(roomBare, ignoreCase = true)) {
                    occJid.substringBefore("/")
                } else {
                    ""
                }
            }
            val resolvedNick = cleanNick ?: matchedOcc?.nickname?.takeIf { it.isNotBlank() }
            val resolvedRole = rawRole?.trim()?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) }
                ?: matchedOcc?.role?.name?.lowercase()
                ?: "none"
            return com.ndregil.inchat.data.model.MucAffiliate(
                jid = resolvedJid,
                nickname = resolvedNick,
                affiliation = affiliationName,
                role = resolvedRole
            )
        }

        /**
         * Returns a non-blank real user JID only when it is distinct from the MUC room's bare JID,
         * preventing room occupant JIDs (`room@conference.domain/nick`) from being treated as real JIDs.
         */
        fun extractDistinctRealJid(rawJid: String?, roomBareJid: String): String? {
            val cleaned = rawJid?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val bare = cleaned.substringBefore("/").lowercase()
            val roomBare = roomBareJid.trim().substringBefore("/").lowercase()
            if (bare.isBlank() || bare == roomBare || !bare.contains("@")) return null
            return cleaned
        }

        /**
         * Appends the participant's real JID to their nickname for join/leave presence messages
         * only when the local user holds moderator privileges (moderator/admin/owner).
         */
        fun formatPresenceDisplayNick(
            nick: String,
            realJid: String?,
            isSelfModerator: Boolean,
            roomBareJid: String
        ): String {
            if (!isSelfModerator) return nick
            val validRealJid = extractDistinctRealJid(realJid, roomBareJid) ?: return nick
            return "$nick ($validRealJid)"
        }
    }

    // Active joined MUC instances mapped by Bare JID string
    private val activeMucs = ConcurrentHashMap<String, MultiUserChat>()

    // Connection instance each active MUC was joined on
    private val activeMucConnections = ConcurrentHashMap<String, org.jivesoftware.smack.XMPPConnection>()

    // Nicknames used when entering rooms (mapped by room JID string)
    private val roomNicknames = ConcurrentHashMap<String, String>()

    // MessageListener instances registered per room
    private val roomMessageListeners = ConcurrentHashMap<String, MutableList<MessageListener>>()

    // ParticipantStatusListener instances registered per room
    private val roomParticipantListeners = ConcurrentHashMap<String, MutableList<ParticipantStatusListener>>()

    // SubjectUpdatedListener instances registered per room
    private val roomSubjectListeners = ConcurrentHashMap<String, MutableList<SubjectUpdatedListener>>()
    
    // PresenceListener instances registered per room (StanzaListeners)
    private val roomPresenceListeners = ConcurrentHashMap<String, MutableList<org.jivesoftware.smack.StanzaListener>>()

    // Per-room join lock to prevent concurrent joins attaching duplicate listeners
    private val joinMutexes = ConcurrentHashMap<String, Mutex>()

    // Lock to serialize XEP-0048 BookmarkManager reads/mutations per session
    private val bookmarkMutex = Mutex()

    // Count of join-history messages received during MUC join per normalized room JID
    private val joinHistoryCounts = ConcurrentHashMap<String, AtomicInteger>()

    // Per-domain cache of XEP-0030 conference identity discovery
    private val mucDomainDiscoCache = ConcurrentHashMap<String, Boolean>()

    // Per-connection/account cache of personal XEP-0313 MAM support
    private val personalMamSupportCache = ConcurrentHashMap<String, Boolean>()

    // State flow of joined room JIDs
    private val _joinedRooms = MutableStateFlow<Set<String>>(emptySet())
    val joinedRooms: StateFlow<Set<String>> = _joinedRooms.asStateFlow()

    // Shared flow of incoming messages across all joined MUC rooms
    private val _incomingMessages = MutableSharedFlow<XmppMessage>(extraBufferCapacity = 1024)
    val incomingMessages: SharedFlow<XmppMessage> = _incomingMessages.asSharedFlow()

    // State flow of occupants mapped by room JID string
    private val _roomOccupants = MutableStateFlow<Map<String, List<RoomOccupant>>>(emptyMap())
    val roomOccupants: StateFlow<Map<String, List<RoomOccupant>>> = _roomOccupants.asStateFlow()

    // Flow of room topic updates: Pair(roomJid, newTopic)
    private val _topicUpdates = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 32)
    val topicUpdates: SharedFlow<Pair<String, String>> = _topicUpdates.asSharedFlow()

    data class MucMessageCorrectionEvent(
        val roomJid: String,
        val senderNickname: String,
        val senderJid: String,
        val originalId: String,
        val newBody: String,
        val correctionTimestamp: Long
    )

    // Flow of XEP-0308 message corrections received in MUC rooms
    private val _correctionUpdates = MutableSharedFlow<MucMessageCorrectionEvent>(extraBufferCapacity = 128)
    val correctionUpdates: SharedFlow<MucMessageCorrectionEvent> = _correctionUpdates.asSharedFlow()

    // Flow of our own nickname changes confirmed by server (XEP-0045 303 / changeNickname): Pair(roomJid, newNickname)
    private val _selfNicknameUpdates = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 32)
    val selfNicknameUpdates: SharedFlow<Pair<String, String>> = _selfNicknameUpdates.asSharedFlow()

    // State flow of bookmarks from the server (XEP-0048)
    private val _serverBookmarks = MutableStateFlow<List<BookmarkedConference>>(emptyList())
    val serverBookmarks: StateFlow<List<BookmarkedConference>> = _serverBookmarks.asStateFlow()

    // Cache of occupant presence states per room: normalizedRoomJid -> (lowercaseNickname -> Pair(UserPresence, statusText))
    private val roomOccupantPresenceCache = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.ConcurrentHashMap<String, Pair<com.ndregil.inchat.data.model.UserPresence, String>>>()

    // Real-time occupant client caps cache per room: normalizedRoomJid -> (nickname -> ClientCaps)
    private val roomOccupantCapsCache = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.ConcurrentHashMap<String, com.ndregil.inchat.data.model.ClientCaps>>()

    // Cache of occupant real JIDs per room (when visible to moderators/non-anonymous rooms): normalizedRoomJid -> (lowercaseNickname -> realJid)
    private val roomOccupantRealJidCache = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.ConcurrentHashMap<String, String>>()

    // Tracks lowercase nicknames already present during initial join or already announced via SYSTEM_JOIN
    // so presenceListener updates to roomOccupantPresenceCache never suppress legitimate join messages.
    private val roomKnownJoinedNicks = java.util.concurrent.ConcurrentHashMap<String, MutableSet<String>>()

    private val updateJobs = ConcurrentHashMap<String, kotlinx.coroutines.Job>()
    private val dirtyOccupantRooms = ConcurrentHashMap.newKeySet<String>()
    private val initialJoinInProgress = ConcurrentHashMap.newKeySet<String>()
    private val roomJoinedAtMs = ConcurrentHashMap<String, Long>()
    
    // Limit concurrent MAM archive queries to avoid overwhelming the connection/server
    private val mamSemaphore = kotlinx.coroutines.sync.Semaphore(2)

    init {
        // Listen for avatar updates to refresh only affected rooms (updateOccupantsForRoom already debounces per room)
        scope.launch {
            avatarManager.avatarUpdates.collect { updatedJid ->
                refreshRoomsWithJid(updatedJid)
            }
        }
    }

    private fun refreshRoomsWithJid(updatedJid: String) {
        val clean = updatedJid.trim().lowercase()
        if (clean.isBlank()) return
        val seenRooms = mutableSetOf<String>()
        val refreshAll = clean == "preloaded" ||
            clean == "connection_ready" ||
            clean == "cleared" ||
            clean == "own_avatar_updated"
        if (refreshAll) {
            activeMucs.forEach { (roomJid, muc) ->
                val norm = roomJid.trim().lowercase()
                if (seenRooms.add(norm)) {
                    updateOccupantsForRoom(norm, muc)
                }
            }
            return
        }
        val updatedBare = clean.substringBefore("/")
        val matchedRooms = findRoomsMatchingBareJid(_roomOccupants.value, updatedBare)
        if (matchedRooms.isEmpty()) return
        matchedRooms.forEach { norm ->
            val muc = activeMucs[norm] ?: activeMucs.entries.firstOrNull {
                it.key.equals(norm, ignoreCase = true)
            }?.value
            if (muc != null && seenRooms.add(norm)) {
                updateOccupantsForRoom(norm, muc)
            }
        }
    }

    /**
     * Helper to obtain the underlying Smack MultiUserChatManager.
     */
    private fun getSmackMucManager(): SmackMultiUserChatManager {
        val conn = connectionManager.getRawConnection()
            ?: throw IllegalStateException("XMPP connection is not established. Please connect first.")
        if (!conn.isAuthenticated) {
            throw IllegalStateException("XMPP user is not authenticated. Please log in first.")
        }
        return SmackMultiUserChatManager.getInstanceFor(conn)
    }

    /**
     * Joins an existing MUC room, or creates it if it does not yet exist.
     *
     * @param roomJid Bare JID of the room, e.g. "tech@conference.example.org"
     * @param nickname User's display nickname inside this MUC room
     * @param password Optional room password for password-protected rooms
     * @param maxHistoryStanzas Number of past messages to request upon entering
     */
    suspend fun joinRoom(
        roomJid: String,
        nickname: String,
        password: String? = null,
        maxHistoryStanzas: Int = DEFAULT_HISTORY_STANZAS,
        isAutoRejoin: Boolean = false,
        historySinceMs: Long? = null
    ): Result<MultiUserChat> = withContext(Dispatchers.IO) {
        try {
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            val norm = bareJid.toString().lowercase()
            val joinMutex = joinMutexes.computeIfAbsent(norm) { Mutex() }
            val effectiveHistoryStanzas = if (isAutoRejoin) {
                maxHistoryStanzas.coerceIn(1, AUTO_REJOIN_HISTORY_STANZAS)
            } else {
                maxHistoryStanzas
            }

            joinMutex.withLock {
                val conn = connectionManager.getRawConnection()
                    ?: throw IllegalStateException("XMPP connection is not established. Please connect first.")
                if (!conn.isConnected || !conn.isAuthenticated) {
                    throw IllegalStateException("XMPP user is not authenticated. Please log in first.")
                }
                val smackMucManager = SmackMultiUserChatManager.getInstanceFor(conn)
                val nick = Resourcepart.from(nickname.trim().ifBlank { connectionManager.credentials.value.username.ifBlank { "User" } })
                val muc = smackMucManager.getMultiUserChat(bareJid)

                // Only consider joined if tracked for this exact authenticated connection AND Smack says joined
                val trackedConn = activeMucConnections[norm] ?: activeMucConnections[roomJid]
                val alreadyJoinedCurrentSession = trackedConn === conn &&
                    (activeMucs[norm] === muc || activeMucs[roomJid] === muc) &&
                    muc.isJoined

                if (alreadyJoinedCurrentSession) {
                    Log.d(TAG, "Already joined room $roomJid")
                    val actualNick = muc.nickname?.toString()?.takeIf { it.isNotBlank() } ?: nick.toString()
                    activeMucs[roomJid] = muc
                    activeMucs[norm] = muc
                    activeMucConnections[roomJid] = conn
                    activeMucConnections[norm] = conn
                    roomNicknames[roomJid] = actualNick
                    roomNicknames[norm] = actualNick
                    if (roomMessageListeners[norm].isNullOrEmpty() && roomMessageListeners[roomJid].isNullOrEmpty()) {
                        registerMucListeners(bareJid.toString(), muc, actualNick)
                    }
                    _joinedRooms.value = activeMucs.keys.toSet()
                    updateOccupantsForRoom(bareJid.toString(), muc)
                    avatarManager.getAvatar(roomJid)
                    return@withLock Result.success(muc)
                }

                // Reset stale Smack local state (myRoomJid != null from a dead session without SM resumption)
                // so muc.join() immediately sends join presence without waiting 30s in Smack's leaveSync().
                if (muc.isJoined) {
                    Log.w(TAG, "Detected stale muc.isJoined=true for $roomJid without active session; resetting local MUC state before re-join.")
                    resetSmackMucLocalState(muc)
                }

                // Build enter configuration
                val activePresence = connectionManager.currentUserPresence().let {
                    if (it == UserPresence.OFFLINE) UserPresence.ONLINE else it
                }
                fun buildEnterConfig(targetNick: Resourcepart) = muc.getEnterConfigurationBuilder(targetNick).apply {
                    withPresence { pb ->
                        connectionManager.applyPresenceExtensions(
                            builder = pb,
                            connection = conn,
                            userPresence = activePresence,
                            statusMessage = connectionManager.currentStatusMessage()
                        )
                    }
                    if (!password.isNullOrBlank()) {
                        withPassword(password)
                    }
                    if (isAutoRejoin && historySinceMs != null && historySinceMs > 0L) {
                        requestHistorySince(Date(historySinceMs))
                    } else if (effectiveHistoryStanzas > 0) {
                        requestMaxStanzasHistory(effectiveHistoryStanzas)
                    } else {
                        requestNoHistory()
                    }
                }.build()

                // Attach MUC listeners BEFORE muc.join() so join-history stanzas delivered during join are captured.
                val initialNickStr = nick.toString()
                joinHistoryCounts.computeIfAbsent(norm) { AtomicInteger(0) }.set(0)
                initialJoinInProgress.add(norm)
                roomJoinedAtMs.remove(norm)
                roomNicknames[roomJid] = initialNickStr
                roomNicknames[norm] = initialNickStr
                activeMucConnections[roomJid] = conn
                activeMucConnections[norm] = conn
                registerMucListeners(bareJid.toString(), muc, initialNickStr)

                Log.i(
                    TAG,
                    "Joining MUC room $roomJid as '$nick' (historyStanzas=$effectiveHistoryStanzas, historySinceMs=$historySinceMs, isAutoRejoin=$isAutoRejoin)..."
                )
                var effectiveNick = nick
                try {
                    muc.join(buildEnterConfig(nick))
                } catch (e: org.jivesoftware.smack.XMPPException.XMPPErrorException) {
                    if (e.stanzaError?.condition == StanzaError.Condition.conflict && isAutoRejoin) {
                        Log.w(TAG, "Nickname '$nick' conflict (409) during auto-rejoin in $roomJid, waiting 2500ms before retrying original nick once...")
                        kotlinx.coroutines.delay(2500)
                        if (muc.isJoined) {
                            resetSmackMucLocalState(muc)
                        }
                        try {
                            muc.join(buildEnterConfig(nick))
                            Log.i(TAG, "Retry with original nick '$nick' succeeded in $roomJid.")
                        } catch (e2: Throwable) {
                            initialJoinInProgress.remove(norm)
                            roomJoinedAtMs.remove(norm)
                            detachMucListeners(setOf(roomJid, norm, bareJid.toString()), muc)
                            activeMucConnections.remove(roomJid, conn)
                            activeMucConnections.remove(norm, conn)
                            throw e2
                        }
                    } else {
                        initialJoinInProgress.remove(norm)
                        roomJoinedAtMs.remove(norm)
                        detachMucListeners(setOf(roomJid, norm, bareJid.toString()), muc)
                        activeMucConnections.remove(roomJid, conn)
                        activeMucConnections.remove(norm, conn)
                        throw e
                    }
                } catch (e: Throwable) {
                    initialJoinInProgress.remove(norm)
                    roomJoinedAtMs.remove(norm)
                    detachMucListeners(setOf(roomJid, norm, bareJid.toString()), muc)
                    activeMucConnections.remove(roomJid, conn)
                    activeMucConnections.remove(norm, conn)
                    throw e
                }

                val actualNick = muc.nickname?.toString()?.takeIf { it.isNotBlank() } ?: effectiveNick.toString()

                activeMucs[roomJid] = muc
                activeMucs[norm] = muc
                activeMucConnections[roomJid] = conn
                activeMucConnections[norm] = conn
                roomNicknames[roomJid] = actualNick
                roomNicknames[norm] = actualNick
                roomJoinedAtMs[norm] = System.currentTimeMillis()
                initialJoinInProgress.remove(norm)
                _joinedRooms.value = activeMucs.keys.toSet()

                updateOccupantsForRoom(bareJid.toString(), muc)
                avatarManager.getAvatar(roomJid)
                val joinHistCount = joinHistoryCounts[norm]?.get() ?: 0
                Log.i(TAG, "Successfully joined room $roomJid as '$actualNick' (joinHistoryCount=$joinHistCount)")

                Result.success(muc)
            }
        } catch (e: org.jivesoftware.smackx.muc.MultiUserChatException.NotAMucServiceException) {
            Log.w(TAG, "Not a MUC service: $roomJid")
            Result.failure(Exception("Domain '${JidCreate.entityBareFrom(roomJid).domain}' tidak menyediakan layanan MUC (XEP-45). Jika ini adalah akun pribadi, gunakan 'Obrolan Langsung'.", e))
        } catch (e: org.jivesoftware.smack.SmackException.NoResponseException) {
            Log.w(TAG, "MUC join timeout: $roomJid")
            Result.failure(Exception("Server tidak merespon permintaan masuk ke room $roomJid (Timeout). Coba beberapa saat lagi atau periksa koneksi internet Anda.", e))
        } catch (e: org.jivesoftware.smack.XMPPException.XMPPErrorException) {
            val condition = e.stanzaError?.condition?.toString() ?: "unknown"
            val text = e.stanzaError?.descriptiveText ?: "Terjadi kesalahan pada server"
            Log.w(TAG, "MUC join error: $roomJid (condition: $condition)")
            val userMsg = when (condition) {
                "forbidden" -> "Anda tidak diizinkan masuk ke ruangan ini (Dilarang/Banned)."
                "registration-required" -> "Ruangan ini membutuhkan registrasi atau keanggotaan terlebih dahulu."
                "not-authorized" -> "Password ruangan salah atau diperlukan autentikasi tambahan."
                "conflict" -> getCurrentStrings().nicknameConflictError
                else -> "Gagal masuk ke room: $text ($condition)"
            }
            Result.failure(Exception(userMsg, e))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to join MUC room $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Creates a new MUC room and configures it with initial settings.
     *
     * @param roomJid Bare JID for the new room (e.g. "newroom@conference.example.org")
     * @param nickname Creator's nickname inside the room
     * @param roomName Natural title / human-readable name of the room
     * @param topic Initial room description or subject
     * @param isPersistent Whether the room should persist after all users leave
     * @param isPublic Whether the room should be listed in public discovery
     * @param password Optional password protection for the room
     */
    suspend fun createAndConfigureRoom(
        roomJid: String,
        nickname: String,
        roomName: String? = null,
        topic: String? = null,
        isPersistent: Boolean = true,
        isPublic: Boolean = true,
        password: String? = null
    ): Result<MultiUserChat> = withContext(Dispatchers.IO) {
        try {
            val smackMucManager = getSmackMucManager()
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            val nick = Resourcepart.from(nickname.trim().ifBlank { connectionManager.credentials.value.username.ifBlank { "User" } })

            val muc = smackMucManager.getMultiUserChat(bareJid)

            Log.i(TAG, "Creating new MUC room $roomJid with nickname '$nick'...")
            val createHandle = muc.create(nick)

            // Submit room configuration form to unlock room for other users
            try {
                val configForm = muc.configurationForm
                val answerForm = configForm.fillableForm

                if (!roomName.isNullOrBlank()) {
                    answerForm.setAnswer("muc#roomconfig_roomname", roomName)
                }
                if (!topic.isNullOrBlank()) {
                    answerForm.setAnswer("muc#roomconfig_roomdesc", topic)
                }

                answerForm.setAnswer("muc#roomconfig_persistentroom", isPersistent)
                answerForm.setAnswer("muc#roomconfig_publicroom", isPublic)

                if (!password.isNullOrBlank()) {
                    answerForm.setAnswer("muc#roomconfig_passwordprotectedroom", true)
                    answerForm.setAnswer("muc#roomconfig_roomsecret", password)
                }

                muc.sendConfigurationForm(answerForm)
                Log.i(TAG, "Configuration form submitted successfully for room $roomJid")
            } catch (formException: Exception) {
                Log.w(TAG, "Could not apply custom config form, falling back to instant room: ${formException.message}")
                try {
                    createHandle.makeInstant()
                } catch (e: Exception) {
                    Log.w(TAG, "Instant room fallback: ${e.message}")
                }
            }

            // Set initial topic if specified
            if (!topic.isNullOrBlank()) {
                try {
                    muc.changeSubject(topic)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not set initial topic: ${e.message}")
                }
            }

            val norm = bareJid.toString().lowercase()
            val conn = connectionManager.getRawConnection()
            registerMucListeners(roomJid, muc, nick.toString())

            activeMucs[roomJid] = muc
            activeMucs[norm] = muc
            if (conn != null) {
                activeMucConnections[roomJid] = conn
                activeMucConnections[norm] = conn
            }
            roomNicknames[roomJid] = nick.toString()
            roomNicknames[norm] = nick.toString()
            _joinedRooms.value = activeMucs.keys.toSet()

            updateOccupantsForRoom(roomJid, muc)
            Log.i(TAG, "Room $roomJid successfully created and configured.")

            Result.success(muc)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create and configure room $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Configures an existing MUC room (title, description, persistence, password).
     */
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
        whois: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(
            IllegalStateException("Ruangan $roomJid tidak dapat diakses atau koneksi belum siap.")
        )
        try {
            val configForm = muc.configurationForm
            val answerForm = configForm.fillableForm

            if (!roomName.isNullOrBlank()) {
                try { answerForm.setAnswer("muc#roomconfig_roomname", roomName) } catch (e: Exception) { Log.d(TAG, "roomname field skipped: ${e.message}") }
            }
            if (!description.isNullOrBlank()) {
                try { answerForm.setAnswer("muc#roomconfig_roomdesc", description) } catch (e: Exception) { Log.d(TAG, "roomdesc field skipped: ${e.message}") }
            }
            try { answerForm.setAnswer("muc#roomconfig_persistentroom", isPersistent) } catch (e: Exception) { Log.d(TAG, "persistentroom field skipped: ${e.message}") }
            try { answerForm.setAnswer("muc#roomconfig_publicroom", isPublic) } catch (e: Exception) { Log.d(TAG, "publicroom field skipped: ${e.message}") }
            try { answerForm.setAnswer("muc#roomconfig_membersonly", isMembersOnly) } catch (e: Exception) { Log.d(TAG, "membersonly field skipped: ${e.message}") }
            try { answerForm.setAnswer("muc#roomconfig_moderatedroom", isModerated) } catch (e: Exception) { Log.d(TAG, "moderatedroom field skipped: ${e.message}") }
            try { answerForm.setAnswer("muc#roomconfig_changesubject", allowSubjectChange) } catch (e: Exception) { Log.d(TAG, "changesubject field skipped: ${e.message}") }
            try { answerForm.setAnswer("muc#roomconfig_enablelogging", enableLogging) } catch (e: Exception) { Log.d(TAG, "enablelogging field skipped: ${e.message}") }
            try { answerForm.setAnswer("muc#roomconfig_allowinvites", allowInvites) } catch (e: Exception) { Log.d(TAG, "allowinvites field skipped: ${e.message}") }

            if (maxUsers != null) {
                val candidates = if (maxUsers <= 0) listOf("0", "none") else listOf(maxUsers.toString())
                var applied = false
                for (candidate in candidates) {
                    if (applied) break
                    try {
                        answerForm.setAnswer("muc#roomconfig_maxusers", candidate)
                        applied = true
                    } catch (_: Exception) {
                        try {
                            answerForm.setAnswer("muc#roomconfig_maxusers", listOf(candidate))
                            applied = true
                        } catch (_: Exception) {}
                    }
                }
                if (!applied) {
                    Log.d(TAG, "maxusers field skipped for value $maxUsers")
                }
            }

            if (!whois.isNullOrBlank()) {
                try {
                    answerForm.setAnswer("muc#roomconfig_whois", listOf(whois))
                } catch (e: Exception) {
                    try {
                        answerForm.setAnswer("muc#roomconfig_whois", whois)
                    } catch (e2: Exception) {
                        Log.d(TAG, "whois field skipped: ${e2.message}")
                    }
                }
            }

            if (!password.isNullOrBlank()) {
                try {
                    answerForm.setAnswer("muc#roomconfig_passwordprotectedroom", true)
                    answerForm.setAnswer("muc#roomconfig_roomsecret", password)
                } catch (e: Exception) { Log.d(TAG, "passwordprotectedroom field skipped: ${e.message}") }
            } else {
                try {
                    answerForm.setAnswer("muc#roomconfig_passwordprotectedroom", false)
                    try {
                        answerForm.setAnswer("muc#roomconfig_roomsecret", "")
                    } catch (_: Exception) {}
                } catch (e: Exception) { Log.d(TAG, "passwordprotectedroom reset skipped: ${e.message}") }
            }

            muc.sendConfigurationForm(answerForm)

            if (!subject.isNullOrBlank()) {
                try {
                    muc.changeSubject(subject)
                    _topicUpdates.tryEmit(Pair(roomJid, subject))
                } catch (e: Exception) {
                    Log.w(TAG, "Could not update subject via XEP-0045 changeSubject: ${e.message}")
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to configure room $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Leaves an active MUC room and cleans up listeners and occupant state.
     */
    suspend fun leaveRoom(roomJid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val bareJidStr = try { JidCreate.entityBareFrom(roomJid.trim()).toString() } catch (_: Exception) { roomJid.trim() }
        val matchedKey = activeMucs.keys.find { it.equals(roomJid.trim(), ignoreCase = true) || it.equals(bareJidStr, ignoreCase = true) }
        val muc = matchedKey?.let { activeMucs[it] } ?: try {
            getSmackMucManager().getMultiUserChat(JidCreate.entityBareFrom(bareJidStr))
        } catch (_: Exception) { null }

        Log.i(TAG, "Leaving MUC room $roomJid (bare: $bareJidStr)...")

        // 1. Leave via Smack MUC instance
        try {
            if (muc != null && muc.isJoined) {
                muc.leave()
            }
        } catch (e: Exception) {
            Log.w(TAG, "muc.leave() error for $roomJid: ${e.message}")
        } finally {
            if (muc != null && muc.isJoined) {
                resetSmackMucLocalState(muc)
            }
        }

        // 2. Explicitly send unavailable presence (XEP-0045 Section 7.14) to guarantee room exit
        try {
            val conn = connectionManager.getRawConnection()
            if (conn != null && conn.isConnected) {
                val nick = (if (matchedKey != null) roomNicknames[matchedKey] else null)
                    ?: roomNicknames[roomJid]
                    ?: roomNicknames[bareJidStr]
                    ?: muc?.nickname?.toString()
                    ?: connectionManager.credentials.value.username
                if (nick.isNotBlank()) {
                    val fullRoomJid = JidCreate.entityFullFrom("$bareJidStr/$nick")
                    val unavailPresence = org.jivesoftware.smack.packet.PresenceBuilder.buildPresence()
                        .ofType(org.jivesoftware.smack.packet.Presence.Type.unavailable)
                        .to(fullRoomJid)
                        .build()
                    conn.sendStanza(unavailPresence)
                    Log.i(TAG, "Sent explicit unavailable presence to $fullRoomJid")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending explicit unavailable presence to $roomJid: ${e.message}")
        }

        // 3. Remove registered listeners and all case-insensitive variants of the room key
        val trimmedInput = roomJid.trim()
        val matchingActiveKeys = activeMucs.keys.filter {
            it.equals(trimmedInput, ignoreCase = true) || it.equals(bareJidStr, ignoreCase = true)
        }
        val matchingNickKeys = roomNicknames.keys.filter {
            it.equals(trimmedInput, ignoreCase = true) || it.equals(bareJidStr, ignoreCase = true)
        }
        val keysToRemove = buildSet {
            add(roomJid)
            add(trimmedInput)
            add(bareJidStr)
            add(bareJidStr.lowercase())
            if (matchedKey != null) add(matchedKey)
            addAll(matchingActiveKeys)
            addAll(matchingNickKeys)
        }
        detachMucListeners(keysToRemove, muc)
        for (key in keysToRemove) {
            val normKey = key.trim().lowercase()
            activeMucs.remove(key)
            activeMucConnections.remove(key)
            roomNicknames.remove(key)
            roomOccupantCapsCache.remove(key)
            roomOccupantPresenceCache.remove(key)
            roomOccupantRealJidCache.remove(key)
            roomKnownJoinedNicks.remove(key)
            initialJoinInProgress.remove(normKey)
            roomJoinedAtMs.remove(normKey)
            dirtyOccupantRooms.remove(normKey)
            updateJobs.remove(normKey)?.cancel()
        }
        _joinedRooms.value = activeMucs.keys.toSet()

        // 4. Remove room from occupants map
        val currentOccupants = _roomOccupants.value.toMutableMap()
        val occKeysToRemove = currentOccupants.keys.filter {
            it.equals(trimmedInput, ignoreCase = true) || it.equals(bareJidStr, ignoreCase = true)
        }
        occKeysToRemove.forEach { currentOccupants.remove(it) }
        currentOccupants.remove(roomJid)
        currentOccupants.remove(bareJidStr)
        if (matchedKey != null) currentOccupants.remove(matchedKey)
        _roomOccupants.value = currentOccupants

        // 5. Clear occupant caps cache for this room
        roomOccupantCapsCache.keys.filter {
            it.startsWith("$bareJidStr/", ignoreCase = true) || it.startsWith("$trimmedInput/", ignoreCase = true)
        }.forEach {
            roomOccupantCapsCache.remove(it)
        }

        Log.i(TAG, "Left room $roomJid successfully.")
        Result.success(Unit)
    }

    /**
     * Changes or updates the room topic / subject.
     */
    suspend fun changeSubject(roomJid: String, newTopic: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(
            IllegalStateException("Room $roomJid is not joined.")
        )
        try {
            muc.changeSubject(newTopic)
            _topicUpdates.tryEmit(Pair(roomJid, newTopic))
            Result.success(Unit)
        } catch (e: org.jivesoftware.smack.SmackException.NoResponseException) {
            Log.w(TAG, "Timeout waiting for subject change confirmation for $roomJid, assuming it might have succeeded: ${e.message}")
            // Even on timeout, we can assume the request was sent; subject updates will be received via listeners if it succeeds
            _topicUpdates.tryEmit(Pair(roomJid, newTopic))
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to change room subject for $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Returns the live confirmed nickname for a joined room, if available.
     */
    fun getRoomNickname(roomJid: String): String? {
        val bare = roomJid.trim().substringBefore("/")
        val norm = bare.lowercase()
        val muc = getMultiUserChat(roomJid)
        return muc?.nickname?.toString()?.takeIf { it.isNotBlank() }
            ?: roomNicknames[norm]?.takeIf { it.isNotBlank() }
            ?: roomNicknames[bare]?.takeIf { it.isNotBlank() }
            ?: roomNicknames[roomJid]?.takeIf { it.isNotBlank() }
    }

    private fun isSelfModeratorInRoom(muc: MultiUserChat, normRoomJid: String, roomJid: String): Boolean {
        val effectiveMyNick = getRoomNickname(roomJid)
            ?: muc.nickname?.toString()?.takeIf { it.isNotBlank() }
            ?: roomNicknames[normRoomJid]?.takeIf { it.isNotBlank() }
            ?: roomNicknames[roomJid]?.takeIf { it.isNotBlank() }
            ?: ""
        if (effectiveMyNick.isNotBlank()) {
            val myOcc = runCatching {
                val myFullJid = JidCreate.entityFullFrom(muc.room, Resourcepart.from(effectiveMyNick))
                muc.getOccupant(myFullJid)
            }.getOrNull()
            if (myOcc != null) {
                if (myOcc.role == MUCRole.moderator ||
                    myOcc.affiliation == MUCAffiliation.owner ||
                    myOcc.affiliation == MUCAffiliation.admin
                ) {
                    return true
                }
                return false
            }
        }
        val occupants = _roomOccupants.value[normRoomJid]
            ?: _roomOccupants.value.entries.firstOrNull { it.key.equals(normRoomJid, ignoreCase = true) }?.value
            ?: return false
        val me = occupants.firstOrNull {
            it.isMe || (effectiveMyNick.isNotBlank() && it.nickname.equals(effectiveMyNick, ignoreCase = true))
        } ?: return false
        return me.role == OccupantRole.OWNER ||
            me.role == OccupantRole.ADMIN ||
            me.role == OccupantRole.MODERATOR ||
            me.affiliation == OccupantAffiliation.OWNER ||
            me.affiliation == OccupantAffiliation.ADMIN
    }

    private fun migrateOccupantCachesOnRename(normRoomJid: String, oldNick: String, newNick: String) {
        roomOccupantPresenceCache[normRoomJid]?.let { presenceCache ->
            val oldLower = oldNick.lowercase()
            val newLower = newNick.lowercase()
            val prevPresence = if (oldLower != newLower) {
                presenceCache.remove(oldLower) ?: presenceCache.remove(oldNick)
            } else {
                presenceCache[oldLower] ?: presenceCache[oldNick]
            }
            if (prevPresence != null) {
                presenceCache[newLower] = prevPresence
            }
        }
        roomOccupantRealJidCache[normRoomJid]?.let { realJidCache ->
            val oldLower = oldNick.lowercase()
            val newLower = newNick.lowercase()
            val prevRealJid = if (oldLower != newLower) {
                realJidCache.remove(oldLower) ?: realJidCache.remove(oldNick)
            } else {
                realJidCache[oldLower] ?: realJidCache[oldNick]
            }
            if (prevRealJid != null) {
                realJidCache[newLower] = prevRealJid
            }
        }
        roomKnownJoinedNicks[normRoomJid]?.let { knownSet ->
            val oldLower = oldNick.lowercase()
            val newLower = newNick.lowercase()
            if (oldLower != newLower) {
                if (knownSet.remove(oldLower) || knownSet.remove(oldNick)) {
                    knownSet.add(newLower)
                }
            }
        }
        roomOccupantCapsCache[normRoomJid]?.let { capsCache ->
            val oldLower = oldNick.lowercase()
            val newLower = newNick.lowercase()
            val oldKey = if (capsCache.containsKey(oldLower)) {
                oldLower
            } else {
                capsCache.keys.firstOrNull { it.equals(oldNick, ignoreCase = true) }
            }
            if (oldKey != null && oldKey != newLower) {
                capsCache.remove(oldKey)?.let { cachedCaps ->
                    capsCache[newLower] = cachedCaps
                }
            }
        }
    }

    private fun setSmackMucNickname(muc: MultiUserChat, nick: Resourcepart) {
        try {
            val setNicknameMethod = MultiUserChat::class.java.getDeclaredMethod("setNickname", Resourcepart::class.java)
            setNicknameMethod.isAccessible = true
            setNicknameMethod.invoke(muc, nick)
            return
        } catch (e: Exception) {
            Log.w(TAG, "setSmackMucNickname: setNickname() reflection failed for ${muc.room}: ${e.message}")
        }
        try {
            val fullJid = JidCreate.entityFullFrom(muc.room, nick)
            val myRoomJidField = MultiUserChat::class.java.getDeclaredField("myRoomJid")
            myRoomJidField.isAccessible = true
            myRoomJidField.set(muc, fullJid)
        } catch (e: Exception) {
            Log.w(TAG, "setSmackMucNickname: myRoomJid reflection failed for ${muc.room}: ${e.message}")
        }
    }

    /**
     * Changes user nickname in a joined MUC room (XEP-0045 7.6).
     * Sends a presence stanza directly (like standard XMPP clients) instead of Smack 4.4.8's
     * blocking `muc.changeNickname()`, which holds `synchronized(muc)`, rejects valid responses
     * under strict exact-case filtering, and erroneously invokes `userHasLeft()` on status 303.
     */
    suspend fun changeNickname(roomJid: String, newNickname: String): Result<String> = withContext(Dispatchers.IO) {
        val strings = getCurrentStrings()
        val cleanNick = newNickname.trim()
        if (cleanNick.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException(strings.bookmarkNickEmptyError))
        }
        if (cleanNick.contains('/') || cleanNick.any { it.isISOControl() }) {
            return@withContext Result.failure(IllegalArgumentException(strings.nicknameInvalidError))
        }
        val conn = connectionManager.getRawConnection()
        if (conn == null || !conn.isConnected || !conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException(strings.nicknameNotAuthenticatedError))
        }
        val bareJidStr = roomJid.trim().substringBefore("/")
        val norm = bareJidStr.lowercase()
        val activeEntry = findActiveMucEntry(roomJid)
        val muc = getMultiUserChat(roomJid) ?: activeEntry?.let { (key, candidate) ->
            val trackedConn = activeMucConnections[key] ?: activeMucConnections[key.lowercase()]
            val hasKnownNick = !roomNicknames[norm].isNullOrBlank() ||
                !roomNicknames[bareJidStr].isNullOrBlank() ||
                !roomNicknames[roomJid].isNullOrBlank()
            if (trackedConn === conn && hasKnownNick) candidate else null
        } ?: return@withContext Result.failure(
            IllegalStateException("Room $roomJid is not joined.")
        )

        val nick = try {
            Resourcepart.from(cleanNick)
        } catch (e: org.jxmpp.stringprep.XmppStringprepException) {
            Log.w(TAG, "Invalid nickname '$cleanNick' for $roomJid: ${e.message}")
            return@withContext Result.failure(IllegalArgumentException(strings.nicknameInvalidError, e))
        }

        val bareJid = try {
            JidCreate.entityBareFrom(bareJidStr)
        } catch (e: Exception) {
            return@withContext Result.failure(IllegalArgumentException("Invalid room JID: $roomJid", e))
        }
        val targetFullJid = JidCreate.entityFullFrom(bareJid, nick)
        val oldNick = muc.nickname?.toString()?.takeIf { it.isNotBlank() }
            ?: roomNicknames[norm]?.takeIf { it.isNotBlank() }
            ?: roomNicknames[bareJidStr]?.takeIf { it.isNotBlank() }
            ?: roomNicknames[roomJid]?.takeIf { it.isNotBlank() }
        val oldNickPart = oldNick?.let {
            try { Resourcepart.from(it) } catch (_: Exception) { null }
        }
        val isCaseOnlyChange = oldNick != null && oldNick.equals(cleanNick, ignoreCase = true)
        val myBareJid = connectionManager.credentials.value.jid.trim().substringBefore("/").lowercase()
            .takeIf { it.contains("@") }
            ?: conn.user?.asBareJid()?.toString()?.lowercase()
        val wasNewNickOccupiedBefore = try {
            muc.occupants.any { occJid ->
                val occNick = occJid.resourceOrNull?.toString() ?: return@any false
                occNick.equals(cleanNick, ignoreCase = true) && !occNick.equals(oldNick, ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
        val reqId = UUID.randomUUID().toString()
        val outcome = kotlinx.coroutines.CompletableDeferred<Result<String>>()
        val self110 = org.jivesoftware.smackx.muc.packet.MUCUser.Status.PRESENCE_TO_SELF_110
        val newNick303 = org.jivesoftware.smackx.muc.packet.MUCUser.Status.NEW_NICKNAME_303

        val listener = org.jivesoftware.smack.StanzaListener { stanza ->
            val presence = stanza as? Presence ?: return@StanzaListener
            val from = presence.from ?: return@StanzaListener
            if (!from.asBareJid().toString().equals(bareJidStr, ignoreCase = true)) return@StanzaListener

            val fromNick = from.resourceOrNull?.toString()?.takeIf { it.isNotBlank() }
            val mucUser = org.jivesoftware.smackx.muc.packet.MUCUser.from(presence)
            val statusSet = mucUser?.status
            val isSelf110 = statusSet?.contains(self110) == true
            val itemBareJid = mucUser?.item?.jid?.asBareJid()?.toString()?.lowercase()
            val matchesMyRealJid = !myBareJid.isNullOrBlank() && !itemBareJid.isNullOrBlank() && itemBareJid == myBareJid
            val isDifferentRealUser = !myBareJid.isNullOrBlank() && !itemBareJid.isNullOrBlank() && itemBareJid != myBareJid

            when (presence.type) {
                Presence.Type.error -> {
                    val matchesReq = presence.stanzaId == reqId ||
                        fromNick.equals(cleanNick, ignoreCase = true) ||
                        (!oldNick.isNullOrBlank() && fromNick.equals(oldNick, ignoreCase = true)) ||
                        fromNick == null
                    if (matchesReq) {
                        val err = presence.error
                        val msg = if (err?.condition == StanzaError.Condition.conflict) {
                            strings.nicknameConflictError
                        } else {
                            val detail = err?.descriptiveText?.takeIf { it.isNotBlank() }
                            val cond = err?.condition?.toString().orEmpty()
                            when {
                                !detail.isNullOrBlank() -> detail
                                cond.isNotBlank() -> "Gagal mengganti nickname ($cond)."
                                else -> "Gagal mengganti nickname."
                            }
                        }
                        val ex = if (err != null) {
                            org.jivesoftware.smack.XMPPException.XMPPErrorException(presence, err)
                        } else {
                            IllegalStateException(msg)
                        }
                        outcome.complete(Result.failure(IllegalStateException(msg, ex)))
                    }
                }
                Presence.Type.unavailable -> {
                    val is303 = statusSet?.contains(newNick303) == true
                    val isMyOldNick = !oldNick.isNullOrBlank() && fromNick.equals(oldNick, ignoreCase = true)
                    if (is303 && (isSelf110 || isMyOldNick || matchesMyRealJid)) {
                        val serverNick = mucUser.item?.nick?.toString()?.takeIf { it.isNotBlank() } ?: cleanNick
                        outcome.complete(Result.success(serverNick))
                    }
                }
                Presence.Type.available -> {
                    if (isSelf110 || matchesMyRealJid) {
                        val confirmed = fromNick ?: cleanNick
                        if (!isCaseOnlyChange || confirmed != oldNick || presence.stanzaId == reqId) {
                            outcome.complete(Result.success(confirmed))
                        }
                    } else if (!wasNewNickOccupiedBefore && !isDifferentRealUser && fromNick != null) {
                        val nickMatches = if (isCaseOnlyChange) {
                            fromNick == cleanNick
                        } else {
                            fromNick.equals(cleanNick, ignoreCase = true)
                        }
                        if (nickMatches) {
                            outcome.complete(Result.success(fromNick))
                        }
                    }
                }
                else -> Unit
            }
        }
        val filter = org.jivesoftware.smack.filter.StanzaTypeFilter(Presence::class.java)
        var preShiftedNick = false
        try {
            // Prevent Smack 4.4.8's MultiUserChat$3 from invoking userHasLeft() on our own
            // 303 unavailable presence when renaming to an unoccupied nickname.
            if (!wasNewNickOccupiedBefore && muc.isJoined) {
                setSmackMucNickname(muc, nick)
                preShiftedNick = true
            }

            conn.addSyncStanzaListener(listener, filter)

            val activePresence = connectionManager.currentUserPresence().let {
                if (it == UserPresence.OFFLINE) UserPresence.ONLINE else it
            }
            val presenceBuilder = conn.stanzaFactory.buildPresenceStanza()
            presenceBuilder.to(targetFullJid)
            connectionManager.applyPresenceExtensions(
                builder = presenceBuilder,
                connection = conn,
                userPresence = activePresence,
                statusMessage = connectionManager.currentStatusMessage()
            )
            val presenceStanza = presenceBuilder.build().apply {
                stanzaId = reqId
            }
            Log.i(TAG, "Sending XEP-0045 nickname change in $bareJidStr: '$oldNick' -> '$cleanNick' (occupiedBefore=$wasNewNickOccupiedBefore, id=$reqId)")
            conn.sendStanza(presenceStanza)

            val result = withTimeoutOrNull(8_000L) {
                outcome.await()
            } ?: run {
                // Before failing on timeout, check whether the room already reflects our new nickname.
                val liveNow = roomNicknames[norm]?.takeIf { it.isNotBlank() }
                val nickPresentNow = try {
                    muc.occupants.any { occJid ->
                        val occNick = occJid.resourceOrNull?.toString() ?: return@any false
                        val matches = if (isCaseOnlyChange) occNick == cleanNick else occNick.equals(cleanNick, ignoreCase = true)
                        if (!matches) return@any false
                        if (!wasNewNickOccupiedBefore) true
                        else {
                            val occReal = muc.getOccupant(occJid)?.jid?.asBareJid()?.toString()?.lowercase()
                            !myBareJid.isNullOrBlank() && occReal == myBareJid
                        }
                    }
                } catch (_: Exception) {
                    false
                }
                when {
                    liveNow != null && liveNow.equals(cleanNick, ignoreCase = true) -> Result.success(liveNow)
                    nickPresentNow -> Result.success(cleanNick)
                    else -> Result.failure(
                        IllegalStateException("Server tidak merespons perubahan nickname tepat waktu (timeout).")
                    )
                }
            }

            if (result.isSuccess) {
                val actualNick = result.getOrNull()?.takeIf { it.isNotBlank() } ?: cleanNick
                val actualPart = try { Resourcepart.from(actualNick) } catch (_: Exception) { nick }
                setSmackMucNickname(muc, actualPart)
                roomNicknames[roomJid] = actualNick
                roomNicknames[bareJidStr] = actualNick
                roomNicknames[norm] = actualNick
                if (!oldNick.isNullOrBlank() && oldNick != actualNick) {
                    migrateOccupantCachesOnRename(norm, oldNick, actualNick)
                }
                updateOccupantsForRoom(bareJidStr, muc)
                _selfNicknameUpdates.tryEmit(Pair(norm, actualNick))
                Log.i(TAG, "Nickname changed in $bareJidStr: '$oldNick' -> '$actualNick'")
                Result.success(actualNick)
            } else {
                if (preShiftedNick && oldNickPart != null) {
                    setSmackMucNickname(muc, oldNickPart)
                }
                val errMsg = result.exceptionOrNull()?.message
                Log.w(TAG, "Nickname change rejected/failed in $bareJidStr for '$cleanNick': $errMsg")
                result
            }
        } catch (e: Exception) {
            if (preShiftedNick && oldNickPart != null) {
                setSmackMucNickname(muc, oldNickPart)
            }
            Log.e(TAG, "Failed to change nickname in $roomJid to '$cleanNick': ${e.message}", e)
            Result.failure(e)
        } finally {
            conn.removeSyncStanzaListener(listener)
        }
    }

    /**
     * Sends a groupchat message to all participants in the MUC room.
     */
    suspend fun sendMessage(
        roomJid: String,
        body: String,
        stanzaId: String? = null,
        oobUrl: String? = null,
        replyToMessageId: String? = null,
        replyToTargetJid: String? = null,
        replyFallbackEnd: Int? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(
            IllegalStateException("Ruangan $roomJid belum dimasuki / tidak aktif.")
        )
        try {
            val message = muc.createMessage().apply {
                this.body = body
                if (!stanzaId.isNullOrBlank()) {
                    this.stanzaId = stanzaId
                }
                if (!oobUrl.isNullOrBlank()) {
                    addExtension(
                        org.jivesoftware.smack.packet.StandardExtensionElement
                            .builder("x", "jabber:x:oob")
                            .addElement("url", oobUrl.trim())
                            .build()
                    )
                }
                Xep0461ReplyHelper.attachReplyExtensions(
                    message = this,
                    replyToMessageId = replyToMessageId,
                    replyToTargetJid = replyToTargetJid,
                    fallbackEndCodePoints = replyFallbackEnd
                )
                addExtension(
                    org.jivesoftware.smack.packet.StandardExtensionElement
                        .builder("active", Xep0085ChatStateManager.NS_CHATSTATES)
                        .build()
                )
                org.jivesoftware.smackx.receipts.DeliveryReceiptRequest.addTo(this)
            }
            muc.sendMessage(message)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send message to $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * XEP-0308: Sends a Last Message Correction (`<replace xmlns='urn:xmpp:message-correct:0' id='...'/>`) to a MUC room.
     */
    suspend fun sendMessageCorrection(
        roomJid: String,
        targetMessageId: String,
        newBody: String,
        newStanzaId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(
            IllegalStateException("Ruangan $roomJid belum dimasuki / tidak aktif.")
        )
        try {
            val message = muc.createMessage().apply {
                this.body = newBody
                this.stanzaId = newStanzaId
                addExtension(
                    org.jivesoftware.smack.packet.StandardExtensionElement
                        .builder("replace", MucMessageListener.NS_MESSAGE_CORRECT)
                        .addAttribute("id", targetMessageId)
                        .build()
                )
                addExtension(
                    org.jivesoftware.smack.packet.StandardExtensionElement
                        .builder("active", Xep0085ChatStateManager.NS_CHATSTATES)
                        .build()
                )
            }
            muc.sendMessage(message)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send XEP-0308 correction to $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Sends a private whisper message to a specific occupant inside the MUC room (XEP-0045 7.5).
     */
    suspend fun sendWhisper(
        roomJid: String,
        targetNickname: String,
        body: String,
        stanzaId: String? = null,
        oobUrl: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("No active XMPP connection."))

        try {
            val targetFullJid: EntityFullJid = JidCreate.entityFullFrom("$roomJid/$targetNickname")
            val message = Message(targetFullJid, Message.Type.chat).apply {
                this.body = body
                if (!stanzaId.isNullOrBlank()) {
                    setStanzaId(stanzaId)
                }
                if (!oobUrl.isNullOrBlank() && oobUrl.startsWith("http", ignoreCase = true)) {
                    addExtension(
                        org.jivesoftware.smack.packet.StandardExtensionElement
                            .builder("x", "jabber:x:oob")
                            .addElement("url", oobUrl)
                            .build()
                    )
                }
                addExtension(
                    org.jivesoftware.smack.packet.StandardExtensionElement
                        .builder("active", Xep0085ChatStateManager.NS_CHATSTATES)
                        .build()
                )
                org.jivesoftware.smackx.receipts.DeliveryReceiptRequest.addTo(this)
            }
            conn.sendStanza(message)
            Log.d(TAG, "Sent whisper to $targetNickname in $roomJid: $body")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send whisper to $targetNickname in $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Broadcasts updated presence to all active joined MUC rooms.
     */
    suspend fun updatePresenceInRooms(
        presence: UserPresence,
        statusMessage: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
        if (conn == null || !conn.isAuthenticated) {
            return@withContext Result.success(Unit)
        }

        try {
            val sentRooms = HashSet<String>()
            for ((roomJid, muc) in activeMucs) {
                val norm = roomJid.trim().lowercase()
                if (!sentRooms.add(norm)) continue
                if (isMucValidForCurrentSession(roomJid, muc)) {
                    val nick = roomNicknames[norm] ?: roomNicknames[roomJid] ?: conn.user?.resourceOrEmpty?.toString() ?: connectionManager.credentials.value.username.ifBlank { "User" }
                    val roomFullJid = JidCreate.entityFullFrom("$roomJid/$nick")
                    val pres = connectionManager.buildUnifiedPresence(
                        connection = conn,
                        userPresence = presence,
                        statusMessage = statusMessage,
                        to = roomFullJid
                    )
                    conn.sendStanza(pres)
                    Log.d(TAG, "Broadcasted presence to MUC room $roomJid: $presence")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed updating presence in MUC rooms: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Queries detailed room information from the server (subject, occupants count, etc.).
     */
    suspend fun getRoomInfo(roomJid: String): Result<RoomInfo> = withContext(Dispatchers.IO) {
        try {
            val smackMucManager = getSmackMucManager()
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            val info = smackMucManager.getRoomInfo(bareJid)
            Result.success(info)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get room info for $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Fetches the full existing XEP-0045 muc#owner configuration form from the server
     * (falling back gracefully to disco#info when the user is not an owner).
     */
    suspend fun getRoomConfiguration(roomJid: String): Result<RoomServerConfig> = withContext(Dispatchers.IO) {
        try {
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            val info: RoomInfo? = runCatching { getSmackMucManager().getRoomInfo(bareJid) }.getOrNull()
            val muc = getOrCreateMultiUserChat(roomJid)

            if (muc != null) {
                try {
                    val configForm = muc.configurationForm
                    val fields = configForm.dataForm.fields

                    fun findField(vararg names: String) = fields.firstOrNull { field ->
                        names.any { it.equals(field.fieldName, ignoreCase = true) }
                    }

                    fun strValue(vararg names: String): String? =
                        findField(*names)?.firstValue?.toString()?.trim()

                    fun boolValue(vararg names: String, default: Boolean): Boolean {
                        val raw = strValue(*names)?.lowercase() ?: return default
                        return when (raw) {
                            "1", "true", "yes" -> true
                            "0", "false", "no" -> false
                            else -> default
                        }
                    }

                    val maxUsersRaw = strValue("muc#roomconfig_maxusers")
                    val parsedMaxUsers = when {
                        maxUsersRaw.isNullOrBlank() -> 0
                        maxUsersRaw.equals("none", ignoreCase = true) -> 0
                        maxUsersRaw.equals("unlimited", ignoreCase = true) -> 0
                        else -> maxUsersRaw.toIntOrNull() ?: 0
                    }

                    val rawWhois = strValue("muc#roomconfig_whois")?.lowercase()
                    val parsedWhois = when (rawWhois) {
                        "moderators", "anyone" -> rawWhois
                        else -> "anyone"
                    }

                    val passwordProtected = boolValue(
                        "muc#roomconfig_passwordprotectedroom",
                        default = info?.isPasswordProtected ?: false
                    )
                    val secret = if (passwordProtected) {
                        strValue("muc#roomconfig_roomsecret").orEmpty()
                    } else {
                        ""
                    }

                    return@withContext Result.success(
                        RoomServerConfig(
                            roomJid = bareJid.toString(),
                            roomName = strValue("muc#roomconfig_roomname")?.takeIf { it.isNotBlank() }
                                ?: info?.name?.takeIf { it.isNotBlank() }
                                ?: "",
                            description = strValue("muc#roomconfig_roomdesc")
                                ?: info?.description
                                ?: "",
                            subject = strValue("muc#roomconfig_roomsubject")?.takeIf { it.isNotBlank() }
                                ?: info?.subject
                                ?: "",
                            isPersistent = boolValue(
                                "muc#roomconfig_persistentroom",
                                default = info?.isPersistent ?: true
                            ),
                            isPublic = boolValue("muc#roomconfig_publicroom", default = true),
                            isMembersOnly = boolValue(
                                "muc#roomconfig_membersonly",
                                default = info?.isMembersOnly ?: false
                            ),
                            isModerated = boolValue(
                                "muc#roomconfig_moderatedroom",
                                default = info?.isModerated ?: false
                            ),
                            allowSubjectChange = boolValue(
                                "muc#roomconfig_changesubject",
                                "x-muc#roomconfig_changesubject",
                                default = info?.isSubjectModifiable ?: true
                            ),
                            isPasswordProtected = passwordProtected,
                            password = secret,
                            maxUsers = parsedMaxUsers,
                            enableLogging = boolValue("muc#roomconfig_enablelogging", default = true),
                            allowInvites = boolValue("muc#roomconfig_allowinvites", default = true),
                            whois = parsedWhois,
                            loadedFromServerForm = true
                        )
                    )
                } catch (formErr: Exception) {
                    Log.w(TAG, "muc.configurationForm unavailable for $roomJid (${formErr.message}), using disco#info fallback")
                }
            }

            if (info != null) {
                return@withContext Result.success(
                    RoomServerConfig(
                        roomJid = bareJid.toString(),
                        roomName = info.name.orEmpty(),
                        description = info.description.orEmpty(),
                        subject = info.subject.orEmpty(),
                        isPersistent = info.isPersistent,
                        isPublic = true,
                        isMembersOnly = info.isMembersOnly,
                        isModerated = info.isModerated,
                        allowSubjectChange = info.isSubjectModifiable ?: true,
                        isPasswordProtected = info.isPasswordProtected,
                        password = "",
                        maxUsers = 0,
                        enableLogging = true,
                        allowInvites = true,
                        whois = "anyone",
                        loadedFromServerForm = false
                    )
                )
            }

            Result.failure(IllegalStateException("Konfigurasi ruangan $roomJid tidak dapat diambil."))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get room configuration for $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Discovers hosted public MUC rooms from a conference service domain.
     * Defaults to "conference.<domain>" if domain is not provided.
     */
    suspend fun discoverPublicRooms(
        mucServiceDomain: String? = null
    ): Result<List<PublicDirectoryRoom>> = withContext(Dispatchers.IO) {
        try {
            val smackMucManager = getSmackMucManager()
            val domain = mucServiceDomain?.trim() ?: run {
                val accountDomain = connectionManager.credentials.value.domain
                "conference.$accountDomain"
            }

            val domainBareJid = JidCreate.domainBareFrom(domain)
            val hostedRoomsMap = smackMucManager.getRoomsHostedBy(domainBareJid)

            val directoryRooms = hostedRoomsMap.values.map { hosted ->
                val jidStr = hosted.jid.toString()
                var occupantCount = 0
                var topic = ""
                try {
                    val info = smackMucManager.getRoomInfo(hosted.jid)
                    occupantCount = info.occupantsCount
                    topic = info.description ?: info.subject ?: ""
                } catch (e: Exception) {
                    // Ignore individual room info query failures
                }

                PublicDirectoryRoom(
                    jid = jidStr,
                    name = hosted.name ?: jidStr.substringBefore("@"),
                    description = topic.ifBlank { "Ruang obrolan publik di $domain" },
                    occupantsCount = occupantCount
                )
            }

            Log.i(TAG, "Discovered ${directoryRooms.size} hosted rooms on $domain")
            Result.success(directoryRooms)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to discover public rooms on $mucServiceDomain: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Applies real-time XEP-0402 PEP bookmark notifications to the in-memory state flow.
     */
    fun applyPepBookmarkUpdate(update: Xep0402BookmarksManager.BookmarkPepUpdate) {
        val currentMap = LinkedHashMap<String, BookmarkedConference>()
        _serverBookmarks.value.forEach { bm ->
            currentMap[bm.jid.toString().lowercase()] = bm
        }
        update.retractedJids.forEach { jid ->
            currentMap.remove(jid.trim().substringBefore("/").lowercase())
        }
        update.updated.forEach { bm ->
            currentMap[bm.jid.toString().lowercase()] = bm
        }
        _serverBookmarks.value = currentMap.values.toList()
    }

    private fun isXep0402UnsupportedError(err: Throwable?): Boolean {
        val cond = (err as? org.jivesoftware.smack.XMPPException.XMPPErrorException)?.stanzaError?.condition
        return cond == org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable ||
            cond == org.jivesoftware.smack.packet.StanzaError.Condition.feature_not_implemented
    }

    private fun fetchFreshXep0048Bookmarks(conn: org.jivesoftware.smack.XMPPConnection): org.jivesoftware.smackx.bookmarks.Bookmarks? {
        // Touch BookmarkManager to guarantee Bookmarks.Provider is registered with PrivateDataManager
        BookmarkManager.getBookmarkManager(conn)
        return runCatching {
            val pdm = org.jivesoftware.smackx.iqprivate.PrivateDataManager.getInstanceFor(conn)
            pdm.getPrivateData(
                org.jivesoftware.smackx.bookmarks.Bookmarks.ELEMENT,
                org.jivesoftware.smackx.bookmarks.Bookmarks.NAMESPACE
            ) as? org.jivesoftware.smackx.bookmarks.Bookmarks
        }.getOrNull()
    }

    /**
     * Fetches MUC bookmarks from the server, using XEP-0402 (PEP Native Bookmarks) natively
     * and falling back to XEP-0048 only when XEP-0402 is genuinely unsupported.
     */
    suspend fun fetchBookmarks(): Result<List<BookmarkedConference>> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("No active XMPP connection."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("User not authenticated."))
        }

        bookmarkMutex.withLock {
            try {
                val xep0402Support = Xep0402BookmarksManager.checkSupport(conn)
                if (xep0402Support.supported) {
                    val nativeRes = Xep0402BookmarksManager.fetchBookmarks(conn)
                    if (nativeRes.isSuccess) {
                        val nativeList = nativeRes.getOrDefault(emptyList())
                        if (nativeList.isNotEmpty() || xep0402Support.explicitXep0402) {
                            _serverBookmarks.value = nativeList
                            Log.i(TAG, "Successfully fetched ${nativeList.size} XEP-0402 native bookmarks from server.")
                            return@withContext Result.success(nativeList)
                        }
                    } else {
                        val err = nativeRes.exceptionOrNull()
                        val cond = (err as? org.jivesoftware.smack.XMPPException.XMPPErrorException)?.stanzaError?.condition
                        if (!isXep0402UnsupportedError(err)) {
                            Log.w(TAG, "XEP-0402 fetch failed cleanly without falling back to XEP-0048 ($cond): ${err?.message}")
                            return@withContext Result.failure(
                                err as? Exception ?: Exception(err?.message ?: "Failed to fetch XEP-0402 bookmarks", err)
                            )
                        }
                    }
                }

                val bookmarkManager = BookmarkManager.getBookmarkManager(conn)
                val freshPrivate = fetchFreshXep0048Bookmarks(conn)?.bookmarkedConferences?.toList()
                val bookmarks = freshPrivate ?: bookmarkManager.bookmarkedConferences
                _serverBookmarks.value = bookmarks
                Log.i(TAG, "Successfully fetched ${bookmarks.size} XEP-0048 bookmarks from server (fresh=${freshPrivate != null}).")
                Result.success(bookmarks)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to fetch bookmarks from server: ${t.message}", t)
                Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
            }
        }
    }

    /**
     * Saves a MUC room bookmark to the server using XEP-0402 (PEP Native Bookmarks) when supported,
     * falling back to XEP-0048 only when the server does not support XEP-0402.
     */
    suspend fun saveBookmark(
        roomJid: String,
        name: String,
        nickname: String? = null,
        password: String? = null,
        autoJoin: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("No active XMPP connection."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("User not authenticated."))
        }

        bookmarkMutex.withLock {
            try {
                val cleanJidStr = roomJid.substringBefore("/").trim()
                val bareJid = JidCreate.entityBareFrom(cleanJidStr)
                val nick = nickname?.trim()?.takeIf { it.isNotEmpty() }?.let { Resourcepart.from(it) }
                val pass = password?.trim()?.takeIf { it.isNotEmpty() }
                val bookmarkName = name.trim().ifEmpty { bareJid.localpartOrNull?.toString() ?: "Room" }

                val xep0402Support = Xep0402BookmarksManager.checkSupport(conn)
                if (xep0402Support.supported) {
                    val nativeRes = Xep0402BookmarksManager.saveBookmark(
                        conn = conn,
                        roomJid = bareJid,
                        name = bookmarkName,
                        autoJoin = autoJoin,
                        nick = nick,
                        password = pass
                    )
                    if (nativeRes.isSuccess) {
                        val updatedBm = Xep0402BookmarksManager.createBookmarkedConference(bookmarkName, bareJid, autoJoin, nick, pass)
                        applyPepBookmarkUpdate(
                            Xep0402BookmarksManager.BookmarkPepUpdate(
                                updated = listOf(updatedBm),
                                retractedJids = emptyList()
                            )
                        )
                        Log.i(TAG, "Successfully saved XEP-0402 bookmark for $cleanJidStr (autojoin=$autoJoin, hasCompat=${xep0402Support.hasCompat}).")
                        return@withContext Result.success(Unit)
                    } else {
                        val err = nativeRes.exceptionOrNull()
                        if (!isXep0402UnsupportedError(err)) {
                            Log.w(TAG, "XEP-0402 save failed cleanly without falling back to legacy XEP-0048 for $cleanJidStr: ${err?.message}")
                            return@withContext Result.failure(
                                err as? Exception ?: Exception(err?.message ?: "Failed to save XEP-0402 bookmark", err)
                            )
                        }
                    }
                }

                // Legacy XEP-0048 path (only when XEP-0402 is genuinely unsupported)
                val updatedBm = Xep0402BookmarksManager.createBookmarkedConference(bookmarkName, bareJid, autoJoin, nick, pass)
                val freshContainer = fetchFreshXep0048Bookmarks(conn)
                if (freshContainer != null) {
                    val existing = freshContainer.bookmarkedConferences.firstOrNull {
                        it.jid.toString().equals(cleanJidStr, ignoreCase = true)
                    }
                    if (existing != null) {
                        if (existing.isShared) {
                            return@withContext Result.failure(IllegalArgumentException("Cannot modify shared bookmark"))
                        }
                        freshContainer.removeBookmarkedConference(existing)
                    }
                    freshContainer.addBookmarkedConference(updatedBm)
                    org.jivesoftware.smackx.iqprivate.PrivateDataManager.getInstanceFor(conn).setPrivateData(freshContainer)
                    _serverBookmarks.value = freshContainer.bookmarkedConferences.toList()
                } else {
                    val bookmarkManager = BookmarkManager.getBookmarkManager(conn)
                    bookmarkManager.addBookmarkedConference(bookmarkName, bareJid, autoJoin, nick, pass)
                    runCatching { _serverBookmarks.value = bookmarkManager.bookmarkedConferences }
                }
                Log.i(TAG, "Successfully saved XEP-0048 bookmark for $cleanJidStr to server (autojoin=$autoJoin).")
                Result.success(Unit)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to save bookmark to server for $roomJid: ${t.message}", t)
                Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
            }
        }
    }

    /**
     * Removes a MUC room bookmark from the server using XEP-0402 (PEP Native Bookmarks) when supported,
     * falling back to XEP-0048 only when the server does not support XEP-0402.
     */
    suspend fun removeBookmark(roomJid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("No active XMPP connection."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("User not authenticated."))
        }

        bookmarkMutex.withLock {
            try {
                val cleanJidStr = roomJid.substringBefore("/").trim()
                val bareJid = JidCreate.entityBareFrom(cleanJidStr)
                val xep0402Support = Xep0402BookmarksManager.checkSupport(conn)
                if (xep0402Support.supported) {
                    val nativeRes = Xep0402BookmarksManager.removeBookmark(conn, bareJid)
                    if (nativeRes.isSuccess) {
                        applyPepBookmarkUpdate(
                            Xep0402BookmarksManager.BookmarkPepUpdate(
                                updated = emptyList(),
                                retractedJids = listOf(cleanJidStr)
                            )
                        )
                        Log.i(TAG, "Successfully removed XEP-0402 bookmark for $cleanJidStr from server.")
                        return@withContext Result.success(Unit)
                    } else {
                        val err = nativeRes.exceptionOrNull()
                        if (!isXep0402UnsupportedError(err)) {
                            Log.w(TAG, "XEP-0402 remove failed cleanly without falling back to legacy XEP-0048 for $cleanJidStr: ${err?.message}")
                            return@withContext Result.failure(
                                err as? Exception ?: Exception(err?.message ?: "Failed to remove XEP-0402 bookmark", err)
                            )
                        }
                    }
                }

                // Legacy XEP-0048 path (only when XEP-0402 is genuinely unsupported)
                val freshContainer = fetchFreshXep0048Bookmarks(conn)
                if (freshContainer != null) {
                    val existing = freshContainer.bookmarkedConferences.firstOrNull {
                        it.jid.toString().equals(cleanJidStr, ignoreCase = true)
                    }
                    if (existing != null) {
                        if (existing.isShared) {
                            return@withContext Result.failure(IllegalArgumentException("Conference is shared and can't be removed"))
                        }
                        freshContainer.removeBookmarkedConference(existing)
                        org.jivesoftware.smackx.iqprivate.PrivateDataManager.getInstanceFor(conn).setPrivateData(freshContainer)
                    }
                    _serverBookmarks.value = freshContainer.bookmarkedConferences.toList()
                } else {
                    val bookmarkManager = BookmarkManager.getBookmarkManager(conn)
                    bookmarkManager.removeBookmarkedConference(bareJid)
                    runCatching { _serverBookmarks.value = bookmarkManager.bookmarkedConferences }
                }
                Log.i(TAG, "Successfully removed XEP-0048 bookmark for $cleanJidStr from server.")
                Result.success(Unit)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to remove bookmark from server for $roomJid: ${t.message}", t)
                Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
            }
        }
    }

    /**
     * Leaves all active MUC rooms gracefully.
     */
    suspend fun leaveAllRooms() = withContext(Dispatchers.IO) {
        for ((jid, muc) in activeMucs) {
            try {
                if (muc.isJoined) {
                    muc.leave()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error leaving room $jid during teardown: ${e.message}")
            }
        }
        updateJobs.values.forEach { it.cancel() }
        updateJobs.clear()
        dirtyOccupantRooms.clear()
        initialJoinInProgress.clear()
        roomJoinedAtMs.clear()
        activeMucs.clear()
        activeMucConnections.clear()
        roomNicknames.clear()
        roomMessageListeners.clear()
        roomParticipantListeners.clear()
        roomSubjectListeners.clear()
        roomPresenceListeners.clear()
        joinHistoryCounts.clear()
        _joinedRooms.value = emptySet()
        _roomOccupants.value = emptyMap()
        _serverBookmarks.value = emptyList()
        roomOccupantPresenceCache.clear()
        roomOccupantCapsCache.clear()
        roomOccupantRealJidCache.clear()
        roomKnownJoinedNicks.clear()
    }

    /**
     * Clears cached server bookmarks.
     */
    fun clearServerBookmarks() {
        _serverBookmarks.value = emptyList()
    }

    private fun resetSmackMucLocalState(muc: MultiUserChat) {
        try {
            val userHasLeftMethod = MultiUserChat::class.java.getDeclaredMethod("userHasLeft")
            userHasLeftMethod.isAccessible = true
            userHasLeftMethod.invoke(muc)
            Log.i(TAG, "resetSmackMucLocalState: invoked userHasLeft() for ${muc.room}")
            return
        } catch (e: Exception) {
            Log.w(TAG, "resetSmackMucLocalState: userHasLeft() reflection failed for ${muc.room}: ${e.message}")
        }
        try {
            val myRoomJidField = MultiUserChat::class.java.getDeclaredField("myRoomJid")
            myRoomJidField.isAccessible = true
            myRoomJidField.set(muc, null)
            Log.i(TAG, "resetSmackMucLocalState: cleared myRoomJid field for ${muc.room}")
            return
        } catch (e: Exception) {
            Log.w(TAG, "resetSmackMucLocalState: myRoomJid reflection failed for ${muc.room}: ${e.message}")
        }
        try {
            Log.w(TAG, "resetSmackMucLocalState: falling back to muc.leave() for ${muc.room}")
            muc.leave()
        } catch (_: Exception) {
        }
    }

    /**
     * Clears only UI-visible occupant lists and presence/caps caches on connection drop,
     * preserving active MUC session tracking and listeners so XEP-0198 resumption stays intact.
     */
    fun clearAllOccupantsAndCache() {
        updateJobs.values.forEach { it.cancel() }
        updateJobs.clear()
        dirtyOccupantRooms.clear()
        _roomOccupants.value = emptyMap()
        roomOccupantPresenceCache.clear()
        roomOccupantCapsCache.clear()
        roomOccupantRealJidCache.clear()
        roomKnownJoinedNicks.clear()
        Log.i(TAG, "Cleared MUC UI occupants and caches (active MUC session & listeners preserved for resumption).")
    }

    /**
     * Full MUC session reset invoked when starting a fresh non-resumed session or replacing the connection.
     * Clears activeMucs, activeMucConnections, listeners, updateJobs, and stale Smack local state while preserving roomNicknames.
     */
    fun resetMucSession() {
        Log.i(
            TAG,
            "Resetting full MUC session (activeMucs=${activeMucs.size}, activeConns=${activeMucConnections.size}, preservedNicknames=${roomNicknames.size})."
        )
        updateJobs.values.forEach { it.cancel() }
        updateJobs.clear()
        dirtyOccupantRooms.clear()
        initialJoinInProgress.clear()
        roomJoinedAtMs.clear()

        val mucSnapshot = activeMucs.toMap()
        val connSnapshot = activeMucConnections.toMap()
        val allKeys = (mucSnapshot.keys + roomMessageListeners.keys + roomParticipantListeners.keys +
            roomSubjectListeners.keys + roomPresenceListeners.keys).toSet()

        for (key in allKeys) {
            val muc = mucSnapshot[key] ?: mucSnapshot[key.lowercase()]
            val conn = connSnapshot[key] ?: connSnapshot[key.lowercase()] ?: connectionManager.getRawConnection()
            roomMessageListeners.remove(key)?.forEach { listener ->
                try { muc?.removeMessageListener(listener) } catch (_: Exception) {}
            }
            roomParticipantListeners.remove(key)?.forEach { listener ->
                try { muc?.removeParticipantStatusListener(listener) } catch (_: Exception) {}
            }
            roomSubjectListeners.remove(key)?.forEach { listener ->
                try { muc?.removeSubjectUpdatedListener(listener) } catch (_: Exception) {}
            }
            roomPresenceListeners.remove(key)?.forEach { listener ->
                try { conn?.removeAsyncStanzaListener(listener) } catch (_: Exception) {}
                try { connectionManager.getRawConnection()?.removeAsyncStanzaListener(listener) } catch (_: Exception) {}
            }
        }

        mucSnapshot.values.distinct().forEach { muc ->
            if (muc.isJoined) {
                resetSmackMucLocalState(muc)
            }
        }

        activeMucs.clear()
        activeMucConnections.clear()
        joinHistoryCounts.clear()
        _joinedRooms.value = emptySet()
        _roomOccupants.value = emptyMap()
        roomOccupantPresenceCache.clear()
        roomOccupantCapsCache.clear()
        roomOccupantRealJidCache.clear()
        roomKnownJoinedNicks.clear()
    }

    private fun findActiveMucEntry(roomJid: String): Pair<String, MultiUserChat>? {
        val trimmed = roomJid.trim()
        val norm = trimmed.lowercase()
        activeMucs[norm]?.let { return norm to it }
        activeMucs[trimmed]?.let { return trimmed to it }
        return activeMucs.entries.firstOrNull { it.key.equals(trimmed, ignoreCase = true) }
            ?.let { it.key to it.value }
    }

    private fun isMucValidForCurrentSession(key: String, muc: MultiUserChat): Boolean {
        val currentConn = connectionManager.getRawConnection() ?: return false
        if (!currentConn.isConnected || !currentConn.isAuthenticated) return false
        val mucConn = activeMucConnections[key] ?: activeMucConnections[key.lowercase()]
        if (mucConn !== currentConn) return false
        return muc.isJoined
    }

    /**
     * Checks if a room JID is present in [activeMucs].
     */
    fun isRoomInActiveMucs(roomJid: String): Boolean {
        return findActiveMucEntry(roomJid) != null
    }

    /**
     * Returns the number of join-history messages received during the latest join of [roomJid].
     */
    fun getJoinHistoryCount(roomJid: String): Int {
        return joinHistoryCounts[roomJid.trim().lowercase()]?.get() ?: 0
    }

    /**
     * Checks if a room is currently joined on the active authenticated session.
     */
    fun isRoomJoined(roomJid: String): Boolean {
        val (key, muc) = findActiveMucEntry(roomJid) ?: return false
        return isMucValidForCurrentSession(key, muc)
    }

    /**
     * XEP-0410: MUC Self-Ping to verify whether our occupant session inside [roomJid] is still active on the server.
     * Clears stale local MUC tracking immediately when the server reports `item-not-found` or `not-acceptable`.
     */
    suspend fun performMucSelfPing(roomJid: String): SelfPingOutcome = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection() ?: return@withContext SelfPingOutcome.INDETERMINATE
        if (!conn.isConnected || !conn.isAuthenticated) return@withContext SelfPingOutcome.INDETERMINATE

        val bareRoom = roomJid.trim().substringBefore("/")
        val norm = bareRoom.lowercase()
        val entry = findActiveMucEntry(bareRoom) ?: return@withContext SelfPingOutcome.NOT_IN_ROOM
        val nick = getRoomNickname(bareRoom)
            ?: conn.user?.resourceOrNull?.toString()
            ?: return@withContext SelfPingOutcome.NOT_IN_ROOM

        val fullOccupantJid = try {
            JidCreate.entityFullFrom("$bareRoom/$nick")
        } catch (_: Exception) {
            return@withContext SelfPingOutcome.INDETERMINATE
        }

        return@withContext try {
            val ping = org.jivesoftware.smackx.ping.packet.Ping(fullOccupantJid)
            withTimeoutOrNull(8_000L) {
                conn.sendIqRequestAndWaitForResponse<org.jivesoftware.smack.packet.IQ>(ping)
            } ?: return@withContext SelfPingOutcome.INDETERMINATE
            SelfPingOutcome.JOINED
        } catch (e: org.jivesoftware.smack.XMPPException.XMPPErrorException) {
            val outcome = classifyMucSelfPingCondition(e.stanzaError?.condition)
            Log.i(TAG, "XEP-0410 Self-Ping for $fullOccupantJid -> error=${e.stanzaError?.condition}, outcome=$outcome")
            if (outcome == SelfPingOutcome.NOT_IN_ROOM) {
                val muc = entry.second
                runCatching { resetSmackMucLocalState(muc) }
                val keysToRemove = setOf(roomJid.trim(), bareRoom, norm, entry.first)
                detachMucListeners(keysToRemove, muc)
                keysToRemove.forEach {
                    activeMucs.remove(it)
                    activeMucConnections.remove(it)
                }
                _joinedRooms.value = activeMucs.keys.toSet()
            }
            outcome
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "XEP-0410 Self-Ping indeterminate for $fullOccupantJid: ${e.message}")
            SelfPingOutcome.INDETERMINATE
        }
    }

    /**
     * Checks via XEP-0313/XEP-0030 whether the MUC room supports MAM.
     */
    suspend fun isMucMamSupported(roomJid: String): Boolean = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection() ?: return@withContext false
        if (!conn.isConnected || !conn.isAuthenticated) return@withContext false
        try {
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            val mamManager = MamManager.getInstanceFor(conn, bareJid)
            withTimeoutOrNull(5_000L) {
                mamManager.isSupported
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "isMucMamSupported check failed for $roomJid: ${e.message}")
            false
        }
    }

    /**
     * Checks via XEP-0313/XEP-0030 whether the current user's home XMPP server supports personal MAM.
     */
    suspend fun isPersonalMamSupported(): Boolean = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection() ?: return@withContext false
        if (!conn.isConnected || !conn.isAuthenticated) return@withContext false
        val cacheKey = "${System.identityHashCode(conn)}_${conn.user?.asBareJid()}"
        personalMamSupportCache[cacheKey]?.let { return@withContext it }
        val supported = try {
            val mamManager = MamManager.getInstanceFor(conn)
            withTimeoutOrNull(5_000L) {
                mamManager.isSupported
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "isPersonalMamSupported check failed: ${e.message}")
            false
        }
        personalMamSupportCache[cacheKey] = supported
        supported
    }

    /**
     * Retrieves the active [MultiUserChat] instance for a room on the current session, or null if not joined.
     */
    fun getMultiUserChat(roomJid: String): MultiUserChat? {
        val (key, muc) = findActiveMucEntry(roomJid) ?: return null
        return if (isMucValidForCurrentSession(key, muc)) muc else null
    }

    /**
     * Retrieves an active [MultiUserChat] or instantiates a new handle for background/admin management without requiring room presence.
     */
    fun getOrCreateMultiUserChat(roomJid: String): MultiUserChat? {
        val active = getMultiUserChat(roomJid)
        if (active != null) return active
        return try {
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            getSmackMucManager().getMultiUserChat(bareJid)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting MultiUserChat for $roomJid: ${e.message}")
            null
        }
    }

    /**
     * Returns current cached occupant list for a room.
     */
    fun getOccupants(roomJid: String): List<RoomOccupant> {
        val norm = roomJid.trim().lowercase()
        return _roomOccupants.value[norm] ?: _roomOccupants.value[roomJid] ?: _roomOccupants.value.entries.firstOrNull { it.key.equals(roomJid.trim(), ignoreCase = true) }?.value ?: emptyList()
    }

    /**
     * Queries whether a MUC room is members-only via XEP-0045 RoomInfo (with a short timeout).
     * Returns null if the room info cannot be determined right now.
     */
    suspend fun isRoomMembersOnly(roomJid: String): Boolean? = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection() ?: return@withContext null
        if (!conn.isAuthenticated) return@withContext null
        val cleanRoom = roomJid.trim().substringBefore("/")
        if (!Xep0249DirectInviteManager.isValidBareJid(cleanRoom)) return@withContext null
        kotlinx.coroutines.withTimeoutOrNull(3_000L) {
            runCatching {
                val bareJid = JidCreate.entityBareFrom(cleanRoom)
                getSmackMucManager().getRoomInfo(bareJid).isMembersOnly
            }.getOrNull()
        }
    }

    /**
     * Sends an XEP-0045 §7.8 mediated MUC invitation via the room service so members-only
     * rooms can automatically grant membership and enforce room invite permissions.
     */
    suspend fun sendMediatedInvite(
        roomJid: String,
        targetJid: String,
        reason: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection unavailable."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("XMPP session is not authenticated."))
        }
        val cleanRoom = roomJid.trim().substringBefore("/")
        val cleanTarget = targetJid.trim().substringBefore("/")
        if (!Xep0249DirectInviteManager.isValidBareJid(cleanTarget) ||
            !Xep0249DirectInviteManager.isValidBareJid(cleanRoom)
        ) {
            return@withContext Result.failure(IllegalArgumentException("JID target atau JID room tidak valid."))
        }
        val myBare = conn.user?.asBareJid()?.toString()
        if (myBare != null && cleanTarget.equals(myBare, ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Tidak dapat mengundang akun sendiri."))
        }
        val muc = getMultiUserChat(cleanRoom)
            ?: return@withContext Result.failure(IllegalStateException("Anda belum bergabung di room ini."))
        if (!muc.isJoined) {
            return@withContext Result.failure(IllegalStateException("Anda belum bergabung di room ini."))
        }
        return@withContext try {
            val targetBare = JidCreate.entityBareFrom(cleanTarget)
            muc.invite(targetBare, reason?.trim()?.takeIf { it.isNotBlank() })
            Log.i(TAG, "Sent XEP-0045 mediated MUC invite for $cleanRoom to $cleanTarget")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending XEP-0045 mediated invite for $cleanRoom to $cleanTarget: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Returns the current live subject/topic of a joined MUC room if known.
     */
    fun getRoomSubject(roomJid: String): String? {
        return try {
            getMultiUserChat(roomJid)?.subject?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Attaches a [MessageListener] implementation to a joined MUC room.
     *
     * @param roomJid Room bare JID
     * @param listener The MessageListener instance
     * @return true if successfully attached to the room
     */
    fun addMessageListener(roomJid: String, listener: MessageListener): Boolean {
        val muc = getMultiUserChat(roomJid) ?: return false
        val success = muc.addMessageListener(listener)
        if (success) {
            roomMessageListeners.getOrPut(roomJid) { mutableListOf() }.add(listener)
        }
        return success
    }

    /**
     * Detaches a [MessageListener] from a joined MUC room.
     */
    fun removeMessageListener(roomJid: String, listener: MessageListener): Boolean {
        val muc = getMultiUserChat(roomJid) ?: return false
        val success = muc.removeMessageListener(listener)
        roomMessageListeners[roomJid]?.remove(listener)
        roomMessageListeners[roomJid.trim().lowercase()]?.remove(listener)
        return success
    }

    /**
     * Grants moderator role to a user in the room.
     */
    suspend fun grantModerator(roomJid: String, nickname: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room not joined"))
        try {
            muc.grantModerator(Resourcepart.from(nickname))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Revokes moderator role from a user in the room.
     */
    suspend fun revokeModerator(roomJid: String, nickname: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room not joined"))
        try {
            muc.revokeModerator(Resourcepart.from(nickname))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Grants membership affiliation to a user or domain JID.
     */
    suspend fun grantMembership(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.grantMembership(parseMucAffiliationJid(jid))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Revokes membership affiliation from a user or domain JID.
     */
    suspend fun revokeMembership(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.revokeMembership(parseMucAffiliationJid(jid))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Grants admin affiliation to a user or domain JID.
     */
    suspend fun grantAdmin(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.grantAdmin(parseMucAffiliationJid(jid))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Revokes admin affiliation from a user or domain JID.
     */
    suspend fun revokeAdmin(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.revokeAdmin(listOf(parseMucAffiliationJid(jid)))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Bans a user bare JID or an entire server/domain JID from the room (XEP-0045 outcast).
     */
    suspend fun banUser(roomJid: String, jid: String, reason: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.banUser(parseMucAffiliationJid(jid), reason)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Kicks a user from the room.
     */
    suspend fun kickParticipant(roomJid: String, nickname: String, reason: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room not joined"))
        try {
            muc.kickParticipant(Resourcepart.from(nickname), reason)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Grants owner affiliation to a user or domain JID.
     */
    suspend fun grantOwnership(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.grantOwnership(parseMucAffiliationJid(jid))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Revokes owner affiliation from a user or domain JID.
     */
    suspend fun revokeOwnership(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            muc.revokeOwnership(parseMucAffiliationJid(jid))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Grants voice role to a visitor (makes participant).
     */
    suspend fun grantVoice(roomJid: String, nickname: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room not joined"))
        try {
            muc.grantVoice(Resourcepart.from(nickname))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Revokes voice role from a participant (makes visitor).
     */
    suspend fun revokeVoice(roomJid: String, nickname: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room not joined"))
        try {
            muc.revokeVoice(Resourcepart.from(nickname))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sets a user or domain's affiliation to none by revoking ownership, admin, and membership/outcast status.
     */
    suspend fun grantNone(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            val targetJid = parseMucAffiliationJid(jid)
            var lastError: Exception? = null
            var anySuccess = false
            try { muc.revokeOwnership(targetJid); anySuccess = true } catch (e: Exception) { lastError = e }
            try { muc.revokeAdmin(listOf(targetJid)); anySuccess = true } catch (e: Exception) { lastError = e }
            try { muc.revokeMembership(targetJid); anySuccess = true } catch (e: Exception) { lastError = e }
            if (anySuccess) {
                Result.success(Unit)
            } else {
                Result.failure(lastError ?: IllegalStateException("Failed to reset affiliation"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Unbans a user bare JID or server/domain JID.
     */
    suspend fun unbanUser(roomJid: String, jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            val targetJid = parseMucAffiliationJid(jid)
            muc.revokeMembership(targetJid)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapMucAffiliates(
        roomJid: String,
        affiliationName: String,
        affiliates: Collection<org.jivesoftware.smackx.muc.Affiliate>
    ): List<com.ndregil.inchat.data.model.MucAffiliate> {
        val liveOccupants = getOccupants(roomJid)
        return affiliates.map { affiliate ->
            enrichMucAffiliateEntry(
                roomJid = roomJid,
                affiliationName = affiliationName,
                rawJid = affiliate.jid?.toString(),
                rawNick = affiliate.nick?.toString(),
                rawRole = affiliate.role?.toString(),
                liveOccupants = liveOccupants
            )
        }
    }

    /**
     * Fetches owner affiliates list from room.
     */
    suspend fun getOwners(roomJid: String): Result<List<com.ndregil.inchat.data.model.MucAffiliate>> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            Result.success(mapMucAffiliates(roomJid, "owner", muc.owners))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches admin affiliates list from room.
     */
    suspend fun getAdmins(roomJid: String): Result<List<com.ndregil.inchat.data.model.MucAffiliate>> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            Result.success(mapMucAffiliates(roomJid, "admin", muc.admins))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches member affiliates list from room.
     */
    suspend fun getMembers(roomJid: String): Result<List<com.ndregil.inchat.data.model.MucAffiliate>> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            Result.success(mapMucAffiliates(roomJid, "member", muc.members))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches outcast (banned) affiliates list from room.
     */
    suspend fun getOutcasts(roomJid: String): Result<List<com.ndregil.inchat.data.model.MucAffiliate>> = withContext(Dispatchers.IO) {
        val muc = getOrCreateMultiUserChat(roomJid) ?: return@withContext Result.failure(IllegalStateException("Room connection not ready"))
        try {
            Result.success(mapMucAffiliates(roomJid, "outcast", muc.outcasts))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Hooks a new [MucMessageListener] into a joined MUC room to process incoming messages.
     *
     * @param roomJid Room bare JID
     * @param onMessageReceived Callback receiving parsed [XmppMessage] stanzas
     * @return The configured [MucMessageListener], or null if room is not joined
     */
    private fun resolveRealSenderJid(roomJid: String, muc: MultiUserChat, xmppMessage: XmppMessage): String {
        val roomBare = roomJid.trim().substringBefore("/").lowercase()
        val currentSender = xmppMessage.senderJid.trim()
        val isAlreadyReal = currentSender.contains("@") &&
            !currentSender.equals(roomBare, ignoreCase = true) &&
            !currentSender.substringBefore("/").equals(roomBare, ignoreCase = true)
        if (isAlreadyReal) return currentSender

        if (xmppMessage.isMine) {
            val myOwnBare = connectionManager.credentials.value.jid.trim().substringBefore("/").lowercase()
                .takeIf { it.contains("@") }
                ?: connectionManager.getRawConnection()?.user?.asBareJid()?.toString()?.lowercase()
            if (!myOwnBare.isNullOrBlank() && myOwnBare.contains("@")) {
                return myOwnBare
            }
        }

        val nick = xmppMessage.senderNickname.trim()
        if (nick.isNotBlank()) {
            try {
                val occFullJid = JidCreate.entityFullFrom("$roomBare/$nick")
                val occupantRealJid = muc.getOccupant(occFullJid)?.jid?.toString()?.trim()
                if (!occupantRealJid.isNullOrBlank() &&
                    occupantRealJid.contains("@") &&
                    !occupantRealJid.substringBefore("/").equals(roomBare, ignoreCase = true)
                ) {
                    return occupantRealJid
                }
            } catch (_: Exception) {
            }
            val cachedOcc = getOccupants(roomBare).firstOrNull {
                it.nickname.equals(nick, ignoreCase = true)
            }?.jid?.trim()
            if (!cachedOcc.isNullOrBlank() &&
                cachedOcc.contains("@") &&
                !cachedOcc.substringBefore("/").equals(roomBare, ignoreCase = true)
            ) {
                return cachedOcc
            }
        }
        return currentSender
    }

    fun hookMessageListener(
        roomJid: String,
        onMessageReceived: (XmppMessage) -> Unit
    ): MucMessageListener? {
        val muc = getMultiUserChat(roomJid) ?: return null
        val norm = roomJid.trim().lowercase()
        val listener = MucMessageListener(
            roomJid = roomJid,
            myNicknameProvider = {
                muc.nickname?.toString()?.takeIf { it.isNotBlank() }
                    ?: roomNicknames[norm]
                    ?: roomNicknames[roomJid]
                    ?: ""
            },
            onMessageProcessed = { msg ->
                val resolvedSenderJid = resolveRealSenderJid(roomJid, muc, msg)
                avatarManager.getAvatar(resolvedSenderJid)
                val cachedCaps = getOccupantCaps(roomJid, msg.senderNickname)
                    ?: ClientRegistryManager.getCachedCaps(resolvedSenderJid)
                    ?: ClientRegistryManager.getCachedCaps(msg.senderJid)
                val finalCaps = if (cachedCaps != null && cachedCaps.hasClientInfo()) {
                    cachedCaps
                } else if (msg.senderClientCaps.hasClientInfo()) {
                    msg.senderClientCaps
                } else {
                    com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                        name = "",
                        jid = resolvedSenderJid
                    )
                }
                onMessageReceived(
                    msg.copy(
                        senderJid = resolvedSenderJid,
                        avatarKey = resolvedSenderJid,
                        senderClientCaps = finalCaps
                    )
                )
            }
        )
        if (muc.addMessageListener(listener)) {
            roomMessageListeners.getOrPut(roomJid) { mutableListOf() }.add(listener)
            return listener
        }
        return null
    }

    private fun detachMucListeners(keys: Set<String>, muc: MultiUserChat?) {
        for (key in keys) {
            val storedConn = activeMucConnections[key] ?: activeMucConnections[key.lowercase()]
            roomMessageListeners.remove(key)?.forEach { listener ->
                try { muc?.removeMessageListener(listener) } catch (_: Exception) {}
            }
            roomParticipantListeners.remove(key)?.forEach { listener ->
                try { muc?.removeParticipantStatusListener(listener) } catch (_: Exception) {}
            }
            roomSubjectListeners.remove(key)?.forEach { listener ->
                try { muc?.removeSubjectUpdatedListener(listener) } catch (_: Exception) {}
            }
            roomPresenceListeners.remove(key)?.forEach { listener ->
                try { storedConn?.removeAsyncStanzaListener(listener) } catch (_: Exception) {}
                try { connectionManager.getRawConnection()?.removeAsyncStanzaListener(listener) } catch (_: Exception) {}
            }
        }
    }

    /**
     * Attaches message, presence, and subject listeners to a [MultiUserChat] instance.
     */
    private fun registerMucListeners(roomJid: String, muc: MultiUserChat, myNickname: String) {
        val norm = roomJid.trim().lowercase()
        detachMucListeners(setOf(roomJid, norm), muc)

        // Instantiate and hook our dedicated MucMessageListener implementation
        val mucMessageListener = MucMessageListener(
            roomJid = roomJid,
            myNicknameProvider = {
                muc.nickname?.toString()?.takeIf { it.isNotBlank() }
                    ?: roomNicknames[norm]
                    ?: roomNicknames[roomJid]
                    ?: myNickname
            },
            onMessageProcessed = { xmppMessage ->
                if (xmppMessage.isHistory) {
                    joinHistoryCounts.computeIfAbsent(norm) { AtomicInteger(0) }.incrementAndGet()
                }
                val resolvedSenderJid = resolveRealSenderJid(roomJid, muc, xmppMessage)
                if (resolvedSenderJid.contains("@") &&
                    !resolvedSenderJid.substringBefore("/").equals(norm, ignoreCase = true)
                ) {
                    avatarManager.getAvatar(resolvedSenderJid)
                }
                val cachedCaps = getOccupantCaps(roomJid, xmppMessage.senderNickname)
                    ?: ClientRegistryManager.getCachedCaps(resolvedSenderJid)
                    ?: ClientRegistryManager.getCachedCaps(xmppMessage.senderJid)
                val finalCaps = if (cachedCaps != null && cachedCaps.hasClientInfo()) {
                    cachedCaps
                } else if (xmppMessage.senderClientCaps.hasClientInfo()) {
                    xmppMessage.senderClientCaps
                } else {
                    com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                        name = "",
                        jid = resolvedSenderJid
                    )
                }
                val emitted = _incomingMessages.tryEmit(
                    xmppMessage.copy(
                        senderJid = resolvedSenderJid,
                        avatarKey = resolvedSenderJid,
                        senderClientCaps = finalCaps
                    )
                )
                if (!emitted) {
                    Log.w(TAG, "MUC [$roomJid] _incomingMessages buffer full; dropped message id=${xmppMessage.id}")
                }
            },
            onTopicUpdated = { jid, newTopic ->
                _topicUpdates.tryEmit(Pair(jid, newTopic))
            },
            onMessageCorrection = { rJid, senderNick, sJid, origId, updatedBody, corrTs ->
                _correctionUpdates.tryEmit(
                    MucMessageCorrectionEvent(
                        roomJid = rJid,
                        senderNickname = senderNick,
                        senderJid = sJid,
                        originalId = origId,
                        newBody = updatedBody,
                        correctionTimestamp = corrTs
                    )
                )
            }
        )
        muc.addMessageListener(mucMessageListener)
        roomMessageListeners.getOrPut(norm) { mutableListOf() }.add(mucMessageListener)

        // Participant status listener (catches join/leave/kick/ban/role/nick events like BombusMod)
        val participantStatusListener = object : org.jivesoftware.smackx.muc.ParticipantStatusListener {
            override fun joined(participant: EntityFullJid?) {
                val isJoiningFlag = norm in initialJoinInProgress
                val isInitialJoin = isInInitialJoinWindow(
                    isFlaggedJoining = isJoiningFlag,
                    joinedAtMs = roomJoinedAtMs[norm],
                    nowMs = System.currentTimeMillis()
                )
                if (!isJoiningFlag) {
                    updateOccupantsForRoom(norm, muc)
                }

                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val nickLower = nick.lowercase()
                val knownNicks = roomKnownJoinedNicks.computeIfAbsent(norm) { ConcurrentHashMap.newKeySet() }
                val alreadyPresent = !knownNicks.add(nickLower)
                if (shouldSuppressSystemJoin(isInitialJoin, alreadyPresent)) {
                    return
                }
                Log.d(TAG, "MUC [$roomJid] Participant joined: $participant")

                val occ = muc.getOccupant(participant)
                val occPresence = muc.getOccupantPresence(participant)
                val occMucUser = occPresence?.let { org.jivesoftware.smackx.muc.packet.MUCUser.from(it) }
                val rawRealJid = occMucUser?.item?.jid?.toString()?.takeIf { it.isNotBlank() }
                    ?: occ?.jid?.toString()?.takeIf { it.isNotBlank() }
                val validRealJid = extractDistinctRealJid(rawRealJid, roomJid)
                val realJidCache = roomOccupantRealJidCache.computeIfAbsent(norm) { java.util.concurrent.ConcurrentHashMap() }
                if (validRealJid != null) {
                    realJidCache[nick.lowercase()] = validRealJid
                } else {
                    realJidCache.remove(nick.lowercase())
                }
                val isSelfMod = isSelfModeratorInRoom(muc, norm, roomJid)
                val displayNick = formatPresenceDisplayNick(nick, validRealJid, isSelfMod, roomJid)
                val roleName = when (occ?.role) {
                    MUCRole.moderator -> strings.roleModerator
                    MUCRole.participant -> strings.participantsDesc
                    MUCRole.visitor -> strings.roomMemberFallback
                    else -> strings.participantsDesc
                }
                val affName = when (occ?.affiliation) {
                    MUCAffiliation.owner -> " (${strings.roleOwner})"
                    MUCAffiliation.admin -> " (${strings.roleAdmin})"
                    MUCAffiliation.member -> " (${strings.roleMember})"
                    else -> ""
                }
                val statusMsg = occPresence?.status?.takeIf { it.isNotBlank() }?.let { " [\"$it\"]" } ?: ""
                val body = String.format(strings.sysJoinedRoom, displayNick, roleName, affName, statusMsg)
                val systemMsg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.SYSTEM_JOIN
                )
                _incomingMessages.tryEmit(systemMsg)
            }

            override fun left(participant: EntityFullJid?) {
                Log.d(TAG, "MUC [$roomJid] Participant left: $participant")
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val nickLower = nick.lowercase()
                val isSelfMod = isSelfModeratorInRoom(muc, norm, roomJid)
                val occPresence = runCatching { muc.getOccupantPresence(participant) }.getOrNull()
                val occMucUser = occPresence?.let { org.jivesoftware.smackx.muc.packet.MUCUser.from(it) }
                val rawRealJid = occMucUser?.item?.jid?.toString()?.takeIf { it.isNotBlank() }
                    ?: runCatching { muc.getOccupant(participant)?.jid?.toString() }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: roomOccupantRealJidCache[norm]?.get(nickLower)
                    ?: roomOccupantRealJidCache[roomJid]?.get(nickLower)
                val displayNick = formatPresenceDisplayNick(nick, rawRealJid, isSelfMod, roomJid)

                roomOccupantRealJidCache[norm]?.remove(nickLower)
                roomOccupantRealJidCache[roomJid]?.remove(nickLower)
                roomOccupantRealJidCache[roomJid]?.remove(nick)
                roomKnownJoinedNicks[norm]?.remove(nickLower)
                roomKnownJoinedNicks[roomJid]?.remove(nickLower)

                updateOccupantsForRoom(roomJid, muc)

                roomOccupantPresenceCache[norm]?.remove(nickLower)
                roomOccupantPresenceCache[roomJid]?.remove(nickLower)
                roomOccupantPresenceCache[roomJid]?.remove(nick)
                val body = String.format(strings.sysLeftRoom, displayNick)
                val systemMsg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.SYSTEM_LEAVE
                )
                _incomingMessages.tryEmit(systemMsg)
            }

            override fun kicked(participant: EntityFullJid?, actor: org.jxmpp.jid.Jid?, reason: String?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val actorNick = actor?.resourceOrNull?.toString() ?: actor?.toString() ?: strings.adminFallback
                val reasonStr = if (!reason.isNullOrBlank()) strings.reasonPrefix.format(reason) else ""
                val body = String.format(strings.sysKicked, nick, actorNick, reasonStr)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun banned(participant: EntityFullJid?, actor: org.jxmpp.jid.Jid?, reason: String?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val actorNick = actor?.resourceOrNull?.toString() ?: actor?.toString() ?: strings.adminFallback
                val reasonStr = if (!reason.isNullOrBlank()) strings.reasonPrefix.format(reason) else ""
                val body = String.format(strings.sysBanned, nick, actorNick, reasonStr)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun voiceGranted(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysVoiceGranted, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun voiceRevoked(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysVoiceRevoked, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun membershipGranted(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysMembershipGranted, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun membershipRevoked(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysMembershipRevoked, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun moderatorGranted(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysModeratorGranted, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun moderatorRevoked(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysModeratorRevoked, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun ownershipGranted(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysOwnershipGranted, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun ownershipRevoked(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysOwnershipRevoked, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun adminGranted(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysAdminGranted, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun adminRevoked(participant: EntityFullJid?) {
                updateOccupantsForRoom(roomJid, muc)
                val strings = getCurrentStrings()
                val nick = participant?.resourceOrNull?.toString() ?: strings.personFallback
                val body = String.format(strings.sysAdminRevoked, nick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.MODERATION
                )
                _incomingMessages.tryEmit(msg)
            }

            override fun nicknameChanged(participant: EntityFullJid?, newNickname: Resourcepart?) {
                val strings = getCurrentStrings()
                val rawOldNick = participant?.resourceOrNull?.toString()?.takeIf { it.isNotBlank() }
                val rawNewNick = newNickname?.toString()?.takeIf { it.isNotBlank() }
                val oldNick = rawOldNick ?: strings.personFallback
                val newNick = rawNewNick ?: strings.nicknamePlaceholder

                val normBare = roomJid.trim().substringBefore("/").lowercase()
                if (rawOldNick != null && rawNewNick != null) {
                    val effectiveMyNick = roomNicknames[normBare]?.takeIf { it.isNotBlank() }
                        ?: roomNicknames[norm]?.takeIf { it.isNotBlank() }
                        ?: roomNicknames[roomJid]?.takeIf { it.isNotBlank() }
                        ?: myNickname
                    val mucLiveNick = muc.nickname?.toString()?.takeIf { it.isNotBlank() }
                    val isSelfRename = rawOldNick.equals(effectiveMyNick, ignoreCase = true) ||
                        (mucLiveNick != null && rawNewNick.equals(mucLiveNick, ignoreCase = false) && !rawOldNick.equals(rawNewNick, ignoreCase = false))
                    if (isSelfRename) {
                        roomNicknames[roomJid] = rawNewNick
                        roomNicknames[norm] = rawNewNick
                        roomNicknames[normBare] = rawNewNick
                        if (!muc.isJoined) {
                            try {
                                setSmackMucNickname(muc, Resourcepart.from(rawNewNick))
                            } catch (_: Exception) {}
                        }
                        _selfNicknameUpdates.tryEmit(Pair(normBare, rawNewNick))
                    }

                    migrateOccupantCachesOnRename(normBare, rawOldNick, rawNewNick)
                } else if (rawOldNick != null) {
                    roomOccupantPresenceCache[normBare]?.remove(rawOldNick.lowercase())
                    roomOccupantRealJidCache[normBare]?.remove(rawOldNick.lowercase())
                    roomKnownJoinedNicks[normBare]?.remove(rawOldNick.lowercase())
                }

                updateOccupantsForRoom(roomJid, muc)
                val body = String.format(strings.sysNicknameChanged, oldNick, newNick)
                val msg = XmppMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    roomJid = roomJid,
                    senderJid = roomJid,
                    senderNickname = "",
                    body = body,
                    timestamp = System.currentTimeMillis(),
                    messageType = com.ndregil.inchat.data.model.MessageType.SYSTEM_STATUS
                )
                _incomingMessages.tryEmit(msg)
            }
        }
        muc.addParticipantStatusListener(participantStatusListener)
        roomParticipantListeners.getOrPut(norm) { mutableListOf() }.add(participantStatusListener)

        // Subject / Topic change listener
        val subjectListener = SubjectUpdatedListener { newSubject, from ->
            if (newSubject != null) {
                Log.i(TAG, "MUC [$roomJid] Subject updated to '$newSubject' by $from")
                _topicUpdates.tryEmit(Pair(roomJid, newSubject))
            }
        }
        muc.addSubjectUpdatedListener(subjectListener)
        roomSubjectListeners.getOrPut(norm) { mutableListOf() }.add(subjectListener)

        // Participant presence listener for real-time presence (Online, Chat, Away, DND, Offline, status message)
        val presenceListener = org.jivesoftware.smack.StanzaListener { stanza ->
            val presence = stanza as Presence
            val fromJid = presence.from
            if (fromJid != null && fromJid.asBareJid().toString().equals(roomJid, ignoreCase = true)) {
                val nick = fromJid.resourceOrNull?.toString() ?: return@StanzaListener

                // Extract XEP-0115 Entity Capabilities directly from raw incoming presence
                val extracted = ClientRegistryManager.extractCapsTripleFromPresence(presence)
                val node = extracted?.first ?: ""
                val ver = extracted?.second ?: ""
                val hash = extracted?.third ?: "sha-1"

                // Also try to extract real JID from MUCUser extension for better caching
                val mucUser = org.jivesoftware.smackx.muc.packet.MUCUser.from(presence)
                val distinctRealJid = extractDistinctRealJid(mucUser?.item?.jid?.toString(), roomJid)
                val realJid = distinctRealJid ?: fromJid.toString()
                if (presence.type != Presence.Type.unavailable && distinctRealJid != null) {
                    roomOccupantRealJidCache.computeIfAbsent(norm) { java.util.concurrent.ConcurrentHashMap() }[nick.lowercase()] = distinctRealJid
                }

                val isMyPresence = nick.equals(
                    muc.nickname?.toString()?.takeIf { it.isNotBlank() }
                        ?: roomNicknames[norm]
                        ?: roomNicknames[roomJid]
                        ?: myNickname,
                    ignoreCase = true
                )

                var capsChanged = false
                if (extracted != null) {
                    ClientRegistryManager.invalidateJidIfCapsChanged(realJid, node, ver)
                    if (!realJid.equals(fromJid.toString(), ignoreCase = true)) {
                        ClientRegistryManager.invalidateJidIfCapsChanged(fromJid.toString(), node, ver)
                    }
                }

                val isJoiningFlag = norm in initialJoinInProgress
                val isInitialJoin = isInInitialJoinWindow(
                    isFlaggedJoining = isJoiningFlag,
                    joinedAtMs = roomJoinedAtMs[norm],
                    nowMs = System.currentTimeMillis()
                )
                val fromJidStr = fromJid.toString()

                if (presence.type != Presence.Type.unavailable && !isMyPresence) {
                    val nickCapsKey = nick.lowercase()
                    val roomCapsMap = roomOccupantCapsCache.computeIfAbsent(norm) { java.util.concurrent.ConcurrentHashMap() }
                    var caps = resolvePresenceCaps(fromJid, realJid, node, ver, hash)
                    if (!caps.hasClientInfo() && extracted == null) {
                        caps = roomCapsMap[nickCapsKey]?.takeIf { it.hasClientInfo() }
                            ?: ClientRegistryManager.getCachedCaps(realJid)?.takeIf { it.hasClientInfo() }
                            ?: ClientRegistryManager.getCachedCaps(fromJidStr)?.takeIf { it.hasClientInfo() }
                            ?: caps
                    }
                    if (caps.hasClientInfo()) {
                        val prevCaps = roomCapsMap[nickCapsKey]
                        if (prevCaps != caps) {
                            roomCapsMap[nickCapsKey] = caps
                            capsChanged = true
                            ClientRegistryManager.putCachedCaps(realJid, caps)
                            if (!realJid.equals(fromJidStr, ignoreCase = true)) {
                                ClientRegistryManager.putCachedCaps(fromJidStr, caps)
                            }
                        }
                    } else if (extracted != null) {
                        if (roomCapsMap.remove(nickCapsKey) != null) {
                            capsChanged = true
                        }
                    }

                    val currentOccupantCount = runCatching { muc.occupantsCount }.getOrDefault(0)
                    val needsDiscovery = !caps.isIdentified() &&
                        caps.platform == com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN
                    if (needsDiscovery && shouldAutoProbePeerCaps(isInitialJoin, currentOccupantCount)) {
                        val fallbackJid = realJid.takeIf { it.contains("/") && !it.equals(fromJidStr, ignoreCase = true) }
                        val existingHint = caps.takeIf { it.hasClientInfo() }
                        scope.launch(Dispatchers.IO) {
                            val resolved = ClientRegistryManager.resolveUnknownPeerCapabilities(
                                connection = connectionManager.getRawConnection(),
                                primaryFullJid = fromJidStr,
                                fallbackFullJid = fallbackJid,
                                node = node,
                                ver = ver,
                                hash = hash,
                                existingCaps = existingHint
                            )
                            if (resolved != null && resolved.hasClientInfo()) {
                                val activeMuc = getMultiUserChat(roomJid)
                                val currentPresence = try {
                                    fromJid.asEntityFullJidIfPossible()?.let { activeMuc?.getOccupantPresence(it) }
                                } catch (_: Exception) { null }
                                if (currentPresence == null || currentPresence.type == Presence.Type.unavailable) {
                                    return@launch
                                }
                                val currentExtracted = ClientRegistryManager.extractCapsTripleFromPresence(currentPresence)
                                val nodeStillMatches = currentExtracted == null ||
                                    (currentExtracted.first.equals(node, ignoreCase = true) && currentExtracted.second == ver)
                                if (!nodeStillMatches) return@launch

                                roomCapsMap[nickCapsKey] = resolved
                                ClientRegistryManager.putCachedCaps(realJid, resolved)
                                if (!realJid.equals(fromJidStr, ignoreCase = true)) {
                                    ClientRegistryManager.putCachedCaps(fromJidStr, resolved)
                                }
                                activeMuc?.let { updateOccupantsForRoom(norm, it) }
                            }
                        }
                    }
                }

                val userPresence = presence.toUserPresence()
                val customStatus = presence.status ?: ""

                val roomCache = roomOccupantPresenceCache.computeIfAbsent(norm) { java.util.concurrent.ConcurrentHashMap() }
                val nickCacheKey = nick.lowercase()
                val prev = roomCache[nickCacheKey]
                val currentPair = Pair(userPresence, customStatus)
                val presenceChanged = prev != currentPair

                // During muc.join(), a single updateOccupantsForRoom() runs right after join returns.
                if (!isJoiningFlag && (presenceChanged || capsChanged)) {
                    updateOccupantsForRoom(norm, muc)
                }

                if (isInitialJoin && presence.type != Presence.Type.unavailable) {
                    roomKnownJoinedNicks.computeIfAbsent(norm) { ConcurrentHashMap.newKeySet() }.add(nickCacheKey)
                }

                if (presenceChanged) {
                    if (presence.type == Presence.Type.unavailable) {
                        roomCache.remove(nickCacheKey)
                        roomKnownJoinedNicks[norm]?.remove(nickCacheKey)
                    } else {
                        roomCache[nickCacheKey] = currentPair
                    }

                    // Only emit status message if this is a subsequent change (avoid initial spam on join)
                    val effectiveMyNick = muc.nickname?.toString()?.takeIf { it.isNotBlank() }
                        ?: roomNicknames[norm]
                        ?: roomNicknames[roomJid]
                        ?: myNickname
                    if (prev != null && !isInitialJoin && !nick.equals(effectiveMyNick, ignoreCase = true)) {
                        val strings = getCurrentStrings()
                        val modeName = when (presence.mode) {
                            Presence.Mode.away -> strings.presenceAway
                            Presence.Mode.dnd -> strings.presenceDnd
                            Presence.Mode.chat -> strings.presenceChat
                            Presence.Mode.xa -> strings.presenceXa
                            else -> if (presence.type == Presence.Type.unavailable) strings.presenceOffline else strings.presenceOnline
                        }
                        val statusSnippet = if (customStatus.isNotBlank()) " (\"$customStatus\")" else ""
                        val presenceText = if (presence.type == Presence.Type.unavailable) {
                            val leaveRealJid = distinctRealJid ?: roomOccupantRealJidCache[norm]?.get(nickCacheKey)
                            roomOccupantRealJidCache[norm]?.remove(nickCacheKey)
                            val leaveDisplayNick = formatPresenceDisplayNick(
                                nick = nick,
                                realJid = leaveRealJid,
                                isSelfModerator = isSelfModeratorInRoom(muc, norm, roomJid),
                                roomBareJid = roomJid
                            )
                            String.format(strings.sysPresenceOffline, leaveDisplayNick, statusSnippet)
                        } else {
                            String.format(strings.sysPresenceMode, nick, modeName, statusSnippet)
                        }

                        val systemMsg = XmppMessage(
                            id = java.util.UUID.randomUUID().toString(),
                            roomJid = roomJid,
                            senderJid = roomJid,
                            senderNickname = "",
                            body = presenceText,
                            timestamp = System.currentTimeMillis(),
                            messageType = if (presence.type == Presence.Type.unavailable) com.ndregil.inchat.data.model.MessageType.SYSTEM_LEAVE else com.ndregil.inchat.data.model.MessageType.SYSTEM_STATUS
                        )
                        _incomingMessages.tryEmit(systemMsg)
                    }
                }
            }
        }
        val presenceFilter = org.jivesoftware.smack.filter.StanzaTypeFilter(Presence::class.java)
        connectionManager.getRawConnection()?.addAsyncStanzaListener(presenceListener, presenceFilter)
        roomPresenceListeners.getOrPut(norm) { mutableListOf() }.add(presenceListener)
    }

    /**
     * Public method to force a refresh of the occupant list for a room.
     */
    fun refreshOccupants(roomJid: String) {
        val muc = getMultiUserChat(roomJid) ?: return
        updateOccupantsForRoom(roomJid, muc)
    }

    /**
     * Retrieves the current count of occupants for a room.
     */
    fun getRoomOccupantsCount(roomJid: String): Int {
        val norm = roomJid.trim().lowercase()
        val list = _roomOccupants.value[norm] ?: _roomOccupants.value[roomJid] ?: _roomOccupants.value.entries.firstOrNull { it.key.equals(roomJid.trim(), ignoreCase = true) }?.value
        if (!list.isNullOrEmpty()) return list.size
        val muc = getMultiUserChat(roomJid)
        if (muc != null && muc.isJoined && muc.occupantsCount > 0) {
            return muc.occupantsCount
        }
        return 0
    }

    /**
     * Queries the occupant count from server info via XEP-0045/XEP-0030 disco.
     */
    suspend fun queryRoomOccupantsCount(roomJid: String): Int = withContext(Dispatchers.IO) {
        try {
            val live = getRoomOccupantsCount(roomJid)
            if (live > 0) return@withContext live
            val conn = connectionManager.getRawConnection() ?: return@withContext -1
            if (!conn.isAuthenticated) return@withContext -1
            val bareJid = JidCreate.entityBareFrom(roomJid.trim())
            val smackMucManager = getSmackMucManager()
            val info = smackMucManager.getRoomInfo(bareJid)
            val count = info.occupantsCount
            if (count >= 0) count else -1
        } catch (e: Exception) {
            -1
        }
    }

    /**
     * Retrieves cached ClientCaps for an occupant in a room.
     */
    fun getOccupantCaps(roomJid: String, nickname: String): com.ndregil.inchat.data.model.ClientCaps? {
        val norm = roomJid.trim().lowercase()
        val roomMap = roomOccupantCapsCache[norm] ?: roomOccupantCapsCache[roomJid]
        val nickLower = nickname.lowercase()
        val roomCached = roomMap?.get(nickLower)
            ?: roomMap?.get(nickname)
            ?: roomMap?.entries?.firstOrNull { it.key.equals(nickname, ignoreCase = true) }?.value
        if (roomCached != null) return roomCached
        val occupants = getOccupants(roomJid)
        val occupant = occupants.firstOrNull { it.nickname.equals(nickname, ignoreCase = true) }
        return occupant?.clientCaps
    }

    /**
     * Legacy hook decoupled from client capabilities.
     * Software version querying (XEP-0092) is solely performed on-demand via user interaction.
     */
    fun queryOccupantVersionIfNeeded(roomJid: String, nickname: String) {
        // Strictly decoupled: XEP-0092 is on-demand only and never alters presence capabilities.
    }

    private fun resolvePresenceCaps(
        presenceFrom: Jid?,
        realJid: String,
        node: String,
        ver: String,
        hash: String = "sha-1"
    ): com.ndregil.inchat.data.model.ClientCaps {
        val effectiveJid = presenceFrom?.toString() ?: realJid
        val resolved = com.ndregil.inchat.data.model.ClientCaps.resolveFor(
            name = "",
            jid = effectiveJid,
            node = node,
            ver = ver,
            hash = hash
        )
        if (resolved.hasClientInfo()) return resolved

        // Secondary check via Smack's local EntityCapsManager disco#info cache (pure memory lookup):
        // recognizes peer clients (including InChat or unknown nodes) via disco#info identity.
        val discoInfo = try {
            val byUser = if (presenceFrom != null) {
                org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoverInfoByUser(presenceFrom)
            } else null
            byUser ?: if (node.isNotBlank() && ver.isNotBlank()) {
                org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoveryInfoByNodeVer("$node#$ver")
            } else null
        } catch (_: Exception) {
            null
        }
        if (discoInfo != null) {
            val fromDisco = ClientRegistryManager.fromDiscoverInfo(
                discoInfo = discoInfo,
                node = node,
                ver = ver,
                hash = hash,
                jid = realJid.ifBlank { effectiveJid }
            )
            if (fromDisco != null && fromDisco.hasClientInfo()) return fromDisco
        }
        return resolved
    }

    /**
     * Enriches unknown occupant clientCaps from ClientRegistryManager when cache updates asynchronously.
     */
    fun refreshAllActiveRoomOccupantsFromCache() {
        val currentAll = _roomOccupants.value
        var anyRoomUpdated = false
        val updatedAll = currentAll.toMutableMap()
        val seenRooms = mutableSetOf<String>()

        activeMucs.forEach { (roomKey, _) ->
            val normJid = roomKey.trim().lowercase()
            if (!seenRooms.add(normJid)) return@forEach
            val occupants = currentAll[normJid] ?: currentAll[roomKey] ?: return@forEach
            var anyOccupantUpdated = false
            val enriched = occupants.map { occ ->
                if (occ.isMe) return@map occ
                val current = occ.clientCaps
                val cached = ClientRegistryManager.getCachedCaps(
                    jid = occ.jid,
                    ver = current.ver.takeIf { it.isNotBlank() },
                    node = current.rawNode.takeIf { it.isNotBlank() },
                    hash = current.hash.takeIf { it.isNotBlank() }
                ) ?: ClientRegistryManager.getCachedCaps(
                    jid = occ.fullJid,
                    ver = current.ver.takeIf { it.isNotBlank() },
                    node = current.rawNode.takeIf { it.isNotBlank() },
                    hash = current.hash.takeIf { it.isNotBlank() }
                )
                val shouldUpgrade = cached != null && cached.hasClientInfo() && cached != current && (
                    !current.hasClientInfo() ||
                        (cached.iconResId != null && current.iconResId == null) ||
                        (cached.platform != com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN &&
                            current.platform == com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN) ||
                        (cached.source == com.ndregil.inchat.data.model.ClientCapsSource.VERSION &&
                            current.source != com.ndregil.inchat.data.model.ClientCapsSource.VERSION)
                    )
                if (shouldUpgrade) {
                    anyOccupantUpdated = true
                    roomOccupantCapsCache.computeIfAbsent(normJid) {
                        java.util.concurrent.ConcurrentHashMap()
                    }[occ.nickname.lowercase()] = cached!!
                    occ.copy(clientCaps = cached)
                } else {
                    occ
                }
            }
            if (anyOccupantUpdated) {
                anyRoomUpdated = true
                updatedAll[roomKey] = enriched
                updatedAll[normJid] = enriched
            }
        }
        if (anyRoomUpdated) {
            _roomOccupants.value = updatedAll
        }
    }

    /**
     * Refreshes the cached list of occupants for a specific room with coalescing throttling.
     * Multiple rapid updates (e.g. hundreds of presence stanzas during join) share a single coroutine.
     */
    private fun updateOccupantsForRoom(roomJid: String, muc: MultiUserChat) {
        val normJid = roomJid.trim().lowercase()
        dirtyOccupantRooms.add(normJid)
        if (updateJobs[normJid]?.isActive == true) {
            return
        }

        val canonicalRoomJid = activeMucs.keys.firstOrNull { it.equals(normJid, ignoreCase = true) } ?: roomJid
        val newJob = scope.launch(Dispatchers.Default) {
            try {
                while (dirtyOccupantRooms.remove(normJid)) {
                    val estCount = runCatching { muc.occupantsCount }.getOrDefault(0)
                    kotlinx.coroutines.delay(computeOccupantUpdateDelayMs(estCount))

                    val myNickname = muc.nickname?.toString()?.takeIf { it.isNotBlank() }
                        ?: roomNicknames[normJid]
                        ?: roomNicknames[canonicalRoomJid]
                        ?: ""
                    val myJid = connectionManager.credentials.value.jid.trim().substringBefore("/").lowercase()
                        .takeIf { it.contains("@") }
                        ?: connectionManager.getRawConnection()?.user?.asBareJid()?.toString()?.lowercase().orEmpty()
                    val myCapsVer = try {
                        connectionManager.getRawConnection()?.let {
                            org.jivesoftware.smackx.caps.EntityCapsManager.getInstanceFor(it)?.capsVersionAndHash?.version
                        }
                    } catch (_: Exception) { null }
                    val myResolvedCaps = com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                        name = "",
                        jid = myJid,
                        node = "http://ndregil.inchat",
                        ver = myCapsVer ?: "kFwX23eY765qL90mN12aBcDeFgH="
                    )

                    val occupantJids = muc.occupants
                    val occupantsList = ArrayList<RoomOccupant>(occupantJids.size)
                    val seenNicknames = HashSet<String>(occupantJids.size * 2)
                    val roomCapsMap = roomOccupantCapsCache.computeIfAbsent(normJid) { java.util.concurrent.ConcurrentHashMap() }
                    val roomPresenceMap = roomOccupantPresenceCache.computeIfAbsent(normJid) { java.util.concurrent.ConcurrentHashMap() }

                    for (occupantJid in occupantJids) {
                        val occupant: Occupant? = muc.getOccupant(occupantJid)
                        val nickname = occupant?.nick?.toString()
                            ?: occupantJid.resourceOrNull?.toString()
                            ?: occupantJid.toString().substringAfterLast("/")

                        val nickCapsKey = nickname.lowercase()
                        if (nickname.isBlank() || !seenNicknames.add(nickCapsKey)) continue

                        val isMe = nickname.equals(myNickname, ignoreCase = true)

                        val smackPresence = muc.getOccupantPresence(occupantJid)
                        val mucUser = smackPresence?.let { org.jivesoftware.smackx.muc.packet.MUCUser.from(it) }
                        val effectiveMucAffil = occupant?.affiliation ?: mucUser?.item?.affiliation
                        val effectiveMucRole = occupant?.role ?: mucUser?.item?.role

                        val role = when {
                            effectiveMucAffil == MUCAffiliation.owner -> OccupantRole.OWNER
                            effectiveMucAffil == MUCAffiliation.admin -> OccupantRole.ADMIN
                            effectiveMucRole == MUCRole.moderator -> OccupantRole.MODERATOR
                            effectiveMucRole == MUCRole.participant -> OccupantRole.PARTICIPANT
                            effectiveMucRole == MUCRole.visitor -> OccupantRole.VISITOR
                            else -> OccupantRole.MEMBER
                        }

                        val affiliation = when (effectiveMucAffil) {
                            MUCAffiliation.owner -> OccupantAffiliation.OWNER
                            MUCAffiliation.admin -> OccupantAffiliation.ADMIN
                            MUCAffiliation.member -> OccupantAffiliation.MEMBER
                            MUCAffiliation.outcast -> OccupantAffiliation.OUTCAST
                            else -> OccupantAffiliation.NONE
                        }

                        val userPresence = smackPresence?.toUserPresence()
                            ?: if (isMe) connectionManager.currentUserPresence() else UserPresence.OFFLINE
                        val statusMessage = if (isMe) {
                            smackPresence?.status?.takeIf { it.isNotBlank() }
                                ?: connectionManager.currentStatusMessage().trim()
                        } else {
                            smackPresence?.status ?: ""
                        }
                        roomPresenceMap[nickCapsKey] = Pair(userPresence, statusMessage)
                        val defaultStatus = when (userPresence) {
                            UserPresence.ONLINE -> "Online"
                            UserPresence.CHAT -> "Bebas Chat"
                            UserPresence.AWAY -> "Away"
                            UserPresence.XA -> "Extended Away"
                            UserPresence.DND -> "Jangan Ganggu"
                            UserPresence.OFFLINE -> "Offline"
                        }
                        val occupantJidStr = occupantJid.toString()
                        val realJid = if (isMe && myJid.isNotBlank()) {
                            myJid
                        } else {
                            mucUser?.item?.jid?.toString()?.takeIf { it.isNotBlank() }
                                ?: occupant?.jid?.toString()?.takeIf { it.isNotBlank() }
                                ?: occupantJidStr
                        }
                        if (!isMe) {
                            val distinctOccRealJid = extractDistinctRealJid(realJid, roomJid)
                            if (distinctOccRealJid != null) {
                                roomOccupantRealJidCache.computeIfAbsent(normJid) { java.util.concurrent.ConcurrentHashMap() }[nickCapsKey] = distinctOccRealJid
                            }
                        }

                        val occupantCaps: com.ndregil.inchat.data.model.ClientCaps = if (isMe) {
                            myResolvedCaps
                        } else {
                            val extractedCaps = ClientRegistryManager.extractCapsTripleFromPresence(smackPresence)
                            val nodeStr = extractedCaps?.first ?: ""
                            val verHash = extractedCaps?.second
                            val hashAlgo = extractedCaps?.third ?: "sha-1"

                            val roomCached = roomCapsMap[nickCapsKey]
                            val cachedMatchesExtracted = extractedCaps == null || (
                                roomCached != null &&
                                    roomCached.ver == (verHash ?: "") &&
                                    (nodeStr.isBlank() || roomCached.rawNode.equals(nodeStr, ignoreCase = true))
                                )

                            if (extractedCaps != null && !cachedMatchesExtracted) {
                                ClientRegistryManager.invalidateJidIfCapsChanged(realJid, nodeStr, verHash ?: "")
                                if (!realJid.equals(occupantJidStr, ignoreCase = true)) {
                                    ClientRegistryManager.invalidateJidIfCapsChanged(occupantJidStr, nodeStr, verHash ?: "")
                                }
                            }

                            val cachedCaps = when {
                                roomCached != null && roomCached.hasClientInfo() && cachedMatchesExtracted -> roomCached
                                else -> ClientRegistryManager.getCachedCaps(realJid, verHash, nodeStr, hashAlgo)
                                    ?.takeIf { it.hasClientInfo() }
                                    ?: ClientRegistryManager.getCachedCaps(occupantJidStr, verHash, nodeStr, hashAlgo)
                                        ?.takeIf { it.hasClientInfo() }
                            }

                            if (extractedCaps != null) {
                                if (cachedCaps != null && cachedCaps.ver == extractedCaps.second && cachedCaps.isIdentified()) {
                                    roomCapsMap[nickCapsKey] = cachedCaps
                                    cachedCaps
                                } else {
                                    val caps = resolvePresenceCaps(occupantJid, realJid, nodeStr, extractedCaps.second, hashAlgo)
                                    if (caps.hasClientInfo()) {
                                        if (roomCapsMap[nickCapsKey] != caps) {
                                            roomCapsMap[nickCapsKey] = caps
                                            if (realJid.isNotBlank()) {
                                                ClientRegistryManager.putCachedCaps(realJid, caps)
                                            }
                                            if (!realJid.equals(occupantJidStr, ignoreCase = true)) {
                                                ClientRegistryManager.putCachedCaps(occupantJidStr, caps)
                                            }
                                        }
                                        caps
                                    } else if (cachedCaps != null && cachedCaps.hasClientInfo() && cachedCaps.ver == extractedCaps.second) {
                                        cachedCaps
                                    } else {
                                        caps
                                    }
                                }
                            } else {
                                when {
                                    cachedCaps != null && cachedCaps.hasClientInfo() -> cachedCaps
                                    else -> {
                                        val localResolved = resolvePresenceCaps(occupantJid, realJid, "", "", hashAlgo)
                                        if (localResolved.hasClientInfo()) {
                                            roomCapsMap[nickCapsKey] = localResolved
                                            if (realJid.isNotBlank()) {
                                                ClientRegistryManager.putCachedCaps(realJid, localResolved)
                                            }
                                            if (!realJid.equals(occupantJidStr, ignoreCase = true)) {
                                                ClientRegistryManager.putCachedCaps(occupantJidStr, localResolved)
                                            }
                                            localResolved
                                        } else {
                                            val targetJid = if (realJid.isNotBlank() && realJid.contains("/")) realJid else occupantJidStr
                                            com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                                                name = "",
                                                jid = targetJid,
                                                node = ""
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val avatarKey = realJid.ifBlank { occupantJidStr }

                        occupantsList.add(
                            RoomOccupant(
                                nickname = nickname,
                                jid = realJid,
                                fullJid = occupantJidStr,
                                role = role,
                                affiliation = affiliation,
                                presence = userPresence,
                                statusText = statusMessage.ifBlank { defaultStatus },
                                isMe = isMe,
                                avatarKey = avatarKey,
                                clientCaps = occupantCaps
                            )
                        )
                    }

                    val prevAll = _roomOccupants.value
                    if (prevAll[normJid] != occupantsList || prevAll[canonicalRoomJid] != occupantsList) {
                        val currentMap = prevAll.toMutableMap()
                        currentMap[canonicalRoomJid] = occupantsList
                        currentMap[normJid] = occupantsList
                        _roomOccupants.value = currentMap
                    }
                }
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    Log.w(TAG, "Error updating occupants for $roomJid: ${e.message}")
                }
            } finally {
                val currentJob = updateJobs[normJid]
                if (currentJob == coroutineContext[kotlinx.coroutines.Job]) {
                    updateJobs.remove(normJid)
                }
                if (dirtyOccupantRooms.contains(normJid) && updateJobs[normJid]?.isActive != true) {
                    updateOccupantsForRoom(canonicalRoomJid, muc)
                }
            }
        }
        updateJobs[normJid] = newJob
    }

    private fun isMucDomainHeuristic(domain: String): Boolean {
        return domain.contains("conference", ignoreCase = true) ||
            domain.contains("muc.", ignoreCase = true) ||
            domain.contains("chat.", ignoreCase = true) ||
            domain.contains("rooms.", ignoreCase = true)
    }

    private suspend fun resolveIsMucForMam(
        conn: org.jivesoftware.smack.XMPPConnection,
        roomJid: String,
        bareJid: EntityBareJid
    ): Boolean {
        if (isRoomInActiveMucs(roomJid) || isRoomJoined(roomJid)) {
            return true
        }
        val domain = bareJid.domain.toString().lowercase()
        mucDomainDiscoCache[domain]?.let { return it }
        val discoResult = withTimeoutOrNull(4_000L) {
            try {
                val discoManager = org.jivesoftware.smackx.disco.ServiceDiscoveryManager.getInstanceFor(conn)
                val info = discoManager.discoverInfo(JidCreate.domainBareFrom(domain))
                info.identities.any { it.category.equals("conference", ignoreCase = true) }
            } catch (_: Exception) {
                null
            }
        }
        if (discoResult != null) {
            mucDomainDiscoCache[domain] = discoResult
            return discoResult
        }
        return isMucDomainHeuristic(domain)
    }

    private fun extractMamPairsFromQuery(query: MamQuery): List<Pair<Message, Date?>> {
        val resultExts = try {
            query.mamResultExtensions
        } catch (_: Throwable) {
            null
        }
        if (!resultExts.isNullOrEmpty()) {
            val pairs = ArrayList<Pair<Message, Date?>>(resultExts.size)
            for (ext in resultExts) {
                val forwarded = ext.forwarded ?: continue
                val msg = forwarded.forwardedStanza as? Message ?: continue
                val stamp = forwarded.delayInformation?.stamp
                    ?: org.jivesoftware.smackx.delay.DelayInformationManager.getDelayInformation(msg)?.stamp
                pairs.add(msg to stamp)
            }
            if (pairs.isNotEmpty()) {
                return pairs
            }
        }
        return query.messages.map { msg ->
            msg to org.jivesoftware.smackx.delay.DelayInformationManager.getDelayInformation(msg)?.stamp
        }
    }

    /**
     * Fetches historical messages from the server using XEP-0313 (MAM), returning each message
     * paired with its forwarded delay timestamp ([Date]).
     *
     * @param roomJid Bare JID of the room or contact
     * @param since Timestamp to start fetching from (exclusive)
     * @param before Timestamp upper bound for backward pagination
     * @param limit Maximum number of messages to fetch per page
     * @param isMucHint Optional pre-resolved MUC flag from repository
     */
    suspend fun fetchMamHistoryWithTimestamps(
        roomJid: String,
        since: Long = 0L,
        before: Long = 0L,
        limit: Int = 50,
        isMucHint: Boolean? = null,
        onChunkReady: suspend (List<Pair<Message, Date?>>) -> Unit = {}
    ): Result<List<Pair<Message, Date?>>> = withContext(Dispatchers.IO) {
        var resolvedIsMuc = isMucHint ?: false
        try {
            val conn = connectionManager.getRawConnection() ?: return@withContext Result.failure(Exception("Not connected"))
            val bareJid = JidCreate.entityBareFrom(roomJid)
            val isMuc = isMucHint ?: resolveIsMucForMam(conn, roomJid, bareJid)
            resolvedIsMuc = isMuc
            val personalCacheKey = "${System.identityHashCode(conn)}_${conn.user?.asBareJid()}"
            if (!isMuc && personalMamSupportCache[personalCacheKey] == false) {
                Log.i(TAG, "Personal MAM not supported by home server, skipping history fetch for $roomJid.")
                return@withContext Result.success(emptyList())
            }
            val mamManager = if (isMuc) {
                MamManager.getInstanceFor(conn, bareJid)
            } else {
                MamManager.getInstanceFor(conn)
            }

            val isInitialLoad = (since == 0L && before == 0L)
            val queryArgsBuilder = MamManager.MamQueryArgs.builder()
            if (!isMuc) {
                queryArgsBuilder.limitResultsToJid(bareJid)
            }

            val effectiveBatchSize: Int
            if (isInitialLoad) {
                // Initial load strategy: optimized bulk batch size for recent archive bootstrap
                effectiveBatchSize = limit.coerceAtLeast(100)
                queryArgsBuilder.queryLastPage()
                queryArgsBuilder.setResultPageSize(effectiveBatchSize)
            } else if (since > 0L) {
                // Subsequent delta update strategy: granular smaller batch size for incremental sync
                effectiveBatchSize = limit.coerceAtMost(30)
                queryArgsBuilder.limitResultsSince(Date(since))
                queryArgsBuilder.setResultPageSize(effectiveBatchSize)
            } else {
                // Backward pagination for older messages
                effectiveBatchSize = limit
                queryArgsBuilder.limitResultsBefore(Date(before))
                queryArgsBuilder.setResultPageSize(effectiveBatchSize)
            }

            val collectedPairs = mamSemaphore.withPermit {
                val allPairs = mutableListOf<Pair<Message, Date?>>()
                val seenKeys = HashSet<String>()
                val chunkBuffer = mutableListOf<Pair<Message, Date?>>()

                suspend fun processAndEmit(pairs: List<Pair<Message, Date?>>) {
                    val subDeduped = mutableListOf<Pair<Message, Date?>>()
                    for (pair in pairs) {
                        val msg = pair.first
                        val serverMsgId = try {
                            org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(msg)?.id?.trim()?.ifBlank { null }
                        } catch (_: Throwable) {
                            null
                        }
                        val stanzaId = msg.stanzaId?.trim()?.ifBlank { null }
                        val dedupKey = when {
                            serverMsgId != null -> "srv:$serverMsgId"
                            stanzaId != null -> "sid:$stanzaId"
                            else -> null
                        }
                        if (dedupKey == null || seenKeys.add(dedupKey)) {
                            subDeduped.add(pair)
                            allPairs.add(pair)
                        }
                    }
                    if (subDeduped.isNotEmpty()) {
                        chunkBuffer.addAll(subDeduped)
                        while (chunkBuffer.size >= 50) {
                            val chunk = chunkBuffer.take(50)
                            onChunkReady(chunk)
                            chunkBuffer.subList(0, 50).clear()
                        }
                    }
                }

                val query = mamManager.queryArchive(queryArgsBuilder.build())
                processAndEmit(extractMamPairsFromQuery(query))

                if (since > 0L) {
                    // Granular delta pagination forward
                    var pagesFetched = 1
                    val maxDeltaPages = 15
                    while (!query.isComplete && pagesFetched < maxDeltaPages) {
                        val nextPage = query.pageNext(effectiveBatchSize)
                        if (nextPage.isEmpty()) break
                        val pagePairs = extractMamPairsFromQuery(query)
                        val resolvedPagePairs = if (pagePairs.size == nextPage.size) {
                            pagePairs
                        } else {
                            nextPage.map { msg ->
                                msg to org.jivesoftware.smackx.delay.DelayInformationManager.getDelayInformation(msg)?.stamp
                            }
                        }
                        processAndEmit(resolvedPagePairs)
                        pagesFetched++
                    }
                    if (!query.isComplete) {
                        val tailArgsBuilder = MamManager.MamQueryArgs.builder()
                        if (!isMuc) {
                            tailArgsBuilder.limitResultsToJid(bareJid)
                        }
                        tailArgsBuilder.queryLastPage()
                        tailArgsBuilder.setResultPageSize(effectiveBatchSize)
                        val tailQuery = mamManager.queryArchive(tailArgsBuilder.build())
                        processAndEmit(extractMamPairsFromQuery(tailQuery))
                    }
                }

                if (chunkBuffer.isNotEmpty()) {
                    onChunkReady(chunkBuffer.toList())
                    chunkBuffer.clear()
                }

                allPairs.toList()
            }
            Result.success(collectedPairs)
        } catch (e: org.jivesoftware.smack.SmackException.NoResponseException) {
            Log.w(TAG, "MAM history fetch TIMEOUT for $roomJid (30s). Server may be busy or archive is large.")
            Result.failure(e)
        } catch (e: org.jivesoftware.smack.XMPPException.XMPPErrorException) {
            val condition = e.stanzaError?.condition
            if (condition == StanzaError.Condition.feature_not_implemented ||
                condition == StanzaError.Condition.service_unavailable ||
                condition == StanzaError.Condition.item_not_found
            ) {
                val conn = connectionManager.getRawConnection()
                if (!resolvedIsMuc && conn != null) {
                    val personalCacheKey = "${System.identityHashCode(conn)}_${conn.user?.asBareJid()}"
                    personalMamSupportCache[personalCacheKey] = false
                }
                Log.i(TAG, "MAM not supported or unavailable for $roomJid ($condition), skipping history fetch.")
                Result.success(emptyList())
            } else {
                Log.w(TAG, "Failed to fetch MAM history for $roomJid: ${e.message}")
                Result.failure(e)
            }
        } catch (e: Exception) {
            val msg = e.message ?: "Unknown error"
            if (msg.contains("Broken pipe") || msg.contains("not connected")) {
                Log.w(TAG, "MAM fetch failed for $roomJid due to connection issue: $msg")
            } else {
                Log.e(TAG, "Failed to fetch MAM history for $roomJid: $msg", e)
            }
            Result.failure(e)
        }
    }

    /**
     * Fetches historical messages from the server using XEP-0313 (MAM).
     *
     * @param roomJid Bare JID of the room or contact
     * @param since Timestamp to start fetching from (exclusive)
     * @param before Timestamp upper bound for backward pagination
     * @param limit Maximum number of messages to fetch
     */
    suspend fun fetchMamHistory(
        roomJid: String,
        since: Long = 0L,
        before: Long = 0L,
        limit: Int = 50,
        onChunkReady: suspend (List<Message>) -> Unit = {}
    ): Result<List<Message>> {
        return fetchMamHistoryWithTimestamps(
            roomJid = roomJid,
            since = since,
            before = before,
            limit = limit,
            onChunkReady = { pairs ->
                onChunkReady(pairs.map { it.first })
            }
        ).map { pairs -> pairs.map { it.first } }
    }
}

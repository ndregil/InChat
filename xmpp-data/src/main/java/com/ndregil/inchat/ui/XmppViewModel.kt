package com.ndregil.inchat.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.local.entity.RoomConfigEntity
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.DiscoveredRoom
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.PublicDirectoryRoom
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.ServerDiscoResult
import com.ndregil.inchat.data.model.StanzaLog
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.network.OmemoEncryptionManager
import com.ndregil.inchat.data.network.OmemoUndecidedDevice
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.data.repository.SendMessageOutcome
import com.ndregil.inchat.data.repository.XmppRepository
import org.jivesoftware.smackx.omemo.trust.TrustState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

sealed class RegistrationState {
    object Idle : RegistrationState()
    object Registering : RegistrationState()
    data class Success(val jid: String, val autoLoggingIn: Boolean) : RegistrationState()
    data class Error(val message: String, val isTlsError: Boolean = false) : RegistrationState()
    data class CaptchaChallengeRequired(val challenge: com.ndregil.inchat.data.network.CaptchaChallengeData) : RegistrationState()
    data class WebRegistrationRequired(
        val domain: String,
        val url: String,
        val instructions: String? = null
    ) : RegistrationState()
}

data class WhisperNotificationToken(
    val token: Long = System.nanoTime(),
    val roomJid: String,
    val senderNickname: String
)

data class FeedNotificationToken(
    val token: Long = System.nanoTime(),
    val postId: String? = null,
    val commentId: String? = null,
    val openComments: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class XmppViewModel(application: Application) : AndroidViewModel(application) {

    val repository = XmppRepository.getInstance(application)

    val connectionStatus: StateFlow<ConnectionStatus> = repository.connectionStatus
    val connectionError: StateFlow<String?> = repository.connectionError
    val currentAccount: StateFlow<XmppAccount> = repository.currentAccount
    val stanzaLogs: StateFlow<List<StanzaLog>> = repository.stanzaLogs
    val allRoomOccupants: StateFlow<Map<String, List<RoomOccupant>>> = repository.roomOccupants
    val rosterContacts: StateFlow<List<RosterContact>> = repository.rosterContacts
    val rosterPresenceMap: StateFlow<Map<String, UserPresence>> = repository.rosterPresenceMap
    val isRosterLoading: StateFlow<Boolean> = repository.isRosterLoading
    val blockedJids: StateFlow<Set<String>> = repository.blockedJids
    val autoApproveSubscription: StateFlow<Boolean> = repository.autoApproveSubscription
    fun setAutoApproveSubscription(enabled: Boolean) {
        repository.setAutoApproveSubscription(enabled)
    }
    val myPresence: StateFlow<UserPresence> = repository.userPresence
    val myStatusMessage: StateFlow<String> = repository.userStatusMessage
    val currentCall: StateFlow<com.ndregil.inchat.data.model.CallInfo?> = repository.currentCall
    val callLocalVideoTrack: StateFlow<org.webrtc.VideoTrack?> = repository.callLocalVideoTrack
    val callRemoteVideoTrack: StateFlow<org.webrtc.VideoTrack?> = repository.callRemoteVideoTrack
    val callEglBaseContext: org.webrtc.EglBase.Context
        get() = repository.callEglBaseContext
    
    val myAvatar: StateFlow<ByteArray?> = combine(
        currentAccount,
        repository.smackAvatarManager.avatarUpdates.onStart { emit("") }
    ) { acc, _ ->
        val myJid = acc.jid.ifBlank {
            if (acc.username.isNotBlank() && acc.domain.isNotBlank()) {
                "${acc.username.trim()}@${acc.domain.trim()}"
            } else ""
        }
        if (myJid.isBlank()) null else repository.smackAvatarManager.getAvatar(myJid)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val translationPreferences: StateFlow<com.ndregil.inchat.data.model.TranslationPreferences> =
        repository.translationPreferences.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.ndregil.inchat.data.model.TranslationPreferences()
        )

    fun updateTranslationPreferences(prefs: com.ndregil.inchat.data.model.TranslationPreferences) {
        viewModelScope.launch {
            repository.updateTranslationPreferences(prefs)
        }
    }

    fun translateMessage(messageId: String) {
        viewModelScope.launch {
            val targetLang = translationPreferences.value.targetLanguageCode
            val result = repository.translateMessage(messageId, targetLang)
            if (result.isNullOrBlank()) {
                autoJoinToastStatus.value = "Tidak dapat menerjemahkan pesan ini. Periksa koneksi internet."
            }
        }
    }

    sealed class PendingOmemoBypassAction {
        abstract val targetJid: String
        abstract val failedMessageId: String
        abstract val reason: String

        data class TextOrLocation(
            override val targetJid: String,
            override val failedMessageId: String,
            override val reason: String,
            val text: String,
            val myNickname: String,
            val replyToMessageId: String? = null,
            val replyToSender: String? = null,
            val replyToText: String? = null
        ) : PendingOmemoBypassAction()

        data class FileAttachment(
            override val targetJid: String,
            override val failedMessageId: String,
            override val reason: String,
            val uri: android.net.Uri,
            val fileName: String,
            val fileSize: Long,
            val mimeType: String,
            val myNickname: String,
            val description: String,
            val fromRosterContact: Boolean = false
        ) : PendingOmemoBypassAction()

        data class VoiceNote(
            override val targetJid: String,
            override val failedMessageId: String,
            override val reason: String,
            val audioFile: java.io.File,
            val durationSeconds: Int,
            val myNickname: String
        ) : PendingOmemoBypassAction()
    }

    sealed class PendingOmemoTrustAction {
        abstract val targetJid: String
        abstract val failedMessageId: String
        abstract val devices: List<OmemoUndecidedDevice>
        abstract val reason: String
        abstract val retryAttempted: Boolean

        data class TextOrLocation(
            override val targetJid: String,
            override val failedMessageId: String,
            override val devices: List<OmemoUndecidedDevice>,
            override val reason: String,
            override val retryAttempted: Boolean = false,
            val text: String,
            val myNickname: String,
            val replyToMessageId: String? = null,
            val replyToSender: String? = null,
            val replyToText: String? = null
        ) : PendingOmemoTrustAction()

        data class FileAttachment(
            override val targetJid: String,
            override val failedMessageId: String,
            override val devices: List<OmemoUndecidedDevice>,
            override val reason: String,
            override val retryAttempted: Boolean = false,
            val uri: android.net.Uri,
            val fileName: String,
            val fileSize: Long,
            val mimeType: String,
            val myNickname: String,
            val description: String,
            val fromRosterContact: Boolean = false
        ) : PendingOmemoTrustAction()

        data class VoiceNote(
            override val targetJid: String,
            override val failedMessageId: String,
            override val devices: List<OmemoUndecidedDevice>,
            override val reason: String,
            override val retryAttempted: Boolean = false,
            val audioFile: java.io.File,
            val durationSeconds: Int,
            val myNickname: String
        ) : PendingOmemoTrustAction()
    }

    val omemoEnabledJids: StateFlow<Set<String>> = repository.omemoEncryptionManager.omemoEnabledJids
    val contactOmemoSupport: StateFlow<Map<String, Boolean?>> = repository.omemoEncryptionManager.contactOmemoSupport
    val autoTrustOmemo: StateFlow<Boolean> = repository.omemoEncryptionManager.autoTrustDevices

    private val _pendingOmemoBypass = MutableStateFlow<PendingOmemoBypassAction?>(null)
    val pendingOmemoBypass: StateFlow<PendingOmemoBypassAction?> = _pendingOmemoBypass.asStateFlow()

    private val _pendingOmemoTrust = MutableStateFlow<PendingOmemoTrustAction?>(null)
    val pendingOmemoTrust: StateFlow<PendingOmemoTrustAction?> = _pendingOmemoTrust.asStateFlow()

    fun isOmemoEnabledFor(jid: String): Boolean = repository.omemoEncryptionManager.isOmemoEnabledFor(jid)

    fun setOmemoEnabledFor(jid: String, enabled: Boolean) {
        repository.omemoEncryptionManager.setOmemoEnabledFor(jid, enabled)
        if (enabled) {
            refreshOmemoSupportFor(jid)
        }
    }

    fun refreshOmemoSupportFor(jid: String) {
        val bare = repository.omemoEncryptionManager.toBareJid(jid)
        if (bare.isBlank() || repository.isMucJid(bare)) return
        viewModelScope.launch {
            repository.omemoEncryptionManager.checkOmemoSupport(bare, forceRefresh = true)
        }
    }

    fun dismissOmemoBypassPrompt() {
        _pendingOmemoBypass.value = null
    }

    fun dismissOmemoTrustPrompt() {
        _pendingOmemoTrust.value = null
    }

    fun confirmTrustOmemoDevicesAndRetry() {
        val pending = _pendingOmemoTrust.value ?: return
        _pendingOmemoTrust.value = null

        if (pending.retryAttempted) {
            autoJoinToastStatus.value = pending.reason
            return
        }

        val trustableDevices = pending.devices.filter { it.fingerprint != null }
        val skippedCount = pending.devices.size - trustableDevices.size

        if (trustableDevices.isEmpty()) {
            autoJoinToastStatus.value = AppRes.str(
                getApplication(),
                "omemo_trust_none_trustable",
                skippedCount.coerceAtLeast(1)
            )
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            trustableDevices.forEach { item ->
                trustOmemoIdentity(item.device, item.fingerprint!!, TrustState.trusted)
            }
            if (skippedCount > 0) {
                autoJoinToastStatus.value = AppRes.str(
                    getApplication(),
                    "omemo_trust_skipped_null_fp",
                    skippedCount
                )
            }

            // Hapus record gagal sementara sebelum mengirim ulang agar tidak terjadi duplikasi
            repository.deleteMessageById(pending.failedMessageId)

            val retryOutcome = when (pending) {
                is PendingOmemoTrustAction.TextOrLocation -> {
                    repository.sendMessage(
                        roomJid = pending.targetJid,
                        text = pending.text,
                        myNickname = pending.myNickname,
                        replyToMessageId = pending.replyToMessageId,
                        replyToSender = pending.replyToSender,
                        replyToText = pending.replyToText
                    )
                }
                is PendingOmemoTrustAction.FileAttachment -> {
                    if (pending.fromRosterContact) {
                        repository.sendFileToContact(
                            targetJid = pending.targetJid,
                            uri = pending.uri,
                            fileName = pending.fileName,
                            fileSize = pending.fileSize,
                            mimeType = pending.mimeType,
                            description = pending.description
                        )
                    } else {
                        repository.sendFile(
                            roomJid = pending.targetJid,
                            uri = pending.uri,
                            fileName = pending.fileName,
                            fileSize = pending.fileSize,
                            mimeType = pending.mimeType,
                            myNickname = pending.myNickname,
                            description = pending.description
                        )
                    }
                }
                is PendingOmemoTrustAction.VoiceNote -> {
                    repository.sendVoiceMessage(
                        roomJid = pending.targetJid,
                        audioFile = pending.audioFile,
                        durationSeconds = pending.durationSeconds,
                        myNickname = pending.myNickname
                    )
                }
            }

            when (retryOutcome) {
                is SendMessageOutcome.Sent -> Unit
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    // Maksimal 1 kali retry otomatis: tampilkan error biasa tanpa membuka dialog lagi
                    autoJoinToastStatus.value = retryOutcome.reason
                }
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = when (pending) {
                        is PendingOmemoTrustAction.TextOrLocation -> PendingOmemoBypassAction.TextOrLocation(
                            targetJid = pending.targetJid,
                            failedMessageId = retryOutcome.failedMessageId,
                            reason = retryOutcome.reason,
                            text = pending.text,
                            myNickname = pending.myNickname,
                            replyToMessageId = pending.replyToMessageId,
                            replyToSender = pending.replyToSender,
                            replyToText = pending.replyToText
                        )
                        is PendingOmemoTrustAction.FileAttachment -> PendingOmemoBypassAction.FileAttachment(
                            targetJid = pending.targetJid,
                            failedMessageId = retryOutcome.failedMessageId,
                            reason = retryOutcome.reason,
                            uri = pending.uri,
                            fileName = pending.fileName,
                            fileSize = pending.fileSize,
                            mimeType = pending.mimeType,
                            myNickname = pending.myNickname,
                            description = pending.description,
                            fromRosterContact = pending.fromRosterContact
                        )
                        is PendingOmemoTrustAction.VoiceNote -> PendingOmemoBypassAction.VoiceNote(
                            targetJid = pending.targetJid,
                            failedMessageId = retryOutcome.failedMessageId,
                            reason = retryOutcome.reason,
                            audioFile = pending.audioFile,
                            durationSeconds = pending.durationSeconds,
                            myNickname = pending.myNickname
                        )
                    }
                }
                is SendMessageOutcome.Failed -> {
                    autoJoinToastStatus.value = retryOutcome.reason
                }
            }
        }
    }

    fun confirmSendWithoutEncryptionOnce() {
        val pending = _pendingOmemoBypass.value ?: return
        _pendingOmemoBypass.value = null
        viewModelScope.launch(Dispatchers.IO) {
            // Hapus record gagal sementara agar digantikan satu pengiriman plaintext untuk pesan ini saja (saklar tetap ON)
            repository.deleteMessageById(pending.failedMessageId)
            when (pending) {
                is PendingOmemoBypassAction.TextOrLocation -> {
                    val outcome = repository.sendMessage(
                        roomJid = pending.targetJid,
                        text = pending.text,
                        myNickname = pending.myNickname,
                        replyToMessageId = pending.replyToMessageId,
                        replyToSender = pending.replyToSender,
                        replyToText = pending.replyToText,
                        allowPlaintextOnce = true
                    )
                    if (outcome is SendMessageOutcome.Failed) {
                        autoJoinToastStatus.value = "Gagal mengirim pesan: ${outcome.reason}"
                    }
                }
                is PendingOmemoBypassAction.FileAttachment -> {
                    val outcome = if (pending.fromRosterContact) {
                        repository.sendFileToContact(
                            targetJid = pending.targetJid,
                            uri = pending.uri,
                            fileName = pending.fileName,
                            fileSize = pending.fileSize,
                            mimeType = pending.mimeType,
                            description = pending.description,
                            allowPlaintextOnce = true
                        )
                    } else {
                        repository.sendFile(
                            roomJid = pending.targetJid,
                            uri = pending.uri,
                            fileName = pending.fileName,
                            fileSize = pending.fileSize,
                            mimeType = pending.mimeType,
                            myNickname = pending.myNickname,
                            description = pending.description,
                            allowPlaintextOnce = true
                        )
                    }
                    if (outcome is SendMessageOutcome.Failed) {
                        autoJoinToastStatus.value = "Gagal mengirim berkas: ${outcome.reason}"
                    }
                }
                is PendingOmemoBypassAction.VoiceNote -> {
                    val outcome = repository.sendVoiceMessage(
                        roomJid = pending.targetJid,
                        audioFile = pending.audioFile,
                        durationSeconds = pending.durationSeconds,
                        myNickname = pending.myNickname,
                        allowPlaintextOnce = true
                    )
                    if (outcome is SendMessageOutcome.Failed) {
                        autoJoinToastStatus.value = "Gagal mengirim pesan suara: ${outcome.reason}"
                    }
                }
            }
        }
    }

    fun setAutoTrustOmemo(enabled: Boolean) = repository.omemoEncryptionManager.setAutoTrustDevices(enabled)
    fun getOwnOmemoFingerprint(): String? = repository.omemoEncryptionManager.getOwnFingerprint()
    fun getOwnOmemoDeviceId(): Int? = repository.omemoEncryptionManager.getOwnDeviceId()

    suspend fun getActiveFingerprints(jid: String): Map<org.jivesoftware.smackx.omemo.internal.OmemoDevice, String> =
        repository.omemoEncryptionManager.getActiveFingerprints(jid)

    fun trustOmemoIdentity(device: org.jivesoftware.smackx.omemo.internal.OmemoDevice, fp: org.jivesoftware.smackx.omemo.trust.OmemoFingerprint, state: org.jivesoftware.smackx.omemo.trust.TrustState) =
        repository.omemoEncryptionManager.setTrust(device, fp, state)

    val autoJoinToastStatus = MutableStateFlow<String?>(null)
    fun clearAutoJoinToastStatus() { autoJoinToastStatus.value = null }

    val isUploadingFile: StateFlow<Boolean> = repository.isUploadingFile

    val isSyncingBookmarks = MutableStateFlow(false)
    fun syncBookmarks() {
        viewModelScope.launch {
            isSyncingBookmarks.value = true
            try {
                repository.syncServerBookmarks()
                autoJoinToastStatus.value = "Favorit berhasil disinkronkan dari server."
            } catch (e: Exception) {
                Log.e("XmppViewModel", "Gagal sinkronisasi favorit: ${e.message}")
                autoJoinToastStatus.value = "Gagal sinkronisasi: ${e.message}"
            } finally {
                isSyncingBookmarks.value = false
            }
        }
    }

    private val _avatarRevision = MutableStateFlow(0)
    val avatarRevision: StateFlow<Int> = _avatarRevision
        .debounce(300)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun getRoomAvatar(roomJid: String): ByteArray? {
        return repository.getRoomAvatar(roomJid)
    }

    val ownersList = MutableStateFlow<List<com.ndregil.inchat.data.model.MucAffiliate>>(emptyList())
    val adminsList = MutableStateFlow<List<com.ndregil.inchat.data.model.MucAffiliate>>(emptyList())
    val membersList = MutableStateFlow<List<com.ndregil.inchat.data.model.MucAffiliate>>(emptyList())
    val outcastsList = MutableStateFlow<List<com.ndregil.inchat.data.model.MucAffiliate>>(emptyList())
    val isLoadingAffiliations = MutableStateFlow(false)

    val themePreferences: StateFlow<com.ndregil.inchat.data.model.ThemePreferences> = repository.themePreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.ndregil.inchat.data.model.ThemePreferences()
    )

    fun updateThemePreferences(prefs: com.ndregil.inchat.data.model.ThemePreferences) {
        viewModelScope.launch {
            repository.updateThemePreferences(prefs)
        }
    }

    init {
        viewModelScope.launch {
            repository.autoJoinEvents.collect { msg ->
                autoJoinToastStatus.value = msg
            }
        }
        viewModelScope.launch {
            repository.smackAvatarManager.avatarUpdates.collect {
                _avatarRevision.value += 1
            }
        }
    }

    // Search filter query
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Raw rooms list
    val allRooms: StateFlow<List<XmppRoom>> = repository.rooms.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val groupRooms: StateFlow<List<XmppRoom>> = allRooms.map { rooms ->
        rooms.filter { it.isGroupChat }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val directChats: StateFlow<List<XmppRoom>> = combine(allRooms, rosterContacts) { rooms, contacts ->
        val contactByBare = contacts.associateBy { it.jid.trim().substringBefore("/").lowercase() }
        rooms.filter { room ->
            !room.isGroupChat &&
            room.lastMessageText.isNotBlank() &&
            room.lastMessageText != "Sinkronisasi dari server" &&
            room.lastMessageText != "Ruangan disimpan ke favorit" &&
            room.lastMessageText != "Baru saja bergabung" &&
            room.lastMessageText != "Sinkronisasi Favorit" &&
            room.lastMessageText != "Obrolan Langsung (1-on-1)" &&
            room.lastMessageText != "Ruangan MUC"
        }.map { room ->
            val contact = contactByBare[room.jid.trim().substringBefore("/").lowercase()]
            val resolvedName = contact?.displayName?.takeIf { it.isNotBlank() }
            if (resolvedName != null && room.name != resolvedName) room.copy(name = resolvedName) else room
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Room Configurations (persisted in Room DB)
    val roomConfigs: StateFlow<List<RoomConfigEntity>> = repository.roomConfigs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Filtered rooms
    val filteredRooms: StateFlow<List<XmppRoom>> = combine(groupRooms, _searchQuery) { rooms, query ->
        if (query.isBlank()) {
            rooms
        } else {
            rooms.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.jid.contains(query, ignoreCase = true) ||
                it.topic.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredDirectChats: StateFlow<List<XmppRoom>> = combine(directChats, _searchQuery) { rooms, query ->
        if (query.isBlank()) {
            rooms
        } else {
            rooms.filter {
                it.name.contains(query, ignoreCase = true) ||
                it.jid.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Saved / Bookmarked rooms
    val savedRooms: StateFlow<List<XmppRoom>> = combine(groupRooms, roomConfigs) { rooms, configs ->
        val bookmarkedConfigJids = configs.filter { it.isBookmarked }.map { it.roomJid }.toSet()
        rooms.filter { it.isBookmarked || bookmarkedConfigJids.contains(it.jid) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedDirectChats: StateFlow<List<XmppRoom>> = combine(directChats, roomConfigs) { rooms, configs ->
        val bookmarkedConfigJids = configs.filter { it.isBookmarked }.map { it.roomJid }.toSet()
        rooms.filter { it.isBookmarked || bookmarkedConfigJids.contains(it.jid) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Currently selected / active room JID
    private val _selectedRoomJid = MutableStateFlow<String?>(null)
    val selectedRoomJid: StateFlow<String?> = _selectedRoomJid.asStateFlow()

    // Active room object with graceful fallback or virtual room for new chats
    val activeRoom: StateFlow<XmppRoom?> = combine(allRooms, rosterContacts, _selectedRoomJid) { rooms, contacts, jid ->
        if (jid == null) {
            return@combine null
        }

        val bareJid = jid.trim().substringBefore("/")
        val contactMatch = contacts.find {
            it.jid.trim().substringBefore("/").equals(bareJid, ignoreCase = true)
        }
        val contactDisplayName = contactMatch?.displayName?.takeIf { it.isNotBlank() }

        val found = rooms.find { it.jid.equals(jid, ignoreCase = true) }
        if (found != null) {
            return@combine if (!found.isGroupChat && contactDisplayName != null && found.name != contactDisplayName) {
                found.copy(name = contactDisplayName)
            } else {
                found
            }
        }

        // If JID is specified but not in DB yet, create a "virtual" placeholder room
        // so that messages can be sent and received immediately.
        val isGroup = jid.contains("conference.", ignoreCase = true) || jid.contains("muc.", ignoreCase = true)
        XmppRoom(
            jid = jid,
            name = if (!isGroup && contactDisplayName != null) contactDisplayName else jid.substringBefore("@"),
            topic = if (isGroup) "Ruangan MUC" else "Obrolan Langsung (1-on-1)",
            isGroupChat = isGroup,
            isJoined = isGroup,
            isBookmarked = false,
            lastMessageText = ""
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly, // Use Eagerly to keep activeRoom ready
        initialValue = null
    )

    private companion object {
        const val DEFAULT_LIMIT = 100
    }

    private val _roomMessageLimits = MutableStateFlow<Map<String, Int>>(emptyMap())
    val isLoadingOlderMessages = MutableStateFlow(false)

    // Messages for active room
    val activeRoomMessages: StateFlow<List<XmppMessage>> =
        combine(_selectedRoomJid, _roomMessageLimits) { jid, limits ->
            jid to (limits[jid] ?: DEFAULT_LIMIT)
        }
            .distinctUntilChanged()
            .flatMapLatest { (jid, limit) ->
                if (jid.isNullOrBlank()) flowOf(emptyList())
                else (repository.getMessagesForRoom(jid, maxCount = limit) ?: flowOf(emptyList()))
                    .catch { emit(emptyList()) }
            }
            .combine(rosterContacts) { msgs, contacts ->
                if (msgs.isEmpty() || contacts.isEmpty()) return@combine msgs
                val contactByBare = contacts.associateBy { it.jid.trim().substringBefore("/").lowercase() }
                msgs.map { msg ->
                    if (!msg.isMine &&
                        msg.messageType != MessageType.GROUPCHAT &&
                        msg.messageType != MessageType.WHISPER &&
                        !repository.isMucJid(msg.roomJid)
                    ) {
                        val senderBare = msg.senderJid.trim().substringBefore("/").lowercase()
                            .ifBlank { msg.roomJid.trim().substringBefore("/").lowercase() }
                        val roomBare = msg.roomJid.trim().substringBefore("/").lowercase()
                        val contact = contactByBare[senderBare] ?: contactByBare[roomBare]
                        val displayName = contact?.displayName?.takeIf { it.isNotBlank() }
                        if (displayName != null && msg.senderNickname != displayName) {
                            msg.copy(senderNickname = displayName)
                        } else {
                            msg
                        }
                    } else {
                        msg
                    }
                }
            }
            .combine(themePreferences) { msgs, prefs ->
                if (!prefs.showRoomPresenceMessages) {
                    msgs.filterNot { msg ->
                        msg.messageType == MessageType.SYSTEM_JOIN ||
                        msg.messageType == MessageType.SYSTEM_LEAVE ||
                        msg.messageType == MessageType.SYSTEM_STATUS
                    }
                } else {
                    msgs
                }
            }
            .conflate()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun loadOlderMessagesForActiveRoom(onComplete: (Int) -> Unit = {}) {
        val room = activeRoom.value ?: return
        val currentLimit = _roomMessageLimits.value[room.jid] ?: 100
        if (currentLimit >= 300) {
            onComplete(0)
            return
        }

        val newLimit = (currentLimit + 50).coerceAtMost(300)
        _roomMessageLimits.value = _roomMessageLimits.value + (room.jid to newLimit)


        viewModelScope.launch {
            isLoadingOlderMessages.value = true
            try {
                val fetchedCount = repository.loadOlderMamHistory(room.jid, limit = 100)
                onComplete(fetchedCount)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "Gagal memuat MAM history terdahulu untuk ${room.jid}: ${e.message}")
                onComplete(0)
            } finally {
                isLoadingOlderMessages.value = false
            }
        }
    }

    // Occupants for active room
    val activeRoomOccupants: StateFlow<List<RoomOccupant>> = combine(allRoomOccupants, activeRoom, _selectedRoomJid) { map, room, selectedJid ->
        val jid = room?.jid ?: selectedJid
        if (jid != null) {
            val norm = jid.trim().lowercase()
            map[jid] ?: map[norm] ?: map.entries.firstOrNull { it.key.equals(jid.trim(), ignoreCase = true) }?.value ?: emptyList()
        } else emptyList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Moderation History for active room
    val activeRoomModerationHistory: StateFlow<List<XmppMessage>> = activeRoomMessages.map { list ->
        list.filter { it.messageType == MessageType.MODERATION }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Public Directory & XEP-0030 Service Discovery
    private val _directoryRooms = MutableStateFlow<List<PublicDirectoryRoom>>(emptyList())
    val directoryRooms: StateFlow<List<PublicDirectoryRoom>> = _directoryRooms.asStateFlow()

    private val _isDirectoryLoading = MutableStateFlow(false)
    val isDirectoryLoading: StateFlow<Boolean> = _isDirectoryLoading.asStateFlow()

    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = repository.discoveredRooms
    val isDiscovering: StateFlow<Boolean> = repository.isDiscovering
    val mucServiceDomains: StateFlow<List<String>> = repository.mucServiceDomains
    val serverDiscoResult: StateFlow<ServerDiscoResult> = repository.serverDiscoResult
    val isDiscoServerLoading: StateFlow<Boolean> = repository.isDiscoServerLoading

    // Local Service Discovery
    private val _discoveredServices = MutableStateFlow<List<com.ndregil.inchat.data.model.DiscoveredItem>>(emptyList())
    val discoveredServices: StateFlow<List<com.ndregil.inchat.data.model.DiscoveredItem>> = _discoveredServices.asStateFlow()

    private val _isServicesLoading = MutableStateFlow(false)
    val isServicesLoading: StateFlow<Boolean> = _isServicesLoading.asStateFlow()

    fun discoverLocalServices() {
        viewModelScope.launch {
            _isServicesLoading.value = true
            try {
                val domain = currentAccount.value.domain.ifBlank { "trashserver.net" }
                val result = repository.smackDiscoManager.discoverItems(domain)
                val items = result.getOrElse { emptyList() }
                if (items.isNotEmpty()) {
                    _discoveredServices.value = items
                } else {
                    _discoveredServices.value = listOf(
                        com.ndregil.inchat.data.model.DiscoveredItem(
                            jid = "conference.$domain",
                            name = "Multi-User Chat (MUC)",
                            node = "rooms"
                        ),
                        com.ndregil.inchat.data.model.DiscoveredItem(
                            jid = "upload.$domain",
                            name = "HTTP File Upload (XEP-0363)",
                            node = "upload"
                        ),
                        com.ndregil.inchat.data.model.DiscoveredItem(
                            jid = "proxy.$domain",
                            name = "SOCKS5 Bytestreams Proxy",
                            node = "bytestreams"
                        ),
                        com.ndregil.inchat.data.model.DiscoveredItem(
                            jid = "pubsub.$domain",
                            name = "Publish-Subscribe (PubSub / PEP)",
                            node = "pubsub"
                        ),
                        com.ndregil.inchat.data.model.DiscoveredItem(
                            jid = "vjud.$domain",
                            name = "User Directory (JUD / XEP-0055)",
                            node = "directory"
                        )
                    )
                }
            } catch (e: Exception) {
                val domain = currentAccount.value.domain.ifBlank { "trashserver.net" }
                _discoveredServices.value = listOf(
                    com.ndregil.inchat.data.model.DiscoveredItem(
                        jid = "conference.$domain",
                        name = "Multi-User Chat (MUC)",
                        node = "rooms"
                    ),
                    com.ndregil.inchat.data.model.DiscoveredItem(
                        jid = "upload.$domain",
                        name = "HTTP File Upload (XEP-0363)",
                        node = "upload"
                    ),
                    com.ndregil.inchat.data.model.DiscoveredItem(
                        jid = "proxy.$domain",
                        name = "SOCKS5 Bytestreams Proxy",
                        node = "bytestreams"
                    ),
                    com.ndregil.inchat.data.model.DiscoveredItem(
                        jid = "pubsub.$domain",
                        name = "Publish-Subscribe (PubSub / PEP)",
                        node = "pubsub"
                    ),
                    com.ndregil.inchat.data.model.DiscoveredItem(
                        jid = "vjud.$domain",
                        name = "User Directory (JUD / XEP-0055)",
                        node = "directory"
                    )
                )
            } finally {
                _isServicesLoading.value = false
            }
        }
    }

    // UI state flags
    val isRosterSheetOpen = MutableStateFlow(false)
    val isTopicModalOpen = MutableStateFlow(false)
    val isJoinCreateDialogOpen = MutableStateFlow(false)
    val isStanzaConsoleOpen = MutableStateFlow(false)
    val isThemeWallpaperDialogOpen = MutableStateFlow(false)
    val isRoomConfigOpen = MutableStateFlow(false)
    val isAdminPanelOpen = MutableStateFlow(false)
    val roomAdminInfo = MutableStateFlow<org.jivesoftware.smackx.muc.RoomInfo?>(null)
    val targetManagementRoom = MutableStateFlow<XmppRoom?>(null)

    fun clearTargetManagementRoom() {
        targetManagementRoom.value = null
    }
    val whisperTargetOccupant = MutableStateFlow<RoomOccupant?>(null)
    val replyingToMessage = MutableStateFlow<XmppMessage?>(null)
    private val _inputFocusTrigger = MutableStateFlow(0)
    val inputFocusTrigger: StateFlow<Int> = _inputFocusTrigger.asStateFlow()
    private var lastReplyMentionPrefix: String? = null

    init {
        viewModelScope.launch {
            isStanzaConsoleOpen.collect { isOpen ->
                repository.setStanzaLoggingEnabled(isOpen)
            }
        }
    }

    // Theme state - observe persisted themePreferences and update DataStore
    val isDarkMode: StateFlow<Boolean?> = themePreferences.map { it.isDarkModeOverride }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    fun toggleDarkMode(currentSystemDark: Boolean) {
        val currentEffectiveDark = isDarkMode.value ?: currentSystemDark
        val newDarkOverride = !currentEffectiveDark
        viewModelScope.launch {
            val currentPrefs = themePreferences.value
            repository.updateThemePreferences(currentPrefs.copy(isDarkModeOverride = newDarkOverride))
        }
    }

    // ...

    val roomConfigStatus = MutableStateFlow<String?>(null)
    val isRoomConfigLoading = MutableStateFlow(false)

    val joinStatus = MutableStateFlow<String?>(null)
    val isJoinLoading = MutableStateFlow(false)

    fun clearJoinStatus() {
        joinStatus.value = null
    }

    fun clearRoomConfigStatus() {
        roomConfigStatus.value = null
    }
    fun configureRoom(
        roomJid: String,
        roomName: String?,
        description: String?,
        subject: String?,
        isPersistent: Boolean,
        isPublic: Boolean,
        isMembersOnly: Boolean,
        isModerated: Boolean = false,
        allowSubjectChange: Boolean = true,
        password: String? = null,
        notificationMode: Int = 0,
        maxUsers: Int? = null,
        enableLogging: Boolean = true,
        allowInvites: Boolean = true,
        whois: String? = null
    ) {
        viewModelScope.launch {
            isRoomConfigLoading.value = true
            roomConfigStatus.value = "Menyimpan konfigurasi ruangan MUC..."
            
            // Persist notification preference locally
            val config = repository.getRoomConfigSync(roomJid)
            if (config != null) {
                repository.saveRoomConfig(config.copy(notificationMode = notificationMode))
            }

            val result = repository.configureRoom(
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
            result.fold(
                onSuccess = {
                    roomConfigStatus.value = "Konfigurasi ruangan berhasil diperbarui!"
                    isRoomConfigOpen.value = false
                    isAdminPanelOpen.value = false
                },
                onFailure = { err ->
                    roomConfigStatus.value = "Gagal memperbarui ruangan: ${err.localizedMessage}"
                }
            )
            isRoomConfigLoading.value = false
        }
    }

    fun openAdminPanel(roomJid: String) {
        viewModelScope.launch {
            val info = repository.getRoomInfo(roomJid)
            roomAdminInfo.value = info.getOrNull()
            isAdminPanelOpen.value = true
        }
    }

    fun openRoomManagementForBookmark(roomJid: String, actionType: String) {
        viewModelScope.launch {
            isRoomConfigLoading.value = true
            roomConfigStatus.value = "Memeriksa status kepemilikan room..."
            try {
                val entity = repository.getRoomEntity(roomJid)
                val knownRoom = allRooms.value.find { it.jid.equals(roomJid, ignoreCase = true) }
                    ?: (if (entity != null) {
                        XmppRoom(
                            jid = entity.jid,
                            name = entity.name,
                            topic = entity.topic,
                            myNickname = entity.myNickname,
                            occupantCount = entity.occupantCount,
                            unreadCount = entity.unreadCount,
                            lastMessageText = entity.lastMessageText,
                            lastMessageTime = entity.lastMessageTime,
                            isJoined = entity.isJoined,
                            isBookmarked = entity.isBookmarked,
                            myRole = entity.myRole,
                            myAffiliation = entity.myAffiliation,
                            colorHex = entity.colorHex,
                            isAutoJoin = entity.isAutoJoin,
                            isGroupChat = entity.isGroupChat
                        )
                    } else {
                        XmppRoom(
                            jid = roomJid,
                            name = roomJid.substringBefore("@"),
                            topic = "",
                            myNickname = currentAccount.value.nickname,
                            myRole = OccupantRole.OWNER,
                            myAffiliation = OccupantAffiliation.OWNER,
                            colorHex = "#6366F1"
                        )
                    })

                val currentJid = currentAccount.value.jid.trim().substringBefore("/").lowercase()
                val ownersResult = repository.getOwners(roomJid)
                val owners = ownersResult.getOrElse { emptyList() }

                val isOwner = if (owners.isNotEmpty()) {
                    owners.any { it.jid.trim().substringBefore("/").lowercase() == currentJid }
                } else if (knownRoom.myAffiliation == OccupantAffiliation.OWNER || knownRoom.myRole == OccupantRole.OWNER) {
                    true
                } else {
                    val err = ownersResult.exceptionOrNull()
                    if (err != null && err.message?.contains("forbidden", ignoreCase = true) == true) {
                        false
                    } else {
                        true
                    }
                }

                if (!isOwner) {
                    roomConfigStatus.value = "Aksi dibatasi khusus untuk pemilik room (Owner only)."
                    isRoomConfigLoading.value = false
                    return@launch
                }

                targetManagementRoom.value = knownRoom
                val infoResult = repository.getRoomInfo(roomJid)
                roomAdminInfo.value = infoResult.getOrNull()

                if (actionType == "config") {
                    isRoomConfigOpen.value = true
                } else {
                    isAdminPanelOpen.value = true
                    loadRoomAffiliations(roomJid)
                }
                roomConfigStatus.value = null
            } catch (e: Exception) {
                roomConfigStatus.value = "Gagal membuka manajemen room: ${e.localizedMessage}"
            } finally {
                isRoomConfigLoading.value = false
            }
        }
    }

    fun loadRoomInfo(roomJid: String) {
        viewModelScope.launch {
            val info = repository.getRoomInfo(roomJid)
            roomAdminInfo.value = info.getOrNull()
        }
    }

    // Active input text
    val currentInputText = MutableStateFlow("")

    init {
        // App will wait for user to configure account in AccountConnectionScreen
        loadDirectory()
        discoverLocalServices()
        viewModelScope.launch {
            combine(connectionStatus, _selectedRoomJid) { status, roomJid ->
                status to roomJid
            }.distinctUntilChanged().collect { (status, roomJid) ->
                if (!roomJid.isNullOrBlank() &&
                    (status == ConnectionStatus.AUTHENTICATING || status == ConnectionStatus.CONNECTED)
                ) {
                    repository.setActiveSelectedRoom(roomJid)
                }
            }
        }
    }

    fun setReplyMessage(msg: XmppMessage) {
        // Reply hanya mention @nickname saja tanpa menyertakan kutipan pesan asli
        replyingToMessage.value = null
        val cleanNick = msg.senderNickname.replace("@System", "").trim().removePrefix("@").trim()
        val mention = if (cleanNick.isBlank()) "@user " else "@$cleanNick "
        val rawCurrent = currentInputText.value
        val withoutPrevReplyPrefix = lastReplyMentionPrefix?.let { prev ->
            if (rawCurrent.startsWith(prev)) rawCurrent.removePrefix(prev) else rawCurrent
        } ?: rawCurrent
        val cleanCurrent = withoutPrevReplyPrefix
            .trimStart()
            .replace(Regex("^@[^ ]+\\s*\\([^)]+\\)\\s*\"[^\"]*\"\\s*\\n*"), "")
            .replace(Regex("^@[^\\s]+\\s*"), "")
            .trimStart()
        lastReplyMentionPrefix = mention
        currentInputText.value = if (cleanCurrent.isBlank()) {
            mention
        } else {
            "$mention$cleanCurrent"
        }
        _inputFocusTrigger.value = _inputFocusTrigger.value + 1
    }

    fun clearReplyMessage() {
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        currentInputText.value = ""
    }

    private fun setSelectedRoomJid(jid: String?) {
        val cleanJid = jid?.trim()?.takeIf { it.isNotBlank() }
        _selectedRoomJid.value = cleanJid
        repository.setActiveSelectedRoom(cleanJid)
        FcmPushManager.activeRoomJid = cleanJid
    }

    fun quoteMessage(msg: XmppMessage) {
        replyingToMessage.value = msg
        lastReplyMentionPrefix = null
        val fullBody = if (OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(msg.messageType, msg.body)) {
            AppRes.str(getApplication(), "omemo_decrypt_failed_placeholder")
        } else {
            msg.body.trim()
        }
        val cleanNick = msg.senderNickname.replace("@System", "").trim()
        val dateStr = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(msg.timestamp))
        val mention = if (cleanNick.isBlank()) "" else "@$cleanNick "
        val quoteText = "${mention}($dateStr) \"$fullBody\"\n\n"
        
        val current = currentInputText.value.trimStart()
        val cleanCurrent = current.replace(Regex("^@[^ ]+\\s*\\([^)]+\\)\\s*\"[^\"]*\"\\s*\\n*"), "").trimStart()
        currentInputText.value = if (cleanCurrent.isNotBlank()) {
            "$quoteText$cleanCurrent"
        } else {
            quoteText
        }
        _inputFocusTrigger.value = _inputFocusTrigger.value + 1
    }

    fun insertMention(nickname: String) {
        val cleanNick = nickname.trim().removePrefix("@").trim()
        if (cleanNick.isBlank()) return
        val mention = "@$cleanNick "
        val current = currentInputText.value
        if (current.isBlank()) {
            currentInputText.value = mention
        } else if (!current.contains("@$cleanNick")) {
            currentInputText.value = "$mention$current"
        }
        _inputFocusTrigger.value = _inputFocusTrigger.value + 1
    }

    fun clearSelectedRoom() {
        setSelectedRoomJid(null)
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        whisperTargetOccupant.value = null
    }

    fun selectRoom(jid: String) {
        val trimmedJid = jid.trim()
        if (trimmedJid.isBlank()) return
        val existingRoom = allRooms.value.find { it.jid.equals(trimmedJid, ignoreCase = true) }
        val canonicalJid = existingRoom?.jid ?: trimmedJid
        setSelectedRoomJid(canonicalJid)
        FcmPushManager.clearRoomNotificationHistory(getApplication(), canonicalJid)
        if (!_roomMessageLimits.value.containsKey(canonicalJid)) {
            _roomMessageLimits.value = _roomMessageLimits.value + (canonicalJid to DEFAULT_LIMIT)
        }
        viewModelScope.launch {
            // Check if it's already in the room list and if it's NOT joined yet
            val room = existingRoom ?: allRooms.value.find { it.jid.equals(canonicalJid, ignoreCase = true) }
            if (room != null && room.isGroupChat && !room.isJoined) {
                Log.i("XmppViewModel", "Selected room $canonicalJid is not joined. Triggering manual join...")
                // Trigger manual join without overriding selection if user navigates away during connect
                joinOrCreateRoom(
                    roomJid = room.jid,
                    roomName = room.name,
                    nickname = room.myNickname,
                    topic = room.topic,
                    password = room.password ?: "",
                    saveToBookmarks = room.isBookmarked,
                    selectOnSuccess = false
                )
            }

            repository.markRoomAsRead(canonicalJid)
            try {
                repository.syncMamHistory(canonicalJid)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "MAM sync failed on selectRoom for $canonicalJid: ${e.message}")
            }
        }
    }

    fun markRoomAsRead(roomJid: String) {
        val cleanJid = roomJid.trim()
        if (cleanJid.isBlank()) return
        FcmPushManager.clearRoomNotificationHistory(getApplication(), cleanJid)
        viewModelScope.launch(Dispatchers.IO) {
            repository.markRoomAsRead(cleanJid)
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private var lastSentSignature: Pair<String, String>? = null
    private var lastSentElapsedMs: Long = 0L

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        val room = activeRoom.value ?: return
        if (trimmed.isBlank()) return

        val nowMs = android.os.SystemClock.elapsedRealtime()
        val sig = room.jid.lowercase() to trimmed
        if (lastSentSignature == sig && (nowMs - lastSentElapsedMs) < 400L) {
            Log.d("XmppViewModel", "Ignoring duplicate rapid sendMessage tap in ${room.jid}")
            return
        }
        lastSentSignature = sig
        lastSentElapsedMs = nowMs

        val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
        val replyTarget = replyingToMessage.value
        val safeReplyToText = replyTarget?.let { target ->
            if (OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(target.messageType, target.body)) {
                OmemoEncryptionManager.ENCRYPTED_PREVIEW_MARKER
            } else {
                target.body
            }
        }

        // Clear input & reply bar immediately so UI responds instantaneously
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        currentInputText.value = ""

        viewModelScope.launch(Dispatchers.IO) {
            val outcome = repository.sendMessage(
                roomJid = room.jid,
                text = trimmed,
                myNickname = myNick,
                replyToMessageId = replyTarget?.id,
                replyToSender = replyTarget?.senderNickname,
                replyToText = safeReplyToText
            )
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        text = trimmed,
                        myNickname = myNick,
                        replyToMessageId = replyTarget?.id,
                        replyToSender = replyTarget?.senderNickname,
                        replyToText = safeReplyToText
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        text = trimmed,
                        myNickname = myNick,
                        replyToMessageId = replyTarget?.id,
                        replyToSender = replyTarget?.senderNickname,
                        replyToText = safeReplyToText
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid)) {
                        autoJoinToastStatus.value = "Pesan tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun sendWhisper(targetNickname: String, text: String) {
        val trimmed = text.trim()
        val room = activeRoom.value ?: return
        if (trimmed.isBlank() || targetNickname.isBlank()) return
        val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
        viewModelScope.launch(Dispatchers.IO) {
            repository.sendWhisper(room.jid, targetNickname, trimmed, myNick)
        }
    }

    fun sendFile(
        uri: android.net.Uri,
        fileName: String,
        fileSize: Long,
        mimeType: String,
        description: String = ""
    ) {
        val room = activeRoom.value ?: return
        val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
        viewModelScope.launch {
            val outcome = repository.sendFile(room.jid, uri, fileName, fileSize, mimeType, myNick, description)
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.FileAttachment(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        uri = uri,
                        fileName = fileName,
                        fileSize = fileSize,
                        mimeType = mimeType,
                        myNickname = myNick,
                        description = description,
                        fromRosterContact = false
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.FileAttachment(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        uri = uri,
                        fileName = fileName,
                        fileSize = fileSize,
                        mimeType = mimeType,
                        myNickname = myNick,
                        description = description,
                        fromRosterContact = false
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid)) {
                        autoJoinToastStatus.value = "Berkas tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun sendVoiceMessage(audioFile: java.io.File, durationSeconds: Int) {
        val room = activeRoom.value ?: return
        val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
        viewModelScope.launch {
            val outcome = repository.sendVoiceMessage(room.jid, audioFile, durationSeconds, myNick)
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.VoiceNote(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        audioFile = audioFile,
                        durationSeconds = durationSeconds,
                        myNickname = myNick
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.VoiceNote(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        audioFile = audioFile,
                        durationSeconds = durationSeconds,
                        myNickname = myNick
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid)) {
                        autoJoinToastStatus.value = "Pesan suara tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun shareLocation(
        latitude: Double,
        longitude: Double,
        label: String = "Lokasi Terkini",
        description: String = ""
    ) {
        val room = activeRoom.value ?: return
        val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
        val cleanLabel = label.trim().ifBlank { "Lokasi Terkini" }
        val cleanDesc = description.trim()
        val header = if (cleanDesc.isNotBlank()) {
            "📍 $cleanLabel\n$cleanDesc"
        } else {
            "📍 $cleanLabel"
        }
        val coordsFormatted = String.format(java.util.Locale.US, "%.6f,%.6f", latitude, longitude)
        val locationText = "$header\nhttps://maps.google.com/?q=$coordsFormatted\ngeo:$coordsFormatted?z=16"
        viewModelScope.launch {
            val outcome = repository.sendMessage(
                roomJid = room.jid,
                text = locationText,
                myNickname = myNick
            )
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        text = locationText,
                        myNickname = myNick
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        text = locationText,
                        myNickname = myNick
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid)) {
                        autoJoinToastStatus.value = "Lokasi tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun initiateCall(callType: String) {
        val room = activeRoom.value ?: return
        val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
        val targetNick = whisperTargetOccupant.value?.nickname

        viewModelScope.launch {
            val result = repository.initiateCall(room.jid, callType, myNick, targetNick)
            result.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal memulai panggilan."
            }
        }
    }

    fun initiate1on1Call(targetJid: String, nickname: String, callType: String) {
        viewModelScope.launch {
            val result = repository.initiate1on1Call(targetJid, nickname, callType)
            result.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal memulai panggilan."
            }
        }
    }

    fun sendFileToContact(
        targetJid: String,
        uri: android.net.Uri,
        fileName: String? = null,
        fileSize: Long = 0L,
        mimeType: String? = null,
        description: String = ""
    ) {
        viewModelScope.launch {
            val outcome = repository.sendFileToContact(targetJid, uri, fileName, fileSize, mimeType, description)
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    val myNick = currentAccount.value.nickname.ifBlank { currentAccount.value.username.ifBlank { "User" } }
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.FileAttachment(
                        targetJid = targetJid.trim().substringBefore("/"),
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        uri = uri,
                        fileName = fileName ?: "Lampiran",
                        fileSize = fileSize,
                        mimeType = mimeType ?: "application/octet-stream",
                        myNickname = myNick,
                        description = description,
                        fromRosterContact = true
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    val myNick = currentAccount.value.nickname.ifBlank { currentAccount.value.username.ifBlank { "User" } }
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.FileAttachment(
                        targetJid = targetJid.trim().substringBefore("/"),
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        uri = uri,
                        fileName = fileName ?: "Lampiran",
                        fileSize = fileSize,
                        mimeType = mimeType ?: "application/octet-stream",
                        myNickname = myNick,
                        description = description,
                        fromRosterContact = true
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (isOmemoEnabledFor(targetJid)) {
                        autoJoinToastStatus.value = "Berkas tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun querySoftwareVersion(targetJid: String, onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit) {
        querySoftwareVersion(targetJid, false, onResult)
    }

    fun querySoftwareVersion(
        targetJid: String,
        forceRefresh: Boolean,
        onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.querySoftwareVersion(targetJid, forceRefresh)
            onResult(result)
        }
    }

    fun acceptCall() {
        repository.smackCallManager.acceptCall()
    }

    fun rejectCall() {
        repository.smackCallManager.rejectCall()
    }

    fun endCall() {
        repository.smackCallManager.endCall()
    }

    fun startDirectChat(targetJid: String, displayName: String = "") {
        val cleanJid = targetJid.trim().substringBefore("/")
        if (cleanJid.isBlank()) return
        val contactName = rosterContacts.value.find {
            it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true)
        }?.displayName?.takeIf { it.isNotBlank() }
        val name = displayName.trim().ifBlank { contactName ?: cleanJid.substringBefore("@") }
        val myNick = currentAccount.value.nickname.ifBlank { currentAccount.value.username.ifBlank { "User" } }
        setSelectedRoomJid(cleanJid)
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDirectChatRoom(
                contactJid = cleanJid,
                displayName = name,
                myNickname = myNick
            )
            repository.markRoomAsRead(cleanJid)
        }
    }

    fun toggleMute() {
        repository.smackCallManager.toggleMute()
    }

    fun toggleVideo() {
        repository.smackCallManager.toggleVideo()
    }

    fun toggleSpeaker() {
        repository.smackCallManager.toggleSpeaker()
    }

    fun switchCamera() {
        repository.smackCallManager.switchCamera()
    }

    fun dismissEndedCall() {
        repository.smackCallManager.dismissEndedCall()
    }

    fun refreshCallPermissions() {
        repository.smackCallManager.refreshCallPermissions()
    }

    fun joinOrCreateRoom(
        roomJid: String,
        roomName: String,
        nickname: String,
        topic: String = "",
        password: String = "",
        saveToBookmarks: Boolean = true,
        selectOnSuccess: Boolean = true
    ) {
        viewModelScope.launch {
            val trimmedJid = roomJid.trim()
            if (trimmedJid.isBlank()) return@launch

            isJoinLoading.value = true
            joinStatus.value = "Menghubungkan ke $trimmedJid..."

            val validJid = when {
                trimmedJid.contains("@") -> {
                    val parts = trimmedJid.split("@")
                    val domain = parts.getOrNull(1) ?: ""
                    // Typical MUC services have 'conference', 'muc', 'chat', 'room' in subdomain
                    val looksLikeMuc = domain.contains("conference", true) || 
                                      domain.contains("muc.", true) || 
                                      domain.contains("chat.", true) ||
                                      domain.contains("rooms.", true)
                    
                    if (!looksLikeMuc) {
                        Log.d("XmppViewModel", "JID $trimmedJid might not be a MUC service. Warning user.")
                        // We could show a specific warning UI here, but for now we'll just proceed and let the error handling catch it.
                    }
                    trimmedJid
                }
                else -> {
                    val accountDomain = currentAccount.value.domain.trim()
                    val fallbackMucDomain = if (accountDomain.isNotBlank()) "conference.$accountDomain" else "conference.conversations.im"
                    "$trimmedJid@$fallbackMucDomain"
                }
            }

            val validNick = if (nickname.isNotBlank()) nickname.trim() else currentAccount.value.nickname
            val result = repository.joinRoom(validJid, roomName.trim(), validNick, topic.trim(), password)
            
            result.fold(
                onSuccess = {
                    if (saveToBookmarks) {
                        repository.saveRoom(validJid, roomName.trim(), validNick, topic.trim(), password)
                    }
                    if (selectOnSuccess) {
                        setSelectedRoomJid(allRooms.value.find { it.jid.equals(validJid, ignoreCase = true) }?.jid ?: validJid)
                    }
                    isJoinCreateDialogOpen.value = false
                    joinStatus.value = null
                },
                onFailure = { err ->
                    var msg = err.message ?: "Terjadi kesalahan tidak diketahui"
                    if (msg.contains("tidak menyediakan layanan MUC")) {
                        msg += "\n\nTip: Jika ini adalah JID teman Anda, gunakan fitur 'Mulai Obrolan Langsung' dari tab Kontak."
                    }
                    joinStatus.value = "Gagal bergabung: $msg"
                    Log.e("XmppViewModel", "Join failed for $validJid", err)
                    
                    // If dialog is not open (e.g. joined from Directory), show a Toast
                    if (!isJoinCreateDialogOpen.value) {
                        android.widget.Toast.makeText(getApplication(), "Gagal bergabung: $msg", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            )
            isJoinLoading.value = false
        }
    }

    fun joinRoom(roomJid: String, nickname: String, password: String? = null) {
        val room = allRooms.value.find { it.jid == roomJid }
        val roomName = room?.name ?: roomJid.substringBefore("@")
        val save = room?.isBookmarked ?: true
        joinOrCreateRoom(
            roomJid = roomJid,
            roomName = roomName,
            nickname = nickname,
            password = password ?: (room?.password ?: ""),
            saveToBookmarks = save
        )
    }

    fun toggleSaveRoom(roomJid: String) {
        viewModelScope.launch {
            repository.toggleSaveRoom(roomJid)
        }
    }

    fun saveRoom(
        roomJid: String,
        roomName: String,
        nickname: String,
        topic: String = "",
        password: String? = null
    ) {
        viewModelScope.launch {
            val validJid = if (roomJid.contains("@")) {
                roomJid
            } else {
                val accountDomain = currentAccount.value.domain.trim()
                val fallbackMucDomain = if (accountDomain.isNotBlank()) "conference.$accountDomain" else "conference.conversations.im"
                "$roomJid@$fallbackMucDomain"
            }
            val validNick = if (nickname.isNotBlank()) nickname else currentAccount.value.nickname
            repository.saveRoom(validJid, roomName, validNick, topic, password)
        }
    }

    fun removeSavedRoom(roomJid: String) {
        viewModelScope.launch {
            repository.removeSavedRoom(roomJid)
        }
    }

    fun leaveRoom(roomJid: String) {
        val currentRooms = allRooms.value
        // Find another room to switch to (ONLY joined rooms)
        val nextRoomJid = currentRooms.firstOrNull { !it.jid.equals(roomJid, ignoreCase = true) && it.isJoined }?.jid
            
        // Move to the next room window or back to list immediately
        if (_selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true) {
            setSelectedRoomJid(nextRoomJid)
        }
        
        viewModelScope.launch {
            val room = currentRooms.find { it.jid.equals(roomJid, ignoreCase = true) }
            val nick = room?.myNickname ?: currentAccount.value.nickname
            repository.leaveRoom(roomJid, nick)
        }
    }

    fun deleteRoom(roomJid: String) {
        viewModelScope.launch {
            repository.deleteRoom(roomJid)
            if (_selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true) {
                setSelectedRoomJid(
                    allRooms.value.firstOrNull { !it.jid.equals(roomJid, ignoreCase = true) && it.isJoined }?.jid
                        ?: allRooms.value.firstOrNull { !it.jid.equals(roomJid, ignoreCase = true) }?.jid
                )
            }
        }
    }

    fun updateTopic(newTopic: String) {
        val room = activeRoom.value ?: return
        viewModelScope.launch {
            val myNick = room.myNickname.ifBlank { currentAccount.value.nickname }
            repository.updateRoomTopic(room.jid, newTopic, myNick)
            isTopicModalOpen.value = false
        }
    }

    fun loadDirectory(query: String = "", serviceJid: String? = null) {
        viewModelScope.launch {
            _isDirectoryLoading.value = true
            try {
                // If query is provided, we use the global search service
                val rooms = repository.discoverRooms(query = query, serviceJid = serviceJid)
                _directoryRooms.value = rooms.map { it.toPublicDirectoryRoom() }
            } catch (e: Exception) {
                // Handle error
            } finally {
                _isDirectoryLoading.value = false
            }
        }
    }

    /**
     * Triggers XEP-0030 Service Discovery on the server or specific MUC service.
     */
    fun discoverRooms(serviceJid: String? = null) {
        loadDirectory(serviceJid = serviceJid)
    }

    /**
     * Directly browses MUC rooms from the server via XEP-0030 disco#items & disco#info.
     */
    fun discoverServerRooms(serviceJid: String? = null) {
        viewModelScope.launch {
            try {
                repository.discoverServerRooms(serviceJid)
            } catch (_: Exception) {}
        }
    }

    /**
     * Performs manual XMPP Service Discovery (disco#info + disco#items) on an arbitrary domain or service JID
     * (e.g. jabber.ru, conference.jabber.ru).
     */
    fun discoServer(targetJid: String, node: String? = null) {
        viewModelScope.launch {
            try {
                repository.discoServer(targetJid, node)
            } catch (_: Exception) {}
        }
    }

    // Backup & Restore state
    val backupStatus = MutableStateFlow<String?>(null)
    val isBackupLoading = MutableStateFlow(false)

    fun exportBackup(targetUri: android.net.Uri? = null, passphrase: String = "") {
        viewModelScope.launch {
            isBackupLoading.value = true
            backupStatus.value = null
            val result = repository.exportBackup(targetUri, passphrase)
            result.fold(
                onSuccess = { msg -> backupStatus.value = msg },
                onFailure = { err -> backupStatus.value = "Gagal ekspor: ${err.localizedMessage}" }
            )
            isBackupLoading.value = false
        }
    }

    fun importBackup(sourceUri: android.net.Uri, passphrase: String = "") {
        viewModelScope.launch {
            isBackupLoading.value = true
            backupStatus.value = null
            val result = repository.importBackup(sourceUri, passphrase)
            result.fold(
                onSuccess = { msg -> backupStatus.value = msg },
                onFailure = { err -> backupStatus.value = err.localizedMessage ?: "Gagal memulihkan cadangan" }
            )
            isBackupLoading.value = false
        }
    }

    fun clearBackupStatus() {
        backupStatus.value = null
    }


    // Registration state
    private val _registrationState = MutableStateFlow<RegistrationState>(RegistrationState.Idle)
    val registrationState: StateFlow<RegistrationState> = _registrationState.asStateFlow()

    fun resetRegistrationState() {
        _registrationState.value = RegistrationState.Idle
    }

    fun registerAccount(
        username: String,
        password: String,
        domain: String,
        host: String = "",
        port: Int = 5222,
        nickname: String = "",
        email: String = "",
        useTls: Boolean = true,
        autoLogin: Boolean = true
    ) {
        viewModelScope.launch {
            _registrationState.value = RegistrationState.Registering
            val cleanDom = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeDomain(domain)
            val cleanHost = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeHost(host)
            val result = repository.registerAccount(
                username = username,
                password = password,
                domain = cleanDom,
                host = cleanHost,
                port = port,
                nickname = nickname,
                email = email,
                useTls = useTls
            )

            result.fold(
                onSuccess = { registeredJid ->
                    _registrationState.value = RegistrationState.Success(registeredJid, autoLogin)
                    if (autoLogin) {
                        val newAccount = XmppAccount(
                            jid = registeredJid,
                            username = username.trim(),
                            domain = cleanDom,
                            nickname = nickname.trim().ifBlank { username.trim() },
                            host = cleanHost,
                            port = port,
                            useTls = useTls,
                            statusMessage = "Aktif di InChat"
                        )
                        connectAndRedirectIfAuthenticated(newAccount, password)
                    } else {
                        _navigateToContactsToken.value = System.nanoTime()
                    }
                },
                onFailure = { error ->
                    when (error) {
                        is com.ndregil.inchat.data.network.CaptchaRequiredException -> {
                            _registrationState.value = RegistrationState.CaptchaChallengeRequired(error.challenge)
                        }
                        is com.ndregil.inchat.data.network.WebRegistrationRequiredException -> {
                            _registrationState.value = RegistrationState.WebRegistrationRequired(
                                domain = error.domain,
                                url = error.registrationUrl,
                                instructions = error.instructions
                            )
                        }
                        is com.ndregil.inchat.data.network.RegistrationTlsException -> {
                            _registrationState.value = RegistrationState.Error(
                                message = error.message,
                                isTlsError = true
                            )
                        }
                        is com.ndregil.inchat.data.network.RegistrationNotAllowedException -> {
                            _registrationState.value = RegistrationState.Error(
                                error.message.ifBlank { "Pendaftaran langsung (In-Band) ditolak server. Silakan coba server lain." }
                            )
                        }
                        else -> {
                            _registrationState.value = RegistrationState.Error(
                                error.localizedMessage ?: "Gagal mendaftar akun JID baru di server"
                            )
                        }
                    }
                }
            )
        }
    }

    fun submitCaptchaAnswer(
        challenge: com.ndregil.inchat.data.network.CaptchaChallengeData,
        captchaAnswer: String,
        extraFieldValues: Map<String, String> = emptyMap(),
        autoLogin: Boolean = true
    ) {
        viewModelScope.launch {
            _registrationState.value = RegistrationState.Registering
            val result = repository.submitCaptchaAnswer(challenge, captchaAnswer, extraFieldValues)
            result.fold(
                onSuccess = { registeredJid ->
                    _registrationState.value = RegistrationState.Success(registeredJid, autoLogin)
                    if (autoLogin) {
                        val newAccount = XmppAccount(
                            jid = registeredJid,
                            username = challenge.username,
                            domain = challenge.domain,
                            nickname = challenge.nickname.ifBlank { challenge.username },
                            host = challenge.host,
                            port = challenge.port,
                            useTls = challenge.useTls,
                            statusMessage = "Aktif di InChat"
                        )
                        connectAndRedirectIfAuthenticated(newAccount, challenge.password)
                    } else {
                        _navigateToContactsToken.value = System.nanoTime()
                    }
                },
                onFailure = { error ->
                    when (error) {
                        is com.ndregil.inchat.data.network.WebRegistrationRequiredException -> {
                            _registrationState.value = RegistrationState.WebRegistrationRequired(
                                domain = error.domain,
                                url = error.registrationUrl,
                                instructions = error.instructions
                            )
                        }
                        is com.ndregil.inchat.data.network.RegistrationTlsException -> {
                            _registrationState.value = RegistrationState.Error(
                                message = error.message,
                                isTlsError = true
                            )
                        }
                        else -> {
                            _registrationState.value = RegistrationState.Error(
                                error.localizedMessage ?: "Jawaban CAPTCHA atau form ditolak server"
                            )
                        }
                    }
                }
            )
        }
    }

    val isAvatarUpdating = MutableStateFlow(false)
    val avatarUpdateStatus = MutableStateFlow<String?>(null)

    fun clearAvatarUpdateStatus() {
        avatarUpdateStatus.value = null
    }

    fun updateAvatar(uri: android.net.Uri) {
        viewModelScope.launch {
            isAvatarUpdating.value = true
            avatarUpdateStatus.value = "Memproses foto profil..."
            val statusMsg = withContext(Dispatchers.IO) {
                try {
                    val app = getApplication<Application>()
                    val orientation = try {
                        app.contentResolver.openInputStream(uri)?.use { exifStream ->
                            android.media.ExifInterface(exifStream).getAttributeInt(
                                android.media.ExifInterface.TAG_ORIENTATION,
                                android.media.ExifInterface.ORIENTATION_NORMAL
                            )
                        } ?: android.media.ExifInterface.ORIENTATION_NORMAL
                    } catch (_: Exception) {
                        android.media.ExifInterface.ORIENTATION_NORMAL
                    }

                    val rawBytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (rawBytes == null || rawBytes.isEmpty()) {
                        return@withContext "Gagal membaca gambar dari galeri."
                    }
                    val rawBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    if (rawBitmap == null) {
                        return@withContext "Gagal membaca gambar dari galeri."
                    }

                    val matrix = android.graphics.Matrix()
                    when (orientation) {
                        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                        android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                        android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                    }

                    val decodedBitmap = if (!matrix.isIdentity) {
                        Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true).also {
                            if (it !== rawBitmap) rawBitmap.recycle()
                        }
                    } else {
                        rawBitmap
                    }

                    // Scaled dimensions (max 256x256 px to comply with XMPP PubSub stanza limits)
                    val maxDim = 256
                    val width = decodedBitmap.width
                    val height = decodedBitmap.height
                    val (newWidth, newHeight) = if (width > height) {
                        val ratio = height.toFloat() / width.toFloat()
                        maxDim to (maxDim * ratio).toInt()
                    } else {
                        val ratio = width.toFloat() / height.toFloat()
                        (maxDim * ratio).toInt() to maxDim
                    }

                    val scaledBitmap = Bitmap.createScaledBitmap(
                        decodedBitmap,
                        newWidth.coerceAtLeast(1),
                        newHeight.coerceAtLeast(1),
                        true
                    )

                    val byteArrayOutputStream = ByteArrayOutputStream()
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, byteArrayOutputStream)
                    var bytes = byteArrayOutputStream.toByteArray()
                    if (bytes.size > 40_000) {
                        byteArrayOutputStream.reset()
                        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 75, byteArrayOutputStream)
                        bytes = byteArrayOutputStream.toByteArray()
                    }

                    if (scaledBitmap != decodedBitmap) {
                        scaledBitmap.recycle()
                    }
                    decodedBitmap.recycle()

                    Log.i("XmppViewModel", "Compressed avatar size: ${bytes.size} bytes for PEP/vCard")

                    val result = repository.publishProfileAvatar(bytes)
                    if (result.isSuccess) {
                        "Foto profil berhasil diperbarui!"
                    } else {
                        "Gagal memperbarui foto profil: ${result.exceptionOrNull()?.localizedMessage}"
                    }
                } catch (e: Exception) {
                    Log.e("XmppViewModel", "Gagal mengunggah foto profil", e)
                    "Error memperbarui foto profil: ${e.localizedMessage}"
                }
            }
            avatarUpdateStatus.value = statusMsg
            isAvatarUpdating.value = false
        }
    }

    fun updateRoomAvatar(roomJid: String, roomName: String, uri: android.net.Uri) {
        viewModelScope.launch {
            isAvatarUpdating.value = true
            avatarUpdateStatus.value = "Memproses foto avatar room $roomName..."
            val statusMsg = withContext(Dispatchers.IO) {
                try {
                    val app = getApplication<Application>()
                    val rawBytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (rawBytes == null || rawBytes.isEmpty()) {
                        return@withContext "Gagal membaca gambar dari galeri."
                    }
                    val originalBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                    if (originalBitmap == null) {
                        return@withContext "Gagal membaca gambar dari galeri."
                    }

                    val maxDim = 256
                    val width = originalBitmap.width
                    val height = originalBitmap.height
                    val (newWidth, newHeight) = if (width > height) {
                        val ratio = height.toFloat() / width.toFloat()
                        maxDim to (maxDim * ratio).toInt()
                    } else {
                        val ratio = width.toFloat() / height.toFloat()
                        (maxDim * ratio).toInt() to maxDim
                    }

                    val scaledBitmap = Bitmap.createScaledBitmap(
                        originalBitmap,
                        newWidth.coerceAtLeast(1),
                        newHeight.coerceAtLeast(1),
                        true
                    )

                    val byteArrayOutputStream = ByteArrayOutputStream()
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 85, byteArrayOutputStream)
                    var bytes = byteArrayOutputStream.toByteArray()
                    if (bytes.size > 40_000) {
                        byteArrayOutputStream.reset()
                        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 75, byteArrayOutputStream)
                        bytes = byteArrayOutputStream.toByteArray()
                    }

                    if (scaledBitmap != originalBitmap) {
                        scaledBitmap.recycle()
                    }
                    originalBitmap.recycle()

                    val result = repository.updateRoomAvatar(roomJid, bytes)
                    if (result.isSuccess) {
                        "Foto avatar room $roomName berhasil diperbarui!"
                    } else {
                        "Gagal memperbarui avatar room: ${result.exceptionOrNull()?.localizedMessage}"
                    }
                } catch (e: Exception) {
                    Log.e("XmppViewModel", "Gagal memperbarui avatar room", e)
                    "Error memperbarui avatar room: ${e.localizedMessage}"
                }
            }
            avatarUpdateStatus.value = statusMsg
            isAvatarUpdating.value = false
        }
    }

    private val _navigateToContactsToken = MutableStateFlow(0L)
    val navigateToContactsToken: StateFlow<Long> = _navigateToContactsToken.asStateFlow()

    fun consumeNavigateToContactsToken() {
        _navigateToContactsToken.value = 0L
    }

    private suspend fun connectAndRedirectIfAuthenticated(account: XmppAccount, password: String = "") {
        repository.connect(account, password)
        val isAuthenticated = connectionStatus.value == ConnectionStatus.CONNECTED ||
            repository.smackConnectionManager.isAuthenticated()
        if (isAuthenticated) {
            _navigateToContactsToken.value = System.nanoTime()
        }
    }

    fun connectAccount(account: XmppAccount, password: String = "") {
        viewModelScope.launch {
            connectAndRedirectIfAuthenticated(account, password)
        }
    }

    fun reconnect() {
        viewModelScope.launch {
            repository.checkAndReconnectIfNeeded()
        }
    }

    /**
     * Merged foreground check: probes active socket via server ping (auto-reconnecting if dead)
     * or triggers reconnect check immediately if currently disconnected.
     */
    fun probeConnectionOnForeground() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.checkAndProbeConnectionOnForeground()
        }
    }

    fun verifyRoomMemberships(reason: String = "foreground") {
        viewModelScope.launch {
            repository.verifyRoomMemberships(reason = reason)
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            repository.disconnect()
        }
    }

    fun switchAccount(onReadyForNewAccount: () -> Unit = {}) {
        viewModelScope.launch {
            onReadyForNewAccount()
        }
    }

    fun signOut(onComplete: () -> Unit = {}) {
        setSelectedRoomJid(null)
        viewModelScope.launch {
            try {
                com.ndregil.inchat.data.network.fcm.XmppForegroundService.stopService(getApplication())
            } catch (e: Exception) {
                Log.e("XmppViewModel", "Error stopping service on sign out: ${e.message}")
            }
            repository.signOut()
            onComplete()
        }
    }

    fun exitApp(onComplete: () -> Unit = {}) {
        setSelectedRoomJid(null)
        FcmPushManager.setUserClosedApp(getApplication(), true)
        viewModelScope.launch {
            try {
                com.ndregil.inchat.data.network.fcm.XmppForegroundService.stopService(getApplication())
            } catch (e: Exception) {
                Log.e("XmppViewModel", "Error stopping service on exit: ${e.message}")
            }
            repository.exitApp()
            withContext(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun sendRawXmlStanza(xml: String) {
        repository.sendRawStanza(xml)
    }

    fun setWhisperTarget(occupant: RoomOccupant?) {
        whisperTargetOccupant.value = occupant
        isRosterSheetOpen.value = false
    }

    fun setWhisperTargetByNickname(roomJid: String, nickname: String) {
        val cleanJid = roomJid.trim()
        val cleanNick = nickname.trim()
        val occupants = allRoomOccupants.value[cleanJid] ?: emptyList()
        val occupant = occupants.find { it.nickname.equals(cleanNick, ignoreCase = true) }
            ?: RoomOccupant(nickname = cleanNick, jid = "$cleanJid/$cleanNick")
        setWhisperTarget(occupant)
    }

    private val _whisperNotificationToken = MutableStateFlow<WhisperNotificationToken?>(null)
    val whisperNotificationToken: StateFlow<WhisperNotificationToken?> = _whisperNotificationToken.asStateFlow()

    fun openWhisperFromNotification(roomJid: String, senderNickname: String) {
        val cleanJid = roomJid.trim()
        val cleanNick = senderNickname.trim()
        selectRoom(cleanJid)

        val occupants = allRoomOccupants.value[cleanJid] ?: emptyList()
        val occupant = occupants.find { it.nickname.equals(cleanNick, ignoreCase = true) }
            ?: RoomOccupant(nickname = cleanNick, jid = "$cleanJid/$cleanNick")
        whisperTargetOccupant.value = occupant
        isRosterSheetOpen.value = false

        _whisperNotificationToken.value = WhisperNotificationToken(
            token = System.nanoTime(),
            roomJid = cleanJid,
            senderNickname = cleanNick
        )
    }

    fun consumeWhisperNotificationToken() {
        _whisperNotificationToken.value = null
    }

    private val _feedNotificationToken = MutableStateFlow<FeedNotificationToken?>(null)
    val feedNotificationToken: StateFlow<FeedNotificationToken?> = _feedNotificationToken.asStateFlow()

    fun openFeedFromNotification(
        postId: String? = null,
        commentId: String? = null,
        openComments: Boolean = false
    ) {
        clearSelectedRoom()
        _feedNotificationToken.value = FeedNotificationToken(
            token = System.nanoTime(),
            postId = postId?.takeIf { it.isNotBlank() },
            commentId = commentId?.takeIf { it.isNotBlank() },
            openComments = openComments || !commentId.isNullOrBlank()
        )
    }

    fun consumeFeedNotificationToken() {
        _feedNotificationToken.value = null
    }

    /**
     * Hooks a custom MessageListener callback to receive incoming MUC messages directly in UI.
     */
    fun hookMucMessageListener(
        roomJid: String,
        onMessage: (XmppMessage) -> Unit
    ): com.ndregil.inchat.data.network.MucMessageListener? {
        return repository.smackMucManager.hookMessageListener(roomJid, onMessage)
    }

    /**
     * Roster & Presence methods (Smack Roster API)
     */
    val isAddingContact = MutableStateFlow(false)
    val addContactError = MutableStateFlow<String?>(null)
    fun clearAddContactError() {
        addContactError.value = null
    }

    fun refreshRoster() {
        viewModelScope.launch {
            repository.loadRosterContacts()
        }
    }

    fun addRosterContact(
        jid: String,
        name: String,
        group: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (isAddingContact.value) return
        viewModelScope.launch {
            isAddingContact.value = true
            addContactError.value = null
            val result = repository.addRosterContact(jid, name, group)
            isAddingContact.value = false
            result.onSuccess {
                autoJoinToastStatus.value = "Kontak $jid berhasil ditambahkan."
                onSuccess()
            }.onFailure { err ->
                addContactError.value = err.localizedMessage ?: "Gagal menambahkan kontak."
            }
        }
    }

    fun resendSubscriptionRequest(jid: String) {
        viewModelScope.launch {
            val result = repository.resendSubscriptionRequest(jid)
            result.onSuccess {
                autoJoinToastStatus.value = "Permintaan pertemanan dikirim ulang ke $jid."
            }.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal mengirim permintaan pertemanan."
            }
        }
    }

    fun removeRosterContact(jid: String) {
        viewModelScope.launch {
            val result = repository.removeRosterContact(jid)
            result.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal menghapus kontak."
            }
        }
    }

    fun renameRosterContact(jid: String, newName: String) {
        viewModelScope.launch {
            val result = repository.renameRosterContact(jid, newName)
            result.onSuccess {
                autoJoinToastStatus.value = "Nama kontak diperbarui."
            }.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal mengubah nama kontak."
            }
        }
    }

    fun addRosterContactToGroup(jid: String, group: String) {
        viewModelScope.launch {
            repository.addRosterContactToGroup(jid, group)
        }
    }

    fun blockContact(jid: String) {
        viewModelScope.launch {
            repository.blockContact(jid)
        }
    }

    fun unblockContact(jid: String) {
        viewModelScope.launch {
            repository.unblockContact(jid)
        }
    }

    fun isContactBlocked(jid: String): Boolean = repository.isContactBlocked(jid)

    fun acceptSubscriptionRequest(jid: String) {
        viewModelScope.launch {
            repository.acceptSubscriptionRequest(jid)
        }
    }

    fun rejectSubscriptionRequest(jid: String) {
        viewModelScope.launch {
            repository.rejectSubscriptionRequest(jid)
        }
    }

    fun getContactPresence(jid: String): UserPresence = repository.getContactPresence(jid)

    fun refreshRoomOccupants() {
        activeRoom.value?.let { room ->
            repository.refreshRoomOccupants(room.jid)
        } ?: selectedRoomJid.value?.let { jid ->
            repository.refreshRoomOccupants(jid)
        }
    }

    fun updateMyPresence(presence: UserPresence, statusMessage: String? = null) {
        viewModelScope.launch {
            val msg = statusMessage ?: myStatusMessage.value
            repository.updateUserPresence(presence, msg)
        }
    }

    /**
     * Room Configuration & Chat History Persistence operations
     */
    fun updateRoomAutoJoin(roomJid: String, isAutoJoin: Boolean) {
        viewModelScope.launch {
            repository.updateRoomAutoJoin(roomJid, isAutoJoin)
        }
    }

    fun updateRoomPassword(roomJid: String, password: String?) {
        viewModelScope.launch {
            repository.updateRoomPassword(roomJid, password)
        }
    }

    fun updateRoomNickname(roomJid: String, nickname: String) {
        viewModelScope.launch {
            val result = repository.updateRoomNickname(roomJid, nickname)
            if (result.isFailure) {
                Log.e("XmppViewModel", "Gagal mengganti nickname di room $roomJid: ${result.exceptionOrNull()?.message}")
                // Optionally show a toast or update a status flow
            }
        }
    }

    fun updateRoomThemeAndWallpaper(roomJid: String, bubbleTheme: String, wallpaperStyle: String) {
        viewModelScope.launch {
            repository.updateRoomThemeAndWallpaper(roomJid, bubbleTheme, wallpaperStyle)
            isThemeWallpaperDialogOpen.value = false
        }
    }

    fun updateRoomColor(roomJid: String, colorHex: String) {
        viewModelScope.launch {
            repository.updateRoomColor(roomJid, colorHex)
        }
    }

    fun updateBookmarkDetails(roomJid: String, newName: String, newNick: String) {
        viewModelScope.launch {
            repository.updateBookmarkRoomNameAndNick(roomJid, newName, newNick)
        }
    }

    fun saveRoomConfig(config: RoomConfigEntity) {
        viewModelScope.launch {
            repository.saveRoomConfig(config)
        }
    }

    fun clearRoomChatHistory(roomJid: String) {
        viewModelScope.launch {
            repository.clearRoomChatHistory(roomJid)
            if (_selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true) {
                setSelectedRoomJid(null)
            }
        }
    }

    fun closeConversation(roomJid: String) {
        viewModelScope.launch {
            repository.closeConversation(roomJid)
            if (_selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true) {
                setSelectedRoomJid(null)
            }
        }
    }

    fun autoJoinConfiguredRooms() {
        viewModelScope.launch {
            repository.autoJoinConfiguredRooms()
        }
    }

    fun loadRoomAffiliations(roomJid: String) {
        viewModelScope.launch {
            isLoadingAffiliations.value = true
            val owners = repository.getOwners(roomJid).getOrElse { emptyList() }
            val admins = repository.getAdmins(roomJid).getOrElse { emptyList() }
            val members = repository.getMembers(roomJid).getOrElse { emptyList() }
            val outcasts = repository.getOutcasts(roomJid).getOrElse { emptyList() }
            
            ownersList.value = owners
            adminsList.value = admins
            membersList.value = members
            outcastsList.value = outcasts
            isLoadingAffiliations.value = false
        }
    }

    private fun activeStrings(): com.ndregil.inchat.ui.i18n.AppStrings {
        val lang = themePreferences.value.appLanguage
        val resolved = if (lang.isBlank() || lang == "system") {
            java.util.Locale.getDefault().language
        } else {
            lang
        }
        return com.ndregil.inchat.ui.i18n.getAppStrings(resolved)
    }

    fun grantOwnership(roomJid: String, jid: String) = viewModelScope.launch {
        repository.grantOwnership(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }

    fun revokeOwnership(roomJid: String, jid: String) = viewModelScope.launch {
        repository.revokeOwnership(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }

    fun grantVoice(roomJid: String, nickname: String) = viewModelScope.launch {
        repository.grantVoice(roomJid, nickname)
    }

    fun revokeVoice(roomJid: String, nickname: String) = viewModelScope.launch {
        repository.revokeVoice(roomJid, nickname)
    }

    fun grantNone(roomJid: String, jid: String) = viewModelScope.launch {
        repository.grantNone(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }

    fun unbanUser(roomJid: String, jid: String) = viewModelScope.launch {
        val strings = activeStrings()
        repository.unbanUser(roomJid, jid)
            .onSuccess { autoJoinToastStatus.value = "${strings.unbanAffiliationSuccessPrefix} ${jid.trim()}" }
            .onFailure { autoJoinToastStatus.value = "${strings.affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}" }
        loadRoomAffiliations(roomJid)
    }

    fun grantModerator(roomJid: String, nickname: String) = viewModelScope.launch { repository.grantModerator(roomJid, nickname) }
    fun revokeModerator(roomJid: String, nickname: String) = viewModelScope.launch { repository.revokeModerator(roomJid, nickname) }
    fun grantMembership(roomJid: String, jid: String) = viewModelScope.launch {
        repository.grantMembership(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }
    fun revokeMembership(roomJid: String, jid: String) = viewModelScope.launch {
        repository.revokeMembership(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }
    fun grantAdmin(roomJid: String, jid: String) = viewModelScope.launch {
        repository.grantAdmin(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }
    fun revokeAdmin(roomJid: String, jid: String) = viewModelScope.launch {
        repository.revokeAdmin(roomJid, jid).onFailure {
            autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
        }
        loadRoomAffiliations(roomJid)
    }
    fun banUser(roomJid: String, jid: String, reason: String?) = viewModelScope.launch {
        val strings = activeStrings()
        repository.banUser(roomJid, jid, reason)
            .onSuccess { autoJoinToastStatus.value = "${strings.banAffiliationSuccessPrefix} ${jid.trim()}" }
            .onFailure { autoJoinToastStatus.value = "${strings.banAffiliationFailedPrefix} ${it.message ?: it.javaClass.simpleName}" }
        loadRoomAffiliations(roomJid)
    }
    fun kickParticipant(roomJid: String, nickname: String, reason: String?) = viewModelScope.launch { repository.kickParticipant(roomJid, nickname, reason) }

    // --- Stories / Status (WhatsApp style) ---
    val stories: StateFlow<List<com.ndregil.inchat.data.model.UserStory>> = repository.stories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    sealed interface StoryComposerState {
        data object None : StoryComposerState
        data object TextStory : StoryComposerState
        data class MediaStory(val imageUri: android.net.Uri) : StoryComposerState
    }

    val storyComposerState = MutableStateFlow<StoryComposerState>(StoryComposerState.None)
    val isPublishingStory = MutableStateFlow(false)
    val storyPublishError = MutableStateFlow<String?>(null)

    fun openTextStoryComposer() {
        storyComposerState.value = StoryComposerState.TextStory
    }

    fun openMediaStoryComposer(imageUri: android.net.Uri) {
        storyComposerState.value = StoryComposerState.MediaStory(imageUri)
    }

    fun closeStoryComposer() {
        storyComposerState.value = StoryComposerState.None
    }

    fun publishStory(text: String, mediaUri: android.net.Uri? = null, backgroundColorHex: String = "#0284C7") {
        viewModelScope.launch {
            isPublishingStory.value = true
            storyPublishError.value = null
            val result = repository.publishStory(text, mediaUri, backgroundColorHex)
            if (result.isFailure) {
                storyPublishError.value = result.exceptionOrNull()?.message ?: "Gagal membagikan story"
            }
            isPublishingStory.value = false
        }
    }

    fun clearStoryPublishError() {
        storyPublishError.value = null
    }

    fun markStoryViewed(storyId: String) {
        viewModelScope.launch {
            val story = stories.value.find { it.id == storyId }
            repository.markStoryViewed(storyId)
            if (story != null && !story.isMine) {
                repository.sendStoryViewedNotification(story)
            }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
        }
    }

    // --- In-App Updater (GitHub Releases) ---
    private val updateManager = com.ndregil.inchat.data.network.update.AppUpdateManager.getInstance(application)
    val updateUiState: StateFlow<com.ndregil.inchat.data.network.update.UpdateUiState> = updateManager.uiState

    fun checkUpdatesOnAppStart() {
        updateManager.checkOnAppStart()
    }

    fun checkForUpdates(isManual: Boolean = true) {
        viewModelScope.launch {
            updateManager.checkForUpdates(isManual = isManual)
        }
    }

    fun openUpdateDialogFromNotification() {
        updateManager.openCachedOrShowUpdateDialog()
    }

    fun downloadAndInstallUpdate() {
        updateManager.startDownloadAndInstall(getApplication())
    }

    fun dismissUpdateDialog() {
        updateManager.dismissUpdateDialog()
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        updateManager.setAutoCheckEnabled(enabled)
    }

    fun canRequestPackageInstalls(): Boolean {
        return updateManager.canRequestPackageInstalls(getApplication())
    }

    fun buildUnknownAppsSettingsIntent(): android.content.Intent {
        return updateManager.buildUnknownAppsSettingsIntent(getApplication())
    }

    fun onUnknownAppsSettingsReturned() {
        updateManager.onUnknownAppsSettingsReturned(getApplication())
    }

    // --- PubSub Feed (Beranda = Stories + PEP Contacts, Jelajah = Public XMPP PubSub) ---
    val isRefreshingFeed: StateFlow<Boolean> = repository.isRefreshingFeed
    val exploreFeedStatus: StateFlow<String?> = repository.exploreFeedStatus
    val isSendingFeedComment: StateFlow<Boolean> = repository.isSendingFeedComment
    val feedCommentError: StateFlow<String?> = repository.feedCommentError

    fun clearFeedCommentError() {
        repository.clearFeedCommentError()
    }

    val isPublishingFeed: StateFlow<Boolean> = combine(
        isPublishingStory,
        repository.isPublishingExplorePost
    ) { storyBusy, exploreBusy -> storyBusy || exploreBusy }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )
    private val _feedPublishError = MutableStateFlow<String?>(null)
    val feedPublishError: StateFlow<String?> = _feedPublishError.asStateFlow()

    fun clearFeedPublishError() {
        _feedPublishError.value = null
    }

    private data class FeedContextSnapshot(
        val myJid: String,
        val contacts: List<com.ndregil.inchat.data.model.RosterContact>,
        val followedJids: Set<String>,
        val interactions: Map<String, com.ndregil.inchat.data.network.FeedEngagement>,
        val avatarRev: Int
    )

    private val feedContextSnapshot = combine(
        currentAccount,
        rosterContacts,
        repository.followedFeedJids,
        repository.feedInteractions,
        avatarRevision
    ) { account, contacts, followed, interactions, avatarRev ->
        FeedContextSnapshot(
            myJid = account.jid.trim().substringBefore("/").lowercase(),
            contacts = contacts,
            followedJids = followed,
            interactions = interactions,
            avatarRev = avatarRev
        )
    }

    val berandaFeedPosts: StateFlow<List<com.ndregil.inchat.ui.model.FeedPost>> = combine(
        stories,
        repository.pepFeedPosts,
        feedContextSnapshot
    ) { activeStories, pepPosts, ctx ->
        val rosterJids = ctx.contacts.map { it.jid.trim().substringBefore("/").lowercase() }.toSet()

        fun resolveDisplayName(cleanJid: String, fallback: String): String {
            val contact = ctx.contacts.find { it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true) }
            return contact?.displayName?.takeIf { it.isNotBlank() }
                ?: fallback.ifBlank { cleanJid.substringBefore("@") }
        }

        // 1. All real active Stories updates (own + contacts)
        val storyFeedItems = activeStories.map { story ->
            val cleanSender = story.senderJid.trim().substringBefore("/").lowercase()
            val eng = ctx.interactions[story.id]
            val mediaType = when (story.mediaType) {
                com.ndregil.inchat.data.model.StoryMediaType.IMAGE -> com.ndregil.inchat.ui.model.FeedMediaType.IMAGE
                com.ndregil.inchat.data.model.StoryMediaType.VIDEO -> com.ndregil.inchat.ui.model.FeedMediaType.VIDEO
                com.ndregil.inchat.data.model.StoryMediaType.TEXT -> com.ndregil.inchat.ui.model.FeedMediaType.TEXT
            }
            com.ndregil.inchat.ui.model.FeedPost(
                id = story.id,
                authorJid = cleanSender,
                authorName = resolveDisplayName(cleanSender, story.senderName),
                authorAvatar = story.senderAvatar ?: repository.smackAvatarManager.getAvatar(cleanSender),
                text = story.text,
                timestamp = story.timestamp,
                mediaUrl = story.mediaUrl,
                mediaType = mediaType,
                backgroundColorHex = if (mediaType == com.ndregil.inchat.ui.model.FeedMediaType.TEXT) story.backgroundColorHex else null,
                source = com.ndregil.inchat.ui.model.FeedSource.STORY,
                storyRef = story,
                likesCount = eng?.likesCount ?: 0,
                isLiked = eng?.isLiked ?: false,
                isFollowing = rosterJids.contains(cleanSender) || ctx.followedJids.contains(cleanSender),
                comments = eng?.comments ?: emptyList(),
                sharesCount = eng?.sharesCount ?: 0
            )
        }

        val storyIds = storyFeedItems.map { it.id }.toSet()

        // 2. Older/historical PEP posts from contacts, followed authors, or self not already in activeStories
        val olderPepItems = pepPosts
            .filter { post ->
                val cleanAuthor = post.authorJid.trim().substringBefore("/").lowercase()
                !storyIds.contains(post.id) && (
                    cleanAuthor == ctx.myJid ||
                        rosterJids.contains(cleanAuthor) ||
                        ctx.followedJids.contains(cleanAuthor)
                    )
            }
            .map { post ->
                val cleanAuthor = post.authorJid.trim().substringBefore("/").lowercase()
                val eng = ctx.interactions[post.id]
                post.copy(
                    authorJid = cleanAuthor,
                    authorName = resolveDisplayName(cleanAuthor, post.authorName),
                    authorAvatar = repository.smackAvatarManager.getAvatar(cleanAuthor),
                    source = com.ndregil.inchat.ui.model.FeedSource.STORY,
                    likesCount = eng?.likesCount ?: post.likesCount,
                    isLiked = eng?.isLiked ?: post.isLiked,
                    isFollowing = rosterJids.contains(cleanAuthor) || ctx.followedJids.contains(cleanAuthor),
                    comments = eng?.comments ?: post.comments,
                    sharesCount = eng?.sharesCount ?: post.sharesCount
                )
            }

        (storyFeedItems + olderPepItems)
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val jelajahTopic: StateFlow<String> = repository.jelajahRoom
        .map { room ->
            val raw = room?.topic?.trim().orEmpty()
            val defaultMucTopic = AppRes.str(getApplication(), "default_room_topic_muc")
            when {
                raw.isBlank() -> ""
                raw.equals("Ruangan MUC", ignoreCase = true) -> ""
                raw.equals("Baru saja bergabung", ignoreCase = true) -> ""
                raw.equals("Sinkronisasi Favorit", ignoreCase = true) -> ""
                raw.equals(defaultMucTopic, ignoreCase = true) -> ""
                else -> raw
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    private data class JelajahParsedNode(
        val msg: XmppMessage,
        val stableId: String,
        val aliases: List<String>,
        val authorJid: String,
        val authorName: String,
        val senderNickname: String,
        val authorAvatar: ByteArray?,
        val hasRealUserJid: Boolean,
        val displayBody: String,
        val effectiveUrl: String?,
        val feedMediaType: com.ndregil.inchat.ui.model.FeedMediaType
    )

    val jelajahFeedPosts: StateFlow<List<com.ndregil.inchat.ui.model.FeedPost>> = combine(
        repository.firestoreJelajahPosts,
        avatarRevision
    ) { posts, _ ->
        posts.map { post ->
            val cleanAuthor = post.authorJid.trim().substringBefore("/").lowercase()
            val cachedAvatar = post.authorAvatar ?: repository.smackAvatarManager.getAvatar(cleanAuthor)
            if (cachedAvatar != null && !cachedAvatar.contentEquals(post.authorAvatar)) {
                post.copy(authorAvatar = cachedAvatar)
            } else {
                post
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    val googleAdminState: StateFlow<com.ndregil.inchat.ui.model.GoogleAdminState> = repository.googleAdminState
    val jelajahReports: StateFlow<List<com.ndregil.inchat.ui.model.JelajahReport>> = repository.jelajahReports
    val jelajahBannedUsers: StateFlow<List<com.ndregil.inchat.ui.model.JelajahBannedUser>> = repository.jelajahBannedUsers
    val jelajahAdmins: StateFlow<List<com.ndregil.inchat.ui.model.JelajahAdminEntry>> = repository.jelajahAdmins
    val currentUserJelajahBan: StateFlow<com.ndregil.inchat.ui.model.JelajahBannedUser?> = repository.currentUserJelajahBan

    private val _moderationFeedback = MutableStateFlow<String?>(null)
    val moderationFeedback: StateFlow<String?> = _moderationFeedback.asStateFlow()

    fun clearModerationFeedback() {
        _moderationFeedback.value = null
    }

    fun refreshGoogleAdminState() {
        viewModelScope.launch {
            repository.refreshGoogleAdminState()
        }
    }

    fun signOutGoogleAdmin() {
        viewModelScope.launch {
            repository.signOutGoogleAdmin(getApplication())
            _moderationFeedback.value = "Berhasil keluar dari akun Google Admin."
        }
    }

    suspend fun addJelajahAdmin(email: String, displayName: String): Result<Unit> {
        return repository.addJelajahAdmin(email, displayName)
    }

    suspend fun removeJelajahAdmin(adminDocId: String): Result<Unit> {
        return repository.removeJelajahAdmin(adminDocId)
    }

    fun refreshFeed() {
        viewModelScope.launch {
            repository.refreshFeed()
        }
    }

    fun onJelajahTabSelected() {
        // Jelajah posts are synced directly in real-time from Firebase Firestore
    }

    fun refreshJelajahMuc() {
        viewModelScope.launch {
            repository.refreshFeed()
        }
    }

    fun deleteJelajahPost(postId: String) {
        viewModelScope.launch {
            val res = repository.deleteJelajahPost(postId)
            _moderationFeedback.value = if (res.isSuccess) {
                "Postingan Jelajah dihapus."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal menghapus postingan Jelajah."
            }
        }
    }

    fun deleteJelajahComment(postId: String, commentId: String) {
        viewModelScope.launch {
            val res = repository.deleteJelajahComment(postId, commentId)
            _moderationFeedback.value = if (res.isSuccess) {
                "Komentar dihapus."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal menghapus komentar."
            }
        }
    }

    fun banJelajahUser(targetJid: String, reason: String) {
        viewModelScope.launch {
            val res = repository.banJelajahUser(targetJid, reason)
            _moderationFeedback.value = if (res.isSuccess) {
                "Pengguna $targetJid diblokir dari Jelajah."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal memblokir pengguna."
            }
        }
    }

    fun unbanJelajahUser(targetJid: String) {
        viewModelScope.launch {
            val res = repository.unbanJelajahUser(targetJid)
            _moderationFeedback.value = if (res.isSuccess) {
                "Blokir untuk $targetJid telah dibuka."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal membuka blokir pengguna."
            }
        }
    }

    fun reportJelajahContent(
        post: com.ndregil.inchat.ui.model.FeedPost,
        reason: String,
        comment: com.ndregil.inchat.ui.model.FeedComment? = null
    ) {
        viewModelScope.launch {
            val res = repository.reportJelajahContent(post, reason, comment)
            _moderationFeedback.value = if (res.isSuccess) {
                "Laporan berhasil dikirim ke moderator Jelajah."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal mengirim laporan."
            }
        }
    }

    fun updateJelajahReportStatus(reportId: String, status: String) {
        viewModelScope.launch {
            val res = repository.updateJelajahReportStatus(reportId, status)
            _moderationFeedback.value = if (res.isSuccess) {
                if (status == "RESOLVED") "Laporan ditandai selesai." else "Laporan diabaikan."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal memperbarui status laporan."
            }
        }
    }

    fun deleteJelajahReport(reportId: String) {
        viewModelScope.launch {
            val res = repository.deleteJelajahReport(reportId)
            _moderationFeedback.value = if (res.isSuccess) {
                "Laporan dihapus."
            } else {
                res.exceptionOrNull()?.message ?: "Gagal menghapus laporan."
            }
        }
    }

    fun publishFeedPost(
        text: String,
        mediaUri: android.net.Uri? = null,
        backgroundColorHex: String = "#0284C7",
        targetTab: Int = 0,
        alsoShareToOther: Boolean = false
    ) {
        viewModelScope.launch {
            _feedPublishError.value = null
            if (targetTab == 0) {
                // Posting in Beranda is identical to creating a Story (+ PEP sync)
                isPublishingStory.value = true
                storyPublishError.value = null
                val storyRes = repository.publishStory(text, mediaUri, backgroundColorHex)
                if (storyRes.isFailure) {
                    val msg = storyRes.exceptionOrNull()?.message ?: "Gagal membagikan story"
                    storyPublishError.value = msg
                    _feedPublishError.value = msg
                }
                isPublishingStory.value = false

                if (alsoShareToOther) {
                    val exploreRes = repository.publishJelajahMucPost(text, mediaUri)
                    if (exploreRes.isFailure) {
                        _feedPublishError.value = exploreRes.exceptionOrNull()?.message ?: "Gagal menerbitkan postingan ke Jelajah"
                    }
                }
            } else {
                val exploreRes = repository.publishJelajahMucPost(text, mediaUri)
                if (exploreRes.isFailure) {
                    _feedPublishError.value = exploreRes.exceptionOrNull()?.message ?: "Gagal menerbitkan postingan ke Jelajah"
                }
                if (alsoShareToOther) {
                    isPublishingStory.value = true
                    val storyRes = repository.publishStory(text, mediaUri, backgroundColorHex)
                    if (storyRes.isFailure) {
                        val msg = storyRes.exceptionOrNull()?.message ?: "Gagal membagikan story"
                        storyPublishError.value = msg
                        if (_feedPublishError.value == null) _feedPublishError.value = msg
                    }
                    isPublishingStory.value = false
                }
            }
        }
    }

    fun toggleLikePost(post: com.ndregil.inchat.ui.model.FeedPost) {
        repository.toggleLikeFeedPost(post)
    }

    fun toggleFollowAuthor(authorJid: String) {
        repository.toggleFollowFeedAuthor(authorJid)
    }

    // --- XEP-0055 Temukan Pengguna ---
    val xep0055State: StateFlow<com.ndregil.inchat.data.network.Xep0055SearchState> = repository.xep0055State
    val followedFeedJids: StateFlow<Set<String>> = repository.followedFeedJids

    fun discoverXep0055Services() {
        viewModelScope.launch {
            repository.discoverXep0055Services()
        }
    }

    fun searchUsersXep0055(query: String, serviceDomain: String? = null) {
        viewModelScope.launch {
            repository.searchUsersXep0055(query, serviceDomain)
        }
    }

    fun selectXep0055Service(serviceDomain: String) {
        repository.selectXep0055Service(serviceDomain)
    }

    fun clearXep0055Error() {
        repository.clearXep0055Error()
    }

    fun getFeedAvatar(jid: String): ByteArray? {
        val clean = jid.trim()
        if (clean.isBlank()) return null
        val bare = clean.substringBefore("/").lowercase()
        return repository.smackAvatarManager.getAvatar(clean)
            ?: (if (bare != clean.lowercase()) repository.smackAvatarManager.getAvatar(bare) else null)
    }

    fun addComment(
        post: com.ndregil.inchat.ui.model.FeedPost,
        text: String,
        mediaUri: android.net.Uri? = null,
        parentCommentId: String? = null,
        replyToAuthorName: String? = null,
        replyTargetJid: String? = null,
        replyTargetMessageId: String? = null,
        replyToTargetNick: String? = null
    ) {
        repository.addFeedComment(
            post = post,
            text = text,
            mediaUri = mediaUri,
            parentCommentId = parentCommentId,
            replyToAuthorName = replyToAuthorName,
            replyTargetJid = replyTargetJid,
            replyTargetMessageId = replyTargetMessageId,
            replyToTargetNick = replyToTargetNick
        )
    }

    fun toggleLikeComment(
        post: com.ndregil.inchat.ui.model.FeedPost,
        comment: com.ndregil.inchat.ui.model.FeedComment
    ) {
        repository.toggleLikeFeedComment(post, comment)
    }

    fun sharePost(context: android.content.Context, post: com.ndregil.inchat.ui.model.FeedPost) {
        viewModelScope.launch {
            repository.incrementShareFeedPost(post.id)
            val shareBody = buildString {
                append(post.authorName)
                if (post.text.isNotBlank()) {
                    append(": \"")
                    append(post.text)
                    append("\"")
                }
                val mediaUrl = post.mediaUrl
                if (!mediaUrl.isNullOrBlank() && mediaUrl.startsWith("http", ignoreCase = true)) {
                    append("\n")
                    append(mediaUrl)
                }
                append("\n\nDibagikan melalui InChat Feed")
            }
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_SUBJECT, "Postingan oleh ${post.authorName}")
                putExtra(android.content.Intent.EXTRA_TEXT, shareBody)
            }
            val chooser = android.content.Intent.createChooser(intent, "Bagikan Postingan")
            chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }
}




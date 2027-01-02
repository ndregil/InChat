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
import com.ndregil.inchat.data.model.RoomServerConfig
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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    val senderNickname: String,
    val accountJid: String = ""
)

data class WhisperSessionContext(
    val roomJid: String,
    val accountJid: String = ""
)

data class WhisperFloatingSession(
    val sessionKey: String,
    val roomJid: String,
    val accountJid: String = "",
    val occupant: RoomOccupant,
    val roomName: String = "",
    val lastActivityMs: Long = System.currentTimeMillis(),
    val baselineUnreadSinceMs: Long = System.currentTimeMillis()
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
    val savedAccounts: StateFlow<List<XmppAccount>> = repository.savedAccounts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )
    val accountConnectionStatuses: StateFlow<Map<String, ConnectionStatus>> = repository.accountConnectionStatuses
    val accountConnectionErrors: StateFlow<Map<String, String?>> = repository.accountConnectionErrors
    val accountConnectionErrorTypes: StateFlow<Map<String, com.ndregil.inchat.data.model.ConnectionErrorType?>> =
        repository.accountConnectionErrorTypes
    val accountPresences: StateFlow<Map<String, UserPresence>> = repository.accountPresences
    val accountStatusMessages: StateFlow<Map<String, String>> = repository.accountStatusMessages
    val autoStatusConfigs: StateFlow<Map<String, com.ndregil.inchat.data.model.AutoStatusConfig>> =
        repository.autoStatusConfigs
    val blockedJidsByAccount: StateFlow<Map<String, Set<String>>> = repository.blockedJidsByAccount

    private fun normalizeAccountKey(jid: String?): String =
        jid?.trim()?.substringBefore("/")?.lowercase().orEmpty()

    private fun roomCompositeKey(accountJid: String?, roomJid: String): String =
        "${normalizeAccountKey(accountJid)}|${roomJid.trim().lowercase()}"

    private fun resolveSelectedAccount(roomJid: String, explicitAccountJid: String? = null): String {
        val explicit = normalizeAccountKey(explicitAccountJid)
        if (explicit.isNotBlank()) return explicit
        val selectedAcct = _selectedRoomAccountJid.value
        if (_selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true && !selectedAcct.isNullOrBlank()) {
            return selectedAcct
        }
        val fromRoom = allRooms.value.firstOrNull {
            it.jid.equals(roomJid, ignoreCase = true) && it.accountJid.isNotBlank()
        }?.accountJid
        if (!fromRoom.isNullOrBlank()) return normalizeAccountKey(fromRoom)
        val bare = roomJid.trim().substringBefore("/").lowercase()
        val fromRoster = rosterContacts.value.firstOrNull {
            it.jid.trim().substringBefore("/").equals(bare, ignoreCase = true) && it.accountJid.isNotBlank()
        }?.accountJid
        if (!fromRoster.isNullOrBlank()) return normalizeAccountKey(fromRoster)
        return normalizeAccountKey(currentAccount.value.jid)
    }

    private fun ensureForegroundServiceIfRunningAllowed() {
        try {
            if (!FcmPushManager.isUserClosedApp(getApplication())) {
                com.ndregil.inchat.data.network.fcm.XmppForegroundService.startService(getApplication())
            }
        } catch (e: Exception) {
            Log.w("XmppViewModel", "Unable to start foreground service: ${e.message}")
        }
    }

    private suspend fun stopForegroundServiceIfNoEnabledAccounts() {
        if (!repository.hasAnyEnabledAccount()) {
            try {
                com.ndregil.inchat.data.network.fcm.XmppForegroundService.stopService(getApplication())
            } catch (e: Exception) {
                Log.e("XmppViewModel", "Error stopping foreground service: ${e.message}")
            }
        }
    }

    fun switchToSavedAccount(jid: String) {
        viewModelScope.launch {
            clearSelectedRoom()
            currentInputText.value = ""
            resetInputCursor()
            ensureForegroundServiceIfRunningAllowed()
            repository.switchToSavedAccount(jid)
        }
    }

    fun focusAccount(jid: String, onFocused: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.focusAccount(jid)
            onFocused?.invoke()
        }
    }

    private val foregroundServiceMutex = Mutex()

    fun setAccountEnabled(jid: String, enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled && _selectedRoomAccountJid.value?.equals(normalizeAccountKey(jid), ignoreCase = true) == true) {
                clearSelectedRoom()
            }
            if (enabled) {
                foregroundServiceMutex.withLock {
                    ensureForegroundServiceIfRunningAllowed()
                }
            }
            repository.setAccountEnabled(jid, enabled)
            if (!enabled) {
                foregroundServiceMutex.withLock {
                    stopForegroundServiceIfNoEnabledAccounts()
                }
            }
        }
    }

    fun reconnectAccount(jid: String) {
        viewModelScope.launch {
            ensureForegroundServiceIfRunningAllowed()
            repository.reconnectAccount(jid)
        }
    }

    fun removeSavedAccount(jid: String) {
        viewModelScope.launch {
            if (_selectedRoomAccountJid.value?.equals(normalizeAccountKey(jid), ignoreCase = true) == true) {
                clearSelectedRoom()
            }
            repository.signOut(jid)
            stopForegroundServiceIfNoEnabledAccounts()
        }
    }
    val stanzaLogs: StateFlow<List<StanzaLog>> = repository.stanzaLogs
    val allRoomOccupants: StateFlow<Map<String, List<RoomOccupant>>> = repository.roomOccupants
    val rosterContacts: StateFlow<List<RosterContact>> = repository.rosterContacts
    val rosterPresenceMap: StateFlow<Map<String, UserPresence>> = repository.rosterPresenceMap
    val isRosterLoading: StateFlow<Boolean> = repository.isRosterLoading
    val blockedJids: StateFlow<Set<String>> = repository.blockedJids
    val pendingSubscriptionRequests: StateFlow<Map<String, Set<String>>> = repository.pendingSubscriptionRequests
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
    val pendingDirectMucInvites: StateFlow<List<com.ndregil.inchat.data.model.DirectMucInvite>> =
        repository.pendingDirectMucInvites
    val jingleFileTransfers: StateFlow<List<com.ndregil.inchat.data.model.JingleFileTransferItem>> =
        repository.jingleFileTransfers
    val typingUsersByRoom: StateFlow<Map<String, List<String>>> = repository.typingUsersByRoom

    val myAvatar: StateFlow<ByteArray?> = combine(
        currentAccount,
        repository.allAvatarUpdates.onStart { emit("") }
    ) { acc, _ ->
        val myJid = acc.jid.ifBlank {
            if (acc.username.isNotBlank() && acc.domain.isNotBlank()) {
                "${acc.username.trim()}@${acc.domain.trim()}"
            } else ""
        }
        if (myJid.isBlank()) null else repository.getAvatarForAccount(myJid, myJid)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun getAccountAvatar(accountJid: String): ByteArray? {
        val norm = normalizeAccountKey(accountJid)
        if (norm.isBlank()) return null
        return repository.getAvatarForAccount(norm, norm)
    }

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

    private val _translatingMessageIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingMessageIds: StateFlow<Set<String>> = _translatingMessageIds.asStateFlow()

    fun translateMessage(messageId: String, accountJid: String? = null) {
        if (_translatingMessageIds.value.contains(messageId)) return
        _translatingMessageIds.value = _translatingMessageIds.value + messageId
        viewModelScope.launch {
            try {
                val targetLang = repository.translationPreferences.first().targetLanguageCode
                val result = repository.translateMessage(messageId, targetLang, accountJid)
                if (result.isNullOrBlank()) {
                    autoJoinToastStatus.value = activeStrings().vmTranslateFailedToast
                }
            } finally {
                _translatingMessageIds.value = _translatingMessageIds.value - messageId
            }
        }
    }

    sealed class PendingOmemoBypassAction {
        abstract val targetJid: String
        abstract val failedMessageId: String
        abstract val reason: String
        abstract val accountJid: String

        data class TextOrLocation(
            override val targetJid: String,
            override val failedMessageId: String,
            override val reason: String,
            val text: String,
            val myNickname: String,
            val replyToMessageId: String? = null,
            val replyToSender: String? = null,
            val replyToText: String? = null,
            override val accountJid: String = ""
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
            val fromRosterContact: Boolean = false,
            override val accountJid: String = ""
        ) : PendingOmemoBypassAction()

        data class VoiceNote(
            override val targetJid: String,
            override val failedMessageId: String,
            override val reason: String,
            val audioFile: java.io.File,
            val durationSeconds: Int,
            val myNickname: String,
            override val accountJid: String = ""
        ) : PendingOmemoBypassAction()
    }

    sealed class PendingOmemoTrustAction {
        abstract val targetJid: String
        abstract val failedMessageId: String
        abstract val devices: List<OmemoUndecidedDevice>
        abstract val reason: String
        abstract val retryAttempted: Boolean
        abstract val accountJid: String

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
            val replyToText: String? = null,
            override val accountJid: String = ""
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
            val fromRosterContact: Boolean = false,
            override val accountJid: String = ""
        ) : PendingOmemoTrustAction()

        data class VoiceNote(
            override val targetJid: String,
            override val failedMessageId: String,
            override val devices: List<OmemoUndecidedDevice>,
            override val reason: String,
            override val retryAttempted: Boolean = false,
            val audioFile: java.io.File,
            val durationSeconds: Int,
            val myNickname: String,
            override val accountJid: String = ""
        ) : PendingOmemoTrustAction()
    }

    val omemoEnabledJids: StateFlow<Set<String>> = repository.omemoEncryptionManager.omemoEnabledJids
    val omemoEnabledCompositeKeys: StateFlow<Set<String>> = repository.omemoEncryptionManager.omemoEnabledCompositeKeys
    val contactOmemoSupport: StateFlow<Map<String, Boolean?>> = repository.omemoEncryptionManager.contactOmemoSupport
    val contactOmemoSupportComposite: StateFlow<Map<String, Boolean?>> = repository.omemoEncryptionManager.contactOmemoSupportComposite
    val autoTrustOmemo: StateFlow<Boolean> = repository.omemoEncryptionManager.autoTrustDevices

    private val _pendingOmemoBypass = MutableStateFlow<PendingOmemoBypassAction?>(null)
    val pendingOmemoBypass: StateFlow<PendingOmemoBypassAction?> = _pendingOmemoBypass.asStateFlow()

    private val _pendingOmemoTrust = MutableStateFlow<PendingOmemoTrustAction?>(null)
    val pendingOmemoTrust: StateFlow<PendingOmemoTrustAction?> = _pendingOmemoTrust.asStateFlow()

    fun isOmemoEnabledFor(jid: String, accountJid: String? = null): Boolean {
        val acct = resolveSelectedAccount(jid, accountJid)
        return repository.omemoEncryptionManager.isOmemoEnabledFor(jid, acct)
    }

    fun setOmemoEnabledFor(jid: String, enabled: Boolean, accountJid: String? = null) {
        val acct = resolveSelectedAccount(jid, accountJid)
        repository.omemoEncryptionManager.setOmemoEnabledFor(jid, enabled, acct)
        if (enabled) {
            refreshOmemoSupportFor(jid, acct)
        }
    }

    fun refreshOmemoSupportFor(jid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(jid, accountJid)
        val bare = repository.omemoEncryptionManager.toBareJid(jid)
        if (bare.isBlank() || repository.isMucJid(bare, acct)) return
        viewModelScope.launch {
            repository.omemoEncryptionManager.checkOmemoSupport(bare, forceRefresh = true, accountJid = acct)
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

        val acct = pending.accountJid.ifBlank { resolveSelectedAccount(pending.targetJid) }
        viewModelScope.launch(Dispatchers.IO) {
            trustableDevices.forEach { item ->
                item.fingerprint?.let { fp ->
                    trustOmemoIdentity(item.device, fp, TrustState.trusted, acct)
                }
            }
            if (skippedCount > 0) {
                autoJoinToastStatus.value = AppRes.str(
                    getApplication(),
                    "omemo_trust_skipped_null_fp",
                    skippedCount
                )
            }

            // Hapus record gagal sementara sebelum mengirim ulang agar tidak terjadi duplikasi
            repository.deleteMessageById(pending.failedMessageId, acct)

            val retryOutcome = when (pending) {
                is PendingOmemoTrustAction.TextOrLocation -> {
                    repository.sendMessage(
                        roomJid = pending.targetJid,
                        text = pending.text,
                        myNickname = pending.myNickname,
                        replyToMessageId = pending.replyToMessageId,
                        replyToSender = pending.replyToSender,
                        replyToText = pending.replyToText,
                        accountJid = acct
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
                            description = pending.description,
                            accountJid = acct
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
                            accountJid = acct
                        )
                    }
                }
                is PendingOmemoTrustAction.VoiceNote -> {
                    repository.sendVoiceMessage(
                        roomJid = pending.targetJid,
                        audioFile = pending.audioFile,
                        durationSeconds = pending.durationSeconds,
                        myNickname = pending.myNickname,
                        accountJid = acct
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
                            replyToText = pending.replyToText,
                            accountJid = acct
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
                            fromRosterContact = pending.fromRosterContact,
                            accountJid = acct
                        )
                        is PendingOmemoTrustAction.VoiceNote -> PendingOmemoBypassAction.VoiceNote(
                            targetJid = pending.targetJid,
                            failedMessageId = retryOutcome.failedMessageId,
                            reason = retryOutcome.reason,
                            audioFile = pending.audioFile,
                            durationSeconds = pending.durationSeconds,
                            myNickname = pending.myNickname,
                            accountJid = acct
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
        val acct = pending.accountJid.ifBlank { resolveSelectedAccount(pending.targetJid) }
        viewModelScope.launch(Dispatchers.IO) {
            // Hapus record gagal sementara agar digantikan satu pengiriman plaintext untuk pesan ini saja (saklar tetap ON)
            repository.deleteMessageById(pending.failedMessageId, acct)
            when (pending) {
                is PendingOmemoBypassAction.TextOrLocation -> {
                    val outcome = repository.sendMessage(
                        roomJid = pending.targetJid,
                        text = pending.text,
                        myNickname = pending.myNickname,
                        replyToMessageId = pending.replyToMessageId,
                        replyToSender = pending.replyToSender,
                        replyToText = pending.replyToText,
                        allowPlaintextOnce = true,
                        accountJid = acct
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
                            allowPlaintextOnce = true,
                            accountJid = acct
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
                            allowPlaintextOnce = true,
                            accountJid = acct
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
                        allowPlaintextOnce = true,
                        accountJid = acct
                    )
                    if (outcome is SendMessageOutcome.Failed) {
                        autoJoinToastStatus.value = "Gagal mengirim pesan suara: ${outcome.reason}"
                    }
                }
            }
        }
    }

    fun setAutoTrustOmemo(enabled: Boolean, accountJid: String? = null) {
        val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        repository.omemoEncryptionManager.setAutoTrustDevices(enabled, acct)
    }

    fun getOwnOmemoFingerprint(accountJid: String? = null): String? {
        val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        return repository.omemoEncryptionManager.getOwnFingerprint(acct)
    }

    fun getOwnOmemoDeviceId(accountJid: String? = null): Int? {
        val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        return repository.omemoEncryptionManager.getOwnDeviceId(acct)
    }

    suspend fun getActiveFingerprints(
        jid: String,
        accountJid: String? = null
    ): Map<org.jivesoftware.smackx.omemo.internal.OmemoDevice, String> {
        val acct = resolveSelectedAccount(jid, accountJid)
        return repository.omemoEncryptionManager.getActiveFingerprints(jid, acct)
    }

    fun trustOmemoIdentity(
        device: org.jivesoftware.smackx.omemo.internal.OmemoDevice,
        fp: org.jivesoftware.smackx.omemo.trust.OmemoFingerprint,
        state: org.jivesoftware.smackx.omemo.trust.TrustState,
        accountJid: String? = null
    ) {
        val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        repository.omemoEncryptionManager.setTrust(device, fp, state, acct)
    }

    val autoJoinToastStatus = MutableStateFlow<String?>(null)
    fun clearAutoJoinToastStatus() { autoJoinToastStatus.value = null }

    val isUploadingFile: StateFlow<Boolean> = repository.isUploadingFile

    val isSyncingBookmarks = MutableStateFlow(false)
    fun syncBookmarks(accountJid: String? = null) {
        viewModelScope.launch {
            isSyncingBookmarks.value = true
            try {
                val result = repository.syncServerBookmarks(accountJid)
                result.fold(
                    onSuccess = {
                        autoJoinToastStatus.value = "Favorit berhasil disinkronkan dari server."
                    },
                    onFailure = { err ->
                        val msg = err.localizedMessage ?: err.message ?: "Terjadi kesalahan"
                        Log.e("XmppViewModel", "Gagal sinkronisasi favorit: $msg", err)
                        autoJoinToastStatus.value = "Gagal sinkronisasi: $msg"
                    }
                )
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

    fun getRoomAvatar(roomJid: String, accountJid: String? = null): ByteArray? {
        return repository.getRoomAvatar(roomJid, accountJid ?: resolveSelectedAccount(roomJid))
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
            repository.allAvatarUpdates.collect {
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
        val contactByComposite = contacts.associateBy {
            "${normalizeAccountKey(it.accountJid)}|${it.jid.trim().substringBefore("/").lowercase()}"
        }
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
            val bare = room.jid.trim().substringBefore("/").lowercase()
            val acct = normalizeAccountKey(room.accountJid)
            val contact = (if (acct.isNotBlank()) contactByComposite["$acct|$bare"] else null) ?: contactByBare[bare]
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
                it.topic.contains(query, ignoreCase = true) ||
                it.accountJid.contains(query, ignoreCase = true)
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
                it.jid.contains(query, ignoreCase = true) ||
                it.accountJid.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedRooms: StateFlow<List<XmppRoom>> = combine(groupRooms, roomConfigs) { rooms, configs ->
        val configByComposite = configs.associateBy { roomCompositeKey(it.accountJid, it.roomJid) }
        val bookmarkedComposite = configs.filter { it.isBookmarked && it.isGroupChat }
            .map { roomCompositeKey(it.accountJid, it.roomJid) }
            .toSet()
        val bookmarkedBare = configs.filter { it.isBookmarked && it.isGroupChat }.map { it.roomJid.lowercase() }.toSet()
        val pairedConfigKeys = mutableSetOf<String>()
        val matched = rooms.filter { room ->
            room.isGroupChat && (
                room.isBookmarked ||
                    bookmarkedComposite.contains(roomCompositeKey(room.accountJid, room.jid)) ||
                    (room.accountJid.isBlank() && bookmarkedBare.contains(room.jid.lowercase()))
            )
        }.map { room ->
            val cfg = configByComposite[roomCompositeKey(room.accountJid, room.jid)]
                ?: configs.firstOrNull {
                    it.roomJid.equals(room.jid, ignoreCase = true) &&
                        (room.accountJid.isBlank() || it.accountJid.isBlank())
                }
            if (cfg != null) {
                pairedConfigKeys.add(roomCompositeKey(cfg.accountJid, cfg.roomJid))
                room.copy(
                    name = cfg.roomName.takeIf { it.isNotBlank() } ?: room.name,
                    myNickname = cfg.nickname.takeIf { it.isNotBlank() } ?: room.myNickname,
                    password = cfg.password ?: room.password,
                    colorHex = cfg.colorHex.takeIf { it.isNotBlank() } ?: room.colorHex,
                    isBookmarked = (room.isBookmarked || cfg.isBookmarked) && room.isGroupChat,
                    isAutoJoin = room.isAutoJoin && cfg.isAutoJoin
                )
            } else {
                room
            }
        }.filter { it.isGroupChat }
        val matchedKeys = matched.map { roomCompositeKey(it.accountJid, it.jid) }.toSet()
        val matchedBareJids = matched.map { it.jid.trim().substringBefore("/").lowercase() }.toSet()
        val extraFromConfigs = configs.filter { cfg ->
            val cfgKey = roomCompositeKey(cfg.accountJid, cfg.roomJid)
            val cfgBare = cfg.roomJid.trim().substringBefore("/").lowercase()
            cfg.isBookmarked && cfg.isGroupChat &&
                !matchedKeys.contains(cfgKey) &&
                !pairedConfigKeys.contains(cfgKey) &&
                !(cfg.accountJid.isBlank() && matchedBareJids.contains(cfgBare))
        }.map { cfg ->
            XmppRoom(
                jid = cfg.roomJid,
                name = cfg.roomName.ifBlank { "# " + cfg.roomJid.substringBefore("@") },
                topic = cfg.subject,
                myNickname = cfg.nickname,
                isJoined = false,
                isBookmarked = true,
                colorHex = cfg.colorHex,
                password = cfg.password,
                isAutoJoin = cfg.isAutoJoin,
                isGroupChat = true,
                accountJid = cfg.accountJid
            )
        }.filter { it.isGroupChat }
        (matched + extraFromConfigs).filter { it.isGroupChat }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedDirectChats: StateFlow<List<XmppRoom>> = combine(directChats, roomConfigs) { rooms, configs ->
        val bookmarkedComposite = configs.filter { it.isBookmarked }
            .map { roomCompositeKey(it.accountJid, it.roomJid) }
            .toSet()
        val bookmarkedBare = configs.filter { it.isBookmarked }.map { it.roomJid.lowercase() }.toSet()
        rooms.filter { room ->
            room.isBookmarked ||
                bookmarkedComposite.contains(roomCompositeKey(room.accountJid, room.jid)) ||
                (room.accountJid.isBlank() && bookmarkedBare.contains(room.jid.lowercase()))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Currently selected / active room JID & owning account JID
    private val _selectedRoomJid = MutableStateFlow<String?>(null)
    val selectedRoomJid: StateFlow<String?> = _selectedRoomJid.asStateFlow()

    private val _selectedRoomAccountJid = MutableStateFlow<String?>(null)
    val selectedRoomAccountJid: StateFlow<String?> = _selectedRoomAccountJid.asStateFlow()

    // Active room object with graceful fallback or virtual room for new chats
    val activeRoom: StateFlow<XmppRoom?> = combine(
        allRooms,
        rosterContacts,
        _selectedRoomJid,
        _selectedRoomAccountJid
    ) { rooms, contacts, jid, selectedAcct ->
        if (jid == null) {
            return@combine null
        }

        val found = rooms.find { room ->
            room.jid.equals(jid, ignoreCase = true) &&
                (selectedAcct.isNullOrBlank() || room.accountJid.equals(selectedAcct, ignoreCase = true))
        } ?: if (selectedAcct.isNullOrBlank()) {
            rooms.find { it.jid.equals(jid, ignoreCase = true) }
        } else {
            null
        }

        val effectiveAcct = normalizeAccountKey(selectedAcct ?: found?.accountJid ?: currentAccount.value.jid)
        val bareJid = jid.trim().substringBefore("/")
        val contactMatch = contacts.find { contact ->
            contact.jid.trim().substringBefore("/").equals(bareJid, ignoreCase = true) &&
                (effectiveAcct.isBlank() || contact.accountJid.equals(effectiveAcct, ignoreCase = true))
        } ?: if (effectiveAcct.isBlank()) {
            contacts.find { it.jid.trim().substringBefore("/").equals(bareJid, ignoreCase = true) }
        } else {
            null
        }
        val contactDisplayName = contactMatch?.displayName?.takeIf { it.isNotBlank() }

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
            lastMessageText = "",
            accountJid = effectiveAcct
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

    // Messages for active room (scoped by accountJid)
    val activeRoomMessages: StateFlow<List<XmppMessage>> =
        combine(_selectedRoomJid, _selectedRoomAccountJid, _roomMessageLimits) { jid, acct, limits ->
            val resolvedAcct = if (!jid.isNullOrBlank()) resolveSelectedAccount(jid, acct) else ""
            val limit = if (!jid.isNullOrBlank()) {
                limits[roomCompositeKey(resolvedAcct, jid)] ?: limits[jid] ?: DEFAULT_LIMIT
            } else DEFAULT_LIMIT
            Triple(jid, resolvedAcct, limit)
        }
            .distinctUntilChanged()
            .flatMapLatest { (jid, acct, limit) ->
                if (jid.isNullOrBlank()) flowOf(emptyList())
                else (repository.getMessagesForRoom(jid, maxCount = limit, accountJid = acct.ifBlank { null }) ?: flowOf(emptyList()))
                    .catch { emit(emptyList()) }
            }
            .combine(rosterContacts) { msgs, contacts ->
                if (msgs.isEmpty() || contacts.isEmpty()) return@combine msgs
                val contactByComposite = contacts.associateBy {
                    "${normalizeAccountKey(it.accountJid)}|${it.jid.trim().substringBefore("/").lowercase()}"
                }
                val contactByBare = contacts.associateBy { it.jid.trim().substringBefore("/").lowercase() }
                msgs.map { msg ->
                    val msgAcct = normalizeAccountKey(msg.accountJid)
                    if (!msg.isMine &&
                        msg.messageType != MessageType.GROUPCHAT &&
                        msg.messageType != MessageType.WHISPER &&
                        !repository.isMucJid(msg.roomJid, msgAcct.ifBlank { null })
                    ) {
                        val senderBare = msg.senderJid.trim().substringBefore("/").lowercase()
                            .ifBlank { msg.roomJid.trim().substringBefore("/").lowercase() }
                        val roomBare = msg.roomJid.trim().substringBefore("/").lowercase()
                        val contact = (if (msgAcct.isNotBlank()) {
                            contactByComposite["$msgAcct|$senderBare"] ?: contactByComposite["$msgAcct|$roomBare"]
                        } else null) ?: contactByBare[senderBare] ?: contactByBare[roomBare]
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
        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val limitKey = roomCompositeKey(acct, room.jid)
        val currentLimit = _roomMessageLimits.value[limitKey] ?: _roomMessageLimits.value[room.jid] ?: 100
        if (currentLimit >= 300) {
            onComplete(0)
            return
        }

        val newLimit = (currentLimit + 50).coerceAtMost(300)
        _roomMessageLimits.value = _roomMessageLimits.value + (limitKey to newLimit)

        viewModelScope.launch {
            isLoadingOlderMessages.value = true
            try {
                val fetchedCount = repository.loadOlderMamHistory(room.jid, limit = 100, accountJid = acct.ifBlank { null })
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
    val activeRoomOccupants: StateFlow<List<RoomOccupant>> = combine(
        allRoomOccupants,
        activeRoom,
        _selectedRoomJid,
        _selectedRoomAccountJid
    ) { map, room, selectedJid, selectedAcct ->
        val jid = room?.jid ?: selectedJid
        val acct = normalizeAccountKey(room?.accountJid ?: selectedAcct)
        if (jid != null) {
            val norm = jid.trim().lowercase()
            val composite = if (acct.isNotBlank()) "$acct|$norm" else ""
            (if (composite.isNotBlank()) map[composite] else null)
                ?: map[jid]
                ?: map[norm]
                ?: map.entries.firstOrNull { it.key.equals(jid.trim(), ignoreCase = true) }?.value
                ?: emptyList()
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

    private val _directoryCurrentPage = MutableStateFlow(1)
    val directoryCurrentPage: StateFlow<Int> = _directoryCurrentPage.asStateFlow()

    private val _directoryHasNextPage = MutableStateFlow(false)
    val directoryHasNextPage: StateFlow<Boolean> = _directoryHasNextPage.asStateFlow()

    private val _directoryQuery = MutableStateFlow("")
    val directoryQuery: StateFlow<String> = _directoryQuery.asStateFlow()

    private val _hasLoadedDirectoryOnce = MutableStateFlow(false)
    val hasLoadedDirectoryOnce: StateFlow<Boolean> = _hasLoadedDirectoryOnce.asStateFlow()

    private val directoryNextPageUrlCache = mutableMapOf<Pair<String, Int>, String>()
    private var directoryLoadJob: Job? = null

    private val _isDirectoryLoading = MutableStateFlow(false)
    val isDirectoryLoading: StateFlow<Boolean> = _isDirectoryLoading.asStateFlow()

    private val _directoryError = MutableStateFlow<String?>(null)
    val directoryError: StateFlow<String?> = _directoryError.asStateFlow()

    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = repository.discoveredRooms
    val isDiscovering: StateFlow<Boolean> = repository.isDiscovering
    val mucServiceDomains: StateFlow<List<String>> = repository.mucServiceDomains
    val serverDiscoResult: StateFlow<ServerDiscoResult> = repository.serverDiscoResult
    val isDiscoServerLoading: StateFlow<Boolean> = repository.isDiscoServerLoading

    private val _discoverAccountJid = MutableStateFlow("")
    val discoverAccountJid: StateFlow<String> = combine(
        _discoverAccountJid,
        currentAccount,
        savedAccounts
    ) { selected, current, saved ->
        val cleanSelected = normalizeAccountKey(selected)
        if (cleanSelected.isNotBlank() && saved.any { normalizeAccountKey(it.jid) == cleanSelected }) {
            cleanSelected
        } else {
            val curClean = normalizeAccountKey(current.jid)
            if (curClean.isNotBlank()) curClean
            else normalizeAccountKey(saved.firstOrNull { it.isActive }?.jid ?: saved.firstOrNull()?.jid)
        }
    }.distinctUntilChanged().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ""
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val discoverServerDiscoResult: StateFlow<ServerDiscoResult> = discoverAccountJid
        .flatMapLatest { acct -> repository.observeServerDiscoResult(acct) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ServerDiscoResult())

    @OptIn(ExperimentalCoroutinesApi::class)
    val isDiscoverServerDiscoLoading: StateFlow<Boolean> = discoverAccountJid
        .flatMapLatest { acct -> repository.observeIsDiscoServerLoading(acct) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Local Service Discovery (scoped per account JID)
    private val _discoveredServicesByAccount = MutableStateFlow<Map<String, List<com.ndregil.inchat.data.model.DiscoveredItem>>>(emptyMap())
    private val _servicesLoadingAccounts = MutableStateFlow<Set<String>>(emptySet())
    private val _localServicesErrorsByAccount = MutableStateFlow<Map<String, String?>>(emptyMap())
    private val _attemptedServicesAccounts = MutableStateFlow<Set<String>>(emptySet())
    private val localServicesJobs = mutableMapOf<String, Job>()
    private val discoServerJobs = mutableMapOf<String, Job>()

    val discoveredServices: StateFlow<List<com.ndregil.inchat.data.model.DiscoveredItem>> = combine(
        _discoveredServicesByAccount,
        discoverAccountJid
    ) { map, acct ->
        val clean = normalizeAccountKey(acct)
        map[clean] ?: emptyList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val isServicesLoading: StateFlow<Boolean> = combine(
        _servicesLoadingAccounts,
        discoverAccountJid
    ) { loadingSet, acct ->
        loadingSet.contains(normalizeAccountKey(acct))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val localServicesError: StateFlow<String?> = combine(
        _localServicesErrorsByAccount,
        discoverAccountJid
    ) { errMap, acct ->
        errMap[normalizeAccountKey(acct)]
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val hasAttemptedLocalServices: StateFlow<Boolean> = combine(
        _attemptedServicesAccounts,
        discoverAccountJid
    ) { attemptedSet, acct ->
        attemptedSet.contains(normalizeAccountKey(acct))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    fun selectDiscoverAccount(accountJid: String) {
        val clean = normalizeAccountKey(accountJid)
        if (clean.isBlank()) return
        _discoverAccountJid.value = clean
        val alreadyAttempted = _attemptedServicesAccounts.value.contains(clean)
        if (!alreadyAttempted && accountConnectionStatuses.value[clean] == ConnectionStatus.CONNECTED) {
            discoverLocalServices(clean)
        }
    }

    fun discoverLocalServices(accountJid: String? = null) {
        val acct = normalizeAccountKey(accountJid ?: discoverAccountJid.value.ifBlank { currentAccount.value.jid })
        localServicesJobs[acct]?.cancel()
        lateinit var job: Job
        job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            _servicesLoadingAccounts.value = _servicesLoadingAccounts.value + acct
            _localServicesErrorsByAccount.value = _localServicesErrorsByAccount.value + (acct to null)
            val accModel = savedAccounts.value.find { normalizeAccountKey(it.jid) == acct } ?: currentAccount.value
            val domain = accModel.domain.trim()
            if (domain.isBlank()) {
                _discoveredServicesByAccount.value = _discoveredServicesByAccount.value + (acct to emptyList())
                _localServicesErrorsByAccount.value = _localServicesErrorsByAccount.value + (acct to "Domain server akun belum dikonfigurasi.")
                _attemptedServicesAccounts.value = _attemptedServicesAccounts.value + acct
                if (localServicesJobs[acct] === job) {
                    _servicesLoadingAccounts.value = _servicesLoadingAccounts.value - acct
                }
                return@launch
            }
            try {
                val result = repository.discoverItems(domain, accountJid = acct.ifBlank { null })
                result.fold(
                    onSuccess = { items ->
                        _discoveredServicesByAccount.value = _discoveredServicesByAccount.value + (acct to items)
                        _localServicesErrorsByAccount.value = _localServicesErrorsByAccount.value + (acct to null)
                    },
                    onFailure = { err ->
                        _discoveredServicesByAccount.value = _discoveredServicesByAccount.value + (acct to emptyList())
                        _localServicesErrorsByAccount.value = _localServicesErrorsByAccount.value + (
                            acct to (err.localizedMessage ?: "Gagal memindai layanan $domain.")
                        )
                    }
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _discoveredServicesByAccount.value = _discoveredServicesByAccount.value + (acct to emptyList())
                _localServicesErrorsByAccount.value = _localServicesErrorsByAccount.value + (
                    acct to (e.localizedMessage ?: "Gagal memindai layanan $domain.")
                )
            } finally {
                _attemptedServicesAccounts.value = _attemptedServicesAccounts.value + acct
                if (localServicesJobs[acct] === job) {
                    _servicesLoadingAccounts.value = _servicesLoadingAccounts.value - acct
                }
            }
        }
        localServicesJobs[acct] = job
        job.start()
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
    val roomServerConfig = MutableStateFlow<RoomServerConfig?>(null)
    val targetManagementRoom = MutableStateFlow<XmppRoom?>(null)
    val discoParticipants = MutableStateFlow<List<com.ndregil.inchat.data.model.DiscoveredItem>>(emptyList())
    val discoParticipantsCount = MutableStateFlow<Int?>(null)
    val discoParticipantsError = MutableStateFlow<String?>(null)
    val isLoadingDiscoParticipants = MutableStateFlow(false)
    private var loadDiscoParticipantsJob: Job? = null

    // Moderation History scoped to whichever room is currently being managed/configured (bookmark or active room)
    @OptIn(ExperimentalCoroutinesApi::class)
    val managementRoomModerationHistory: StateFlow<List<XmppMessage>> = combine(
        targetManagementRoom,
        activeRoom
    ) { target, active ->
        target ?: active
    }
        .distinctUntilChangedBy { room ->
            if (room == null) "" else roomCompositeKey(room.accountJid, room.jid)
        }
        .flatMapLatest { room ->
            if (room == null) {
                flowOf(emptyList())
            } else {
                val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }.ifBlank { null }
                (repository.getMessagesForRoom(room.jid, maxCount = 200, accountJid = acct) ?: flowOf(emptyList()))
                    .map { list -> list.filter { it.messageType == MessageType.MODERATION } }
                    .catch { emit(emptyList()) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    private var loadAffiliationsJob: Job? = null
    private var loadedAffiliationsRoomKey: String? = null

    private fun clearAffiliationsLists(targetRoomKey: String? = null) {
        if (targetRoomKey == null || loadedAffiliationsRoomKey != targetRoomKey) {
            ownersList.value = emptyList()
            adminsList.value = emptyList()
            membersList.value = emptyList()
            outcastsList.value = emptyList()
            loadedAffiliationsRoomKey = targetRoomKey
        }
    }

    fun clearTargetManagementRoom() {
        loadAffiliationsJob?.cancel()
        loadDiscoParticipantsJob?.cancel()
        targetManagementRoom.value = null
        roomServerConfig.value = null
        discoParticipants.value = emptyList()
        discoParticipantsCount.value = null
        discoParticipantsError.value = null
        isLoadingDiscoParticipants.value = false
        clearAffiliationsLists(null)
    }

    fun loadRoomDiscoParticipants(roomJid: String, accountJid: String? = null) {
        val cleanRoomJid = roomJid.trim().substringBefore("/")
        if (cleanRoomJid.isBlank()) return
        val acct = resolveSelectedAccount(cleanRoomJid, accountJid)
        val acctArg = acct.ifBlank { null }
        loadDiscoParticipantsJob?.cancel()
        loadDiscoParticipantsJob = viewModelScope.launch {
            isLoadingDiscoParticipants.value = true
            discoParticipantsError.value = null
            try {
                coroutineScope {
                    val infoDeferred = async { repository.getRoomInfo(cleanRoomJid, acctArg) }
                    val itemsDeferred = async { repository.discoverItems(cleanRoomJid, acctArg) }
                    val discoInfoDeferred = async { repository.discoverInfo(cleanRoomJid, acctArg) }

                    val roomInfoResult = infoDeferred.await()
                    val itemsResult = itemsDeferred.await()
                    val discoInfoResult = discoInfoDeferred.await()

                    val parsedItems = itemsResult.getOrNull().orEmpty()
                        .filter { item ->
                            val itemJid = item.jid.trim()
                            itemJid.isNotBlank() && (
                                itemJid.contains("/") ||
                                    item.name.isNotBlank()
                                )
                        }
                        .distinctBy { it.jid.trim().lowercase() }

                    val infoCount = roomInfoResult.getOrNull()?.occupantsCount?.takeIf { it >= 0 }
                    val formCount = discoInfoResult.getOrNull()
                        ?.let { org.jivesoftware.smackx.xdata.packet.DataForm.from(it) }
                        ?.fields
                        ?.firstOrNull { it.variable == "muc#roominfo_occupants" }
                        ?.firstValue
                        ?.toString()
                        ?.trim()
                        ?.toIntOrNull()
                        ?.takeIf { it >= 0 }

                    discoParticipants.value = parsedItems
                    discoParticipantsCount.value = infoCount ?: formCount ?: if (itemsResult.isSuccess) parsedItems.size else null

                    if (itemsResult.isFailure && parsedItems.isEmpty()) {
                        val rawMsg = itemsResult.exceptionOrNull()?.localizedMessage?.trim().orEmpty()
                        discoParticipantsError.value = rawMsg.ifBlank {
                            "Server tidak mengizinkan pengambilan daftar peserta (disco#items)."
                        }
                    } else if (roomInfoResult.isFailure && discoInfoResult.isFailure && parsedItems.isEmpty()) {
                        val rawMsg = roomInfoResult.exceptionOrNull()?.localizedMessage?.trim().orEmpty()
                        discoParticipantsError.value = rawMsg.ifBlank {
                            "Gagal mengambil disco#info peserta room."
                        }
                    } else {
                        discoParticipantsError.value = null
                    }
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                discoParticipantsError.value = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gagal mengambil disco#info peserta room."
            } finally {
                isLoadingDiscoParticipants.value = false
            }
        }
    }
    val whisperTargetOccupant = MutableStateFlow<RoomOccupant?>(null)
    val whisperSessionContext = MutableStateFlow<WhisperSessionContext?>(null)
    private val _whisperFloatingSessions = MutableStateFlow<List<WhisperFloatingSession>>(emptyList())
    val whisperFloatingSessions: StateFlow<List<WhisperFloatingSession>> = _whisperFloatingSessions.asStateFlow()
    private val _activeWhisperSessionKey = MutableStateFlow<String?>(null)
    val activeWhisperSessionKey: StateFlow<String?> = _activeWhisperSessionKey.asStateFlow()
    private val _isWhisperBubbleExpanded = MutableStateFlow(false)
    val isWhisperBubbleExpanded: StateFlow<Boolean> = _isWhisperBubbleExpanded.asStateFlow()
    val expandedWhisperSessionKey: StateFlow<String?> = combine(
        _isWhisperBubbleExpanded,
        _activeWhisperSessionKey
    ) { expanded, activeKey ->
        if (expanded) activeKey else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val whisperMessagesByRoom: StateFlow<Map<String, List<XmppMessage>>> = _whisperFloatingSessions
        .map { sessions ->
            sessions.map {
                val acct = normalizeAccountKey(it.accountJid)
                val room = it.roomJid.trim()
                acct to room
            }.filter { (_, room) -> room.isNotBlank() }
                .distinctBy { (acct, room) -> roomCompositeKey(acct, room) }
        }
        .distinctUntilChanged()
        .flatMapLatest { rooms ->
            if (rooms.isEmpty()) {
                flowOf(emptyMap())
            } else {
                val flows = rooms.map { (acct, room) ->
                    val key = roomCompositeKey(acct, room)
                    repository.getWhisperMessagesForRoom(
                        roomJid = room,
                        maxCount = 60,
                        accountJid = acct.ifBlank { null }
                    ).map { list -> key to list }
                }
                combine(flows) { entries -> entries.toMap() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val whisperRoomMessages: StateFlow<List<XmppMessage>> = whisperSessionContext
        .flatMapLatest { ctx ->
            if (ctx == null || ctx.roomJid.isBlank()) {
                flowOf(emptyList())
            } else {
                repository.getWhisperMessagesForRoom(
                    roomJid = ctx.roomJid,
                    maxCount = 60,
                    accountJid = ctx.accountJid.ifBlank { null }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val whisperRoomOccupants: StateFlow<List<RoomOccupant>> = combine(
        whisperSessionContext,
        allRoomOccupants
    ) { ctx, allOcc ->
        if (ctx == null || ctx.roomJid.isBlank()) {
            emptyList()
        } else {
            val normRoom = ctx.roomJid.trim().lowercase()
            val normAcct = normalizeAccountKey(ctx.accountJid)
            val composite = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else ""
            (if (composite.isNotBlank()) allOcc[composite] else null)
                ?: allOcc[ctx.roomJid]
                ?: allOcc[normRoom]
                ?: emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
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
        viewModelScope.launch {
            repository.liveIncomingWhispers.collect { msg ->
                val senderNick = msg.senderNickname.trim()
                val rJid = msg.roomJid.trim()
                val acct = normalizeAccountKey(msg.accountJid)
                if (senderNick.isBlank() || rJid.isBlank()) return@collect
                val normRoom = rJid.lowercase()
                val composite = if (acct.isNotBlank()) "$acct|$normRoom" else ""
                val occMap = allRoomOccupants.value
                val occupants = (if (composite.isNotBlank()) occMap[composite] else null)
                    ?: occMap[rJid]
                    ?: occMap[normRoom]
                    ?: emptyList()
                val matched = occupants.find { it.nickname.equals(senderNick, ignoreCase = true) }
                    ?: RoomOccupant(
                        nickname = senderNick,
                        jid = msg.senderJid,
                        avatarKey = msg.avatarKey
                    )
                upsertIncomingWhisperSource(
                    occupant = matched,
                    roomJid = rJid,
                    accountJid = acct,
                    activityTimestampMs = msg.timestamp
                )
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
        whois: String? = null,
        accountJid: String? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            isRoomConfigLoading.value = true
            roomConfigStatus.value = "Menyimpan konfigurasi ruangan MUC..."

            // Persist notification preference locally
            val config = repository.getRoomConfigSync(roomJid, acct.ifBlank { null })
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
                whois = whois,
                accountJid = acct.ifBlank { null }
            )
            result.fold(
                onSuccess = {
                    roomServerConfig.value = RoomServerConfig(
                        roomJid = roomJid,
                        roomName = roomName.orEmpty(),
                        description = description.orEmpty(),
                        subject = subject.orEmpty(),
                        isPersistent = isPersistent,
                        isPublic = isPublic,
                        isMembersOnly = isMembersOnly,
                        isModerated = isModerated,
                        allowSubjectChange = allowSubjectChange,
                        isPasswordProtected = !password.isNullOrBlank(),
                        password = password.orEmpty(),
                        maxUsers = maxUsers ?: 0,
                        enableLogging = enableLogging,
                        allowInvites = allowInvites,
                        whois = whois ?: "anyone",
                        loadedFromServerForm = true
                    )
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

    fun openAdminPanel(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        val acctArg = acct.ifBlank { null }
        val targetKey = roomCompositeKey(acct, roomJid)
        roomAdminInfo.value = null
        roomServerConfig.value = null
        clearAffiliationsLists(targetKey)
        repository.refreshRoomOccupants(roomJid, acctArg)
        viewModelScope.launch {
            isRoomConfigLoading.value = true
            try {
                coroutineScope {
                    val infoDeferred = async { repository.getRoomInfo(roomJid, acctArg) }
                    val configDeferred = async { repository.getRoomConfiguration(roomJid, acctArg) }
                    roomAdminInfo.value = infoDeferred.await().getOrNull()
                    roomServerConfig.value = configDeferred.await().getOrNull()
                }
                loadRoomAffiliations(roomJid, acctArg)
                isAdminPanelOpen.value = true
            } finally {
                isRoomConfigLoading.value = false
            }
        }
    }

    fun openRoomManagementForBookmark(roomJid: String, actionType: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        val acctArg = acct.ifBlank { null }
        viewModelScope.launch {
            isRoomConfigLoading.value = true
            roomConfigStatus.value = "Memeriksa status kepemilikan room..."
            try {
                val entity = repository.getRoomEntity(roomJid, acctArg)
                val knownRoom = allRooms.value.find {
                    it.jid.equals(roomJid, ignoreCase = true) &&
                        (acct.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
                } ?: allRooms.value.find { it.jid.equals(roomJid, ignoreCase = true) }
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
                            isGroupChat = entity.isGroupChat,
                            accountJid = entity.accountJid
                        )
                    } else {
                        val accNick = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) }?.nickname
                            ?: currentAccount.value.nickname
                        XmppRoom(
                            jid = roomJid,
                            name = roomJid.substringBefore("@"),
                            topic = "",
                            myNickname = accNick,
                            myRole = OccupantRole.NONE,
                            myAffiliation = OccupantAffiliation.NONE,
                            colorHex = "#6366F1",
                            accountJid = acct
                        )
                    })

                val currentJid = (if (acct.isNotBlank()) acct else currentAccount.value.jid).trim().substringBefore("/").lowercase()
                val ownersResult = repository.getOwners(roomJid, acctArg)
                val owners = ownersResult.getOrElse { emptyList() }
                val adminsResult = repository.getAdmins(roomJid, acctArg)
                val admins = adminsResult.getOrElse { emptyList() }

                val isOwner = if (owners.isNotEmpty()) {
                    owners.any { it.jid.trim().substringBefore("/").lowercase() == currentJid }
                } else if (knownRoom.myAffiliation == OccupantAffiliation.OWNER || knownRoom.myRole == OccupantRole.OWNER) {
                    true
                } else {
                    false
                }

                val isAdmin = if (admins.isNotEmpty()) {
                    admins.any { it.jid.trim().substringBefore("/").lowercase() == currentJid }
                } else {
                    knownRoom.myAffiliation == OccupantAffiliation.ADMIN || knownRoom.myRole == OccupantRole.ADMIN
                }

                if (ownersResult.isFailure && adminsResult.isFailure && !isOwner && !isAdmin) {
                    val errMsg = ownersResult.exceptionOrNull()?.localizedMessage
                        ?: adminsResult.exceptionOrNull()?.localizedMessage
                        ?: "Tidak dapat memeriksa hak akses room saat ini."
                    roomConfigStatus.value = errMsg
                    isRoomConfigLoading.value = false
                    return@launch
                }

                val canManage = if (actionType == "config") {
                    isOwner
                } else {
                    isOwner || isAdmin
                }

                if (!canManage) {
                    val msg = if (actionType == "config") {
                        "Aksi dibatasi khusus untuk pemilik room (Owner only)."
                    } else {
                        "Aksi dibatasi khusus untuk pemilik atau admin room."
                    }
                    roomConfigStatus.value = msg
                    isRoomConfigLoading.value = false
                    return@launch
                }

                val resolvedAffiliation = when {
                    isOwner -> OccupantAffiliation.OWNER
                    isAdmin -> OccupantAffiliation.ADMIN
                    knownRoom.myAffiliation == OccupantAffiliation.OWNER -> OccupantAffiliation.OWNER
                    knownRoom.myAffiliation == OccupantAffiliation.ADMIN -> OccupantAffiliation.ADMIN
                    else -> OccupantAffiliation.OWNER
                }
                val resolvedRole = when (resolvedAffiliation) {
                    OccupantAffiliation.OWNER -> OccupantRole.OWNER
                    OccupantAffiliation.ADMIN -> OccupantRole.ADMIN
                    OccupantAffiliation.MEMBER -> OccupantRole.MEMBER
                    else -> OccupantRole.ADMIN
                }

                targetManagementRoom.value = knownRoom.copy(
                    accountJid = acct,
                    myAffiliation = resolvedAffiliation,
                    myRole = resolvedRole
                )
                val targetKey = roomCompositeKey(acct, roomJid)
                clearAffiliationsLists(targetKey)
                loadedAffiliationsRoomKey = targetKey
                if (owners.isNotEmpty() || ownersResult.isSuccess) {
                    ownersList.value = owners
                }
                if (admins.isNotEmpty() || adminsResult.isSuccess) {
                    adminsList.value = admins
                }
                repository.refreshRoomOccupants(roomJid, acctArg)
                roomAdminInfo.value = null
                roomServerConfig.value = null
                coroutineScope {
                    val infoDeferred = async { repository.getRoomInfo(roomJid, acctArg) }
                    val configDeferred = async { repository.getRoomConfiguration(roomJid, acctArg) }
                    roomAdminInfo.value = infoDeferred.await().getOrNull()
                    roomServerConfig.value = configDeferred.await().getOrNull()
                }

                if (actionType == "config") {
                    isRoomConfigOpen.value = true
                } else {
                    isAdminPanelOpen.value = true
                    loadRoomAffiliations(roomJid, acctArg)
                }
                roomConfigStatus.value = null
            } catch (e: Exception) {
                roomConfigStatus.value = "Gagal membuka manajemen room: ${e.localizedMessage}"
            } finally {
                isRoomConfigLoading.value = false
            }
        }
    }

    fun loadRoomInfo(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val info = repository.getRoomInfo(roomJid, acct.ifBlank { null })
            roomAdminInfo.value = info.getOrNull()
        }
    }

    // Active input text & keyboard cursor/selection tracking
    val editingMessage = MutableStateFlow<XmppMessage?>(null)
    val currentInputText = MutableStateFlow("")
    val currentInputSelection = MutableStateFlow(0 to 0)
    private val _pendingInputCursor = MutableStateFlow<Pair<Long, Int>?>(null)
    val pendingInputCursor: StateFlow<Pair<Long, Int>?> = _pendingInputCursor.asStateFlow()
    private var inputCursorSeq = 0L

    fun startEditingMessage(msg: XmppMessage) {
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        editingMessage.value = msg
        val initial = msg.body
        currentInputText.value = initial
        currentInputSelection.value = initial.length to initial.length
        inputCursorSeq += 1L
        _pendingInputCursor.value = inputCursorSeq to initial.length
        _inputFocusTrigger.value = _inputFocusTrigger.value + 1
    }

    fun cancelEditingMessage() {
        editingMessage.value = null
        currentInputText.value = ""
        resetInputCursor()
    }

    fun notifyTypingChanged(newText: String) {
        val room = activeRoom.value ?: return
        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        repository.onUserTypingChanged(
            roomJid = room.jid,
            isComposing = newText.isNotBlank(),
            accountJid = acct.ifBlank { null }
        )
    }

    fun updateInputSelection(start: Int, end: Int) {
        currentInputSelection.value = start.coerceAtLeast(0) to end.coerceAtLeast(0)
    }

    fun resetInputCursor() {
        currentInputSelection.value = 0 to 0
        _pendingInputCursor.value = null
    }

    private fun insertMentionAtCursor(rawMention: String) {
        val cleanMention = rawMention.trim()
        if (cleanMention.isBlank()) return
        val current = currentInputText.value
        val (rawStart, rawEnd) = currentInputSelection.value
        val start = minOf(rawStart, rawEnd).coerceIn(0, current.length)
        val end = maxOf(rawStart, rawEnd).coerceIn(0, current.length)
        val before = current.substring(0, start)
        val after = current.substring(end)
        val hasLeadingSpace = before.isEmpty() || before.last().isWhitespace()
        val hasTrailingSpace = after.isNotEmpty() && after.first().isWhitespace()
        val leading = if (hasLeadingSpace) "" else " "
        val trailing = if (hasTrailingSpace) "" else " "
        val inserted = leading + cleanMention + trailing
        val newText = before + inserted + after
        val newCursor = if (hasTrailingSpace) {
            (before.length + inserted.length + 1).coerceIn(0, newText.length)
        } else {
            (before.length + inserted.length).coerceIn(0, newText.length)
        }
        currentInputText.value = newText
        currentInputSelection.value = newCursor to newCursor
        inputCursorSeq += 1L
        _pendingInputCursor.value = inputCursorSeq to newCursor
        _inputFocusTrigger.value = _inputFocusTrigger.value + 1
    }

    init {
        // App will wait for user to configure account in AccountConnectionScreen
        loadDirectory()
        discoverLocalServices()
        viewModelScope.launch {
            combine(connectionStatus, _selectedRoomJid, _selectedRoomAccountJid) { status, roomJid, roomAcct ->
                Triple(status, roomJid, roomAcct)
            }.distinctUntilChanged().collect { (status, roomJid, roomAcct) ->
                if (!roomJid.isNullOrBlank() &&
                    (status == ConnectionStatus.AUTHENTICATING || status == ConnectionStatus.CONNECTED ||
                        accountConnectionStatuses.value[roomAcct] == ConnectionStatus.CONNECTED)
                ) {
                    repository.setActiveSelectedRoom(roomJid, roomAcct)
                }
            }
        }
    }

    fun setReplyMessage(msg: XmppMessage) {
        // Reply menyisipkan @nickname di posisi kursor tanpa menghapus mention lain
        replyingToMessage.value = null
        val cleanNick = msg.senderNickname.replace("@System", "").trim().removePrefix("@").trim()
        val mention = if (cleanNick.isBlank()) "@user" else "@$cleanNick"
        lastReplyMentionPrefix = null
        insertMentionAtCursor(mention)
    }

    fun clearReplyMessage() {
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        val cur = currentInputText.value
        val cleaned = cur.replace(Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*"""), "").trimStart()
        currentInputText.value = cleaned
    }

    private fun setSelectedRoomJid(jid: String?, accountJid: String? = null) {
        val cleanJid = jid?.trim()?.takeIf { it.isNotBlank() }
        val resolvedAcct = if (cleanJid != null) {
            normalizeAccountKey(accountJid).takeIf { it.isNotBlank() }
                ?: resolveSelectedAccount(cleanJid)
        } else {
            null
        }
        _selectedRoomAccountJid.value = resolvedAcct
        _selectedRoomJid.value = cleanJid
        repository.setActiveSelectedRoom(cleanJid, resolvedAcct)
        FcmPushManager.activeRoomJid = cleanJid
    }

    fun quoteMessage(msg: XmppMessage) {
        replyingToMessage.value = msg
        lastReplyMentionPrefix = null
        val current = currentInputText.value.trimStart()
        val cleanCurrent = current.replace(Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*"""), "").trimStart()
        currentInputText.value = cleanCurrent
        _inputFocusTrigger.value = _inputFocusTrigger.value + 1
    }

    fun insertMention(nickname: String) {
        val cleanNick = nickname.trim().removePrefix("@").trim()
        if (cleanNick.isBlank()) return
        insertMentionAtCursor("@$cleanNick")
    }

    fun clearSelectedRoom() {
        setSelectedRoomJid(null, null)
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        resetInputCursor()
    }

    fun selectRoom(jid: String, accountJid: String? = null, skipAutoJoin: Boolean = false) {
        val trimmedJid = jid.trim()
        if (trimmedJid.isBlank()) return
        val requestedAcct = normalizeAccountKey(accountJid)
        val existingRoom = allRooms.value.find { room ->
            room.jid.equals(trimmedJid, ignoreCase = true) &&
                (requestedAcct.isBlank() || room.accountJid.equals(requestedAcct, ignoreCase = true))
        } ?: if (requestedAcct.isBlank()) {
            allRooms.value.find { it.jid.equals(trimmedJid, ignoreCase = true) }
        } else null
        val anyAccountRoom = existingRoom ?: allRooms.value.find { it.jid.equals(trimmedJid, ignoreCase = true) }
        val canonicalJid = existingRoom?.jid ?: anyAccountRoom?.jid ?: trimmedJid
        val resolvedAcct = requestedAcct.ifBlank {
            normalizeAccountKey(existingRoom?.accountJid).ifBlank { resolveSelectedAccount(canonicalJid) }
        }
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        _inputFocusTrigger.value = 0
        resetInputCursor()
        setSelectedRoomJid(canonicalJid, resolvedAcct)
        FcmPushManager.clearRoomNotificationHistory(getApplication(), canonicalJid, resolvedAcct)
        val limitKey = roomCompositeKey(resolvedAcct, canonicalJid)
        if (!_roomMessageLimits.value.containsKey(limitKey)) {
            _roomMessageLimits.value = _roomMessageLimits.value + (limitKey to DEFAULT_LIMIT)
        }
        viewModelScope.launch {
            // Check if it's already in the room list for the target account and if it's NOT joined yet
            val room = existingRoom ?: allRooms.value.find {
                it.jid.equals(canonicalJid, ignoreCase = true) &&
                    (resolvedAcct.isBlank() || it.accountJid.equals(resolvedAcct, ignoreCase = true))
            } ?: if (requestedAcct.isBlank()) {
                allRooms.value.find { it.jid.equals(canonicalJid, ignoreCase = true) }
            } else null
            val acctModel = savedAccounts.value.find {
                normalizeAccountKey(it.jid) == resolvedAcct
            } ?: currentAccount.value
            val roomCfg = roomConfigs.value.firstOrNull {
                it.roomJid.equals(canonicalJid, ignoreCase = true) &&
                    (resolvedAcct.isBlank() || it.accountJid.equals(resolvedAcct, ignoreCase = true) || it.accountJid.isBlank())
            }
            val isGroup = room?.isGroupChat ?: anyAccountRoom?.isGroupChat ?: roomCfg?.isGroupChat ?: repository.isMucJid(canonicalJid, resolvedAcct.ifBlank { null })
            if (!skipAutoJoin && isGroup && (room == null || !room.isJoined)) {
                Log.i("XmppViewModel", "[$resolvedAcct] Selected room $canonicalJid is not joined. Triggering manual join...")
                val resolvedNick = room?.myNickname?.takeIf { it.isNotBlank() }
                    ?: roomCfg?.nickname?.takeIf { it.isNotBlank() }
                    ?: acctModel.nickname
                joinOrCreateRoom(
                    roomJid = room?.jid ?: canonicalJid,
                    roomName = roomCfg?.roomName?.takeIf { it.isNotBlank() } ?: room?.name ?: anyAccountRoom?.name ?: canonicalJid.substringBefore("@"),
                    nickname = resolvedNick,
                    topic = room?.topic ?: roomCfg?.subject ?: anyAccountRoom?.topic ?: "",
                    password = roomCfg?.password ?: room?.password ?: "",
                    saveToBookmarks = room?.isBookmarked ?: roomCfg?.isBookmarked ?: false,
                    selectOnSuccess = false,
                    accountJid = resolvedAcct.ifBlank { null }
                )
            }

            val acctArg = resolvedAcct.ifBlank { null }
            repository.markRoomAsRead(canonicalJid, acctArg)
            try {
                repository.sendDisplayedMarker(canonicalJid, acctArg)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "Displayed marker failed on selectRoom for $canonicalJid: ${e.message}")
            }
            try {
                repository.syncMamHistory(canonicalJid, accountJid = acctArg)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "MAM sync failed on selectRoom for $canonicalJid: ${e.message}")
            }
        }
    }

    fun markRoomAsRead(roomJid: String, accountJid: String? = null) {
        val cleanJid = roomJid.trim()
        if (cleanJid.isBlank()) return
        val acct = resolveSelectedAccount(cleanJid, accountJid)
        val acctArg = acct.ifBlank { null }
        FcmPushManager.clearRoomNotificationHistory(getApplication(), cleanJid, acct)
        viewModelScope.launch(Dispatchers.IO) {
            repository.markRoomAsRead(cleanJid, acctArg)
            try {
                repository.sendDisplayedMarker(cleanJid, acctArg)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "Displayed marker failed on markRoomAsRead for $cleanJid: ${e.message}")
            }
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

        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val activeEdit = editingMessage.value
        if (activeEdit != null) {
            editingMessage.value = null
            currentInputText.value = ""
            resetInputCursor()
            val acctArg = acct.ifBlank { null }
            viewModelScope.launch(Dispatchers.IO) {
                repository.editMessage(
                    roomJid = room.jid,
                    targetMessage = activeEdit,
                    newBody = trimmed,
                    accountJid = acctArg
                ).onFailure { err ->
                    autoJoinToastStatus.value = err.localizedMessage ?: "Gagal mengedit pesan."
                }
            }
            return
        }
        val nowMs = android.os.SystemClock.elapsedRealtime()
        val sig = "$acct|${room.jid.lowercase()}" to trimmed
        if (lastSentSignature == sig && (nowMs - lastSentElapsedMs) < 400L) {
            Log.d("XmppViewModel", "Ignoring duplicate rapid sendMessage tap in ${room.jid}")
            return
        }
        lastSentSignature = sig
        lastSentElapsedMs = nowMs

        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        val myNick = room.myNickname.ifBlank { accModel.nickname }
        val replyTarget = replyingToMessage.value
        val safeReplyToText = replyTarget?.let { target ->
            if (OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(target.messageType, target.body)) {
                OmemoEncryptionManager.ENCRYPTED_PREVIEW_MARKER
            } else {
                target.body
            }
        }

        var textToSend = trimmed
        var finalReplyId = replyTarget?.id
        var finalReplySender = replyTarget?.senderNickname
        var finalReplyText = safeReplyToText

        val legacyMatch = Regex("""^@([^\s(]+)\s*\([^)]+\)\s*"([^"]*)"\s*\n*([\s\S]*)""").find(trimmed)
        if (legacyMatch != null) {
            val rem = legacyMatch.groupValues[3].trim()
            if (rem.isNotBlank()) {
                textToSend = rem
            }
            if (finalReplySender.isNullOrBlank()) {
                finalReplySender = legacyMatch.groupValues[1].trim()
            }
            if (finalReplyText.isNullOrBlank()) {
                finalReplyText = legacyMatch.groupValues[2].trim()
            }
            if (finalReplyId.isNullOrBlank()) {
                finalReplyId = "legacy_quote"
            }
        } else if (replyTarget != null) {
            val stripped = trimmed.replace(Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*"""), "").trim()
            if (stripped.isNotBlank()) {
                textToSend = stripped
            }
        }

        // Clear input & reply bar immediately so UI responds instantaneously
        replyingToMessage.value = null
        lastReplyMentionPrefix = null
        currentInputText.value = ""
        resetInputCursor()

        val acctArg = acct.ifBlank { null }
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = repository.sendMessage(
                roomJid = room.jid,
                text = textToSend,
                myNickname = myNick,
                replyToMessageId = finalReplyId,
                replyToSender = finalReplySender,
                replyToText = finalReplyText,
                accountJid = acctArg
            )
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        text = textToSend,
                        myNickname = myNick,
                        replyToMessageId = finalReplyId,
                        replyToSender = finalReplySender,
                        replyToText = finalReplyText,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        text = textToSend,
                        myNickname = myNick,
                        replyToMessageId = finalReplyId,
                        replyToSender = finalReplySender,
                        replyToText = finalReplyText,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid, acct)) {
                        autoJoinToastStatus.value = "Pesan tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun sendDirectMucInvite(
        targetJid: String,
        roomJid: String,
        reason: String? = null,
        accountJid: String? = null,
        onComplete: ((Boolean, String?) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val res = repository.sendDirectMucInvite(
                targetJid = targetJid,
                roomJid = roomJid,
                reason = reason,
                accountJid = acct.ifBlank { null }
            )
            res.onSuccess {
                onComplete?.invoke(true, null)
            }.onFailure { err ->
                onComplete?.invoke(false, err.localizedMessage ?: "Gagal mengirim undangan.")
            }
        }
    }

    fun acceptDirectMucInvite(
        invite: com.ndregil.inchat.data.model.DirectMucInvite,
        onComplete: ((Boolean, String?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            repository.acceptDirectMucInvite(invite).onSuccess {
                selectRoom(invite.roomJid, invite.accountJid.ifBlank { null })
                onComplete?.invoke(true, null)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Gagal bergabung ke room undangan."
                autoJoinToastStatus.value = msg
                onComplete?.invoke(false, msg)
            }
        }
    }

    fun declineDirectMucInvite(invite: com.ndregil.inchat.data.model.DirectMucInvite) {
        repository.declineDirectMucInvite(invite.id, invite.accountJid.ifBlank { null })
    }

    fun sendFileViaJingleP2p(
        peerJid: String,
        uri: android.net.Uri,
        fileName: String? = null,
        mimeType: String? = null,
        accountJid: String? = null
    ) {
        val acct = resolveSelectedAccount(peerJid, accountJid)
        viewModelScope.launch {
            val res = repository.sendFileViaJingleP2p(
                peerJid = peerJid,
                fileUri = uri,
                fileName = fileName,
                mimeType = mimeType,
                accountJid = acct.ifBlank { null }
            )
            res.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal mengirim file via Jingle P2P."
            }
        }
    }

    fun acceptJingleFileTransfer(sid: String, accountJid: String? = null) {
        repository.acceptJingleFileTransfer(sid, accountJid)
    }

    fun declineJingleFileTransfer(sid: String, accountJid: String? = null) {
        repository.declineJingleFileTransfer(sid, accountJid)
    }

    fun dismissJingleFileTransfer(sid: String, accountJid: String? = null) {
        repository.dismissJingleFileTransfer(sid, accountJid)
    }

    private fun resolveWhisperRoomTarget(
        explicitRoomJid: String? = null,
        explicitAccountJid: String? = null
    ): Triple<String, String, String>? {
        val ctx = whisperSessionContext.value
        val active = activeRoom.value
        val targetRoomJid = explicitRoomJid?.trim()?.takeIf { it.isNotBlank() }
            ?: ctx?.roomJid?.takeIf { it.isNotBlank() }
            ?: active?.jid
            ?: return null
        val targetAcct = normalizeAccountKey(
            explicitAccountJid?.takeIf { it.isNotBlank() }
                ?: (if (ctx != null && ctx.roomJid.equals(targetRoomJid, ignoreCase = true)) ctx.accountJid else null)
                ?: active?.takeIf { it.jid.equals(targetRoomJid, ignoreCase = true) }?.accountJid
                ?: resolveSelectedAccount(targetRoomJid)
        )
        val matchedRoom = allRooms.value.firstOrNull { room ->
            room.jid.equals(targetRoomJid, ignoreCase = true) &&
                (targetAcct.isBlank() || room.accountJid.isBlank() || room.accountJid.equals(targetAcct, ignoreCase = true))
        } ?: if (active?.jid.equals(targetRoomJid, ignoreCase = true)) active else null
        val accModel = savedAccounts.value.find {
            it.jid.equals(targetAcct, ignoreCase = true)
        } ?: currentAccount.value
        val myNick = matchedRoom?.myNickname?.ifBlank { accModel.nickname } ?: accModel.nickname
        return Triple(targetRoomJid, targetAcct, myNick)
    }

    fun sendWhisper(
        targetNickname: String,
        text: String,
        roomJid: String? = null,
        accountJid: String? = null
    ) {
        val trimmed = text.trim()
        val (resolvedRoomJid, acct, myNick) = resolveWhisperRoomTarget(roomJid, accountJid) ?: return
        if (trimmed.isBlank() || targetNickname.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = repository.sendWhisperWithOutcome(resolvedRoomJid, targetNickname, trimmed, myNick, accountJid = acct.ifBlank { null })
            if (outcome is SendMessageOutcome.Failed) {
                autoJoinToastStatus.value = outcome.reason
            }
        }
    }

    fun sendWhisperFile(
        targetNickname: String,
        uri: android.net.Uri,
        fileName: String,
        fileSize: Long,
        mimeType: String,
        description: String = "",
        roomJid: String? = null,
        accountJid: String? = null
    ) {
        val (resolvedRoomJid, acct, myNick) = resolveWhisperRoomTarget(roomJid, accountJid) ?: return
        if (targetNickname.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = repository.sendWhisperFile(
                roomJid = resolvedRoomJid,
                targetNickname = targetNickname,
                uri = uri,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = mimeType,
                myNickname = myNick,
                description = description,
                accountJid = acct.ifBlank { null }
            )
            if (outcome is SendMessageOutcome.Failed) {
                autoJoinToastStatus.value = outcome.reason
            }
        }
    }

    fun sendWhisperVoice(
        targetNickname: String,
        audioFile: java.io.File,
        durationSeconds: Int,
        roomJid: String? = null,
        accountJid: String? = null
    ) {
        val (resolvedRoomJid, acct, myNick) = resolveWhisperRoomTarget(roomJid, accountJid) ?: return
        if (targetNickname.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val outcome = repository.sendWhisperVoice(
                roomJid = resolvedRoomJid,
                targetNickname = targetNickname,
                audioFile = audioFile,
                durationSeconds = durationSeconds,
                myNickname = myNick,
                accountJid = acct.ifBlank { null }
            )
            if (outcome is SendMessageOutcome.Failed) {
                autoJoinToastStatus.value = outcome.reason
            }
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
        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        val myNick = room.myNickname.ifBlank { accModel.nickname }
        val acctArg = acct.ifBlank { null }
        viewModelScope.launch {
            val outcome = repository.sendFile(
                roomJid = room.jid,
                uri = uri,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = mimeType,
                myNickname = myNick,
                description = description,
                accountJid = acctArg
            )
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
                        fromRosterContact = false,
                        accountJid = acct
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
                        fromRosterContact = false,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid, acct)) {
                        autoJoinToastStatus.value = "Berkas tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun sendVoiceMessage(audioFile: java.io.File, durationSeconds: Int) {
        val room = activeRoom.value ?: return
        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        val myNick = room.myNickname.ifBlank { accModel.nickname }
        val acctArg = acct.ifBlank { null }
        viewModelScope.launch {
            val outcome = repository.sendVoiceMessage(
                roomJid = room.jid,
                audioFile = audioFile,
                durationSeconds = durationSeconds,
                myNickname = myNick,
                accountJid = acctArg
            )
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.VoiceNote(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        audioFile = audioFile,
                        durationSeconds = durationSeconds,
                        myNickname = myNick,
                        accountJid = acct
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
                        myNickname = myNick,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid, acct)) {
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
        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        val myNick = room.myNickname.ifBlank { accModel.nickname }
        val cleanLabel = label.trim().ifBlank { "Lokasi Terkini" }
        val cleanDesc = description.trim()
        val header = if (cleanDesc.isNotBlank()) {
            "📍 $cleanLabel\n$cleanDesc"
        } else {
            "📍 $cleanLabel"
        }
        val coordsFormatted = String.format(java.util.Locale.US, "%.6f,%.6f", latitude, longitude)
        val locationText = "$header\nhttps://maps.google.com/?q=$coordsFormatted\ngeo:$coordsFormatted?z=16"
        val acctArg = acct.ifBlank { null }
        viewModelScope.launch {
            val outcome = repository.sendMessage(
                roomJid = room.jid,
                text = locationText,
                myNickname = myNick,
                accountJid = acctArg
            )
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    _pendingOmemoBypass.value = PendingOmemoBypassAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        reason = outcome.reason,
                        text = locationText,
                        myNickname = myNick,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    _pendingOmemoTrust.value = PendingOmemoTrustAction.TextOrLocation(
                        targetJid = room.jid,
                        failedMessageId = outcome.failedMessageId,
                        devices = outcome.devices,
                        reason = outcome.reason,
                        text = locationText,
                        myNickname = myNick,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (!room.isGroupChat && isOmemoEnabledFor(room.jid, acct)) {
                        autoJoinToastStatus.value = "Lokasi tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun initiateCall(callType: String) {
        val room = activeRoom.value ?: return
        val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        val myNick = room.myNickname.ifBlank { accModel.nickname }
        val targetNick = whisperTargetOccupant.value?.nickname

        viewModelScope.launch {
            val result = repository.initiateCall(room.jid, callType, myNick, targetNick, accountJid = acct.ifBlank { null })
            result.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: activeStrings().vmCallStartFailedDefault
            }
        }
    }

    fun initiate1on1Call(targetJid: String, nickname: String, callType: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(targetJid, accountJid)
        viewModelScope.launch {
            val result = repository.initiate1on1Call(targetJid, nickname, callType, accountJid = acct.ifBlank { null })
            result.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: activeStrings().vmCallStartFailedDefault
            }
        }
    }

    fun sendFileToContact(
        targetJid: String,
        uri: android.net.Uri,
        fileName: String? = null,
        fileSize: Long = 0L,
        mimeType: String? = null,
        description: String = "",
        accountJid: String? = null
    ) {
        val acct = resolveSelectedAccount(targetJid, accountJid)
        val acctArg = acct.ifBlank { null }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        viewModelScope.launch {
            val outcome = repository.sendFileToContact(targetJid, uri, fileName, fileSize, mimeType, description, accountJid = acctArg)
            when (outcome) {
                is SendMessageOutcome.OmemoUnsupported -> {
                    val myNick = accModel.nickname.ifBlank { accModel.username.ifBlank { "User" } }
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
                        fromRosterContact = true,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.OmemoUndecidedDevices -> {
                    val myNick = accModel.nickname.ifBlank { accModel.username.ifBlank { "User" } }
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
                        fromRosterContact = true,
                        accountJid = acct
                    )
                }
                is SendMessageOutcome.Failed -> {
                    if (isOmemoEnabledFor(targetJid, acct)) {
                        autoJoinToastStatus.value = "Berkas tidak dikirim (OMEMO): ${outcome.reason}"
                    }
                }
                SendMessageOutcome.Sent -> Unit
            }
        }
    }

    fun querySoftwareVersion(targetJid: String, onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit) {
        querySoftwareVersion(targetJid, false, null, onResult)
    }

    fun querySoftwareVersion(
        targetJid: String,
        forceRefresh: Boolean,
        onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit
    ) {
        querySoftwareVersion(targetJid, forceRefresh, null, onResult)
    }

    fun querySoftwareVersion(
        targetJid: String,
        forceRefresh: Boolean,
        accountJid: String?,
        onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit
    ) {
        val acct = resolveSelectedAccount(targetJid.substringBefore("/"), accountJid)
        viewModelScope.launch {
            val result = repository.querySoftwareVersion(targetJid, forceRefresh, acct.ifBlank { null })
            onResult(result)
        }
    }

    fun acceptCall() {
        repository.smackCallManager.acceptCall()
    }

    fun acceptIncomingCallFromNotification(callId: String? = null, accountJid: String? = null) {
        if (repository.acceptCallById(callId, accountJid)) return
        viewModelScope.launch {
            kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                repository.currentCall.first { _ ->
                    repository.acceptCallById(callId, accountJid)
                }
            }
            repository.acceptCallById(callId, accountJid)
        }
    }

    fun rejectCall() {
        repository.smackCallManager.rejectCall()
    }

    fun endCall() {
        repository.smackCallManager.endCall()
    }

    fun startDirectChat(targetJid: String, displayName: String = "", accountJid: String? = null) {
        val cleanJid = targetJid.trim().substringBefore("/")
        if (cleanJid.isBlank()) return
        val acct = resolveSelectedAccount(cleanJid, accountJid)
        val contactName = (rosterContacts.value.find {
            it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true) &&
                (acct.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
        } ?: if (acct.isBlank()) {
            rosterContacts.value.find {
                it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true)
            }
        } else {
            null
        })?.displayName?.takeIf { it.isNotBlank() }
        val name = displayName.trim().ifBlank { contactName ?: cleanJid.substringBefore("@") }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        val myNick = accModel.nickname.ifBlank { accModel.username.ifBlank { "User" } }
        setSelectedRoomJid(cleanJid, acct)
        val acctArg = acct.ifBlank { null }
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDirectChatRoom(
                contactJid = cleanJid,
                displayName = name,
                myNickname = myNick,
                accountJid = acctArg
            )
            repository.markRoomAsRead(cleanJid, acctArg)
            try {
                repository.sendDisplayedMarker(cleanJid, acctArg)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "Displayed marker failed on startDirectChat for $cleanJid: ${e.message}")
            }
            try {
                repository.syncMamHistory(cleanJid, accountJid = acctArg)
            } catch (e: Exception) {
                Log.w("XmppViewModel", "MAM sync failed on startDirectChat for $cleanJid: ${e.message}")
            }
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
        autoJoin: Boolean? = null,
        selectOnSuccess: Boolean = true,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val trimmedJid = roomJid.trim()
            if (trimmedJid.isBlank()) {
                onResult?.invoke(Result.failure(IllegalArgumentException("JID room kosong.")))
                return@launch
            }

            val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
            val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
            val acctArg = acct.ifBlank { null }

            isJoinLoading.value = true
            joinStatus.value = "Menghubungkan ke $trimmedJid..."

            val validJid = when {
                trimmedJid.contains("@") -> {
                    val parts = trimmedJid.split("@")
                    val domain = parts.getOrNull(1) ?: ""
                    val looksLikeMuc = domain.contains("conference", true) ||
                                      domain.contains("muc.", true) ||
                                      domain.contains("chat.", true) ||
                                      domain.contains("rooms.", true)

                    if (!looksLikeMuc) {
                        Log.d("XmppViewModel", "JID $trimmedJid might not be a MUC service. Warning user.")
                    }
                    trimmedJid
                }
                else -> {
                    val accountDomain = accModel.domain.trim()
                    val fallbackMucDomain = if (accountDomain.isNotBlank()) "conference.$accountDomain" else "conference.conversations.im"
                    "$trimmedJid@$fallbackMucDomain"
                }
            }

            val validNick = if (nickname.isNotBlank()) nickname.trim() else accModel.nickname
            val cleanPassword = password.trim()
            val result = repository.joinRoom(
                roomJid = validJid,
                name = roomName.trim(),
                nickname = validNick,
                topic = topic.trim(),
                password = cleanPassword,
                accountJid = acctArg,
                saveToBookmarks = saveToBookmarks,
                autoJoin = autoJoin
            )

            result.fold(
                onSuccess = {
                    if (saveToBookmarks) {
                        val saveRes = repository.saveRoom(
                            roomJid = validJid,
                            roomName = roomName.trim(),
                            nickname = validNick,
                            topic = topic.trim(),
                            password = cleanPassword.ifBlank { null },
                            accountJid = acctArg,
                            isAutoJoin = autoJoin,
                            assumeGroupChat = true
                        )
                        if (saveRes.isFailure) {
                            autoJoinToastStatus.value = saveRes.exceptionOrNull()?.localizedMessage
                                ?: saveRes.exceptionOrNull()?.message
                                ?: "Gagal menyimpan bookmark ke server."
                        }
                    }
                    if (selectOnSuccess) {
                        val matched = allRooms.value.find {
                            it.jid.equals(validJid, ignoreCase = true) &&
                                (acct.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
                        } ?: allRooms.value.find { it.jid.equals(validJid, ignoreCase = true) }
                        setSelectedRoomJid(matched?.jid ?: validJid, acct)
                        repository.markRoomAsRead(validJid, acctArg)
                    }
                    isJoinCreateDialogOpen.value = false
                    joinStatus.value = null
                    isJoinLoading.value = false
                    onResult?.invoke(Result.success(Unit))
                },
                onFailure = { err ->
                    var msg = err.message ?: "Terjadi kesalahan tidak diketahui"
                    if (msg.contains("tidak menyediakan layanan MUC")) {
                        msg += "\n\nTip: Jika ini adalah JID teman Anda, gunakan fitur 'Mulai Obrolan Langsung' dari tab Kontak."
                    }
                    joinStatus.value = "Gagal bergabung: $msg"
                    Log.e("XmppViewModel", "Join failed for $validJid", err)

                    if (!isJoinCreateDialogOpen.value) {
                        android.widget.Toast.makeText(getApplication(), "Gagal bergabung: $msg", android.widget.Toast.LENGTH_LONG).show()
                    }
                    isJoinLoading.value = false
                    onResult?.invoke(Result.failure(err))
                }
            )
        }
    }

    fun joinRoom(roomJid: String, nickname: String, password: String? = null, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        val room = allRooms.value.find {
            it.jid.equals(roomJid, ignoreCase = true) &&
                (acct.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
        } ?: allRooms.value.find { it.jid.equals(roomJid, ignoreCase = true) }
        val roomName = room?.name ?: roomJid.substringBefore("@")
        val save = room == null
        joinOrCreateRoom(
            roomJid = roomJid,
            roomName = roomName,
            nickname = nickname,
            topic = room?.topic.orEmpty(),
            password = password?.trim()?.takeIf { it.isNotEmpty() } ?: room?.password.orEmpty(),
            saveToBookmarks = save,
            accountJid = acct.ifBlank { null }
        )
    }

    fun toggleSaveRoom(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.toggleSaveRoom(roomJid, acct.ifBlank { null })
        }
    }

    fun saveRoom(
        roomJid: String,
        roomName: String,
        nickname: String,
        topic: String = "",
        password: String? = null,
        accountJid: String? = null,
        isAutoJoin: Boolean? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        viewModelScope.launch {
            val cleanInput = roomJid.trim()
            if (cleanInput.contains("/") || cleanInput.contains(" ")) {
                val err = Result.failure<Unit>(IllegalArgumentException("Format JID room tidak valid."))
                if (onResult == null) roomConfigStatus.value = err.exceptionOrNull()?.message
                onResult?.invoke(err)
                return@launch
            }
            val validJid = if (cleanInput.contains("@")) {
                cleanInput
            } else {
                val accountDomain = accModel.domain.trim()
                if (accountDomain.isBlank()) {
                    val err = Result.failure<Unit>(IllegalArgumentException("Masukkan JID room lengkap (contoh: room@conference.server.com)."))
                    if (onResult == null) roomConfigStatus.value = err.exceptionOrNull()?.message
                    onResult?.invoke(err)
                    return@launch
                }
                "$cleanInput@conference.$accountDomain"
            }
            val validNick = if (nickname.isNotBlank()) nickname.trim() else accModel.nickname
            val res = repository.saveRoom(
                roomJid = validJid,
                roomName = roomName.trim(),
                nickname = validNick,
                topic = topic.trim(),
                password = password?.trim()?.takeIf { it.isNotEmpty() },
                accountJid = acct.ifBlank { null },
                isAutoJoin = isAutoJoin,
                assumeGroupChat = true
            )
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message ?: "Gagal menyimpan bookmark"
                Log.e("XmppViewModel", "Gagal menyimpan bookmark $validJid: $msg")
                if (onResult == null) {
                    roomConfigStatus.value = msg
                }
            }
            onResult?.invoke(res)
        }
    }

    fun removeSavedRoom(
        roomJid: String,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val res = repository.removeSavedRoom(roomJid, acct.ifBlank { null })
            if (res.isFailure && onResult == null) {
                roomConfigStatus.value = res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message
            }
            onResult?.invoke(res)
        }
    }

    fun leaveRoom(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        val currentRooms = allRooms.value
        val isTargetRoom: (XmppRoom) -> Boolean = {
            it.jid.equals(roomJid, ignoreCase = true) &&
                (acct.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
        }
        // Switch only to another joined GROUP room (never a 1-on-1 DM), or back to room list (null)
        val joinedOtherGroupRooms = currentRooms.filter { !isTargetRoom(it) && it.isGroupChat && it.isJoined }
        val nextRoom = joinedOtherGroupRooms.firstOrNull {
            acct.isNotBlank() && it.accountJid.equals(acct, ignoreCase = true)
        } ?: joinedOtherGroupRooms.firstOrNull()

        // Move to the next room window or back to list immediately
        val matchesSelected = _selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true &&
            (_selectedRoomAccountJid.value.isNullOrBlank() || acct.isBlank() || _selectedRoomAccountJid.value.equals(acct, ignoreCase = true))
        if (matchesSelected) {
            setSelectedRoomJid(nextRoom?.jid, nextRoom?.accountJid)
        }

        viewModelScope.launch {
            val room = currentRooms.find {
                it.jid.equals(roomJid, ignoreCase = true) &&
                    (acct.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
            } ?: currentRooms.find { it.jid.equals(roomJid, ignoreCase = true) }
            val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
            val nick = room?.myNickname?.ifBlank { accModel.nickname } ?: accModel.nickname
            repository.leaveRoom(roomJid, nick, accountJid = acct.ifBlank { null })
        }
    }

    fun deleteRoom(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.deleteRoom(roomJid, accountJid = acct.ifBlank { null })
            val matchesSelected = _selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true &&
                (_selectedRoomAccountJid.value.isNullOrBlank() || acct.isBlank() || _selectedRoomAccountJid.value.equals(acct, ignoreCase = true))
            if (matchesSelected) {
                val isTargetRoom: (XmppRoom) -> Boolean = {
                    it.jid.equals(roomJid, ignoreCase = true) &&
                        (acct.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(acct, ignoreCase = true))
                }
                val remainingGroups = allRooms.value.filter { !isTargetRoom(it) && it.isGroupChat }
                val next = remainingGroups.firstOrNull { it.isJoined }
                setSelectedRoomJid(next?.jid, next?.accountJid)
            }
        }
    }

    fun updateTopic(newTopic: String, roomJid: String? = null, accountJid: String? = null) {
        val explicitJid = roomJid?.trim()?.takeIf { it.isNotBlank() }
        val room = if (explicitJid != null) {
            val reqAcct = normalizeAccountKey(accountJid)
            targetManagementRoom.value?.takeIf {
                it.jid.equals(explicitJid, ignoreCase = true) &&
                    (reqAcct.isBlank() || it.accountJid.equals(reqAcct, ignoreCase = true))
            } ?: allRooms.value.find {
                it.jid.equals(explicitJid, ignoreCase = true) &&
                    (reqAcct.isBlank() || it.accountJid.equals(reqAcct, ignoreCase = true))
            }
        } else {
            targetManagementRoom.value ?: activeRoom.value
        } ?: return
        val acct = accountJid?.trim()?.takeIf { it.isNotBlank() }
            ?: room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
        val accModel = savedAccounts.value.find { it.jid.equals(acct, ignoreCase = true) } ?: currentAccount.value
        viewModelScope.launch {
            val myNick = room.myNickname.ifBlank { accModel.nickname }
            repository.updateRoomTopic(room.jid, newTopic, myNick, accountJid = acct.ifBlank { null })
            roomServerConfig.value = roomServerConfig.value?.copy(subject = newTopic)
            isTopicModalOpen.value = false
        }
    }

    fun loadDirectory(
        query: String = "",
        serviceJid: String? = null,
        accountJid: String? = null,
        page: Int = 1,
        forceRefresh: Boolean = false
    ) {
        val safePage = page.coerceAtLeast(1)
        val cleanQuery = query.trim()
        _directoryQuery.value = cleanQuery
        if (safePage == 1) {
            _directoryCurrentPage.value = 1
        }
        directoryLoadJob?.cancel()
        lateinit var launchedJob: Job
        launchedJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            _isDirectoryLoading.value = true
            _directoryError.value = null
            try {
                val cachedPageUrl = if (safePage > 1 && !forceRefresh) {
                    directoryNextPageUrlCache[cleanQuery to safePage]
                } else {
                    if (safePage == 1 || forceRefresh) {
                        directoryNextPageUrlCache.keys.removeAll { it.first == cleanQuery }
                    }
                    null
                }
                val paged = repository.discoverRoomsPaged(
                    query = cleanQuery,
                    page = safePage,
                    pageUrl = cachedPageUrl,
                    serviceJid = serviceJid,
                    accountJid = accountJid,
                    forceRefresh = forceRefresh
                )
                val currentJids = _directoryRooms.value.map { it.jid.lowercase() }.toSet()
                val newJids = paged.rooms.map { it.jid.lowercase() }.toSet()
                val isDuplicatePage = safePage > 1 && newJids.isNotEmpty() && newJids == currentJids
                if (safePage > 1 && (paged.rooms.isEmpty() || isDuplicatePage)) {
                    _directoryHasNextPage.value = false
                } else {
                    _directoryRooms.value = paged.rooms.map { it.toPublicDirectoryRoom() }
                    _directoryCurrentPage.value = paged.currentPage
                    _directoryHasNextPage.value = paged.hasNextPage
                    val nextUrl = paged.nextPageUrl
                    if (!nextUrl.isNullOrBlank()) {
                        directoryNextPageUrlCache[cleanQuery to (paged.currentPage + 1)] = nextUrl
                    }
                }
                _directoryError.value = paged.errorMessage
                _hasLoadedDirectoryOnce.value = true
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Superseded by a newer directory request
            } catch (e: Exception) {
                Log.w("XmppViewModel", "loadDirectory failed: ${e.message}")
                _directoryError.value = e.localizedMessage ?: "Gagal memuat direktori room."
            } finally {
                if (directoryLoadJob === launchedJob) {
                    _isDirectoryLoading.value = false
                }
            }
        }
        directoryLoadJob = launchedJob
        launchedJob.start()
    }

    /**
     * Triggers XEP-0030 Service Discovery on the server or specific MUC service.
     */
    fun discoverRooms(serviceJid: String? = null, accountJid: String? = null) {
        loadDirectory(serviceJid = serviceJid, accountJid = accountJid)
    }

    /**
     * Directly browses MUC rooms from the server via XEP-0030 disco#items & disco#info.
     */
    fun discoverServerRooms(serviceJid: String? = null, accountJid: String? = null) {
        viewModelScope.launch {
            try {
                repository.discoverServerRooms(serviceJid, accountJid)
            } catch (_: Exception) {}
        }
    }

    /**
     * Performs manual XMPP Service Discovery (disco#info + disco#items) on an arbitrary domain or service JID
     * (e.g. jabber.ru, conference.jabber.ru).
     */
    fun discoServer(targetJid: String, node: String? = null, accountJid: String? = null) {
        val acctKey = normalizeAccountKey(accountJid ?: discoverAccountJid.value.ifBlank { currentAccount.value.jid })
        discoServerJobs[acctKey]?.cancel()
        val job = viewModelScope.launch {
            try {
                repository.discoServer(targetJid, node, accountJid)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {}
        }
        discoServerJobs[acctKey] = job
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
                            statusMessage = ""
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
                            statusMessage = ""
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

    private fun processAvatarUri(app: Application, uri: android.net.Uri): ByteArray? {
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
        if (rawBytes == null || rawBytes.isEmpty()) return null
        val rawBitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null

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
        return bytes
    }

    fun updateAvatar(uri: android.net.Uri, accountJid: String? = null) {
        viewModelScope.launch {
            isAvatarUpdating.value = true
            avatarUpdateStatus.value = "Memproses foto profil..."
            val statusMsg = withContext(Dispatchers.IO) {
                try {
                    val bytes = processAvatarUri(getApplication<Application>(), uri)
                        ?: return@withContext "Gagal membaca gambar dari galeri."

                    Log.i("XmppViewModel", "Compressed avatar size: ${bytes.size} bytes for PEP/vCard")

                    val result = repository.publishProfileAvatar(bytes, accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() })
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

    suspend fun loadOwnVCardProfile(accountJid: String): Result<com.ndregil.inchat.data.model.XmppVCardProfile> =
        withContext(Dispatchers.IO) {
            repository.loadOwnVCardProfile(accountJid)
        }

    suspend fun saveOwnVCardProfile(
        accountJid: String,
        profile: com.ndregil.inchat.data.model.XmppVCardProfile,
        newAvatarUri: android.net.Uri? = null,
        removeAvatar: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val avatarBytes = if (newAvatarUri != null) {
                processAvatarUri(getApplication<Application>(), newAvatarUri)
                    ?: return@withContext Result.failure(IllegalStateException("Failed to read selected image"))
            } else {
                null
            }
            repository.saveOwnVCardProfile(
                accountJid = accountJid,
                profile = profile,
                newAvatarBytes = avatarBytes,
                removeAvatar = removeAvatar
            )
        } catch (e: Exception) {
            Log.e("XmppViewModel", "Failed saving vCard profile for $accountJid", e)
            Result.failure(e)
        }
    }

    fun updateRoomAvatar(roomJid: String, roomName: String, uri: android.net.Uri, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            isAvatarUpdating.value = true
            avatarUpdateStatus.value = "Memproses foto avatar room $roomName..."
            val statusMsg = withContext(Dispatchers.IO) {
                try {
                    val bytes = processAvatarUri(getApplication<Application>(), uri)
                        ?: return@withContext "Gagal membaca gambar dari galeri."

                    val result = repository.updateRoomAvatar(roomJid, bytes, accountJid = acct.ifBlank { null })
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
        ensureForegroundServiceIfRunningAllowed()
        repository.connect(account, password)
        val rawCandidateJid = account.jid.ifBlank {
            if (account.username.isNotBlank() && account.domain.isNotBlank()) {
                "${account.username.trim()}@${account.domain.trim()}"
            } else {
                ""
            }
        }
        val normJid = normalizeAccountKey(
            com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeJid(rawCandidateJid)
        )
        val acctStatus = if (normJid.isNotBlank()) accountConnectionStatuses.value[normJid] else null
        val isAuthenticated = if (normJid.isNotBlank()) {
            acctStatus == ConnectionStatus.CONNECTED ||
                repository.getSession(normJid)?.smackConnectionManager?.isAuthenticated() == true
        } else {
            connectionStatus.value == ConnectionStatus.CONNECTED ||
                repository.smackConnectionManager.isAuthenticated()
        }
        if (isAuthenticated) {
            _navigateToContactsToken.value = System.nanoTime()
        } else {
            val targetErr = if (normJid.isNotBlank()) {
                repository.accountConnectionErrors.value[normJid]
            } else {
                repository.connectionError.value
            }
            if (!targetErr.isNullOrBlank()) {
                autoJoinToastStatus.value = "Gagal terhubung ($normJid): $targetErr"
            }
        }
    }

    fun connectAccount(account: XmppAccount, password: String = "") {
        viewModelScope.launch {
            connectAndRedirectIfAuthenticated(account, password)
        }
    }

    fun addAndConnectAccount(jid: String, password: String, host: String, port: Int, useTls: Boolean) {
        viewModelScope.launch {
            val cleanJid = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeJid(jid.trim())
            val username = cleanJid.substringBefore("@", "").trim()
            val cleanDomain = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeDomain(
                cleanJid.substringAfter("@", "")
            )
            val cleanHost = com.ndregil.inchat.data.network.XmppConnectionManager.sanitizeHost(host.trim(), cleanDomain)
            val account = XmppAccount(
                jid = if (username.isNotBlank() && cleanDomain.isNotBlank()) "$username@$cleanDomain" else cleanJid,
                username = username,
                domain = cleanDomain,
                host = cleanHost,
                port = port,
                useTls = useTls
            )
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

    fun disconnectAccount(accountJid: String? = null) {
        val target = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        viewModelScope.launch {
            if (target.isNotBlank()) {
                if (_selectedRoomAccountJid.value?.equals(target, ignoreCase = true) == true) {
                    clearSelectedRoom()
                }
                repository.disconnectAccount(target, disableAutoReconnect = true)
            } else {
                repository.disconnect()
            }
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
            repository.signOut()
            stopForegroundServiceIfNoEnabledAccounts()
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

    private fun buildWhisperSessionKey(accountJid: String, roomJid: String, nickname: String): String {
        return "${normalizeAccountKey(accountJid)}|${roomJid.trim().lowercase()}|${nickname.trim().lowercase()}"
    }

    private fun resolveWhisperRoomDisplayName(roomJid: String, accountJid: String): String {
        val cleanRoom = roomJid.trim()
        val normAcct = normalizeAccountKey(accountJid)
        val matched = allRooms.value.firstOrNull { room ->
            room.jid.equals(cleanRoom, ignoreCase = true) &&
                (normAcct.isBlank() || room.accountJid.isBlank() || room.accountJid.equals(normAcct, ignoreCase = true))
        } ?: activeRoom.value?.takeIf {
            it.jid.equals(cleanRoom, ignoreCase = true) &&
                (normAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(normAcct, ignoreCase = true))
        }
        return matched?.name?.takeIf { it.isNotBlank() } ?: cleanRoom.substringBefore("@")
    }

    private fun syncLegacyWhisperFlows() {
        val sessions = _whisperFloatingSessions.value
        val activeKey = _activeWhisperSessionKey.value
        val focused = sessions.firstOrNull { it.sessionKey == activeKey } ?: sessions.lastOrNull()
        whisperTargetOccupant.value = focused?.occupant
        whisperSessionContext.value = focused?.let { WhisperSessionContext(it.roomJid, it.accountJid) }
    }

    private fun upsertIncomingWhisperSource(
        occupant: RoomOccupant,
        roomJid: String,
        accountJid: String,
        activityTimestampMs: Long = System.currentTimeMillis()
    ) {
        val cleanRoom = roomJid.trim()
        if (cleanRoom.isBlank() || occupant.nickname.isBlank()) return
        val resolvedAcct = normalizeAccountKey(accountJid)
        val key = buildWhisperSessionKey(resolvedAcct, cleanRoom, occupant.nickname)
        val roomName = resolveWhisperRoomDisplayName(cleanRoom, resolvedAcct)
        val current = _whisperFloatingSessions.value
        val existingIdx = current.indexOfFirst { it.sessionKey == key }
        if (existingIdx >= 0) {
            _whisperFloatingSessions.value = current.mapIndexed { idx, s ->
                if (idx == existingIdx) {
                    val bestOccupant = if (s.occupant.jid.isNotBlank() && occupant.jid.isBlank()) s.occupant else occupant
                    s.copy(
                        occupant = bestOccupant,
                        roomName = roomName.ifBlank { s.roomName },
                        lastActivityMs = maxOf(s.lastActivityMs, activityTimestampMs)
                    )
                } else s
            }
        } else {
            _whisperFloatingSessions.value = current + WhisperFloatingSession(
                sessionKey = key,
                roomJid = cleanRoom,
                accountJid = resolvedAcct,
                occupant = occupant,
                roomName = roomName,
                lastActivityMs = activityTimestampMs,
                baselineUnreadSinceMs = activityTimestampMs
            )
        }
        if (_activeWhisperSessionKey.value == null || current.none { it.sessionKey == _activeWhisperSessionKey.value }) {
            _activeWhisperSessionKey.value = key
        }
        syncLegacyWhisperFlows()
    }

    fun expandWhisperSession(sessionKey: String? = null) {
        val sessions = _whisperFloatingSessions.value
        if (sessions.isEmpty()) return
        val targetKey = when {
            sessionKey != null && sessions.any { it.sessionKey == sessionKey } -> sessionKey
            _activeWhisperSessionKey.value != null && sessions.any { it.sessionKey == _activeWhisperSessionKey.value } ->
                _activeWhisperSessionKey.value
            else -> sessions.lastOrNull()?.sessionKey
        }
        _activeWhisperSessionKey.value = targetKey
        _isWhisperBubbleExpanded.value = true
        syncLegacyWhisperFlows()
    }

    fun selectWhisperSession(sessionKey: String) {
        if (_whisperFloatingSessions.value.any { it.sessionKey == sessionKey }) {
            _activeWhisperSessionKey.value = sessionKey
            syncLegacyWhisperFlows()
        }
    }

    fun minimizeWhisperSessions() {
        _isWhisperBubbleExpanded.value = false
    }

    fun closeWhisperSession(sessionKey: String) {
        val remaining = _whisperFloatingSessions.value.filterNot { it.sessionKey == sessionKey }
        _whisperFloatingSessions.value = remaining
        if (remaining.isEmpty()) {
            _activeWhisperSessionKey.value = null
            _isWhisperBubbleExpanded.value = false
        } else if (_activeWhisperSessionKey.value == sessionKey || remaining.none { it.sessionKey == _activeWhisperSessionKey.value }) {
            _activeWhisperSessionKey.value = remaining.lastOrNull()?.sessionKey
        }
        syncLegacyWhisperFlows()
    }

    fun closeAllWhisperSessions() {
        _whisperFloatingSessions.value = emptyList()
        _activeWhisperSessionKey.value = null
        _isWhisperBubbleExpanded.value = false
        syncLegacyWhisperFlows()
    }

    fun switchPartnerInWhisperSession(sessionKey: String, newOccupant: RoomOccupant) {
        val current = _whisperFloatingSessions.value
        val existing = current.firstOrNull { it.sessionKey == sessionKey } ?: return
        val newKey = buildWhisperSessionKey(existing.accountJid, existing.roomJid, newOccupant.nickname)
        if (newKey == sessionKey) {
            _whisperFloatingSessions.value = current.map {
                if (it.sessionKey == sessionKey) it.copy(occupant = newOccupant) else it
            }
        } else if (current.any { it.sessionKey == newKey }) {
            _whisperFloatingSessions.value = current.map {
                if (it.sessionKey == newKey) it.copy(occupant = newOccupant) else it
            }
            if (_activeWhisperSessionKey.value == sessionKey) {
                _activeWhisperSessionKey.value = newKey
            }
        } else {
            _whisperFloatingSessions.value = current.map {
                if (it.sessionKey == sessionKey) it.copy(sessionKey = newKey, occupant = newOccupant) else it
            }
            if (_activeWhisperSessionKey.value == sessionKey) {
                _activeWhisperSessionKey.value = newKey
            }
        }
        syncLegacyWhisperFlows()
    }

    fun enrichWhisperOccupant(sessionKey: String, matchedOccupant: RoomOccupant) {
        val current = _whisperFloatingSessions.value
        if (current.none { it.sessionKey == sessionKey }) return
        _whisperFloatingSessions.value = current.map {
            if (it.sessionKey == sessionKey) it.copy(occupant = matchedOccupant) else it
        }
        syncLegacyWhisperFlows()
    }

    fun setWhisperTarget(
        occupant: RoomOccupant?,
        roomJid: String? = null,
        accountJid: String? = null,
        expand: Boolean = true
    ) {
        if (occupant == null) {
            closeAllWhisperSessions()
        } else {
            val existingCtx = whisperSessionContext.value
            val resolvedRoomJid = roomJid?.trim()?.takeIf { it.isNotBlank() }
                ?: existingCtx?.roomJid?.takeIf { it.isNotBlank() }
                ?: activeRoom.value?.jid.orEmpty()
            val resolvedAcct = normalizeAccountKey(
                accountJid?.takeIf { it.isNotBlank() }
                    ?: (if (existingCtx != null && existingCtx.roomJid.equals(resolvedRoomJid, ignoreCase = true)) existingCtx.accountJid else null)
                    ?: activeRoom.value?.takeIf { it.jid.equals(resolvedRoomJid, ignoreCase = true) }?.accountJid
                    ?: resolveSelectedAccount(resolvedRoomJid)
            )
            val resolvedRoomName = resolveWhisperRoomDisplayName(resolvedRoomJid, resolvedAcct)
            val key = buildWhisperSessionKey(resolvedAcct, resolvedRoomJid, occupant.nickname)
            val nowMs = System.currentTimeMillis()
            val current = _whisperFloatingSessions.value
            val existingIdx = current.indexOfFirst { it.sessionKey == key }
            if (existingIdx >= 0) {
                _whisperFloatingSessions.value = current.mapIndexed { idx, s ->
                    if (idx == existingIdx) {
                        s.copy(
                            occupant = occupant,
                            roomName = resolvedRoomName.ifBlank { s.roomName },
                            lastActivityMs = nowMs
                        )
                    } else s
                }
            } else {
                _whisperFloatingSessions.value = current + WhisperFloatingSession(
                    sessionKey = key,
                    roomJid = resolvedRoomJid,
                    accountJid = resolvedAcct,
                    occupant = occupant,
                    roomName = resolvedRoomName,
                    lastActivityMs = nowMs
                )
            }
            _activeWhisperSessionKey.value = key
            if (expand) {
                _isWhisperBubbleExpanded.value = true
            }
            syncLegacyWhisperFlows()
        }
        isRosterSheetOpen.value = false
    }

    fun setWhisperTargetByNickname(roomJid: String, nickname: String, accountJid: String? = null) {
        val cleanJid = roomJid.trim()
        val cleanNick = nickname.trim()
        val acct = resolveSelectedAccount(cleanJid, accountJid)
        val norm = cleanJid.lowercase()
        val composite = if (acct.isNotBlank()) "$acct|$norm" else ""
        val occupants = (if (composite.isNotBlank()) allRoomOccupants.value[composite] else null)
            ?: allRoomOccupants.value[cleanJid]
            ?: allRoomOccupants.value[norm]
            ?: emptyList()
        val occupant = occupants.find { it.nickname.equals(cleanNick, ignoreCase = true) }
            ?: RoomOccupant(nickname = cleanNick, jid = "$cleanJid/$cleanNick")
        setWhisperTarget(occupant, roomJid = cleanJid, accountJid = acct)
    }

    private val _whisperNotificationToken = MutableStateFlow<WhisperNotificationToken?>(null)
    val whisperNotificationToken: StateFlow<WhisperNotificationToken?> = _whisperNotificationToken.asStateFlow()

    fun openWhisperFromNotification(roomJid: String, senderNickname: String, accountJid: String? = null) {
        val cleanJid = roomJid.trim()
        val cleanNick = senderNickname.trim()
        val acct = resolveSelectedAccount(cleanJid, accountJid)
        selectRoom(cleanJid, acct.ifBlank { null })

        val norm = cleanJid.lowercase()
        val composite = if (acct.isNotBlank()) "$acct|$norm" else ""
        val occupants = (if (composite.isNotBlank()) allRoomOccupants.value[composite] else null)
            ?: allRoomOccupants.value[cleanJid]
            ?: allRoomOccupants.value[norm]
            ?: emptyList()
        val occupant = occupants.find { it.nickname.equals(cleanNick, ignoreCase = true) }
            ?: RoomOccupant(nickname = cleanNick, jid = "$cleanJid/$cleanNick")
        setWhisperTarget(occupant, roomJid = cleanJid, accountJid = acct, expand = true)

        _whisperNotificationToken.value = WhisperNotificationToken(
            token = System.nanoTime(),
            roomJid = cleanJid,
            senderNickname = cleanNick,
            accountJid = acct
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
        accountJid: String? = null,
        onMessage: (XmppMessage) -> Unit
    ): com.ndregil.inchat.data.network.MucMessageListener? {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        return repository.hookMucMessageListener(roomJid, acct.ifBlank { null }, onMessage)
    }

    /**
     * Roster & Presence methods (Smack Roster API)
     */
    val isAddingContact = MutableStateFlow(false)
    val addContactError = MutableStateFlow<String?>(null)
    fun clearAddContactError() {
        addContactError.value = null
    }

    fun refreshRoster(accountJid: String? = null) {
        viewModelScope.launch {
            repository.loadRosterContacts(accountJid)
        }
    }

    fun addRosterContact(
        jid: String,
        name: String,
        group: String? = null,
        accountJid: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        if (isAddingContact.value) return
        val acct = normalizeAccountKey(accountJid ?: currentAccount.value.jid)
        viewModelScope.launch {
            isAddingContact.value = true
            addContactError.value = null
            val result = repository.addRosterContact(jid, name, group, accountJid = acct.ifBlank { null })
            isAddingContact.value = false
            result.onSuccess {
                autoJoinToastStatus.value = "Kontak $jid berhasil ditambahkan."
                onSuccess()
            }.onFailure { err ->
                addContactError.value = err.localizedMessage ?: "Gagal menambahkan kontak."
            }
        }
    }

    fun resendSubscriptionRequest(jid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.resendSubscriptionRequest(jid, acct.ifBlank { null })
            result.onSuccess {
                autoJoinToastStatus.value = "Permintaan pertemanan dikirim ulang ke $jid."
            }.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal mengirim permintaan pertemanan."
            }
        }
    }

    fun removeRosterContact(jid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.removeRosterContact(jid, acct.ifBlank { null })
            result.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal menghapus kontak."
            }
        }
    }

    fun renameRosterContact(jid: String, newName: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.renameRosterContact(jid, newName, acct.ifBlank { null })
            result.onSuccess {
                autoJoinToastStatus.value = "Nama kontak diperbarui."
            }.onFailure { err ->
                autoJoinToastStatus.value = err.localizedMessage ?: "Gagal mengubah nama kontak."
            }
        }
    }

    fun addRosterContactToGroup(jid: String, group: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            repository.addRosterContactToGroup(jid, group, acct.ifBlank { null })
        }
    }

    fun blockContact(
        jid: String,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.blockContact(jid, acct.ifBlank { null })
            if (result.isFailure && onResult == null) {
                val strings = com.ndregil.inchat.ui.i18n.getAppStrings(themePreferences.value.appLanguage)
                val msg = result.exceptionOrNull()?.localizedMessage ?: result.exceptionOrNull()?.message ?: ""
                autoJoinToastStatus.value = if (msg.isNotBlank()) "${strings.contactBlockFailedPrefix} $msg" else strings.contactBlockFailedPrefix
            }
            onResult?.invoke(result)
        }
    }

    fun unblockContact(
        jid: String,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.unblockContact(jid, acct.ifBlank { null })
            if (result.isFailure && onResult == null) {
                val strings = com.ndregil.inchat.ui.i18n.getAppStrings(themePreferences.value.appLanguage)
                val msg = result.exceptionOrNull()?.localizedMessage ?: result.exceptionOrNull()?.message ?: ""
                autoJoinToastStatus.value = if (msg.isNotBlank()) "${strings.contactUnblockFailedPrefix} $msg" else strings.contactUnblockFailedPrefix
            }
            onResult?.invoke(result)
        }
    }

    fun isContactBlocked(jid: String, accountJid: String? = null): Boolean {
        val acct = resolveSelectedAccount(jid, accountJid)
        return repository.isContactBlocked(jid, acct.ifBlank { null })
    }

    fun acceptSubscriptionRequest(
        jid: String,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.acceptSubscriptionRequest(jid, acct.ifBlank { null })
            val strings = com.ndregil.inchat.ui.i18n.getAppStrings(themePreferences.value.appLanguage)
            if (result.isSuccess && onResult == null) {
                autoJoinToastStatus.value = strings.subscriptionAcceptedToast
            } else if (result.isFailure && onResult == null) {
                autoJoinToastStatus.value = result.exceptionOrNull()?.localizedMessage ?: "Gagal menerima permintaan pertemanan."
            }
            onResult?.invoke(result)
        }
    }

    fun rejectSubscriptionRequest(
        jid: String,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(jid, accountJid)
        viewModelScope.launch {
            val result = repository.rejectSubscriptionRequest(jid, acct.ifBlank { null })
            val strings = com.ndregil.inchat.ui.i18n.getAppStrings(themePreferences.value.appLanguage)
            if (result.isSuccess && onResult == null) {
                autoJoinToastStatus.value = strings.subscriptionRejectedToast
            } else if (result.isFailure && onResult == null) {
                autoJoinToastStatus.value = result.exceptionOrNull()?.localizedMessage ?: "Gagal menolak permintaan pertemanan."
            }
            onResult?.invoke(result)
        }
    }

    fun getContactPresence(jid: String, accountJid: String? = null): UserPresence {
        val acct = resolveSelectedAccount(jid, accountJid)
        return repository.getContactPresence(jid, acct.ifBlank { null })
    }

    fun refreshRoomOccupants() {
        activeRoom.value?.let { room ->
            val acct = room.accountJid.ifBlank { resolveSelectedAccount(room.jid) }
            repository.refreshRoomOccupants(room.jid, acct.ifBlank { null })
        } ?: selectedRoomJid.value?.let { jid ->
            val acct = resolveSelectedAccount(jid)
            repository.refreshRoomOccupants(jid, acct.ifBlank { null })
        }
    }

    fun updateMyPresence(presence: UserPresence, statusMessage: String? = null, accountJid: String? = null) {
        viewModelScope.launch {
            val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
            val msg = statusMessage ?: (cleanAcct?.let { accountStatusMessages.value[it] } ?: myStatusMessage.value)
            repository.updateUserPresence(presence, msg, cleanAcct)
        }
    }

    fun setAutoStatusConfig(accountJid: String, config: com.ndregil.inchat.data.model.AutoStatusConfig) {
        repository.setAutoStatusConfig(accountJid, config)
    }

    fun notifyUserActivity() {
        repository.notifyUserActivity()
    }

    /**
     * Room Configuration & Chat History Persistence operations
     */
    fun updateRoomAutoJoin(
        roomJid: String,
        isAutoJoin: Boolean,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val res = repository.updateRoomAutoJoin(roomJid, isAutoJoin, acct.ifBlank { null })
            if (res.isFailure && onResult == null) {
                roomConfigStatus.value = res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message
            }
            onResult?.invoke(res)
        }
    }

    fun updateRoomPassword(roomJid: String, password: String?, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.updateRoomPassword(roomJid, password, acct.ifBlank { null })
        }
    }

    fun updateRoomNickname(
        roomJid: String,
        nickname: String,
        accountJid: String? = null,
        onResult: ((Result<String>) -> Unit)? = null,
        onResultWithStatus: ((Result<XmppRepository.RoomNicknameResult>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val result = repository.updateRoomNicknameWithStatus(roomJid, nickname, acct.ifBlank { null })
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.localizedMessage ?: result.exceptionOrNull()?.message
                Log.e("XmppViewModel", "Gagal mengganti nickname di room $roomJid: $msg")
                if (onResult == null && onResultWithStatus == null) {
                    roomConfigStatus.value = msg?.takeIf { it.isNotBlank() } ?: "Gagal mengganti nickname"
                }
            } else if (onResult == null && onResultWithStatus == null) {
                val strings = com.ndregil.inchat.ui.i18n.getAppStrings(themePreferences.value.appLanguage)
                val appliedLive = result.getOrNull()?.appliedLive == true
                roomConfigStatus.value = if (appliedLive) {
                    strings.nicknameUpdatedSuccess
                } else {
                    strings.nicknameSavedOfflineNotice
                }
            }
            onResult?.invoke(result.map { it.nickname })
            onResultWithStatus?.invoke(result)
        }
    }

    fun updateRoomThemeAndWallpaper(
        roomJid: String,
        bubbleTheme: String,
        wallpaperStyle: String,
        accountJid: String? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.updateRoomThemeAndWallpaper(roomJid, bubbleTheme, wallpaperStyle, acct.ifBlank { null })
            isThemeWallpaperDialogOpen.value = false
        }
    }

    fun updateRoomColor(roomJid: String, colorHex: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.updateRoomColor(roomJid, colorHex, acct.ifBlank { null })
        }
    }

    fun updateBookmarkDetails(
        roomJid: String,
        newName: String,
        newNick: String,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val result = repository.updateBookmarkRoomNameAndNick(roomJid, newName, newNick, acct.ifBlank { null })
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.localizedMessage ?: result.exceptionOrNull()?.message
                Log.e("XmppViewModel", "Gagal memperbarui nickname bookmark $roomJid: $msg")
                if (onResult == null) {
                    roomConfigStatus.value = msg?.takeIf { it.isNotBlank() } ?: "Gagal mengganti nickname"
                }
            }
            onResult?.invoke(result)
        }
    }

    fun updateBookmarkPassword(
        roomJid: String,
        password: String?,
        accountJid: String? = null,
        onResult: ((Result<Unit>) -> Unit)? = null
    ) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            val result = repository.updateBookmarkPassword(roomJid, password, acct.ifBlank { null })
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.localizedMessage ?: result.exceptionOrNull()?.message
                Log.e("XmppViewModel", "Gagal memperbarui password bookmark $roomJid: $msg")
                if (onResult == null) {
                    roomConfigStatus.value = msg?.takeIf { it.isNotBlank() } ?: "Gagal menyimpan password bookmark"
                }
            }
            onResult?.invoke(result)
        }
    }

    fun saveRoomConfig(config: RoomConfigEntity) {
        viewModelScope.launch {
            repository.saveRoomConfig(config)
        }
    }

    fun clearRoomChatHistory(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.clearRoomChatHistory(roomJid, acct.ifBlank { null })
            val matchesSelected = _selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true &&
                (_selectedRoomAccountJid.value.isNullOrBlank() || acct.isBlank() || _selectedRoomAccountJid.value.equals(acct, ignoreCase = true))
            if (matchesSelected) {
                setSelectedRoomJid(null, null)
            }
        }
    }

    fun closeConversation(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        viewModelScope.launch {
            repository.closeConversation(roomJid, acct.ifBlank { null })
            val matchesSelected = _selectedRoomJid.value?.equals(roomJid, ignoreCase = true) == true &&
                (_selectedRoomAccountJid.value.isNullOrBlank() || acct.isBlank() || _selectedRoomAccountJid.value.equals(acct, ignoreCase = true))
            if (matchesSelected) {
                setSelectedRoomJid(null, null)
            }
        }
    }

    fun autoJoinConfiguredRooms() {
        viewModelScope.launch {
            repository.autoJoinConfiguredRooms()
        }
    }

    fun loadRoomAffiliations(roomJid: String, accountJid: String? = null) {
        val acct = resolveSelectedAccount(roomJid, accountJid)
        val acctArg = acct.ifBlank { null }
        val targetKey = roomCompositeKey(acct, roomJid)
        val isSameRoom = loadedAffiliationsRoomKey == targetKey
        clearAffiliationsLists(targetKey)
        loadAffiliationsJob?.cancel()
        loadAffiliationsJob = viewModelScope.launch {
            isLoadingAffiliations.value = true
            try {
                coroutineScope {
                    val ownersDeferred = async { repository.getOwners(roomJid, acctArg) }
                    val adminsDeferred = async { repository.getAdmins(roomJid, acctArg) }
                    val membersDeferred = async { repository.getMembers(roomJid, acctArg) }
                    val outcastsDeferred = async { repository.getOutcasts(roomJid, acctArg) }

                    val ownersResult = ownersDeferred.await()
                    val adminsResult = adminsDeferred.await()
                    val membersResult = membersDeferred.await()
                    val outcastsResult = outcastsDeferred.await()

                    ownersResult.onSuccess { ownersList.value = it }
                        .onFailure { if (!isSameRoom) ownersList.value = emptyList() }
                    adminsResult.onSuccess { adminsList.value = it }
                        .onFailure { if (!isSameRoom) adminsList.value = emptyList() }
                    membersResult.onSuccess { membersList.value = it }
                        .onFailure { if (!isSameRoom) membersList.value = emptyList() }
                    outcastsResult.onSuccess { outcastsList.value = it }
                        .onFailure { if (!isSameRoom) outcastsList.value = emptyList() }
                }
            } finally {
                isLoadingAffiliations.value = false
            }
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

    fun grantOwnership(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.grantOwnership(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Owner berhasil ditambahkan: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun revokeOwnership(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.revokeOwnership(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Owner berhasil dicabut: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun grantVoice(roomJid: String, nickname: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.grantVoice(roomJid, nickname, acctArg)
    }

    fun revokeVoice(roomJid: String, nickname: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.revokeVoice(roomJid, nickname, acctArg)
    }

    fun grantNone(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.grantNone(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Afiliasi berhasil direset: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun unbanUser(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val strings = activeStrings()
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.unbanUser(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "${strings.unbanAffiliationSuccessPrefix} ${jid.trim()}" }
            .onFailure { autoJoinToastStatus.value = "${strings.affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}" }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun grantModerator(roomJid: String, nickname: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.grantModerator(roomJid, nickname, acctArg)
    }

    fun revokeModerator(roomJid: String, nickname: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.revokeModerator(roomJid, nickname, acctArg)
    }

    fun grantMembership(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.grantMembership(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Member berhasil ditambahkan: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun revokeMembership(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.revokeMembership(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Member berhasil dicabut: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun grantAdmin(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.grantAdmin(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Admin berhasil ditambahkan: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun revokeAdmin(roomJid: String, jid: String, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.revokeAdmin(roomJid, jid, acctArg)
            .onSuccess { autoJoinToastStatus.value = "Admin berhasil dicabut: ${jid.trim()}" }
            .onFailure {
                autoJoinToastStatus.value = "${activeStrings().affiliationUpdateFailedPrefix} ${it.message ?: it.javaClass.simpleName}"
            }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun banUser(roomJid: String, jid: String, reason: String?, accountJid: String? = null) = viewModelScope.launch {
        val strings = activeStrings()
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.banUser(roomJid, jid, reason, acctArg)
            .onSuccess { autoJoinToastStatus.value = "${strings.banAffiliationSuccessPrefix} ${jid.trim()}" }
            .onFailure { autoJoinToastStatus.value = "${strings.banAffiliationFailedPrefix} ${it.message ?: it.javaClass.simpleName}" }
        loadRoomAffiliations(roomJid, acctArg)
    }

    fun kickParticipant(roomJid: String, nickname: String, reason: String?, accountJid: String? = null) = viewModelScope.launch {
        val acctArg = resolveSelectedAccount(roomJid, accountJid).ifBlank { null }
        repository.kickParticipant(roomJid, nickname, reason, acctArg)
    }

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
    val storyComposerAccountJid = MutableStateFlow<String?>(null)
    val isPublishingStory = MutableStateFlow(false)
    val storyPublishError = MutableStateFlow<String?>(null)

    fun openTextStoryComposer(accountJid: String? = null) {
        storyComposerAccountJid.value = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        storyComposerState.value = StoryComposerState.TextStory
    }

    fun openMediaStoryComposer(imageUri: android.net.Uri, accountJid: String? = null) {
        storyComposerAccountJid.value = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        storyComposerState.value = StoryComposerState.MediaStory(imageUri)
    }

    fun closeStoryComposer() {
        storyComposerState.value = StoryComposerState.None
        storyComposerAccountJid.value = null
    }

    fun publishStory(
        text: String,
        mediaUri: android.net.Uri? = null,
        backgroundColorHex: String = "#0284C7",
        accountJid: String? = null
    ) {
        viewModelScope.launch {
            isPublishingStory.value = true
            storyPublishError.value = null
            val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
            val result = repository.publishStory(text, mediaUri, backgroundColorHex, cleanAcct)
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
            val acct = story?.accountJid?.ifBlank { null }
            repository.markStoryViewed(storyId, acct)
            if (story != null && !story.isMine) {
                repository.sendStoryViewedNotification(story)
            }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            val acct = stories.value.find { it.id == storyId }?.accountJid?.ifBlank { null }
            repository.deleteStory(storyId, acct)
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
        val myJids: Set<String>,
        val savedAccounts: List<XmppAccount>,
        val contacts: List<com.ndregil.inchat.data.model.RosterContact>,
        val followedJids: Set<String>,
        val interactions: Map<String, com.ndregil.inchat.data.network.FeedEngagement>,
        val avatarRev: Int
    )

    private val feedContextSnapshot = combine(
        combine(currentAccount, savedAccounts) { acc, saved -> acc to saved },
        rosterContacts,
        repository.followedFeedJids,
        repository.feedInteractions,
        avatarRevision
    ) { (account, saved), contacts, followed, interactions, avatarRev ->
        val cleanFocused = account.jid.trim().substringBefore("/").lowercase()
        val allOwnJids = buildSet {
            if (cleanFocused.isNotBlank()) add(cleanFocused)
            saved.forEach { s ->
                val clean = s.jid.trim().substringBefore("/").lowercase()
                if (clean.isNotBlank()) add(clean)
            }
        }
        FeedContextSnapshot(
            myJid = cleanFocused,
            myJids = allOwnJids,
            savedAccounts = saved,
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
            val ownAcc = ctx.savedAccounts.find {
                it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true)
            }
            if (ownAcc != null) {
                return ownAcc.nickname.ifBlank { ownAcc.username.ifBlank { cleanJid.substringBefore("@") } }
            }
            val contact = ctx.contacts.find { it.jid.trim().substringBefore("/").equals(cleanJid, ignoreCase = true) }
            return contact?.displayName?.takeIf { it.isNotBlank() }
                ?: fallback.ifBlank { cleanJid.substringBefore("@") }
        }

        // 1. All real active Stories updates (own + contacts)
        val storyFeedItems = activeStories.map { story ->
            val cleanSender = story.senderJid.trim().substringBefore("/").lowercase()
            val acctKey = story.accountJid.trim().substringBefore("/").lowercase().ifBlank {
                if (ctx.myJids.contains(cleanSender)) cleanSender else ctx.myJid
            }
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
                authorAvatar = story.senderAvatar ?: repository.getAvatarForAccount(acctKey, cleanSender),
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
                    ctx.myJids.contains(cleanAuthor) ||
                        rosterJids.contains(cleanAuthor) ||
                        ctx.followedJids.contains(cleanAuthor)
                    )
            }
            .map { post ->
                val cleanAuthor = post.authorJid.trim().substringBefore("/").lowercase()
                val acctKey = if (ctx.myJids.contains(cleanAuthor)) cleanAuthor else ctx.myJid
                val eng = ctx.interactions[post.id]
                post.copy(
                    authorJid = cleanAuthor,
                    authorName = resolveDisplayName(cleanAuthor, post.authorName),
                    authorAvatar = repository.getAvatarForAccount(acctKey, cleanAuthor)
                        ?: repository.getAvatarForAccount(ctx.myJid, cleanAuthor),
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
        val acct = currentAccount.value.jid
        posts.map { post ->
            val cleanAuthor = post.authorJid.trim().substringBefore("/").lowercase()
            val cachedAvatar = post.authorAvatar
                ?: repository.getAvatarForAccount(cleanAuthor, cleanAuthor)
                ?: repository.getAvatarForAccount(acct, cleanAuthor)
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

    suspend fun verifyGoogleAdminSignIn(rejectedMessage: String): Result<Unit> {
        return repository.verifyGoogleAdminSignIn(rejectedMessage)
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
        alsoShareToOther: Boolean = false,
        accountJid: String? = null
    ) {
        viewModelScope.launch {
            _feedPublishError.value = null
            val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
            if (targetTab == 0) {
                // Posting in Beranda is identical to creating a Story (+ PEP sync)
                isPublishingStory.value = true
                storyPublishError.value = null
                val storyRes = repository.publishStory(text, mediaUri, backgroundColorHex, cleanAcct)
                if (storyRes.isFailure) {
                    val msg = storyRes.exceptionOrNull()?.message ?: "Gagal membagikan story"
                    storyPublishError.value = msg
                    _feedPublishError.value = msg
                }
                isPublishingStory.value = false

                if (alsoShareToOther) {
                    val exploreRes = repository.publishJelajahMucPost(text, mediaUri, cleanAcct)
                    if (exploreRes.isFailure) {
                        _feedPublishError.value = exploreRes.exceptionOrNull()?.message ?: "Gagal menerbitkan postingan ke Jelajah"
                    }
                }
            } else {
                val exploreRes = repository.publishJelajahMucPost(text, mediaUri, cleanAcct)
                if (exploreRes.isFailure) {
                    _feedPublishError.value = exploreRes.exceptionOrNull()?.message ?: "Gagal menerbitkan postingan ke Jelajah"
                }
                if (alsoShareToOther) {
                    isPublishingStory.value = true
                    val storyRes = repository.publishStory(text, mediaUri, backgroundColorHex, cleanAcct)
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

    fun toggleLikePost(post: com.ndregil.inchat.ui.model.FeedPost, accountJid: String? = null) {
        val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        repository.toggleLikeFeedPost(post, cleanAcct)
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
        val acct = currentAccount.value.jid
        return repository.getAvatarForAccount(acct, clean)
            ?: (if (bare != clean.lowercase()) repository.getAvatarForAccount(acct, bare) else null)
    }

    fun addComment(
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
        val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        repository.addFeedComment(
            post = post,
            text = text,
            mediaUri = mediaUri,
            parentCommentId = parentCommentId,
            replyToAuthorName = replyToAuthorName,
            replyTargetJid = replyTargetJid,
            replyTargetMessageId = replyTargetMessageId,
            replyToTargetNick = replyToTargetNick,
            accountJid = cleanAcct
        )
    }

    fun toggleLikeComment(
        post: com.ndregil.inchat.ui.model.FeedPost,
        comment: com.ndregil.inchat.ui.model.FeedComment,
        accountJid: String? = null
    ) {
        val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        repository.toggleLikeFeedComment(post, comment, cleanAcct)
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




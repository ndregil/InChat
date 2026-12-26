package com.ndregil.inchat.data.network

import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import android.util.Log
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.core.OmemoPlaceholderHelper
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.util.MediaUrlUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.XMPPException
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.MessageBuilder
import org.jivesoftware.smack.packet.Stanza
import org.jivesoftware.smack.packet.StanzaError
import org.jivesoftware.smack.provider.ProviderManager
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smackx.carbons.packet.CarbonExtension
import org.jivesoftware.smackx.delay.DelayInformationManager
import org.jivesoftware.smackx.omemo.OmemoConfiguration
import org.jivesoftware.smackx.omemo.OmemoInitializer
import org.jivesoftware.smackx.omemo.OmemoManager
import org.jivesoftware.smackx.omemo.OmemoMessage
import org.jivesoftware.smackx.omemo.OmemoService
import org.jivesoftware.smackx.omemo.element.OmemoElement
import org.jivesoftware.smackx.omemo.exceptions.CannotEstablishOmemoSessionException
import org.jivesoftware.smackx.omemo.exceptions.CorruptedOmemoKeyException
import org.jivesoftware.smackx.omemo.exceptions.CryptoFailedException
import org.jivesoftware.smackx.omemo.exceptions.NoIdentityKeyException
import org.jivesoftware.smackx.omemo.exceptions.NoOmemoSupportException
import org.jivesoftware.smackx.omemo.exceptions.NoRawSessionException
import org.jivesoftware.smackx.omemo.exceptions.StaleDeviceException
import org.jivesoftware.smackx.omemo.exceptions.UndecidedOmemoIdentityException
import org.jivesoftware.smackx.omemo.internal.OmemoDevice
import org.jivesoftware.smackx.omemo.listener.OmemoMessageListener
import org.jivesoftware.smackx.omemo.signal.SignalFileBasedOmemoStore
import org.jivesoftware.smackx.omemo.signal.SignalOmemoService
import org.jivesoftware.smackx.omemo.trust.OmemoFingerprint
import org.jivesoftware.smackx.omemo.trust.OmemoTrustCallback
import org.jivesoftware.smackx.omemo.trust.TrustState
import org.jivesoftware.smackx.receipts.DeliveryReceiptRequest
import org.jivesoftware.smackx.sid.element.StanzaIdElement
import org.jxmpp.jid.EntityBareJid
import org.jxmpp.jid.impl.JidCreate
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class OmemoErrorCode {
    INVALID_CONTACT_JID,
    SESSION_NOT_READY,
    DEVICE_LIST_TIMEOUT,
    DEVICE_LIST_CHECK_FAILED,
    UNSUPPORTED_CONTACT,
    UNDECIDED_IDENTITY,
    ENCRYPT_TIMEOUT,
    ENCRYPT_FAILED,
    MISSING_OMEMO_ELEMENT,
    KEY_TRANSPORT_ONLY,
    INVALID_SENDER,
    EMPTY_DECRYPTED_BODY,
    DECRYPT_FAILED
}

data class OmemoUndecidedDevice(
    val device: OmemoDevice,
    val fingerprint: OmemoFingerprint?
)

class OmemoUnsupportedContactException(
    val errorCode: OmemoErrorCode = OmemoErrorCode.UNSUPPORTED_CONTACT
) : Exception(errorCode.name)

class OmemoUndecidedDevicesException(
    val targetBareJid: String,
    val devices: List<OmemoUndecidedDevice>,
    val errorCode: OmemoErrorCode = OmemoErrorCode.UNDECIDED_IDENTITY,
    val accountJid: String = ""
) : Exception(errorCode.name)

class OmemoEncryptionException(
    val errorCode: OmemoErrorCode,
    val detail: String? = null,
    cause: Throwable? = null
) : Exception(errorCode.name, cause)

sealed class OmemoSupportResult {
    data class Supported(val deviceCount: Int) : OmemoSupportResult()
    data class Unsupported(
        val errorCode: OmemoErrorCode = OmemoErrorCode.UNSUPPORTED_CONTACT
    ) : OmemoSupportResult()
    data class Error(
        val errorCode: OmemoErrorCode,
        val detail: String? = null
    ) : OmemoSupportResult()
}

/**
 * Pengelola enkripsi OMEMO (XEP-0384) multi-akun secara bersamaan.
 *
 * Setiap akun memiliki sesi `OmemoManager`, `OmemoTrustCallback`, cache dukungan kontak,
 * dan preferensi OMEMO yang terisolasi berdasarkan bare `accountJid`.
 */
class OmemoEncryptionManager(context: Context) : OmemoTrustCallback {

    private val appContext: Context = context.applicationContext

    @Volatile
    private var currentAccountJid: String = ""

    private inner class AccountOmemoState(val accountJid: String) {
        @Volatile var omemoManager: OmemoManager? = null
        @Volatile var activeConnection: XMPPConnection? = null

        val trustCallback: OmemoTrustCallback = object : OmemoTrustCallback {
            override fun getTrust(device: OmemoDevice, fingerprint: OmemoFingerprint): TrustState {
                return getTrustForAccount(accountJid, device, fingerprint)
            }

            override fun setTrust(device: OmemoDevice, fingerprint: OmemoFingerprint, state: TrustState) {
                setTrustForAccount(accountJid, device, fingerprint, state)
            }
        }

        val incomingListener: OmemoMessageListener = object : OmemoMessageListener {
            override fun onOmemoMessageReceived(
                stanza: Stanza,
                decryptedMessage: OmemoMessage.Received
            ) {
                handleIncomingOmemoMessage(
                    accountJid = accountJid,
                    stanza = stanza,
                    decrypted = decryptedMessage,
                    isCarbon = false,
                    isOutgoingCarbon = false
                )
            }

            override fun onOmemoCarbonCopyReceived(
                direction: CarbonExtension.Direction,
                carbonCopy: Message,
                wrappingMessage: Message,
                decryptedCarbonCopy: OmemoMessage.Received
            ) {
                val isOutgoingCarbon = direction == CarbonExtension.Direction.sent
                handleIncomingOmemoMessage(
                    accountJid = accountJid,
                    stanza = carbonCopy,
                    decrypted = decryptedCarbonCopy,
                    isCarbon = true,
                    isOutgoingCarbon = isOutgoingCarbon
                )
            }
        }
    }

    private val accountStates = ConcurrentHashMap<String, AccountOmemoState>()

    private fun resolveAccountKey(accountJid: String?): String {
        val candidate = accountJid?.trim()?.substringBefore("/")?.lowercase()
        return if (!candidate.isNullOrBlank()) candidate else currentAccountJid
    }

    private fun getOrCreateState(accountJid: String): AccountOmemoState {
        val key = resolveAccountKey(accountJid)
        return accountStates.getOrPut(key) { AccountOmemoState(key) }
    }

    private fun getOrInitManager(accountJid: String): Pair<OmemoManager?, XMPPConnection?> {
        val acct = resolveAccountKey(accountJid)
        val state = getOrCreateState(acct)
        var mgr = state.omemoManager
        var conn = state.activeConnection
        if (mgr == null && conn != null && conn.isConnected && conn.isAuthenticated) {
            try {
                mgr = OmemoManager.getInstanceFor(conn)
                ensureTrustCallback(mgr, state)
                state.omemoManager = mgr
            } catch (e: Exception) {
                Log.w(TAG, "[$acct] Failed to initialize OmemoManager lazily: ${e.message}")
            }
        }
        return Pair(mgr, conn)
    }

    fun setActiveAccount(accountJid: String) {
        currentAccountJid = toBareJid(accountJid)
        refreshFocusedFlows()
    }

    fun clearAccountData(accountJid: String) {
        val clean = toBareJid(accountJid)
        if (clean.isNotBlank()) {
            cleanupAccount(clean)
            appContext.getSharedPreferences("${PREFS_OMEMO}_$clean", Context.MODE_PRIVATE).edit().clear().apply()
            appContext.getSharedPreferences("${PREFS_TRUST}_$clean", Context.MODE_PRIVATE).edit().clear().apply()
            appContext.getSharedPreferences("${PREFS_ENABLED_JIDS}_$clean", Context.MODE_PRIVATE).edit().clear().apply()
            refreshFocusedFlows()
            refreshCompositeSupportFlow()
            refreshCompositeEnabledFlow()
        }
    }

    private fun getAccountPrefsName(base: String, accountJid: String = currentAccountJid): String {
        val clean = toBareJid(accountJid)
        return if (clean.isBlank()) base else "${base}_$clean"
    }

    private fun prefsFor(accountJid: String = currentAccountJid): SharedPreferences =
        appContext.getSharedPreferences(getAccountPrefsName(PREFS_OMEMO, accountJid), Context.MODE_PRIVATE)

    private fun trustPrefsFor(accountJid: String = currentAccountJid): SharedPreferences =
        appContext.getSharedPreferences(getAccountPrefsName(PREFS_TRUST, accountJid), Context.MODE_PRIVATE)

    private fun roomOmemoPrefsFor(accountJid: String = currentAccountJid): SharedPreferences =
        appContext.getSharedPreferences(getAccountPrefsName(PREFS_ENABLED_JIDS, accountJid), Context.MODE_PRIVATE)

    private fun loadAllPersistedCompositeKeys(): Set<String> {
        val allKeys = mutableSetOf<String>()
        try {
            val prefsDir = File(appContext.applicationInfo.dataDir, "shared_prefs")
            if (prefsDir.exists() && prefsDir.isDirectory) {
                prefsDir.listFiles()?.forEach { file ->
                    val name = file.name
                    if (name.startsWith(PREFS_ENABLED_JIDS) && name.endsWith(".xml")) {
                        val baseName = name.removeSuffix(".xml")
                        val acct = if (baseName == PREFS_ENABLED_JIDS) "" else baseName.removePrefix("${PREFS_ENABLED_JIDS}_")
                        val sp = appContext.getSharedPreferences(baseName, Context.MODE_PRIVATE)
                        sp.all.forEach { (key, value) ->
                            if (value == true) {
                                val cleanBare = toBareJid(key)
                                if (cleanBare.isNotBlank()) {
                                    if (acct.isNotBlank()) {
                                        allKeys.add("$acct|$cleanBare")
                                    }
                                    allKeys.add(cleanBare)
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load persisted OMEMO composite keys: ${e.message}")
        }
        return allKeys
    }

    private val _omemoEnabledJids = MutableStateFlow(loadPersistedEnabledJids(currentAccountJid))
    val omemoEnabledJids: StateFlow<Set<String>> = _omemoEnabledJids.asStateFlow()

    /** Key format: "$accountBareJid|$contactBareJid" */
    private val _omemoEnabledCompositeKeys = MutableStateFlow(loadAllPersistedCompositeKeys())
    val omemoEnabledCompositeKeys: StateFlow<Set<String>> = _omemoEnabledCompositeKeys.asStateFlow()

    // Bare JID -> Boolean? (focused account compatibility)
    private val _contactOmemoSupport = MutableStateFlow<Map<String, Boolean?>>(emptyMap())
    val contactOmemoSupport: StateFlow<Map<String, Boolean?>> = _contactOmemoSupport.asStateFlow()

    /** Key format: "$accountBareJid|$contactBareJid" -> Boolean? */
    private val _contactOmemoSupportComposite = MutableStateFlow<Map<String, Boolean?>>(emptyMap())
    val contactOmemoSupportComposite: StateFlow<Map<String, Boolean?>> = _contactOmemoSupportComposite.asStateFlow()

    private val _autoTrustDevices = MutableStateFlow(false)
    val autoTrustDevices: StateFlow<Boolean> = _autoTrustDevices.asStateFlow()

    private val initLock = Any()
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serviceReady = false

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    @Volatile
    var onDecryptedMessageReceived: ((XmppMessage, Boolean) -> Unit)? = null
    var onDecryptedMessageCorrection: ((roomJid: String, senderJid: String, isMine: Boolean, originalId: String, newBody: String, correctionTimestamp: Long, accountJid: String) -> Unit)? = null

    @Volatile
    var onOmemoInitializationFinished: ((String) -> Unit)? = null

    private data class CachedOmemoSupport(
        val result: OmemoSupportResult,
        val timestampMs: Long
    )

    // Keyed by composite key "$accountBare|$contactBare"
    private val supportCache = ConcurrentHashMap<String, CachedOmemoSupport>()

    init {
        initScope.launch {
            ensureOmemoServiceInitialized()
        }
    }

    fun toBareJid(jid: String): String = jid.trim().substringBefore("/").lowercase()

    private fun compositeKey(accountJid: String, contactJid: String): String =
        "${resolveAccountKey(accountJid)}|${toBareJid(contactJid)}"

    private fun refreshFocusedFlows() {
        val focused = currentAccountJid
        _omemoEnabledJids.value = loadPersistedEnabledJids(focused)
        _autoTrustDevices.value = prefsFor(focused).getBoolean(KEY_AUTO_TRUST, false)
        val prefix = "$focused|"
        _contactOmemoSupport.value = _contactOmemoSupportComposite.value
            .filterKeys { it.startsWith(prefix) }
            .mapKeys { it.key.removePrefix(prefix) }
    }

    private fun refreshCompositeEnabledFlow() {
        _omemoEnabledCompositeKeys.value = loadAllPersistedCompositeKeys()
    }

    private fun refreshCompositeSupportFlow() {
        val focused = currentAccountJid
        val prefix = "$focused|"
        _contactOmemoSupport.value = _contactOmemoSupportComposite.value
            .filterKeys { it.startsWith(prefix) }
            .mapKeys { it.key.removePrefix(prefix) }
    }

    fun resolveErrorMessage(
        errorCode: OmemoErrorCode,
        detail: String? = null,
        undecidedDeviceCount: Int = 1
    ): String {
        val safeDetail = detail?.takeIf { it.isNotBlank() }
            ?: AppRes.str(appContext, "omemo_err_unknown_detail")
        val resolvedUndecidedCount = detail?.toIntOrNull()?.takeIf { it > 0 }
            ?: undecidedDeviceCount.coerceAtLeast(1)
        return when (errorCode) {
            OmemoErrorCode.INVALID_CONTACT_JID -> AppRes.str(appContext, "omemo_err_invalid_jid")
            OmemoErrorCode.SESSION_NOT_READY -> AppRes.str(appContext, "omemo_err_session_not_ready")
            OmemoErrorCode.DEVICE_LIST_TIMEOUT -> AppRes.str(appContext, "omemo_err_device_list_timeout")
            OmemoErrorCode.DEVICE_LIST_CHECK_FAILED -> AppRes.str(appContext, "omemo_err_device_list_failed", safeDetail)
            OmemoErrorCode.UNSUPPORTED_CONTACT -> AppRes.str(appContext, "omemo_err_unsupported")
            OmemoErrorCode.UNDECIDED_IDENTITY -> AppRes.str(appContext, "omemo_err_undecided_identity", resolvedUndecidedCount)
            OmemoErrorCode.ENCRYPT_TIMEOUT -> AppRes.str(appContext, "omemo_err_encrypt_timeout")
            OmemoErrorCode.ENCRYPT_FAILED -> AppRes.str(appContext, "omemo_err_encrypt_failed", safeDetail)
            OmemoErrorCode.MISSING_OMEMO_ELEMENT -> AppRes.str(appContext, "omemo_err_missing_element")
            OmemoErrorCode.KEY_TRANSPORT_ONLY -> AppRes.str(appContext, "omemo_err_key_transport_only")
            OmemoErrorCode.INVALID_SENDER -> AppRes.str(appContext, "omemo_err_invalid_sender")
            OmemoErrorCode.EMPTY_DECRYPTED_BODY -> AppRes.str(appContext, "omemo_err_empty_decrypted_body")
            OmemoErrorCode.DECRYPT_FAILED -> AppRes.str(appContext, "omemo_err_decrypt_failed", safeDetail)
        }
    }

    fun resolveSupportMessage(result: OmemoSupportResult): String {
        return when (result) {
            is OmemoSupportResult.Supported -> ""
            is OmemoSupportResult.Unsupported -> resolveErrorMessage(result.errorCode)
            is OmemoSupportResult.Error -> resolveErrorMessage(result.errorCode, result.detail)
        }
    }

    fun resolveExceptionMessage(throwable: Throwable?): String {
        return when (throwable) {
            is OmemoUnsupportedContactException -> resolveErrorMessage(throwable.errorCode)
            is OmemoUndecidedDevicesException -> resolveErrorMessage(
                errorCode = throwable.errorCode,
                undecidedDeviceCount = throwable.devices.size
            )
            is OmemoEncryptionException -> resolveErrorMessage(throwable.errorCode, throwable.detail)
            else -> resolveErrorMessage(OmemoErrorCode.ENCRYPT_FAILED, throwable?.message)
        }
    }

    private fun loadPersistedEnabledJids(accountJid: String = currentAccountJid): Set<String> {
        return roomOmemoPrefsFor(accountJid).all.entries
            .filter { it.value == true }
            .map { toBareJid(it.key) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun ensureOmemoServiceInitialized(): Boolean {
        if (serviceReady && SignalOmemoService.isServiceRegistered()) {
            _isInitialized.value = true
            return true
        }
        return synchronized(initLock) {
            if (serviceReady && SignalOmemoService.isServiceRegistered()) {
                _isInitialized.value = true
                return@synchronized true
            }
            try {
                if (ProviderManager.getExtensionProvider("encrypted", OMEMO_NAMESPACE) == null) {
                    OmemoInitializer().initialize()
                }

                if (!SignalOmemoService.isServiceRegistered()) {
                    SignalOmemoService.acknowledgeLicense()
                    SignalOmemoService.setup()
                }

                val omemoDir = File(appContext.filesDir, OMEMO_DIR_NAME).apply { mkdirs() }
                try {
                    val signalService = OmemoService.getInstance() as SignalOmemoService
                    signalService.setOmemoStoreBackend(SignalFileBasedOmemoStore(omemoDir))
                    Log.i(TAG, "OMEMO file store configured at ${omemoDir.absolutePath}")
                } catch (e: IllegalStateException) {
                    Log.d(TAG, "OMEMO store backend already configured: ${e.message}")
                }

                OmemoConfiguration.setDeleteStaleDevices(true)
                OmemoConfiguration.setDeleteStaleDevicesAfterHours(168) // 7 days
                OmemoConfiguration.setRenewOldSignedPreKeys(true)
                OmemoConfiguration.setRenewOldSignedPreKeysAfterHours(168)
                OmemoConfiguration.setAddOmemoHintBody(true)
                OmemoConfiguration.setRepairBrokenSessionsWithPrekeyMessages(true)
                OmemoConfiguration.setCompleteSessionWithEmptyMessage(true)

                serviceReady = SignalOmemoService.isServiceRegistered()
                _isInitialized.value = serviceReady
                Log.i(TAG, "OMEMO Signal service initialization complete (ready=$serviceReady).")
                serviceReady
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                serviceReady = false
                _isInitialized.value = false
                Log.e(TAG, "Failed to initialize OMEMO Signal service: ${t.message}", t)
                false
            }
        }
    }

    fun isOmemoEnabledFor(roomOrContactJid: String, accountJid: String = currentAccountJid): Boolean {
        val cleanBare = toBareJid(roomOrContactJid)
        if (cleanBare.isBlank()) return false
        val acct = resolveAccountKey(accountJid)
        val compKey = "$acct|$cleanBare"
        val fromState = _omemoEnabledCompositeKeys.value.contains(compKey)
        val fromPrefs = roomOmemoPrefsFor(acct).getBoolean(cleanBare, false)
        if (fromPrefs && !fromState) {
            _omemoEnabledCompositeKeys.update { it + compKey }
        }
        return fromState || fromPrefs
    }

    fun setOmemoEnabledFor(roomOrContactJid: String, enabled: Boolean, accountJid: String = currentAccountJid) {
        val cleanBare = toBareJid(roomOrContactJid)
        if (cleanBare.isBlank()) return
        val acct = resolveAccountKey(accountJid)
        roomOmemoPrefsFor(acct).edit().putBoolean(cleanBare, enabled).apply()
        val compKey = "$acct|$cleanBare"
        _omemoEnabledCompositeKeys.update { current ->
            if (enabled) current + compKey else current - compKey
        }
        if (acct == currentAccountJid) {
            _omemoEnabledJids.update { current ->
                if (enabled) current + cleanBare else current - cleanBare
            }
        }
    }

    fun getEnabledCompositeKeysForAccounts(accounts: Collection<String>): Set<String> {
        val keys = mutableSetOf<String>()
        accounts.map { toBareJid(it) }.filter { it.isNotBlank() }.forEach { acct ->
            loadPersistedEnabledJids(acct).forEach { contact ->
                keys.add("$acct|$contact")
            }
        }
        _omemoEnabledCompositeKeys.value = keys
        return keys
    }

    fun setAutoTrustDevices(autoTrust: Boolean, accountJid: String = currentAccountJid) {
        val acct = resolveAccountKey(accountJid)
        prefsFor(acct).edit().putBoolean(KEY_AUTO_TRUST, autoTrust).apply()
        if (acct == currentAccountJid) {
            _autoTrustDevices.value = autoTrust
        }
    }

    private fun ensureTrustCallback(manager: OmemoManager, state: AccountOmemoState) {
        try {
            manager.setTrustCallback(state.trustCallback)
        } catch (e: IllegalStateException) {
            Log.d(TAG, "[${state.accountJid}] TrustCallback already attached to OmemoManager: ${e.message}")
        }
    }

    fun prepareForConnection(connection: XMPPConnection, accountJid: String = currentAccountJid) {
        val acct = resolveAccountKey(accountJid)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            initScope.launch { prepareForConnectionInternal(connection, acct) }
            return
        }
        prepareForConnectionInternal(connection, acct)
    }

    private fun prepareForConnectionInternal(connection: XMPPConnection, accountJid: String) {
        try {
            if (!ensureOmemoServiceInitialized()) {
                Log.w(TAG, "[$accountJid] Skipping OMEMO prepareForConnection: service not initialized")
                return
            }
            val state = getOrCreateState(accountJid)
            state.activeConnection = connection
            val manager = OmemoManager.getInstanceFor(connection)
            ensureTrustCallback(manager, state)
            manager.removeOmemoMessageListener(state.incomingListener)
            manager.addOmemoMessageListener(state.incomingListener)
            state.omemoManager = manager
            refreshCompositeEnabledFlow()
            Log.d(TAG, "[$accountJid] Prepared OmemoManager and 1-on-1 listener prior to login/presence")
        } catch (e: Exception) {
            Log.w(TAG, "[$accountJid] Failed to pre-attach OmemoManager before login: ${e.message}")
        }
    }

    fun onConnectionReady(connection: XMPPTCPConnection, currentAccountJid: String) {
        val acct = toBareJid(currentAccountJid)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            initScope.launch { onConnectionReadyInternal(connection, acct) }
            return
        }
        onConnectionReadyInternal(connection, acct)
    }

    private fun onConnectionReadyInternal(connection: XMPPTCPConnection, accountJid: String) {
        try {
            if (!ensureOmemoServiceInitialized()) {
                Log.w(TAG, "[$accountJid] Skipping OMEMO onConnectionReady: service not initialized")
                return
            }
            val state = getOrCreateState(accountJid)
            state.activeConnection = connection
            val manager = OmemoManager.getInstanceFor(connection)
            ensureTrustCallback(manager, state)
            manager.removeOmemoMessageListener(state.incomingListener)
            manager.addOmemoMessageListener(state.incomingListener)
            state.omemoManager = manager
            refreshCompositeEnabledFlow()

            val initStartMs = System.currentTimeMillis()
            Log.i(TAG, "[$accountJid] OMEMO initialization started")
            manager.initializeAsync(object : OmemoManager.InitializationFinishedCallback {
                override fun initializationFinished(initializedManager: OmemoManager?) {
                    if (initializedManager != null) {
                        state.omemoManager = initializedManager
                    }
                    val durationMs = System.currentTimeMillis() - initStartMs
                    Log.i(
                        TAG,
                        "[$accountJid] OMEMO initialization finished in ${durationMs}ms " +
                            "(ownJid=${initializedManager?.ownJid}, deviceId=${initializedManager?.deviceId})"
                    )
                    onOmemoInitializationFinished?.invoke(accountJid)
                }

                override fun initializationFailed(cause: Exception?) {
                    val durationMs = System.currentTimeMillis() - initStartMs
                    Log.w(
                        TAG,
                        "[$accountJid] OMEMO initialization failed after ${durationMs}ms: ${cause?.message}",
                        cause
                    )
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "[$accountJid] Failed to start OMEMO Manager initialization: ${e.message}", e)
        }
    }

    fun cleanupAccount(accountJid: String) {
        val clean = toBareJid(accountJid)
        if (clean.isBlank()) return
        val state = accountStates.remove(clean)
        if (state != null) {
            try {
                state.omemoManager?.removeOmemoMessageListener(state.incomingListener)
            } catch (_: Exception) {
            }
            state.omemoManager = null
            state.activeConnection = null
        }
        val prefix = "$clean|"
        supportCache.keys.filter { it.startsWith(prefix) }.forEach { supportCache.remove(it) }
        _contactOmemoSupportComposite.update { map ->
            map.filterKeys { !it.startsWith(prefix) }
        }
        if (clean == currentAccountJid) {
            _contactOmemoSupport.value = emptyMap()
        }
    }

    fun cleanup() {
        accountStates.keys.toList().forEach { cleanupAccount(it) }
        supportCache.clear()
        _contactOmemoSupportComposite.value = emptyMap()
        _contactOmemoSupport.value = emptyMap()
    }

    // --- Trust Callback Implementation ---
    private fun getTrustForAccount(
        accountJid: String,
        device: OmemoDevice,
        fingerprint: OmemoFingerprint
    ): TrustState {
        val key = "${device.jid}:${device.deviceId}:$fingerprint"
        val tPrefs = trustPrefsFor(accountJid)
        val stored = tPrefs.getString(key, null)
        if (stored != null) {
            return try {
                TrustState.valueOf(stored)
            } catch (_: Exception) {
                TrustState.undecided
            }
        }
        val autoTrust = prefsFor(accountJid).getBoolean(KEY_AUTO_TRUST, false)
        if (autoTrust) {
            tPrefs.edit().putString(key, TrustState.trusted.name).apply()
            return TrustState.trusted
        }
        return TrustState.undecided
    }

    private fun setTrustForAccount(
        accountJid: String,
        device: OmemoDevice,
        fingerprint: OmemoFingerprint,
        state: TrustState
    ) {
        val key = "${device.jid}:${device.deviceId}:$fingerprint"
        trustPrefsFor(accountJid).edit().putString(key, state.name).apply()
    }

    override fun getTrust(device: OmemoDevice, fingerprint: OmemoFingerprint): TrustState {
        return getTrustForAccount(currentAccountJid, device, fingerprint)
    }

    override fun setTrust(device: OmemoDevice, fingerprint: OmemoFingerprint, state: TrustState) {
        setTrustForAccount(currentAccountJid, device, fingerprint, state)
    }

    fun setTrust(
        device: OmemoDevice,
        fingerprint: OmemoFingerprint,
        state: TrustState,
        accountJid: String
    ) {
        setTrustForAccount(resolveAccountKey(accountJid), device, fingerprint, state)
    }

    fun getOwnFingerprint(accountJid: String = currentAccountJid): String? {
        val acct = resolveAccountKey(accountJid)
        return try {
            accountStates[acct]?.omemoManager?.ownFingerprint?.toString()
        } catch (e: Exception) {
            Log.w(TAG, "[$acct] Failed to get own fingerprint: ${e.message}")
            null
        }
    }

    fun getOwnDeviceId(accountJid: String = currentAccountJid): Int? {
        val acct = resolveAccountKey(accountJid)
        return try {
            accountStates[acct]?.omemoManager?.deviceId
        } catch (e: Exception) {
            null
        }
    }

    private fun getValidCachedSupport(cacheKey: String): OmemoSupportResult? {
        val entry = supportCache[cacheKey] ?: return null
        val ttlMs = when (entry.result) {
            is OmemoSupportResult.Supported -> SUPPORT_CACHE_TTL_MS
            is OmemoSupportResult.Unsupported -> UNSUPPORTED_CACHE_TTL_MS
            is OmemoSupportResult.Error -> {
                supportCache.remove(cacheKey, entry)
                return null
            }
        }
        val ageMs = System.currentTimeMillis() - entry.timestampMs
        return if (ageMs in 0L until ttlMs) {
            entry.result
        } else {
            supportCache.remove(cacheKey, entry)
            null
        }
    }

    private fun hasValidSupportCache(cacheKey: String): Boolean {
        return getValidCachedSupport(cacheKey) != null
    }

    private fun updateSupportState(accountJid: String, cleanBare: String, supported: Boolean) {
        val compKey = "$accountJid|$cleanBare"
        _contactOmemoSupportComposite.update { it + (compKey to supported) }
        if (accountJid == currentAccountJid) {
            _contactOmemoSupport.update { it + (cleanBare to supported) }
        }
    }

    suspend fun checkOmemoSupport(
        targetJid: String,
        forceRefresh: Boolean = false,
        accountJid: String = currentAccountJid
    ): OmemoSupportResult = withContext(Dispatchers.IO) {
        val cleanBare = toBareJid(targetJid)
        if (cleanBare.isBlank() || !cleanBare.contains("@")) {
            return@withContext OmemoSupportResult.Error(OmemoErrorCode.INVALID_CONTACT_JID)
        }
        val acct = resolveAccountKey(accountJid)
        val cacheKey = "$acct|$cleanBare"

        if (!forceRefresh) {
            getValidCachedSupport(cacheKey)?.let { cached ->
                Log.d(TAG, "[$acct] OMEMO support cache hit for $cleanBare: $cached")
                return@withContext cached
            }
        }

        val (mgr, conn) = getOrInitManager(acct)
        if (mgr == null || conn == null || !conn.isConnected || !conn.isAuthenticated) {
            return@withContext OmemoSupportResult.Error(OmemoErrorCode.SESSION_NOT_READY)
        }

        try {
            val bareJid = JidCreate.entityBareFrom(cleanBare)
            try {
                withTimeout(DEVICE_LIST_TIMEOUT_MS) {
                    runInterruptible(Dispatchers.IO) {
                        mgr.requestDeviceListUpdateFor(bareJid)
                    }
                }
            } catch (timeoutEx: TimeoutCancellationException) {
                Log.w(TAG, "[$acct] Timeout checking OMEMO device list for $cleanBare", timeoutEx)
                return@withContext OmemoSupportResult.Error(OmemoErrorCode.DEVICE_LIST_TIMEOUT)
            } catch (cancelEx: CancellationException) {
                throw cancelEx
            } catch (xmppEx: XMPPException.XMPPErrorException) {
                val cond = xmppEx.stanzaError?.condition
                if (cond == StanzaError.Condition.item_not_found ||
                    cond == StanzaError.Condition.service_unavailable ||
                    cond == StanzaError.Condition.feature_not_implemented
                ) {
                    Log.i(TAG, "[$acct] Kontak $cleanBare tidak memiliki node devicelist OMEMO ($cond)")
                } else {
                    Log.w(TAG, "[$acct] XMPP error checking OMEMO devices for $cleanBare: ${xmppEx.message}")
                }
            } catch (e: Exception) {
                Log.w(TAG, "[$acct] Error refreshing OMEMO device list for $cleanBare: ${e.message}")
            }

            val active = runInterruptible(Dispatchers.IO) {
                mgr.getActiveFingerprints(bareJid)
            }
            val hasDevices = active.isNotEmpty()
            updateSupportState(acct, cleanBare, hasDevices)

            val result = if (hasDevices) {
                OmemoSupportResult.Supported(active.size)
            } else {
                OmemoSupportResult.Unsupported(OmemoErrorCode.UNSUPPORTED_CONTACT)
            }
            supportCache[cacheKey] = CachedOmemoSupport(result, System.currentTimeMillis())
            result
        } catch (cancelEx: CancellationException) {
            throw cancelEx
        } catch (e: Exception) {
            Log.w(TAG, "[$acct] Gagal memeriksa dukungan OMEMO untuk $cleanBare: ${e.message}", e)
            OmemoSupportResult.Error(OmemoErrorCode.DEVICE_LIST_CHECK_FAILED, e.message)
        }
    }

    suspend fun getActiveFingerprints(
        bareJidStr: String,
        accountJid: String = currentAccountJid
    ): Map<OmemoDevice, String> = withContext(Dispatchers.IO) {
        val cleanBare = toBareJid(bareJidStr)
        val acct = resolveAccountKey(accountJid)
        val map = mutableMapOf<OmemoDevice, String>()
        try {
            val (mgr, _) = getOrInitManager(acct)
            val effectiveMgr = mgr ?: return@withContext emptyMap()
            val bareJid = JidCreate.entityBareFrom(cleanBare)
            try {
                withTimeout(DEVICE_LIST_TIMEOUT_MS) {
                    runInterruptible(Dispatchers.IO) {
                        effectiveMgr.requestDeviceListUpdateFor(bareJid)
                    }
                }
            } catch (cancelEx: CancellationException) {
                if (cancelEx !is TimeoutCancellationException) throw cancelEx
            } catch (_: Exception) {
            }
            val active = runInterruptible(Dispatchers.IO) {
                effectiveMgr.getActiveFingerprints(bareJid)
            }
            for ((device, fp) in active) {
                map[device] = fp.toString()
            }
            updateSupportState(acct, cleanBare, map.isNotEmpty())
        } catch (cancelEx: CancellationException) {
            throw cancelEx
        } catch (e: Exception) {
            Log.w(TAG, "[$acct] Failed to get active fingerprints for $cleanBare: ${e.message}")
        }
        map
    }

    private suspend fun encryptWithManager(
        accountJid: String,
        mgr: OmemoManager,
        bareJid: EntityBareJid,
        cleanBare: String,
        plaintext: String
    ): OmemoMessage.Sent {
        val initialFps = runInterruptible(Dispatchers.IO) {
            mgr.getActiveFingerprints(bareJid)
        }
        if (initialFps.isEmpty()) {
            updateSupportState(accountJid, cleanBare, false)
            throw OmemoUnsupportedContactException(OmemoErrorCode.UNSUPPORTED_CONTACT)
        }

        val autoTrust = prefsFor(accountJid).getBoolean(KEY_AUTO_TRUST, false)
        return withTimeout(ENCRYPT_TIMEOUT_MS) {
            try {
                runInterruptible(Dispatchers.IO) {
                    mgr.encrypt(bareJid, plaintext)
                }
            } catch (cancelEx: CancellationException) {
                throw cancelEx
            } catch (undecidedEx: UndecidedOmemoIdentityException) {
                val undecidedDevices = undecidedEx.undecidedDevices.orEmpty()
                if (!autoTrust) {
                    val details = undecidedDevices.map { dev ->
                        val fp = try {
                            runInterruptible(Dispatchers.IO) {
                                mgr.getActiveFingerprints(dev.jid)[dev]
                            }
                        } catch (cancelEx: CancellationException) {
                            throw cancelEx
                        } catch (_: Exception) {
                            null
                        }
                        OmemoUndecidedDevice(device = dev, fingerprint = fp)
                    }
                    throw OmemoUndecidedDevicesException(
                        targetBareJid = cleanBare,
                        devices = details,
                        accountJid = accountJid
                    )
                }

                for (dev in undecidedDevices) {
                    try {
                        val fps = runInterruptible(Dispatchers.IO) {
                            mgr.getActiveFingerprints(dev.jid)
                        }
                        val fp = fps[dev]
                        if (fp != null) {
                            setTrustForAccount(accountJid, dev, fp, TrustState.trusted)
                        }
                    } catch (cancelEx: CancellationException) {
                        throw cancelEx
                    } catch (trustEx: Exception) {
                        Log.w(TAG, "[$accountJid] Failed trusting undecided device $dev: ${trustEx.message}")
                    }
                }
                runInterruptible(Dispatchers.IO) {
                    mgr.encrypt(bareJid, plaintext)
                }
            }
        }
    }

    private fun isStaleDeviceListFailure(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 6) {
            when (current) {
                is OmemoUnsupportedContactException,
                is CryptoFailedException,
                is CannotEstablishOmemoSessionException,
                is NoIdentityKeyException,
                is NoRawSessionException,
                is CorruptedOmemoKeyException,
                is StaleDeviceException,
                is NoOmemoSupportException -> return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    suspend fun encryptDirectMessage(
        targetBareJidStr: String,
        plaintext: String,
        stanzaId: String? = null,
        accountJid: String = currentAccountJid
    ): Result<Message> = withContext(Dispatchers.IO) {
        val cleanBare = toBareJid(targetBareJidStr)
        if (cleanBare.isBlank() || !cleanBare.contains("@")) {
            return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.INVALID_CONTACT_JID))
        }
        val acct = resolveAccountKey(accountJid)
        val (mgr, conn) = getOrInitManager(acct)
        if (mgr == null || conn == null || !conn.isConnected || !conn.isAuthenticated) {
            return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.SESSION_NOT_READY))
        }

        val cacheKey = "$acct|$cleanBare"
        val usedForceRefresh = !hasValidSupportCache(cacheKey)
        when (val support = checkOmemoSupport(cleanBare, forceRefresh = usedForceRefresh, accountJid = acct)) {
            is OmemoSupportResult.Unsupported -> {
                return@withContext Result.failure(OmemoUnsupportedContactException(support.errorCode))
            }
            is OmemoSupportResult.Error -> {
                return@withContext Result.failure(OmemoEncryptionException(support.errorCode, support.detail))
            }
            is OmemoSupportResult.Supported -> Unit
        }

        try {
            val bareJid = JidCreate.entityBareFrom(cleanBare)
            val sentMsg = try {
                encryptWithManager(acct, mgr, bareJid, cleanBare, plaintext)
            } catch (cancelEx: CancellationException) {
                throw cancelEx
            } catch (firstErr: Exception) {
                if (!usedForceRefresh && isStaleDeviceListFailure(firstErr)) {
                    Log.w(
                        TAG,
                        "[$acct] OMEMO encryption failed using cached device list for $cleanBare (${firstErr.message}); retrying once with forceRefresh=true"
                    )
                    supportCache.remove(cacheKey)
                    when (val refreshedSupport = checkOmemoSupport(cleanBare, forceRefresh = true, accountJid = acct)) {
                        is OmemoSupportResult.Unsupported -> {
                            return@withContext Result.failure(OmemoUnsupportedContactException(refreshedSupport.errorCode))
                        }
                        is OmemoSupportResult.Error -> {
                            return@withContext Result.failure(
                                OmemoEncryptionException(refreshedSupport.errorCode, refreshedSupport.detail)
                            )
                        }
                        is OmemoSupportResult.Supported -> Unit
                    }
                    encryptWithManager(acct, mgr, bareJid, cleanBare, plaintext)
                } else {
                    throw firstErr
                }
            }

            val builtMsg = sentMsg.buildMessage(MessageBuilder.buildMessage(), bareJid) as Message
            if (!stanzaId.isNullOrBlank()) {
                builtMsg.stanzaId = stanzaId
            }
            builtMsg.to = bareJid
            builtMsg.type = Message.Type.chat

            DeliveryReceiptRequest.addTo(builtMsg)

            Result.success(builtMsg)
        } catch (timeoutEx: TimeoutCancellationException) {
            Log.e(TAG, "[$acct] Timeout enkripsi OMEMO ke $cleanBare", timeoutEx)
            Result.failure(OmemoEncryptionException(OmemoErrorCode.ENCRYPT_TIMEOUT, timeoutEx.message, timeoutEx))
        } catch (cancelEx: CancellationException) {
            throw cancelEx
        } catch (unsupportedEx: OmemoUnsupportedContactException) {
            Result.failure(unsupportedEx)
        } catch (undecidedEx: OmemoUndecidedDevicesException) {
            Result.failure(undecidedEx)
        } catch (e: Exception) {
            Log.e(TAG, "[$acct] Gagal mengenkripsi pesan OMEMO langsung ke $cleanBare: ${e.message}", e)
            Result.failure(OmemoEncryptionException(OmemoErrorCode.ENCRYPT_FAILED, e.message, e))
        }
    }

    fun isDecryptionPlaceholderBody(
        body: String,
        messageType: MessageType? = null
    ): Boolean {
        if (isOmemoDecryptFailedOrLegacyPlaceholder(messageType, body)) return true
        return body.trim().isEmpty()
    }

    suspend fun tryDecryptStanza(
        stanza: Message,
        accountJid: String = currentAccountJid
    ): Result<String> = withContext(Dispatchers.IO) {
        val acct = resolveAccountKey(accountJid)
        try {
            val stanzaId = stanza.stanzaId?.trim()?.takeIf { it.isNotBlank() }
            if (stanzaId != null) {
                val existing = AppDatabase.getDatabase(appContext)
                    .messageDao()
                    .getMessageByIdSyncForAccount(acct, stanzaId)
                if (existing != null &&
                    existing.isEncrypted &&
                    existing.status != DeliveryStatus.FAILED &&
                    !isDecryptionPlaceholderBody(existing.body, existing.messageType)
                ) {
                    return@withContext Result.success(existing.body)
                }
            }

            val (mgr, _) = getOrInitManager(acct)
            val effectiveMgr = mgr ?: return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.SESSION_NOT_READY))
            val omemoElement = stanza.getExtension(
                "encrypted",
                OMEMO_NAMESPACE
            ) as? OmemoElement
                ?: return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.MISSING_OMEMO_ELEMENT))
            if (omemoElement.isKeyTransportElement) {
                return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.KEY_TRANSPORT_ONLY))
            }
            val senderBareJid = stanza.from?.asBareJid()
                ?: return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.INVALID_SENDER))

            val received = runInterruptible(Dispatchers.IO) {
                mgr.decrypt(senderBareJid, omemoElement)
            }
            val body = received.body
            if (body.isNullOrBlank()) {
                Result.failure(OmemoEncryptionException(OmemoErrorCode.EMPTY_DECRYPTED_BODY))
            } else {
                Result.success(body)
            }
        } catch (cancelEx: CancellationException) {
            throw cancelEx
        } catch (e: Exception) {
            Log.w(TAG, "[$acct] Gagal mendekripsi stanza OMEMO (${stanza.stanzaId}): ${e.message}")
            Result.failure(OmemoEncryptionException(OmemoErrorCode.DECRYPT_FAILED, e.message, e))
        }
    }

    private fun handleIncomingOmemoMessage(
        accountJid: String,
        stanza: Stanza,
        decrypted: OmemoMessage.Received,
        isCarbon: Boolean,
        isOutgoingCarbon: Boolean = false
    ) {
        try {
            if (decrypted.isKeyTransportMessage()) {
                return
            }
            val body = decrypted.body
            if (body.isNullOrBlank()) return

            val state = accountStates[accountJid]
            val fromJid = stanza.from ?: return
            val ownBareJid = state?.omemoManager?.ownJid?.toString()
                ?: state?.activeConnection?.user?.asBareJid()?.toString()
                ?: accountJid

            val roomBareJid = if (isCarbon && isOutgoingCarbon) {
                stanza.to?.asBareJid()?.toString() ?: return
            } else {
                fromJid.asBareJid().toString()
            }

            if (ownBareJid.isNotBlank() && roomBareJid.equals(ownBareJid, ignoreCase = true)) {
                return
            }

            val senderNick = if (isCarbon && isOutgoingCarbon) {
                ownBareJid.substringBefore("@")
            } else {
                roomBareJid.substringBefore("@")
            }

            val parsedReply = if (stanza is Message) {
                Xep0461ReplyHelper.parseReplyFromMessage(stanza, body)
            } else {
                Xep0461ReplyHelper.ParsedReply(null, null, null, null, body)
            }
            val cleanBody = if (parsedReply.replyToMessageId != null) {
                parsedReply.cleanBody.ifBlank { body }
            } else {
                body
            }

            val urls = MediaUrlUtils.extractUrls(cleanBody)
            val bodyImageUrl = urls.firstOrNull { MediaUrlUtils.isKnownImageUrl(it) }
            val bodyFirstUrl = urls.firstOrNull()
            val trimmedBody = cleanBody.trim()
            val isStandaloneUrl = trimmedBody.startsWith("http", ignoreCase = true) &&
                urls.size == 1 &&
                !trimmedBody.contains(Regex("\\s"))

            val isVoice = cleanBody.contains("🎤 Pesan Suara", ignoreCase = true) ||
                cleanBody.contains("🎤 Voice", ignoreCase = true) ||
                (trimmedBody.startsWith("🎤") && bodyFirstUrl != null) ||
                urls.any { MediaUrlUtils.isVoiceOrAudioUrl(it) }
            val isImage = bodyImageUrl != null
            val isFile = isImage || (!isVoice && isStandaloneUrl && bodyFirstUrl != null && !cleanBody.contains("maps.google.com"))

            val fileUrl = bodyImageUrl ?: if (isVoice || isFile) bodyFirstUrl else null
            val inferredFileName = if (isFile && !fileUrl.isNullOrBlank()) {
                fileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                    .takeIf { it.isNotBlank() }
                    ?: AppRes.str(appContext, "omemo_default_attachment_name")
            } else null

            val voiceDuration = if (isVoice) {
                Regex("\\((\\d+)[a-zA-Z]{0,5}\\)").find(cleanBody)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
            } else null

            val messageType = when {
                isVoice -> MessageType.VOICE
                isFile -> MessageType.FILE
                else -> MessageType.CHAT
            }

            val timestamp = DelayInformationManager.getDelayInformation(stanza)?.stamp?.time
                ?: System.currentTimeMillis()
            val rawStanzaId = stanza.stanzaId?.trim()?.ifBlank { null }
            val serverMsgId = try {
                (stanza as? Message)?.let {
                    StanzaIdElement.getStanzaId(it)?.id?.trim()?.ifBlank { null }
                }
            } catch (_: Throwable) {
                null
            }
            val stanzaId = rawStanzaId
                ?: serverMsgId?.let { "mam_$it" }
                ?: "omemo_${timestamp}_${roomBareJid.hashCode()}_${cleanBody.hashCode()}"

            val replaceId = (stanza as? Message)?.let { MucMessageListener.extractReplaceId(it) }
            if (!replaceId.isNullOrBlank() && onDecryptedMessageCorrection != null) {
                onDecryptedMessageCorrection?.invoke(
                    roomBareJid,
                    fromJid.toString(),
                    isCarbon && isOutgoingCarbon,
                    replaceId,
                    cleanBody,
                    timestamp,
                    accountJid
                )
                return
            }

            val xmppMsg = XmppMessage(
                id = stanzaId,
                roomJid = roomBareJid,
                senderJid = fromJid.toString(),
                senderNickname = senderNick,
                body = cleanBody,
                timestamp = timestamp,
                isMine = isCarbon && isOutgoingCarbon,
                messageType = messageType,
                status = if (isCarbon && isOutgoingCarbon) DeliveryStatus.SENT else DeliveryStatus.DELIVERED,
                replyToMessageId = parsedReply.replyToMessageId,
                replyToSender = parsedReply.replyToSender,
                replyToText = parsedReply.replyToText,
                isHistory = false,
                fileUrl = fileUrl,
                fileMimeType = when {
                    isImage -> fileUrl?.let { MediaUrlUtils.inferImageMimeType(it) } ?: "image/*"
                    isVoice -> "audio/mp4"
                    isFile -> fileUrl?.let { MediaUrlUtils.inferFileMimeType(it) } ?: "application/octet-stream"
                    else -> null
                },
                fileName = inferredFileName,
                voiceDurationSeconds = voiceDuration,
                isEncrypted = true,
                serverMsgId = serverMsgId,
                stanzaId = rawStanzaId,
                accountJid = accountJid
            )

            Log.i(TAG, "[$accountJid] Decrypted OMEMO 1-on-1 message from $fromJid (id=$stanzaId, isCarbon=$isCarbon)")
            onDecryptedMessageReceived?.invoke(xmppMsg, false)
        } catch (e: Exception) {
            Log.e(TAG, "[$accountJid] Gagal memproses pesan OMEMO masuk: ${e.message}", e)
        }
    }

    companion object {
        private const val TAG = "OmemoEncryptionManager"
        private const val OMEMO_NAMESPACE = "eu.siacs.conversations.axolotl"
        private const val OMEMO_DIR_NAME = "omemo"
        private const val PREFS_OMEMO = "omemo_prefs"
        private const val PREFS_TRUST = "omemo_trust_prefs"
        private const val PREFS_ENABLED_JIDS = "omemo_room_prefs"
        private const val KEY_AUTO_TRUST = "auto_trust"
        private const val DEVICE_LIST_TIMEOUT_MS = 10_000L
        private const val ENCRYPT_TIMEOUT_MS = 15_000L
        private const val SUPPORT_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val UNSUPPORTED_CACHE_TTL_MS = 30 * 1000L
        const val ENCRYPTED_PREVIEW_MARKER = OmemoPlaceholderHelper.ENCRYPTED_PREVIEW_MARKER

        @JvmStatic
        fun isOmemoDecryptFailedOrLegacyPlaceholder(
            messageType: MessageType?,
            body: String
        ): Boolean = OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(messageType, body)
    }
}

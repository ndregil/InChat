package com.ndregil.inchat.data.network

import android.content.Context
import android.content.SharedPreferences
import android.os.Looper
import android.util.Log
import com.ndregil.inchat.R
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
    val errorCode: OmemoErrorCode = OmemoErrorCode.UNDECIDED_IDENTITY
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
 * Pengelola enkripsi OMEMO (XEP-0384).
 *
 * Catatan cakupan:
 * - Kelas ini hanya mendukung percakapan 1-on-1 (bare JID), bukan MUC grup.
 * - Nama SharedPreferences "omemo_room_prefs" dipertahankan agar tetap sinkron dengan
 *   aturan pengecualian backup di backup_rules.xml dan data_extraction_rules.xml tanpa risiko migrasi.
 */
class OmemoEncryptionManager(context: Context) : OmemoTrustCallback {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_OMEMO, Context.MODE_PRIVATE)
    private val trustPrefs: SharedPreferences = appContext.getSharedPreferences(PREFS_TRUST, Context.MODE_PRIVATE)
    private val roomOmemoPrefs: SharedPreferences = appContext.getSharedPreferences(PREFS_ENABLED_JIDS, Context.MODE_PRIVATE)

    private val _omemoEnabledJids = MutableStateFlow(loadPersistedEnabledJids())
    val omemoEnabledJids: StateFlow<Set<String>> = _omemoEnabledJids.asStateFlow()

    // Bare JID -> Boolean? (true = memiliki perangkat OMEMO, false = daftar perangkat kosong / tidak mendukung, null = belum dicek)
    private val _contactOmemoSupport = MutableStateFlow<Map<String, Boolean?>>(emptyMap())
    val contactOmemoSupport: StateFlow<Map<String, Boolean?>> = _contactOmemoSupport.asStateFlow()

    private val _autoTrustDevices = MutableStateFlow(prefs.getBoolean(KEY_AUTO_TRUST, true))
    val autoTrustDevices: StateFlow<Boolean> = _autoTrustDevices.asStateFlow()

    private val initLock = Any()
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serviceReady = false

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    @Volatile
    private var omemoManager: OmemoManager? = null

    @Volatile
    private var activeConnection: XMPPConnection? = null

    @Volatile
    var onDecryptedMessageReceived: ((XmppMessage, Boolean) -> Unit)? = null

    @Volatile
    var onOmemoInitializationFinished: (() -> Unit)? = null

    private data class CachedOmemoSupport(
        val result: OmemoSupportResult,
        val timestampMs: Long
    )

    private val supportCache = ConcurrentHashMap<String, CachedOmemoSupport>()

    private val incomingOmemoListener = object : OmemoMessageListener {
        override fun onOmemoMessageReceived(
            stanza: Stanza,
            decryptedMessage: OmemoMessage.Received
        ) {
            handleIncomingOmemoMessage(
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
                stanza = carbonCopy,
                decrypted = decryptedCarbonCopy,
                isCarbon = true,
                isOutgoingCarbon = isOutgoingCarbon
            )
        }
    }

    init {
        initScope.launch {
            ensureOmemoServiceInitialized()
        }
    }

    /**
     * Catatan OMEMO 1-on-1 (XEP-0384):
     * Untuk chat 1-on-1, OMEMO bekerja pada bare JID (tanpa resource, contoh: "user@server",
     * bukan "user@server/jTalk"). Semua pengecekan daftar perangkat OMEMO, status dukungan,
     * preferensi saklar, dan enkripsi wajib memakai bare JID.
     */
    fun toBareJid(jid: String): String = jid.trim().substringBefore("/").lowercase()

    fun resolveErrorMessage(
        errorCode: OmemoErrorCode,
        detail: String? = null,
        undecidedDeviceCount: Int = 1
    ): String {
        val safeDetail = detail?.takeIf { it.isNotBlank() }
            ?: appContext.getString(R.string.omemo_err_unknown_detail)
        val resolvedUndecidedCount = detail?.toIntOrNull()?.takeIf { it > 0 }
            ?: undecidedDeviceCount.coerceAtLeast(1)
        return when (errorCode) {
            OmemoErrorCode.INVALID_CONTACT_JID -> appContext.getString(R.string.omemo_err_invalid_jid)
            OmemoErrorCode.SESSION_NOT_READY -> appContext.getString(R.string.omemo_err_session_not_ready)
            OmemoErrorCode.DEVICE_LIST_TIMEOUT -> appContext.getString(R.string.omemo_err_device_list_timeout)
            OmemoErrorCode.DEVICE_LIST_CHECK_FAILED -> appContext.getString(R.string.omemo_err_device_list_failed, safeDetail)
            OmemoErrorCode.UNSUPPORTED_CONTACT -> appContext.getString(R.string.omemo_err_unsupported)
            OmemoErrorCode.UNDECIDED_IDENTITY -> appContext.getString(R.string.omemo_err_undecided_identity, resolvedUndecidedCount)
            OmemoErrorCode.ENCRYPT_TIMEOUT -> appContext.getString(R.string.omemo_err_encrypt_timeout)
            OmemoErrorCode.ENCRYPT_FAILED -> appContext.getString(R.string.omemo_err_encrypt_failed, safeDetail)
            OmemoErrorCode.MISSING_OMEMO_ELEMENT -> appContext.getString(R.string.omemo_err_missing_element)
            OmemoErrorCode.KEY_TRANSPORT_ONLY -> appContext.getString(R.string.omemo_err_key_transport_only)
            OmemoErrorCode.INVALID_SENDER -> appContext.getString(R.string.omemo_err_invalid_sender)
            OmemoErrorCode.EMPTY_DECRYPTED_BODY -> appContext.getString(R.string.omemo_err_empty_decrypted_body)
            OmemoErrorCode.DECRYPT_FAILED -> appContext.getString(R.string.omemo_err_decrypt_failed, safeDetail)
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

    private fun loadPersistedEnabledJids(): Set<String> {
        return roomOmemoPrefs.all.entries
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
            } catch (e: Exception) {
                serviceReady = false
                _isInitialized.value = false
                Log.e(TAG, "Failed to initialize OMEMO Signal service: ${e.message}", e)
                false
            }
        }
    }

    fun isOmemoEnabledFor(roomOrContactJid: String): Boolean {
        val cleanBare = toBareJid(roomOrContactJid)
        if (cleanBare.isBlank()) return false
        return roomOmemoPrefs.getBoolean(cleanBare, false)
    }

    fun setOmemoEnabledFor(roomOrContactJid: String, enabled: Boolean) {
        val cleanBare = toBareJid(roomOrContactJid)
        if (cleanBare.isBlank()) return
        roomOmemoPrefs.edit().putBoolean(cleanBare, enabled).apply()
        _omemoEnabledJids.update { current ->
            if (enabled) current + cleanBare else current - cleanBare
        }
    }

    fun setAutoTrustDevices(autoTrust: Boolean) {
        _autoTrustDevices.value = autoTrust
        prefs.edit().putBoolean(KEY_AUTO_TRUST, autoTrust).apply()
    }

    private fun ensureTrustCallback(manager: OmemoManager) {
        try {
            manager.setTrustCallback(this@OmemoEncryptionManager)
        } catch (e: IllegalStateException) {
            // Smack's OmemoManager.setTrustCallback throws if TrustCallback was already attached
            Log.d(TAG, "TrustCallback already attached to OmemoManager: ${e.message}")
        }
    }

    /**
     * Pasang OmemoManager + TrustCallback + OmemoMessageListener sebelum login/presence
     * agar pesan OMEMO offline maupun selama inisialisasi tidak terlewat.
     */
    fun prepareForConnection(connection: XMPPConnection) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            initScope.launch { prepareForConnectionInternal(connection) }
            return
        }
        prepareForConnectionInternal(connection)
    }

    private fun prepareForConnectionInternal(connection: XMPPConnection) {
        try {
            if (!ensureOmemoServiceInitialized()) {
                Log.w(TAG, "Skipping OMEMO prepareForConnection: service not initialized")
                return
            }
            activeConnection = connection
            val manager = OmemoManager.getInstanceFor(connection)
            ensureTrustCallback(manager)
            manager.removeOmemoMessageListener(incomingOmemoListener)
            manager.addOmemoMessageListener(incomingOmemoListener)
            omemoManager = manager
            Log.d(TAG, "Prepared OmemoManager and 1-on-1 listener prior to login/presence")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to pre-attach OmemoManager before login: ${e.message}")
        }
    }

    fun onConnectionReady(connection: XMPPTCPConnection, currentAccountJid: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            initScope.launch { onConnectionReadyInternal(connection, currentAccountJid) }
            return
        }
        onConnectionReadyInternal(connection, currentAccountJid)
    }

    private fun onConnectionReadyInternal(connection: XMPPTCPConnection, currentAccountJid: String) {
        try {
            if (!ensureOmemoServiceInitialized()) {
                Log.w(TAG, "Skipping OMEMO onConnectionReady: service not initialized")
                return
            }
            activeConnection = connection
            val manager = OmemoManager.getInstanceFor(connection)
            ensureTrustCallback(manager)
            // Pasang listener SEBELUM initializeAsync() dan hindari duplikasi listener pada koneksi yang sama
            manager.removeOmemoMessageListener(incomingOmemoListener)
            manager.addOmemoMessageListener(incomingOmemoListener)
            omemoManager = manager

            val initStartMs = System.currentTimeMillis()
            Log.i(TAG, "OMEMO initialization started for $currentAccountJid")
            manager.initializeAsync(object : OmemoManager.InitializationFinishedCallback {
                override fun initializationFinished(initializedManager: OmemoManager?) {
                    if (initializedManager != null) {
                        omemoManager = initializedManager
                    }
                    val durationMs = System.currentTimeMillis() - initStartMs
                    Log.i(
                        TAG,
                        "OMEMO initialization finished for $currentAccountJid in ${durationMs}ms " +
                            "(ownJid=${initializedManager?.ownJid}, deviceId=${initializedManager?.deviceId})"
                    )
                    onOmemoInitializationFinished?.invoke()
                }

                override fun initializationFailed(cause: Exception?) {
                    val durationMs = System.currentTimeMillis() - initStartMs
                    Log.w(
                        TAG,
                        "OMEMO initialization failed for $currentAccountJid after ${durationMs}ms: ${cause?.message}",
                        cause
                    )
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start OMEMO Manager initialization on connection ready: ${e.message}", e)
        }
    }

    fun cleanup() {
        try {
            omemoManager?.removeOmemoMessageListener(incomingOmemoListener)
        } catch (_: Exception) {
        }
        omemoManager = null
        activeConnection = null
        supportCache.clear()
        _contactOmemoSupport.value = emptyMap()
    }

    // --- Trust Callback Implementation (OmemoTrustCallback) ---
    override fun getTrust(device: OmemoDevice, fingerprint: OmemoFingerprint): TrustState {
        val key = "${device.jid}:${device.deviceId}:$fingerprint"
        val stored = trustPrefs.getString(key, null)
        if (stored != null) {
            return try {
                TrustState.valueOf(stored)
            } catch (_: Exception) {
                TrustState.undecided
            }
        }
        if (_autoTrustDevices.value) {
            trustPrefs.edit().putString(key, TrustState.trusted.name).apply()
            return TrustState.trusted
        }
        return TrustState.undecided
    }

    override fun setTrust(device: OmemoDevice, fingerprint: OmemoFingerprint, state: TrustState) {
        val key = "${device.jid}:${device.deviceId}:$fingerprint"
        trustPrefs.edit().putString(key, state.name).apply()
    }

    fun getOwnFingerprint(): String? {
        return try {
            omemoManager?.ownFingerprint?.toString()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get own fingerprint: ${e.message}")
            null
        }
    }

    fun getOwnDeviceId(): Int? {
        return try {
            omemoManager?.deviceId
        } catch (e: Exception) {
            null
        }
    }

    private fun getValidCachedSupport(cleanBare: String): OmemoSupportResult? {
        val entry = supportCache[cleanBare] ?: return null
        val ttlMs = when (entry.result) {
            is OmemoSupportResult.Supported -> SUPPORT_CACHE_TTL_MS
            is OmemoSupportResult.Unsupported -> UNSUPPORTED_CACHE_TTL_MS
            is OmemoSupportResult.Error -> {
                supportCache.remove(cleanBare, entry)
                return null
            }
        }
        val ageMs = System.currentTimeMillis() - entry.timestampMs
        return if (ageMs in 0L until ttlMs) {
            entry.result
        } else {
            supportCache.remove(cleanBare, entry)
            null
        }
    }

    private fun hasValidSupportCache(cleanBare: String): Boolean {
        return getValidCachedSupport(cleanBare) != null
    }

    /**
     * Memeriksa dukungan OMEMO kontak secara nyata ke daftar perangkat PEP menggunakan bare JID.
     * Hasil Supported disimpan 5 menit, sedangkan Unsupported hanya 30 detik agar tetap responsif
     * bila kontak baru mengaktifkan perangkat OMEMO.
     */
    suspend fun checkOmemoSupport(targetJid: String, forceRefresh: Boolean = false): OmemoSupportResult =
        withContext(Dispatchers.IO) {
            val cleanBare = toBareJid(targetJid)
            if (cleanBare.isBlank() || !cleanBare.contains("@")) {
                return@withContext OmemoSupportResult.Error(OmemoErrorCode.INVALID_CONTACT_JID)
            }

            if (!forceRefresh) {
                getValidCachedSupport(cleanBare)?.let { cached ->
                    Log.d(TAG, "OMEMO support cache hit for $cleanBare: $cached")
                    return@withContext cached
                }
            }

            val mgr = omemoManager
            val conn = activeConnection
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
                    Log.w(TAG, "Timeout checking OMEMO device list for $cleanBare", timeoutEx)
                    return@withContext OmemoSupportResult.Error(OmemoErrorCode.DEVICE_LIST_TIMEOUT)
                } catch (cancelEx: CancellationException) {
                    throw cancelEx
                } catch (xmppEx: XMPPException.XMPPErrorException) {
                    val cond = xmppEx.stanzaError?.condition
                    if (cond == StanzaError.Condition.item_not_found ||
                        cond == StanzaError.Condition.service_unavailable ||
                        cond == StanzaError.Condition.feature_not_implemented
                    ) {
                        Log.i(TAG, "Kontak $cleanBare tidak memiliki node devicelist OMEMO ($cond)")
                    } else {
                        Log.w(TAG, "XMPP error checking OMEMO devices for $cleanBare: ${xmppEx.message}")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Error refreshing OMEMO device list for $cleanBare: ${e.message}")
                }

                val active = runInterruptible(Dispatchers.IO) {
                    mgr.getActiveFingerprints(bareJid)
                }
                val hasDevices = active.isNotEmpty()
                _contactOmemoSupport.update { it + (cleanBare to hasDevices) }

                val result = if (hasDevices) {
                    OmemoSupportResult.Supported(active.size)
                } else {
                    OmemoSupportResult.Unsupported(OmemoErrorCode.UNSUPPORTED_CONTACT)
                }
                supportCache[cleanBare] = CachedOmemoSupport(result, System.currentTimeMillis())
                result
            } catch (cancelEx: CancellationException) {
                throw cancelEx
            } catch (e: Exception) {
                Log.w(TAG, "Gagal memeriksa dukungan OMEMO untuk $cleanBare: ${e.message}", e)
                OmemoSupportResult.Error(OmemoErrorCode.DEVICE_LIST_CHECK_FAILED, e.message)
            }
        }

    suspend fun getActiveFingerprints(bareJidStr: String): Map<OmemoDevice, String> = withContext(Dispatchers.IO) {
        val cleanBare = toBareJid(bareJidStr)
        val map = mutableMapOf<OmemoDevice, String>()
        try {
            val mgr = omemoManager ?: return@withContext emptyMap()
            val bareJid = JidCreate.entityBareFrom(cleanBare)
            try {
                withTimeout(DEVICE_LIST_TIMEOUT_MS) {
                    runInterruptible(Dispatchers.IO) {
                        mgr.requestDeviceListUpdateFor(bareJid)
                    }
                }
            } catch (cancelEx: CancellationException) {
                if (cancelEx !is TimeoutCancellationException) throw cancelEx
                // Fallback ke daftar perangkat lokal saat timeout
            } catch (_: Exception) {
                // Tetap periksa daftar perangkat lokal/terbaru di bawah
            }
            val active = runInterruptible(Dispatchers.IO) {
                mgr.getActiveFingerprints(bareJid)
            }
            for ((device, fp) in active) {
                map[device] = fp.toString()
            }
            _contactOmemoSupport.update { it + (cleanBare to map.isNotEmpty()) }
        } catch (cancelEx: CancellationException) {
            throw cancelEx
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get active fingerprints for $cleanBare: ${e.message}")
        }
        map
    }

    private suspend fun encryptWithManager(
        mgr: OmemoManager,
        bareJid: EntityBareJid,
        cleanBare: String,
        plaintext: String
    ): OmemoMessage.Sent {
        val initialFps = runInterruptible(Dispatchers.IO) {
            mgr.getActiveFingerprints(bareJid)
        }
        if (initialFps.isEmpty()) {
            _contactOmemoSupport.update { it + (cleanBare to false) }
            throw OmemoUnsupportedContactException(OmemoErrorCode.UNSUPPORTED_CONTACT)
        }

        return withTimeout(ENCRYPT_TIMEOUT_MS) {
            try {
                runInterruptible(Dispatchers.IO) {
                    mgr.encrypt(bareJid, plaintext)
                }
            } catch (cancelEx: CancellationException) {
                throw cancelEx
            } catch (undecidedEx: UndecidedOmemoIdentityException) {
                val undecidedDevices = undecidedEx.undecidedDevices.orEmpty()
                if (!_autoTrustDevices.value) {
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
                        devices = details
                    )
                }

                for (dev in undecidedDevices) {
                    try {
                        val fps = runInterruptible(Dispatchers.IO) {
                            mgr.getActiveFingerprints(dev.jid)
                        }
                        val fp = fps[dev]
                        if (fp != null) {
                            setTrust(dev, fp, TrustState.trusted)
                        }
                    } catch (cancelEx: CancellationException) {
                        throw cancelEx
                    } catch (trustEx: Exception) {
                        Log.w(TAG, "Failed trusting undecided device $dev: ${trustEx.message}")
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
        stanzaId: String? = null
    ): Result<Message> = withContext(Dispatchers.IO) {
        val cleanBare = toBareJid(targetBareJidStr)
        if (cleanBare.isBlank() || !cleanBare.contains("@")) {
            return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.INVALID_CONTACT_JID))
        }

        val mgr = omemoManager
        val conn = activeConnection
        if (mgr == null || conn == null || !conn.isConnected || !conn.isAuthenticated) {
            return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.SESSION_NOT_READY))
        }

        // 1. Cek dukungan perangkat OMEMO kontak (Supported cache 5 menit, Unsupported cache 30 detik)
        val usedForceRefresh = !hasValidSupportCache(cleanBare)
        when (val support = checkOmemoSupport(cleanBare, forceRefresh = usedForceRefresh)) {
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
                encryptWithManager(mgr, bareJid, cleanBare, plaintext)
            } catch (cancelEx: CancellationException) {
                throw cancelEx
            } catch (firstErr: Exception) {
                if (!usedForceRefresh && isStaleDeviceListFailure(firstErr)) {
                    Log.w(
                        TAG,
                        "OMEMO encryption failed using cached device list for $cleanBare (${firstErr.message}); retrying once with forceRefresh=true"
                    )
                    supportCache.remove(cleanBare)
                    when (val refreshedSupport = checkOmemoSupport(cleanBare, forceRefresh = true)) {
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
                    encryptWithManager(mgr, bareJid, cleanBare, plaintext)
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
            Log.e(TAG, "Timeout enkripsi OMEMO ke $cleanBare", timeoutEx)
            Result.failure(OmemoEncryptionException(OmemoErrorCode.ENCRYPT_TIMEOUT, timeoutEx.message, timeoutEx))
        } catch (cancelEx: CancellationException) {
            throw cancelEx
        } catch (unsupportedEx: OmemoUnsupportedContactException) {
            Result.failure(unsupportedEx)
        } catch (undecidedEx: OmemoUndecidedDevicesException) {
            Result.failure(undecidedEx)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengenkripsi pesan OMEMO langsung ke $cleanBare: ${e.message}", e)
            Result.failure(OmemoEncryptionException(OmemoErrorCode.ENCRYPT_FAILED, e.message, e))
        }
    }

    internal fun isDecryptionPlaceholderBody(
        body: String,
        messageType: MessageType? = null
    ): Boolean {
        if (isOmemoDecryptFailedOrLegacyPlaceholder(messageType, body)) return true
        return body.trim().isEmpty()
    }

    suspend fun tryDecryptStanza(stanza: Message): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Cegah dekripsi ulang ratchet Signal hanya untuk pesan yang benar-benar sudah terdekripsi valid
            val stanzaId = stanza.stanzaId?.trim()?.takeIf { it.isNotBlank() }
            if (stanzaId != null) {
                val existing = AppDatabase.getDatabase(appContext).messageDao().getMessageByIdSync(stanzaId)
                if (existing != null &&
                    existing.isEncrypted &&
                    existing.status != DeliveryStatus.FAILED &&
                    !isDecryptionPlaceholderBody(existing.body, existing.messageType)
                ) {
                    return@withContext Result.success(existing.body)
                }
            }

            val mgr = omemoManager
                ?: return@withContext Result.failure(OmemoEncryptionException(OmemoErrorCode.SESSION_NOT_READY))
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
            Log.w(TAG, "Gagal mendekripsi stanza OMEMO (${stanza.stanzaId}): ${e.message}")
            Result.failure(OmemoEncryptionException(OmemoErrorCode.DECRYPT_FAILED, e.message, e))
        }
    }

    private fun handleIncomingOmemoMessage(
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

            val fromJid = stanza.from ?: return
            val ownBareJid = omemoManager?.ownJid?.toString()
                ?: activeConnection?.user?.asBareJid()?.toString()

            val roomBareJid = if (isCarbon && isOutgoingCarbon) {
                stanza.to?.asBareJid()?.toString() ?: return
            } else {
                fromJid.asBareJid().toString()
            }

            // Abaikan jika echo ke bare JID milik sendiri tanpa lawan bicara yang jelas
            if (!ownBareJid.isNullOrBlank() && roomBareJid.equals(ownBareJid, ignoreCase = true)) {
                return
            }

            // Untuk chat 1-on-1, jangan pakai resource (misal Conversations.xxxx) sebagai nama pengirim
            val senderNick = if (isCarbon && isOutgoingCarbon) {
                ownBareJid?.substringBefore("@").orEmpty()
            } else {
                roomBareJid.substringBefore("@")
            }

            // Keamanan OMEMO: jangan pakai jabber:x:oob dari stanza luar; ekstrak URL hanya dari body terdekripsi
            val urls = MediaUrlUtils.extractUrls(body)
            val bodyImageUrl = urls.firstOrNull { MediaUrlUtils.isKnownImageUrl(it) }
            val bodyFirstUrl = urls.firstOrNull()

            val isVoice = body.contains("🎤 Pesan Suara", ignoreCase = true) ||
                body.contains("🎤 Voice", ignoreCase = true) ||
                urls.any { MediaUrlUtils.isVoiceOrAudioUrl(it) }
            val isImage = bodyImageUrl != null
            val isFile = isImage || (!isVoice && bodyFirstUrl != null && !body.contains("maps.google.com"))

            val fileUrl = bodyImageUrl ?: if (isVoice || isFile) bodyFirstUrl else null
            val inferredFileName = if (isFile && !fileUrl.isNullOrBlank()) {
                fileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                    .takeIf { it.isNotBlank() }
                    ?: appContext.getString(R.string.omemo_default_attachment_name)
            } else null

            val voiceDuration = if (isVoice) {
                Regex("\\((\\d+)d\\)").find(body)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
            } else null

            val messageType = when {
                isVoice -> MessageType.VOICE
                isFile -> MessageType.FILE
                else -> MessageType.CHAT
            }

            val timestamp = DelayInformationManager.getDelayInformation(stanza)?.stamp?.time
                ?: System.currentTimeMillis()
            val stanzaId = stanza.stanzaId?.ifBlank { null }
                ?: "omemo_${timestamp}_${roomBareJid.hashCode()}"
            val serverMsgId = try {
                (stanza as? Message)?.let {
                    StanzaIdElement.getStanzaId(it)?.id?.ifBlank { null }
                }
            } catch (_: Throwable) {
                null
            }

            val xmppMsg = XmppMessage(
                id = stanzaId,
                roomJid = roomBareJid,
                senderJid = fromJid.toString(),
                senderNickname = senderNick,
                body = body,
                timestamp = timestamp,
                isMine = isCarbon && isOutgoingCarbon,
                messageType = messageType,
                status = if (isCarbon && isOutgoingCarbon) DeliveryStatus.SENT else DeliveryStatus.DELIVERED,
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
                serverMsgId = serverMsgId
            )

            Log.i(TAG, "Decrypted OMEMO 1-on-1 message from $fromJid (id=$stanzaId, isCarbon=$isCarbon)")
            onDecryptedMessageReceived?.invoke(xmppMsg, false)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memproses pesan OMEMO masuk: ${e.message}", e)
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
        const val ENCRYPTED_PREVIEW_MARKER = "🔒 [OMEMO]"

        @JvmStatic
        fun isOmemoDecryptFailedOrLegacyPlaceholder(
            messageType: MessageType?,
            body: String
        ): Boolean {
            if (messageType == MessageType.OMEMO_DECRYPT_FAILED) return true
            val trimmed = body.trim()
            if (trimmed.isEmpty()) return false
            return trimmed.equals(ENCRYPTED_PREVIEW_MARKER, ignoreCase = true) ||
                trimmed.startsWith("🔒 [Pesan Terenkripsi", ignoreCase = true) ||
                trimmed.startsWith("🔒 [Encrypted", ignoreCase = true) ||
                trimmed.startsWith("🔒 [OMEMO", ignoreCase = true)
        }
    }
}

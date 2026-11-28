package com.ndregil.inchat.data.network

import android.os.Build
import android.util.Log
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.StanzaDirection
import com.ndregil.inchat.data.model.StanzaLog
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.jivesoftware.smack.ConnectionConfiguration
import org.jivesoftware.smack.ConnectionListener
import org.jivesoftware.smack.ReconnectionManager
import org.jivesoftware.smack.SmackConfiguration
import org.jivesoftware.smack.SmackException
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.XMPPException
import org.jivesoftware.smack.filter.StanzaIdFilter
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.packet.Presence
import org.jivesoftware.smack.packet.PresenceBuilder
import org.jivesoftware.smack.packet.StanzaError
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smack.sasl.SASLErrorException
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smack.tcp.XMPPTCPConnectionConfiguration
import org.jivesoftware.smackx.iqregister.packet.Registration
import org.jivesoftware.smackx.iqversion.VersionManager
import org.jivesoftware.smackx.iqversion.packet.Version
import org.jivesoftware.smackx.muc.MultiUserChatManager
import org.jivesoftware.smackx.xdata.packet.DataForm
import org.jxmpp.jid.impl.JidCreate
import org.jxmpp.jid.parts.Resourcepart
import java.net.InetAddress
import java.util.Locale

/**
 * Credentials model for XMPP authentication and server connection.
 */
data class XmppCredentials(
    val jid: String = "",
    val username: String = "",
    val domain: String = "",
    val password: String = "",
    val host: String = "",
    val port: Int = 5222,
    val resource: String = "InChat",
    val nickname: String = "InChatUser",
    val useTls: Boolean = true
) {
    fun toAccount(): XmppAccount {
        return XmppAccount(
            jid = if (jid.contains("@")) jid else "$username@$domain",
            username = username,
            domain = domain,
            nickname = nickname,
            host = host,
            port = port,
            useTls = useTls
        )
    }

    companion object {
        fun sanitizeDomain(rawDomain: String): String {
            var clean = rawDomain.trim().lowercase(Locale.ROOT)
            if (clean.startsWith("xmpp:")) clean = clean.removePrefix("xmpp:")
            if (clean.startsWith("https://")) clean = clean.removePrefix("https://")
            if (clean.startsWith("http://")) clean = clean.removePrefix("http://")
            return clean.substringBefore("/").trim()
        }

        fun suggestDomainCorrection(rawDomain: String): String? {
            val clean = sanitizeDomain(rawDomain)
            return when {
                clean == "comversations.im" || clean == "comversation.im" ||
                    clean == "conversations.m" || clean == "conversations.i" ||
                    clean == "conversation.im" -> "conversations.im"
                clean == "trashserver.n" -> "trashserver.net"
                clean == "xmpp.j" -> "xmpp.jp"
                clean.contains("comversations.im") -> clean.replace("comversations.im", "conversations.im")
                else -> null
            }
        }

        fun sanitizeHost(rawHost: String, @Suppress("UNUSED_PARAMETER") cleanDomain: String = ""): String {
            val clean = rawHost.trim().lowercase(Locale.ROOT)
            if (clean.isBlank() || clean == "auto") return ""
            return clean.removePrefix("https://").removePrefix("http://").substringBefore("/").trim()
        }

        fun sanitizeJid(rawJid: String): String {
            val clean = rawJid.trim()
            if (!clean.contains("@")) return clean
            val user = clean.substringBefore("@").trim()
            val rest = clean.substringAfter("@")
            val res = if (rest.contains("/")) "/" + rest.substringAfter("/") else ""
            val dom = rest.substringBefore("/")
            val cleanDom = sanitizeDomain(dom)
            return "$user@$cleanDom$res"
        }

        fun fromAccount(account: XmppAccount, password: String = ""): XmppCredentials {
            val cleanDom = sanitizeDomain(account.domain)
            val cleanHost = sanitizeHost(account.host)
            val cleanJid = sanitizeJid(account.jid)
            return XmppCredentials(
                jid = cleanJid,
                username = account.username,
                domain = cleanDom,
                password = password,
                host = cleanHost,
                port = account.port,
                resource = "InChat-Android",
                nickname = account.nickname,
                useTls = account.useTls
            )
        }
    }
}

/**
 * Manager class responsible for initializing, establishing, and managing XMPP connections
 * and authentication using the Smack library.
 */
class XmppConnectionManager(
    initialCredentials: XmppCredentials = XmppCredentials()
) {
    init {
        try {
            SmackConfiguration.DEBUG = com.ndregil.inchat.BuildConfig.DEBUG
        } catch (e: Exception) {
            Log.w(TAG, "Failed setting SmackConfiguration.DEBUG: ${e.message}")
        }
        configureSmackIdentityAndCaps()
    }

    private fun configureSmackIdentityAndCaps() {
        try {
            org.jivesoftware.smackx.disco.ServiceDiscoveryManager.setDefaultIdentity(
                org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("client", "InChat", "phone")
            )
            org.jivesoftware.smackx.caps.EntityCapsManager.setDefaultEntityNode("http://ndregil.inchat")
            VersionManager.setAutoAppendSmackVersion(false)
        } catch (e: Exception) {
            Log.w(TAG, "Failed setting Smack default identity/caps node: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "XmppConnectionManager"
        private const val DEFAULT_CONNECT_TIMEOUT_MS = 30000
        private const val DEFAULT_PING_INTERVAL_SECONDS = 45

        fun sanitizeDomain(rawDomain: String): String = XmppCredentials.sanitizeDomain(rawDomain)
        fun suggestDomainCorrection(rawDomain: String): String? = XmppCredentials.suggestDomainCorrection(rawDomain)
        fun sanitizeHost(rawHost: String, cleanDomain: String = ""): String = XmppCredentials.sanitizeHost(rawHost, cleanDomain)
        fun sanitizeJid(rawJid: String): String = XmppCredentials.sanitizeJid(rawJid)
    }

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _credentials = MutableStateFlow(initialCredentials)
    val credentials: StateFlow<XmppCredentials> = _credentials.asStateFlow()
    val currentCredentials: XmppCredentials get() = _credentials.value

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _stanzaLogs = MutableStateFlow<List<StanzaLog>>(emptyList())
    val stanzaLogs: StateFlow<List<StanzaLog>> = _stanzaLogs.asStateFlow()

    @Volatile
    private var tcpConnection: XMPPTCPConnection? = null

    @Volatile
    private var mucManager: MultiUserChatManager? = null

    @Volatile
    private var chatManager: org.jivesoftware.smack.chat2.ChatManager? = null

    @Volatile
    private var connectInProgress: Boolean = false

    @Volatile
    private var isSmackReconnecting: Boolean = false

    @Volatile
    private var smackReconnectStartedAtMs: Long = 0L

    @Volatile
    private var activePingFailedListener: org.jivesoftware.smackx.ping.PingFailedListener? = null

    var onBeforeConnectPrepared: ((XMPPTCPConnection) -> Unit)? = null
    var onSessionStarted: ((XMPPTCPConnection) -> Unit)? = null
    var onSessionReset: (() -> Unit)? = null
    var onReconnectedAuthenticated: ((XMPPTCPConnection, Boolean) -> Unit)? = null

    private val sessionResetListeners = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()

    fun addSessionResetListener(listener: () -> Unit) {
        if (!sessionResetListeners.contains(listener)) {
            sessionResetListeners.add(listener)
        }
    }

    fun removeSessionResetListener(listener: () -> Unit) {
        sessionResetListeners.remove(listener)
    }

    internal fun sessionResetListenerCount(): Int = sessionResetListeners.size

    private fun notifySessionResetListeners() {
        onSessionReset?.invoke()
        sessionResetListeners.forEach { listener ->
            runCatching { listener.invoke() }
        }
    }

    var onConnectionLostOrClosed: (() -> Unit)? = null

    private val smackConnectionListener = object : ConnectionListener {
        override fun connected(connection: XMPPConnection) {
            Log.d(TAG, "Smack: Connected to ${connection.host}:${connection.port}")
            if (connection.isAuthenticated) {
                _connectionStatus.value = ConnectionStatus.CONNECTED
            } else {
                _connectionStatus.value = ConnectionStatus.AUTHENTICATING
            }
        }

        override fun authenticated(connection: XMPPConnection, resumed: Boolean) {
            Log.i(TAG, "Smack: Authenticated as ${connection.user} (resumed=$resumed, connectInProgress=$connectInProgress)")
            isSmackReconnecting = false
            smackReconnectStartedAtMs = 0L
            if (connection.isAuthenticated) {
                _connectionStatus.value = ConnectionStatus.CONNECTED
                _lastError.value = null
            }
            if (!resumed && connection is XMPPTCPConnection) {
                Log.i(TAG, "New XMPP session started (resumed=false); invoking onSessionStarted.")
                onSessionStarted?.invoke(connection)
            }
            if (!connectInProgress && connection is XMPPTCPConnection) {
                onReconnectedAuthenticated?.invoke(connection, resumed)
            }
        }

        override fun connectionClosed() {
            Log.d(TAG, "Smack: Connection closed normally")
            isSmackReconnecting = false
            smackReconnectStartedAtMs = 0L
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            onConnectionLostOrClosed?.invoke()
        }

        override fun connectionClosedOnError(e: Exception) {
            if (isTransientSocketDisconnect(e)) {
                Log.w(TAG, "Smack: Connection interrupted (${e.javaClass.simpleName}: ${e.message}); Smack ReconnectionManager will recover.")
                _lastError.value = "Koneksi terputus sementara, menyambung ulang..."
            } else {
                Log.e(TAG, "Smack: Connection closed on error: ${e.message}", e)
                _lastError.value = e.localizedMessage ?: "Connection closed with error"
                (tcpConnection)?.let { conn ->
                    try {
                        ReconnectionManager.getInstanceFor(conn).disableAutomaticReconnection()
                    } catch (re: Exception) {
                        Log.w(TAG, "Failed disabling ReconnectionManager on non-transient error: ${re.message}")
                    }
                }
            }
            _connectionStatus.value = ConnectionStatus.ERROR
            onConnectionLostOrClosed?.invoke()
        }
    }

    fun setCredentials(newCredentials: XmppCredentials) {
        _credentials.value = newCredentials
    }

    fun updateCredentialsFromAccount(account: XmppAccount, password: String = "") {
        _credentials.value = XmppCredentials.fromAccount(account, password)
    }

    fun clearCredentials() {
        _credentials.value = XmppCredentials()
    }

    fun isConnected(): Boolean = tcpConnection?.isConnected == true
    fun isAuthenticated(): Boolean = tcpConnection?.isAuthenticated == true
    fun getRawConnection(): XMPPTCPConnection? = tcpConnection
    fun isStreamResumptionPossible(): Boolean {
        val conn = tcpConnection ?: return false
        return try {
            conn.isSmResumptionPossible || conn.isDisconnectedButSmResumptionPossible
        } catch (e: Exception) {
            Log.w(TAG, "Unable to inspect SM resumption state: ${e.message}")
            false
        }
    }

    fun getMultiUserChatManager(): MultiUserChatManager? {
        val conn = tcpConnection
        if (conn != null && conn.isAuthenticated) {
            if (mucManager == null) {
                mucManager = MultiUserChatManager.getInstanceFor(conn)
            }
            return mucManager
        }
        return null
    }

    fun getChatManager(): org.jivesoftware.smack.chat2.ChatManager? {
        val conn = tcpConnection
        if (conn != null && conn.isAuthenticated) {
            if (chatManager == null) {
                chatManager = org.jivesoftware.smack.chat2.ChatManager.getInstanceFor(conn)
            }
            return chatManager
        }
        return null
    }

    fun forceConnectionErrorAndShutdown(errorMessage: String = "Koneksi terputus (Probe ping gagal)") {
        val conn = tcpConnection
        val wasConnected = conn?.isConnected == true
        try {
            conn?.instantShutdown()
        } catch (e: Exception) {
            Log.w(TAG, "instantShutdown error during probe failure: ${e.message}")
        }
        _connectionStatus.value = ConnectionStatus.ERROR
        _lastError.value = errorMessage
        if (!wasConnected) {
            onConnectionLostOrClosed?.invoke()
        }
    }

    /**
     * Initializes Smack configuration and establishes TCP connection + login.
     * Implements XEP-0199 (XMPP Ping) and XEP-0184 (Message Delivery Receipts).
     */
    suspend fun connectAndLogin(
        overrideCredentials: XmppCredentials? = null
    ): Result<XMPPTCPConnection> = withContext(Dispatchers.IO) {
        if (overrideCredentials != null) {
            _credentials.value = overrideCredentials
        }
        val creds = _credentials.value

        val rawDomain = creds.domain.ifBlank { creds.jid.substringAfter("@", "").substringBefore("/") }
        val cleanDomain = sanitizeDomain(rawDomain)
        val cleanHost = sanitizeHost(creds.host)
        val username = creds.username.trim().ifBlank { creds.jid.substringBefore("@", "").trim() }
        val targetBareJid = if (username.isNotBlank() && cleanDomain.isNotBlank()) "$username@$cleanDomain" else ""

        val existingConn = tcpConnection
        if (existingConn != null && existingConn.isConnected && existingConn.isAuthenticated) {
            val activeBareJid = existingConn.user?.asEntityBareJidString()
                ?: existingConn.user?.asBareJid()?.toString()
                ?: ""
            val activeDomain = existingConn.xmppServiceDomain?.toString()
                ?: activeBareJid.substringAfter("@", "")
            val sameAccount = targetBareJid.isNotBlank() &&
                activeBareJid.equals(targetBareJid, ignoreCase = true)
            val sameDomain = cleanDomain.isNotBlank() &&
                activeDomain.equals(cleanDomain, ignoreCase = true)
            if (sameAccount && sameDomain) {
                Log.i(TAG, "Already connected and authenticated as $activeBareJid. Reusing active connection.")
                _connectionStatus.value = ConnectionStatus.CONNECTED
                return@withContext Result.success(existingConn)
            } else {
                Log.i(TAG, "Active connection ($activeBareJid on $activeDomain) differs from target ($targetBareJid); disconnecting old connection.")
                safeDisconnectInternal()
            }
        }

        if (username.isBlank()) {
            val err = IllegalArgumentException("Username tidak boleh kosong.")
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = err.message
            return@withContext Result.failure(err)
        }
        if (cleanDomain.isBlank()) {
            val err = IllegalArgumentException("Domain XMPP tidak boleh kosong.")
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = err.message
            return@withContext Result.failure(err)
        }
        if (creds.port == 5223 && !creds.useTls) {
            val msg = "Port 5223 membutuhkan Direct TLS. Aktifkan TLS atau gunakan port 5222."
            val err = IllegalArgumentException(msg)
            Log.w(TAG, msg)
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = msg
            return@withContext Result.failure(err)
        }

        val now = System.currentTimeMillis()
        val smackReconnectTimedOut = isSmackReconnecting &&
            smackReconnectStartedAtMs > 0L &&
            (now - smackReconnectStartedAtMs) > 60_000L
        if (smackReconnectTimedOut) {
            Log.w(
                TAG,
                "isSmackReconnecting has been true for >60s (${now - smackReconnectStartedAtMs}ms); clearing flag and bypassing connectAndLogin guard."
            )
            isSmackReconnecting = false
            smackReconnectStartedAtMs = 0L
        }

        val currentStatus = _connectionStatus.value
        val activeConnAfterCheck = tcpConnection
        if (!smackReconnectTimedOut && (connectInProgress ||
            ((currentStatus == ConnectionStatus.CONNECTING ||
                currentStatus == ConnectionStatus.AUTHENTICATING ||
                isSmackReconnecting) && activeConnAfterCheck != null && !activeConnAfterCheck.isAuthenticated))
        ) {
            Log.w(
                TAG,
                "connectAndLogin aborted: reconnect/connect already in progress (status=$currentStatus, connectInProgress=$connectInProgress, smackReconnecting=$isSmackReconnecting)."
            )
            return@withContext Result.failure(IllegalStateException("Reconnect sedang berjalan"))
        }

        var localConnection: XMPPTCPConnection? = null
        try {
            connectInProgress = true
            _connectionStatus.value = ConnectionStatus.CONNECTING
            _lastError.value = null

            safeDisconnectInternal()

            Log.i(TAG, "Initializing XMPP connection to ${cleanHost.ifBlank { "SRV($cleanDomain)" }}:${creds.port} (domain=$cleanDomain)")

            val domainJid = JidCreate.domainBareFrom(cleanDomain)
            val resource = creds.resource.ifBlank { "InChat" }
            // Smack 4.4.8 belum memiliki XMPPTCPConnectionConfiguration.Builder.setDirectTls (tersedia di Smack 4.5+).
            // Untuk Direct TLS (XEP-0368) di port 5223, enkripsi dilakukan langsung di level SSLSocket via setSocketFactory,
            // sehingga SecurityMode harus disabled agar Smack tidak mencoba negosiasi STARTTLS lagi di atas stream yang sudah terenkripsi.
            val isDirectTls = creds.useTls && creds.port == 5223
            val securityMode = when {
                isDirectTls -> ConnectionConfiguration.SecurityMode.disabled
                creds.useTls -> ConnectionConfiguration.SecurityMode.required
                else -> ConnectionConfiguration.SecurityMode.disabled
            }
            val socketFactory: javax.net.SocketFactory = if (isDirectTls) {
                createDirectTlsSocketFactory(cleanDomain, creds.port)
            } else {
                createKeepAliveSocketFactory()
            }

            val configBuilder = XMPPTCPConnectionConfiguration.builder()
                .setXmppDomain(domainJid)
                .setPort(creds.port)
                .setResource(Resourcepart.from(resource))
                .setConnectTimeout(DEFAULT_CONNECT_TIMEOUT_MS)
                .setSocketFactory(socketFactory)
                .setSecurityMode(securityMode)
                .setSendPresence(false)
                .setCompressionEnabled(false)

            if (cleanHost.isNotBlank() && !cleanHost.equals(cleanDomain, ignoreCase = true)) {
                configBuilder.setHost(cleanHost)
                try {
                    val address = InetAddress.getByName(cleanHost)
                    configBuilder.setHostAddress(address)
                } catch (e: Exception) {
                    Log.w(TAG, "DNS resolution warning: ${e.message}")
                }
            } else if (cleanHost.isNotBlank() && creds.port != 5222) {
                configBuilder.setHost(cleanHost)
            }

            configBuilder.setUsernameAndPassword(username, creds.password)

            configureSmackIdentityAndCaps()
            val configuration = configBuilder.build()
            val connection = XMPPTCPConnection(configuration)
            localConnection = connection

            // Enable Stream Management (XEP-0198) without Resumption:
            // Setiap reconnect harus menjadi sesi bersih agar presence, roster, dan room sinkron.
            connection.setUseStreamManagement(true)
            connection.setUseStreamManagementResumption(false)

            connection.addConnectionListener(smackConnectionListener)
            connection.addAsyncStanzaListener(
                org.jivesoftware.smack.StanzaListener { stanza ->
                    logStanza(
                        direction = StanzaDirection.INCOMING,
                        rawXml = stanza.toXML().toString(),
                        type = determineStanzaType(stanza)
                    )
                },
                org.jivesoftware.smack.filter.StanzaFilter { true }
            )
            connection.addStanzaSendingListener(
                org.jivesoftware.smack.StanzaListener { stanza ->
                    logStanza(
                        direction = StanzaDirection.OUTGOING,
                        rawXml = stanza.toXML().toString(),
                        type = determineStanzaType(stanza)
                    )
                },
                org.jivesoftware.smack.filter.StanzaFilter { true }
            )
            SmackConfiguration.setDefaultReplyTimeout(DEFAULT_CONNECT_TIMEOUT_MS)
            connection.replyTimeout = DEFAULT_CONNECT_TIMEOUT_MS.toLong()

            // Setup ReconnectionManager (enabled ONLY after login succeeds)
            val reconnectionManager = ReconnectionManager.getInstanceFor(connection)
            reconnectionManager.disableAutomaticReconnection()
            reconnectionManager.setReconnectionPolicy(ReconnectionManager.ReconnectionPolicy.FIXED_DELAY)
            reconnectionManager.setFixedDelay(5)
            reconnectionManager.addReconnectionListener(object : org.jivesoftware.smack.ReconnectionListener {
                override fun reconnectingIn(seconds: Int) {
                    isSmackReconnecting = true
                    if (smackReconnectStartedAtMs == 0L) {
                        smackReconnectStartedAtMs = System.currentTimeMillis()
                    }
                    if (seconds == 0) {
                        Log.i(TAG, "ReconnectionManager attempting reconnection now.")
                    }
                }

                override fun reconnectionFailed(e: Exception?) {
                    isSmackReconnecting = false
                    smackReconnectStartedAtMs = 0L
                    Log.w(TAG, "ReconnectionManager attempt failed: ${e?.message}")
                }
            })

            // Setup Entity Capabilities (XEP-0115) and Software Version (XEP-0092) BEFORE connecting
            try {
                val sdm = org.jivesoftware.smackx.disco.ServiceDiscoveryManager.getInstanceFor(connection)
                sdm.identity = org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("client", "InChat", "phone")
                sdm.addFeature("urn:xmpp:jingle:1")
                sdm.addFeature("urn:xmpp:jingle:apps:rtp:1")
                sdm.addFeature("urn:xmpp:jingle:apps:rtp:audio")
                sdm.addFeature("urn:xmpp:jingle:apps:rtp:video")
                sdm.addFeature("urn:xmpp:jingle:transports:ice-udp:1")
                sdm.addFeature("urn:xmpp:jingle-message:0")
                val capsManager = org.jivesoftware.smackx.caps.EntityCapsManager.getInstanceFor(connection)
                if (!capsManager.entityCapsEnabled()) {
                    capsManager.enableEntityCaps()
                }
            } catch (e: Exception) {
                Log.w(TAG, "EntityCapsManager setup failed: ${e.message}")
            }

            try {
                VersionManager.setAutoAppendSmackVersion(false)
                val versionManager = VersionManager.getInstanceFor(connection)
                versionManager.setVersion("InChat", com.ndregil.inchat.BuildConfig.VERSION_NAME, "Android ${Build.VERSION.RELEASE}")
            } catch (e: Exception) {
                Log.w(TAG, "VersionManager setup failed: ${e.message}")
            }

            try {
                onBeforeConnectPrepared?.invoke(connection)
            } catch (e: Exception) {
                Log.w(TAG, "onBeforeConnectPrepared warning: ${e.message}")
            }

            connection.connect()
            Log.i(TAG, "TCP connection established.")

            _connectionStatus.value = ConnectionStatus.AUTHENTICATING
            val resourcePart = Resourcepart.from(resource)
            if (creds.password.isNotBlank()) {
                connection.login(username, creds.password, resourcePart)
            } else {
                connection.login()
            }

            if (!connection.isAuthenticated) {
                throw IllegalStateException("Autentikasi gagal: koneksi belum terautentikasi.")
            }

            tcpConnection = connection
            mucManager = MultiUserChatManager.getInstanceFor(connection)
            chatManager = org.jivesoftware.smack.chat2.ChatManager.getInstanceFor(connection)

            // Enable automatic reconnection only after login has succeeded
            reconnectionManager.enableAutomaticReconnection()

            // Enable Message Carbons (XEP-0280)
            try {
                val carbonManager = org.jivesoftware.smackx.carbons.CarbonManager.getInstanceFor(connection)
                if (carbonManager.isSupportedByServer) {
                    carbonManager.enableCarbons()
                }
            } catch (e: Exception) {
                Log.w(TAG, "CarbonManager setup warning: ${e.message}")
            }

            // Enable XMPP Ping (XEP-0199) to keep-alive
            val pingManager = org.jivesoftware.smackx.ping.PingManager.getInstanceFor(connection)
            pingManager.pingInterval = DEFAULT_PING_INTERVAL_SECONDS
            activePingFailedListener?.let { oldListener ->
                try {
                    pingManager.unregisterPingFailedListener(oldListener)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed unregistering previous PingFailedListener: ${e.message}")
                }
            }
            val pingListener = org.jivesoftware.smackx.ping.PingFailedListener {
                if (tcpConnection !== connection) {
                    Log.d(TAG, "Ignoring PingFailedListener callback from stale connection.")
                    return@PingFailedListener
                }
                Log.w(TAG, "Ping failed! Shutting down dead socket so ReconnectionManager can recover.")
                val wasConnected = connection.isConnected
                try {
                    if (wasConnected) {
                        connection.instantShutdown()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "instantShutdown error after ping failure: ${e.message}")
                }
                if (!wasConnected) {
                    _connectionStatus.value = ConnectionStatus.ERROR
                    _lastError.value = "Koneksi terputus (Ping gagal)"
                }
            }
            activePingFailedListener = pingListener
            pingManager.registerPingFailedListener(pingListener)

            // Delivery Receipts (XEP-0184)
            val deliveryReceiptManager = org.jivesoftware.smackx.receipts.DeliveryReceiptManager.getInstanceFor(connection)
            deliveryReceiptManager.autoReceiptMode = org.jivesoftware.smackx.receipts.DeliveryReceiptManager.AutoReceiptMode.always
            deliveryReceiptManager.autoAddDeliveryReceiptRequests()

            _connectionStatus.value = ConnectionStatus.CONNECTED
            Result.success(connection)
        } catch (e: Exception) {
            val isTransient = isTransientSocketDisconnect(e)
            if (isTransient) {
                Log.w(TAG, "Connect/Login interrupted (network/transient): ${extractDeepestMessage(e)}")
            } else {
                Log.e(TAG, "Connect/Login failed: ${e.message}", e)
            }
            _connectionStatus.value = ConnectionStatus.ERROR
            val rawMsg = e.localizedMessage ?: "XMPP failure"
            val lowerMsg = rawMsg.lowercase(Locale.ROOT)
            val friendlyMsg = when {
                findCause<SmackException.SecurityRequiredByServerException>(e) != null ->
                    "Server mewajibkan TLS, aktifkan TLS."
                findCause<SmackException.SecurityRequiredByClientException>(e) != null ->
                    "Server tidak mendukung TLS."
                isTlsCertificateException(e) ->
                    "Koneksi TLS gagal: Sertifikat SSL server $cleanDomain tidak dipercaya atau tidak valid (${extractDeepestMessage(e)})."
                findCause<javax.net.ssl.SSLException>(e) != null ->
                    "Koneksi TLS gagal: ${extractDeepestMessage(e)}"
                e is SASLErrorException || lowerMsg.contains("not-authorized") ->
                    "Autentikasi gagal: Username atau password salah."
                lowerMsg.contains("enetunreach") || lowerMsg.contains("network is unreachable") ->
                    "Jaringan tidak terjangkau. Periksa koneksi internet Anda."
                lowerMsg.contains("unknownhost") || lowerMsg.contains("dns lookup exception") ->
                    "Server XMPP tidak ditemukan. Periksa koneksi internet atau nama domain."
                lowerMsg.contains("connection refused") ->
                    "Koneksi ditolak oleh server."
                lowerMsg.contains("timeout") || lowerMsg.contains("timed out") ->
                    "Batas waktu koneksi habis."
                else -> rawMsg
            }
            _lastError.value = friendlyMsg

            localConnection?.let { failedConn ->
                try {
                    ReconnectionManager.getInstanceFor(failedConn).disableAutomaticReconnection()
                } catch (re: Exception) {
                    Log.w(TAG, "Failed disabling ReconnectionManager on failed connection: ${re.message}")
                }
                try {
                    failedConn.removeConnectionListener(smackConnectionListener)
                    if (failedConn.isConnected) {
                        failedConn.disconnect()
                    } else {
                        failedConn.instantShutdown()
                    }
                } catch (de: Exception) {
                    Log.w(TAG, "Failed disconnecting local connection after error: ${de.message}")
                }
            }
            safeDisconnectInternal()
            Result.failure(e)
        } finally {
            connectInProgress = false
        }
    }

    suspend fun connect(): Result<XMPPTCPConnection> = connectAndLogin()

    suspend fun login(passwordOverride: String? = null): Result<Unit> {
        val updatedCreds = if (passwordOverride != null) {
            _credentials.value.copy(password = passwordOverride)
        } else {
            _credentials.value
        }
        return connectAndLogin(updatedCreds).map { }
    }

    suspend fun updatePresence(
        userPresence: UserPresence,
        statusMessage: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = tcpConnection
        if (conn == null || !conn.isAuthenticated) return@withContext Result.failure(IllegalStateException("Unauthenticated"))

        try {
            val mode = when (userPresence) {
                UserPresence.ONLINE -> Presence.Mode.available
                UserPresence.CHAT -> Presence.Mode.chat
                UserPresence.AWAY -> Presence.Mode.away
                UserPresence.XA -> Presence.Mode.xa
                UserPresence.DND -> Presence.Mode.dnd
                UserPresence.OFFLINE -> null
            }

            val presence = if (userPresence == UserPresence.OFFLINE) {
                PresenceBuilder.buildPresence().ofType(Presence.Type.unavailable).setStatus(statusMessage ?: "Offline").build()
            } else {
                val builder = PresenceBuilder.buildPresence().ofType(Presence.Type.available).setStatus(statusMessage ?: "Active")
                if (mode != null) builder.setMode(mode)
                val capsVer = try {
                    org.jivesoftware.smackx.caps.EntityCapsManager.getInstanceFor(conn)?.capsVersionAndHash
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to read EntityCaps version/hash: ${e.message}")
                    null
                }
                if (capsVer != null && !capsVer.version.isNullOrBlank() && !capsVer.hash.isNullOrBlank()) {
                    builder.overrideExtension(
                        org.jivesoftware.smackx.caps.packet.CapsExtension(
                            "http://ndregil.inchat",
                            capsVer.version,
                            capsVer.hash
                        )
                    )
                }
                builder.build()
            }

            conn.sendStanza(presence)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendUnavailablePresence() = withContext(Dispatchers.IO) {
        try {
            val conn = tcpConnection
            if (conn != null && conn.isAuthenticated) {
                val presence = PresenceBuilder.buildPresence().ofType(Presence.Type.unavailable).setStatus("Offline").build()
                conn.sendStanza(presence)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending unavailable presence: ${e.message}")
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        val hadConnection = tcpConnection != null
        sendUnavailablePresence()
        safeDisconnectInternal()
        if (!hadConnection) {
            notifySessionResetListeners()
        }
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
    }

    private fun isTransientSocketDisconnect(throwable: Throwable?): Boolean {
        var curr: Throwable? = throwable
        while (curr != null) {
            if (curr is java.net.SocketException ||
                curr is java.net.SocketTimeoutException ||
                curr is java.io.EOFException ||
                curr is java.net.UnknownHostException ||
                curr is java.net.NoRouteToHostException
            ) {
                return true
            }
            val msg = curr.message?.lowercase(Locale.ROOT) ?: ""
            if (msg.contains("software caused connection abort") ||
                msg.contains("connection reset") ||
                msg.contains("broken pipe") ||
                msg.contains("socket closed") ||
                msg.contains("read error") ||
                msg.contains("timed out") ||
                msg.contains("network is unreachable") ||
                msg.contains("enetunreach") ||
                msg.contains("ehostunreach") ||
                msg.contains("no route to host") ||
                msg.contains("multipleioexception") ||
                msg.contains("dns lookup exception") ||
                msg.contains("could not lookup the following endpoints")
            ) {
                return true
            }
            curr = curr.cause
        }
        return false
    }

    private fun createKeepAliveSocketFactory(): javax.net.SocketFactory {
        val defaultFactory = javax.net.SocketFactory.getDefault()
        return object : javax.net.SocketFactory() {
            private fun configure(socket: java.net.Socket): java.net.Socket {
                try {
                    socket.keepAlive = true
                    socket.tcpNoDelay = true
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to configure socket keepAlive/tcpNoDelay: ${e.message}")
                }
                return socket
            }

            override fun createSocket(): java.net.Socket = configure(defaultFactory.createSocket())
            override fun createSocket(host: String?, port: Int): java.net.Socket =
                configure(defaultFactory.createSocket(host, port))
            override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): java.net.Socket =
                configure(defaultFactory.createSocket(host, port, localHost, localPort))
            override fun createSocket(host: InetAddress?, port: Int): java.net.Socket =
                configure(defaultFactory.createSocket(host, port))
            override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): java.net.Socket =
                configure(defaultFactory.createSocket(address, port, localAddress, localPort))
        }
    }

    /**
     * Membuat SSLSocketFactory untuk Direct TLS (XEP-0368, port 5223) pada Smack 4.4.8:
     * - Memakai TrustManager default sistem (tidak pernah trust-all).
     * - Membungkus socket keep-alive (keepAlive = true, tcpNoDelay = true).
     * - Mengaktifkan verifikasi hostname terhadap domain XMPP (endpointIdentificationAlgorithm = "HTTPS" + HttpsURLConnection.getDefaultHostnameVerifier()).
     * - Mendukung pola Smack 4.4.8 (createSocket() lalu connect()) maupun createSocket(host, port).
     */
    private fun createDirectTlsSocketFactory(
        xmppDomain: String,
        defaultPort: Int = 5223
    ): javax.net.ssl.SSLSocketFactory {
        val tmf = javax.net.ssl.TrustManagerFactory.getInstance(
            javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm()
        ).apply {
            init(null as java.security.KeyStore?)
        }
        val sslContext = javax.net.ssl.SSLContext.getInstance("TLS").apply {
            init(null, tmf.trustManagers, null)
        }
        val delegateSslFactory = sslContext.socketFactory

        fun configureKeepAlive(socket: java.net.Socket) {
            try {
                socket.keepAlive = true
                socket.tcpNoDelay = true
            } catch (e: Exception) {
                Log.w(TAG, "Unable to configure Direct TLS socket keepAlive/tcpNoDelay: ${e.message}")
            }
        }

        fun configureAndVerifySslSocket(sslSocket: javax.net.ssl.SSLSocket) {
            configureKeepAlive(sslSocket)
            try {
                val params = sslSocket.sslParameters
                params.endpointIdentificationAlgorithm = "HTTPS"
                sslSocket.sslParameters = params
            } catch (e: Exception) {
                Log.w(TAG, "Unable to set endpointIdentificationAlgorithm on SSLSocket: ${e.message}")
            }
            sslSocket.startHandshake()
            val verified = javax.net.ssl.HttpsURLConnection
                .getDefaultHostnameVerifier()
                .verify(xmppDomain, sslSocket.session)
            if (!verified) {
                try {
                    sslSocket.close()
                } catch (ce: Exception) {
                    Log.w(TAG, "Failed closing unverified Direct TLS socket: ${ce.message}")
                }
                throw javax.net.ssl.SSLPeerUnverifiedException(
                    "Verifikasi hostname gagal untuk domain XMPP '$xmppDomain'"
                )
            }
        }

        fun connectDirectSsl(
            hostAddress: java.net.SocketAddress,
            localAddress: java.net.SocketAddress?,
            port: Int
        ): javax.net.ssl.SSLSocket {
            val raw = java.net.Socket()
            try {
                configureKeepAlive(raw)
                if (localAddress != null) {
                    raw.bind(localAddress)
                }
                raw.connect(hostAddress, DEFAULT_CONNECT_TIMEOUT_MS)
                val sslSocket = delegateSslFactory.createSocket(
                    raw,
                    xmppDomain,
                    port,
                    true
                ) as javax.net.ssl.SSLSocket
                configureAndVerifySslSocket(sslSocket)
                return sslSocket
            } catch (e: Exception) {
                try {
                    raw.close()
                } catch (ce: Exception) {
                    Log.w(TAG, "Failed closing raw socket after Direct TLS error: ${ce.message}")
                }
                throw e
            }
        }

        return object : javax.net.ssl.SSLSocketFactory() {
            override fun getDefaultCipherSuites(): Array<String> = delegateSslFactory.defaultCipherSuites
            override fun getSupportedCipherSuites(): Array<String> = delegateSslFactory.supportedCipherSuites

            // Smack 4.4.8 XMPPTCPConnection memanggil createSocket() tanpa argumen lalu socket.connect(endpoint, timeout)
            override fun createSocket(): java.net.Socket = object : java.net.Socket() {
                @Volatile
                private var activeSslSocket: javax.net.ssl.SSLSocket? = null
                @Volatile
                private var connectingRawSocket: java.net.Socket? = null
                @Volatile
                private var isClosedFlag: Boolean = false
                private var pendingSoTimeout: Int = 0
                private var pendingKeepAlive: Boolean = true
                private var pendingTcpNoDelay: Boolean = true

                private fun requireSsl(): javax.net.ssl.SSLSocket =
                    activeSslSocket ?: throw java.net.SocketException("Direct TLS socket is not connected")

                override fun connect(endpoint: java.net.SocketAddress?) {
                    connect(endpoint, 0)
                }

                override fun connect(endpoint: java.net.SocketAddress?, timeout: Int) {
                    if (isClosedFlag) throw java.net.SocketException("Socket is closed")
                    val inetEndpoint = endpoint as? java.net.InetSocketAddress
                        ?: throw IllegalArgumentException("Unsupported SocketAddress: $endpoint")
                    val raw = java.net.Socket()
                    connectingRawSocket = raw
                    try {
                        raw.keepAlive = pendingKeepAlive
                        raw.tcpNoDelay = pendingTcpNoDelay
                        if (pendingSoTimeout > 0) {
                            raw.soTimeout = pendingSoTimeout
                        }
                        raw.connect(inetEndpoint, timeout)
                        val targetPort = if (inetEndpoint.port > 0) inetEndpoint.port else defaultPort
                        val sslSocket = delegateSslFactory.createSocket(
                            raw,
                            xmppDomain,
                            targetPort,
                            true
                        ) as javax.net.ssl.SSLSocket
                        sslSocket.keepAlive = pendingKeepAlive
                        sslSocket.tcpNoDelay = pendingTcpNoDelay
                        if (pendingSoTimeout > 0) {
                            sslSocket.soTimeout = pendingSoTimeout
                        }
                        configureAndVerifySslSocket(sslSocket)
                        activeSslSocket = sslSocket
                    } catch (e: Exception) {
                        try {
                            raw.close()
                        } catch (ce: Exception) {
                            Log.w(TAG, "Failed closing raw socket during Direct TLS connect: ${ce.message}")
                        }
                        throw e
                    } finally {
                        connectingRawSocket = null
                    }
                }

                override fun getInputStream(): java.io.InputStream = requireSsl().inputStream
                override fun getOutputStream(): java.io.OutputStream = requireSsl().outputStream
                override fun setSoTimeout(timeout: Int) {
                    pendingSoTimeout = timeout
                    activeSslSocket?.soTimeout = timeout
                }
                override fun getSoTimeout(): Int = activeSslSocket?.soTimeout ?: pendingSoTimeout
                override fun setKeepAlive(on: Boolean) {
                    pendingKeepAlive = on
                    activeSslSocket?.keepAlive = on
                }
                override fun getKeepAlive(): Boolean = activeSslSocket?.keepAlive ?: pendingKeepAlive
                override fun setTcpNoDelay(on: Boolean) {
                    pendingTcpNoDelay = on
                    activeSslSocket?.tcpNoDelay = on
                }
                override fun getTcpNoDelay(): Boolean = activeSslSocket?.tcpNoDelay ?: pendingTcpNoDelay
                override fun isConnected(): Boolean = activeSslSocket?.isConnected == true
                override fun isClosed(): Boolean = isClosedFlag || (activeSslSocket?.isClosed == true)
                override fun isBound(): Boolean = activeSslSocket?.isBound ?: false
                override fun getInetAddress(): InetAddress? = activeSslSocket?.inetAddress
                override fun getLocalAddress(): InetAddress = activeSslSocket?.localAddress ?: InetAddress.getLoopbackAddress()
                override fun getPort(): Int = activeSslSocket?.port ?: 0
                override fun getLocalPort(): Int = activeSslSocket?.localPort ?: -1
                override fun getRemoteSocketAddress(): java.net.SocketAddress? = activeSslSocket?.remoteSocketAddress
                override fun getLocalSocketAddress(): java.net.SocketAddress? = activeSslSocket?.localSocketAddress
                override fun shutdownInput() {
                    requireSsl().shutdownInput()
                }
                override fun shutdownOutput() {
                    requireSsl().shutdownOutput()
                }
                override fun isInputShutdown(): Boolean = activeSslSocket?.isInputShutdown ?: false
                override fun isOutputShutdown(): Boolean = activeSslSocket?.isOutputShutdown ?: false
                override fun close() {
                    isClosedFlag = true
                    try {
                        connectingRawSocket?.close()
                    } catch (ce: Exception) {
                        Log.w(TAG, "Error closing connecting raw socket: ${ce.message}")
                    }
                    activeSslSocket?.close()
                }
            }

            override fun createSocket(s: java.net.Socket?, host: String?, port: Int, autoClose: Boolean): java.net.Socket {
                val baseSocket = s ?: throw IllegalArgumentException("Socket cannot be null")
                configureKeepAlive(baseSocket)
                val sslSocket = delegateSslFactory.createSocket(
                    baseSocket,
                    xmppDomain,
                    port,
                    autoClose
                ) as javax.net.ssl.SSLSocket
                configureAndVerifySslSocket(sslSocket)
                return sslSocket
            }

            override fun createSocket(host: String?, port: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(host ?: xmppDomain, port),
                    null,
                    port
                )

            override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(host ?: xmppDomain, port),
                    localHost?.let { java.net.InetSocketAddress(it, localPort) },
                    port
                )

            override fun createSocket(host: InetAddress?, port: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(host ?: InetAddress.getByName(xmppDomain), port),
                    null,
                    port
                )

            override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(address ?: InetAddress.getByName(xmppDomain), port),
                    localAddress?.let { java.net.InetSocketAddress(it, localPort) },
                    port
                )
        }
    }

    private inline fun <reified T : Throwable> findCause(throwable: Throwable?): T? {
        var curr: Throwable? = throwable
        while (curr != null) {
            if (curr is T) return curr
            curr = curr.cause
        }
        return null
    }

    private fun isTlsCertificateException(throwable: Throwable?): Boolean {
        var curr: Throwable? = throwable
        while (curr != null) {
            if (curr is javax.net.ssl.SSLHandshakeException ||
                curr is javax.net.ssl.SSLPeerUnverifiedException ||
                curr is java.security.cert.CertificateException ||
                curr is java.security.cert.CertPathValidatorException ||
                curr is java.security.cert.CertPathBuilderException
            ) {
                return true
            }
            val msg = curr.message?.lowercase(Locale.ROOT) ?: ""
            if (msg.contains("certpath") ||
                msg.contains("trust anchor") ||
                msg.contains("pkix") ||
                msg.contains("certificateexpired") ||
                msg.contains("certificate not yet valid") ||
                msg.contains("unacceptable certificate")
            ) {
                return true
            }
            curr = curr.cause
        }
        return false
    }

    private fun mapRegistrationTlsOrSecurityError(
        e: Throwable,
        hostLabel: String,
        cleanDomain: String
    ): Throwable {
        findCause<SmackException.SecurityRequiredByServerException>(e)?.let {
            return Exception("Server mewajibkan TLS, aktifkan TLS.", e)
        }
        findCause<SmackException.SecurityRequiredByClientException>(e)?.let {
            return RegistrationTlsException("Server tidak mendukung TLS (${extractDeepestMessage(it)}).")
        }
        if (isTlsCertificateException(e)) {
            return RegistrationTlsException(
                "Koneksi TLS ke $hostLabel gagal karena sertifikat SSL server tidak dipercaya atau tidak cocok dengan domain $cleanDomain (${extractDeepestMessage(e)})."
            )
        }
        if (findCause<javax.net.ssl.SSLException>(e) != null) {
            return RegistrationTlsException(
                "Koneksi TLS ke $hostLabel gagal (${extractDeepestMessage(e)})."
            )
        }
        return e
    }

    private fun extractDeepestMessage(throwable: Throwable?): String {
        var curr = throwable
        var best = throwable?.localizedMessage ?: throwable?.message ?: "Unknown error"
        while (curr != null) {
            val m = curr.localizedMessage ?: curr.message
            if (!m.isNullOrBlank()) best = m
            curr = curr.cause
        }
        return best
    }

    private fun openRegistrationConnection(
        cleanDomain: String,
        explicitHost: String,
        port: Int,
        useTls: Boolean
    ): XMPPTCPConnection {
        if (port == 5223 && !useTls) {
            throw IllegalArgumentException(
                "Port 5223 membutuhkan Direct TLS. Aktifkan TLS atau gunakan port 5222."
            )
        }

        val domainJid = JidCreate.domainBareFrom(cleanDomain)
        // Jalur Direct TLS (port 5223) sudah mengenkripsi di level SSLSocket, sehingga SecurityMode.disabled digunakan agar tidak memicu STARTTLS
        val isDirectTls = useTls && port == 5223
        val securityMode = when {
            isDirectTls -> ConnectionConfiguration.SecurityMode.disabled
            useTls -> ConnectionConfiguration.SecurityMode.required
            else -> ConnectionConfiguration.SecurityMode.disabled
        }
        val socketFactory: javax.net.SocketFactory = if (isDirectTls) {
            createDirectTlsSocketFactory(cleanDomain, port)
        } else {
            createKeepAliveSocketFactory()
        }

        fun buildConn(forceHost: String?): XMPPTCPConnection {
            val builder = XMPPTCPConnectionConfiguration.builder()
                .setXmppDomain(domainJid)
                .setPort(port)
                .setConnectTimeout(DEFAULT_CONNECT_TIMEOUT_MS)
                .setSocketFactory(socketFactory)
                .setSecurityMode(securityMode)
            if (!forceHost.isNullOrBlank()) {
                builder.setHost(forceHost)
            }
            val conn = XMPPTCPConnection(builder.build())
            conn.replyTimeout = DEFAULT_CONNECT_TIMEOUT_MS.toLong()
            return conn
        }

        val effectiveHost = sanitizeHost(explicitHost)
        if (effectiveHost.isNotBlank()) {
            val conn = buildConn(effectiveHost)
            try {
                conn.connect()
                return conn
            } catch (e: Exception) {
                try {
                    conn.disconnect()
                } catch (de: Exception) {
                    Log.w(TAG, "Failed disconnecting registration connection ($effectiveHost): ${de.message}")
                }
                throw mapRegistrationTlsOrSecurityError(e, effectiveHost, cleanDomain)
            }
        }

        // No explicit host -> let Smack perform DNS SRV (_xmpp-client._tcp.<domain>) lookup first
        val srvConn = buildConn(null)
        return try {
            Log.d(TAG, "Connecting to $cleanDomain using DNS SRV (port=$port, tls=$useTls)")
            srvConn.connect()
            srvConn
        } catch (e: Exception) {
            try {
                srvConn.disconnect()
            } catch (de: Exception) {
                Log.w(TAG, "Failed disconnecting SRV registration connection: ${de.message}")
            }
            val mappedSrv = mapRegistrationTlsOrSecurityError(e, cleanDomain, cleanDomain)
            if (mappedSrv !== e) {
                throw mappedSrv
            }
            // Fallback to direct domain host if SRV failed due to Android DNS/host resolution
            Log.w(TAG, "SRV connect to $cleanDomain failed (${e.message}), trying direct host fallback")
            val directConn = buildConn(cleanDomain)
            try {
                directConn.connect()
                directConn
            } catch (e2: Exception) {
                try {
                    directConn.disconnect()
                } catch (de2: Exception) {
                    Log.w(TAG, "Failed disconnecting direct registration connection: ${de2.message}")
                }
                throw mapRegistrationTlsOrSecurityError(e2, cleanDomain, cleanDomain)
            }
        }
    }

    private fun extractOobUrl(xml: String): String? {
        if (xml.isBlank()) return null
        val oobMatch = Regex(
            """<x[^>]*xmlns=['"]jabber:x:oob['"][^>]*>.*?<url[^>]*>(https?://[^<\s]+)</url>.*?</x>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(xml)
        return oobMatch?.groupValues?.get(1)?.trim()
    }

    private fun extractWebUrl(xml: String, fallbackText: String? = null): String? {
        // 1. Formal jabber:x:oob
        val oob = extractOobUrl(xml)
        if (!oob.isNullOrBlank()) return oob

        // 2. Any explicit <url> tag in XML
        val urlTag = Regex(
            """<url[^>]*>(https?://[^<\s]+)</url>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(xml)?.groupValues?.get(1)?.trim()
        if (!urlTag.isNullOrBlank()) {
            return urlTag.trimEnd('.', ',', ';', ':', ')', ']', '>')
        }

        // 3. Any http/https link in fallback descriptive text / instructions / error message
        val urlRegex = Regex("""https?://[^\s<>"')]+""", RegexOption.IGNORE_CASE)
        val textUrl = fallbackText?.let { urlRegex.find(it)?.value }
        if (!textUrl.isNullOrBlank()) {
            return textUrl.trim().trimEnd('.', ',', ';', ':', ')', ']', '>')
        }

        // 4. Any http/https link anywhere in the stanza XML
        val xmlUrl = urlRegex.find(xml)?.value
        if (!xmlUrl.isNullOrBlank()) {
            return xmlUrl.trim().trimEnd('.', ',', ';', ':', ')', ']', '>')
        }

        return null
    }

    private fun extractCaptchaMediaUrl(xml: String): String? {
        if (xml.isBlank()) return null
        val mediaBlocks = Regex(
            """<media[^>]*xmlns=['"]urn:xmpp:media-elements['"][^>]*>(.*?)</media>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(xml)
        for (block in mediaBlocks) {
            val inner = block.groupValues[1]
            val uriMatch = Regex(
                """<uri[^>]*>(https?://[^<\s]+)</uri>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).find(inner)
            if (uriMatch != null) {
                return uriMatch.groupValues[1].trim()
            }
        }
        return null
    }

    private fun extractFormFieldOptions(fieldXml: String): List<Pair<String, String>> {
        val options = mutableListOf<Pair<String, String>>()
        val optionRegex = Regex(
            """<option(?:\s+label=['"]([^'"]*)['"])?[^>]*>\s*<value[^>]*>([^<]*)</value>\s*</option>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        for (match in optionRegex.findAll(fieldXml)) {
            val label = match.groupValues[1].trim()
            val value = match.groupValues[2].trim()
            if (value.isNotBlank()) {
                options.add((label.ifBlank { value }) to value)
            }
        }
        return options
    }

    private fun extractInstructionsFromXml(xml: String): String? {
        val m = Regex(
            """<instructions[^>]*>(.*?)</instructions>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(xml) ?: return null
        return m.groupValues[1].trim().takeIf { it.isNotBlank() }
    }

    private fun mapRegistrationError(
        e: XMPPException.XMPPErrorException,
        cleanDomain: String,
        cleanUser: String
    ): Exception {
        val stanzaErr = e.stanzaError
        val errXml = stanzaErr?.toXML()?.toString() ?: ""
        val desc = stanzaErr?.descriptiveText?.trim()?.takeIf { it.isNotBlank() }
            ?: extractInstructionsFromXml(errXml)
            ?: e.message?.trim()?.takeIf { it.isNotBlank() }
        val webUrl = extractWebUrl(errXml, desc)
        val condition = stanzaErr?.condition

        // If username is taken, always report conflict directly
        if (condition == StanzaError.Condition.conflict) {
            return Exception("Username '$cleanUser' sudah digunakan di $cleanDomain. Silakan pilih username lain.", e)
        }

        // If server provided a web registration URL or redirected registration to web
        if (!webUrl.isNullOrBlank()) {
            return WebRegistrationRequiredException(
                domain = cleanDomain,
                registrationUrl = webUrl,
                instructions = desc ?: "Server $cleanDomain mengalihkan pendaftaran ke halaman web."
            )
        }

        val suffix = if (!desc.isNullOrBlank()) " ($desc)" else ""
        return when (condition) {
            StanzaError.Condition.not_allowed,
            StanzaError.Condition.service_unavailable,
            StanzaError.Condition.feature_not_implemented ->
                RegistrationNotAllowedException(
                    "Server $cleanDomain menolak pendaftaran langsung (In-Band Registration tidak tersedia)$suffix."
                )
            StanzaError.Condition.bad_request ->
                Exception("Server $cleanDomain menolak format form pendaftaran (bad-request)$suffix.", e)
            StanzaError.Condition.not_acceptable ->
                Exception("Data atau pendaftaran ditolak oleh server $cleanDomain (not-acceptable)$suffix.", e)
            StanzaError.Condition.resource_constraint ->
                Exception("Terlalu banyak percobaan pendaftaran ke $cleanDomain. Silakan tunggu sebentar lalu coba lagi.", e)
            StanzaError.Condition.forbidden,
            StanzaError.Condition.policy_violation ->
                Exception("Pendaftaran ditolak oleh kebijakan server $cleanDomain$suffix.", e)
            else ->
                Exception("Gagal mendaftar di $cleanDomain$suffix: ${stanzaErr?.condition ?: e.localizedMessage}", e)
        }
    }

    private fun buildChallengeFromDataForm(
        dataForm: DataForm,
        responseXml: String,
        instructions: String?,
        oobUrl: String?,
        domain: String,
        username: String,
        password: String,
        host: String,
        port: Int,
        nickname: String,
        email: String,
        useTls: Boolean
    ): Triple<CaptchaChallengeData, Boolean, Boolean> {
        val formType = dataForm.formType?.toString()?.trim()?.takeIf { it.isNotBlank() }
            ?: "jabber:iq:register"
        val hiddenFields = linkedMapOf<String, String>()
        val dynamicFields = mutableListOf<RegistrationFormField>()
        var captchaVar = ""
        var hasCaptcha = false
        var hasAccountCoreFields = false
        var needsPrompt = false

        val bobBytes = XmppBobManager.extractBytesFromStanza(responseXml)
        val mediaImageUrl = extractCaptchaMediaUrl(responseXml)

        val fixedTexts = mutableListOf<String>()
        for (field in dataForm.fields) {
            val rawVar = field.variable?.trim().orEmpty()
            val vLower = rawVar.lowercase(Locale.ROOT)
            val typeStr = field.type?.toString()?.lowercase(Locale.ROOT).orEmpty()
            val fieldXml = try {
                field.toXML(XmlEnvironment.EMPTY).toString()
            } catch (e: Exception) {
                Log.w(TAG, "Failed converting DataForm field $rawVar to XML: ${e.message}")
                ""
            }
            val fieldHasMedia = fieldXml.contains("urn:xmpp:media-elements", ignoreCase = true) ||
                fieldXml.contains("cid:", ignoreCase = true)
            val defaultVal = field.firstValue?.toString()?.trim().orEmpty()

            if (rawVar == "FORM_TYPE") continue

            if (typeStr == "fixed") {
                if (defaultVal.isNotBlank()) fixedTexts.add(defaultVal)
                continue
            }

            if (typeStr == "hidden") {
                if (rawVar.isNotBlank()) {
                    hiddenFields[rawVar] = defaultVal
                }
                continue
            }

            if (vLower == "username" || vLower == "password") {
                hasAccountCoreFields = true
            }

            val isCaptchaField = fieldHasMedia ||
                vLower == "ocr" ||
                vLower == "captcha" ||
                vLower == "captcha_reply" ||
                vLower == "audio_recog" ||
                (vLower == "challenge" && (formType.equals("urn:xmpp:captcha", ignoreCase = true) || bobBytes != null || !mediaImageUrl.isNullOrBlank()))

            if (isCaptchaField && rawVar.isNotBlank()) {
                captchaVar = rawVar
                hasCaptcha = true
                needsPrompt = true
                continue
            }

            val prefilled = when (vLower) {
                "username" -> username
                "password" -> password
                "email" -> email.ifBlank { defaultVal }
                "name", "nick", "nickname" -> nickname.ifBlank { defaultVal }
                else -> defaultVal
            }

            // Determine whether user input is still needed
            val isAutoFilled = when (vLower) {
                "username" -> username.isNotBlank()
                "password" -> password.isNotBlank()
                "email" -> email.isNotBlank() || !field.isRequired
                "name", "nick", "nickname" -> nickname.isNotBlank() || !field.isRequired
                else -> false
            }

            val fieldType = when (typeStr) {
                "text-private" -> RegistrationFieldType.PASSWORD
                "boolean" -> RegistrationFieldType.BOOLEAN
                "list-single" -> RegistrationFieldType.LIST_SINGLE
                else -> RegistrationFieldType.TEXT
            }

            val options = if (fieldType == RegistrationFieldType.LIST_SINGLE) {
                extractFormFieldOptions(fieldXml)
            } else emptyList()

            if (rawVar.isNotBlank() && vLower != "username" && vLower != "password") {
                val label = field.label?.trim()?.takeIf { it.isNotBlank() } ?: rawVar
                dynamicFields.add(
                    RegistrationFormField(
                        variable = rawVar,
                        label = label,
                        type = fieldType,
                        isRequired = field.isRequired,
                        defaultValue = prefilled,
                        options = options
                    )
                )
                if (!isAutoFilled || field.isRequired && prefilled.isBlank() || fieldType == RegistrationFieldType.BOOLEAN) {
                    needsPrompt = true
                }
            }
        }

        if (bobBytes != null || !mediaImageUrl.isNullOrBlank() || formType.equals("urn:xmpp:captcha", ignoreCase = true)) {
            hasCaptcha = true
            if (captchaVar.isBlank()) captchaVar = "ocr"
            needsPrompt = true
        }

        val combinedInstructions = listOfNotNull(
            instructions?.takeIf { it.isNotBlank() },
            fixedTexts.joinToString("\n").takeIf { it.isNotBlank() }
        ).joinToString("\n\n").takeIf { it.isNotBlank() }

        val challenge = CaptchaChallengeData(
            domain = domain,
            username = username,
            password = password,
            host = host,
            port = port,
            email = email,
            nickname = nickname,
            useTls = useTls,
            challengeVar = captchaVar,
            captchaImageBytes = bobBytes,
            captchaImageUrl = mediaImageUrl,
            formType = formType,
            instructions = combinedInstructions,
            hiddenFields = hiddenFields,
            formFields = dynamicFields,
            usesDataForm = true,
            oobUrl = oobUrl
        )
        return Triple(challenge, needsPrompt, hasAccountCoreFields || hasCaptcha || dynamicFields.isNotEmpty())
    }

    private fun buildDataFormSubmitIq(
        domain: String,
        formType: String,
        hiddenFields: Map<String, String>,
        values: Map<String, String>
    ): Registration {
        val submitReg = Registration()
        submitReg.type = IQ.Type.set
        submitReg.to = JidCreate.domainBareFrom(domain)

        val formBuilder = DataForm.builder(DataForm.Type.submit)
        val addedKeys = HashSet<String>()

        formBuilder.addField(
            org.jivesoftware.smackx.xdata.FormField.builder("FORM_TYPE")
                .setValue(formType.ifBlank { "jabber:iq:register" })
                .build()
        )
        addedKeys.add("FORM_TYPE")

        for ((k, v) in hiddenFields) {
            if (k.isNotBlank() && addedKeys.add(k)) {
                formBuilder.addField(
                    org.jivesoftware.smackx.xdata.FormField.builder(k).setValue(v).build()
                )
            }
        }

        for ((k, v) in values) {
            if (k.isNotBlank() && addedKeys.add(k)) {
                formBuilder.addField(
                    org.jivesoftware.smackx.xdata.FormField.builder(k).setValue(v).build()
                )
            }
        }

        submitReg.addExtension(formBuilder.build())
        return submitReg
    }

    private fun sendRegistrationIq(
        connection: XMPPTCPConnection,
        iq: IQ
    ): org.jivesoftware.smack.packet.Stanza {
        if (!iq.hasStanzaIdSet()) {
            iq.stanzaId = java.util.UUID.randomUUID().toString()
        }
        val collector = connection.createStanzaCollectorAndSend(
            StanzaIdFilter(iq.stanzaId),
            iq
        )
        return try {
            collector.nextResultOrThrow<org.jivesoftware.smack.packet.Stanza>()
        } finally {
            collector.cancel()
        }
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
    ): Result<String> = withContext(Dispatchers.IO) {
        var tempConnection: XMPPTCPConnection? = null
        val cleanDomain = sanitizeDomain(domain)
        val cleanUser = username.trim()
        val explicitHost = sanitizeHost(host)

        try {
            tempConnection = openRegistrationConnection(cleanDomain, explicitHost, port, useTls)

            // Query XEP-0077 Registration GET directly so we preserve DataForm, OOB URL, and BoB CAPTCHA
            val registrationIQ = Registration().apply {
                type = IQ.Type.get
                to = JidCreate.domainBareFrom(cleanDomain)
            }

            val response = try {
                sendRegistrationIq(tempConnection, registrationIQ)
            } catch (e: XMPPException.XMPPErrorException) {
                throw mapRegistrationError(e, cleanDomain, cleanUser)
            }

            val responseXml = response.toXML().toString()
            Log.d(TAG, "Registration GET response stanza XML: $responseXml")

            val regResponse = response as? Registration
            val instructions = regResponse?.instructions?.trim()?.takeIf { it.isNotBlank() }
                ?: extractInstructionsFromXml(responseXml)
            val oobUrl = extractWebUrl(responseXml, instructions)
            val dataForm = DataForm.from(response)

            if (dataForm != null) {
                val (challenge, needsPrompt, hasInBandFields) = buildChallengeFromDataForm(
                    dataForm = dataForm,
                    responseXml = responseXml,
                    instructions = instructions,
                    oobUrl = oobUrl,
                    domain = cleanDomain,
                    username = cleanUser,
                    password = password,
                    host = explicitHost,
                    port = port,
                    nickname = nickname.trim(),
                    email = email.trim(),
                    useTls = useTls
                )

                if (!hasInBandFields && !oobUrl.isNullOrBlank()) {
                    throw WebRegistrationRequiredException(cleanDomain, oobUrl, instructions)
                }

                if (needsPrompt) {
                    throw CaptchaRequiredException(challenge)
                }

                // Server uses DataForm with no missing required fields & no CAPTCHA -> submit pure DataForm
                val submitValues = linkedMapOf<String, String>()
                val formFieldVars = dataForm.fields.mapNotNull { it.variable?.trim() }.toSet()
                if (formFieldVars.any { it.equals("username", ignoreCase = true) }) {
                    val key = formFieldVars.first { it.equals("username", ignoreCase = true) }
                    submitValues[key] = cleanUser
                } else {
                    submitValues["username"] = cleanUser
                }
                if (formFieldVars.any { it.equals("password", ignoreCase = true) }) {
                    val key = formFieldVars.first { it.equals("password", ignoreCase = true) }
                    submitValues[key] = password
                } else {
                    submitValues["password"] = password
                }
                if (email.isNotBlank()) {
                    formFieldVars.firstOrNull { it.equals("email", ignoreCase = true) }?.let {
                        submitValues[it] = email.trim()
                    }
                }
                if (nickname.isNotBlank()) {
                    formFieldVars.firstOrNull {
                        it.equals("name", ignoreCase = true) ||
                            it.equals("nick", ignoreCase = true) ||
                            it.equals("nickname", ignoreCase = true)
                    }?.let {
                        submitValues[it] = nickname.trim()
                    }
                }

                val submitIq = buildDataFormSubmitIq(
                    domain = cleanDomain,
                    formType = challenge.formType,
                    hiddenFields = challenge.hiddenFields,
                    values = submitValues
                )
                try {
                    sendRegistrationIq(tempConnection, submitIq)
                } catch (e: XMPPException.XMPPErrorException) {
                    val errXml = e.stanzaError?.toXML()?.toString() ?: ""
                    val errForm = e.stanzaError?.getExtension<org.jivesoftware.smack.packet.ExtensionElement>("x", "jabber:x:data") as? DataForm
                    val errBob = XmppBobManager.extractBytesFromStanza(errXml)
                    val errDesc = extractInstructionsFromXml(errXml) ?: e.stanzaError?.descriptiveText
                    val errOob = extractWebUrl(errXml, errDesc)
                    if (errForm != null) {
                        val (errChallenge, errPrompt, _) = buildChallengeFromDataForm(
                            dataForm = errForm,
                            responseXml = errXml,
                            instructions = errDesc,
                            oobUrl = errOob,
                            domain = cleanDomain,
                            username = cleanUser,
                            password = password,
                            host = explicitHost,
                            port = port,
                            nickname = nickname.trim(),
                            email = email.trim(),
                            useTls = useTls
                        )
                        if (errPrompt || errBob != null) {
                            throw CaptchaRequiredException(errChallenge)
                        }
                    }
                    throw mapRegistrationError(e, cleanDomain, cleanUser)
                }
            } else {
                // Legacy XEP-0077 attribute-based registration (no DataForm)
                val requestedAttrs = regResponse?.attributes?.keys ?: emptySet()
                val bobBytes = XmppBobManager.extractBytesFromStanza(responseXml)

                if (requestedAttrs.isEmpty() && !oobUrl.isNullOrBlank() && bobBytes == null) {
                    throw WebRegistrationRequiredException(cleanDomain, oobUrl, instructions)
                }

                if (bobBytes != null) {
                    val challenge = CaptchaChallengeData(
                        domain = cleanDomain,
                        username = cleanUser,
                        password = password,
                        host = explicitHost,
                        port = port,
                        email = email.trim(),
                        nickname = nickname.trim(),
                        useTls = useTls,
                        challengeVar = "ocr",
                        captchaImageBytes = bobBytes,
                        instructions = instructions,
                        usesDataForm = false,
                        oobUrl = oobUrl
                    )
                    throw CaptchaRequiredException(challenge)
                }

                val attributes = linkedMapOf<String, String>()
                attributes["username"] = cleanUser
                attributes["password"] = password
                if (email.isNotBlank() && (requestedAttrs.isEmpty() || requestedAttrs.any { it.equals("email", ignoreCase = true) })) {
                    attributes["email"] = email.trim()
                }
                if (nickname.isNotBlank() && requestedAttrs.any { it.equals("name", ignoreCase = true) }) {
                    attributes["name"] = nickname.trim()
                }

                val submitLegacy = Registration(attributes).apply {
                    type = IQ.Type.set
                    to = JidCreate.domainBareFrom(cleanDomain)
                }

                try {
                    sendRegistrationIq(tempConnection, submitLegacy)
                } catch (e: XMPPException.XMPPErrorException) {
                    val errXml = e.stanzaError?.toXML()?.toString() ?: ""
                    val errBobBytes = XmppBobManager.extractBytesFromStanza(errXml)
                    val errForm = e.stanzaError?.getExtension<org.jivesoftware.smack.packet.ExtensionElement>("x", "jabber:x:data") as? DataForm
                    val errDesc = extractInstructionsFromXml(errXml) ?: e.stanzaError?.descriptiveText
                    val errOob = extractWebUrl(errXml, errDesc)

                    if (errForm != null) {
                        val (errChallenge, _, _) = buildChallengeFromDataForm(
                            dataForm = errForm,
                            responseXml = errXml,
                            instructions = errDesc,
                            oobUrl = errOob,
                            domain = cleanDomain,
                            username = cleanUser,
                            password = password,
                            host = explicitHost,
                            port = port,
                            nickname = nickname.trim(),
                            email = email.trim(),
                            useTls = useTls
                        )
                        throw CaptchaRequiredException(errChallenge)
                    }

                    if (errBobBytes != null) {
                        throw CaptchaRequiredException(
                            CaptchaChallengeData(
                                domain = cleanDomain,
                                username = cleanUser,
                                password = password,
                                host = explicitHost,
                                port = port,
                                nickname = nickname.trim(),
                                email = email.trim(),
                                useTls = useTls,
                                challengeVar = "ocr",
                                captchaImageBytes = errBobBytes,
                                instructions = e.stanzaError?.descriptiveText,
                                usesDataForm = false
                            )
                        )
                    }

                    // Fallback: if server rejected missing email attribute when email was listed, prompt user
                    val condition = e.stanzaError?.condition
                    if ((condition == StanzaError.Condition.bad_request || condition == StanzaError.Condition.not_acceptable) &&
                        requestedAttrs.any { it.equals("email", ignoreCase = true) } && email.isBlank()
                    ) {
                        throw CaptchaRequiredException(
                            CaptchaChallengeData(
                                domain = cleanDomain,
                                username = cleanUser,
                                password = password,
                                host = explicitHost,
                                port = port,
                                nickname = nickname.trim(),
                                email = "",
                                useTls = useTls,
                                challengeVar = "",
                                instructions = instructions ?: "Server $cleanDomain mewajibkan alamat email untuk pendaftaran.",
                                formFields = listOf(
                                    RegistrationFormField(
                                        variable = "email",
                                        label = "Email",
                                        type = RegistrationFieldType.TEXT,
                                        isRequired = true
                                    )
                                ),
                                usesDataForm = false,
                                oobUrl = oobUrl
                            )
                        )
                    }

                    throw mapRegistrationError(e, cleanDomain, cleanUser)
                }
            }

            try {
                tempConnection.disconnect()
            } catch (de: Exception) {
                Log.w(TAG, "Failed disconnecting temp registration connection: ${de.message}")
            }
            Result.success("$cleanUser@$cleanDomain")
        } catch (e: Exception) {
            if (e is CaptchaRequiredException ||
                e is RegistrationNotAllowedException ||
                e is WebRegistrationRequiredException ||
                e is RegistrationTlsException
            ) {
                Log.d(TAG, "Registration flow status: ${e.javaClass.simpleName} - ${e.message}")
            } else {
                Log.e(TAG, "Registration final failure: ${e.message}", e)
            }
            try {
                tempConnection?.disconnect()
            } catch (de: Exception) {
                Log.w(TAG, "Failed disconnecting temp registration connection on error: ${de.message}")
            }
            val mapped = if (e is RegistrationTlsException) {
                e
            } else {
                mapRegistrationTlsOrSecurityError(e, cleanDomain, cleanDomain)
            }
            Result.failure(mapped)
        }
    }

    suspend fun querySoftwareVersion(targetJid: String): Result<com.ndregil.inchat.data.model.ClientCaps> = withContext(Dispatchers.IO) {
        val conn = tcpConnection ?: return@withContext Result.failure(Exception("Disconnected"))
        try {
            val jidStr = targetJid.trim()
            if (jidStr.isBlank()) {
                return@withContext Result.failure(Exception("JID target tidak valid"))
            }

            var jid: org.jxmpp.jid.Jid = try {
                JidCreate.from(jidStr)
            } catch (e: Exception) {
                return@withContext Result.failure(Exception("Format JID tidak valid: $jidStr"))
            }

            // If bare JID, try to find a full JID from Roster presence if available
            if (!jid.hasResource()) {
                try {
                    val roster = org.jivesoftware.smack.roster.Roster.getInstanceFor(conn)
                    val presence = roster.getPresence(jid.asBareJid())
                    if (presence.isAvailable && presence.from != null) {
                        jid = presence.from
                        Log.d(TAG, "Resolved bare JID $targetJid to full JID $jid from roster presence")
                    } else {
                        val availablePres = roster.getPresences(jid.asBareJid()).firstOrNull { it.isAvailable && it.from != null }
                        if (availablePres != null) {
                            jid = availablePres.from
                            Log.d(TAG, "Resolved bare JID $targetJid to full JID $jid from roster presences list")
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to resolve full JID from roster for $targetJid: ${e.message}")
                }
            }

            // Query XEP-0092 Version directly without requiring disco#info preflight
            // (XEP-0045 Section 7.2.3.2 specifically routes jabber:iq:version to MUC occupants, whereas disco#info is intercepted/blocked)
            var version: Version? = null
            try {
                val versionIq = Version(jid)
                version = conn.sendIqRequestAndWaitForResponse<Version>(versionIq)
            } catch (e: org.jivesoftware.smack.XMPPException.XMPPErrorException) {
                val condition = e.stanzaError?.condition?.toString() ?: ""
                Log.d(TAG, "Direct Version IQ to $jid returned XMPP error: $condition")
                return@withContext Result.failure(Exception("Klien tidak mendukung info versi (XEP-0092)"))
            } catch (e: org.jivesoftware.smack.SmackException.NoResponseException) {
                Log.d(TAG, "Direct Version IQ to $jid timed out")
                return@withContext Result.failure(Exception("Waktu habis (klien tidak merespons XEP-0092)"))
            } catch (e: org.jivesoftware.smack.SmackException.NotConnectedException) {
                return@withContext Result.failure(Exception("Koneksi terputus"))
            } catch (e: Exception) {
                Log.d(TAG, "Direct Version IQ failed for $jid: ${e.message}, falling back to VersionManager")
                try {
                    val versionManager = VersionManager.getInstanceFor(conn)
                    version = versionManager.getVersion(jid)
                } catch (vmEx: Exception) {
                    Log.d(TAG, "VersionManager fallback failed for $jid: ${vmEx.message}")
                }
            }

            if (version == null) {
                return@withContext Result.failure(Exception("Tidak ada info versi dari klien"))
            }

            val vName = version.name?.trim().takeIf { !it.isNullOrBlank() } ?: "Unknown"
            val vVersion = version.version?.trim().takeIf { !it.isNullOrBlank() } ?: "Tidak diketahui"
            val vOs = version.os?.trim().takeIf { !it.isNullOrBlank() } ?: "Tidak diketahui"

            val definition = ClientRegistryManager.findDefByName(vName) ?: ClientRegistryManager.resolve(vName, jid.toString(), "")
            val icon = definition?.iconResId
            val platform = definition?.platform ?: com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN

            val caps = com.ndregil.inchat.data.model.ClientCaps(
                clientName = vName,
                version = vVersion,
                os = vOs,
                platform = platform,
                nodeUri = definition?.canonicalNodeUri ?: "",
                iconResId = icon,
                rawNode = vName
            )

            // Cache caps for future lookups
            ClientRegistryManager.putCachedCaps(jid.toString(), caps)
            if (targetJid.isNotBlank() && !targetJid.equals(jid.toString(), ignoreCase = true)) {
                ClientRegistryManager.putCachedCaps(targetJid, caps)
            }

            Result.success(caps)
        } catch (e: Exception) {
            Log.d(TAG, "querySoftwareVersion info for $targetJid: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun loadVCard(targetJid: String): org.jivesoftware.smackx.vcardtemp.packet.VCard? = withContext(Dispatchers.IO) {
        val conn = tcpConnection ?: return@withContext null
        try {
            val cleanJid = targetJid.trim()
            val jidObj = JidCreate.from(cleanJid)

            // 1. If it has resource or is a MUC occupant JID, query via raw VCard IQ directly to the full JID
            if (jidObj.hasResource()) {
                try {
                    val vcardIq = org.jivesoftware.smackx.vcardtemp.packet.VCard()
                    vcardIq.to = jidObj
                    vcardIq.type = IQ.Type.get
                    val res = conn.sendIqRequestAndWaitForResponse<org.jivesoftware.smackx.vcardtemp.packet.VCard>(vcardIq)
                    if (res != null) return@withContext res
                } catch (e: Exception) {
                    Log.d(TAG, "Direct vCard IQ to $cleanJid failed: ${e.message}")
                }
            }

            // 2. Query via VCardManager using bare JID
            val bare = jidObj.asEntityBareJidIfPossible()
            if (bare != null) {
                try {
                    val vCardManager = org.jivesoftware.smackx.vcardtemp.VCardManager.getInstanceFor(conn)
                    val vCard = vCardManager.loadVCard(bare)
                    if (vCard != null) return@withContext vCard
                } catch (e: Exception) {
                    Log.d(TAG, "vCardManager for $bare failed: ${e.message}")
                }
            }

            // 3. Fallback: try raw VCard IQ to bare JID
            try {
                val vcardIq = org.jivesoftware.smackx.vcardtemp.packet.VCard()
                vcardIq.to = jidObj.asBareJid()
                vcardIq.type = IQ.Type.get
                val res = conn.sendIqRequestAndWaitForResponse<org.jivesoftware.smackx.vcardtemp.packet.VCard>(vcardIq)
                if (res != null) return@withContext res
            } catch (e: Exception) {
                Log.d(TAG, "Fallback vCard IQ to bare failed: ${e.message}")
            }

            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load vCard for $targetJid: ${e.message}")
            null
        }
    }

    suspend fun submitCaptchaAnswer(
        challenge: CaptchaChallengeData,
        captchaAnswer: String,
        extraFieldValues: Map<String, String> = emptyMap()
    ): Result<String> = withContext(Dispatchers.IO) {
        var tempConnection: XMPPTCPConnection? = null
        val cleanDomain = sanitizeDomain(challenge.domain)
        try {
            tempConnection = openRegistrationConnection(
                cleanDomain = cleanDomain,
                explicitHost = challenge.host,
                port = challenge.port,
                useTls = challenge.useTls
            )

            if (challenge.usesDataForm) {
                // XEP-0077: Submit ONLY DataForm (never mix legacy attributes and DataForm in one IQ)
                val formValues = linkedMapOf<String, String>()
                formValues["username"] = challenge.username
                formValues["password"] = challenge.password

                for ((k, v) in extraFieldValues) {
                    if (k.isNotBlank() && v.isNotBlank()) {
                        formValues[k] = v.trim()
                    }
                }

                if (challenge.email.isNotBlank() && !formValues.containsKey("email")) {
                    formValues["email"] = challenge.email.trim()
                }
                if (challenge.nickname.isNotBlank() && !formValues.containsKey("name")) {
                    val nickVar = challenge.formFields.firstOrNull {
                        it.variable.equals("name", true) || it.variable.equals("nick", true) || it.variable.equals("nickname", true)
                    }?.variable
                    if (nickVar != null) {
                        formValues.putIfAbsent(nickVar, challenge.nickname.trim())
                    }
                }

                if (challenge.challengeVar.isNotBlank() && captchaAnswer.isNotBlank()) {
                    formValues[challenge.challengeVar] = captchaAnswer.trim()
                }

                val submitReg = buildDataFormSubmitIq(
                    domain = cleanDomain,
                    formType = challenge.formType,
                    hiddenFields = challenge.hiddenFields,
                    values = formValues
                )

                try {
                    sendRegistrationIq(tempConnection, submitReg)
                } catch (e: XMPPException.XMPPErrorException) {
                    throw mapRegistrationError(e, cleanDomain, challenge.username)
                }
            } else {
                // Pure legacy XEP-0077 attributes (no DataForm)
                val attributes = linkedMapOf<String, String>()
                attributes["username"] = challenge.username
                attributes["password"] = challenge.password
                if (challenge.challengeVar.isNotBlank() && captchaAnswer.isNotBlank()) {
                    attributes[challenge.challengeVar] = captchaAnswer.trim()
                }
                if (challenge.email.isNotBlank()) attributes["email"] = challenge.email.trim()
                if (challenge.nickname.isNotBlank()) attributes["name"] = challenge.nickname.trim()
                for ((k, v) in extraFieldValues) {
                    if (k.isNotBlank() && v.isNotBlank()) {
                        attributes[k] = v.trim()
                    }
                }

                val submitReg = Registration(attributes).apply {
                    type = IQ.Type.set
                    to = JidCreate.domainBareFrom(cleanDomain)
                }
                try {
                    sendRegistrationIq(tempConnection, submitReg)
                } catch (e: XMPPException.XMPPErrorException) {
                    throw mapRegistrationError(e, cleanDomain, challenge.username)
                }
            }

            try {
                tempConnection.disconnect()
            } catch (de: Exception) {
                Log.w(TAG, "Failed disconnecting temp captcha connection: ${de.message}")
            }
            Result.success("${challenge.username}@$cleanDomain")
        } catch (e: Exception) {
            if (e is RegistrationNotAllowedException ||
                e is WebRegistrationRequiredException ||
                e is RegistrationTlsException
            ) {
                Log.d(TAG, "Registration form submit status: ${e.message}")
            } else {
                Log.e(TAG, "Registration form submission failed: ${e.message}", e)
            }
            try {
                tempConnection?.disconnect()
            } catch (de: Exception) {
                Log.w(TAG, "Failed disconnecting temp captcha connection on error: ${de.message}")
            }
            val mapped = if (e is RegistrationTlsException) {
                e
            } else {
                mapRegistrationTlsOrSecurityError(e, cleanDomain, cleanDomain)
            }
            Result.failure(mapped)
        }
    }

    private fun safeDisconnectInternal() {
        val hadConnection = tcpConnection != null
        isSmackReconnecting = false
        smackReconnectStartedAtMs = 0L
        try {
            tcpConnection?.let { conn ->
                try {
                    ReconnectionManager.getInstanceFor(conn).disableAutomaticReconnection()
                } catch (re: Exception) {
                    Log.w(TAG, "Failed disabling ReconnectionManager during disconnect: ${re.message}")
                }
                activePingFailedListener?.let { pingListener ->
                    try {
                        org.jivesoftware.smackx.ping.PingManager.getInstanceFor(conn)
                            .unregisterPingFailedListener(pingListener)
                    } catch (pe: Exception) {
                        Log.w(TAG, "Failed unregistering ping listener during disconnect: ${pe.message}")
                    }
                }
                activePingFailedListener = null
                conn.removeConnectionListener(smackConnectionListener)
                if (conn.isConnected) conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error during safeDisconnectInternal: ${e.message}")
        } finally {
            activePingFailedListener = null
            tcpConnection = null
            mucManager = null
            chatManager = null
            if (hadConnection) {
                Log.i(TAG, "safeDisconnectInternal: tearing down previous connection and resetting MUC session.")
                notifySessionResetListeners()
            }
        }
    }

    fun sendRawStanza(xml: String) {
        val trimmed = xml.trim()
        if (trimmed.isBlank()) return
        val conn = tcpConnection
        if (conn == null || !conn.isConnected || !conn.isAuthenticated) {
            logStanza(
                direction = StanzaDirection.OUTGOING,
                rawXml = "<!-- Gagal mengirim stanza: koneksi XMPP belum terautentikasi -->\n$trimmed",
                type = "ERROR"
            )
            return
        }
        try {
            val stanza = org.jivesoftware.smack.util.PacketParserUtils.parseStanza<org.jivesoftware.smack.packet.Stanza>(trimmed)
            conn.sendStanza(stanza)
        } catch (e: Exception) {
            logStanza(
                direction = StanzaDirection.OUTGOING,
                rawXml = "<!-- Stanza XML tidak valid (${e.message ?: "parse error"}) -->\n$trimmed",
                type = "ERROR"
            )
        }
    }

    private fun determineStanzaType(stanza: org.jivesoftware.smack.packet.Stanza): String {
        return when (stanza) {
            is org.jivesoftware.smack.packet.Message -> "MESSAGE"
            is org.jivesoftware.smack.packet.Presence -> "PRESENCE"
            is org.jivesoftware.smack.packet.IQ -> "IQ"
            else -> "XML"
        }
    }

    private fun logStanza(
        direction: StanzaDirection,
        rawXml: String,
        type: String,
        roomJid: String? = null
    ) {
        val log = StanzaLog(
            direction = direction,
            rawXml = rawXml,
            stanzaType = type,
            roomJid = roomJid
        )
        synchronized(_stanzaLogs) {
            val current = _stanzaLogs.value.toMutableList()
            if (current.size >= 200) {
                current.removeAt(current.size - 1)
            }
            current.add(0, log)
            _stanzaLogs.value = current
        }
    }
}

enum class RegistrationFieldType {
    TEXT,
    PASSWORD,
    BOOLEAN,
    LIST_SINGLE
}

data class RegistrationFormField(
    val variable: String,
    val label: String,
    val type: RegistrationFieldType = RegistrationFieldType.TEXT,
    val isRequired: Boolean = false,
    val defaultValue: String = "",
    val options: List<Pair<String, String>> = emptyList()
)

data class CaptchaChallengeData(
    val domain: String,
    val username: String,
    val password: String,
    val host: String = "",
    val port: Int = 5222,
    val email: String = "",
    val nickname: String = "",
    val useTls: Boolean = true,
    val challengeVar: String = "ocr",
    val captchaImageBytes: ByteArray? = null,
    val captchaImageUrl: String? = null,
    val formType: String = "jabber:iq:register",
    val instructions: String? = null,
    val hiddenFields: Map<String, String> = emptyMap(),
    val formFields: List<RegistrationFormField> = emptyList(),
    val usesDataForm: Boolean = true,
    val oobUrl: String? = null
)

class CaptchaRequiredException(val challenge: CaptchaChallengeData) : Exception("Captcha or registration form required")
class WebRegistrationRequiredException(
    val domain: String,
    val registrationUrl: String,
    val instructions: String? = null
) : Exception("Web registration required at $registrationUrl")
class RegistrationTlsException(override val message: String) : Exception(message)
class RegistrationNotAllowedException(override val message: String) : Exception(message)

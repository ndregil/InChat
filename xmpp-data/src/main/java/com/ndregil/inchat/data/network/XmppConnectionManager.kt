package com.ndregil.inchat.data.network

import android.os.Build
import android.util.Log
import com.ndregil.inchat.data.model.ClientCaps
import com.ndregil.inchat.data.model.ClientCapsSource
import com.ndregil.inchat.data.model.ClientPlatform
import com.ndregil.inchat.data.model.ConnectionErrorType
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.StanzaDirection
import com.ndregil.inchat.data.model.StanzaLog
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.VersionQueryErrorReason
import com.ndregil.inchat.data.model.VersionQueryException
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppVCardProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
import org.jivesoftware.smack.sasl.SASLError
import org.jivesoftware.smack.sasl.SASLErrorException
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smack.tcp.XMPPTCPConnectionConfiguration
import org.jivesoftware.smackx.caps.EntityCapsManager
import org.jivesoftware.smackx.disco.packet.DiscoverInfo
import org.jivesoftware.smackx.iqregister.packet.Registration
import org.jivesoftware.smackx.iqversion.VersionManager
import org.jivesoftware.smackx.iqversion.packet.Version
import org.jivesoftware.smackx.muc.MultiUserChatManager
import org.jivesoftware.smackx.xdata.packet.DataForm
import org.jxmpp.jid.impl.JidCreate
import org.jxmpp.jid.parts.Resourcepart
import java.lang.ref.WeakReference
import java.net.InetAddress
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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
    val resource: String = generateUniqueResource(),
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
            var clean = rawHost.trim().lowercase(Locale.ROOT)
            if (clean.isBlank() || clean == "auto" || clean == "null") return ""
            clean = clean
                .removePrefix("xmpps://")
                .removePrefix("xmpp://")
                .removePrefix("xmpps:")
                .removePrefix("xmpp:")
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore("/")
                .trim()
            if (clean.count { it == ':' } == 1) {
                val hostPart = clean.substringBefore(":").trim()
                val portPart = clean.substringAfter(":").trim()
                if (hostPart.isNotBlank() && portPart.all { it.isDigit() }) {
                    clean = hostPart
                }
            }
            return clean.trimEnd('.').trim()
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

        private const val RESOURCE_PREFIX = "InChat."
        private const val RESOURCE_CODE_LENGTH = 6
        private const val RESOURCE_ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz"
        private val resourceRandom = java.security.SecureRandom()

        fun generateUniqueResource(): String {
            val suffix = buildString(RESOURCE_CODE_LENGTH) {
                repeat(RESOURCE_CODE_LENGTH) {
                    val idx = synchronized(resourceRandom) {
                        resourceRandom.nextInt(RESOURCE_ALPHABET.length)
                    }
                    append(RESOURCE_ALPHABET[idx])
                }
            }
            return "$RESOURCE_PREFIX$suffix"
        }

        fun fromAccount(
            account: XmppAccount,
            password: String = "",
            resource: String = generateUniqueResource()
        ): XmppCredentials {
            val cleanDom = sanitizeDomain(account.domain)
            val cleanHost = sanitizeHost(account.host)
            val cleanJid = sanitizeJid(account.jid)
            val effectiveResource = resource.trim().ifBlank { generateUniqueResource() }
            return XmppCredentials(
                jid = cleanJid,
                username = account.username,
                domain = cleanDom,
                password = password,
                host = cleanHost,
                port = account.port,
                resource = effectiveResource,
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
            SmackConfiguration.DEBUG = com.ndregil.inchat.core.AppBuildInfo.isDebug
        } catch (t: Throwable) {
            Log.w(TAG, "Failed setting SmackConfiguration.DEBUG: ${t.message}")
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
        } catch (t: Throwable) {
            Log.w(TAG, "Failed setting Smack default identity/caps node: ${t.message}")
        }
    }

    companion object {
        private const val TAG = "XmppConnectionManager"
        private const val DEFAULT_CONNECT_TIMEOUT_MS = 30000
        private const val DEFAULT_TCP_CONNECT_TIMEOUT_MS = 10_000
        private const val DEFAULT_TLS_HANDSHAKE_TIMEOUT_MS = 15_000
        private const val DEFAULT_POST_LOGIN_REPLY_TIMEOUT_MS = 15_000L
        private const val DEFAULT_PING_INTERVAL_SECONDS = 150
        private const val SMACK_RECONNECT_STALE_MS = 60_000L
        private const val SMACK_RECONNECT_TICK_STALE_MS = 45_000L
        private const val VERSION_IQ_TIMEOUT_MS = 10_000L
        private const val DISCO_IQ_TIMEOUT_MS = 8_000L
        private const val DIRECT_TLS_SRV_TIMEOUT_MS = 5_000L

        private fun elapsedMsSince(startNanos: Long): Long =
            ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)

        data class SrvCandidate(
            val targetHost: String,
            val port: Int,
            val priority: Int,
            val weight: Int
        )

        fun orderDirectTlsTargets(
            cleanDomain: String,
            srvRecords: List<SrvCandidate>,
            defaultPort: Int = 5223
        ): List<Pair<String, Int>> {
            val ordered = srvRecords
                .asSequence()
                .map { it.copy(targetHost = it.targetHost.trim().trimEnd('.')) }
                .filter { it.targetHost.isNotBlank() && it.targetHost != "." && it.port > 0 }
                .sortedWith(compareBy<SrvCandidate> { it.priority }.thenByDescending { it.weight })
                .map { it.targetHost to it.port }
                .distinctBy { it.first.lowercase(Locale.ROOT) to it.second }
                .toMutableList()
            val fallback = cleanDomain to defaultPort
            if (ordered.none { it.first.equals(fallback.first, ignoreCase = true) && it.second == fallback.second }) {
                ordered.add(fallback)
            }
            return ordered
        }

        fun selectDirectTlsTarget(
            cleanDomain: String,
            srvRecords: List<SrvCandidate>,
            defaultPort: Int = 5223
        ): Pair<String, Int> {
            return orderDirectTlsTargets(cleanDomain, srvRecords, defaultPort).first()
        }

        suspend fun resolveDirectTlsCandidates(
            cleanDomain: String,
            defaultPort: Int = 5223,
            timeoutMs: Long = DIRECT_TLS_SRV_TIMEOUT_MS,
            lookupSrv: suspend (String) -> List<SrvCandidate> = { queryName ->
                HybridAndroidDnsResolver.resolveSrvCandidates(queryName, timeoutMs)
            }
        ): List<Pair<String, Int>> = withContext(Dispatchers.IO) {
            val queryName = "_xmpps-client._tcp.$cleanDomain"
            val candidates = try {
                withTimeoutOrNull(timeoutMs) {
                    lookupSrv(queryName)
                } ?: emptyList()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "SRV lookup $queryName gagal: ${e.message}")
                emptyList()
            }
            val ordered = orderDirectTlsTargets(cleanDomain, candidates, defaultPort)
            Log.d(TAG, "Direct TLS candidates untuk $cleanDomain -> $ordered (SRV=${candidates.size})")
            ordered
        }

        suspend fun resolveStartTlsCandidates(
            cleanDomain: String,
            defaultPort: Int = 5222,
            timeoutMs: Long = DIRECT_TLS_SRV_TIMEOUT_MS
        ): List<Pair<String, Int>> = withContext(Dispatchers.IO) {
            val queryName = "_xmpp-client._tcp.$cleanDomain"
            val candidates = HybridAndroidDnsResolver.resolveSrvCandidates(queryName, timeoutMs)
            val ordered = orderDirectTlsTargets(cleanDomain, candidates, defaultPort)
            Log.d(TAG, "STARTTLS candidates untuk $cleanDomain -> $ordered (SRV=${candidates.size})")
            ordered
        }

        suspend fun resolveDirectTlsTarget(
            cleanDomain: String,
            defaultPort: Int = 5223,
            timeoutMs: Long = DIRECT_TLS_SRV_TIMEOUT_MS,
            lookupSrv: suspend (String) -> List<SrvCandidate> = { queryName ->
                val result = org.minidns.hla.ResolverApi.INSTANCE.resolve(
                    queryName,
                    org.minidns.record.SRV::class.java
                )
                if (result.wasSuccessful()) {
                    result.answersOrEmptySet
                        .filter { it.isServiceAvailable }
                        .map { srv ->
                            SrvCandidate(
                                targetHost = srv.target?.ace ?: "",
                                port = srv.port,
                                priority = srv.priority,
                                weight = srv.weight
                            )
                        }
                } else {
                    emptyList()
                }
            }
        ): Pair<String, Int> = resolveDirectTlsCandidates(
            cleanDomain = cleanDomain,
            defaultPort = defaultPort,
            timeoutMs = timeoutMs,
            lookupSrv = lookupSrv
        ).first()

        fun resolveSupportedTlsProtocols(supported: Array<String>? = null): Array<String> {
            val available = supported?.toSet() ?: try {
                val ctx = javax.net.ssl.SSLContext.getInstance("TLS").apply { init(null, null, null) }
                ctx.supportedSSLParameters.protocols?.toSet() ?: emptySet()
            } catch (_: Exception) {
                emptySet()
            }
            val preferred = listOf("TLSv1.3", "TLSv1.2").filter { available.contains(it) }
            return preferred.toTypedArray()
        }

        fun isTlsCertificateException(throwable: Throwable?): Boolean {
            if (throwable == null) return false
            val hasSslInChain = findCauseInChain(throwable, javax.net.ssl.SSLException::class.java) != null
            var curr: Throwable? = throwable
            var depth = 0
            while (curr != null && depth < 24) {
                if (curr is SASLErrorException) {
                    return false
                }
                if (curr is javax.net.ssl.SSLPeerUnverifiedException ||
                    curr is java.security.cert.CertificateException ||
                    curr is java.security.cert.CertPathValidatorException ||
                    curr is java.security.cert.CertPathBuilderException
                ) {
                    return true
                }
                val msg = curr.message?.lowercase(Locale.ROOT) ?: ""
                val isSslCertMsg = curr is javax.net.ssl.SSLException && (
                    msg.contains("certificate") ||
                        msg.contains("expired") ||
                        msg.contains("hostname") ||
                        msg.contains("not verified")
                    )
                if (isSslCertMsg ||
                    msg.contains("certpath") ||
                    msg.contains("trust anchor") ||
                    msg.contains("pkix") ||
                    msg.contains("certificateexpired") ||
                    msg.contains("certificate not yet valid") ||
                    msg.contains("unacceptable certificate") ||
                    msg.contains("chain validation") ||
                    msg.contains("self-signed") ||
                    (hasSslInChain && (msg.contains("hostname") || msg.contains("not verified"))) ||
                    (msg.contains("cert") && msg.contains("expired"))
                ) {
                    return true
                }
                curr = curr.cause
                depth++
            }
            return false
        }

        private fun isDirectTlsPort(port: Int): Boolean = port == 5223 || port == 443

        private fun isIpLiteral(host: String): Boolean {
            val clean = host.trim()
            if (clean.contains(":")) return true
            return clean.isNotEmpty() && clean.all { it.isDigit() || it == '.' }
        }

        fun isTransientSocketDisconnect(throwable: Throwable?): Boolean {
            if (throwable == null) return false
            if (isTlsCertificateException(throwable)) return false
            val streamCondition = findCauseInChain(throwable, XMPPException.StreamErrorException::class.java)
                ?.streamError
                ?.condition
            if (streamCondition == org.jivesoftware.smack.packet.StreamError.Condition.conflict) {
                return false
            }
            if (streamCondition == org.jivesoftware.smack.packet.StreamError.Condition.connection_timeout ||
                streamCondition == org.jivesoftware.smack.packet.StreamError.Condition.reset ||
                streamCondition == org.jivesoftware.smack.packet.StreamError.Condition.system_shutdown ||
                streamCondition == org.jivesoftware.smack.packet.StreamError.Condition.resource_constraint ||
                streamCondition == org.jivesoftware.smack.packet.StreamError.Condition.internal_server_error
            ) {
                return true
            }

            var curr: Throwable? = throwable
            var depth = 0
            while (curr != null && depth < 24) {
                if (curr is SmackException.SecurityRequiredByServerException ||
                    curr is SmackException.SecurityRequiredByClientException ||
                    curr is SASLErrorException
                ) {
                    return false
                }
                curr = curr.cause
                depth++
            }

            curr = throwable
            depth = 0
            while (curr != null && depth < 24) {
                if (curr is java.net.SocketException ||
                    curr is java.net.SocketTimeoutException ||
                    curr is java.io.EOFException ||
                    curr is java.net.UnknownHostException ||
                    curr is java.net.NoRouteToHostException ||
                    curr is SmackException.NoResponseException ||
                    curr is SmackException.ConnectionException ||
                    curr is SmackException.NotConnectedException
                ) {
                    return true
                }
                val msg = curr.message?.lowercase(Locale.ROOT) ?: ""
                val isTransientSslMsg = curr is javax.net.ssl.SSLException && (
                    msg.contains("connection closed by peer") ||
                        msg.contains("ssl handshake aborted") ||
                        msg.contains("handshake aborted") ||
                        msg.contains("software caused connection abort") ||
                        msg.contains("connection reset") ||
                        msg.contains("unexpected end of stream") ||
                        msg.contains("broken pipe") ||
                        msg.contains("socket closed") ||
                        msg.contains("read error") ||
                        msg.contains("write error") ||
                        msg.contains("i/o error") ||
                        msg.contains("timed out")
                    )
                if (isTransientSslMsg ||
                    msg.contains("software caused connection abort") ||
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
                    msg.contains("could not lookup the following endpoints") ||
                    msg.contains("connection closed by peer") ||
                    msg.contains("ssl handshake aborted") ||
                    msg.contains("unexpected end of stream")
                ) {
                    return true
                }
                curr = curr.cause
                depth++
            }
            return false
        }

        data class ClassifiedConnectionError(
            val errorType: ConnectionErrorType,
            val friendlyMessage: String,
            val shouldDeleteSavedPassword: Boolean
        )

        private fun <T : Throwable> findCauseInChain(throwable: Throwable?, targetClass: Class<T>): T? {
            var curr: Throwable? = throwable
            var depth = 0
            while (curr != null && depth < 24) {
                if (targetClass.isInstance(curr)) {
                    @Suppress("UNCHECKED_CAST")
                    return curr as T
                }
                curr = curr.cause
                depth++
            }
            return null
        }

        fun extractDeepestMessage(throwable: Throwable?): String {
            var curr = throwable
            var best = throwable?.localizedMessage ?: throwable?.message ?: "Unknown error"
            var depth = 0
            while (curr != null && depth < 24) {
                val m = curr.localizedMessage ?: curr.message
                if (!m.isNullOrBlank()) best = m
                curr = curr.cause
                depth++
            }
            return best
        }

        private fun collectErrorMessages(throwable: Throwable?): String {
            val sb = StringBuilder()
            var curr = throwable
            var depth = 0
            while (curr != null && depth < 24) {
                val m = curr.localizedMessage ?: curr.message
                if (!m.isNullOrBlank()) {
                    if (sb.isNotEmpty()) sb.append(' ')
                    sb.append(m)
                }
                curr = curr.cause
                depth++
            }
            return sb.toString()
        }

        /**
         * Menentukan apakah password tersimpan harus dihapus dari DB lokal.
         * HANYA bernilai true untuk SASLErrorException dengan error SASL definitif terkait kredensial salah
         * (`not-authorized` atau `credentials-expired`).
         * TIDAK PERNAH menghapus password untuk `temporary-auth-failure`, `server-not-found`, error jaringan,
         * timeout, TLS, atau pencocokan string pesan biasa.
         */
        fun shouldDeleteSavedPassword(throwable: Throwable?): Boolean {
            val saslEx = findCauseInChain(throwable, SASLErrorException::class.java) ?: return false
            val saslError = try {
                saslEx.getSASLFailure()?.getSASLError()
            } catch (_: Exception) {
                null
            } ?: return false
            return saslError == SASLError.not_authorized ||
                saslError == SASLError.credentials_expired
        }

        /**
         * Satu titik klasifikasi error koneksi & autentikasi XMPP (reuses isTlsCertificateException & isTransientSocketDisconnect).
         */
        fun classifyConnectionError(
            throwable: Throwable?,
            cleanDomain: String = ""
        ): ClassifiedConnectionError {
            if (throwable == null) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.UNKNOWN,
                    friendlyMessage = "Koneksi gagal.",
                    shouldDeleteSavedPassword = false
                )
            }

            if (findCauseInChain(throwable, SmackException.SecurityRequiredByServerException::class.java) != null) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.TLS_REQUIRED,
                    friendlyMessage = "Server mewajibkan TLS, aktifkan TLS.",
                    shouldDeleteSavedPassword = false
                )
            }
            if (findCauseInChain(throwable, SmackException.SecurityRequiredByClientException::class.java) != null) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.TLS_REQUIRED,
                    friendlyMessage = "Server tidak mendukung TLS.",
                    shouldDeleteSavedPassword = false
                )
            }

            if (isTlsCertificateException(throwable)) {
                val domainSuffix = if (cleanDomain.isNotBlank()) " $cleanDomain" else ""
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.TLS_CERTIFICATE,
                    friendlyMessage = "Koneksi TLS gagal: Sertifikat SSL server$domainSuffix tidak dipercaya atau tidak valid (${extractDeepestMessage(throwable)}).",
                    shouldDeleteSavedPassword = false
                )
            }

            val saslEx = findCauseInChain(throwable, SASLErrorException::class.java)
            if (saslEx != null) {
                val saslFailure = try { saslEx.getSASLFailure() } catch (_: Exception) { null }
                val saslError = try { saslFailure?.getSASLError() } catch (_: Exception) { null }
                val rawCondition = try { saslFailure?.getSASLErrorString() } catch (_: Exception) { null }
                return when (saslError) {
                    SASLError.not_authorized -> ClassifiedConnectionError(
                        errorType = ConnectionErrorType.AUTH_FAILED,
                        friendlyMessage = "Autentikasi gagal: Username atau password salah.",
                        shouldDeleteSavedPassword = true
                    )
                    SASLError.credentials_expired -> ClassifiedConnectionError(
                        errorType = ConnectionErrorType.AUTH_FAILED,
                        friendlyMessage = "Autentikasi gagal: Password atau kredensial akun telah kedaluwarsa.",
                        shouldDeleteSavedPassword = true
                    )
                    SASLError.temporary_auth_failure -> ClassifiedConnectionError(
                        errorType = ConnectionErrorType.AUTH_TEMPORARY,
                        friendlyMessage = "Server mengalami gangguan autentikasi sementara. Mencoba menyambung ulang...",
                        shouldDeleteSavedPassword = false
                    )
                    SASLError.encryption_required -> ClassifiedConnectionError(
                        errorType = ConnectionErrorType.TLS_REQUIRED,
                        friendlyMessage = "Server mewajibkan enkripsi TLS untuk autentikasi.",
                        shouldDeleteSavedPassword = false
                    )
                    SASLError.account_disabled -> ClassifiedConnectionError(
                        errorType = ConnectionErrorType.SERVER,
                        friendlyMessage = "Akun dinonaktifkan oleh server.",
                        shouldDeleteSavedPassword = false
                    )
                    else -> {
                        val suffix = rawCondition?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                        ClassifiedConnectionError(
                            errorType = ConnectionErrorType.SERVER,
                            friendlyMessage = "Server menolak proses autentikasi$suffix.",
                            shouldDeleteSavedPassword = false
                        )
                    }
                }
            }

            val smackSaslEx = findCauseInChain(throwable, SmackException.SmackSaslException::class.java)
            val errText = collectErrorMessages(throwable).lowercase(Locale.ROOT)
            if (smackSaslEx != null || errText.contains("no supported and enabled sasl mechanism") || errText.contains("password is required")) {
                val requiresPassword = errText.contains("password is required") ||
                    errText.contains("none was provided") ||
                    errText.contains("password tidak boleh kosong")
                val message = if (requiresPassword) {
                    "Autentikasi gagal: Password diperlukan untuk akun ini."
                } else {
                    "Autentikasi gagal: Mekanisme SASL server tidak didukung."
                }
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.AUTH_FAILED,
                    friendlyMessage = message,
                    shouldDeleteSavedPassword = false
                )
            }

            val streamEx = findCauseInChain(throwable, XMPPException.StreamErrorException::class.java)
            if (streamEx != null) {
                val cond = streamEx.streamError?.condition
                val text = streamEx.streamError?.conditionText?.takeIf { it.isNotBlank() }
                    ?: extractDeepestMessage(throwable)
                return when (cond) {
                    org.jivesoftware.smack.packet.StreamError.Condition.connection_timeout ->
                        ClassifiedConnectionError(
                            errorType = ConnectionErrorType.TIMEOUT,
                            friendlyMessage = "Batas waktu koneksi habis.",
                            shouldDeleteSavedPassword = false
                        )
                    org.jivesoftware.smack.packet.StreamError.Condition.conflict ->
                        ClassifiedConnectionError(
                            errorType = ConnectionErrorType.CONFLICT,
                            friendlyMessage = "Konflik sesi XMPP (<conflict/>); membuat resource baru.",
                            shouldDeleteSavedPassword = false
                        )
                    else ->
                        ClassifiedConnectionError(
                            errorType = ConnectionErrorType.SERVER,
                            friendlyMessage = text,
                            shouldDeleteSavedPassword = false
                        )
                }
            }

            val fullText = collectErrorMessages(throwable).lowercase(Locale.ROOT)

            if (findCauseInChain(throwable, java.net.UnknownHostException::class.java) != null ||
                fullText.contains("unknownhost") ||
                fullText.contains("dns lookup exception") ||
                fullText.contains("could not lookup") ||
                fullText.contains("server-not-found") ||
                fullText.contains("eai_nodata") ||
                fullText.contains("eai_noname")
            ) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.DNS,
                    friendlyMessage = "Server XMPP tidak ditemukan. Periksa koneksi internet atau nama domain.",
                    shouldDeleteSavedPassword = false
                )
            }

            if (findCauseInChain(throwable, java.net.SocketTimeoutException::class.java) != null ||
                findCauseInChain(throwable, SmackException.NoResponseException::class.java) != null ||
                findCauseInChain(throwable, kotlinx.coroutines.TimeoutCancellationException::class.java) != null ||
                fullText.contains("timeout") ||
                fullText.contains("timed out")
            ) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.TIMEOUT,
                    friendlyMessage = "Batas waktu koneksi habis.",
                    shouldDeleteSavedPassword = false
                )
            }

            if (fullText.contains("enetunreach") || fullText.contains("network is unreachable")) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.NETWORK,
                    friendlyMessage = "Jaringan tidak terjangkau. Periksa koneksi internet Anda.",
                    shouldDeleteSavedPassword = false
                )
            }

            if (fullText.contains("connection refused") || fullText.contains("econnrefused")) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.NETWORK,
                    friendlyMessage = "Koneksi ditolak oleh server.",
                    shouldDeleteSavedPassword = false
                )
            }

            if (isTransientSocketDisconnect(throwable) ||
                findCauseInChain(throwable, javax.net.ssl.SSLException::class.java) != null ||
                findCauseInChain(throwable, SmackException.ConnectionException::class.java) != null ||
                findCauseInChain(throwable, SmackException.NotConnectedException::class.java) != null
            ) {
                val msg = if (findCauseInChain(throwable, javax.net.ssl.SSLException::class.java) != null) {
                    "Koneksi TLS terputus: ${extractDeepestMessage(throwable)}"
                } else {
                    "Koneksi terputus sementara, menyambung ulang..."
                }
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.NETWORK,
                    friendlyMessage = msg,
                    shouldDeleteSavedPassword = false
                )
            }

            if (findCauseInChain(throwable, XMPPException.XMPPErrorException::class.java) != null ||
                findCauseInChain(throwable, XMPPException::class.java) != null
            ) {
                return ClassifiedConnectionError(
                    errorType = ConnectionErrorType.SERVER,
                    friendlyMessage = extractDeepestMessage(throwable),
                    shouldDeleteSavedPassword = false
                )
            }

            return ClassifiedConnectionError(
                errorType = ConnectionErrorType.UNKNOWN,
                friendlyMessage = throwable.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: throwable.message?.takeIf { it.isNotBlank() }
                    ?: "XMPP failure",
                shouldDeleteSavedPassword = false
            )
        }

        data class PresenceCandidate(
            val fullJid: String,
            val priority: Int,
            val receivedOrder: Long,
            val isAvailable: Boolean
        )

        data class VersionQueryReply(
            val name: String,
            val version: String,
            val os: String
        )

        fun selectBestAvailableResource(candidates: List<PresenceCandidate>): String? {
            return candidates
                .asSequence()
                .filter { it.isAvailable && it.fullJid.contains("/") }
                .maxWithOrNull(compareBy<PresenceCandidate> { it.priority }.thenBy { it.receivedOrder })
                ?.fullJid
        }

        fun mapVersionQueryError(error: Throwable): VersionQueryException {
            if (error is VersionQueryException) return error
            return when (error) {
                is XMPPException.XMPPErrorException -> {
                    when (error.stanzaError?.condition) {
                        StanzaError.Condition.service_unavailable,
                        StanzaError.Condition.feature_not_implemented ->
                            VersionQueryException(
                                VersionQueryErrorReason.UNSUPPORTED,
                                "Klien tidak mendukung pemeriksaan versi (XEP-0092)",
                                error
                            )
                        StanzaError.Condition.forbidden,
                        StanzaError.Condition.not_authorized ->
                            VersionQueryException(
                                VersionQueryErrorReason.FORBIDDEN,
                                "Versi klien diblokir oleh pengaturan privasi klien",
                                error
                            )
                        StanzaError.Condition.item_not_found,
                        StanzaError.Condition.recipient_unavailable ->
                            VersionQueryException(
                                VersionQueryErrorReason.OFFLINE,
                                "Pengguna sedang offline atau tidak tersedia",
                                error
                            )
                        StanzaError.Condition.remote_server_timeout ->
                            VersionQueryException(
                                VersionQueryErrorReason.REMOTE_TIMEOUT,
                                "Server tujuan tidak merespons (remote-server-timeout)",
                                error
                            )
                        else ->
                            VersionQueryException(
                                VersionQueryErrorReason.UNKNOWN,
                                "Gagal memeriksa versi klien (${error.stanzaError?.condition ?: "error"})",
                                error
                            )
                    }
                }
                is SmackException.NoResponseException,
                is kotlinx.coroutines.TimeoutCancellationException ->
                    VersionQueryException(
                        VersionQueryErrorReason.TIMEOUT,
                        "Waktu habis, klien tidak merespons",
                        error
                    )
                is SmackException.NotConnectedException,
                is SmackException.NotLoggedInException ->
                    VersionQueryException(
                        VersionQueryErrorReason.DISCONNECTED,
                        "Koneksi XMPP terputus atau belum terautentikasi",
                        error
                    )
                else ->
                    VersionQueryException(
                        VersionQueryErrorReason.UNKNOWN,
                        error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Gagal memeriksa versi klien",
                        error
                    )
            }
        }

        suspend fun executeVersionFallbackChain(
            targetFullJid: String,
            forceRefresh: Boolean,
            existingPresenceCaps: ClientCaps?,
            fetchCached: (String) -> ClientCaps?,
            queryVersionIq: suspend (String) -> VersionQueryReply,
            queryDiscoCaps: suspend (String, String, String, String) -> ClientCaps?,
            saveCached: (String, ClientCaps) -> Unit
        ): Result<ClientCaps> {
            if (!forceRefresh) {
                fetchCached(targetFullJid)?.let { cached ->
                    return Result.success(cached)
                }
            }

            val existingNode = existingPresenceCaps?.rawNode?.substringBefore("#")?.trim().orEmpty()
            val existingVer = existingPresenceCaps?.ver?.trim().orEmpty()
            val existingHash = existingPresenceCaps?.hash?.trim()?.ifBlank { "sha-1" } ?: "sha-1"
            val verifiedNodeDef = if (existingNode.isNotBlank()) ClientRegistryManager.resolveByNode(existingNode) else null

            var versionReply: VersionQueryReply? = null
            var versionFailure: VersionQueryException? = null

            var attempt = 0
            while (attempt < 2) {
                try {
                    versionReply = queryVersionIq(targetFullJid)
                    versionFailure = null
                    break
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    val mapped = mapVersionQueryError(t)
                    versionFailure = mapped
                    if (mapped.reason == VersionQueryErrorReason.TIMEOUT && attempt == 0) {
                        attempt++
                        continue
                    }
                    break
                }
            }

            if (versionReply != null) {
                val rawSoftwareName = ClientRegistryManager.sanitizeClientField(versionReply.name, 512)
                val rawVersion = ClientRegistryManager.sanitizeClientField(versionReply.version, 512)
                val rawOs = ClientRegistryManager.sanitizeClientField(versionReply.os, 512)
                val versionDef = if (rawSoftwareName.isNotBlank()) ClientRegistryManager.resolveByName(rawSoftwareName) else null
                val capDef = verifiedNodeDef ?: versionDef
                val capName = capDef?.clientName
                    ?: existingPresenceCaps?.clientName?.takeIf { it.isNotBlank() }
                    ?: rawSoftwareName.ifBlank { "Unknown" }
                val finalCaps = ClientCaps(
                    clientName = capName,
                    softwareName = rawSoftwareName,
                    version = rawVersion,
                    os = rawOs,
                    platform = capDef?.platform
                        ?: existingPresenceCaps?.platform?.takeIf { it != ClientPlatform.UNKNOWN }
                        ?: ClientRegistryManager.inferPlatformFromIdentity(softwareName = rawSoftwareName, os = rawOs),
                    nodeUri = existingNode.ifBlank { capDef?.canonicalNodeUri ?: existingPresenceCaps?.nodeUri.orEmpty() },
                    hash = existingHash,
                    ver = existingVer,
                    iconResId = capDef?.iconResId
                        ?: ClientRegistryManager.resolveExactIconRes(capName)
                        ?: existingPresenceCaps?.iconResId,
                    rawNode = existingNode,
                    features = existingPresenceCaps?.features.orEmpty(),
                    source = ClientCapsSource.VERSION
                )
                saveCached(targetFullJid, finalCaps)
                return Result.success(finalCaps)
            }

            val err = versionFailure ?: VersionQueryException(VersionQueryErrorReason.UNKNOWN, "Tidak ada info versi dari klien")
            if (err.reason == VersionQueryErrorReason.OFFLINE ||
                err.reason == VersionQueryErrorReason.DISCONNECTED ||
                err.reason == VersionQueryErrorReason.INVALID_JID
            ) {
                return Result.failure(err)
            }

            if (err.reason == VersionQueryErrorReason.UNSUPPORTED ||
                err.reason == VersionQueryErrorReason.FORBIDDEN ||
                err.reason == VersionQueryErrorReason.TIMEOUT ||
                err.reason == VersionQueryErrorReason.REMOTE_TIMEOUT
            ) {
                val discoCaps = try {
                    queryDiscoCaps(targetFullJid, existingNode, existingVer, existingHash)
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }

                if (discoCaps != null && discoCaps.hasClientInfo()) {
                    val finalDisco = discoCaps.copy(
                        clientName = discoCaps.clientName.ifBlank { verifiedNodeDef?.clientName ?: "Tidak diketahui" },
                        version = "",
                        os = "",
                        platform = if (discoCaps.platform != ClientPlatform.UNKNOWN) discoCaps.platform else (verifiedNodeDef?.platform ?: ClientPlatform.UNKNOWN),
                        iconResId = discoCaps.iconResId ?: verifiedNodeDef?.iconResId,
                        nodeUri = discoCaps.nodeUri.ifBlank { verifiedNodeDef?.canonicalNodeUri ?: "" },
                        rawNode = discoCaps.rawNode.ifBlank { existingNode },
                        ver = discoCaps.ver.ifBlank { existingVer },
                        hash = discoCaps.hash.ifBlank { existingHash },
                        source = ClientCapsSource.DISCO,
                        fallbackErrorReason = err.reason,
                        fallbackErrorMessage = err.message
                    )
                    saveCached(targetFullJid, finalDisco)
                    return Result.success(finalDisco)
                }

                if (verifiedNodeDef != null || (existingPresenceCaps != null && existingPresenceCaps.hasClientInfo() && existingNode.isNotBlank())) {
                    val registryCaps = ClientCaps(
                        clientName = verifiedNodeDef?.clientName ?: existingPresenceCaps?.clientName?.takeIf { it.isNotBlank() } ?: "Tidak diketahui",
                        version = "",
                        os = "",
                        platform = verifiedNodeDef?.platform ?: existingPresenceCaps?.platform ?: ClientPlatform.UNKNOWN,
                        nodeUri = verifiedNodeDef?.canonicalNodeUri ?: existingPresenceCaps?.nodeUri ?: existingNode,
                        hash = existingHash,
                        ver = existingVer,
                        iconResId = verifiedNodeDef?.iconResId ?: existingPresenceCaps?.iconResId,
                        rawNode = existingNode,
                        features = existingPresenceCaps?.features.orEmpty(),
                        source = ClientCapsSource.REGISTRY,
                        fallbackErrorReason = err.reason,
                        fallbackErrorMessage = err.message
                    )
                    saveCached(targetFullJid, registryCaps)
                    return Result.success(registryCaps)
                }
            }

            return Result.failure(err)
        }

        fun sanitizeDomain(rawDomain: String): String = XmppCredentials.sanitizeDomain(rawDomain)
        fun suggestDomainCorrection(rawDomain: String): String? = XmppCredentials.suggestDomainCorrection(rawDomain)
        fun sanitizeHost(rawHost: String, cleanDomain: String = ""): String = XmppCredentials.sanitizeHost(rawHost, cleanDomain)
        fun sanitizeJid(rawJid: String): String = XmppCredentials.sanitizeJid(rawJid)
    }

    /**
     * Flag konfigurasi XEP-0198 Stream Management Resumption.
     * Default true agar drop jaringan singkat dapat langsung di-resume tanpa reset MUC/roster
     * maupun join ulang seluruh room. Jika server menolak resume (resumed=false), fallback penuh tetap berjalan.
     */
    var streamResumptionEnabled: Boolean = true

    @Volatile
    private var stanzaLoggingEnabled: Boolean = false

    fun setStanzaLoggingEnabled(enabled: Boolean) {
        stanzaLoggingEnabled = enabled
        if (!enabled) {
            synchronized(_stanzaLogs) {
                if (_stanzaLogs.value.isNotEmpty()) {
                    _stanzaLogs.value = emptyList()
                }
            }
            stanzaBuffer.clear()
        }
    }

    private val stanzaBuffer = java.util.ArrayDeque<StanzaLog>(200)
    private val stanzaLogLock = Any()
    private val lastEmitTime = java.util.concurrent.atomic.AtomicLong(0L)

    fun sanitizeStanzaXml(rawXml: String): String {
        if (rawXml.isBlank()) return rawXml
        var sanitized = rawXml
        // Mask password elements in SASL auth or XEP-0077 registration
        val passwordRegexes = listOf(
            Regex("""(<password[^>]*>)([^<]*)(</password>)""", RegexOption.IGNORE_CASE),
            Regex("""(password=['"])([^'"]*)(['"])""", RegexOption.IGNORE_CASE),
            Regex("""(<auth[^>]*>)([^<]*)(</auth>)""", RegexOption.IGNORE_CASE)
        )
        for (rx in passwordRegexes) {
            sanitized = rx.replace(sanitized) { match ->
                val group1 = match.groupValues[1]
                val group3 = match.groupValues[3]
                "$group1*****$group3"
            }
        }
        return sanitized
    }

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _credentials = MutableStateFlow(initialCredentials)
    val credentials: StateFlow<XmppCredentials> = _credentials.asStateFlow()
    val currentCredentials: XmppCredentials get() = _credentials.value

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _lastErrorType = MutableStateFlow<ConnectionErrorType?>(null)
    val lastErrorType: StateFlow<ConnectionErrorType?> = _lastErrorType.asStateFlow()

    fun clearLastError() {
        _lastError.value = null
        _lastErrorType.value = null
    }

    fun setLastError(error: String, errorType: ConnectionErrorType) {
        _lastError.value = error
        _lastErrorType.value = errorType
    }

    private val _stanzaLogs = MutableStateFlow<List<StanzaLog>>(emptyList())
    val stanzaLogs: StateFlow<List<StanzaLog>> = _stanzaLogs.asStateFlow()

    @Volatile
    private var tcpConnection: XMPPTCPConnection? = null

    @Volatile
    private var connectingConnection: XMPPTCPConnection? = null

    private val connectGeneration = AtomicLong(0L)

    @Volatile
    private var mucManager: MultiUserChatManager? = null

    @Volatile
    private var chatManager: org.jivesoftware.smack.chat2.ChatManager? = null

    private val connectMutex = Mutex()
    private val connectAttemptActive = AtomicBoolean(false)
    private val pingFallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var connectInProgress: Boolean = false

    @Volatile
    private var isSmackReconnecting: Boolean = false

    @Volatile
    private var smackReconnectStartedAtMs: Long = 0L

    @Volatile
    private var lastSmackReconnectTickAtMs: Long = 0L

    @Volatile
    private var closingForResumption: Boolean = false

    @Volatile
    var lastAuthResumed: Boolean = false
        private set

    @Volatile
    private var activeConnectionSocket: java.net.Socket? = null

    @Volatile
    private var connectingSocket: java.net.Socket? = null

    @Volatile
    private var activePingFailedListener: org.jivesoftware.smackx.ping.PingFailedListener? = null

    /**
     * True while an explicit connect/login attempt or Smack [ReconnectionManager] recovery is actively running.
     */
    val isAutoReconnecting: Boolean
        get() {
            if (connectInProgress || connectAttemptActive.get()) return true
            val conn = tcpConnection ?: return false
            if (conn.isAuthenticated) return false
            val rmEnabled = try {
                ReconnectionManager.getInstanceFor(conn).isAutomaticReconnectEnabled
            } catch (_: Exception) {
                false
            }
            if (!rmEnabled || !isSmackReconnecting) return false
            val now = System.currentTimeMillis()
            val startedAt = smackReconnectStartedAtMs
            val lastTick = lastSmackReconnectTickAtMs
            if (startedAt > 0L && (now - startedAt) > SMACK_RECONNECT_STALE_MS) {
                return false
            }
            if (lastTick > 0L && (now - lastTick) > SMACK_RECONNECT_TICK_STALE_MS) {
                return false
            }
            return true
        }

    var onBeforeConnectPrepared: ((XMPPTCPConnection) -> Unit)? = null
    var onSessionStarted: ((XMPPTCPConnection) -> Unit)? = null
    var onSessionReset: (() -> Unit)? = null
    var onReconnectedAuthenticated: ((XMPPTCPConnection, Boolean) -> Unit)? = null
    var onCarbonMessageReceived: ((org.jivesoftware.smackx.carbons.packet.CarbonExtension.Direction, org.jivesoftware.smack.packet.Message, org.jivesoftware.smack.packet.Message) -> Unit)? = null
    var onOwnAvatarHashUpdated: ((String?) -> Unit)? = null
    var onReconnectFallbackNeeded: ((String) -> Unit)? = null
    private var activeCarbonListener: org.jivesoftware.smackx.carbons.CarbonCopyReceivedListener? = null

    @Volatile
    private var ownAvatarPhotoHash: String? = null

    @Volatile
    private var lastUserPresence: UserPresence = UserPresence.ONLINE

    @Volatile
    private var lastStatusMessage: String = ""

    @Volatile
    private var lastIncomingStanzaTimeMs: Long = System.currentTimeMillis()

    fun getLastActivityElapsedMs(): Long =
        System.currentTimeMillis() - lastIncomingStanzaTimeMs

    fun notifyIncomingStanzaReceived() {
        lastIncomingStanzaTimeMs = System.currentTimeMillis()
    }

    private val presenceSequenceMap = ConcurrentHashMap<String, Long>()
    private val presenceSequenceCounter = AtomicLong(0L)

    private val sessionResetListeners = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()

    fun addSessionResetListener(listener: () -> Unit) {
        if (!sessionResetListeners.contains(listener)) {
            sessionResetListeners.add(listener)
        }
    }

    fun removeSessionResetListener(listener: () -> Unit) {
        sessionResetListeners.remove(listener)
    }

    fun sessionResetListenerCount(): Int = sessionResetListeners.size

    private fun notifySessionResetListeners() {
        onSessionReset?.invoke()
        sessionResetListeners.forEach { listener ->
            runCatching { listener.invoke() }
        }
    }

    var onConnectionLostOrClosed: (() -> Unit)? = null

    private fun accountTag(): String {
        val c = _credentials.value
        return c.jid.ifBlank {
            if (c.username.isNotBlank() && c.domain.isNotBlank()) "${c.username}@${c.domain}" else "unknown"
        }
    }

    fun disableAutoReconnection(reason: String) {
        disableReconnectionQuietly(tcpConnection, reason)
        val inflight = connectingConnection
        if (inflight !== tcpConnection) {
            disableReconnectionQuietly(inflight, reason)
        }
    }

    fun enableAutoReconnectionIfAuthenticated() {
        val conn = tcpConnection ?: return
        if (conn.isConnected && conn.isAuthenticated) {
            runCatching {
                ReconnectionManager.getInstanceFor(conn).enableAutomaticReconnection()
            }
        }
    }

    private fun disableReconnectionQuietly(conn: XMPPConnection?, reason: String) {
        isSmackReconnecting = false
        smackReconnectStartedAtMs = 0L
        lastSmackReconnectTickAtMs = 0L
        closingForResumption = false
        if (conn is org.jivesoftware.smack.AbstractXMPPConnection) {
            try {
                ReconnectionManager.getInstanceFor(conn).disableAutomaticReconnection()
            } catch (re: Exception) {
                Log.w(TAG, "[${accountTag()}] Failed disabling ReconnectionManager ($reason): ${re.message}")
            }
        }
    }

    private val smackConnectionListener = object : ConnectionListener {
        override fun connected(connection: XMPPConnection) {
            if (connection !== tcpConnection && connection !== connectingConnection) return
            Log.d(TAG, "[${accountTag()}] Smack connected to ${connection.host}:${connection.port}")
            if (connection.isAuthenticated) {
                _connectionStatus.value = ConnectionStatus.CONNECTED
            } else {
                _connectionStatus.value = ConnectionStatus.AUTHENTICATING
            }
        }

        override fun authenticated(connection: XMPPConnection, resumed: Boolean) {
            if (connection !== tcpConnection && connection !== connectingConnection) return
            val acct = accountTag()
            Log.i(TAG, "[$acct] Smack authenticated as ${connection.user} (resumed=$resumed, connectInProgress=$connectInProgress)")
            isSmackReconnecting = false
            smackReconnectStartedAtMs = 0L
            lastSmackReconnectTickAtMs = 0L
            closingForResumption = false
            lastAuthResumed = resumed
            lastIncomingStanzaTimeMs = System.currentTimeMillis()
            if (tcpConnection == null && connection === connectingConnection && connection is XMPPTCPConnection) {
                tcpConnection = connection
                if (activeConnectionSocket == null) {
                    activeConnectionSocket = connectingSocket
                }
            }
            try {
                connection.replyTimeout = DEFAULT_POST_LOGIN_REPLY_TIMEOUT_MS
            } catch (e: Exception) {
                Log.w(TAG, "[$acct] Failed applying post-auth replyTimeout: ${e.message}")
            }
            if (connection.isAuthenticated) {
                _connectionStatus.value = ConnectionStatus.CONNECTED
                _lastError.value = null
                _lastErrorType.value = null
            }
            if (!resumed && connection is XMPPTCPConnection) {
                Xep0402BookmarksManager.clearCacheForConnection(connection)
                Log.i(TAG, "[$acct] New XMPP session started (resumed=false); invoking onSessionStarted.")
                onSessionStarted?.invoke(connection)
            }
            if (!connectInProgress && connection is XMPPTCPConnection) {
                onReconnectedAuthenticated?.invoke(connection, resumed)
            }
        }

        override fun connectionClosed() {
            val isActiveOrConnecting = tcpConnection != null || connectingConnection != null
            if (!isActiveOrConnecting) return
            // Note: we cannot rely on tcpConnection/connectingConnection if this fires synchronously right after safeDisconnect,
            // so ignore callbacks explicitly coming from another connection instance.
            Log.i(TAG, "[${accountTag()}] Smack connection closed normally (trigger=stream_closed).")
            val wasResumptionClose = closingForResumption
            closingForResumption = false
            Xep0402BookmarksManager.clearCacheForConnection(tcpConnection)
            isSmackReconnecting = false
            smackReconnectStartedAtMs = 0L
            lastSmackReconnectTickAtMs = 0L
            _connectionStatus.value = ConnectionStatus.DISCONNECTED
            onConnectionLostOrClosed?.invoke()
            if (wasResumptionClose) {
                val closedConn = tcpConnection
                pingFallbackScope.launch {
                    delay(500L)
                    if (closedConn != null && tcpConnection === closedConn && !closedConn.isAuthenticated && !isAutoReconnecting) {
                        Log.w(TAG, "[${accountTag()}] Stream resumption close ended with normal connectionClosed(); notifying fallback.")
                        onReconnectFallbackNeeded?.invoke("resumption_closed")
                    }
                }
            }
        }

        override fun connectionClosedOnError(e: Exception) {
            val conn = tcpConnection
            if (conn == null && connectingConnection == null) return
            val acct = accountTag()
            val classified = classifyConnectionError(e, _credentials.value.domain)
            val isConflict = classified.errorType == ConnectionErrorType.CONFLICT
            val isTransient = !isConflict && isTransientSocketDisconnect(e)
            closingForResumption = false
            Xep0402BookmarksManager.clearCacheForConnection(conn)
            if (isTransient) {
                val rmEnabled = conn?.let {
                    runCatching { ReconnectionManager.getInstanceFor(it).isAutomaticReconnectEnabled }.getOrDefault(false)
                } == true
                if (rmEnabled) {
                    isSmackReconnecting = true
                    val now = System.currentTimeMillis()
                    if (smackReconnectStartedAtMs == 0L) smackReconnectStartedAtMs = now
                    lastSmackReconnectTickAtMs = now
                }
                Log.w(
                    TAG,
                    "[$acct] Disconnected (reason=${e.javaClass.simpleName}: ${e.message}, errorType=${classified.errorType}, reconnectOwner=${if (rmEnabled) "Smack" else "fallback"})."
                )
                _lastError.value = "Koneksi terputus sementara, menyambung ulang..."
                _lastErrorType.value = classified.errorType
            } else {
                Log.e(
                    TAG,
                    "[$acct] Disconnected non-transient (errorType=${classified.errorType}, reason=${e.message}); disabling Smack ReconnectionManager.",
                    e
                )
                _lastError.value = classified.friendlyMessage
                _lastErrorType.value = classified.errorType
                disableReconnectionQuietly(conn, "non-transient ${classified.errorType}")
            }
            _connectionStatus.value = ConnectionStatus.ERROR
            onConnectionLostOrClosed?.invoke()
        }
    }

    fun setCredentials(newCredentials: XmppCredentials) {
        val previousPassword = _credentials.value.password
        _credentials.value = newCredentials
        if (newCredentials.password.isNotBlank() && newCredentials.password != previousPassword) {
            clearLastError()
        }
    }

    fun updateCredentialsFromAccount(
        account: XmppAccount,
        password: String = "",
        resource: String = _credentials.value.resource.takeIf { it.startsWith("InChat.") }
            ?: XmppCredentials.generateUniqueResource()
    ) {
        val previousPassword = _credentials.value.password
        _credentials.value = XmppCredentials.fromAccount(account, password, resource)
        if (password.isNotBlank() && password != previousPassword) {
            clearLastError()
        }
    }

    fun clearCredentials() {
        _credentials.value = XmppCredentials()
        ownAvatarPhotoHash = null
        clearLastError()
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

    fun closeSocketForStreamResumption(reason: String = "Koneksi terputus (Probe ping gagal)") {
        val acct = accountTag()
        val conn = tcpConnection ?: return
        Log.w(TAG, "[$acct] Closing socket to allow Smack stream resumption (reason=$reason)")
        closingForResumption = true
        try {
            ReconnectionManager.getInstanceFor(conn).enableAutomaticReconnection()
        } catch (_: Exception) {}
        var closedSocket = false
        try {
            val sock = activeConnectionSocket
            if (sock != null && !sock.isClosed) {
                sock.close()
                closedSocket = true
            }
        } catch (e: Exception) {
            Log.w(TAG, "[$acct] Error closing socket for resumption: ${e.message}")
        }
        if (!closedSocket) {
            try {
                conn.instantShutdown()
            } catch (e: Exception) {
                Log.w(TAG, "[$acct] instantShutdown fallback failed during stream resumption: ${e.message}")
            }
        }
    }

    fun forceConnectionErrorAndShutdown(errorMessage: String = "Koneksi terputus (Probe ping gagal)") {
        val acct = accountTag()
        val conn = tcpConnection
        disableReconnectionQuietly(conn, "forceConnectionErrorAndShutdown")
        try {
            activeConnectionSocket?.let { sock ->
                if (!sock.isClosed) sock.close()
            }
        } catch (_: Exception) {}
        try {
            conn?.instantShutdown()
        } catch (e: Exception) {
            Log.w(TAG, "[$acct] instantShutdown error during probe failure: ${e.message}")
        }
        activeConnectionSocket = null
        Log.w(TAG, "[$acct] Forced connection error shutdown (reason=$errorMessage, errorType=NETWORK)")
        _connectionStatus.value = ConnectionStatus.ERROR
        _lastError.value = errorMessage
        _lastErrorType.value = ConnectionErrorType.NETWORK
        onConnectionLostOrClosed?.invoke()
    }

    /**
     * Initializes Smack configuration and establishes TCP connection + login.
     * Implements XEP-0199 (XMPP Ping) and XEP-0184 (Message Delivery Receipts).
     */
    suspend fun connectAndLogin(
        overrideCredentials: XmppCredentials? = null,
        forceReconnect: Boolean = false
    ): Result<XMPPTCPConnection> = withContext(Dispatchers.IO) {
        if (overrideCredentials != null) {
            val previousPassword = _credentials.value.password
            _credentials.value = overrideCredentials
            if (overrideCredentials.password.isNotBlank() && overrideCredentials.password != previousPassword) {
                clearLastError()
            }
        }
        val creds = _credentials.value

        val rawDomain = creds.domain.ifBlank { creds.jid.substringAfter("@", "").substringBefore("/") }
        val cleanDomain = sanitizeDomain(rawDomain)
        val cleanHost = sanitizeHost(creds.host)
        val username = creds.username.trim().ifBlank { creds.jid.substringBefore("@", "").trim() }
        val targetBareJid = if (username.isNotBlank() && cleanDomain.isNotBlank()) "$username@$cleanDomain" else ""

        val existingConn = tcpConnection
        if (!forceReconnect && existingConn != null && existingConn.isConnected && existingConn.isAuthenticated) {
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
                Log.i(TAG, "[$targetBareJid] Already connected and authenticated. Reusing active connection.")
                _connectionStatus.value = ConnectionStatus.CONNECTED
                clearLastError()
                return@withContext Result.success(existingConn)
            } else {
                Log.i(TAG, "[$targetBareJid] Active connection ($activeBareJid on $activeDomain) differs; disconnecting old connection.")
                safeDisconnectInternal()
            }
        }

        if (username.isBlank()) {
            val err = IllegalArgumentException("Username tidak boleh kosong.")
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = err.message
            _lastErrorType.value = ConnectionErrorType.UNKNOWN
            return@withContext Result.failure(err)
        }
        if (cleanDomain.isBlank()) {
            val err = IllegalArgumentException("Domain XMPP tidak boleh kosong.")
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = err.message
            _lastErrorType.value = ConnectionErrorType.UNKNOWN
            return@withContext Result.failure(err)
        }
        if (creds.port == 5223 && !creds.useTls) {
            val msg = "Port 5223 membutuhkan Direct TLS. Aktifkan TLS atau gunakan port 5222."
            val err = IllegalArgumentException(msg)
            Log.w(TAG, "[$targetBareJid] $msg")
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = msg
            _lastErrorType.value = ConnectionErrorType.TLS_REQUIRED
            return@withContext Result.failure(err)
        }
        if (creds.password.isBlank()) {
            val msg = "Autentikasi gagal: Password diperlukan untuk akun ini."
            val err = SmackException.SmackSaslException(msg)
            Log.w(TAG, "[$targetBareJid] connectAndLogin aborted: password is required but none provided.")
            _connectionStatus.value = ConnectionStatus.ERROR
            _lastError.value = msg
            _lastErrorType.value = ConnectionErrorType.AUTH_FAILED
            return@withContext Result.failure(err)
        }

        val now = System.currentTimeMillis()
        val smackReconnectTimedOut = isSmackReconnecting &&
            smackReconnectStartedAtMs > 0L &&
            (
                (now - smackReconnectStartedAtMs) > SMACK_RECONNECT_STALE_MS ||
                    (lastSmackReconnectTickAtMs > 0L && (now - lastSmackReconnectTickAtMs) > SMACK_RECONNECT_TICK_STALE_MS)
                )
        if (smackReconnectTimedOut) {
            Log.w(
                TAG,
                "[$targetBareJid] Smack ReconnectionManager stale for >${SMACK_RECONNECT_STALE_MS}ms; clearing flag for recovery."
            )
            disableReconnectionQuietly(tcpConnection, "stale timeout")
        }

        if (!forceReconnect && isAutoReconnecting) {
            Log.w(
                TAG,
                "[$targetBareJid] connectAndLogin skipped: connect or Smack ReconnectionManager already active (status=${_connectionStatus.value}, smackReconnecting=$isSmackReconnecting)."
            )
            return@withContext Result.failure(IllegalStateException("Reconnect sedang berjalan"))
        }

        if (!connectMutex.tryLock()) {
            if (!forceReconnect) {
                Log.w(TAG, "[$targetBareJid] connectAndLogin aborted: connectMutex already locked by another caller.")
                return@withContext Result.failure(IllegalStateException("Reconnect sedang berjalan"))
            }
            Log.w(TAG, "[$targetBareJid] forceReconnect cancelling hung in-flight connect attempt.")
            connectGeneration.incrementAndGet()
            val prevConnectingSock = connectingSocket
            connectingSocket = null
            runCatching { prevConnectingSock?.close() }
            val prevConnectingConn = connectingConnection
            connectingConnection = null
            shutdownCancelledConnection(prevConnectingConn)
            val acquired = withTimeoutOrNull(3_000L) {
                connectMutex.lock()
                true
            } ?: false
            if (!acquired) {
                Log.w(TAG, "[$targetBareJid] forceReconnect could not acquire connectMutex within 3s.")
                return@withContext Result.failure(IllegalStateException("Gagal membatalkan koneksi sebelumnya"))
            }
        }

        val myGen = connectGeneration.get()
        val loginFlowStartNanos = System.nanoTime()
        var localConnection: XMPPTCPConnection? = null
        var trackedSocket: java.net.Socket? = null
        try {
            connectAttemptActive.set(true)
            connectInProgress = true
            if (myGen != connectGeneration.get()) {
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                return@withContext Result.failure(kotlinx.coroutines.CancellationException("Koneksi dibatalkan"))
            }
            val existing = tcpConnection
            if (!forceReconnect && existing != null && existing.isConnected && existing.isAuthenticated) {
                val activeBare = existing.user?.asBareJid()?.toString().orEmpty()
                if (activeBare.equals(targetBareJid, ignoreCase = true) || targetBareJid.isBlank()) {
                    Log.i(TAG, "[$targetBareJid] connectAndLogin: connection already active and authenticated, reusing session.")
                    _connectionStatus.value = ConnectionStatus.CONNECTED
                    clearLastError()
                    return@withContext Result.success(existing)
                }
            }

            _connectionStatus.value = ConnectionStatus.CONNECTING
            clearLastError()

            safeDisconnectInternal()

            Log.i(TAG, "Initializing XMPP connection to ${cleanHost.ifBlank { "SRV($cleanDomain)" }}:${creds.port} (domain=$cleanDomain)")

            val domainJid = JidCreate.domainBareFrom(cleanDomain)
            val resource = creds.resource.ifBlank { XmppCredentials.generateUniqueResource() }
            // Smack 4.4.8 belum memiliki XMPPTCPConnectionConfiguration.Builder.setDirectTls (tersedia di Smack 4.5+).
            // Untuk Direct TLS (XEP-0368, port 5223/443), enkripsi dilakukan langsung di level SSLSocket via setSocketFactory,
            // sehingga SecurityMode harus disabled agar Smack tidak mencoba negosiasi STARTTLS lagi di atas stream yang sudah terenkripsi.
            val isDirectTls = creds.useTls && isDirectTlsPort(creds.port)
            if (!creds.useTls) {
                Log.w(
                    TAG,
                    "PERINGATAN KEAMANAN: Pengguna menonaktifkan TLS (useTls=false) secara eksplisit untuk domain $cleanDomain. Koneksi tidak terenkripsi."
                )
            }

            data class ConnectionCandidate(
                val host: String,
                val port: Int,
                val directTls: Boolean,
                val allowSmackSrvLookup: Boolean = false
            )

            val dnsStageStartNanos = System.nanoTime()
            val resolvedStartTlsSrv = !isDirectTls && cleanHost.isBlank() && !isIpLiteral(cleanDomain)
            val rawCandidates: List<Pair<String, Int>> = when {
                isDirectTls && cleanHost.isBlank() -> {
                    val candidates = resolveDirectTlsCandidates(cleanDomain, creds.port)
                    Log.i(TAG, "[$targetBareJid] [TIMING] DNS/SRV DirectTLS (${candidates.size} kandidat) selesai dalam ${elapsedMsSince(dnsStageStartNanos)}ms")
                    candidates
                }
                resolvedStartTlsSrv -> {
                    val candidates = resolveStartTlsCandidates(cleanDomain, creds.port)
                    Log.i(TAG, "[$targetBareJid] [TIMING] DNS/SRV STARTTLS (${candidates.size} kandidat) selesai dalam ${elapsedMsSince(dnsStageStartNanos)}ms")
                    candidates
                }
                else -> {
                    Log.i(TAG, "[$targetBareJid] [TIMING] DNS/SRV dilewati (host=${cleanHost.ifBlank { cleanDomain }}:${creds.port}, directTls=$isDirectTls)")
                    listOf(cleanHost to creds.port)
                }
            }
            val directTlsCandidates: List<Pair<String, Int>> = if (cleanHost.isBlank() && rawCandidates.isNotEmpty() && !isIpLiteral(cleanDomain)) {
                val raceStartNanos = System.nanoTime()
                val winner = HybridAndroidDnsResolver.raceReachableEndpoint(rawCandidates)
                if (winner != null) {
                    val (winnerCand, winnerIp) = winner
                    HybridAndroidDnsResolver.recordPreferredAddress(winnerCand.first, winnerIp)
                    Log.i(
                        TAG,
                        "[$targetBareJid] [TIMING] HappyEyeballs winner=${winnerCand.first}:${winnerCand.second} (${winnerIp.hostAddress}) selesai dalam ${elapsedMsSince(raceStartNanos)}ms"
                    )
                    buildList {
                        add(winnerCand)
                        rawCandidates.forEach { if (it != winnerCand) add(it) }
                    }
                } else {
                    Log.w(TAG, "[$targetBareJid] [TIMING] HappyEyeballs tidak menemukan kandidat cepat setelah ${elapsedMsSince(raceStartNanos)}ms; lanjut urutan default.")
                    rawCandidates
                }
            } else {
                rawCandidates
            }

            val startTlsOnlyBareFallback = resolvedStartTlsSrv &&
                directTlsCandidates.size == 1 &&
                directTlsCandidates.first().first.equals(cleanDomain, ignoreCase = true) &&
                directTlsCandidates.first().second == creds.port

            val candidateQueue = ArrayDeque<ConnectionCandidate>()
            if (startTlsOnlyBareFallback) {
                // Leave host unset first so Smack executes its own DNS SRV lookup via HybridAndroidDnsResolver
                candidateQueue.add(ConnectionCandidate(cleanDomain, creds.port, directTls = false, allowSmackSrvLookup = true))
                candidateQueue.add(ConnectionCandidate(cleanDomain, creds.port, directTls = false, allowSmackSrvLookup = false))
            } else {
                directTlsCandidates.forEach { (h, p) ->
                    candidateQueue.add(
                        ConnectionCandidate(
                            host = h,
                            port = p,
                            directTls = isDirectTls,
                            allowSmackSrvLookup = false
                        )
                    )
                }
            }

            fun buildConfiguredConnection(
                targetHost: String,
                targetPort: Int,
                useDirectTls: Boolean,
                allowSmackSrvLookup: Boolean
            ): XMPPTCPConnection {
                val connForFactory = java.util.concurrent.atomic.AtomicReference<XMPPTCPConnection?>(null)
                val onSock: (java.net.Socket) -> Unit = { sock ->
                    trackedSocket = sock
                    if (myGen == connectGeneration.get() && connectAttemptActive.get()) {
                        connectingSocket = sock
                    }
                    val owner = connForFactory.get()
                    if (owner != null && tcpConnection === owner) {
                        activeConnectionSocket = sock
                    }
                }
                val socketFactory: javax.net.SocketFactory = if (useDirectTls) {
                    createDirectTlsSocketFactory(cleanDomain, targetPort, onSock)
                } else {
                    createKeepAliveSocketFactory(onSock)
                }
                val attemptSecurityMode = when {
                    useDirectTls -> ConnectionConfiguration.SecurityMode.disabled
                    creds.useTls -> ConnectionConfiguration.SecurityMode.required
                    else -> ConnectionConfiguration.SecurityMode.disabled
                }

                val configBuilder = XMPPTCPConnectionConfiguration.builder()
                    .setXmppDomain(domainJid)
                    .setPort(targetPort)
                    .setResource(Resourcepart.from(resource))
                    .setConnectTimeout(DEFAULT_TCP_CONNECT_TIMEOUT_MS)
                    .setSocketFactory(socketFactory)
                    .setSecurityMode(attemptSecurityMode)
                    .setSendPresence(false)
                    .setCompressionEnabled(false)

                if (creds.useTls && !useDirectTls) {
                    val tlsProtocols = resolveSupportedTlsProtocols()
                    if (tlsProtocols.isNotEmpty()) {
                        configBuilder.setEnabledSSLProtocols(tlsProtocols)
                    }
                }

                // Leave hostAddress unset so Smack resolves fresh DNS records via HybridAndroidDnsResolver
                // (native OS A/AAAA + preferred Happy Eyeballs IP ordering) across network changes.
                if (!allowSmackSrvLookup) {
                    if (useDirectTls || resolvedStartTlsSrv) {
                        if (targetHost.isNotBlank()) {
                            configBuilder.setHost(targetHost)
                        }
                    } else if (targetHost.isNotBlank() && (!targetHost.equals(cleanDomain, ignoreCase = true) || targetPort != 5222)) {
                        configBuilder.setHost(targetHost)
                    }
                }

                configBuilder.setUsernameAndPassword(username, creds.password)

                configureSmackIdentityAndCaps()
                val conn = XMPPTCPConnection(configBuilder.build())
                connForFactory.set(conn)
                // Enable Stream Management (XEP-0198) with configurable resumption flag
                conn.setUseStreamManagement(true)
                conn.setUseStreamManagementResumption(streamResumptionEnabled)
                conn.addConnectionListener(object : ConnectionListener {
                    override fun connected(connection: XMPPConnection) {
                        if (connection !== conn) return
                        smackConnectionListener.connected(connection)
                    }
                    override fun authenticated(connection: XMPPConnection, resumed: Boolean) {
                        if (connection !== conn) return
                        smackConnectionListener.authenticated(connection, resumed)
                    }
                    override fun connectionClosed() {
                        if (tcpConnection !== conn && connectingConnection !== conn) return
                        smackConnectionListener.connectionClosed()
                    }
                    override fun connectionClosedOnError(e: Exception) {
                        if (tcpConnection !== conn && connectingConnection !== conn) return
                        smackConnectionListener.connectionClosedOnError(e)
                    }
                })
                conn.addAsyncStanzaListener(
                    org.jivesoftware.smack.StanzaListener { stanza ->
                        lastIncomingStanzaTimeMs = System.currentTimeMillis()
                        try {
                            if (stanza is Presence && stanza.from != null) {
                                presenceSequenceMap[stanza.from.toString().lowercase()] =
                                    presenceSequenceCounter.incrementAndGet()
                            }
                            if (stanzaLoggingEnabled) {
                                logStanza(
                                    direction = StanzaDirection.INCOMING,
                                    rawXml = safeStanzaToXml(stanza),
                                    type = determineStanzaType(stanza)
                                )
                            }
                        } catch (t: Throwable) {
                            Log.w(TAG, "Async stanza listener warning: ${t.javaClass.simpleName}: ${t.message}")
                        }
                    },
                    org.jivesoftware.smack.filter.StanzaFilter { true }
                )
                conn.addStanzaSendingListener(
                    org.jivesoftware.smack.StanzaListener { stanza ->
                        try {
                            if (stanzaLoggingEnabled) {
                                logStanza(
                                    direction = StanzaDirection.OUTGOING,
                                    rawXml = safeStanzaToXml(stanza),
                                    type = determineStanzaType(stanza)
                                )
                            }
                        } catch (t: Throwable) {
                            Log.w(TAG, "Stanza sending listener warning: ${t.javaClass.simpleName}: ${t.message}")
                        }
                    },
                    org.jivesoftware.smack.filter.StanzaFilter { true }
                )
                conn.replyTimeout = DEFAULT_CONNECT_TIMEOUT_MS.toLong()
                return conn
            }

            var establishedConnection: XMPPTCPConnection? = null
            var lastConnectErr: Exception? = null
            var addedLegacyHostSrvFallback = false
            var addedStartTlsFallback = false
            val attemptedCandidates = HashSet<String>()
            while (candidateQueue.isNotEmpty()) {
                val candidate = candidateQueue.removeFirst()
                val targetHost = candidate.host
                val targetPort = candidate.port
                val attemptDirectTls = candidate.directTls
                val attemptAllowSmackSrv = candidate.allowSmackSrvLookup
                val candidateKey = "${targetHost.lowercase(Locale.ROOT)}:$targetPort:$attemptDirectTls:$attemptAllowSmackSrv"
                if (!attemptedCandidates.add(candidateKey)) continue
                val attemptConn = buildConfiguredConnection(targetHost, targetPort, attemptDirectTls, attemptAllowSmackSrv)
                localConnection = attemptConn

            // Setup ReconnectionManager (enabled ONLY after login succeeds)
                val reconnectionManager = ReconnectionManager.getInstanceFor(attemptConn)
                reconnectionManager.disableAutomaticReconnection()
                reconnectionManager.setReconnectionPolicy(ReconnectionManager.ReconnectionPolicy.FIXED_DELAY)
                val delaySeconds = 5 + (Math.abs(cleanDomain.hashCode() xor username.hashCode()) % 4)
                reconnectionManager.setFixedDelay(delaySeconds)
                reconnectionManager.addReconnectionListener(object : org.jivesoftware.smack.ReconnectionListener {
                    override fun reconnectingIn(seconds: Int) {
                        if (tcpConnection !== attemptConn) return
                        isSmackReconnecting = true
                        val tickNow = System.currentTimeMillis()
                        if (smackReconnectStartedAtMs == 0L) {
                            smackReconnectStartedAtMs = tickNow
                        }
                        lastSmackReconnectTickAtMs = tickNow
                        _connectionStatus.value = ConnectionStatus.CONNECTING
                        if (seconds > 0) {
                            _lastError.value = "Menyambung ulang dalam $seconds detik..."
                        }
                        if (seconds == 0) {
                            try {
                                attemptConn.replyTimeout = DEFAULT_CONNECT_TIMEOUT_MS.toLong()
                            } catch (_: Exception) {}
                            Log.i(TAG, "[$targetBareJid] Reconnect triggered by Smack ReconnectionManager.")
                        }
                    }

                    override fun reconnectionFailed(e: Exception?) {
                        if (tcpConnection !== attemptConn) return
                        val classified = classifyConnectionError(e, cleanDomain)
                        val isFatalNonTransient = e != null && (
                            classified.errorType == ConnectionErrorType.AUTH_FAILED ||
                                classified.errorType == ConnectionErrorType.TLS_CERTIFICATE ||
                                classified.errorType == ConnectionErrorType.TLS_REQUIRED ||
                                classified.errorType == ConnectionErrorType.CONFLICT
                            )
                        if (isFatalNonTransient) {
                            Log.e(
                                TAG,
                                "[$targetBareJid] Smack ReconnectionManager stopped on fatal error (type=${classified.errorType}): ${e?.message}"
                            )
                            _lastError.value = classified.friendlyMessage
                            _lastErrorType.value = classified.errorType
                            _connectionStatus.value = ConnectionStatus.ERROR
                            disableReconnectionQuietly(attemptConn, "reconnectionFailed ${classified.errorType}")
                        } else {
                            val rmStillEnabled = runCatching {
                                ReconnectionManager.getInstanceFor(attemptConn).isAutomaticReconnectEnabled
                            }.getOrDefault(false)
                            isSmackReconnecting = rmStillEnabled
                            if (!rmStillEnabled) {
                                smackReconnectStartedAtMs = 0L
                                lastSmackReconnectTickAtMs = 0L
                            }
                            Log.w(
                                TAG,
                                "[$targetBareJid] Smack ReconnectionManager attempt failed (errorType=${classified.errorType}, willRetry=$rmStillEnabled): ${e?.message}"
                            )
                        }
                    }
                })

                // Setup Entity Capabilities (XEP-0115) and Software Version (XEP-0092) BEFORE connecting
                try {
                    val sdm = org.jivesoftware.smackx.disco.ServiceDiscoveryManager.getInstanceFor(attemptConn)
                    sdm.identity = org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("client", "InChat", "phone")
                    sdm.addFeature("urn:xmpp:jingle:1")
                    sdm.addFeature("urn:xmpp:jingle:apps:rtp:1")
                    sdm.addFeature("urn:xmpp:jingle:apps:rtp:audio")
                    sdm.addFeature("urn:xmpp:jingle:apps:rtp:video")
                    sdm.addFeature("urn:xmpp:jingle:transports:ice-udp:1")
                    sdm.addFeature("urn:xmpp:jingle:apps:dtls:0")
                    sdm.addFeature("urn:xmpp:jingle:apps:rtp:rtcp-fb:0")
                    sdm.addFeature("urn:xmpp:jingle:apps:rtp:rtp-hdrext:0")
                    sdm.addFeature("urn:xmpp:jingle:apps:grouping:0")
                    sdm.addFeature("urn:ietf:rfc:5761")
                    sdm.addFeature("urn:ietf:rfc:5888")
                    sdm.addFeature("urn:xmpp:jingle-message:0")
                    sdm.addFeature("urn:xmpp:jingle:apps:file-transfer:5")
                    sdm.addFeature("urn:xmpp:jingle:transports:ibb:1")
                    sdm.addFeature("http://jabber.org/protocol/ibb")
                    sdm.addFeature("jabber:x:conference")
                    sdm.addFeature("http://jabber.org/protocol/chatstates")
                    sdm.addFeature("urn:xmpp:message-correct:0")
                    sdm.addFeature(Xep0402BookmarksManager.FEATURE_BOOKMARKS_NOTIFY)
                    val capsManager = org.jivesoftware.smackx.caps.EntityCapsManager.getInstanceFor(attemptConn)
                    if (!capsManager.entityCapsEnabled()) {
                        capsManager.enableEntityCaps()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "EntityCapsManager setup failed: ${e.message}")
                }

                try {
                    VersionManager.setAutoAppendSmackVersion(false)
                    val versionManager = VersionManager.getInstanceFor(attemptConn)
                    versionManager.setVersion("InChat", com.ndregil.inchat.core.AppBuildInfo.versionName, "Android ${Build.VERSION.RELEASE}")
                } catch (e: Exception) {
                    Log.w(TAG, "VersionManager setup failed: ${e.message}")
                }

                try {
                    onBeforeConnectPrepared?.invoke(attemptConn)
                } catch (e: Exception) {
                    Log.w(TAG, "onBeforeConnectPrepared warning: ${e.message}")
                }

                if (myGen != connectGeneration.get()) {
                    shutdownCancelledConnection(attemptConn)
                    _connectionStatus.value = ConnectionStatus.DISCONNECTED
                    return@withContext Result.failure(kotlinx.coroutines.CancellationException("Koneksi dibatalkan"))
                }

                connectingConnection = attemptConn
                val connectStageStartNanos = System.nanoTime()
                try {
                    attemptConn.connect()
                    establishedConnection = attemptConn
                    Log.i(TAG, "[$targetBareJid] [TIMING] CONNECT (DNS/TCP/TLS/stream, host=${if (attemptAllowSmackSrv) "SMACK-SRV($cleanDomain)" else targetHost.ifBlank { "SRV($cleanDomain)" }}:$targetPort, directTls=$attemptDirectTls) selesai dalam ${elapsedMsSince(connectStageStartNanos)}ms")
                    break
                } catch (ce: Exception) {
                    lastConnectErr = ce
                    Log.w(TAG, "[$targetBareJid] [TIMING] CONNECT gagal (host=${if (attemptAllowSmackSrv) "SMACK-SRV($cleanDomain)" else targetHost.ifBlank { "SRV($cleanDomain)" }}:$targetPort, directTls=$attemptDirectTls) setelah ${elapsedMsSince(connectStageStartNanos)}ms: ${ce.message}")
                    val wasCancelled = ce is kotlinx.coroutines.CancellationException || myGen != connectGeneration.get()
                    val isSecurityFatal = isTlsCertificateException(ce) ||
                        findCauseInChain(ce, SmackException.SecurityRequiredByServerException::class.java) != null ||
                        findCauseInChain(ce, SmackException.SecurityRequiredByClientException::class.java) != null
                    val isDnsError = classifyConnectionError(ce, cleanDomain).errorType == ConnectionErrorType.DNS

                    if (!wasCancelled && !isSecurityFatal && isDnsError && !isIpLiteral(cleanDomain)) {
                        if (cleanHost.isNotBlank() && !addedLegacyHostSrvFallback) {
                            addedLegacyHostSrvFallback = true
                            Log.w(
                                TAG,
                                "[$targetBareJid] Saved host '$cleanHost:${creds.port}' failed DNS; falling back to DNS SRV for domain '$cleanDomain'."
                            )
                            val fallbackPort = if (isDirectTls) 5223 else 5222
                            val srvCandidates = if (isDirectTls) {
                                resolveDirectTlsCandidates(cleanDomain, fallbackPort)
                            } else {
                                resolveStartTlsCandidates(cleanDomain, fallbackPort)
                            }
                            if (!isDirectTls && srvCandidates.size == 1 && srvCandidates.first().first.equals(cleanDomain, ignoreCase = true)) {
                                candidateQueue.addLast(ConnectionCandidate(cleanDomain, fallbackPort, directTls = false, allowSmackSrvLookup = true))
                            }
                            srvCandidates.forEach { (h, p) ->
                                candidateQueue.addLast(ConnectionCandidate(h, p, directTls = isDirectTls, allowSmackSrvLookup = false))
                            }
                        }
                        if (candidateQueue.isEmpty() && attemptDirectTls && creds.useTls && !addedStartTlsFallback) {
                            addedStartTlsFallback = true
                            Log.w(
                                TAG,
                                "[$targetBareJid] Direct TLS DNS/SRV failed for '$cleanDomain'; falling back to STARTTLS (port 5222, TLS required)."
                            )
                            val startTlsCandidates = resolveStartTlsCandidates(cleanDomain, 5222)
                            if (startTlsCandidates.size == 1 && startTlsCandidates.first().first.equals(cleanDomain, ignoreCase = true)) {
                                candidateQueue.addLast(ConnectionCandidate(cleanDomain, 5222, directTls = false, allowSmackSrvLookup = true))
                            }
                            startTlsCandidates.forEach { (h, p) ->
                                candidateQueue.addLast(ConnectionCandidate(h, p, directTls = false, allowSmackSrvLookup = false))
                            }
                        }
                    }

                    val canFailover = !wasCancelled &&
                        !isSecurityFatal &&
                        candidateQueue.isNotEmpty()
                    if (targetHost.isNotBlank()) {
                        HybridAndroidDnsResolver.clearPreferredAddress(targetHost)
                    }
                    if (canFailover) {
                        Log.w(TAG, "Candidate ${if (attemptAllowSmackSrv) "SMACK-SRV($cleanDomain)" else targetHost}:$targetPort gagal (${ce.message}); mencoba kandidat berikutnya.")
                        shutdownCancelledConnection(attemptConn)
                        connectingConnection = null
                        connectingSocket = null
                        trackedSocket = null
                        continue
                    }
                    throw ce
                }
            }

            val connectedConn = establishedConnection ?: throw (lastConnectErr ?: IllegalStateException("Tidak ada kandidat koneksi yang berhasil."))
            val activeConn = connectedConn

            _connectionStatus.value = ConnectionStatus.AUTHENTICATING
            val resourcePart = Resourcepart.from(resource)
            if (creds.password.isNotBlank()) {
                val loginStageStartNanos = System.nanoTime()
                try {
                    activeConn.login(username, creds.password, resourcePart)
                    Log.i(TAG, "[$targetBareJid] [TIMING] SASL+BIND selesai dalam ${elapsedMsSince(loginStageStartNanos)}ms")
                } catch (le: Exception) {
                    Log.w(TAG, "[$targetBareJid] [TIMING] SASL+BIND gagal setelah ${elapsedMsSince(loginStageStartNanos)}ms: ${le.message}")
                    throw le
                }
            } else {
                throw SmackException.SmackSaslException("Password diperlukan untuk autentikasi.")
            }

            if (myGen != connectGeneration.get()) {
                if (tcpConnection === activeConn) {
                    tcpConnection = null
                    activeConnectionSocket = null
                }
                shutdownCancelledConnection(activeConn)
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                return@withContext Result.failure(kotlinx.coroutines.CancellationException("Koneksi dibatalkan"))
            }

            if (!activeConn.isAuthenticated) {
                throw IllegalStateException("Autentikasi gagal: koneksi belum terautentikasi.")
            }

            connectingConnection = null
            connectingSocket = null
            tcpConnection = activeConn
            activeConnectionSocket = trackedSocket
            lastAuthResumed = false
            mucManager = MultiUserChatManager.getInstanceFor(activeConn)
            chatManager = org.jivesoftware.smack.chat2.ChatManager.getInstanceFor(activeConn)
            val connection = activeConn

            // Apply shorter post-login IQ reply timeout (15s) so dead sockets are detected faster;
            // connect/login handshake stays at 30s.
            connection.replyTimeout = DEFAULT_POST_LOGIN_REPLY_TIMEOUT_MS

            // Enable automatic reconnection only after login has succeeded
            ReconnectionManager.getInstanceFor(connection).enableAutomaticReconnection()

            // Enable Message Carbons (XEP-0280) asynchronously so slow disco/IQ replies never block CONNECTED
            pingFallbackScope.launch {
                if (tcpConnection !== connection || !connection.isAuthenticated) return@launch
                val carbonsStartNanos = System.nanoTime()
                try {
                    val carbonManager = org.jivesoftware.smackx.carbons.CarbonManager.getInstanceFor(connection)
                    activeCarbonListener?.let { oldListener ->
                        runCatching { carbonManager.removeCarbonCopyReceivedListener(oldListener) }
                    }
                    val carbonListener = org.jivesoftware.smackx.carbons.CarbonCopyReceivedListener { direction, carbonMessage, wrappingMessage ->
                        if (tcpConnection !== connection) return@CarbonCopyReceivedListener
                        onCarbonMessageReceived?.invoke(direction, carbonMessage, wrappingMessage)
                    }
                    activeCarbonListener = carbonListener
                    carbonManager.addCarbonCopyReceivedListener(carbonListener)
                    val carbonsSupported = carbonManager.isSupportedByServer
                    if (carbonsSupported && tcpConnection === connection && connection.isAuthenticated) {
                        carbonManager.enableCarbons()
                    }
                    Log.i(TAG, "[$targetBareJid] [TIMING] CARBONS (async, supported=$carbonsSupported) selesai dalam ${elapsedMsSince(carbonsStartNanos)}ms")
                } catch (e: Exception) {
                    Log.w(TAG, "[$targetBareJid] [TIMING] CARBONS (async) gagal setelah ${elapsedMsSince(carbonsStartNanos)}ms: ${e.message}")
                }
            }

            // Enable XMPP Ping (XEP-0199) to keep-alive
            val pingManager = org.jivesoftware.smackx.ping.PingManager.getInstanceFor(connection)
            pingManager.pingInterval = DEFAULT_PING_INTERVAL_SECONDS
            activePingFailedListener?.let { oldListener ->
                try {
                    pingManager.unregisterPingFailedListener(oldListener)
                } catch (e: Exception) {
                    Log.w(TAG, "[$targetBareJid] Failed unregistering previous PingFailedListener: ${e.message}")
                }
            }
            val pingVerifyInProgress = AtomicBoolean(false)
            val pingListener = org.jivesoftware.smackx.ping.PingFailedListener {
                if (tcpConnection !== connection || !connection.isAuthenticated) {
                    Log.d(TAG, "[$targetBareJid] Ignoring PingFailedListener callback from stale/unauthenticated connection.")
                    return@PingFailedListener
                }

                val activityElapsedMs = getLastActivityElapsedMs()
                if (activityElapsedMs < 90_000L) {
                    Log.d(
                        TAG,
                        "[$targetBareJid] Ignoring PingFailedListener: stanza activity occurred ${activityElapsedMs}ms ago (<90s)."
                    )
                    return@PingFailedListener
                }
                if (!pingVerifyInProgress.compareAndSet(false, true)) {
                    Log.d(TAG, "[$targetBareJid] Ping verification already in progress; ignoring duplicate PingFailedListener.")
                    return@PingFailedListener
                }

                pingFallbackScope.launch {
                    try {
                        delay(1_500L)
                        if (tcpConnection !== connection || !connection.isAuthenticated) return@launch

                        val elapsedBeforeConfirm = getLastActivityElapsedMs()
                        if (elapsedBeforeConfirm < 90_000L) {
                            Log.d(TAG, "[$targetBareJid] Aborting ping failure teardown: recent stanza activity (${elapsedBeforeConfirm}ms ago).")
                            return@launch
                        }

                        val confirmOk = try {
                            pingManager.pingMyServer(false, 15_000L)
                        } catch (_: Exception) {
                            false
                        }
                        val elapsedAfterConfirm = getLastActivityElapsedMs()
                        if (confirmOk || elapsedAfterConfirm < 25_000L) {
                            Log.i(
                                TAG,
                                "[$targetBareJid] Confirmation ping/activity succeeded (confirmOk=$confirmOk, activityElapsed=${elapsedAfterConfirm}ms); keeping connection alive."
                            )
                            return@launch
                        }
                        if (tcpConnection !== connection || !connection.isAuthenticated) return@launch

                        val wasConnected = connection.isConnected
                        Log.w(
                            TAG,
                            "[$targetBareJid] Confirmation ping failed! (wasConnected=$wasConnected, activityElapsed=${elapsedAfterConfirm}ms) Closing dead socket for Smack ReconnectionManager recovery."
                        )

                        try {
                            ReconnectionManager.getInstanceFor(connection).enableAutomaticReconnection()
                        } catch (re: Exception) {
                            Log.w(TAG, "[$targetBareJid] Failed ensuring ReconnectionManager enabled on ping failure: ${re.message}")
                        }

                        val closedUnderlyingSocket = if (wasConnected) {
                            try {
                                val sock = activeConnectionSocket ?: trackedSocket
                                if (sock != null && !sock.isClosed) {
                                    sock.close()
                                    true
                                } else {
                                    false
                                }
                            } catch (se: Exception) {
                                Log.w(TAG, "[$targetBareJid] Closing socket on ping failure warning: ${se.message}")
                                false
                            }
                        } else {
                            false
                        }

                        if (wasConnected && !closedUnderlyingSocket) {
                            try {
                                connection.instantShutdown()
                            } catch (e: Exception) {
                                Log.w(TAG, "[$targetBareJid] instantShutdown error after ping failure: ${e.message}")
                            }
                        }

                        delay(1_200L)
                        if (tcpConnection !== connection || connection.isAuthenticated) return@launch
                        if (connection.isConnected) {
                            Log.w(TAG, "[$targetBareJid] Connection still open 1.2s after PingFailedListener; forcing instantShutdown.")
                            runCatching { connection.instantShutdown() }
                        }
                        if (!isAutoReconnecting &&
                            !isSmackReconnecting &&
                            _connectionStatus.value != ConnectionStatus.CONNECTING &&
                            _connectionStatus.value != ConnectionStatus.AUTHENTICATING
                        ) {
                            _lastError.value = "Koneksi terputus (Ping gagal)"
                            _lastErrorType.value = ConnectionErrorType.NETWORK
                            _connectionStatus.value = ConnectionStatus.ERROR
                            onConnectionLostOrClosed?.invoke()
                            Log.w(TAG, "[$targetBareJid] Smack ReconnectionManager not active after PingFailedListener; notifying fallback.")
                            onReconnectFallbackNeeded?.invoke("ping_failed")
                        }
                    } finally {
                        pingVerifyInProgress.set(false)
                    }
                }
            }
            activePingFailedListener = pingListener
            pingManager.registerPingFailedListener(pingListener)

            // Delivery Receipts (XEP-0184)
            val deliveryReceiptManager = org.jivesoftware.smackx.receipts.DeliveryReceiptManager.getInstanceFor(connection)
            deliveryReceiptManager.autoReceiptMode = org.jivesoftware.smackx.receipts.DeliveryReceiptManager.AutoReceiptMode.always
            deliveryReceiptManager.autoAddDeliveryReceiptRequests()

            Log.i(TAG, "[$targetBareJid] [TIMING] TOTAL connect+login selesai dalam ${elapsedMsSince(loginFlowStartNanos)}ms")
            _connectionStatus.value = ConnectionStatus.CONNECTED
            clearLastError()
            Result.success(connection)
        } catch (e: Exception) {
            val totalElapsedMs = elapsedMsSince(loginFlowStartNanos)
            val wasCancelled = e is kotlinx.coroutines.CancellationException || myGen != connectGeneration.get()
            if (wasCancelled) {
                Log.i(TAG, "[$targetBareJid] Connect/Login cancelled after ${totalElapsedMs}ms (${e.message})")
                shutdownCancelledConnection(localConnection)
                safeDisconnectInternal()
                _connectionStatus.value = ConnectionStatus.DISCONNECTED
                return@withContext Result.failure(e)
            }
            val isTransient = isTransientSocketDisconnect(e)
            if (isTransient) {
                Log.w(TAG, "[$targetBareJid] Connect/Login interrupted (network/transient) after ${totalElapsedMs}ms: ${extractDeepestMessage(e)}")
            } else {
                Log.e(TAG, "[$targetBareJid] Connect/Login failed after ${totalElapsedMs}ms: ${e.message}", e)
            }
            _connectionStatus.value = ConnectionStatus.ERROR
            val classified = classifyConnectionError(e, cleanDomain)
            _lastError.value = classified.friendlyMessage
            _lastErrorType.value = classified.errorType

            localConnection?.let { failedConn ->
                try {
                    ReconnectionManager.getInstanceFor(failedConn).disableAutomaticReconnection()
                } catch (re: Exception) {
                    Log.w(TAG, "[$targetBareJid] Failed disabling ReconnectionManager on failed connection: ${re.message}")
                }
                try {
                    failedConn.removeConnectionListener(smackConnectionListener)
                    if (failedConn.isConnected) {
                        failedConn.disconnect()
                    } else {
                        failedConn.instantShutdown()
                    }
                } catch (de: Exception) {
                    Log.w(TAG, "[$targetBareJid] Failed disconnecting local connection after error: ${de.message}")
                }
            }
            safeDisconnectInternal()
            Result.failure(e)
        } finally {
            connectingConnection = null
            connectingSocket = null
            connectInProgress = false
            connectAttemptActive.set(false)
            if (connectMutex.isLocked) {
                connectMutex.unlock()
            }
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

    fun setOwnAvatarPhotoHash(hash: String?) {
        ownAvatarPhotoHash = hash?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
    }

    fun getOwnAvatarPhotoHash(): String? = ownAvatarPhotoHash

    fun currentUserPresence(): UserPresence = lastUserPresence

    fun currentStatusMessage(): String = lastStatusMessage

    fun applyPresenceExtensions(
        builder: PresenceBuilder,
        connection: XMPPTCPConnection? = tcpConnection,
        userPresence: UserPresence = lastUserPresence,
        statusMessage: String? = lastStatusMessage,
        avatarHash: String? = ownAvatarPhotoHash
    ): PresenceBuilder {
        if (userPresence == UserPresence.OFFLINE) {
            builder.ofType(Presence.Type.unavailable)
                .setStatus(statusMessage?.ifBlank { "Offline" } ?: "Offline")
            return builder
        }

        val mode = when (userPresence) {
            UserPresence.ONLINE -> Presence.Mode.available
            UserPresence.CHAT -> Presence.Mode.chat
            UserPresence.AWAY -> Presence.Mode.away
            UserPresence.XA -> Presence.Mode.xa
            UserPresence.DND -> Presence.Mode.dnd
            UserPresence.OFFLINE -> null
        }

        builder.ofType(Presence.Type.available)
        if (!statusMessage.isNullOrBlank()) {
            builder.setStatus(statusMessage)
        }
        if (mode != null) {
            builder.setMode(mode)
        }

        val capsVer = try {
            connection?.let {
                org.jivesoftware.smackx.caps.EntityCapsManager.getInstanceFor(it)?.capsVersionAndHash
            }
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

        val cleanHash = avatarHash?.trim()?.lowercase()
        if (!cleanHash.isNullOrBlank()) {
            builder.overrideExtension(
                org.jivesoftware.smack.packet.StandardExtensionElement
                    .builder("x", "vcard-temp:x:update")
                    .addElement("photo", cleanHash)
                    .build()
            )
        } else if (avatarHash != null) {
            builder.overrideExtension(
                org.jivesoftware.smack.packet.StandardExtensionElement
                    .builder("x", "vcard-temp:x:update")
                    .addElement("photo", "")
                    .build()
            )
        }

        return builder
    }

    fun buildUnifiedPresence(
        connection: XMPPTCPConnection? = tcpConnection,
        userPresence: UserPresence = lastUserPresence,
        statusMessage: String? = lastStatusMessage,
        to: org.jxmpp.jid.Jid? = null,
        avatarHash: String? = ownAvatarPhotoHash
    ): Presence {
        val builder = PresenceBuilder.buildPresence()
        if (to != null) {
            builder.to(to)
        }
        return applyPresenceExtensions(
            builder = builder,
            connection = connection,
            userPresence = userPresence,
            statusMessage = statusMessage,
            avatarHash = avatarHash
        ).build()
    }

    suspend fun updatePresence(
        userPresence: UserPresence,
        statusMessage: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        lastUserPresence = userPresence
        if (statusMessage != null) {
            lastStatusMessage = statusMessage
        } else if (userPresence == UserPresence.OFFLINE) {
            lastStatusMessage = "Offline"
        }

        val conn = tcpConnection
        if (conn == null || !conn.isAuthenticated) return@withContext Result.failure(IllegalStateException("Unauthenticated"))

        try {
            val presence = buildUnifiedPresence(
                connection = conn,
                userPresence = userPresence,
                statusMessage = statusMessage ?: lastStatusMessage,
                avatarHash = ownAvatarPhotoHash
            )
            conn.sendStanza(presence)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun broadcastPresenceWithPhotoHash(explicitAvatarHash: String?): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = tcpConnection
        if (conn == null || !conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Unauthenticated"))
        }
        try {
            val activePresence = if (lastUserPresence == UserPresence.OFFLINE) UserPresence.ONLINE else lastUserPresence
            val presence = buildUnifiedPresence(
                connection = conn,
                userPresence = activePresence,
                statusMessage = lastStatusMessage,
                avatarHash = explicitAvatarHash
            )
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

    private fun shutdownCancelledConnection(conn: XMPPTCPConnection?) {
        if (conn == null) return
        try {
            ReconnectionManager.getInstanceFor(conn).disableAutomaticReconnection()
        } catch (_: Exception) {}
        try {
            conn.removeConnectionListener(smackConnectionListener)
            conn.instantShutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Failed shutting down cancelled connection: ${e.message}")
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        connectGeneration.incrementAndGet()
        val inflight = connectingConnection
        connectingConnection = null
        if (inflight != null && inflight !== tcpConnection) {
            shutdownCancelledConnection(inflight)
        }
        val hadConnection = tcpConnection != null
        sendUnavailablePresence()
        safeDisconnectInternal()
        if (!hadConnection) {
            notifySessionResetListeners()
        }
        clearLastError()
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
    }

    private fun createKeepAliveSocketFactory(
        onSocketCreated: ((java.net.Socket) -> Unit)? = null
    ): javax.net.SocketFactory {
        val defaultFactory = javax.net.SocketFactory.getDefault()
        return object : javax.net.SocketFactory() {
            private fun configure(socket: java.net.Socket): java.net.Socket {
                try {
                    socket.keepAlive = true
                    socket.tcpNoDelay = true
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to configure socket keepAlive/tcpNoDelay: ${e.message}")
                }
                onSocketCreated?.invoke(socket)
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
     * - Mengaktifkan TLSv1.2 & TLSv1.3 (bila didukung) dan ALPN "xmpp-client" pada API 29+.
     * - Mengaktifkan verifikasi hostname terhadap domain XMPP (endpointIdentificationAlgorithm = "HTTPS" + HttpsURLConnection.getDefaultHostnameVerifier()).
     * - Menjaga soTimeout sebesar DEFAULT_CONNECT_TIMEOUT_MS selama startHandshake lalu mengembalikannya ke timeout yang diminta Smack.
     * - Mendelegasikan seluruh opsi socket Socket API secara penuh.
     */
    private fun createDirectTlsSocketFactory(
        xmppDomain: String,
        defaultPort: Int = 5223,
        onSocketCreated: ((java.net.Socket) -> Unit)? = null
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

        fun configureAndVerifySslSocket(
            sslSocket: javax.net.ssl.SSLSocket,
            requestedSoTimeout: Int
        ) {
            configureKeepAlive(sslSocket)
            try {
                sslSocket.soTimeout = DEFAULT_TLS_HANDSHAKE_TIMEOUT_MS
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengatur soTimeout handshake Direct TLS: ${e.message}")
            }

            try {
                val supportedProtocols = resolveSupportedTlsProtocols(sslSocket.supportedProtocols)
                if (supportedProtocols.isNotEmpty()) {
                    sslSocket.enabledProtocols = supportedProtocols
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengatur enabledProtocols TLSv1.2/TLSv1.3: ${e.message}")
            }

            try {
                val params = sslSocket.sslParameters
                params.endpointIdentificationAlgorithm = "HTTPS"
                if (!isIpLiteral(xmppDomain)) {
                    try {
                        params.serverNames = listOf(javax.net.ssl.SNIHostName(xmppDomain))
                    } catch (sniErr: Exception) {
                        Log.w(TAG, "Gagal mengatur SNIHostName ($xmppDomain): ${sniErr.message}")
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try {
                        params.applicationProtocols = arrayOf("xmpp-client")
                    } catch (alpnErr: Exception) {
                        Log.w(TAG, "Gagal mengatur ALPN xmpp-client: ${alpnErr.message}")
                    }
                }
                sslSocket.sslParameters = params
            } catch (e: Exception) {
                Log.w(TAG, "Unable to set SSLParameters on SSLSocket: ${e.message}")
            }

            val tlsStartNanos = System.nanoTime()
            try {
                sslSocket.startHandshake()
                Log.i(TAG, "[$xmppDomain] [TIMING] TLS handshake (DirectTLS, proto=${sslSocket.session?.protocol ?: "?"}) selesai dalam ${elapsedMsSince(tlsStartNanos)}ms")
                val verified = javax.net.ssl.HttpsURLConnection
                    .getDefaultHostnameVerifier()
                    .verify(xmppDomain, sslSocket.session)
                if (!verified) {
                    throw javax.net.ssl.SSLPeerUnverifiedException(
                        "Verifikasi hostname gagal untuk domain XMPP '$xmppDomain'"
                    )
                }
                if (requestedSoTimeout >= 0) {
                    sslSocket.soTimeout = requestedSoTimeout
                }
            } catch (e: Exception) {
                Log.w(TAG, "[$xmppDomain] [TIMING] TLS handshake (DirectTLS) gagal setelah ${elapsedMsSince(tlsStartNanos)}ms: ${e.message}")
                try {
                    sslSocket.close()
                } catch (ce: Exception) {
                    Log.w(TAG, "Failed closing Direct TLS socket after handshake error: ${ce.message}")
                }
                throw e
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
                val tcpStartNanos = System.nanoTime()
                raw.connect(hostAddress, DEFAULT_TCP_CONNECT_TIMEOUT_MS)
                Log.i(TAG, "[$xmppDomain] [TIMING] TCP connect (DirectTLS $hostAddress) selesai dalam ${elapsedMsSince(tcpStartNanos)}ms")
                val sslSocket = delegateSslFactory.createSocket(
                    raw,
                    xmppDomain,
                    port,
                    true
                ) as javax.net.ssl.SSLSocket
                configureAndVerifySslSocket(sslSocket, 0)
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
            override fun createSocket(): java.net.Socket = (object : java.net.Socket() {
                private val stateLock = Any()
                @Volatile
                private var activeSslSocket: javax.net.ssl.SSLSocket? = null
                @Volatile
                private var connectingRawSocket: java.net.Socket? = null
                @Volatile
                private var isClosedFlag: Boolean = false
                private var pendingSoTimeout: Int = 0
                private var pendingKeepAlive: Boolean = true
                private var pendingTcpNoDelay: Boolean = true
                private var pendingSoLingerOn: Boolean? = null
                private var pendingSoLingerVal: Int = 0
                private var pendingReuseAddress: Boolean? = null
                private var pendingReceiveBufferSize: Int? = null
                private var pendingSendBufferSize: Int? = null
                private var pendingTrafficClass: Int? = null
                private var pendingOobInline: Boolean? = null
                private var pendingPerfConnTime: Int? = null
                private var pendingPerfLatency: Int? = null
                private var pendingPerfBandwidth: Int? = null

                private fun requireSsl(): javax.net.ssl.SSLSocket =
                    activeSslSocket ?: throw java.net.SocketException("Direct TLS socket is not connected")

                private fun applyPreConnectOptions(raw: java.net.Socket) {
                    raw.keepAlive = pendingKeepAlive
                    raw.tcpNoDelay = pendingTcpNoDelay
                    pendingReuseAddress?.let { raw.reuseAddress = it }
                    pendingReceiveBufferSize?.let { raw.receiveBufferSize = it }
                    pendingSendBufferSize?.let { raw.sendBufferSize = it }
                    pendingTrafficClass?.let { raw.trafficClass = it }
                    pendingOobInline?.let { raw.oobInline = it }
                    pendingSoLingerOn?.let { on -> raw.setSoLinger(on, pendingSoLingerVal) }
                    val ct = pendingPerfConnTime
                    val lat = pendingPerfLatency
                    val bw = pendingPerfBandwidth
                    if (ct != null && lat != null && bw != null) {
                        raw.setPerformancePreferences(ct, lat, bw)
                    }
                    if (pendingSoTimeout > 0) {
                        raw.soTimeout = pendingSoTimeout
                    }
                }

                private fun applyPostWrapOptions(sslSocket: javax.net.ssl.SSLSocket) {
                    sslSocket.keepAlive = pendingKeepAlive
                    sslSocket.tcpNoDelay = pendingTcpNoDelay
                    pendingReuseAddress?.let { runCatching { sslSocket.reuseAddress = it } }
                    pendingReceiveBufferSize?.let { runCatching { sslSocket.receiveBufferSize = it } }
                    pendingSendBufferSize?.let { runCatching { sslSocket.sendBufferSize = it } }
                    pendingTrafficClass?.let { runCatching { sslSocket.trafficClass = it } }
                    pendingOobInline?.let { runCatching { sslSocket.oobInline = it } }
                    pendingSoLingerOn?.let { on -> runCatching { sslSocket.setSoLinger(on, pendingSoLingerVal) } }
                }

                override fun connect(endpoint: java.net.SocketAddress?) {
                    connect(endpoint, DEFAULT_TCP_CONNECT_TIMEOUT_MS)
                }

                override fun connect(endpoint: java.net.SocketAddress?, timeout: Int) {
                    val inetEndpoint = endpoint as? java.net.InetSocketAddress
                        ?: throw IllegalArgumentException("Unsupported SocketAddress: $endpoint")
                    val effectiveTimeout = if (timeout > 0) timeout else DEFAULT_TCP_CONNECT_TIMEOUT_MS
                    val raw = java.net.Socket()
                    synchronized(stateLock) {
                        if (isClosedFlag) {
                            throw java.net.SocketException("Socket is closed")
                        }
                        connectingRawSocket = raw
                    }
                    var sslSocket: javax.net.ssl.SSLSocket? = null
                    try {
                        applyPreConnectOptions(raw)
                        val tcpStartNanos = System.nanoTime()
                        raw.connect(inetEndpoint, effectiveTimeout)
                        Log.i(TAG, "[$xmppDomain] [TIMING] TCP connect (DirectTLS $inetEndpoint) selesai dalam ${elapsedMsSince(tcpStartNanos)}ms")
                        synchronized(stateLock) {
                            if (isClosedFlag) {
                                throw java.net.SocketException("Socket is closed")
                            }
                        }
                        val targetPort = if (inetEndpoint.port > 0) inetEndpoint.port else defaultPort
                        val createdSsl = delegateSslFactory.createSocket(
                            raw,
                            xmppDomain,
                            targetPort,
                            true
                        ) as javax.net.ssl.SSLSocket
                        sslSocket = createdSsl
                        applyPostWrapOptions(createdSsl)
                        configureAndVerifySslSocket(createdSsl, pendingSoTimeout)
                        synchronized(stateLock) {
                            if (isClosedFlag) {
                                throw java.net.SocketException("Socket is closed")
                            }
                            activeSslSocket = createdSsl
                            connectingRawSocket = null
                        }
                    } catch (e: Exception) {
                        runCatching { sslSocket?.close() }
                        try {
                            raw.close()
                        } catch (ce: Exception) {
                            Log.w(TAG, "Failed closing raw socket during Direct TLS connect: ${ce.message}")
                        }
                        synchronized(stateLock) {
                            if (connectingRawSocket === raw) {
                                connectingRawSocket = null
                            }
                        }
                        throw e
                    }
                }

                override fun getInputStream(): java.io.InputStream = requireSsl().inputStream
                override fun getOutputStream(): java.io.OutputStream = requireSsl().outputStream
                override fun setSoTimeout(timeout: Int) {
                    pendingSoTimeout = timeout
                    activeSslSocket?.soTimeout = timeout
                    connectingRawSocket?.let { runCatching { it.soTimeout = timeout } }
                }
                override fun getSoTimeout(): Int =
                    activeSslSocket?.soTimeout ?: connectingRawSocket?.soTimeout ?: pendingSoTimeout
                override fun setKeepAlive(on: Boolean) {
                    pendingKeepAlive = on
                    activeSslSocket?.keepAlive = on
                    connectingRawSocket?.let { runCatching { it.keepAlive = on } }
                }
                override fun getKeepAlive(): Boolean = activeSslSocket?.keepAlive ?: pendingKeepAlive
                override fun setTcpNoDelay(on: Boolean) {
                    pendingTcpNoDelay = on
                    activeSslSocket?.tcpNoDelay = on
                    connectingRawSocket?.let { runCatching { it.tcpNoDelay = on } }
                }
                override fun getTcpNoDelay(): Boolean = activeSslSocket?.tcpNoDelay ?: pendingTcpNoDelay
                override fun setSoLinger(on: Boolean, linger: Int) {
                    pendingSoLingerOn = on
                    pendingSoLingerVal = linger
                    activeSslSocket?.setSoLinger(on, linger)
                }
                override fun getSoLinger(): Int = activeSslSocket?.soLinger ?: if (pendingSoLingerOn == true) pendingSoLingerVal else -1
                override fun setReuseAddress(on: Boolean) {
                    pendingReuseAddress = on
                    activeSslSocket?.reuseAddress = on
                }
                override fun getReuseAddress(): Boolean = activeSslSocket?.reuseAddress ?: (pendingReuseAddress ?: false)
                override fun setReceiveBufferSize(size: Int) {
                    pendingReceiveBufferSize = size
                    activeSslSocket?.receiveBufferSize = size
                }
                override fun getReceiveBufferSize(): Int = activeSslSocket?.receiveBufferSize ?: (pendingReceiveBufferSize ?: 0)
                override fun setSendBufferSize(size: Int) {
                    pendingSendBufferSize = size
                    activeSslSocket?.sendBufferSize = size
                }
                override fun getSendBufferSize(): Int = activeSslSocket?.sendBufferSize ?: (pendingSendBufferSize ?: 0)
                override fun setTrafficClass(tc: Int) {
                    pendingTrafficClass = tc
                    activeSslSocket?.trafficClass = tc
                }
                override fun getTrafficClass(): Int = activeSslSocket?.trafficClass ?: (pendingTrafficClass ?: 0)
                override fun setOOBInline(on: Boolean) {
                    pendingOobInline = on
                    activeSslSocket?.oobInline = on
                }
                override fun getOOBInline(): Boolean = activeSslSocket?.oobInline ?: (pendingOobInline ?: false)
                override fun sendUrgentData(data: Int) {
                    requireSsl().sendUrgentData(data)
                }
                override fun getChannel(): java.nio.channels.SocketChannel? = activeSslSocket?.channel
                override fun setPerformancePreferences(connectionTime: Int, latency: Int, bandwidth: Int) {
                    pendingPerfConnTime = connectionTime
                    pendingPerfLatency = latency
                    pendingPerfBandwidth = bandwidth
                    activeSslSocket?.setPerformancePreferences(connectionTime, latency, bandwidth)
                }
                override fun isConnected(): Boolean = activeSslSocket?.isConnected == true
                override fun isClosed(): Boolean = isClosedFlag || (activeSslSocket?.isClosed == true)
                override fun isBound(): Boolean = (activeSslSocket?.isBound ?: connectingRawSocket?.isBound) ?: false
                override fun getInetAddress(): InetAddress? = activeSslSocket?.inetAddress ?: connectingRawSocket?.inetAddress
                override fun getLocalAddress(): InetAddress =
                    activeSslSocket?.localAddress ?: connectingRawSocket?.localAddress ?: InetAddress.getLoopbackAddress()
                override fun getPort(): Int = activeSslSocket?.port ?: connectingRawSocket?.port ?: 0
                override fun getLocalPort(): Int = activeSslSocket?.localPort ?: connectingRawSocket?.localPort ?: -1
                override fun getRemoteSocketAddress(): java.net.SocketAddress? =
                    activeSslSocket?.remoteSocketAddress ?: connectingRawSocket?.remoteSocketAddress
                override fun getLocalSocketAddress(): java.net.SocketAddress? =
                    activeSslSocket?.localSocketAddress ?: connectingRawSocket?.localSocketAddress
                override fun shutdownInput() {
                    requireSsl().shutdownInput()
                }
                override fun shutdownOutput() {
                    requireSsl().shutdownOutput()
                }
                override fun isInputShutdown(): Boolean = activeSslSocket?.isInputShutdown ?: false
                override fun isOutputShutdown(): Boolean = activeSslSocket?.isOutputShutdown ?: false
                override fun close() {
                    val rawToClose: java.net.Socket?
                    val sslToClose: javax.net.ssl.SSLSocket?
                    synchronized(stateLock) {
                        isClosedFlag = true
                        rawToClose = connectingRawSocket
                        sslToClose = activeSslSocket
                        connectingRawSocket = null
                        activeSslSocket = null
                    }
                    try {
                        rawToClose?.close()
                    } catch (ce: Exception) {
                        Log.w(TAG, "Error closing connecting raw socket: ${ce.message}")
                    }
                    sslToClose?.close()
                }
            }).also { created -> onSocketCreated?.invoke(created) }

            override fun createSocket(s: java.net.Socket?, host: String?, port: Int, autoClose: Boolean): java.net.Socket {
                val baseSocket = s ?: throw IllegalArgumentException("Socket cannot be null")
                val requestedTimeout = try { baseSocket.soTimeout } catch (_: Exception) { 0 }
                configureKeepAlive(baseSocket)
                val sslSocket = delegateSslFactory.createSocket(
                    baseSocket,
                    xmppDomain,
                    port,
                    autoClose
                ) as javax.net.ssl.SSLSocket
                configureAndVerifySslSocket(sslSocket, requestedTimeout)
                onSocketCreated?.invoke(sslSocket)
                return sslSocket
            }

            override fun createSocket(host: String?, port: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(host ?: xmppDomain, port),
                    null,
                    port
                ).also { onSocketCreated?.invoke(it) }

            override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(host ?: xmppDomain, port),
                    localHost?.let { java.net.InetSocketAddress(it, localPort) },
                    port
                ).also { onSocketCreated?.invoke(it) }

            override fun createSocket(host: InetAddress?, port: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(host ?: InetAddress.getByName(xmppDomain), port),
                    null,
                    port
                ).also { onSocketCreated?.invoke(it) }

            override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): java.net.Socket =
                connectDirectSsl(
                    java.net.InetSocketAddress(address ?: InetAddress.getByName(xmppDomain), port),
                    localAddress?.let { java.net.InetSocketAddress(it, localPort) },
                    port
                ).also { onSocketCreated?.invoke(it) }
        }
    }

    private inline fun <reified T : Throwable> findCause(throwable: Throwable?): T? =
        findCauseInChain(throwable, T::class.java)

    private fun mapRegistrationTlsOrSecurityError(
        e: Throwable,
        hostLabel: String,
        cleanDomain: String
    ): Throwable {
        findCause<SmackException.SecurityRequiredByServerException>(e)?.let {
            return RegistrationTlsException("Server mewajibkan TLS, aktifkan TLS.")
        }
        findCause<SmackException.SecurityRequiredByClientException>(e)?.let {
            return RegistrationTlsException("Server tidak mendukung TLS (${extractDeepestMessage(it)}).")
        }
        if (isTlsCertificateException(e)) {
            return RegistrationTlsException(
                "Koneksi TLS ke $hostLabel gagal karena sertifikat SSL server tidak dipercaya atau tidak cocok dengan domain $cleanDomain (${extractDeepestMessage(e)})."
            )
        }
        if (isTransientSocketDisconnect(e)) {
            return Exception("Koneksi terputus sementara saat menghubungi $hostLabel (${extractDeepestMessage(e)}).", e)
        }
        if (findCause<javax.net.ssl.SSLException>(e) != null) {
            return RegistrationTlsException(
                "Koneksi TLS ke $hostLabel gagal (${extractDeepestMessage(e)})."
            )
        }
        return e
    }

    private suspend fun openRegistrationConnection(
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
        if (!useTls) {
            Log.w(
                TAG,
                "PERINGATAN KEAMANAN: Pengguna menonaktifkan TLS (useTls=false) secara eksplisit untuk registrasi ke $cleanDomain."
            )
        }

        val domainJid = JidCreate.domainBareFrom(cleanDomain)
        // Jalur Direct TLS (port 5223/443) sudah mengenkripsi di level SSLSocket, sehingga SecurityMode.disabled digunakan agar tidak memicu STARTTLS
        val isDirectTls = useTls && isDirectTlsPort(port)
        val securityMode = when {
            isDirectTls -> ConnectionConfiguration.SecurityMode.disabled
            useTls -> ConnectionConfiguration.SecurityMode.required
            else -> ConnectionConfiguration.SecurityMode.disabled
        }

        val effectiveHost = sanitizeHost(explicitHost)
        val directCandidates: List<Pair<String, Int>> = if (isDirectTls) {
            if (effectiveHost.isBlank()) {
                resolveDirectTlsCandidates(cleanDomain, port)
            } else {
                listOf(effectiveHost to port)
            }
        } else {
            emptyList()
        }

        fun buildConn(forceHost: String?, targetPort: Int = port): XMPPTCPConnection {
            val socketFactory: javax.net.SocketFactory = if (isDirectTls) {
                createDirectTlsSocketFactory(cleanDomain, targetPort)
            } else {
                createKeepAliveSocketFactory()
            }
            val builder = XMPPTCPConnectionConfiguration.builder()
                .setXmppDomain(domainJid)
                .setPort(targetPort)
                .setConnectTimeout(DEFAULT_CONNECT_TIMEOUT_MS)
                .setSocketFactory(socketFactory)
                .setSecurityMode(securityMode)
            if (useTls && !isDirectTls) {
                val tlsProtocols = resolveSupportedTlsProtocols()
                if (tlsProtocols.isNotEmpty()) {
                    builder.setEnabledSSLProtocols(tlsProtocols)
                }
            }
            if (!forceHost.isNullOrBlank()) {
                builder.setHost(forceHost)
            }
            val conn = XMPPTCPConnection(builder.build())
            conn.replyTimeout = DEFAULT_CONNECT_TIMEOUT_MS.toLong()
            return conn
        }

        if (isDirectTls) {
            var lastErr: Exception? = null
            var lastHostLabel = cleanDomain
            for ((idx, candidate) in directCandidates.withIndex()) {
                val (targetHost, targetPort) = candidate
                lastHostLabel = targetHost
                val conn = buildConn(targetHost, targetPort)
                try {
                    conn.connect()
                    return conn
                } catch (e: Exception) {
                    lastErr = e
                    runCatching { conn.instantShutdown() }
                    val canRetry = idx < directCandidates.lastIndex &&
                        !isTlsCertificateException(e) &&
                        findCause<SmackException.SecurityRequiredByServerException>(e) == null &&
                        findCause<SmackException.SecurityRequiredByClientException>(e) == null
                    if (canRetry) {
                        Log.w(TAG, "Direct TLS SRV candidate registrasi $targetHost:$targetPort gagal (${e.message}); mencoba kandidat berikutnya.")
                        continue
                    }
                    throw mapRegistrationTlsOrSecurityError(e, targetHost, cleanDomain)
                }
            }
            throw mapRegistrationTlsOrSecurityError(
                lastErr ?: IllegalStateException("Tidak dapat terhubung ke $lastHostLabel"),
                lastHostLabel,
                cleanDomain
            )
        }

        if (effectiveHost.isNotBlank()) {
            val conn = buildConn(effectiveHost, port)
            try {
                conn.connect()
                return conn
            } catch (e: Exception) {
                try {
                    if (conn.isConnected) conn.disconnect() else conn.instantShutdown()
                } catch (de: Exception) {
                    Log.w(TAG, "Failed disconnecting registration connection ($effectiveHost:$port): ${de.message}")
                }
                throw mapRegistrationTlsOrSecurityError(e, effectiveHost, cleanDomain)
            }
        }

        // No explicit host and not Direct TLS -> let Smack perform DNS SRV (_xmpp-client._tcp.<domain>) lookup first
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
            if (isTlsCertificateException(e) ||
                findCause<SmackException.SecurityRequiredByServerException>(e) != null ||
                findCause<SmackException.SecurityRequiredByClientException>(e) != null
            ) {
                throw mapRegistrationTlsOrSecurityError(e, cleanDomain, cleanDomain)
            }
            val mappedSrv = mapRegistrationTlsOrSecurityError(e, cleanDomain, cleanDomain)
            if (mappedSrv !== e && !isTransientSocketDisconnect(e)) {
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
        val errXml = try { stanzaErr?.toXML()?.toString() ?: "" } catch (_: Throwable) { "" }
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
            } catch (t: Throwable) {
                Log.w(TAG, "Failed converting DataForm field $rawVar to XML: ${t.message}")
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

            val responseXml = safeStanzaToXml(response)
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
                    val errXml = try { e.stanzaError?.toXML()?.toString() ?: "" } catch (_: Throwable) { "" }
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
                    val errXml = try { e.stanzaError?.toXML()?.toString() ?: "" } catch (_: Throwable) { "" }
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

    suspend fun querySoftwareVersion(targetJid: String): Result<ClientCaps> {
        return querySoftwareVersion(targetJid, forceRefresh = false)
    }

    suspend fun querySoftwareVersion(targetJid: String, forceRefresh: Boolean): Result<ClientCaps> = withContext(Dispatchers.IO) {
        val jidStr = targetJid.trim()
        if (jidStr.isBlank()) {
            return@withContext Result.failure(
                VersionQueryException(VersionQueryErrorReason.INVALID_JID, "JID target tidak valid")
            )
        }

        val inputJid: org.jxmpp.jid.Jid = try {
            JidCreate.from(jidStr)
        } catch (e: Exception) {
            return@withContext Result.failure(
                VersionQueryException(VersionQueryErrorReason.INVALID_JID, "Format JID tidak valid: $jidStr", e)
            )
        }

        val conn = tcpConnection
        if (conn == null || !conn.isConnected || !conn.isAuthenticated) {
            return@withContext Result.failure(
                VersionQueryException(VersionQueryErrorReason.DISCONNECTED, "Koneksi XMPP terputus atau belum terautentikasi")
            )
        }

        var selectedPresence: Presence? = null
        val resolvedJid: org.jxmpp.jid.Jid = if (inputJid.hasResource()) {
            try {
                val roster = org.jivesoftware.smack.roster.Roster.getInstanceFor(conn)
                selectedPresence = roster.getPresences(inputJid.asBareJid())
                    .firstOrNull { it.from?.toString().equals(jidStr, ignoreCase = true) }
            } catch (_: Exception) {}
            if (selectedPresence == null) {
                try {
                    val bareEntity = inputJid.asEntityBareJidIfPossible()
                    val fullEntity = inputJid.asEntityFullJidIfPossible()
                    if (bareEntity != null && fullEntity != null) {
                        selectedPresence = mucManager?.getMultiUserChat(bareEntity)?.getOccupantPresence(fullEntity)
                    }
                } catch (_: Exception) {}
            }
            inputJid
        } else {
            val presences = try {
                org.jivesoftware.smack.roster.Roster.getInstanceFor(conn).getPresences(inputJid.asBareJid())
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengambil daftar presence untuk $jidStr: ${e.message}")
                emptyList()
            }
            val candidates = presences.mapNotNull { pres ->
                val fromFull = pres.from?.takeIf { it.hasResource() }?.toString() ?: return@mapNotNull null
                val order = presenceSequenceMap[fromFull.lowercase()] ?: 0L
                PresenceCandidate(
                    fullJid = fromFull,
                    priority = pres.priority,
                    receivedOrder = order,
                    isAvailable = pres.isAvailable
                )
            }
            val bestFullJidStr = selectBestAvailableResource(candidates)
                ?: return@withContext Result.failure(
                    VersionQueryException(VersionQueryErrorReason.OFFLINE, "Pengguna sedang offline")
                )
            selectedPresence = presences.firstOrNull { it.from?.toString().equals(bestFullJidStr, ignoreCase = true) }
            Log.d(TAG, "Memilih resource prioritas tertinggi untuk $jidStr -> $bestFullJidStr")
            JidCreate.from(bestFullJidStr)
        }

        val resolvedFullStr = resolvedJid.toString()
        val cachedPresenceCaps = ClientRegistryManager.getCachedCaps(resolvedFullStr)
        val extractedTriple = ClientRegistryManager.extractCapsTripleFromPresence(selectedPresence)
        val existingPresenceCaps = if (extractedTriple != null) {
            ClientCaps.resolveFor(
                name = "",
                jid = resolvedFullStr,
                node = extractedTriple.first,
                ver = extractedTriple.second,
                hash = extractedTriple.third
            )
        } else {
            cachedPresenceCaps
        }

        return@withContext executeVersionFallbackChain(
            targetFullJid = resolvedFullStr,
            forceRefresh = forceRefresh,
            existingPresenceCaps = existingPresenceCaps,
            fetchCached = { full -> ClientRegistryManager.getFreshVersionCachedCaps(full) },
            queryVersionIq = { full ->
                if (!conn.isConnected || !conn.isAuthenticated) {
                    throw VersionQueryException(
                        VersionQueryErrorReason.DISCONNECTED,
                        "Koneksi XMPP terputus atau belum terautentikasi"
                    )
                }
                val iqJid = JidCreate.from(full)
                val versionIq = Version(iqJid)
                val collector = conn.createStanzaCollectorAndSend(versionIq)
                val resp = try {
                    collector.nextResultOrThrow<Version>(VERSION_IQ_TIMEOUT_MS)
                } finally {
                    collector.cancel()
                }
                VersionQueryReply(
                    name = resp.name ?: "",
                    version = resp.version ?: "",
                    os = resp.os ?: ""
                )
            },
            queryDiscoCaps = { full, node, ver, hash ->
                if (!conn.isConnected || !conn.isAuthenticated) {
                    null
                } else {
                    val iqJid = JidCreate.from(full)
                    val localByUser = try { EntityCapsManager.getDiscoverInfoByUser(iqJid) } catch (_: Exception) { null }
                    val localByNodeVer = if (localByUser == null && node.isNotBlank() && ver.isNotBlank()) {
                        try { EntityCapsManager.getDiscoveryInfoByNodeVer("$node#$ver") } catch (_: Exception) { null }
                    } else null
                    val localInfo = localByUser ?: localByNodeVer
                    val discoInfo = localInfo ?: run {
                        val queryNode = if (node.isNotBlank() && ver.isNotBlank() && ver != "kFwX23eY765qL90mN12aBcDeFgH=") {
                            "$node#$ver"
                        } else null

                        fun sendDisco(targetNode: String?): DiscoverInfo? {
                            val discoIq = DiscoverInfo().apply {
                                type = IQ.Type.get
                                to = iqJid
                                if (!targetNode.isNullOrBlank()) {
                                    this.node = targetNode
                                }
                            }
                            val col = conn.createStanzaCollectorAndSend(discoIq)
                            return try {
                                col.nextResultOrThrow<DiscoverInfo>(DISCO_IQ_TIMEOUT_MS)
                            } finally {
                                col.cancel()
                            }
                        }

                        if (queryNode != null) {
                            try {
                                sendDisco(queryNode)
                            } catch (_: XMPPException.XMPPErrorException) {
                                sendDisco(null)
                            }
                        } else {
                            sendDisco(null)
                        }
                    }
                    ClientRegistryManager.fromDiscoverInfo(discoInfo, node, ver, hash, full)
                }
            },
            saveCached = { full, caps ->
                ClientRegistryManager.putCachedCaps(full, caps)
            }
        )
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

            // 2. Query via VCardManager using bare JID (no 'to' for own JID per XEP-0054)
            val bare = jidObj.asEntityBareJidIfPossible()
            val ownBare = conn.user?.asBareJid()
            if (bare != null) {
                try {
                    val vCardManager = org.jivesoftware.smackx.vcardtemp.VCardManager.getInstanceFor(conn)
                    val vCard = if (ownBare != null && bare == ownBare) {
                        vCardManager.loadVCard()
                    } else {
                        vCardManager.loadVCard(bare)
                    }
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

    private fun isVCardItemNotFound(error: Throwable): Boolean {
        if (error is XMPPException.XMPPErrorException) {
            val cond = error.stanzaError?.condition
            return cond == StanzaError.Condition.item_not_found ||
                cond == StanzaError.Condition.feature_not_implemented
        }
        val msg = error.message.orEmpty().lowercase(Locale.ROOT)
        return msg.contains("item-not-found") || msg.contains("item_not_found")
    }

    private fun detectVCardImageMimeType(bytes: ByteArray): String {
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) return "image/png"
        if (bytes.size >= 3 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte()
        ) return "image/gif"
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) return "image/webp"
        return "image/jpeg"
    }

    suspend fun loadOwnVCardProfile(): Result<XmppVCardProfile> = withContext(Dispatchers.IO) {
        val conn = tcpConnection
        if (conn == null || !conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Account is not connected"))
        }
        val ownBare = conn.user?.asBareJid()?.toString()?.lowercase(Locale.ROOT)
            ?: currentCredentials.jid.substringBefore("/").trim().lowercase(Locale.ROOT)
        try {
            val vCardManager = org.jivesoftware.smackx.vcardtemp.VCardManager.getInstanceFor(conn)
            val vCard = try {
                vCardManager.loadVCard()
            } catch (e: Exception) {
                if (isVCardItemNotFound(e)) {
                    return@withContext Result.success(XmppVCardProfile(jid = ownBare))
                }
                throw e
            }
            if (vCard == null) {
                return@withContext Result.success(XmppVCardProfile(jid = ownBare))
            }
            Result.success(
                XmppVCardProfile(
                    jid = ownBare,
                    fullName = vCard.getField("FN").orEmpty(),
                    firstName = vCard.firstName.orEmpty(),
                    middleName = vCard.middleName.orEmpty(),
                    lastName = vCard.lastName.orEmpty(),
                    nickname = vCard.nickName.orEmpty(),
                    organization = vCard.organization.orEmpty(),
                    organizationUnit = vCard.organizationUnit.orEmpty(),
                    title = vCard.getField("TITLE").orEmpty(),
                    role = vCard.getField("ROLE").orEmpty(),
                    emailHome = vCard.emailHome.orEmpty(),
                    emailWork = vCard.emailWork.orEmpty(),
                    phoneHome = vCard.getPhoneHome("VOICE")?.takeIf { it.isNotBlank() }
                        ?: vCard.getPhoneHome("CELL").orEmpty(),
                    phoneWork = vCard.getPhoneWork("VOICE")?.takeIf { it.isNotBlank() }
                        ?: vCard.getPhoneWork("CELL").orEmpty(),
                    website = vCard.getField("URL").orEmpty(),
                    bio = vCard.getField("DESC").orEmpty(),
                    city = vCard.getAddressFieldHome("LOCALITY").orEmpty(),
                    country = vCard.getAddressFieldHome("CTRY").orEmpty(),
                    birthday = vCard.getField("BDAY").orEmpty(),
                    avatarBytes = vCard.avatar?.takeIf { it.isNotEmpty() }
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load own vCard profile for $ownBare: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun saveOwnVCardProfile(
        profile: XmppVCardProfile,
        avatarBytesOverride: ByteArray? = null,
        removeAvatar: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = tcpConnection
        if (conn == null || !conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Account is not connected"))
        }
        try {
            val vCardManager = org.jivesoftware.smackx.vcardtemp.VCardManager.getInstanceFor(conn)
            val vCard = try {
                vCardManager.loadVCard() ?: org.jivesoftware.smackx.vcardtemp.packet.VCard()
            } catch (e: Exception) {
                if (isVCardItemNotFound(e)) {
                    org.jivesoftware.smackx.vcardtemp.packet.VCard()
                } else {
                    Log.w(TAG, "Existing vCard load failed before save, creating fresh vCard: ${e.message}")
                    org.jivesoftware.smackx.vcardtemp.packet.VCard()
                }
            }

            fun String.trimmedOrNull(): String? = trim().takeIf { it.isNotEmpty() }

            vCard.setField("FN", profile.fullName.trimmedOrNull())
            vCard.firstName = profile.firstName.trimmedOrNull()
            vCard.middleName = profile.middleName.trimmedOrNull()
            vCard.lastName = profile.lastName.trimmedOrNull()
            vCard.nickName = profile.nickname.trimmedOrNull()
            vCard.organization = profile.organization.trimmedOrNull()
            vCard.organizationUnit = profile.organizationUnit.trimmedOrNull()
            vCard.setField("TITLE", profile.title.trimmedOrNull())
            vCard.setField("ROLE", profile.role.trimmedOrNull())
            vCard.emailHome = profile.emailHome.trimmedOrNull()
            vCard.emailWork = profile.emailWork.trimmedOrNull()
            vCard.setPhoneHome("VOICE", profile.phoneHome.trimmedOrNull())
            vCard.setPhoneWork("VOICE", profile.phoneWork.trimmedOrNull())
            vCard.setField("URL", profile.website.trimmedOrNull())
            vCard.setField("DESC", profile.bio.trimmedOrNull())
            vCard.setAddressFieldHome("LOCALITY", profile.city.trimmedOrNull())
            vCard.setAddressFieldHome("CTRY", profile.country.trimmedOrNull())
            vCard.setField("BDAY", profile.birthday.trimmedOrNull())

            when {
                removeAvatar -> vCard.removeAvatar()
                avatarBytesOverride != null && avatarBytesOverride.isNotEmpty() -> {
                    vCard.setAvatar(avatarBytesOverride, detectVCardImageMimeType(avatarBytesOverride))
                }
            }

            vCardManager.saveVCard(vCard)
            Log.i(TAG, "Successfully saved own vCard profile")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save own vCard profile: ${e.message}", e)
            Result.failure(e)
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
        lastSmackReconnectTickAtMs = 0L
        closingForResumption = false
        try {
            tcpConnection?.let { conn ->
                Xep0402BookmarksManager.clearCacheForConnection(conn)
                try {
                    ReconnectionManager.getInstanceFor(conn).disableAutomaticReconnection()
                } catch (re: Exception) {
                    Log.w(TAG, "[${accountTag()}] Failed disabling ReconnectionManager during disconnect: ${re.message}")
                }
                activePingFailedListener?.let { pingListener ->
                    try {
                        org.jivesoftware.smackx.ping.PingManager.getInstanceFor(conn)
                            .unregisterPingFailedListener(pingListener)
                    } catch (pe: Exception) {
                        Log.w(TAG, "[${accountTag()}] Failed unregistering ping listener during disconnect: ${pe.message}")
                    }
                }
                activePingFailedListener = null
                conn.removeConnectionListener(smackConnectionListener)
                if (conn.isConnected) conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "[${accountTag()}] Error during safeDisconnectInternal: ${e.message}")
            runCatching { activeConnectionSocket?.close() }
        } finally {
            activePingFailedListener = null
            activeConnectionSocket = null
            tcpConnection = null
            mucManager = null
            chatManager = null
            if (hadConnection) {
                Log.i(TAG, "[${accountTag()}] safeDisconnectInternal: tearing down previous connection and resetting MUC session.")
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

    private fun safeStanzaToXml(stanza: org.jivesoftware.smack.packet.Stanza): String {
        return try {
            stanza.toXML().toString()
        } catch (t: Throwable) {
            Log.w(TAG, "safeStanzaToXml failed for ${stanza.javaClass.simpleName}: ${t.javaClass.simpleName}: ${t.message}")
            "<!-- Stanza ${stanza.javaClass.simpleName} (id=${stanza.stanzaId ?: "-"}) gagal diserialisasi ke XML: ${t.javaClass.simpleName} -->"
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
        if (!stanzaLoggingEnabled) return
        val sanitized = sanitizeStanzaXml(rawXml)
        val log = StanzaLog(
            direction = direction,
            rawXml = sanitized,
            stanzaType = type,
            roomJid = roomJid
        )
        synchronized(stanzaLogLock) {
            if (stanzaBuffer.size >= 200) {
                stanzaBuffer.removeLast()
            }
            stanzaBuffer.addFirst(log)

            val now = System.currentTimeMillis()
            val last = lastEmitTime.get()
            if (now - last >= 250) {
                if (lastEmitTime.compareAndSet(last, now)) {
                    val snapshot = stanzaBuffer.toList()
                    synchronized(_stanzaLogs) {
                        _stanzaLogs.value = snapshot
                    }
                }
            }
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

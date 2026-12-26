package com.ndregil.inchat.data.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.packet.UnparsedIQ
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smack.provider.IQProvider
import org.jivesoftware.smack.provider.ProviderManager
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smack.xml.XmlPullParser as SmackXmlPullParser
import org.webrtc.PeerConnection
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.ConcurrentHashMap

data class ExternalIceService(
    val type: String,       // stun, stuns, turn, turns
    val host: String,
    val port: Int?,
    val transport: String?, // udp, tcp
    val username: String?,
    val password: String?
) {
    fun toIceServerUri(): String? {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) return null
        val normalizedType = type.trim().lowercase()
        val scheme = when (normalizedType) {
            "stun", "stuns", "turn", "turns" -> normalizedType
            else -> return null
        }
        val defaultPort = when (normalizedType) {
            "stuns", "turns" -> 5349
            else -> 3478
        }
        val effectivePort = port?.takeIf { it in 1..65535 } ?: defaultPort
        val formattedHost = if (cleanHost.contains(":") && !cleanHost.startsWith("[")) {
            "[$cleanHost]"
        } else {
            cleanHost
        }
        val transportParam = if ((normalizedType == "turn" || normalizedType == "turns") &&
            !transport.isNullOrBlank()
        ) {
            "?transport=${transport.trim().lowercase()}"
        } else {
            ""
        }
        return "$scheme:$formattedHost:$effectivePort$transportParam"
    }
}

/**
 * XEP-0215 External Service Discovery client for STUN/TURN server discovery.
 * Falls back to reliable public STUN servers when the XMPP server does not advertise XEP-0215.
 */
class Xep0215ExternalServiceManager {

    private class ExtDiscoServicesIQ(
        val services: List<ExternalIceService>
    ) : IQ("services", NS_EXTDISCO_2) {
        override fun getIQChildElementBuilder(
            xml: IQChildElementXmlStringBuilder
        ): IQChildElementXmlStringBuilder {
            xml.setEmptyElement()
            return xml
        }
    }

    private object ExtDiscoServicesIQProvider : IQProvider<ExtDiscoServicesIQ>() {
        override fun parse(
            parser: SmackXmlPullParser,
            initialDepth: Int,
            xmlEnvironment: XmlEnvironment?
        ): ExtDiscoServicesIQ {
            val results = mutableListOf<ExternalIceService>()
            while (true) {
                val event = parser.next()
                when (event) {
                    SmackXmlPullParser.Event.START_ELEMENT -> {
                        if (parser.name.equals("service", ignoreCase = true)) {
                            val host = parser.getAttributeValue(null, "host").orEmpty().trim()
                            val type = parser.getAttributeValue(null, "type").orEmpty().trim().lowercase()
                            val port = parser.getAttributeValue(null, "port")?.toIntOrNull()
                            val transport = parser.getAttributeValue(null, "transport")?.trim()?.lowercase()
                            val username = parser.getAttributeValue(null, "username")
                            val password = parser.getAttributeValue(null, "password")
                            if (host.isNotBlank() && type in setOf("stun", "stuns", "turn", "turns")) {
                                results.add(
                                    ExternalIceService(
                                        type = type,
                                        host = host,
                                        port = port,
                                        transport = transport,
                                        username = username,
                                        password = password
                                    )
                                )
                            }
                        }
                    }
                    SmackXmlPullParser.Event.END_ELEMENT -> {
                        if (parser.depth == initialDepth) break
                    }
                    SmackXmlPullParser.Event.END_DOCUMENT -> break
                    else -> {}
                }
            }
            return ExtDiscoServicesIQ(results)
        }
    }

    companion object {
        private const val TAG = "Xep0215ExtDisco"
        const val NS_EXTDISCO_2 = "urn:xmpp:extdisco:2"
        private const val DISCO_TIMEOUT_MS = 2_800L
        private const val CACHE_TTL_MS = 5 * 60 * 1000L

        @Volatile
        private var iqProviderRegistered = false

        fun ensureProviderRegistered() {
            if (iqProviderRegistered) return
            synchronized(this) {
                if (!iqProviderRegistered) {
                    try {
                        ProviderManager.addIQProvider("services", NS_EXTDISCO_2, ExtDiscoServicesIQProvider)
                        iqProviderRegistered = true
                    } catch (e: Exception) {
                        Log.w(TAG, "Register ExtDiscoServicesIQProvider note: ${e.message}")
                    }
                }
            }
        }

        val FALLBACK_STUN_URIS = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302"
        )

        fun parseServicesXml(xml: String): List<ExternalIceService> {
            if (xml.isBlank()) return emptyList()
            val results = mutableListOf<ExternalIceService>()
            runCatching {
                val factory = XmlPullParserFactory.newInstance()
                factory.isNamespaceAware = false
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG &&
                        parser.name.equals("service", ignoreCase = true)
                    ) {
                        val host = parser.getAttributeValue(null, "host").orEmpty().trim()
                        val type = parser.getAttributeValue(null, "type").orEmpty().trim().lowercase()
                        val port = parser.getAttributeValue(null, "port")?.toIntOrNull()
                        val transport = parser.getAttributeValue(null, "transport")?.trim()?.lowercase()
                        val username = parser.getAttributeValue(null, "username")
                        val password = parser.getAttributeValue(null, "password")
                        if (host.isNotBlank() && type in setOf("stun", "stuns", "turn", "turns")) {
                            results.add(
                                ExternalIceService(
                                    type = type,
                                    host = host,
                                    port = port,
                                    transport = transport,
                                    username = username,
                                    password = password
                                )
                            )
                        }
                    }
                    event = parser.next()
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed parsing XEP-0215 XML: ${err.message}")
            }
            return results
        }

        fun toWebRtcIceServers(services: List<ExternalIceService>): List<PeerConnection.IceServer> {
            val out = mutableListOf<PeerConnection.IceServer>()
            val seenUris = mutableSetOf<String>()

            services.forEach { svc ->
                val uri = svc.toIceServerUri() ?: return@forEach
                if (!seenUris.add(uri)) return@forEach
                val builder = PeerConnection.IceServer.builder(uri)
                if (!svc.username.isNullOrBlank()) {
                    builder.setUsername(svc.username)
                }
                if (!svc.password.isNullOrBlank()) {
                    builder.setPassword(svc.password)
                }
                out.add(builder.createIceServer())
            }

            // Always ensure STUN fallback exists if server didn't return any STUN/TURN entries
            if (out.none { it.urls.any { url -> url.startsWith("stun") } }) {
                FALLBACK_STUN_URIS.forEach { stunUri ->
                    if (seenUris.add(stunUri)) {
                        out.add(PeerConnection.IceServer.builder(stunUri).createIceServer())
                    }
                }
            }
            return out
        }
    }

    private data class CachedServers(
        val fetchedAtMs: Long,
        val services: List<ExternalIceService>
    )

    private val cache = ConcurrentHashMap<String, CachedServers>()

    init {
        ensureProviderRegistered()
    }

    suspend fun discoverIceServers(connection: XMPPTCPConnection?): List<PeerConnection.IceServer> =
        withContext(Dispatchers.IO) {
            ensureProviderRegistered()
            if (connection == null || !connection.isAuthenticated) {
                return@withContext toWebRtcIceServers(emptyList())
            }

            val domain = connection.xmppServiceDomain?.toString()?.trim().orEmpty()
            if (domain.isBlank()) {
                return@withContext toWebRtcIceServers(emptyList())
            }

            val cached = cache[domain]
            val now = System.currentTimeMillis()
            if (cached != null && now - cached.fetchedAtMs < CACHE_TTL_MS) {
                return@withContext toWebRtcIceServers(cached.services)
            }

            val queryIq = object : IQ("services", NS_EXTDISCO_2) {
                override fun getIQChildElementBuilder(
                    xml: IQChildElementXmlStringBuilder
                ): IQChildElementXmlStringBuilder {
                    xml.setEmptyElement()
                    return xml
                }
            }.apply {
                type = IQ.Type.get
                to = connection.xmppServiceDomain
            }

            val services = try {
                val response = withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                    connection.sendIqRequestAndWaitForResponse<IQ>(queryIq)
                }
                when (response) {
                    is ExtDiscoServicesIQ -> response.services
                    is UnparsedIQ -> parseServicesXml(response.content?.toString().orEmpty())
                    null -> emptyList()
                    else -> {
                        val rawXml = runCatching { response.childElementXML?.toString() }.getOrNull()
                            ?.takeIf { it.isNotBlank() }
                            ?: runCatching { response.toXML().toString() }.getOrNull().orEmpty()
                        parseServicesXml(rawXml)
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "XEP-0215 not available on $domain (${e.message}), using STUN fallback")
                emptyList()
            }

            if (services.isNotEmpty()) {
                cache[domain] = CachedServers(fetchedAtMs = now, services = services)
                Log.i(TAG, "Discovered ${services.size} XEP-0215 STUN/TURN services on $domain")
            }

            toWebRtcIceServers(services)
        }

    fun clearCache() {
        cache.clear()
    }
}

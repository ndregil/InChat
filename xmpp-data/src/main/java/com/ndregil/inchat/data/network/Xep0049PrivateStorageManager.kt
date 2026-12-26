package com.ndregil.inchat.data.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smack.xml.XmlPullParser
import org.jivesoftware.smackx.iqprivate.PrivateDataManager
import org.jivesoftware.smackx.iqprivate.packet.PrivateData
import org.jivesoftware.smackx.iqprivate.provider.PrivateDataProvider
import org.jivesoftware.smackx.pubsub.AccessModel

/**
 * XEP-0049 Private XML Storage (`jabber:iq:private`) manager with seamless
 * XEP-0223 PubSub private persistent storage mirroring fallback for servers
 * that prefer PEP over legacy `jabber:iq:private`.
 */
class Xep0049PrivateStorageManager(
    private val connectionManager: XmppConnectionManager
) {
    companion object {
        private const val TAG = "Xep0049PrivateStorage"
        const val NS_INCHAT_PREFS = "storage:inchat:prefs"
        const val ELEMENT_INCHAT_PREFS = "inchat"
        const val PEP_NODE_INCHAT_PREFS = "urn:xmpp:inchat:prefs:0"

        @Volatile
        private var providerRegistered = false

        fun ensureProviderRegistered() {
            if (providerRegistered) return
            synchronized(this) {
                if (!providerRegistered) {
                    runCatching {
                        PrivateDataManager.addPrivateDataProvider(
                            ELEMENT_INCHAT_PREFS,
                            NS_INCHAT_PREFS,
                            InChatPrefsProvider
                        )
                        providerRegistered = true
                    }.onFailure {
                        Log.w(TAG, "Failed registering InChat private XML provider: ${it.message}")
                    }
                }
            }
        }

        private fun escapeXml(raw: String): String = buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(ch)
                }
            }
        }
    }

    init {
        ensureProviderRegistered()
    }

    data class InChatPrivatePrefsData(
        val customNote: String = "",
        val pinnedRooms: List<String> = emptyList(),
        val updatedAt: Long = System.currentTimeMillis()
    ) : PrivateData {
        override fun getElementName(): String = ELEMENT_INCHAT_PREFS
        override fun getNamespace(): String = NS_INCHAT_PREFS

        override fun toXML(): CharSequence {
            return buildString {
                append("<").append(ELEMENT_INCHAT_PREFS)
                    .append(" xmlns='").append(NS_INCHAT_PREFS)
                    .append("' updatedAt='").append(updatedAt).append("'>")
                if (customNote.isNotBlank()) {
                    append("<note>").append(escapeXml(customNote)).append("</note>")
                }
                if (pinnedRooms.isNotEmpty()) {
                    append("<pinnedRooms>")
                    pinnedRooms.distinct().forEach { roomJid ->
                        if (roomJid.isNotBlank()) {
                            append("<room jid='").append(escapeXml(roomJid)).append("'/>")
                        }
                    }
                    append("</pinnedRooms>")
                }
                append("</").append(ELEMENT_INCHAT_PREFS).append(">")
            }
        }
    }

    private class RawXmlPrivateData(
        private val elem: String,
        private val ns: String,
        private val innerXml: String
    ) : PrivateData {
        override fun getElementName(): String = elem
        override fun getNamespace(): String = ns
        override fun toXML(): CharSequence {
            return "<$elem xmlns='${escapeXml(ns)}'>$innerXml</$elem>"
        }
    }

    private object InChatPrefsProvider : PrivateDataProvider {
        override fun parsePrivateData(parser: XmlPullParser): PrivateData {
            val initialDepth = parser.depth
            val updatedAt = parser.getAttributeValue(null, "updatedAt")?.toLongOrNull()
                ?: System.currentTimeMillis()
            var note = ""
            val pinned = mutableListOf<String>()

            loop@ while (true) {
                when (parser.next()) {
                    XmlPullParser.Event.START_ELEMENT -> {
                        when (parser.name) {
                            "note" -> {
                                note = parser.nextText().orEmpty()
                            }
                            "room" -> {
                                parser.getAttributeValue(null, "jid")
                                    ?.trim()
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { pinned.add(it) }
                            }
                        }
                    }
                    XmlPullParser.Event.END_ELEMENT -> {
                        if (parser.depth == initialDepth) break@loop
                    }
                    XmlPullParser.Event.END_DOCUMENT -> break@loop
                    else -> {}
                }
            }
            return InChatPrivatePrefsData(
                customNote = note,
                pinnedRooms = pinned.distinct(),
                updatedAt = updatedAt
            )
        }
    }

    suspend fun savePreferences(
        prefs: InChatPrivatePrefsData,
        mirrorToXep0223PubSub: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        ensureProviderRegistered()
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection is not active."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("XMPP session not authenticated."))
        }

        val xep0049Result = runCatching {
            val pm = PrivateDataManager.getInstanceFor(conn)
            pm.setPrivateData(prefs)
        }

        val xep0223Result = if (mirrorToXep0223PubSub) {
            Xep0223PubSubHelper.publishPrivatePersistentItem(
                conn = conn,
                nodeName = PEP_NODE_INCHAT_PREFS,
                itemId = "current",
                innerPayloadXml = prefs.toXML().toString(),
                accessModel = AccessModel.whitelist
            )
        } else {
            Result.success(Unit)
        }

        if (xep0049Result.isSuccess || (mirrorToXep0223PubSub && xep0223Result.isSuccess)) {
            Log.i(
                TAG,
                "Saved InChat private prefs (XEP-0049=${xep0049Result.isSuccess}, XEP-0223=${xep0223Result.isSuccess})"
            )
            Result.success(Unit)
        } else {
            val err = xep0049Result.exceptionOrNull() ?: xep0223Result.exceptionOrNull()
                ?: IllegalStateException("Failed saving private data")
            Log.w(TAG, "Failed saving private preferences: ${err.message}")
            Result.failure(err)
        }
    }

    suspend fun loadPreferences(): Result<InChatPrivatePrefsData> = withContext(Dispatchers.IO) {
        ensureProviderRegistered()
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection is not active."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("XMPP session not authenticated."))
        }

        val from0049 = runCatching {
            val pm = PrivateDataManager.getInstanceFor(conn)
            pm.getPrivateData(ELEMENT_INCHAT_PREFS, NS_INCHAT_PREFS) as? InChatPrivatePrefsData
        }.getOrNull()

        if (from0049 != null && (from0049.customNote.isNotBlank() || from0049.pinnedRooms.isNotEmpty())) {
            return@withContext Result.success(from0049)
        }

        // Check XEP-0223 PubSub private node as fallback / modern storage
        val pubSubXml = Xep0223PubSubHelper.fetchPrivateItemXml(
            conn = conn,
            nodeName = PEP_NODE_INCHAT_PREFS,
            preferredItemId = "current"
        ).getOrNull()

        if (!pubSubXml.isNullOrBlank()) {
            val parsed = parseInChatPrefsXml(pubSubXml)
            if (parsed != null) {
                return@withContext Result.success(parsed)
            }
        }

        Result.success(from0049 ?: InChatPrivatePrefsData())
    }

    suspend fun saveCustomPrivateXml(
        elementName: String,
        namespace: String,
        innerXml: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection is not active."))
        runCatching {
            val pm = PrivateDataManager.getInstanceFor(conn)
            pm.setPrivateData(RawXmlPrivateData(elementName, namespace, innerXml))
        }
    }

    suspend fun loadCustomPrivateXml(
        elementName: String,
        namespace: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection is not active."))
        runCatching {
            val pm = PrivateDataManager.getInstanceFor(conn)
            val data = pm.getPrivateData(elementName, namespace)
            data.toXML().toString()
        }
    }

    private fun parseInChatPrefsXml(xml: String): InChatPrivatePrefsData? {
        return try {
            val note = Regex("""<note[^>]*>([^<]*)</note>""", RegexOption.IGNORE_CASE)
                .find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val rooms = Regex("""<room[^>]*\bjid=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
                .findAll(xml).map { it.groupValues[1].trim() }.filter { it.isNotBlank() }.distinct().toList()
            val updatedAt = Regex("""\bupdatedAt=['"](\d+)['"]""", RegexOption.IGNORE_CASE)
                .find(xml)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: System.currentTimeMillis()
            InChatPrivatePrefsData(customNote = note, pinnedRooms = rooms, updatedAt = updatedAt)
        } catch (_: Throwable) {
            null
        }
    }

    fun supportsPrivateXmlStorage(conn: XMPPConnection): Boolean {
        return runCatching { PrivateDataManager.getInstanceFor(conn).isSupported }.getOrDefault(false)
    }
}

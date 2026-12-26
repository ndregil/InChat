package com.ndregil.inchat.data.network

import android.util.Log
import kotlinx.coroutines.CancellationException
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.XMPPException
import org.jivesoftware.smack.packet.Element
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.packet.StanzaError
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smackx.bookmarks.BookmarkedConference
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager
import org.jivesoftware.smackx.pubsub.AccessModel
import org.jivesoftware.smackx.pubsub.EventElement
import org.jivesoftware.smackx.pubsub.ItemsExtension
import org.jivesoftware.smackx.pubsub.LeafNode
import org.jivesoftware.smackx.pubsub.PayloadItem
import org.jivesoftware.smackx.pubsub.PubSubManager
import org.jivesoftware.smackx.pubsub.RetractItem
import org.jivesoftware.smackx.pubsub.SimplePayload
import org.jxmpp.jid.EntityBareJid
import org.jxmpp.jid.impl.JidCreate
import org.jxmpp.jid.parts.Resourcepart
import java.util.concurrent.ConcurrentHashMap

/**
 * XEP-0402 (PEP Native Bookmarks / `urn:xmpp:bookmarks:1`) helper over Smack PubSubManager.
 * Converts seamlessly to/from Smack's [BookmarkedConference] so callers remain compatible
 * with XEP-0048 fallback.
 */
object Xep0402BookmarksManager {
    private const val TAG = "Xep0402Bookmarks"

    const val NS_BOOKMARKS_1 = "urn:xmpp:bookmarks:1"
    const val FEATURE_BOOKMARKS_NOTIFY = "urn:xmpp:bookmarks:1+notify"
    const val FEATURE_BOOKMARKS_COMPAT = "urn:xmpp:bookmarks:1#compat"
    const val FEATURE_BOOKMARKS_COMPAT_LEGACY = "urn:xmpp:bookmarks:compat"
    const val FEATURE_BOOKMARKS_COMPAT_PEP = "urn:xmpp:bookmarks:1#compat-pep"

    data class SupportStatus(
        val supported: Boolean,
        val hasCompat: Boolean,
        val explicitXep0402: Boolean = false
    )

    data class BookmarkPepUpdate(
        val updated: List<BookmarkedConference>,
        val retractedJids: List<String>
    )

    private val supportCache = ConcurrentHashMap<Int, SupportStatus>()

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

    private fun unescapeXml(raw: String): String = raw
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

    fun clearCacheForConnection(conn: XMPPConnection?) {
        if (conn != null) {
            supportCache.remove(System.identityHashCode(conn))
        }
    }

    fun checkSupport(conn: XMPPConnection): SupportStatus {
        val key = System.identityHashCode(conn)
        supportCache[key]?.let { return it }
        return try {
            val bareJid = conn.user?.asBareJid() ?: return SupportStatus(supported = false, hasCompat = false)
            val sdm = ServiceDiscoveryManager.getInstanceFor(conn)
            val info = sdm.discoverInfo(bareJid)
            val hasCompat = info.containsFeature(FEATURE_BOOKMARKS_COMPAT) ||
                info.containsFeature(FEATURE_BOOKMARKS_COMPAT_PEP) ||
                info.containsFeature(FEATURE_BOOKMARKS_COMPAT_LEGACY)
            val explicitNative = info.containsFeature(NS_BOOKMARKS_1) ||
                info.containsFeature(FEATURE_BOOKMARKS_NOTIFY) ||
                hasCompat
            val hasNative = explicitNative ||
                (info.containsFeature("http://jabber.org/protocol/pubsub#publish-options") &&
                    info.containsFeature("http://jabber.org/protocol/pubsub#persist-items"))
            val status = SupportStatus(
                supported = hasNative,
                hasCompat = hasCompat,
                explicitXep0402 = explicitNative
            )
            supportCache[key] = status
            status
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Disco check for XEP-0402 failed safely: ${e.message}")
            SupportStatus(supported = false, hasCompat = false, explicitXep0402 = false)
        }
    }

    private fun extractElementXml(element: Element?): String {
        if (element == null) return ""
        return try {
            element.toXML(XmlEnvironment.EMPTY).toString()
        } catch (_: Throwable) {
            element.toString()
        }
    }

    fun createBookmarkedConference(
        name: String,
        jid: EntityBareJid,
        autoJoin: Boolean,
        nick: Resourcepart?,
        password: String?
    ): BookmarkedConference = object : BookmarkedConference(name, jid, autoJoin, nick, password) {}

    fun buildConferenceXml(
        name: String,
        autoJoin: Boolean,
        nick: Resourcepart?,
        password: String?
    ): String {
        val safeName = escapeXml(name)
        return buildString {
            append("<conference xmlns='").append(NS_BOOKMARKS_1)
                .append("' name='").append(safeName)
                .append("' autojoin='").append(if (autoJoin) "true" else "false").append("'>")
            val nickStr = nick?.toString()?.trim().orEmpty()
            if (nickStr.isNotEmpty()) {
                append("<nick>").append(escapeXml(nickStr)).append("</nick>")
            }
            val passStr = password?.trim().orEmpty()
            if (passStr.isNotEmpty()) {
                append("<password>").append(escapeXml(passStr)).append("</password>")
            }
            append("</conference>")
        }
    }

    fun buildConferencePayload(
        name: String,
        autoJoin: Boolean,
        nick: Resourcepart?,
        password: String?
    ): SimplePayload = SimplePayload(buildConferenceXml(name, autoJoin, nick, password))

    fun parseConferenceItem(itemId: String?, rawXml: String): BookmarkedConference? {
        val cleanId = itemId?.trim()?.substringBefore("/")?.takeIf { it.contains("@") } ?: return null
        val bareJid = try {
            JidCreate.entityBareFrom(cleanId)
        } catch (_: Throwable) {
            return null
        }
        val confTagMatch = Regex("""<(?:[a-zA-Z0-9_]+:)?conference\b([^>]*)>""", RegexOption.IGNORE_CASE).find(rawXml)
        val attrs = confTagMatch?.groupValues?.getOrNull(1).orEmpty()
        val rawName = Regex("""\bname\s*=\s*['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
            .find(attrs)?.groupValues?.getOrNull(1)
            ?.let { unescapeXml(it).trim() }
            ?.takeIf { it.isNotBlank() }
            ?: bareJid.localpartOrNull?.toString()
            ?: cleanId.substringBefore("@")
        val autoJoinAttr = Regex("""\bautojoin\s*=\s*['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
            .find(attrs)?.groupValues?.getOrNull(1)?.trim()?.lowercase()
        val autoJoin = autoJoinAttr == "true" || autoJoinAttr == "1"
        val nick = Regex("""<nick[^>]*>([^<]*)</nick>""", RegexOption.IGNORE_CASE)
            .find(rawXml)?.groupValues?.getOrNull(1)
            ?.let { unescapeXml(it).trim() }
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Resourcepart.from(it) }.getOrNull() }
        val password = Regex("""<password[^>]*>([^<]*)</password>""", RegexOption.IGNORE_CASE)
            .find(rawXml)?.groupValues?.getOrNull(1)
            ?.let { unescapeXml(it).trim() }
            ?.takeIf { it.isNotBlank() }

        return createBookmarkedConference(rawName, bareJid, autoJoin, nick, password)
    }

    private fun getOrCreateNode(conn: XMPPConnection): LeafNode {
        val bareJid = conn.user?.asBareJid()
            ?: throw IllegalStateException("XMPP connection user JID is unavailable.")
        val pubSubManager = PubSubManager.getInstanceFor(conn, bareJid)
        return pubSubManager.getLeafNode(NS_BOOKMARKS_1)
    }

    fun fetchBookmarks(conn: XMPPConnection): Result<List<BookmarkedConference>> {
        return try {
            val bareJid = conn.user?.asBareJid()
                ?: return Result.failure(IllegalStateException("User not authenticated."))
            val pubSubManager = PubSubManager.getInstanceFor(conn, bareJid)
            val node = pubSubManager.getLeafNode(NS_BOOKMARKS_1)
            val items = node.getItems<PayloadItem<*>>()
            val result = items.mapNotNull { item ->
                val xml = extractElementXml(item.payload)
                parseConferenceItem(item.id, xml)
            }
            Log.i(TAG, "Fetched ${result.size} XEP-0402 native bookmarks from PEP.")
            Result.success(result)
        } catch (e: XMPPException.XMPPErrorException) {
            val condition = e.stanzaError?.condition
            if (condition == StanzaError.Condition.item_not_found) {
                Result.success(emptyList())
            } else {
                Log.d(TAG, "XEP-0402 fetch failed ($condition): ${e.message}")
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "XEP-0402 fetch error: ${t.message}")
            Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
        }
    }

    private fun buildPublishBookmarkIq(
        roomJid: EntityBareJid,
        conferenceXml: String
    ): IQ = object : IQ("pubsub", "http://jabber.org/protocol/pubsub") {
        override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
            xml.rightAngleBracket()
            xml.append("<publish node='").append(NS_BOOKMARKS_1).append("'>")
            xml.append("<item id='").append(escapeXml(roomJid.toString())).append("'>")
            xml.append(conferenceXml)
            xml.append("</item></publish>")
            xml.append("<publish-options>")
            xml.append("<x xmlns='jabber:x:data' type='submit'>")
            xml.append("<field var='FORM_TYPE' type='hidden'><value>http://jabber.org/protocol/pubsub#publish-options</value></field>")
            xml.append("<field var='pubsub#persist_items'><value>true</value></field>")
            xml.append("<field var='pubsub#max_items'><value>max</value></field>")
            xml.append("<field var='pubsub#send_last_published_item'><value>never</value></field>")
            xml.append("<field var='pubsub#access_model'><value>").append(AccessModel.whitelist.name).append("</value></field>")
            xml.append("</x></publish-options>")
            return xml
        }
    }.apply {
        type = IQ.Type.set
    }

    fun saveBookmark(
        conn: XMPPConnection,
        roomJid: EntityBareJid,
        name: String,
        autoJoin: Boolean,
        nick: Resourcepart?,
        password: String?
    ): Result<Unit> {
        return try {
            val bareJid = conn.user?.asBareJid()
                ?: return Result.failure(IllegalStateException("User not authenticated."))
            val conferenceXml = buildConferenceXml(name, autoJoin, nick, password)
            val publishIq = buildPublishBookmarkIq(roomJid, conferenceXml)
            try {
                conn.createStanzaCollectorAndSend(publishIq).nextResultOrThrow<IQ>()
            } catch (pubEx: XMPPException.XMPPErrorException) {
                val err = pubEx.stanzaError
                val cond = err?.condition
                val isPreconditionNotMet = err?.getExtension<org.jivesoftware.smack.packet.ExtensionElement>(
                    "precondition-not-met",
                    "http://jabber.org/protocol/pubsub#errors"
                ) != null
                // Fall back to configured LeafNode publish when server rejects publish-options
                if (isPreconditionNotMet ||
                    cond == StanzaError.Condition.conflict ||
                    cond == StanzaError.Condition.not_acceptable ||
                    cond == StanzaError.Condition.item_not_found ||
                    cond == StanzaError.Condition.feature_not_implemented ||
                    cond == StanzaError.Condition.bad_request
                ) {
                    Log.d(TAG, "XEP-0402 publish-options rejected for $roomJid (cond=$cond, precondition=$isPreconditionNotMet); falling back to LeafNode publish.")
                    val pubSubManager = PubSubManager.getInstanceFor(conn, bareJid)
                    val node = try {
                        pubSubManager.getLeafNode(NS_BOOKMARKS_1)
                    } catch (e: XMPPException.XMPPErrorException) {
                        if (e.stanzaError?.condition == StanzaError.Condition.item_not_found) {
                            val created = pubSubManager.createNode(NS_BOOKMARKS_1) as LeafNode
                            try {
                                val form = created.nodeConfiguration.fillableForm
                                form.accessModel = AccessModel.whitelist
                                form.setPersistentItems(true)
                                runCatching { form.setAnswer("pubsub#max_items", "max") }
                                runCatching { form.setAnswer("pubsub#send_last_published_item", "never") }
                                created.sendConfigurationForm(form)
                            } catch (cfgEx: Exception) {
                                Log.d(TAG, "Optional XEP-0402 node config skipped: ${cfgEx.message}")
                            }
                            created
                        } else {
                            throw e
                        }
                    }
                    val item = PayloadItem(roomJid.toString(), SimplePayload(conferenceXml))
                    node.publish(item)
                } else {
                    throw pubEx
                }
            }
            Log.i(TAG, "Saved XEP-0402 bookmark for $roomJid (autojoin=$autoJoin).")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "XEP-0402 save failed for $roomJid: ${t.message}")
            Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
        }
    }

    fun removeBookmark(conn: XMPPConnection, roomJid: EntityBareJid): Result<Unit> {
        return try {
            val node = getOrCreateNode(conn)
            node.deleteItem(roomJid.toString())
            Log.i(TAG, "Removed XEP-0402 bookmark for $roomJid.")
            Result.success(Unit)
        } catch (e: XMPPException.XMPPErrorException) {
            if (e.stanzaError?.condition == StanzaError.Condition.item_not_found) {
                Result.success(Unit)
            } else {
                Log.d(TAG, "XEP-0402 remove failed for $roomJid: ${e.message}")
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "XEP-0402 remove error for $roomJid: ${t.message}")
            Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
        }
    }

    fun parsePepEvent(event: EventElement): BookmarkPepUpdate? {
        val updated = mutableListOf<BookmarkedConference>()
        val retracted = mutableListOf<String>()
        var matchedNode = false

        try {
            for (ext in event.extensions) {
                if (ext is ItemsExtension && ext.node == NS_BOOKMARKS_1) {
                    matchedNode = true
                    for (item in ext.items) {
                        when (item) {
                            is PayloadItem<*> -> {
                                parseConferenceItem(item.id, extractElementXml(item.payload))?.let {
                                    updated.add(it)
                                }
                            }
                            is RetractItem -> {
                                item.id?.trim()?.substringBefore("/")?.takeIf { it.isNotBlank() }?.let {
                                    retracted.add(it)
                                }
                            }
                        }
                    }
                }
            }
            if (!matchedNode) {
                val rawEvent = extractElementXml(event)
                if (rawEvent.contains("node='$NS_BOOKMARKS_1'") || rawEvent.contains("node=\"$NS_BOOKMARKS_1\"")) {
                    matchedNode = true
                    Regex("""<retract[^>]*id=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
                        .findAll(rawEvent)
                        .forEach { m ->
                            m.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
                                retracted.add(it)
                            }
                        }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing XEP-0402 PEP event: ${e.message}")
        }

        return if (matchedNode && (updated.isNotEmpty() || retracted.isNotEmpty())) {
            BookmarkPepUpdate(updated = updated, retractedJids = retracted)
        } else {
            null
        }
    }
}

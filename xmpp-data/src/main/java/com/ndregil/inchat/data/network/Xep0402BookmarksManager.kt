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
import org.jivesoftware.smackx.pubsub.GetItemsRequest
import org.jivesoftware.smackx.pubsub.ItemsExtension
import org.jivesoftware.smackx.pubsub.LeafNode
import org.jivesoftware.smackx.pubsub.PayloadItem
import org.jivesoftware.smackx.pubsub.PubSubElementType
import org.jivesoftware.smackx.pubsub.PubSubManager
import org.jivesoftware.smackx.pubsub.RetractItem
import org.jivesoftware.smackx.pubsub.SimplePayload
import org.jivesoftware.smackx.pubsub.packet.PubSub
import org.jxmpp.jid.EntityBareJid
import org.jxmpp.jid.impl.JidCreate
import org.jxmpp.jid.parts.Resourcepart
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.util.concurrent.ConcurrentHashMap
import javax.xml.parsers.DocumentBuilderFactory

/**
 * XEP-0402 (PEP Native Bookmarks / `urn:xmpp:bookmarks:1`) helper over XMPP PubSub/PEP.
 * Uses direct PubSub IQs so node-level disco#info quirks (e.g. NotAPubSubNodeException)
 * cannot break bookmark sync or autojoin toggles.
 */
object Xep0402BookmarksManager {
    private const val TAG = "Xep0402Bookmarks"

    const val NS_PUBSUB = "http://jabber.org/protocol/pubsub"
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

    fun markSupported(
        conn: XMPPConnection?,
        explicitXep0402: Boolean = true,
        hasCompat: Boolean? = null
    ) {
        if (conn == null) return
        val key = System.identityHashCode(conn)
        val existing = supportCache[key]
        supportCache[key] = SupportStatus(
            supported = true,
            hasCompat = hasCompat ?: existing?.hasCompat ?: false,
            explicitXep0402 = explicitXep0402 || (existing?.explicitXep0402 == true)
        )
    }

    fun isPepNodeUnsupportedCondition(condition: StanzaError.Condition?): Boolean {
        return condition == StanzaError.Condition.service_unavailable ||
            condition == StanzaError.Condition.feature_not_implemented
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
            val hasPepFeatures = (info.containsFeature("http://jabber.org/protocol/pubsub#publish-options") &&
                info.containsFeature("http://jabber.org/protocol/pubsub#persist-items")) ||
                info.identities.any {
                    it.category.equals("pubsub", ignoreCase = true) &&
                        (it.type.equals("pep", ignoreCase = true) || it.type.equals("service", ignoreCase = true))
                }
            if (explicitNative || hasPepFeatures) {
                val status = SupportStatus(
                    supported = true,
                    hasCompat = hasCompat,
                    explicitXep0402 = explicitNative
                )
                supportCache[key] = status
                return status
            }

            // Some servers do not advertise PEP features on bare JID disco#info; probe the XEP-0402 node directly
            // before deciding to fall back to XEP-0048.
            try {
                val req = PubSub.createPubsubPacket(null, IQ.Type.get, GetItemsRequest(NS_BOOKMARKS_1))
                conn.createStanzaCollectorAndSend(req).nextResultOrThrow<IQ>()
                val status = SupportStatus(supported = true, hasCompat = false, explicitXep0402 = true)
                supportCache[key] = status
                status
            } catch (probeEx: XMPPException.XMPPErrorException) {
                val cond = probeEx.stanzaError?.condition
                when {
                    cond == StanzaError.Condition.item_not_found -> {
                        val status = SupportStatus(supported = true, hasCompat = false, explicitXep0402 = true)
                        supportCache[key] = status
                        status
                    }
                    isPepNodeUnsupportedCondition(cond) -> {
                        val status = SupportStatus(supported = false, hasCompat = false, explicitXep0402 = false)
                        supportCache[key] = status
                        status
                    }
                    else -> SupportStatus(supported = false, hasCompat = false, explicitXep0402 = false)
                }
            }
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

    private fun parseConferenceDom(rawXml: String): Triple<String?, Boolean, Pair<String?, String?>>? {
        return try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(rawXml)))
            val root = doc.documentElement ?: return null
            if (!root.localName.equals("conference", ignoreCase = true) &&
                !root.nodeName.substringAfter(':').equals("conference", ignoreCase = true)
            ) {
                return null
            }
            val nameAttr = root.getAttribute("name")?.trim()?.takeIf { it.isNotBlank() }
            val autoJoinAttr = root.getAttribute("autojoin")?.trim()?.lowercase()
            val autoJoin = autoJoinAttr == "true" || autoJoinAttr == "1"
            var nickText: String? = null
            var passwordText: String? = null
            val children = root.childNodes
            for (i in 0 until children.length) {
                val node = children.item(i)
                if (node.nodeType != Node.ELEMENT_NODE) continue
                val local = (node.localName ?: node.nodeName.substringAfter(':')).lowercase()
                when (local) {
                    "nick" -> {
                        val txt = node.textContent?.trim()?.takeIf { it.isNotBlank() }
                        if (txt != null) nickText = txt
                    }
                    "password" -> {
                        val txt = node.textContent?.trim()?.takeIf { it.isNotBlank() }
                        if (txt != null) passwordText = txt
                    }
                }
            }
            Triple(nameAttr, autoJoin, nickText to passwordText)
        } catch (_: Throwable) {
            null
        }
    }

    fun parseConferenceItem(itemId: String?, rawXml: String): BookmarkedConference? {
        val cleanId = itemId?.trim()?.substringBefore("/")?.takeIf { it.contains("@") } ?: return null
        val bareJid = try {
            JidCreate.entityBareFrom(cleanId)
        } catch (_: Throwable) {
            return null
        }

        val domParsed = parseConferenceDom(rawXml)
        val rawName: String
        val autoJoin: Boolean
        val nick: Resourcepart?
        val password: String?

        if (domParsed != null) {
            rawName = domParsed.first
                ?: bareJid.localpartOrNull?.toString()
                ?: cleanId.substringBefore("@")
            autoJoin = domParsed.second
            nick = domParsed.third.first?.let { runCatching { Resourcepart.from(it) }.getOrNull() }
            password = domParsed.third.second
        } else {
            val confTagMatch = Regex("""<(?:[a-zA-Z0-9_]+:)?conference\b([^>]*)>""", RegexOption.IGNORE_CASE).find(rawXml)
            val attrs = confTagMatch?.groupValues?.getOrNull(1).orEmpty()
            rawName = Regex("""\bname\s*=\s*['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it).trim() }
                ?.takeIf { it.isNotBlank() }
                ?: bareJid.localpartOrNull?.toString()
                ?: cleanId.substringBefore("@")
            val autoJoinAttr = Regex("""\bautojoin\s*=\s*['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.getOrNull(1)?.trim()?.lowercase()
            autoJoin = autoJoinAttr == "true" || autoJoinAttr == "1"
            nick = Regex("""<nick[^>]*>([^<]*)</nick>""", RegexOption.IGNORE_CASE)
                .find(rawXml)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it).trim() }
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { Resourcepart.from(it) }.getOrNull() }
            password = Regex("""<password[^>]*>([^<]*)</password>""", RegexOption.IGNORE_CASE)
                .find(rawXml)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it).trim() }
                ?.takeIf { it.isNotBlank() }
        }

        return createBookmarkedConference(rawName, bareJid, autoJoin, nick, password)
    }

    fun parseBookmarksFromPubSubXml(rawPubSubXml: String): List<BookmarkedConference> {
        return try {
            val dbf = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = dbf.newDocumentBuilder().parse(InputSource(StringReader(rawPubSubXml)))
            val itemsNodes = doc.getElementsByTagName("*")
            val result = mutableListOf<BookmarkedConference>()
            for (i in 0 until itemsNodes.length) {
                val node = itemsNodes.item(i)
                if (node.nodeType != Node.ELEMENT_NODE) continue
                val local = (node.localName ?: node.nodeName.substringAfter(':')).lowercase()
                if (local != "item") continue
                val itemId = (node as? org.w3c.dom.Element)?.getAttribute("id")?.trim()
                if (itemId.isNullOrBlank()) continue
                val children = node.childNodes
                for (c in 0 until children.length) {
                    val child = children.item(c)
                    if (child.nodeType != Node.ELEMENT_NODE) continue
                    val childLocal = (child.localName ?: child.nodeName.substringAfter(':')).lowercase()
                    if (childLocal == "conference") {
                        val el = child as org.w3c.dom.Element
                        val confName = el.getAttribute("name")?.trim()?.takeIf { it.isNotBlank() }
                        val autoAttr = el.getAttribute("autojoin")?.trim()?.lowercase()
                        val autoJoin = autoAttr == "true" || autoAttr == "1"
                        var nickStr: String? = null
                        var passStr: String? = null
                        val sub = el.childNodes
                        for (s in 0 until sub.length) {
                            val sn = sub.item(s)
                            if (sn.nodeType != Node.ELEMENT_NODE) continue
                            val snLocal = (sn.localName ?: sn.nodeName.substringAfter(':')).lowercase()
                            when (snLocal) {
                                "nick" -> nickStr = sn.textContent?.trim()?.takeIf { it.isNotBlank() }
                                "password" -> passStr = sn.textContent?.trim()?.takeIf { it.isNotBlank() }
                            }
                        }
                        val cleanId = itemId.substringBefore("/").takeIf { it.contains("@") } ?: continue
                        val bareJid = runCatching { JidCreate.entityBareFrom(cleanId) }.getOrNull() ?: continue
                        val resolvedName = confName ?: bareJid.localpartOrNull?.toString() ?: cleanId.substringBefore("@")
                        val nick = nickStr?.let { runCatching { Resourcepart.from(it) }.getOrNull() }
                        result.add(createBookmarkedConference(resolvedName, bareJid, autoJoin, nick, passStr))
                    }
                }
            }
            result
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun fetchBookmarks(conn: XMPPConnection): Result<List<BookmarkedConference>> {
        return try {
            if (conn.user?.asBareJid() == null) {
                return Result.failure(IllegalStateException("User not authenticated."))
            }
            val req = PubSub.createPubsubPacket(null, IQ.Type.get, GetItemsRequest(NS_BOOKMARKS_1))
            val response = conn.createStanzaCollectorAndSend(req).nextResultOrThrow<IQ>()
            val result = if (response is PubSub) {
                val itemsExt = response.getExtension<ItemsExtension>(PubSubElementType.ITEMS)
                val parsedFromSmack = itemsExt?.items.orEmpty().mapNotNull { item ->
                    val payloadItem = item as? PayloadItem<*> ?: return@mapNotNull null
                    val xml = extractElementXml(payloadItem.payload)
                    parseConferenceItem(payloadItem.id, xml)
                }
                if (parsedFromSmack.isNotEmpty() || itemsExt != null) {
                    parsedFromSmack
                } else {
                    parseBookmarksFromPubSubXml(extractElementXml(response))
                }
            } else {
                parseBookmarksFromPubSubXml(extractElementXml(response))
            }
            markSupported(conn, explicitXep0402 = true)
            Log.i(TAG, "Fetched ${result.size} XEP-0402 native bookmarks from PEP.")
            Result.success(result)
        } catch (e: XMPPException.XMPPErrorException) {
            val condition = e.stanzaError?.condition
            if (condition == StanzaError.Condition.item_not_found) {
                markSupported(conn, explicitXep0402 = true)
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

    fun buildPublishBookmarkIq(
        roomJid: EntityBareJid,
        conferenceXml: String
    ): IQ = object : IQ("pubsub", NS_PUBSUB) {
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

    fun buildPlainPublishBookmarkIq(
        roomJid: EntityBareJid,
        conferenceXml: String
    ): IQ = object : IQ("pubsub", NS_PUBSUB) {
        override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
            xml.rightAngleBracket()
            xml.append("<publish node='").append(NS_BOOKMARKS_1).append("'>")
            xml.append("<item id='").append(escapeXml(roomJid.toString())).append("'>")
            xml.append(conferenceXml)
            xml.append("</item></publish>")
            return xml
        }
    }.apply {
        type = IQ.Type.set
    }

    fun buildRetractBookmarkIq(
        roomJid: EntityBareJid
    ): IQ = object : IQ("pubsub", NS_PUBSUB) {
        override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
            xml.rightAngleBracket()
            xml.append("<retract node='").append(NS_BOOKMARKS_1).append("' notify='true'>")
            xml.append("<item id='").append(escapeXml(roomJid.toString())).append("'/>")
            xml.append("</retract>")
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
                val shouldRetryPlainPublish = isPreconditionNotMet ||
                    cond == StanzaError.Condition.conflict ||
                    cond == StanzaError.Condition.not_acceptable ||
                    cond == StanzaError.Condition.item_not_found ||
                    cond == StanzaError.Condition.feature_not_implemented ||
                    cond == StanzaError.Condition.bad_request
                if (!shouldRetryPlainPublish) {
                    throw pubEx
                }

                Log.d(
                    TAG,
                    "XEP-0402 publish-options rejected for $roomJid (cond=$cond, precondition=$isPreconditionNotMet); retrying direct plain PEP publish."
                )
                val plainIq = buildPlainPublishBookmarkIq(roomJid, conferenceXml)
                try {
                    conn.createStanzaCollectorAndSend(plainIq).nextResultOrThrow<IQ>()
                } catch (plainEx: XMPPException.XMPPErrorException) {
                    if (plainEx.stanzaError?.condition != StanzaError.Condition.item_not_found) {
                        throw plainEx
                    }
                    // Node does not auto-create on publish; create + configure once, then publish directly.
                    val pubSubManager = PubSubManager.getInstanceFor(conn, bareJid)
                    val created = runCatching { pubSubManager.createNode(NS_BOOKMARKS_1) as? LeafNode }.getOrNull()
                    if (created != null) {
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
                    }
                    conn.createStanzaCollectorAndSend(buildPlainPublishBookmarkIq(roomJid, conferenceXml))
                        .nextResultOrThrow<IQ>()
                }
            }
            markSupported(conn, explicitXep0402 = true)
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
            if (conn.user?.asBareJid() == null) {
                return Result.failure(IllegalStateException("User not authenticated."))
            }
            val retractIq = buildRetractBookmarkIq(roomJid)
            conn.createStanzaCollectorAndSend(retractIq).nextResultOrThrow<IQ>()
            markSupported(conn, explicitXep0402 = true)
            Log.i(TAG, "Removed XEP-0402 bookmark for $roomJid.")
            Result.success(Unit)
        } catch (e: XMPPException.XMPPErrorException) {
            if (e.stanzaError?.condition == StanzaError.Condition.item_not_found) {
                markSupported(conn, explicitXep0402 = true)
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

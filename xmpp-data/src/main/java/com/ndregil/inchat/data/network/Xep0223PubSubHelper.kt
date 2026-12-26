package com.ndregil.inchat.data.network

import android.util.Log
import kotlinx.coroutines.CancellationException
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.XMPPException
import org.jivesoftware.smack.packet.Element
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.packet.StanzaError
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager
import org.jivesoftware.smackx.pubsub.AccessModel
import org.jivesoftware.smackx.pubsub.LeafNode
import org.jivesoftware.smackx.pubsub.PayloadItem
import org.jivesoftware.smackx.pubsub.PubSubManager
import org.jivesoftware.smackx.pubsub.PublishModel
import org.jivesoftware.smackx.pubsub.SimplePayload
import java.util.concurrent.ConcurrentHashMap

/**
 * XEP-0223: Persistent Storage of Private Data via PubSub.
 * Ensures PEP / PubSub nodes storing private or persistent data configure
 * `pubsub#access_model=whitelist`, `pubsub#persist_items=true`, and
 * `pubsub#publish-options` preconditions accurately.
 */
object Xep0223PubSubHelper {
    private const val TAG = "Xep0223PubSubHelper"

    const val NS_PUBSUB = "http://jabber.org/protocol/pubsub"
    const val NS_PUBSUB_PUBLISH_OPTIONS = "http://jabber.org/protocol/pubsub#publish-options"
    const val NS_PUBSUB_PERSIST_ITEMS = "http://jabber.org/protocol/pubsub#persist-items"
    const val NS_PUBSUB_CONFIG_NODE = "http://jabber.org/protocol/pubsub#config-node"

    data class Capabilities(
        val supportsPublishOptions: Boolean = false,
        val supportsPersistItems: Boolean = false,
        val supportsConfigNode: Boolean = false
    ) {
        val supportsPrivatePersistentStorage: Boolean
            get() = supportsPublishOptions && supportsPersistItems
    }

    private val capabilityCache = ConcurrentHashMap<Int, Capabilities>()

    fun clearCacheForConnection(conn: XMPPConnection?) {
        if (conn != null) {
            capabilityCache.remove(System.identityHashCode(conn))
        }
    }

    fun checkCapabilities(conn: XMPPConnection): Capabilities {
        val key = System.identityHashCode(conn)
        capabilityCache[key]?.let { return it }
        return try {
            val bareJid = conn.user?.asBareJid() ?: return Capabilities()
            val info = ServiceDiscoveryManager.getInstanceFor(conn).discoverInfo(bareJid)
            val caps = Capabilities(
                supportsPublishOptions = info.containsFeature(NS_PUBSUB_PUBLISH_OPTIONS),
                supportsPersistItems = info.containsFeature(NS_PUBSUB_PERSIST_ITEMS),
                supportsConfigNode = info.containsFeature(NS_PUBSUB_CONFIG_NODE)
            )
            capabilityCache[key] = caps
            caps
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "XEP-0223 capability disco failed safely: ${e.message}")
            Capabilities()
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

    fun buildPublishWithOptionsIq(
        nodeName: String,
        itemId: String,
        innerPayloadXml: String,
        accessModel: AccessModel = AccessModel.whitelist,
        persistItems: Boolean = true,
        sendLastPublishedItem: String = "never",
        maxItems: String = "1"
    ): IQ = object : IQ("pubsub", NS_PUBSUB) {
        override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
            xml.rightAngleBracket()
            xml.append("<publish node='").append(escapeXml(nodeName)).append("'>")
            xml.append("<item id='").append(escapeXml(itemId)).append("'>")
            xml.append(innerPayloadXml)
            xml.append("</item></publish>")
            xml.append("<publish-options>")
            xml.append("<x xmlns='jabber:x:data' type='submit'>")
            xml.append("<field var='FORM_TYPE' type='hidden'><value>").append(NS_PUBSUB_PUBLISH_OPTIONS).append("</value></field>")
            xml.append("<field var='pubsub#persist_items'><value>").append(if (persistItems) "true" else "false").append("</value></field>")
            xml.append("<field var='pubsub#max_items'><value>").append(escapeXml(maxItems)).append("</value></field>")
            xml.append("<field var='pubsub#send_last_published_item'><value>").append(escapeXml(sendLastPublishedItem)).append("</value></field>")
            xml.append("<field var='pubsub#access_model'><value>").append(accessModel.name).append("</value></field>")
            xml.append("</x></publish-options>")
            return xml
        }
    }.apply {
        type = IQ.Type.set
    }

    /**
     * Publishes an item cleanly to a private persistent PEP node adhering to XEP-0223.
     * Automatically configures node access_model=whitelist and persist_items=true if a
     * precondition conflict (XEP-0223 section 3.2) occurs.
     */
    fun publishPrivatePersistentItem(
        conn: XMPPConnection,
        nodeName: String,
        itemId: String,
        innerPayloadXml: String,
        accessModel: AccessModel = AccessModel.whitelist,
        sendLastPublishedItem: String = "never",
        maxItems: String = "1"
    ): Result<Unit> {
        return try {
            val bareJid = conn.user?.asBareJid()
                ?: return Result.failure(IllegalStateException("XMPP connection user unavailable."))
            val iq = buildPublishWithOptionsIq(
                nodeName = nodeName,
                itemId = itemId,
                innerPayloadXml = innerPayloadXml,
                accessModel = accessModel,
                persistItems = true,
                sendLastPublishedItem = sendLastPublishedItem,
                maxItems = maxItems
            )
            try {
                conn.sendIqRequestAndWaitForResponse<IQ>(iq)
                return Result.success(Unit)
            } catch (e: XMPPException.XMPPErrorException) {
                val condition = e.stanzaError?.condition
                Log.d(TAG, "Publish-options on $nodeName returned $condition (${e.message}), trying node config")
                val shouldReconfigure = condition == StanzaError.Condition.conflict ||
                    condition == StanzaError.Condition.bad_request ||
                    condition == StanzaError.Condition.feature_not_implemented ||
                    condition == StanzaError.Condition.item_not_found
                if (!shouldReconfigure) {
                    return Result.failure(e)
                }
            }

            val pubSub = PubSubManager.getInstanceFor(conn, bareJid)
            val leafNode = try {
                pubSub.getLeafNode(nodeName)
            } catch (_: Exception) {
                val created = pubSub.createNode(nodeName) as LeafNode
                runCatching {
                    configureLeafNode(created, accessModel = accessModel, persistItems = true)
                }
                created
            }

            // Ensure existing node conforms to private/persistent settings
            runCatching {
                configureLeafNode(leafNode, accessModel = accessModel, persistItems = true)
            }

            leafNode.publish(PayloadItem(itemId, SimplePayload(innerPayloadXml)))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "XEP-0223 publish failed on $nodeName: ${t.message}")
            Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
        }
    }

    /**
     * Fetches the XML payload string of an item (or first available item) from a user's PEP/PubSub node.
     */
    fun fetchPrivateItemXml(
        conn: XMPPConnection,
        nodeName: String,
        preferredItemId: String? = null
    ): Result<String?> {
        return try {
            val bareJid = conn.user?.asBareJid()
                ?: return Result.failure(IllegalStateException("XMPP connection user unavailable."))
            val pubSub = PubSubManager.getInstanceFor(conn, bareJid)
            val leafNode = pubSub.getLeafNode(nodeName)
            val items = leafNode.getItems<PayloadItem<*>>()
            val target = if (!preferredItemId.isNullOrBlank()) {
                items.firstOrNull { it.id == preferredItemId } ?: items.firstOrNull()
            } else {
                items.firstOrNull()
            }
            val payload = target?.payload as? Element
            val xml = payload?.let {
                runCatching { it.toXML(XmlEnvironment.EMPTY).toString() }.getOrElse { it.toString() }
            }
            Result.success(xml)
        } catch (e: XMPPException.XMPPErrorException) {
            if (e.stanzaError?.condition == StanzaError.Condition.item_not_found) {
                Result.success(null)
            } else {
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(if (t is Exception) t else Exception(t.message ?: t.javaClass.simpleName, t))
        }
    }

    fun configureLeafNode(
        leafNode: LeafNode,
        accessModel: AccessModel = AccessModel.whitelist,
        persistItems: Boolean = true
    ) {
        val currentConfig = leafNode.nodeConfiguration
        val submitForm = currentConfig.fillableForm
        submitForm.setPersistentItems(persistItems)
        submitForm.accessModel = accessModel
        submitForm.publishModel = PublishModel.publishers
        leafNode.sendConfigurationForm(submitForm)
    }
}

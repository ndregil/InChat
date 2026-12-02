package com.ndregil.inchat.data.network

import android.content.Context
import android.util.Base64
import android.util.Log
import com.ndregil.inchat.ui.model.FeedComment
import com.ndregil.inchat.ui.model.FeedMediaType
import com.ndregil.inchat.ui.model.FeedPost
import com.ndregil.inchat.ui.model.FeedSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smack.packet.Element
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager
import org.jivesoftware.smackx.pubsub.AccessModel
import org.jivesoftware.smackx.pubsub.EventElement
import org.jivesoftware.smackx.pubsub.ItemsExtension
import org.jivesoftware.smackx.pubsub.LeafNode
import org.jivesoftware.smackx.pubsub.PayloadItem
import org.jivesoftware.smackx.pubsub.PubSubManager
import org.jivesoftware.smackx.pubsub.PublishModel
import org.jivesoftware.smackx.pubsub.SimplePayload
import org.json.JSONArray
import org.json.JSONObject
import org.jxmpp.jid.BareJid
import org.jxmpp.jid.impl.JidCreate
import java.util.concurrent.ConcurrentHashMap

data class FeedEngagement(
    val isLiked: Boolean = false,
    val likesCount: Int = 0,
    val comments: List<FeedComment> = emptyList(),
    val sharesCount: Int = 0
)

/**
 * XMPP PubSub (XEP-0060) & PEP (XEP-0163) manager for InChat Feed (Beranda & Jelajah).
 * Uses zero external cloud storage; relies exclusively on XMPP PEP/PubSub nodes and
 * local device state persistence for engagement (likes, comments, shares, follows).
 */
class PubSubFeedManager(private val context: Context) {

    companion object {
        private const val TAG = "PubSubFeedManager"
        const val PEP_FEED_NODE = "urn:inchat:feed"
        const val EXPLORE_FEED_NODE = "inchat_explore_feed"
        const val PAYLOAD_NS = "urn:inchat:feed"
        private const val PREFS_NAME = "inchat_pubsub_feed_state"
    }

    private val pubsubServiceCache = ConcurrentHashMap<String, String>()

    fun buildPostXmlPayload(post: FeedPost): SimplePayload {
        val json = JSONObject().apply {
            put("id", post.id)
            put("authorJid", post.authorJid.trim().substringBefore("/").lowercase())
            put("authorName", post.authorName)
            put("text", post.text)
            put("timestamp", post.timestamp)
            if (!post.mediaUrl.isNullOrBlank()) put("mediaUrl", post.mediaUrl)
            put("mediaType", post.mediaType.name)
            if (!post.fileName.isNullOrBlank()) put("fileName", post.fileName)
            if (!post.fileMimeType.isNullOrBlank()) put("fileMimeType", post.fileMimeType)
            if (!post.backgroundColorHex.isNullOrBlank()) put("bgColor", post.backgroundColorHex)
            put("source", post.source.name)
        }.toString()
        val encoded = Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return SimplePayload("<post xmlns='$PAYLOAD_NS' v='1'>$encoded</post>")
    }

    fun parsePayloadToFeedPost(
        rawXml: String,
        fallbackAuthorJid: String = "",
        fallbackItemId: String = "",
        defaultSource: FeedSource = FeedSource.STORY
    ): FeedPost? {
        if (rawXml.isBlank()) return null

        // 1. Decode our Base64 JSON payload inside <post xmlns='urn:inchat:feed'>...</post>
        val postBodyMatch = "<post[^>]*>([A-Za-z0-9+/=\\s_-]+)</post>".toRegex().find(rawXml)
        if (postBodyMatch != null) {
            val b64 = postBodyMatch.groupValues[1].replace("\\s+".toRegex(), "")
            try {
                val decodedJson = String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
                val obj = JSONObject(decodedJson)
                val id = obj.optString("id", fallbackItemId).ifBlank { fallbackItemId }
                val authorJid = obj.optString("authorJid", fallbackAuthorJid)
                    .ifBlank { fallbackAuthorJid }
                    .trim()
                    .substringBefore("/")
                    .lowercase()
                if (id.isBlank() || authorJid.isBlank()) return null

                val authorName = obj.optString("authorName", authorJid.substringBefore("@"))
                    .ifBlank { authorJid.substringBefore("@") }
                val text = obj.optString("text", "")
                val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                val mediaUrl = obj.optString("mediaUrl", "").takeIf { it.isNotBlank() }
                val mediaTypeStr = obj.optString("mediaType", FeedMediaType.TEXT.name)
                val mediaType = runCatching { FeedMediaType.valueOf(mediaTypeStr) }.getOrDefault(FeedMediaType.TEXT)
                val fileName = obj.optString("fileName", "").takeIf { it.isNotBlank() }
                val fileMimeType = obj.optString("fileMimeType", "").takeIf { it.isNotBlank() }
                val bgColor = obj.optString("bgColor", "").takeIf { it.isNotBlank() }
                val sourceStr = obj.optString("source", defaultSource.name)
                val source = runCatching { FeedSource.valueOf(sourceStr) }.getOrDefault(defaultSource)

                return FeedPost(
                    id = id,
                    authorJid = authorJid,
                    authorName = authorName,
                    text = text,
                    timestamp = timestamp,
                    mediaUrl = mediaUrl,
                    mediaType = mediaType,
                    fileName = fileName,
                    fileMimeType = fileMimeType,
                    backgroundColorHex = bgColor,
                    source = source
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed decoding Base64 feed payload: ${e.message}")
            }
        }

        // 2. Fallback: support Atom-like <entry> payloads if encountered on public PubSub nodes
        val title = "<title[^>]*>([^<]+)</title>".toRegex().find(rawXml)?.groupValues?.get(1)?.trim().orEmpty()
        val summary = "<summary[^>]*>([^<]+)</summary>".toRegex().find(rawXml)?.groupValues?.get(1)?.trim()
            ?: "<content[^>]*>([^<]+)</content>".toRegex().find(rawXml)?.groupValues?.get(1)?.trim().orEmpty()
        val combined = listOf(title, summary).filter { it.isNotBlank() }.joinToString("\n")
        if (combined.isNotBlank() && fallbackAuthorJid.isNotBlank() && fallbackItemId.isNotBlank()) {
            val cleanJid = fallbackAuthorJid.trim().substringBefore("/").lowercase()
            return FeedPost(
                id = fallbackItemId,
                authorJid = cleanJid,
                authorName = cleanJid.substringBefore("@"),
                text = combined,
                timestamp = System.currentTimeMillis(),
                source = defaultSource
            )
        }
        return null
    }

    private fun extractPayloadXml(payload: Element?): String {
        if (payload == null) return ""
        return try {
            payload.toXML(XmlEnvironment.EMPTY).toString()
        } catch (_: Exception) {
            payload.toString()
        }
    }

    /**
     * Publishes a story/post to the authenticated user's personal PEP node ("urn:inchat:feed")
     * so contacts can retrieve past posts even after being offline or adding each other later.
     */
    suspend fun publishToPersonalPep(
        connection: XMPPTCPConnection,
        post: FeedPost
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!connection.isConnected || !connection.isAuthenticated) {
                return@withContext Result.failure(IllegalStateException("XMPP not authenticated"))
            }
            val pubSubManager = PubSubManager.getInstanceFor(connection)
            val node = getOrCreateLeafNode(
                pubSubManager = pubSubManager,
                nodeId = PEP_FEED_NODE,
                accessModel = AccessModel.presence,
                publishModel = null,
                maxItems = 30
            )
            node.publish(PayloadItem(post.id, buildPostXmlPayload(post)))
            Log.i(TAG, "Published post ${post.id} to personal PEP node $PEP_FEED_NODE")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Personal PEP publish failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Fetches posts from the user's own PEP node and all contact/followed JIDs' PEP nodes.
     * Never creates fake/demo entries; contacts without a PEP node or items simply yield empty.
     */
    suspend fun fetchContactsAndMyPepPosts(
        connection: XMPPTCPConnection,
        myBareJid: String,
        targetBareJids: Collection<String>
    ): List<FeedPost> = withContext(Dispatchers.IO) {
        if (!connection.isConnected || !connection.isAuthenticated) return@withContext emptyList()

        val cleanMyJid = myBareJid.trim().substringBefore("/").lowercase()
        val uniqueTargets = targetBareJids
            .map { it.trim().substringBefore("/").lowercase() }
            .filter { it.isNotBlank() && it.contains("@") }
            .distinct()

        val semaphore = Semaphore(4)
        coroutineScope {
            val allJids = (listOf(cleanMyJid) + uniqueTargets).filter { it.isNotBlank() }.distinct()
            allJids.map { bareJid ->
                async {
                    semaphore.withPermit {
                        withTimeoutOrNull(3_500L) {
                            fetchPepPostsForJid(
                                connection = connection,
                                targetBareJid = bareJid,
                                isSelf = bareJid.equals(cleanMyJid, ignoreCase = true)
                            )
                        } ?: emptyList()
                    }
                }
            }.awaitAll().flatten()
        }.distinctBy { it.id }
    }

    private fun fetchPepPostsForJid(
        connection: XMPPTCPConnection,
        targetBareJid: String,
        isSelf: Boolean
    ): List<FeedPost> {
        return try {
            val pubSubManager = if (isSelf) {
                PubSubManager.getInstanceFor(connection)
            } else {
                PubSubManager.getInstanceFor(connection, JidCreate.bareFrom(targetBareJid))
            }
            val leafNode = pubSubManager.getLeafNode(PEP_FEED_NODE)
            val items = leafNode.getItems<PayloadItem<SimplePayload>>()
            items.mapNotNull { item ->
                val xml = extractPayloadXml(item.payload)
                parsePayloadToFeedPost(
                    rawXml = xml,
                    fallbackAuthorJid = targetBareJid,
                    fallbackItemId = item.id ?: "",
                    defaultSource = FeedSource.STORY
                )
            }
        } catch (e: Exception) {
            Log.d(TAG, "No PEP feed items for $targetBareJid: ${e.message}")
            emptyList()
        }
    }

    fun parseIncomingPepEvent(event: EventElement, fromBareJid: String): List<FeedPost> {
        val result = mutableListOf<FeedPost>()
        event.extensions.filterIsInstance<ItemsExtension>().forEach { itemsExt ->
            if (itemsExt.node == PEP_FEED_NODE) {
                itemsExt.items.forEach { item ->
                    val payloadItem = item as? PayloadItem<*> ?: return@forEach
                    val xml = extractPayloadXml(payloadItem.payload)
                    parsePayloadToFeedPost(
                        rawXml = xml,
                        fallbackAuthorJid = fromBareJid,
                        fallbackItemId = payloadItem.id ?: "",
                        defaultSource = FeedSource.STORY
                    )?.let { result.add(it) }
                }
            }
        }
        return result
    }

    suspend fun discoverPubSubServiceJid(connection: XMPPTCPConnection): BareJid? = withContext(Dispatchers.IO) {
        val domain = connection.xmppServiceDomain?.toString().orEmpty().trim()
        if (domain.isBlank()) return@withContext null

        pubsubServiceCache[domain]?.let { cached ->
            return@withContext runCatching { JidCreate.bareFrom(cached) }.getOrNull()
        }

        try {
            val sdm = ServiceDiscoveryManager.getInstanceFor(connection)
            val items = sdm.discoverItems(JidCreate.domainBareFrom(domain))
            for (item in items.items) {
                val entityJid = item.entityID ?: continue
                val info = try {
                    withTimeoutOrNull(2_500L) { sdm.discoverInfo(entityJid) }
                } catch (_: Exception) {
                    null
                }
                val isPubSub = info?.identities?.any {
                    it.category.equals("pubsub", ignoreCase = true) &&
                        it.type.equals("service", ignoreCase = true)
                } == true
                if (isPubSub) {
                    val bare = entityJid.asBareJid()
                    pubsubServiceCache[domain] = bare.toString()
                    return@withContext bare
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "PubSub service discovery failed for $domain: ${e.message}")
        }

        val fallback = "pubsub.$domain"
        pubsubServiceCache[domain] = fallback
        runCatching { JidCreate.bareFrom(fallback) }.getOrNull()
    }

    /**
     * Publishes a public post to the XMPP server's PubSub service (Jelajah tab).
     */
    suspend fun publishToExplorePubSub(
        connection: XMPPTCPConnection,
        post: FeedPost
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!connection.isConnected || !connection.isAuthenticated) {
                return@withContext Result.failure(IllegalStateException("Belum terhubung ke server XMPP."))
            }
            val pubsubJid = discoverPubSubServiceJid(connection)
                ?: return@withContext Result.failure(IllegalStateException("Layanan PubSub server tidak ditemukan."))

            val pubSubManager = PubSubManager.getInstanceFor(connection, pubsubJid)
            val node = getOrCreateLeafNode(
                pubSubManager = pubSubManager,
                nodeId = EXPLORE_FEED_NODE,
                accessModel = AccessModel.open,
                publishModel = PublishModel.open,
                maxItems = 50
            )
            node.publish(PayloadItem(post.id, buildPostXmlPayload(post)))
            Log.i(TAG, "Published post ${post.id} to Explore PubSub $pubsubJid/$EXPLORE_FEED_NODE")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Explore PubSub publish failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Fetches public posts from the XMPP server's PubSub Jelajah node.
     */
    suspend fun fetchExplorePubSubPosts(
        connection: XMPPTCPConnection
    ): Result<List<FeedPost>> = withContext(Dispatchers.IO) {
        try {
            if (!connection.isConnected || !connection.isAuthenticated) {
                return@withContext Result.failure(IllegalStateException("Belum terhubung ke server XMPP."))
            }
            val pubsubJid = discoverPubSubServiceJid(connection)
                ?: return@withContext Result.failure(IllegalStateException("Layanan PubSub server tidak ditemukan."))

            val pubSubManager = PubSubManager.getInstanceFor(connection, pubsubJid)
            val posts = mutableListOf<FeedPost>()

            val mainNode = runCatching { pubSubManager.getLeafNode(EXPLORE_FEED_NODE) }.getOrNull()
            if (mainNode != null) {
                val items = mainNode.getItems<PayloadItem<SimplePayload>>()
                items.forEach { item ->
                    val xml = extractPayloadXml(item.payload)
                    parsePayloadToFeedPost(
                        rawXml = xml,
                        fallbackAuthorJid = pubsubJid.toString(),
                        fallbackItemId = item.id ?: "",
                        defaultSource = FeedSource.PUBSUB
                    )?.let { posts.add(it) }
                }
            } else {
                // Node does not exist yet on this server -> try discovering any public feed nodes
                val discovered = runCatching { pubSubManager.discoverNodes(null) }.getOrNull()
                discovered?.items?.take(5)?.forEach { item ->
                    val nodeId = item.node ?: return@forEach
                    if (nodeId == EXPLORE_FEED_NODE || nodeId.contains("feed", ignoreCase = true)) {
                        runCatching {
                            val leaf = pubSubManager.getLeafNode(nodeId)
                            leaf.getItems<PayloadItem<SimplePayload>>().forEach { pItem ->
                                val xml = extractPayloadXml(pItem.payload)
                                parsePayloadToFeedPost(
                                    rawXml = xml,
                                    fallbackAuthorJid = pubsubJid.toString(),
                                    fallbackItemId = pItem.id ?: "",
                                    defaultSource = FeedSource.PUBSUB
                                )?.let { posts.add(it) }
                            }
                        }
                    }
                }
            }

            Result.success(posts.distinctBy { it.id }.sortedByDescending { it.timestamp })
        } catch (e: Exception) {
            Log.w(TAG, "Fetch Explore PubSub failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun getOrCreateLeafNode(
        pubSubManager: PubSubManager,
        nodeId: String,
        accessModel: AccessModel?,
        publishModel: PublishModel?,
        maxItems: Int
    ): LeafNode {
        return try {
            pubSubManager.getLeafNode(nodeId)
        } catch (_: Exception) {
            val created = pubSubManager.createNode(nodeId) as LeafNode
            try {
                val form = created.nodeConfiguration.fillableForm
                if (accessModel != null) form.accessModel = accessModel
                if (publishModel != null) form.publishModel = publishModel
                form.setPersistentItems(true)
                form.maxItems = maxItems
                created.sendConfigurationForm(form)
            } catch (cfgEx: Exception) {
                Log.d(TAG, "Optional PubSub node config skipped for $nodeId: ${cfgEx.message}")
            }
            created
        }
    }

    // --- Local Device State Persistence (Likes, Comments, Shares, Followed JIDs, Cached Jelajah) ---

    private fun accountKey(myJid: String): String {
        val clean = myJid.trim().substringBefore("/").lowercase()
        return if (clean.isBlank()) "default" else clean
    }

    fun loadFollowedJids(myJid: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getStringSet("followed_${accountKey(myJid)}", emptySet()) ?: emptySet()
        return raw.map { it.trim().substringBefore("/").lowercase() }.filter { it.isNotBlank() }.toSet()
    }

    fun saveFollowedJids(myJid: String, jids: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet("followed_${accountKey(myJid)}", jids).apply()
    }

    fun loadCachedExplorePosts(myJid: String): List<FeedPost> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("explore_cache_${accountKey(myJid)}", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val o = arr.optJSONObject(idx) ?: return@mapNotNull null
                FeedPost(
                    id = o.optString("id"),
                    authorJid = o.optString("authorJid"),
                    authorName = o.optString("authorName"),
                    text = o.optString("text"),
                    timestamp = o.optLong("timestamp"),
                    mediaUrl = o.optString("mediaUrl", "").takeIf { it.isNotBlank() },
                    mediaType = runCatching { FeedMediaType.valueOf(o.optString("mediaType", "TEXT")) }
                        .getOrDefault(FeedMediaType.TEXT),
                    fileName = o.optString("fileName", "").takeIf { it.isNotBlank() },
                    fileMimeType = o.optString("fileMimeType", "").takeIf { it.isNotBlank() },
                    backgroundColorHex = o.optString("bgColor", "").takeIf { it.isNotBlank() },
                    source = FeedSource.PUBSUB
                ).takeIf { it.id.isNotBlank() && it.authorJid.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCachedExplorePosts(myJid: String, posts: List<FeedPost>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        posts.take(60).forEach { post ->
            arr.put(JSONObject().apply {
                put("id", post.id)
                put("authorJid", post.authorJid)
                put("authorName", post.authorName)
                put("text", post.text)
                put("timestamp", post.timestamp)
                if (!post.mediaUrl.isNullOrBlank()) put("mediaUrl", post.mediaUrl)
                put("mediaType", post.mediaType.name)
                if (!post.fileName.isNullOrBlank()) put("fileName", post.fileName)
                if (!post.fileMimeType.isNullOrBlank()) put("fileMimeType", post.fileMimeType)
                if (!post.backgroundColorHex.isNullOrBlank()) put("bgColor", post.backgroundColorHex)
            })
        }
        prefs.edit().putString("explore_cache_${accountKey(myJid)}", arr.toString()).apply()
    }

    fun loadInteractions(myJid: String): Map<String, FeedEngagement> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("interactions_${accountKey(myJid)}", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val map = mutableMapOf<String, FeedEngagement>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val postId = keys.next()
                val obj = root.optJSONObject(postId) ?: continue
                val commentsArr = obj.optJSONArray("comments") ?: JSONArray()
                val comments = (0 until commentsArr.length()).mapNotNull { idx ->
                    val c = commentsArr.optJSONObject(idx) ?: return@mapNotNull null
                    val cId = c.optString("id")
                    val cAuthorJid = c.optString("authorJid")
                    val cAuthorName = c.optString("authorName")
                    val cText = c.optString("text")
                    val cTs = c.optLong("timestamp")
                    val cMediaUrl = c.optString("mediaUrl", "").takeIf { it.isNotBlank() }
                    val cMediaType = runCatching { FeedMediaType.valueOf(c.optString("mediaType", "TEXT")) }
                        .getOrDefault(FeedMediaType.TEXT)
                    val cFileName = c.optString("fileName", "").takeIf { it.isNotBlank() }
                    val cFileMimeType = c.optString("fileMimeType", "").takeIf { it.isNotBlank() }
                    val cLikesCount = c.optInt("likesCount", 0)
                    val cIsLiked = c.optBoolean("isLiked", false)
                    val cParentId = c.optString("parentCommentId", "").takeIf { it.isNotBlank() }
                    val cReplyToName = c.optString("replyToAuthorName", "").takeIf { it.isNotBlank() }
                    if (cId.isNotBlank() && (cText.isNotBlank() || cMediaUrl != null)) {
                        FeedComment(
                            id = cId,
                            authorJid = cAuthorJid,
                            authorName = cAuthorName,
                            text = cText,
                            timestamp = cTs,
                            mediaUrl = cMediaUrl,
                            mediaType = cMediaType,
                            fileName = cFileName,
                            fileMimeType = cFileMimeType,
                            likesCount = cLikesCount,
                            isLiked = cIsLiked,
                            parentCommentId = cParentId,
                            replyToAuthorName = cReplyToName
                        )
                    } else null
                }
                map[postId] = FeedEngagement(
                    isLiked = obj.optBoolean("isLiked", false),
                    likesCount = obj.optInt("likesCount", 0),
                    comments = comments,
                    sharesCount = obj.optInt("sharesCount", 0)
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveInteractions(myJid: String, map: Map<String, FeedEngagement>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val root = JSONObject()
        map.forEach { (postId, eng) ->
            val commentsArr = JSONArray()
            eng.comments.forEach { c ->
                commentsArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("authorJid", c.authorJid)
                    put("authorName", c.authorName)
                    put("text", c.text)
                    put("timestamp", c.timestamp)
                    if (!c.mediaUrl.isNullOrBlank()) put("mediaUrl", c.mediaUrl)
                    put("mediaType", c.mediaType.name)
                    if (!c.fileName.isNullOrBlank()) put("fileName", c.fileName)
                    if (!c.fileMimeType.isNullOrBlank()) put("fileMimeType", c.fileMimeType)
                    put("likesCount", c.likesCount)
                    put("isLiked", c.isLiked)
                    if (!c.parentCommentId.isNullOrBlank()) put("parentCommentId", c.parentCommentId)
                    if (!c.replyToAuthorName.isNullOrBlank()) put("replyToAuthorName", c.replyToAuthorName)
                })
            }
            root.put(postId, JSONObject().apply {
                put("isLiked", eng.isLiked)
                put("likesCount", eng.likesCount)
                put("sharesCount", eng.sharesCount)
                put("comments", commentsArr)
            })
        }
        prefs.edit().putString("interactions_${accountKey(myJid)}", root.toString()).apply()
    }
}

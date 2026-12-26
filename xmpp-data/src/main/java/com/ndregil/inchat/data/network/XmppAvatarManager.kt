package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.UserPresence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jivesoftware.smack.SmackException
import org.jivesoftware.smack.StanzaListener
import org.jivesoftware.smack.filter.StanzaTypeFilter
import org.jivesoftware.smack.packet.Element
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.Presence
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smackx.pubsub.EventElement
import org.jivesoftware.smackx.pubsub.ItemsExtension
import org.jivesoftware.smackx.pubsub.LeafNode
import org.jivesoftware.smackx.pubsub.PayloadItem
import org.jivesoftware.smackx.pubsub.PubSubManager
import org.jivesoftware.smackx.pubsub.SimplePayload
import org.jivesoftware.smackx.vcardtemp.VCardManager
import org.jivesoftware.smackx.vcardtemp.packet.VCard
import org.jxmpp.jid.impl.JidCreate
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Manager class for fetching and caching user and room avatars via XMPP vCard-temp (XEP-0054),
 * vCard-Based Avatars (XEP-0153), and User Avatar PEP/PubSub (XEP-0084).
 * Caches avatars in memory and Room SQLite using room-scoped ("room@muc/nick") or real JID keys.
 */
class XmppAvatarManager(
    private val connectionManager: XmppConnectionManager,
    private val avatarDao: com.ndregil.inchat.data.local.dao.AvatarDao,
    private val scope: CoroutineScope
) {
    private val TAG = "XmppAvatarManager"

    // Optional resolver injected by XmppRepository to detect custom MUC room domains
    var mucDomainResolver: ((String) -> Boolean)? = null

    // In-memory cache: room-scoped/bare JID Avatar key -> Avatar ByteArray
    private val avatarCache = ConcurrentHashMap<String, ByteArray>()

    // Track last advertised SHA-1 hash per key (from XEP-0153 <photo> or XEP-0084 <info id>)
    private val photoHashCache = ConcurrentHashMap<String, String>()

    // Track SHA-1 hash of currently cached/stored bytes per key for integrity & freshness check
    private val storedHashCache = ConcurrentHashMap<String, String>()

    // Negative cache: track keys confirmed to have no avatar with a 10-minute TTL
    private val noAvatarTtlMs = 600_000L
    private val noAvatarCache = ConcurrentHashMap<String, Long>()
    private val noAvatarSet = object : java.util.AbstractSet<String>() {
        override val size: Int
            get() {
                pruneExpiredNoAvatar()
                return noAvatarCache.size
            }

        override fun iterator(): MutableIterator<String> {
            pruneExpiredNoAvatar()
            return noAvatarCache.keys().asIterator()
        }

        override fun contains(element: String): Boolean {
            val clean = element.lowercase()
            val ts = noAvatarCache[clean] ?: return false
            if (System.currentTimeMillis() - ts > noAvatarTtlMs) {
                noAvatarCache.remove(clean)
                return false
            }
            return true
        }

        override fun add(element: String): Boolean {
            noAvatarCache[element.lowercase()] = System.currentTimeMillis()
            return true
        }

        override fun remove(element: String): Boolean {
            return noAvatarCache.remove(element.lowercase()) != null
        }

        override fun clear() {
            noAvatarCache.clear()
        }
    }

    private fun pruneExpiredNoAvatar() {
        val now = System.currentTimeMillis()
        noAvatarCache.entries.removeIf { now - it.value > noAvatarTtlMs }
    }

    // In-flight fetches to avoid duplicate concurrent queries for the same key
    private val inFlightSet = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val pendingOwnRefreshJid = java.util.concurrent.atomic.AtomicReference<String?>(null)

    // Flow to notify subscribers when a new avatar is fetched or cleared
    private val _avatarUpdates = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val avatarUpdates: SharedFlow<String> = _avatarUpdates.asSharedFlow()

    // Bounded concurrency so occupant avatar bursts do not saturate weak connections
    private val fetchSemaphore = kotlinx.coroutines.sync.Semaphore(3)
    private var currentConnection: XMPPTCPConnection? = null
    private var lastListenerConnection: XMPPTCPConnection? = null
    private val pepVCardConversionCache = ConcurrentHashMap<Int, Boolean>()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val preloadJob = scope.launch(Dispatchers.IO) {
        try {
            // Clean up legacy nick-only avatar rows without '@'
            avatarDao.deleteAvatarsWithoutAt()

            val dbAvatars = avatarDao.getAllAvatars()
            var loadedCount = 0
            dbAvatars.forEach { entity ->
                if (entity.avatarBytes.isNotEmpty() && entity.jid.contains("@")) {
                    val key = resolveAvatarKey(entity.jid)
                    if (key.isNotEmpty()) {
                        avatarCache[key] = entity.avatarBytes
                        storedHashCache[key] = sha1Hash(entity.avatarBytes)
                        loadedCount++
                    }
                }
            }
            Log.i(TAG, "Memuat $loadedCount avatar dari SQLite ke cache memori.")
            if (loadedCount > 0) {
                _avatarUpdates.emit("preloaded")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memuat avatar dari database: ${e.message}")
        }
    }

    /**
     * Ensures the authenticated account's cached avatar hash is restored into [XmppConnectionManager]
     * before initial or reconnected presence stanzas are broadcast.
     */
    suspend fun prepareOwnAvatarBeforePresence(connection: XMPPTCPConnection) {
        currentConnection = connection
        runCatching { preloadJob.join() }
        val ownBareJid = connection.user?.asBareJid()?.toString()
            ?: connectionManager.currentCredentials.jid.trim().substringBefore("/")
        if (ownBareJid.isBlank() || !ownBareJid.contains("@")) return
        val ownKey = resolveAvatarKey(ownBareJid)
        if (ownKey.isEmpty()) return

        var cachedHash = storedHashCache[ownKey]
        if (cachedHash.isNullOrBlank()) {
            val dbAvatar = runCatching { avatarDao.getAvatarByJid(ownKey) }.getOrNull()
                ?: if (!ownBareJid.equals(ownKey, ignoreCase = false)) {
                    runCatching { avatarDao.getAvatarByJid(ownBareJid) }.getOrNull()
                } else null
            if (dbAvatar != null && dbAvatar.avatarBytes.isNotEmpty()) {
                avatarCache[ownKey] = dbAvatar.avatarBytes
                cachedHash = sha1Hash(dbAvatar.avatarBytes)
                storedHashCache[ownKey] = cachedHash
            }
        }
        if (!cachedHash.isNullOrBlank()) {
            connectionManager.setOwnAvatarPhotoHash(cachedHash)
        }
    }

    fun supportsPepVCardConversion(connection: XMPPTCPConnection? = currentConnection): Boolean {
        val conn = connection ?: return false
        if (!conn.isAuthenticated) return false
        val cacheKey = System.identityHashCode(conn)
        pepVCardConversionCache[cacheKey]?.let { return it }
        val supported = runCatching {
            val bareJid = conn.user?.asBareJid() ?: return false
            val info = org.jivesoftware.smackx.disco.ServiceDiscoveryManager.getInstanceFor(conn)
                .discoverInfo(bareJid)
            info.containsFeature(NS_PEP_VCARD_CONVERSION)
        }.getOrDefault(false)
        pepVCardConversionCache[cacheKey] = supported
        return supported
    }

    fun onConnectionReady(connection: XMPPTCPConnection) {
        currentConnection = connection
        pepVCardConversionCache.remove(System.identityHashCode(connection))
        noAvatarSet.clear()
        inFlightSet.clear()
        setupPepAndVCardUpdateListeners(connection)
        scope.launch(Dispatchers.IO) {
            supportsPepVCardConversion(connection)
            prepareOwnAvatarBeforePresence(connection)
            val ownBareJid = connection.user?.asBareJid()?.toString()
            if (!ownBareJid.isNullOrBlank()) {
                _avatarUpdates.emit("connection_ready")
                refreshOwnAvatar(ownBareJid)
            } else {
                _avatarUpdates.emit("connection_ready")
            }
        }
    }

    /**
     * Proactively fetches the authenticated user's own avatar from the server (PEP / VCard)
     * so profile cards and own presence photo hash stay up to date after login/reconnect.
     */
    fun refreshOwnAvatar(ownJid: String) {
        val bare = ownJid.trim().substringBefore("/")
        if (bare.isBlank() || !bare.contains("@")) return
        val key = resolveAvatarKey(bare)
        if (key.isEmpty()) return
        noAvatarSet.remove(key)
        scope.launch(Dispatchers.IO) {
            if (!inFlightSet.add(key)) {
                pendingOwnRefreshJid.set(bare)
                return@launch
            }
            var nextRefreshJid: String? = null
            try {
                val conn = currentConnection
                if (conn == null || !conn.isAuthenticated) return@launch
                fetchSemaphore.withPermit {
                    // Always bypass stale local photoHashCache so newer server PEP/vCard avatars are never rejected.
                    val outcome = fetchAvatarInternal(bare, expectedHash = null, ignoreCachedPhotoHash = true)
                    if (outcome.bytes != null && outcome.bytes.isNotEmpty()) {
                        val prevAdvertisedHash = connectionManager.getOwnAvatarPhotoHash()
                        storeAvatarBytes(bare, outcome.bytes)
                        val newHash = storedHashCache[key]
                        if (!newHash.isNullOrBlank()) {
                            connectionManager.setOwnAvatarPhotoHash(newHash)
                            if (!newHash.equals(prevAdvertisedHash, ignoreCase = true)) {
                                try {
                                    val activePresence = connectionManager.currentUserPresence().let {
                                        if (it == UserPresence.OFFLINE) UserPresence.ONLINE else it
                                    }
                                    connectionManager.updatePresence(activePresence, connectionManager.currentStatusMessage())
                                } catch (_: Exception) {}
                                connectionManager.onOwnAvatarHashUpdated?.invoke(newHash)
                            }
                        }
                    } else if (shouldClearOwnAvatarAfterRefresh(
                            hasCachedAvatar = avatarCache.containsKey(key),
                            outcomeConfirmedMissing = outcome.confirmedMissing,
                            isAuthenticated = currentConnection?.isAuthenticated == true
                        )
                    ) {
                        clearAvatarForJid(bare)
                    } else if (!outcome.confirmedMissing) {
                        Log.d(TAG, "Menjaga cache avatar sendiri untuk $bare karena hasil cek server tidak definitif/sementara.")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyegarkan avatar sendiri untuk $bare: ${e.message}")
            } finally {
                inFlightSet.remove(key)
                nextRefreshJid = pendingOwnRefreshJid.getAndSet(null)
            }
            if (!nextRefreshJid.isNullOrBlank()) {
                refreshOwnAvatar(nextRefreshJid)
            }
        }
    }

    private fun extractPayloadXml(payload: Any?): String {
        if (payload == null) return ""
        return try {
            when (payload) {
                is SimplePayload -> payload.toXML().toString()
                is Element -> payload.toXML(XmlEnvironment.EMPTY).toString()
                else -> payload.toString()
            }
        } catch (_: Throwable) {
            payload.toString()
        }
    }

    private fun setupPepAndVCardUpdateListeners(connection: XMPPTCPConnection) {
        if (lastListenerConnection === connection) return
        lastListenerConnection = connection
        val pepListener = StanzaListener { stanza ->
            val msg = stanza as Message
            val event = try {
                EventElement.from(msg)
            } catch (_: Exception) {
                null
            }

            if (event != null) {
                val from = msg.from?.asBareJid()?.toString() ?: return@StanzaListener
                event.extensions.filterIsInstance<ItemsExtension>().forEach { items ->
                    if (items.node == "urn:xmpp:avatar:metadata") {
                        handleMetadataEvent(from, items)
                    }
                }
            }
        }
        connection.addAsyncStanzaListener(pepListener, StanzaTypeFilter(Message::class.java))

        // Listen for XEP-0153 (<x xmlns='vcard-temp:x:update'><photo>HASH</photo></x> or <photo/>) in presence
        val presenceListener = StanzaListener { stanza ->
            val presence = stanza as Presence
            val vcardUpdate = presence.getExtension<org.jivesoftware.smack.packet.ExtensionElement>("x", "vcard-temp:x:update")
                ?: return@StanzaListener
            val xml = extractPayloadXml(vcardUpdate)
            val hasPhotoTag = Regex("<photo\\b", RegexOption.IGNORE_CASE).containsMatchIn(xml)
            if (!hasPhotoTag) return@StanzaListener

            val selfClosing = Regex("<photo\\b[^>]*/\\s*>", RegexOption.IGNORE_CASE).containsMatchIn(xml)
            val contentMatch = Regex("<photo\\b[^>]*>(.*?)</photo>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)).find(xml)
            val hash = when {
                contentMatch != null -> contentMatch.groupValues[1].trim()
                selfClosing -> ""
                else -> return@StanzaListener
            }

            val fromJid = presence.from?.toString() ?: return@StanzaListener
            val bareJid = presence.from?.asBareJid()?.toString() ?: fromJid.substringBefore("/")
            val mucRealBareJid = try {
                org.jivesoftware.smackx.muc.packet.MUCUser.from(presence)
                    ?.item?.jid?.asBareJid()?.toString()
            } catch (_: Exception) {
                null
            }?.takeIf { it.contains("@") && !it.equals(bareJid, ignoreCase = true) }

            if (hash.isEmpty()) {
                val ownBare = currentConnection?.user?.asBareJid()?.toString()
                    ?.takeIf { it.isNotBlank() }
                    ?: connectionManager.currentCredentials.jid.trim().substringBefore("/").takeIf { it.contains("@") }
                val isOwnAffected = ownBare != null && (
                    bareJid.equals(ownBare, ignoreCase = true) ||
                        (!mucRealBareJid.isNullOrBlank() && mucRealBareJid.equals(ownBare, ignoreCase = true))
                    )
                if (isOwnAffected && ownBare != null) {
                    // Another client resource or MUC reflection may omit photo hash; verify against server PEP/vCard
                    // without wiping cache or blacklisting our own MUC occupant JID.
                    refreshOwnAvatar(ownBare)
                } else {
                    // Empty <photo/> signals avatar removal per XEP-0153
                    clearAvatarForJid(fromJid)
                    if (!mucRealBareJid.isNullOrBlank()) {
                        clearAvatarForJid(mucRealBareJid)
                    }
                }
                return@StanzaListener
            }

            val normHash = hash.lowercase()
            val targetKey = resolveAvatarKey(fromJid)
            if (targetKey.isEmpty()) return@StanzaListener
            val aliasKey = mucRealBareJid?.let { resolveAvatarKey(it) }?.takeIf { it.isNotEmpty() && it != targetKey }

            val prevAdvertised = photoHashCache[targetKey]
            val currentStoredHash = storedHashCache[targetKey]
            photoHashCache[targetKey] = normHash
            noAvatarSet.remove(targetKey)
            if (aliasKey != null) {
                photoHashCache[aliasKey] = normHash
                noAvatarSet.remove(aliasKey)
            }

            val existingTargetBytes = avatarCache[targetKey]
            val targetUpToDate = prevAdvertised == normHash &&
                currentStoredHash == normHash &&
                existingTargetBytes != null

            if (targetUpToDate && existingTargetBytes != null) {
                if (aliasKey != null && (!avatarCache.containsKey(aliasKey) || storedHashCache[aliasKey] != normHash)) {
                    scope.launch(Dispatchers.IO) {
                        storeAvatarBytes(mucRealBareJid!!, existingTargetBytes, advertisedHash = normHash)
                    }
                }
            } else {
                fetchAvatarAsync(
                    jid = fromJid,
                    cacheKey = targetKey,
                    forceRefresh = true,
                    expectedHash = normHash,
                    aliasJid = mucRealBareJid
                )
            }
            if (isMucDomain(bareJid) && !avatarCache.containsKey(bareJid.lowercase())) {
                noAvatarSet.remove(bareJid.lowercase())
            }
        }
        connection.addAsyncStanzaListener(presenceListener, StanzaTypeFilter(Presence::class.java))
    }

    private fun handleMetadataEvent(fromJid: String, items: ItemsExtension) {
        val ownBare = currentOwnBareJid()
        val isOwnEvent = !ownBare.isNullOrBlank() &&
            fromJid.trim().substringBefore("/").equals(ownBare, ignoreCase = true)

        if (items.items.isEmpty()) {
            if (isOwnEvent && ownBare != null) {
                // Server PEP notification may be empty while a valid vCard avatar still exists; verify instead of wiping.
                refreshOwnAvatar(ownBare)
            } else {
                clearAvatarForJid(fromJid)
            }
            return
        }
        val item = items.items.lastOrNull() as? PayloadItem<*> ?: items.items.firstOrNull() as? PayloadItem<*>
        if (item == null) {
            if (isOwnEvent && ownBare != null) {
                refreshOwnAvatar(ownBare)
            } else {
                Log.d(TAG, "Melewati item metadata PEP yang tidak dapat di-parse untuk $fromJid")
            }
            return
        }
        val payload = extractPayloadXml(item.payload)
        val infos = parsePepAvatarInfos(payload, item.id)

        if (infos.isNotEmpty()) {
            val primaryInfo = infos.first()
            val hash = primaryInfo.rawId.takeIf { it.isNotBlank() }
            val url = primaryInfo.url
            val targetKey = resolveAvatarKey(fromJid)
            if (targetKey.isNotEmpty()) {
                noAvatarSet.remove(targetKey)
                if (!hash.isNullOrBlank()) {
                    photoHashCache[targetKey] = hash.lowercase()
                }
            }
            Log.d(TAG, "Menerima metadata avatar PEP untuk $fromJid (hash=$hash, url=$url)")
            scope.launch {
                for (info in infos) {
                    if (info.rawId.isNotBlank()) {
                        if (fetchPepAvatarData(fromJid, info.rawId, info.url)) {
                            return@launch
                        }
                    } else if (!info.url.isNullOrBlank()) {
                        downloadHttpAvatar(info.url)?.let { bytes ->
                            storeAvatarBytes(fromJid, bytes)
                            return@launch
                        }
                    }
                }
            }
        } else if (shouldClearAvatarOnEmptyMetadata(isOwnEvent = isOwnEvent)) {
            // Empty <metadata/> disables/removes PEP avatar per XEP-0084 for peers
            clearAvatarForJid(fromJid)
        } else if (isOwnEvent && ownBare != null) {
            // Own account may still have a vCard-temp avatar even when PEP metadata is empty
            refreshOwnAvatar(ownBare)
        }
    }

    private fun clearAvatarForJid(jid: String) {
        val key = resolveAvatarKey(jid)
        if (key.isEmpty()) return
        avatarCache.remove(key)
        photoHashCache.remove(key)
        storedHashCache.remove(key)
        noAvatarSet.add(key)

        val ownBare = currentConnection?.user?.asBareJid()?.toString()?.lowercase()
        if (ownBare != null && key == resolveAvatarKey(ownBare)) {
            connectionManager.setOwnAvatarPhotoHash(null)
        }

        scope.launch(Dispatchers.IO) {
            try {
                avatarDao.deleteAvatar(key)
                val rawLower = jid.trim().lowercase()
                if (rawLower.isNotEmpty() && rawLower != key) {
                    avatarDao.deleteAvatar(rawLower)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghapus avatar dari database untuk $key: ${e.message}")
            }
            _avatarUpdates.emit(key)
            if (!jid.equals(key, ignoreCase = true)) {
                _avatarUpdates.emit(jid)
            }
        }
    }

    private suspend fun storeAvatarBytes(jid: String, bytes: ByteArray, advertisedHash: String? = null) {
        if (bytes.isEmpty()) return
        val key = resolveAvatarKey(jid)
        if (key.isEmpty()) return

        val actualHash = sha1Hash(bytes)
        avatarCache[key] = bytes
        storedHashCache[key] = actualHash
        photoHashCache[key] = advertisedHash?.trim()?.lowercase()?.ifBlank { null } ?: actualHash
        noAvatarSet.remove(key)

        avatarDao.insertAvatar(com.ndregil.inchat.data.local.entity.AvatarEntity(key, bytes))

        val ownBare = currentConnection?.user?.asBareJid()?.toString()
        val isOwnKey = !ownBare.isNullOrBlank() && key == resolveAvatarKey(ownBare)
        if (isOwnKey) {
            connectionManager.setOwnAvatarPhotoHash(actualHash)
        }

        _avatarUpdates.emit(key)
        if (!jid.equals(key, ignoreCase = true)) {
            _avatarUpdates.emit(jid)
        }
        if (isOwnKey) {
            _avatarUpdates.emit("own_avatar_updated")
        }
    }

    private suspend fun fetchPepAvatarData(
        fromJid: String,
        hash: String,
        fallbackUrl: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val connection = currentConnection ?: return@withContext false
        val rawId = hash.trim()
        val normHash = rawId.lowercase()
        try {
            val ownBare = connection.user?.asBareJid()?.toString()
            val pubSubManager = if (ownBare != null && fromJid.trim().substringBefore("/").equals(ownBare, ignoreCase = true)) {
                PubSubManager.getInstanceFor(connection)
            } else {
                PubSubManager.getInstanceFor(connection, JidCreate.bareFrom(fromJid))
            }
            val node = pubSubManager.getLeafNode("urn:xmpp:avatar:data")
            val bytes = fetchPepDataBytesFromNode(node, rawId, normHash)
                ?: if (!fallbackUrl.isNullOrBlank()) downloadHttpAvatar(fallbackUrl) else null

            if (bytes != null && bytes.isNotEmpty()) {
                val actualHash = sha1Hash(bytes)
                if (actualHash.equals(normHash, ignoreCase = true)) {
                    storeAvatarBytes(fromJid, bytes, advertisedHash = normHash)
                    Log.i(TAG, "Berhasil mengambil avatar PEP terverifikasi SHA-1 untuk $fromJid (${bytes.size} bytes)")
                    return@withContext true
                } else {
                    Log.w(TAG, "Hash PEP avatar tidak cocok untuk $fromJid (diharapkan=$normHash, aktual=$actualHash); beralih ke fallback.")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengambil data avatar PEP untuk $fromJid: ${e.message}")
            if (!fallbackUrl.isNullOrBlank()) {
                downloadHttpAvatar(fallbackUrl)?.let { bytes ->
                    val actualHash = sha1Hash(bytes)
                    if (actualHash.equals(normHash, ignoreCase = true)) {
                        storeAvatarBytes(fromJid, bytes, advertisedHash = normHash)
                        return@withContext true
                    }
                }
            }
        }
        fetchAvatarAsync(fromJid, forceRefresh = true, expectedHash = normHash)
        false
    }

    private fun fetchPepDataBytesFromNode(
        dataNode: LeafNode,
        rawId: String,
        expectedNormalizedHash: String?
    ): ByteArray? {
        if (rawId.isNotBlank()) {
            val directItems = runCatching {
                dataNode.getItems<PayloadItem<SimplePayload>>(listOf(rawId))
            }.getOrNull().orEmpty()
            for (candidate in directItems) {
                val payload = extractPayloadXml((candidate as? PayloadItem<*>)?.payload)
                val decoded = decodeBase64DataXml(payload) ?: continue
                if (expectedNormalizedHash.isNullOrBlank() || sha1Hash(decoded).equals(expectedNormalizedHash, ignoreCase = true)) {
                    return decoded
                }
            }
        }

        // Fallback: some PubSub servers store data under case-sensitive IDs or a single "current" item
        val allItems = runCatching {
            dataNode.getItems<PayloadItem<SimplePayload>>()
        }.getOrNull().orEmpty()
        for (candidate in allItems.asReversed()) {
            val payloadItem = candidate as? PayloadItem<*> ?: continue
            val decoded = decodeBase64DataXml(extractPayloadXml(payloadItem.payload)) ?: continue
            val itemIdMatches = rawId.isNotBlank() && payloadItem.id?.equals(rawId, ignoreCase = true) == true
            val hashMatches = !expectedNormalizedHash.isNullOrBlank() &&
                sha1Hash(decoded).equals(expectedNormalizedHash, ignoreCase = true)
            if (hashMatches || (expectedNormalizedHash.isNullOrBlank() && (itemIdMatches || allItems.size == 1))) {
                return decoded
            }
        }
        return null
    }

    private fun decodeBase64DataXml(xml: String): ByteArray? {
        if (xml.isBlank()) return null
        val dataStart = xml.indexOf(">") + 1
        val dataEnd = xml.lastIndexOf("<")
        if (dataStart in 1 until dataEnd) {
            val base64Data = xml.substring(dataStart, dataEnd)
                .replace("\\s+".toRegex(), "")
            if (base64Data.isNotBlank()) {
                return try {
                    android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                        .takeIf { it.isNotEmpty() }
                } catch (_: Exception) {
                    null
                }
            }
        }
        return null
    }

    private fun downloadHttpAvatar(url: String): ByteArray? {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) &&
            !cleanUrl.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        return try {
            val req = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "InChat/1.0 (Android; XMPP)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                bytes.takeIf { it.isNotEmpty() && it.size <= 2 * 1024 * 1024 }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Unduhan HTTP avatar gagal untuk $cleanUrl: ${e.message}")
            null
        }
    }

    suspend fun publishAvatar(bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        val connection = currentConnection ?: return@withContext Result.failure(IllegalStateException("Not connected"))
        var pepPublished = false
        var vCardPublished = false
        var lastError: Exception? = null
        val hash = sha1Hash(bytes)

        // 1. Try publishing via XEP-0084 PEP
        try {
            val pubSubManager = PubSubManager.getInstanceFor(connection)

            val dataNode = try {
                pubSubManager.getLeafNode("urn:xmpp:avatar:data")
            } catch (_: Exception) {
                pubSubManager.createNode("urn:xmpp:avatar:data") as LeafNode
            }

            val base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            val dataPayload = SimplePayload("<data xmlns='urn:xmpp:avatar:data'>$base64Data</data>")
            dataNode.publish(PayloadItem(hash, dataPayload))

            val metadataNode = try {
                pubSubManager.getLeafNode("urn:xmpp:avatar:metadata")
            } catch (_: Exception) {
                pubSubManager.createNode("urn:xmpp:avatar:metadata") as LeafNode
            }

            val mimeType = detectImageMimeType(bytes)
            val metadataPayload = SimplePayload(
                "<metadata xmlns='urn:xmpp:avatar:metadata'>" +
                    "<info bytes='${bytes.size}' id='$hash' type='$mimeType' />" +
                    "</metadata>"
            )
            metadataNode.publish(PayloadItem(hash, metadataPayload))
            runCatching {
                Xep0223PubSubHelper.configureLeafNode(
                    dataNode,
                    accessModel = org.jivesoftware.smackx.pubsub.AccessModel.open,
                    persistItems = true
                )
                Xep0223PubSubHelper.configureLeafNode(
                    metadataNode,
                    accessModel = org.jivesoftware.smackx.pubsub.AccessModel.open,
                    persistItems = true
                )
            }
            pepPublished = true
            Log.i(TAG, "Berhasil mempublikasikan PEP avatar dengan hash: $hash")
        } catch (e: Exception) {
            lastError = e
            Log.w(TAG, "Publikasi PEP avatar gagal (mencoba fallback vCard): ${e.message}")
        }

        // XEP-0398: When server advertises urn:xmpp:pep-vcard-conversion:0 and PEP publish succeeded,
        // the server converts PEP avatar -> vCard automatically; skip redundant vCard write.
        val hasPepVCardConversion = supportsPepVCardConversion(connection)
        if (!pepPublished || !hasPepVCardConversion) {
            // 2. Save to VCard (XEP-0054 / XEP-0153) when XEP-0398 is unavailable or PEP failed
            try {
                val vCardManager = VCardManager.getInstanceFor(connection)
                val vCard = try {
                    vCardManager.loadVCard() ?: VCard()
                } catch (_: Exception) {
                    VCard()
                }
                val mimeType = detectImageMimeType(bytes)
                vCard.setAvatar(bytes, mimeType)
                vCardManager.saveVCard(vCard)
                vCardPublished = true
                Log.i(TAG, "Avatar berhasil disimpan ke vCard")
            } catch (e: Exception) {
                if (lastError == null) lastError = e
                Log.w(TAG, "Gagal menyimpan avatar ke vCard: ${e.message}")
            }
        } else {
            Log.i(TAG, "Server mendukung XEP-0398 (pep-vcard-conversion); sinkronisasi vCard ditangani otomatis oleh server.")
        }

        if (!(pepPublished || vCardPublished)) {
            Log.e(TAG, "Gagal mempublikasikan avatar via PEP maupun vCard: ${lastError?.message}", lastError)
            return@withContext Result.failure(lastError ?: IllegalStateException("Failed to publish avatar"))
        }

        // Persist chosen avatar locally only after at least one server publish succeeded
        val myJid = connection.user?.asBareJid()?.toString()
            ?: connectionManager.currentCredentials.jid
        if (myJid.isNotBlank()) {
            storeAvatarBytes(myJid, bytes, advertisedHash = hash)
            val bare = myJid.substringBefore("/")
            if (bare.isNotBlank() && bare != myJid) {
                storeAvatarBytes(bare, bytes, advertisedHash = hash)
            }
            _avatarUpdates.emit("own_avatar_updated")
        }

        return@withContext try {
            val userBare = connection.user?.asBareJid()?.toString()?.lowercase() ?: ""
            if (userBare.isNotBlank()) {
                photoHashCache[userBare] = hash
            }
            connectionManager.setOwnAvatarPhotoHash(hash)
            val activePresence = connectionManager.currentUserPresence().let {
                if (it == UserPresence.OFFLINE) UserPresence.ONLINE else it
            }
            connectionManager.updatePresence(activePresence, connectionManager.currentStatusMessage())
            connectionManager.onOwnAvatarHashUpdated?.invoke(hash)
            Log.i(TAG, "Presence terpadu terkirim dengan hash XEP-0153: $hash")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyiarkan presence photo hash: ${e.message}")
            Result.success(Unit)
        }
    }

    suspend fun removeOwnAvatar(skipVCardSave: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        val connection = currentConnection ?: return@withContext Result.failure(IllegalStateException("Not connected"))
        val myJid = connection.user?.asBareJid()?.toString()
            ?: connectionManager.currentCredentials.jid

        var pepCleared = false
        try {
            val pubSubManager = PubSubManager.getInstanceFor(connection)
            val metadataNode = pubSubManager.getLeafNode("urn:xmpp:avatar:metadata")
            val emptyMeta = SimplePayload("<metadata xmlns='urn:xmpp:avatar:metadata'/>")
            metadataNode.publish(PayloadItem("current", emptyMeta))
            pepCleared = true
            Log.i(TAG, "PEP avatar metadata dikosongkan")
        } catch (e: Exception) {
            Log.d(TAG, "Tidak bisa mengosongkan PEP avatar metadata (diabaikan): ${e.message}")
        }

        val shouldSkipVCardForXep0398 = pepCleared && supportsPepVCardConversion(connection)
        if (!skipVCardSave && !shouldSkipVCardForXep0398) {
            try {
                val vCardManager = VCardManager.getInstanceFor(connection)
                val vCard = vCardManager.loadVCard()
                if (vCard != null && vCard.avatar != null) {
                    vCard.removeAvatar()
                    vCardManager.saveVCard(vCard)
                    Log.i(TAG, "Foto avatar dihapus dari vCard")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghapus foto dari vCard: ${e.message}")
            }
        }

        if (myJid.isNotBlank()) {
            clearAvatarForJid(myJid)
            val bare = myJid.substringBefore("/")
            if (bare.isNotBlank() && bare != myJid) {
                clearAvatarForJid(bare)
            }
        }
        connectionManager.setOwnAvatarPhotoHash(null)
        connectionManager.broadcastPresenceWithPhotoHash("")
        connectionManager.onOwnAvatarHashUpdated?.invoke(null)
        _avatarUpdates.emit("own_avatar_updated")
        Result.success(Unit)
    }

    /**
     * Updates and publishes a custom room avatar for a MUC room using XEP-0054 / XEP-0084.
     */
    private fun detectImageMimeType(bytes: ByteArray): String {
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return "image/png"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte()
        ) {
            return "image/gif"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return "image/jpeg"
    }

    suspend fun updateRoomAvatar(roomJid: String, bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val bareKey = roomJid.substringBefore("/").trim().lowercase()
            if (!bareKey.contains("@")) {
                return@withContext Result.failure(IllegalArgumentException("JID room tidak valid"))
            }
            val connection = currentConnection
            if (connection == null || !connection.isConnected || !connection.isAuthenticated) {
                return@withContext Result.failure(IllegalStateException("Tidak terhubung ke server XMPP"))
            }

            val hash = sha1Hash(bytes)
            val mimeType = detectImageMimeType(bytes)
            var vCardPublished = false
            var pepPublished = false
            var lastError: Exception? = null

            try {
                val roomJidObj = JidCreate.from(bareKey)
                val vcardIq = VCard()
                vcardIq.to = roomJidObj
                vcardIq.type = org.jivesoftware.smack.packet.IQ.Type.set
                vcardIq.setAvatar(bytes, mimeType)
                connection.sendIqRequestAndWaitForResponse<org.jivesoftware.smack.packet.IQ>(vcardIq)
                vCardPublished = true
                Log.i(TAG, "Berhasil memperbarui avatar vCard room untuk $bareKey ($mimeType)")
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Pembaruan avatar vCard room untuk $bareKey gagal: ${e.message}")
            }

            try {
                val pubSubManager = PubSubManager.getInstanceFor(connection, JidCreate.bareFrom(bareKey))
                val base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

                val dataNode = try {
                    pubSubManager.getLeafNode("urn:xmpp:avatar:data")
                } catch (_: Exception) {
                    pubSubManager.createNode("urn:xmpp:avatar:data") as LeafNode
                }
                dataNode.publish(PayloadItem(hash, SimplePayload("<data xmlns='urn:xmpp:avatar:data'>$base64Data</data>")))

                val metadataNode = try {
                    pubSubManager.getLeafNode("urn:xmpp:avatar:metadata")
                } catch (_: Exception) {
                    pubSubManager.createNode("urn:xmpp:avatar:metadata") as LeafNode
                }
                val metadataPayload = SimplePayload(
                    "<metadata xmlns='urn:xmpp:avatar:metadata'>" +
                        "<info bytes='${bytes.size}' id='$hash' type='$mimeType' />" +
                        "</metadata>"
                )
                metadataNode.publish(PayloadItem(hash, metadataPayload))
                pepPublished = true
                Log.i(TAG, "Berhasil mempublikasikan avatar XEP-0084 room untuk $bareKey ($mimeType)")
            } catch (e: Exception) {
                if (lastError == null) lastError = e
                Log.w(TAG, "Catatan publikasi PubSub/XEP-0084 avatar room untuk $bareKey: ${e.message}")
            }

            if (!(vCardPublished || pepPublished)) {
                return@withContext Result.failure(
                    lastError ?: IllegalStateException("Gagal memperbarui avatar room di server")
                )
            }

            avatarCache[bareKey] = bytes
            storedHashCache[bareKey] = hash
            photoHashCache[bareKey] = hash
            noAvatarSet.remove(bareKey)
            avatarDao.insertAvatar(com.ndregil.inchat.data.local.entity.AvatarEntity(bareKey, bytes))
            _avatarUpdates.emit(bareKey)
            if (!roomJid.equals(bareKey, ignoreCase = true)) {
                _avatarUpdates.emit(roomJid)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memperbarui avatar room untuk $roomJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun sha1Hash(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-1")
        val digest = md.digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun resolveAvatarKey(jid: String): String {
        val clean = jid.trim()
        if (clean.isEmpty() || !clean.contains("@")) return ""
        if (!clean.contains("/")) {
            return clean.lowercase()
        }
        val bare = clean.substringBefore("/").lowercase()
        if (isMucDomain(bare)) {
            return clean.lowercase()
        }
        return bare
    }

    private fun currentOwnBareJid(): String? {
        return currentConnection?.user?.asBareJid()?.toString()?.lowercase()
            ?: connectionManager.currentCredentials.jid.trim().substringBefore("/").lowercase().takeIf { it.contains("@") }
    }

    private fun isMucDomain(bareJid: String): Boolean {
        val cleanBare = bareJid.trim().substringBefore("/").lowercase()
        val resolverResult = if (cleanBare.isNotBlank()) mucDomainResolver?.invoke(cleanBare) else null
        return isMucDomainName(cleanBare, currentOwnBareJid(), resolverResult)
    }

    /**
     * Returns cached avatar bytes in memory without triggering any network fetch.
     */
    fun getCachedAvatarOnly(jid: String): ByteArray? {
        if (jid.isBlank()) return null
        val key = resolveAvatarKey(jid)
        if (key.isEmpty()) return null
        avatarCache[key]?.let { return it }
        val bareKey = key.substringBefore("/")
        if (key.contains("/") && !isMucDomain(bareKey)) {
            return avatarCache[bareKey]
        }
        return null
    }

    /**
     * Retrieves an avatar from cache using room-scoped ("room@muc/nick") or bare JID keys,
     * or triggers an asynchronous fetch if not cached.
     * Never falls back to global nickname-only keys or room bare JID for MUC occupants.
     */
    fun getAvatar(jid: String): ByteArray? {
        if (jid.isBlank()) return null
        val key = resolveAvatarKey(jid)
        if (key.isEmpty()) return null

        avatarCache[key]?.let { return it }

        // Only non-MUC full JIDs may fall back to their bare JID (room@muc/nick MUST NEVER inherit room@muc avatar)
        if (key.contains("/")) {
            val bareKey = key.substringBefore("/")
            if (!isMucDomain(bareKey)) {
                avatarCache[bareKey]?.let { bareCached ->
                    return bareCached
                }
            }
        }

        if (!noAvatarSet.contains(key)) {
            fetchAvatarAsync(jid, key)
        }
        return null
    }

    /**
     * Triggers an asynchronous fetch of the VCard / PEP avatar for the given JID.
     */
    fun fetchAvatarAsync(
        jid: String,
        cacheKey: String = resolveAvatarKey(jid),
        forceRefresh: Boolean = false,
        expectedHash: String? = null,
        aliasJid: String? = null
    ) {
        if (cacheKey.isEmpty() || !cacheKey.contains("@")) return
        val normalizedExpected = expectedHash?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        if (!forceRefresh && (avatarCache.containsKey(cacheKey) || noAvatarSet.contains(cacheKey))) return
        if (!inFlightSet.add(cacheKey)) return

        scope.launch {
            try {
                // 1. Check SQLite cache first (only for matching key & matching expected hash if known)
                val dbAvatar = avatarDao.getAvatarByJid(cacheKey)
                val targetExpectedHash = normalizedExpected ?: photoHashCache[cacheKey]
                if (dbAvatar != null && dbAvatar.avatarBytes.isNotEmpty()) {
                    val dbHash = sha1Hash(dbAvatar.avatarBytes)
                    val hashMatches = targetExpectedHash == null || dbHash.equals(targetExpectedHash, ignoreCase = true)
                    if (!forceRefresh || hashMatches) {
                        avatarCache[cacheKey] = dbAvatar.avatarBytes
                        storedHashCache[cacheKey] = dbHash
                        _avatarUpdates.emit(cacheKey)
                        if (!jid.equals(cacheKey, ignoreCase = true)) {
                            _avatarUpdates.emit(jid)
                        }
                        if (!aliasJid.isNullOrBlank()) {
                            storeAvatarBytes(aliasJid, dbAvatar.avatarBytes, advertisedHash = targetExpectedHash)
                        }
                        if (hashMatches) {
                            return@launch
                        }
                    }
                }

                // Do not poison noAvatarSet if not connected/authenticated yet
                val conn = currentConnection
                if (conn == null || !conn.isAuthenticated) {
                    return@launch
                }

                // 2. Fetch from network with bounded throttling & timeouts
                fetchSemaphore.withPermit {
                    var outcome = fetchAvatarInternal(jid, targetExpectedHash)
                    if ((outcome.bytes == null || outcome.bytes!!.isEmpty()) && !aliasJid.isNullOrBlank()) {
                        val aliasOutcome = fetchAvatarInternal(aliasJid, targetExpectedHash)
                        if (aliasOutcome.bytes != null && aliasOutcome.bytes.isNotEmpty()) {
                            outcome = aliasOutcome
                        }
                    }
                    if (outcome.bytes != null && outcome.bytes!!.isNotEmpty()) {
                        storeAvatarBytes(jid, outcome.bytes!!, advertisedHash = targetExpectedHash)
                        if (!aliasJid.isNullOrBlank()) {
                            storeAvatarBytes(aliasJid, outcome.bytes!!, advertisedHash = targetExpectedHash)
                        }
                    } else if (outcome.confirmedMissing && currentConnection?.isAuthenticated == true) {
                        noAvatarSet.add(cacheKey)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengambil avatar untuk $jid: ${e.message}")
            } finally {
                inFlightSet.remove(cacheKey)
            }
        }
    }

    private data class AvatarFetchOutcome(
        val bytes: ByteArray? = null,
        val confirmedMissing: Boolean = false
    )

    private data class VCardAvatarExtract(
        val bytes: ByteArray? = null,
        val transientError: Boolean = false
    )

    private data class PepFetchResult(
        val bytes: ByteArray? = null,
        val transientError: Boolean = false
    )

    private suspend fun extractAvatarFromVCard(vCard: VCard?): VCardAvatarExtract {
        if (vCard == null) return VCardAvatarExtract(transientError = true)

        val direct = vCard.avatar
        if (direct != null && direct.isNotEmpty()) return VCardAvatarExtract(bytes = direct)

        val xml = try {
            vCard.toXML(XmlEnvironment.EMPTY).toString()
        } catch (_: Throwable) {
            ""
        }

        if (xml.isNotBlank()) {
            val binval = Regex("<BINVAL[^>]*>(.*?)</BINVAL>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(xml)?.groupValues?.get(1)
                ?.replace("\\s+".toRegex(), "")
            if (!binval.isNullOrBlank()) {
                val decoded = try {
                    android.util.Base64.decode(binval, android.util.Base64.DEFAULT)
                } catch (_: Exception) {
                    null
                }
                if (decoded != null && decoded.isNotEmpty()) return VCardAvatarExtract(bytes = decoded)
                return VCardAvatarExtract(transientError = true)
            }

            val extval = vCard.getField("EXTVAL")?.trim()?.takeIf { it.isNotBlank() }
                ?: Regex("<EXTVAL[^>]*>(.*?)</EXTVAL>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                    .find(xml)?.groupValues?.get(1)?.trim()
            if (!extval.isNullOrBlank()) {
                val downloaded = withTimeoutOrNull(4_500L) {
                    withContext(Dispatchers.IO) {
                        downloadHttpAvatar(extval)
                    }
                }
                if (downloaded != null) return VCardAvatarExtract(bytes = downloaded)
                return VCardAvatarExtract(transientError = true)
            }
        }

        return VCardAvatarExtract()
    }

    private suspend fun fetchAvatarInternal(
        targetJid: String,
        expectedHash: String? = null,
        ignoreCachedPhotoHash: Boolean = false
    ): AvatarFetchOutcome = withContext(Dispatchers.IO) {
        val connection = currentConnection ?: return@withContext AvatarFetchOutcome()
        if (!connection.isAuthenticated) return@withContext AvatarFetchOutcome()
        if (!targetJid.contains("@")) return@withContext AvatarFetchOutcome()

        val resolvedKey = resolveAvatarKey(targetJid)
        val advertisedHash = expectedHash?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: if (!ignoreCachedPhotoHash) photoHashCache[resolvedKey] else null

        var sawTimeoutOrTransientError = false
        try {
            val fullJid = JidCreate.from(targetJid.trim())
            val bareJid = fullJid.asBareJid()
            val bareJidStr = bareJid.toString()
            val isMuc = isMucDomain(bareJidStr)
            val hasResource = fullJid.hasResource()
            val myBareJidStr = connection.user?.asBareJid()?.toString()
            val isOwnJid = !isMuc && myBareJidStr != null && bareJidStr.equals(myBareJidStr, ignoreCase = true)

            val perStageTimeoutMs = if (isOwnJid) 8_000L else 4_500L

            // 1. MUC room bare JID or MUC occupant JID -> query XEP-0054 vCard-temp directly
            if (isMuc) {
                try {
                    val resultVCard = withTimeoutOrNull(perStageTimeoutMs) {
                        val bareEntity = bareJid.asEntityBareJidIfPossible()
                        if (!hasResource && bareEntity != null) {
                            try {
                                VCardManager.getInstanceFor(connection).loadVCard(bareEntity)
                            } catch (_: Exception) {
                                val vcardIq = VCard().apply {
                                    to = fullJid
                                    type = org.jivesoftware.smack.packet.IQ.Type.get
                                }
                                connection.sendIqRequestAndWaitForResponse<VCard>(vcardIq)
                            }
                        } else {
                            val vcardIq = VCard().apply {
                                to = fullJid
                                type = org.jivesoftware.smack.packet.IQ.Type.get
                            }
                            connection.sendIqRequestAndWaitForResponse<VCard>(vcardIq)
                        }
                    }

                    if (resultVCard == null) {
                        sawTimeoutOrTransientError = true
                    } else {
                        val extracted = extractAvatarFromVCard(resultVCard)
                        if (extracted.transientError) sawTimeoutOrTransientError = true
                        val bytes = extracted.bytes
                        if (bytes != null && bytes.isNotEmpty()) {
                            val actualHash = sha1Hash(bytes)
                            if (advertisedHash == null || actualHash.equals(advertisedHash, ignoreCase = true)) {
                                Log.i(TAG, "Mengambil avatar vCard XEP-0054 untuk MUC $targetJid (${bytes.size} bytes)")
                                return@withContext AvatarFetchOutcome(bytes = bytes)
                            } else {
                                sawTimeoutOrTransientError = true
                                Log.w(TAG, "Hash avatar vCard MUC tidak cocok untuk $targetJid (diharapkan=$advertisedHash, aktual=$actualHash)")
                            }
                        }
                    }
                } catch (e: SmackException) {
                    sawTimeoutOrTransientError = true
                    Log.d(TAG, "Kesalahan sementara vCard MUC untuk $targetJid: ${e.message}")
                } catch (e: TimeoutCancellationException) {
                    sawTimeoutOrTransientError = true
                } catch (e: Exception) {
                    if (!isDefinitiveNotFoundError(e)) sawTimeoutOrTransientError = true
                    Log.d(TAG, "Catatan ambil vCard MUC untuk $targetJid: ${e.message}")
                }

                // MUC occupants only use occupant vCard (not the room's PEP node)
                if (hasResource) {
                    return@withContext AvatarFetchOutcome(
                        confirmedMissing = computeConfirmedMissing(sawTimeoutOrTransientError, advertisedHash)
                    )
                }
            }

            // 2. Try XEP-0084 PEP / PubSub, verifying advertised SHA-1 hash so stale PEP never overrides newer vCard
            try {
                val pepResult = withTimeoutOrNull(perStageTimeoutMs) {
                    val pubSubManager = if (isOwnJid) {
                        PubSubManager.getInstanceFor(connection)
                    } else {
                        PubSubManager.getInstanceFor(connection, JidCreate.bareFrom(bareJidStr))
                    }
                    val metaNode = pubSubManager.getLeafNode("urn:xmpp:avatar:metadata")
                    val rawMetaItems = metaNode.getItems<PayloadItem<SimplePayload>>()
                    val parsedMetaItems = rawMetaItems.mapNotNull { item ->
                        val payloadItem = item as? PayloadItem<*> ?: return@mapNotNull null
                        val infos = parsePepAvatarInfos(extractPayloadXml(payloadItem.payload), payloadItem.id)
                        if (infos.isEmpty()) null else PepMetaEntry(payloadItem.id, infos)
                    }
                    if (rawMetaItems.isNotEmpty() && parsedMetaItems.isEmpty()) {
                        return@withTimeoutOrNull PepFetchResult(transientError = true)
                    }
                    val candidateEntries = selectOrderedPepItemCandidates(parsedMetaItems, advertisedHash)

                    var resolvedBytes: ByteArray? = null
                    var dataNode: LeafNode? = null
                    for (entry in candidateEntries) {
                        for (info in entry.infos) {
                            val pepHashLower = info.normalizedHash.takeIf { it.isNotBlank() }
                            if (advertisedHash != null && pepHashLower != null && pepHashLower != advertisedHash) {
                                continue
                            }
                            val candidateBytes = if (info.rawId.isNotBlank()) {
                                val resolvedNode = dataNode ?: runCatching { pubSubManager.getLeafNode("urn:xmpp:avatar:data") }.getOrNull().also {
                                    dataNode = it
                                }
                                val pepData = if (resolvedNode != null) {
                                    fetchPepDataBytesFromNode(resolvedNode, info.rawId, advertisedHash ?: pepHashLower)
                                } else null
                                pepData ?: if (!info.url.isNullOrBlank()) downloadHttpAvatar(info.url) else null
                            } else if (!info.url.isNullOrBlank()) {
                                downloadHttpAvatar(info.url)
                            } else {
                                null
                            }

                            if (candidateBytes != null && candidateBytes.isNotEmpty()) {
                                val actualHash = sha1Hash(candidateBytes)
                                val expectedPepHash = advertisedHash ?: pepHashLower
                                if (expectedPepHash == null || actualHash.equals(expectedPepHash, ignoreCase = true)) {
                                    resolvedBytes = candidateBytes
                                    break
                                } else {
                                    Log.w(TAG, "Hash byte PEP avatar tidak cocok untuk $targetJid (diharapkan=$expectedPepHash, aktual=$actualHash)")
                                }
                            }
                        }
                        if (resolvedBytes != null) break
                    }
                    PepFetchResult(
                        bytes = resolvedBytes,
                        transientError = resolvedBytes == null && candidateEntries.isNotEmpty()
                    )
                }

                when {
                    pepResult == null -> sawTimeoutOrTransientError = true
                    pepResult.bytes != null && pepResult.bytes.isNotEmpty() -> {
                        Log.i(TAG, "Berhasil mengambil avatar PEP XEP-0084 untuk $targetJid (${pepResult.bytes.size} bytes)")
                        return@withContext AvatarFetchOutcome(bytes = pepResult.bytes)
                    }
                    pepResult.transientError -> sawTimeoutOrTransientError = true
                }
            } catch (e: SmackException) {
                sawTimeoutOrTransientError = true
            } catch (e: TimeoutCancellationException) {
                sawTimeoutOrTransientError = true
            } catch (e: Exception) {
                if (!isDefinitiveNotFoundError(e)) sawTimeoutOrTransientError = true
                Log.d(TAG, "Pengambilan avatar PEP dilewati untuk $targetJid: ${e.message}")
            }

            // 3. Standard user vCard-temp fallback
            if (!isMuc) {
                val vCardManager = VCardManager.getInstanceFor(connection)
                if (isOwnJid) {
                    try {
                        val ownVCard = withTimeoutOrNull(perStageTimeoutMs) {
                            vCardManager.loadVCard()
                        }
                        if (ownVCard == null) {
                            sawTimeoutOrTransientError = true
                        } else {
                            val extracted = extractAvatarFromVCard(ownVCard)
                            if (extracted.transientError) sawTimeoutOrTransientError = true
                            val bytes = extracted.bytes
                            if (bytes != null && bytes.isNotEmpty()) {
                                val actualHash = sha1Hash(bytes)
                                if (advertisedHash == null || actualHash.equals(advertisedHash, ignoreCase = true)) {
                                    Log.i(TAG, "Mengambil avatar vCard XEP-0054 milik sendiri (${bytes.size} bytes)")
                                    return@withContext AvatarFetchOutcome(bytes = bytes)
                                } else {
                                    sawTimeoutOrTransientError = true
                                    Log.w(TAG, "Hash vCard sendiri tidak cocok (diharapkan=$advertisedHash, aktual=$actualHash)")
                                }
                            }
                        }
                    } catch (e: SmackException) {
                        sawTimeoutOrTransientError = true
                    } catch (e: TimeoutCancellationException) {
                        sawTimeoutOrTransientError = true
                    } catch (e: Exception) {
                        if (!isDefinitiveNotFoundError(e)) sawTimeoutOrTransientError = true
                        Log.d(TAG, "Catatan fallback loadVCard() sendiri untuk $targetJid: ${e.message}")
                    }
                }

                try {
                    val bareJidObj = bareJid.asEntityBareJidIfPossible()
                    if (bareJidObj != null) {
                        val vCard = withTimeoutOrNull(perStageTimeoutMs) {
                            vCardManager.loadVCard(bareJidObj)
                        }
                        if (vCard == null) {
                            sawTimeoutOrTransientError = true
                        } else {
                            val extracted = extractAvatarFromVCard(vCard)
                            if (extracted.transientError) sawTimeoutOrTransientError = true
                            val bytes = extracted.bytes
                            if (bytes != null && bytes.isNotEmpty()) {
                                val actualHash = sha1Hash(bytes)
                                if (advertisedHash == null || actualHash.equals(advertisedHash, ignoreCase = true)) {
                                    Log.i(TAG, "Mengambil avatar vCard XEP-0054 untuk $targetJid (${bytes.size} bytes)")
                                    return@withContext AvatarFetchOutcome(bytes = bytes)
                                } else {
                                    sawTimeoutOrTransientError = true
                                    Log.w(TAG, "Hash avatar vCard tidak cocok untuk $targetJid (diharapkan=$advertisedHash, aktual=$actualHash)")
                                }
                            }
                        }
                    }
                } catch (e: SmackException) {
                    sawTimeoutOrTransientError = true
                } catch (e: TimeoutCancellationException) {
                    sawTimeoutOrTransientError = true
                } catch (e: Exception) {
                    if (!isDefinitiveNotFoundError(e)) sawTimeoutOrTransientError = true
                    Log.d(TAG, "Gagal mengambil avatar vCard untuk $targetJid: ${e.message}")
                }
            }

            AvatarFetchOutcome(
                confirmedMissing = computeConfirmedMissing(sawTimeoutOrTransientError, advertisedHash)
            )
        } catch (e: Exception) {
            Log.d(TAG, "Avatar tidak ditemukan untuk $targetJid: ${e.message}")
            AvatarFetchOutcome(confirmedMissing = false)
        }
    }

    /**
     * Clears the in-memory avatar cache and optionally clears persisted SQLite avatars.
     */
    fun clearCache(clearDatabase: Boolean = false) {
        val keysToDelete = if (clearDatabase) avatarCache.keys.toList() else emptyList()
        avatarCache.clear()
        photoHashCache.clear()
        storedHashCache.clear()
        noAvatarSet.clear()
        inFlightSet.clear()
        connectionManager.setOwnAvatarPhotoHash(null)
        scope.launch {
            if (clearDatabase) {
                keysToDelete.forEach { key ->
                    avatarDao.deleteAvatar(key)
                }
            }
            _avatarUpdates.emit("cleared")
        }
    }

    data class PepAvatarInfo(
        val rawId: String,
        val normalizedHash: String,
        val url: String?
    )

    data class PepMetaEntry(
        val itemId: String?,
        val infos: List<PepAvatarInfo>
    )

    companion object {
        const val NS_PEP_VCARD_CONVERSION = "urn:xmpp:pep-vcard-conversion:0"
        private val INFO_TAG_REGEX = "<info\\b([^>]*)/?>".toRegex(RegexOption.IGNORE_CASE)
        private val ID_ATTR_REGEX = "\\bid\\s*=\\s*['\"]([^'\"]+)['\"]".toRegex(RegexOption.IGNORE_CASE)
        private val URL_ATTR_REGEX = "\\burl\\s*=\\s*['\"]([^'\"]+)['\"]".toRegex(RegexOption.IGNORE_CASE)

        fun parsePepAvatarInfos(payloadXml: String, itemId: String?): List<PepAvatarInfo> {
            val trimmedItemId = itemId?.trim().orEmpty()
            val results = mutableListOf<PepAvatarInfo>()
            INFO_TAG_REGEX.findAll(payloadXml).forEach { match ->
                val attrs = match.groupValues[1]
                val rawId = ID_ATTR_REGEX.find(attrs)?.groupValues?.get(1)?.trim()
                    ?: trimmedItemId
                val url = URL_ATTR_REGEX.find(attrs)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                if (rawId.isNotBlank() || url != null) {
                    results.add(
                        PepAvatarInfo(
                            rawId = rawId,
                            normalizedHash = rawId.lowercase(),
                            url = url
                        )
                    )
                }
            }
            if (results.isEmpty() && payloadXml.isNotBlank()) {
                val fallbackId = ID_ATTR_REGEX.find(payloadXml)?.groupValues?.get(1)?.trim() ?: trimmedItemId
                val fallbackUrl = URL_ATTR_REGEX.find(payloadXml)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
                if (fallbackId.isNotBlank() || fallbackUrl != null) {
                    results.add(
                        PepAvatarInfo(
                            rawId = fallbackId,
                            normalizedHash = fallbackId.lowercase(),
                            url = fallbackUrl
                        )
                    )
                }
            }
            return results.distinctBy { "${it.rawId}|${it.url.orEmpty()}" }
        }

        fun selectOrderedPepItemCandidates(
            entries: List<PepMetaEntry>,
            advertisedHash: String?
        ): List<PepMetaEntry> {
            if (entries.isEmpty()) return emptyList()
            val cleanHash = advertisedHash?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            if (cleanHash != null) {
                val matching = entries.filter { entry ->
                    entry.infos.any { it.normalizedHash == cleanHash } ||
                        entry.itemId?.trim()?.lowercase() == cleanHash
                }
                if (matching.isNotEmpty()) return matching
            }
            if (entries.size == 1) return entries
            val ordered = mutableListOf<PepMetaEntry>()
            val last = entries.last()
            val first = entries.first()
            ordered.add(last)
            if (first !== last) {
                ordered.add(first)
            }
            for (i in entries.size - 2 downTo 1) {
                ordered.add(entries[i])
            }
            return ordered
        }

        fun isMucDomainName(
            bareJid: String,
            ownBareJid: String? = null,
            resolverResult: Boolean? = null
        ): Boolean {
            val cleanBare = bareJid.trim().substringBefore("/").lowercase()
            if (cleanBare.isBlank() || !cleanBare.contains("@")) return false
            val cleanOwn = ownBareJid?.trim()?.substringBefore("/")?.lowercase()
            if (!cleanOwn.isNullOrBlank() && cleanBare == cleanOwn) {
                return false
            }
            if (resolverResult == true) {
                return true
            }
            val domain = cleanBare.substringAfter("@", "")
            return domain.startsWith("conference.") ||
                domain.startsWith("conf.") ||
                domain.startsWith("muc.") ||
                domain.startsWith("chat.") ||
                domain.startsWith("rooms.") ||
                domain.startsWith("room.") ||
                domain.startsWith("group.") ||
                domain.startsWith("groups.") ||
                domain.startsWith("salons.") ||
                domain.startsWith("channel.") ||
                domain.startsWith("channels.") ||
                domain.startsWith("discuss.") ||
                domain.contains(".conference.") ||
                domain.contains(".conf.") ||
                domain.contains(".muc.") ||
                domain.contains(".chat.") ||
                domain.contains(".rooms.")
        }

        fun isDefinitiveNotFoundError(error: Throwable): Boolean {
            if (error !is org.jivesoftware.smack.XMPPException.XMPPErrorException) return false
            val condition = error.stanzaError?.condition ?: return false
            return condition == org.jivesoftware.smack.packet.StanzaError.Condition.item_not_found ||
                condition == org.jivesoftware.smack.packet.StanzaError.Condition.feature_not_implemented
        }

        fun shouldClearAvatarOnEmptyMetadata(isOwnEvent: Boolean): Boolean = !isOwnEvent

        fun shouldClearOwnAvatarAfterRefresh(
            hasCachedAvatar: Boolean,
            outcomeConfirmedMissing: Boolean,
            isAuthenticated: Boolean
        ): Boolean = isAuthenticated && outcomeConfirmedMissing && !hasCachedAvatar

        fun computeConfirmedMissing(
            sawTimeoutOrTransientError: Boolean,
            advertisedHash: String?
        ): Boolean = !sawTimeoutOrTransientError && advertisedHash.isNullOrBlank()
    }
}

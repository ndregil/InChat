package com.ndregil.inchat.data.network

import android.content.Context
import android.util.Log
import com.ndregil.inchat.xmppdata.R
import com.ndregil.inchat.data.local.dao.ClientCapabilityDao
import com.ndregil.inchat.data.local.entity.ClientCapabilityEntity
import com.ndregil.inchat.data.model.ClientCaps
import com.ndregil.inchat.data.model.ClientCapsSource
import com.ndregil.inchat.data.model.ClientDefinition
import com.ndregil.inchat.data.model.ClientPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.packet.Presence
import org.jivesoftware.smack.packet.StandardExtensionElement
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smackx.caps.EntityCapsManager
import org.jivesoftware.smackx.caps.packet.CapsExtension
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager
import org.jivesoftware.smackx.disco.packet.DiscoverInfo
import org.jxmpp.jid.impl.JidCreate
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

/**
 * Single-source-of-truth manager for XMPP client capability identification (XEP-0115 / XEP-0030 / XEP-0092),
 * loading definitions from clients.txt with a static fallback and persisting resolved capabilities to Room.
 */
object ClientRegistryManager {
    private const val TAG = "ClientRegistryManager"
    private const val PLACEHOLDER_VER = "kFwX23eY765qL90mN12aBcDeFgH="
    private const val VERSION_TTL_MS = 24L * 60L * 60L * 1000L

    init {
        com.ndregil.inchat.core.ClientRegistryBridge.provider = object : com.ndregil.inchat.core.ClientRegistryProvider {
            override fun getRegistry(): List<ClientDefinition> = this@ClientRegistryManager.getRegistry()
            override fun resolve(
                name: String,
                jid: String,
                node: String,
                identityName: String,
                versionName: String
            ): ClientDefinition? = this@ClientRegistryManager.resolve(name, jid, node, identityName, versionName)
            override fun getCachedCaps(
                jid: String,
                ver: String?,
                node: String?,
                hash: String?
            ): ClientCaps? = this@ClientRegistryManager.getCachedCaps(jid, ver, node, hash)
            override fun resolveExactIconRes(clientName: String): Int? = this@ClientRegistryManager.resolveExactIconRes(clientName)
            override fun inferPlatformFromIdentity(
                category: String,
                type: String,
                softwareName: String
            ): ClientPlatform = this@ClientRegistryManager.inferPlatformFromIdentity(category, type, softwareName)
        }
    }

    private data class CachedCapsEntry(
        val caps: ClientCaps,
        val updatedTimestamp: Long
    )

    // Full JID (or bare 1-on-1 JID) -> CachedCapsEntry
    private val globalCapsCache = ConcurrentHashMap<String, CachedCapsEntry>()

    // node#ver#hash -> ClientCaps (XEP-0115 verified caps key)
    private val verCapsCache = ConcurrentHashMap<String, ClientCaps>()

    // One-time disco#info query tracking keyed by node#ver
    private val queriedVersions = ConcurrentHashMap.newKeySet<String>()

    private val discoFallbackSemaphore = Semaphore(3)

    private val STANDALONE_BOT_REGEX = Regex("(?i)(?:^|[^a-z0-9])bot(?:$|[^a-z0-9])")

    private val _capsRevision = MutableStateFlow(0)
    val capsRevision: StateFlow<Int> = _capsRevision.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var isInitialized: Boolean = false

    @Volatile
    private var capabilityDao: ClientCapabilityDao? = null

    @Volatile
    private var persistenceScope: CoroutineScope? = null

    private val EXACT_ICON_MAP: Map<String, Int> = mapOf(
        "inchat" to R.drawable.ic_client_inchat,
        "inchat-android" to R.drawable.ic_client_inchat,
        "slixmpp" to R.drawable.ic_client_slixmpp,
        "jtalk" to R.drawable.ic_client_jtalk,
        "bombusmod-qd" to R.drawable.ic_client_bombus_qd,
        "bombus-qd" to R.drawable.ic_client_bombus_qd,
        "bombusmod" to R.drawable.ic_client_bombusmod,
        "bombus" to R.drawable.ic_client_bombus,
        "miranda ng" to R.drawable.ic_client_miranda_ng,
        "miranda-ng" to R.drawable.ic_client_miranda_ng,
        "miranda" to R.drawable.ic_client_miranda,
        "another im" to R.drawable.ic_client_anotherim,
        "anotherim" to R.drawable.ic_client_anotherim,
        "conversations-classic" to R.drawable.ic_client_anotherim,
        "conversations" to R.drawable.ic_client_conversations,
        "psi+" to R.drawable.ic_client_psi_plus,
        "psi-plus" to R.drawable.ic_client_psi_plus,
        "psi plus" to R.drawable.ic_client_psi_plus,
        "psi" to R.drawable.ic_client_psi,
        "gajim" to R.drawable.ic_client_gajim,
        "pidgin" to R.drawable.ic_client_pidgin,
        "gaim" to R.drawable.ic_client_pidgin,
        "qip" to R.drawable.ic_client_qip,
        "tkabber" to R.drawable.ic_client_tkabber,
        "kopete" to R.drawable.ic_client_kopete,
        "mcabber" to R.drawable.ic_client_mcabber,
        "yaxim" to R.drawable.ic_client_yaxim,
        "monal" to R.drawable.ic_client_monal,
        "monal im" to R.drawable.ic_client_monal,
        "monocles" to R.drawable.ic_client_monocles,
        "blabber" to R.drawable.ic_client_blabber,
        "cheogram" to R.drawable.ic_client_cheogram,
        "movim" to R.drawable.ic_client_movim,
        "poezio" to R.drawable.ic_client_poezio,
        "c0nnect" to R.drawable.ic_client_c0nnect,
        "c0nnectpro" to R.drawable.ic_client_c0nnect,
        "smartng" to R.drawable.ic_client_smartng,
        "smart-ng" to R.drawable.ic_client_smartng,
        "archon" to R.drawable.ic_client_archon,
        "jimm" to R.drawable.ic_client_jimm,
        "jimm aspro" to R.drawable.ic_client_jimm,
        "pyicq" to R.drawable.ic_client_pyicq,
        "pyicq-t" to R.drawable.ic_client_pyicq,
        "pyicqt" to R.drawable.ic_client_pyicq,
        "ya.online" to R.drawable.ic_client_ya_online,
        "ya online" to R.drawable.ic_client_ya_online,
        "twitter bot" to R.drawable.ic_client_twitter,
        "twitter" to R.drawable.ic_client_twitter,
        "isida bot" to R.drawable.ic_client_isida_bot,
        "isida-bot" to R.drawable.ic_client_isida_bot,
        "rss bot" to R.drawable.ic_client_rss_bot,
        "jabrss" to R.drawable.ic_client_rss_bot,
        "google" to R.drawable.ic_client_google,
        "google talk" to R.drawable.ic_client_google,
        "dino" to R.drawable.ic_client_dino,
        "profanity" to R.drawable.ic_client_profanity,
        "beagleim" to R.drawable.ic_client_beagleim,
        "beagle" to R.drawable.ic_client_beagleim,
        "jabber bot" to R.drawable.ic_client_jabber_bot
    )

    fun init(context: Context) {
        appContext = context.applicationContext
        if (isInitialized) return

        try {
            val inputStream = context.assets.open("clients.txt")
            val reader = BufferedReader(InputStreamReader(inputStream))
            val loadedClients = mutableListOf<ClientDefinition>()

            reader.forEachLine { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachLine

                val parts = trimmed.split("\t")
                if (parts.size >= 2) {
                    val patternsStr = parts[0]
                    val clientName = parts[1].trim()
                    val patterns = patternsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                    if (patterns.isNotEmpty() && clientName.isNotEmpty()) {
                        val staticMatch = staticRegistry.firstOrNull {
                            it.clientName.equals(clientName, ignoreCase = true)
                        }
                        val iconRes = staticMatch?.iconResId ?: resolveIconRes(clientName, context)
                        val canonicalUri = staticMatch?.canonicalNodeUri ?: when {
                            patterns.any { it.startsWith("http://") || it.startsWith("https://") } ->
                                patterns.first { it.startsWith("http://") || it.startsWith("https://") }
                            patterns.any { it.contains(".") } ->
                                "http://" + patterns.first { it.contains(".") }
                            else ->
                                "http://${patterns.first()}"
                        }

                        loadedClients.add(
                            ClientDefinition(
                                patterns = patterns,
                                clientName = clientName,
                                canonicalNodeUri = canonicalUri,
                                platform = staticMatch?.platform ?: determinePlatform(clientName),
                                iconResId = iconRes,
                                defaultVersion = staticMatch?.defaultVersion ?: "1.0",
                                defaultOs = staticMatch?.defaultOs ?: determineDefaultOs(clientName)
                            )
                        )
                    }
                }
            }
            if (loadedClients.isNotEmpty()) {
                val loadedNames = loadedClients.map { it.clientName.lowercase() }.toSet()
                val missingStatic = staticRegistry.filter { it.clientName.lowercase() !in loadedNames }
                synchronized(dynamicRegistry) {
                    dynamicRegistry.clear()
                    dynamicRegistry.addAll(loadedClients)
                    dynamicRegistry.addAll(missingStatic)
                }
                isInitialized = true
                Log.i(TAG, "Memuat ${loadedClients.size} definisi klien dari clients.txt")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memuat clients.txt: ${e.message}, menggunakan definisi statis")
        }
    }

    /**
     * Attaches Room [ClientCapabilityDao] to preload persisted capabilities on startup
     * and persist resolved capability updates per full JID.
     */
    fun attachCapabilityDao(dao: ClientCapabilityDao, scope: CoroutineScope) {
        val alreadyAttached = capabilityDao === dao
        capabilityDao = dao
        persistenceScope = scope
        if (alreadyAttached) return

        scope.launch(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val rows = dao.getAllCapabilities()
                var loadedCount = 0
                rows.forEach { entity ->
                    val cleanJid = entity.jid.trim().lowercase()
                    if (cleanJid.isBlank() || isBareMucRoomJid(cleanJid)) return@forEach

                    val hasNodeOrVer = entity.rawNode.isNotBlank() ||
                        (entity.ver.isNotBlank() && entity.ver != PLACEHOLDER_VER)
                    val isVersionExpired = (now - entity.updatedTimestamp) > VERSION_TTL_MS

                    // If entry has ONLY XEP-0092 data (no node/ver) and TTL expired, skip/delete
                    if (!hasNodeOrVer && isVersionExpired) {
                        try { dao.deleteCapability(cleanJid) } catch (_: Exception) {}
                        return@forEach
                    }

                    val sanitizedName = sanitizeClientField(entity.clientName, 512)
                    val sanitizedVersion = sanitizeClientField(entity.version, 512)
                    val sanitizedOs = sanitizeClientField(entity.os, 512)
                    val savedSource = runCatching { ClientCapsSource.valueOf(entity.source) }.getOrDefault(ClientCapsSource.PRESENCE)
                    val isVersion = savedSource == ClientCapsSource.VERSION && !isVersionExpired
                    val sanitizedSoftware = if (isVersion) sanitizeClientField(entity.softwareName, 512) else ""
                    val effectiveNode = entity.rawNode.ifBlank { entity.nodeUri }

                    // Re-resolve drawable ID from current APK resources instead of trusting persisted R.drawable int across builds
                    val resolvedDef = resolve(
                        name = "",
                        jid = cleanJid,
                        node = effectiveNode,
                        identityName = sanitizedName,
                        versionName = sanitizedSoftware
                    )
                    val resolvedIcon = resolvedDef?.iconResId
                        ?: resolveExactIconRes(sanitizedName)
                        ?: if (sanitizedSoftware.isNotBlank()) resolveExactIconRes(sanitizedSoftware) else null
                    val resolvedPlatform = if (entity.platform != ClientPlatform.UNKNOWN) {
                        entity.platform
                    } else {
                        resolvedDef?.platform ?: ClientPlatform.UNKNOWN
                    }

                    val caps = ClientCaps(
                        clientName = sanitizedName,
                        softwareName = sanitizedSoftware,
                        version = if (isVersion) sanitizedVersion else "",
                        os = if (isVersion) sanitizedOs else "",
                        platform = resolvedPlatform,
                        nodeUri = entity.nodeUri,
                        hash = entity.hash.ifBlank { "sha-1" },
                        ver = entity.ver.ifBlank { PLACEHOLDER_VER },
                        iconResId = resolvedIcon,
                        rawNode = entity.rawNode,
                        features = if (entity.rawNode.isNotBlank()) {
                            listOf("http://jabber.org/protocol/caps", "http://jabber.org/protocol/muc")
                        } else emptyList(),
                        source = if (isVersionExpired && savedSource == ClientCapsSource.VERSION) ClientCapsSource.PRESENCE else savedSource
                    )
                    if (caps.hasClientInfo()) {
                        globalCapsCache[cleanJid] = CachedCapsEntry(caps, entity.updatedTimestamp)
                        buildNodeVerKey(caps.rawNode.ifBlank { caps.nodeUri }, caps.ver, caps.hash)?.let { key ->
                            verCapsCache.putIfAbsent(key, caps)
                        }
                        loadedCount++
                    }
                }
                if (loadedCount > 0) {
                    _capsRevision.value += 1
                }
                Log.i(TAG, "Memuat $loadedCount entri client_capabilities dari Room ke cache.")
            } catch (e: Exception) {
                Log.w(TAG, "Gagal memuat client_capabilities dari Room: ${e.message}")
            }
        }
    }

    private fun isBareMucRoomJid(jid: String): Boolean {
        val clean = jid.trim().lowercase()
        if (clean.isEmpty() || clean.contains("/")) return false
        return clean.contains("@conference.") || clean.contains("@muc.") ||
            clean.contains("@chat.") || clean.contains("@room.") || clean.contains("@group.")
    }

    fun sanitizeClientField(raw: String?, maxLen: Int = 512): String {
        if (raw.isNullOrBlank()) return ""
        val sb = StringBuilder(minOf(raw.length, maxLen))
        var prevSpace = false
        for (ch in raw.trim()) {
            val mapped = when {
                ch == '\r' || ch == '\n' || ch == '\t' -> ' '
                Character.isISOControl(ch) -> continue
                else -> ch
            }
            if (mapped == ' ') {
                if (!prevSpace && sb.isNotEmpty()) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(mapped)
                prevSpace = false
            }
            if (sb.length >= maxLen) break
        }
        return sb.toString().trim()
    }

    private fun isValidCapsVer(ver: String?): Boolean {
        val clean = ver?.trim() ?: ""
        return clean.isNotBlank() && clean != PLACEHOLDER_VER && clean.length >= 8
    }

    private fun buildNodeVerKey(node: String?, ver: String?, hash: String? = null): String? {
        val cleanNode = node?.substringBefore("#")?.trim()?.lowercase()?.removeSuffix("/") ?: ""
        val cleanVer = ver?.trim() ?: ""
        if (cleanNode.isBlank() || !isValidCapsVer(cleanVer)) return null
        val cleanHash = hash?.trim()?.lowercase()?.ifBlank { "sha-1" } ?: "sha-1"
        return "$cleanNode#$cleanVer#$cleanHash"
    }

    private fun applyVersionTtl(entry: CachedCapsEntry): ClientCaps {
        val expired = (System.currentTimeMillis() - entry.updatedTimestamp) > VERSION_TTL_MS
        return if (expired && (entry.caps.source == ClientCapsSource.VERSION || entry.caps.softwareName.isNotBlank() || entry.caps.version.isNotBlank() || entry.caps.os.isNotBlank())) {
            entry.caps.copy(
                softwareName = "",
                version = "",
                os = "",
                source = if (entry.caps.source == ClientCapsSource.VERSION) ClientCapsSource.PRESENCE else entry.caps.source
            )
        } else {
            entry.caps
        }
    }

    fun getCachedCaps(jid: String, ver: String? = null): ClientCaps? {
        val cleanJid = jid.trim().lowercase()
        if (cleanJid.isBlank() || isBareMucRoomJid(cleanJid)) return null
        val entry = globalCapsCache[cleanJid] ?: return null

        val cleanVer = ver?.trim() ?: ""
        if (isValidCapsVer(cleanVer) && isValidCapsVer(entry.caps.ver) && entry.caps.ver != cleanVer) {
            return null
        }

        val hasNodeOrVer = entry.caps.rawNode.isNotBlank() || isValidCapsVer(entry.caps.ver)
        val isExpired = (System.currentTimeMillis() - entry.updatedTimestamp) > VERSION_TTL_MS
        if (!hasNodeOrVer && isExpired) {
            globalCapsCache.remove(cleanJid)
            return null
        }
        return applyVersionTtl(entry)
    }

    fun getCachedCaps(
        jid: String,
        ver: String?,
        node: String?,
        hash: String? = null
    ): ClientCaps? {
        val cleanNode = node?.substringBefore("#")?.trim()?.lowercase()?.removeSuffix("/") ?: ""
        val cleanVer = ver?.trim() ?: ""

        // 1. Lookup by canonical XEP-0115 key: node#ver#hash
        buildNodeVerKey(cleanNode, cleanVer, hash)?.let { key ->
            verCapsCache[key]?.let { return it }
            if (hash.isNullOrBlank()) {
                verCapsCache.entries.firstOrNull { it.key.startsWith("$cleanNode#$cleanVer#") }?.value?.let { return it }
            }
        }

        // 2. Lookup by JID only when node/ver matches (or caller didn't pass new node/ver)
        val cleanJid = jid.trim().lowercase()
        if (cleanJid.isBlank() || isBareMucRoomJid(cleanJid)) return null
        val entry = globalCapsCache[cleanJid] ?: return null

        val entryNode = entry.caps.rawNode.substringBefore("#").trim().lowercase().removeSuffix("/")
        if (cleanNode.isNotBlank() && entryNode.isNotBlank() && entryNode != cleanNode) {
            return null
        }
        if (isValidCapsVer(cleanVer) && isValidCapsVer(entry.caps.ver) && entry.caps.ver != cleanVer) {
            return null
        }

        val hasNodeOrVer = entry.caps.rawNode.isNotBlank() || isValidCapsVer(entry.caps.ver)
        val isExpired = (System.currentTimeMillis() - entry.updatedTimestamp) > VERSION_TTL_MS
        if (!hasNodeOrVer && isExpired) {
            globalCapsCache.remove(cleanJid)
            return null
        }
        return applyVersionTtl(entry)
    }

    /**
     * Returns cached caps from XEP-0092 / disco fallback for a specific full JID if still within the 24h TTL.
     */
    fun getFreshVersionCachedCaps(jid: String): ClientCaps? {
        val cleanJid = jid.trim().lowercase()
        if (cleanJid.isBlank() || isBareMucRoomJid(cleanJid)) return null
        val entry = globalCapsCache[cleanJid] ?: return null
        val isExpired = (System.currentTimeMillis() - entry.updatedTimestamp) > VERSION_TTL_MS
        if (isExpired) return null
        return if (entry.caps.source == ClientCapsSource.VERSION) entry.caps else null
    }

    fun invalidateJidIfCapsChanged(jid: String, newNode: String, newVer: String) {
        val cleanJid = jid.trim().lowercase()
        if (cleanJid.isBlank() || isBareMucRoomJid(cleanJid)) return
        val existing = globalCapsCache[cleanJid] ?: return

        val oldNode = existing.caps.rawNode.substringBefore("#").trim().lowercase().removeSuffix("/")
        val cleanNewNode = newNode.substringBefore("#").trim().lowercase().removeSuffix("/")
        val cleanNewVer = newVer.trim()

        val nodeChanged = cleanNewNode.isNotBlank() && oldNode.isNotBlank() && cleanNewNode != oldNode
        val verChanged = isValidCapsVer(cleanNewVer) && isValidCapsVer(existing.caps.ver) && cleanNewVer != existing.caps.ver
        if (nodeChanged || verChanged) {
            globalCapsCache.remove(cleanJid)
            val dao = capabilityDao
            val scope = persistenceScope
            if (dao != null && scope != null) {
                scope.launch(Dispatchers.IO) {
                    try {
                        dao.deleteCapability(cleanJid)
                    } catch (e: Exception) {
                        Log.w(TAG, "Gagal menghapus caps usang untuk $cleanJid: ${e.message}")
                    }
                }
            }
        }
    }

    fun putCachedCaps(jid: String, caps: ClientCaps) {
        if (!caps.hasClientInfo()) return
        val now = System.currentTimeMillis()
        val cleanJid = jid.trim().lowercase()
        val isVersion = caps.source == ClientCapsSource.VERSION
        val sanitizedCaps = caps.copy(
            clientName = sanitizeClientField(caps.clientName, 512),
            softwareName = if (isVersion) sanitizeClientField(caps.softwareName, 512) else "",
            version = if (isVersion) sanitizeClientField(caps.version, 512) else "",
            os = if (isVersion) sanitizeClientField(caps.os, 512) else ""
        )

        if (cleanJid.isNotBlank() && !isBareMucRoomJid(cleanJid)) {
            val prevEntry = globalCapsCache[cleanJid]
            val prev = prevEntry?.caps
            val canMergeWithPrev = prev != null &&
                (prev.rawNode.isBlank() || sanitizedCaps.rawNode.isBlank() || prev.rawNode.equals(sanitizedCaps.rawNode, ignoreCase = true)) &&
                (!isValidCapsVer(sanitizedCaps.ver) || !isValidCapsVer(prev.ver) || prev.ver == sanitizedCaps.ver)
            val keepPrevVersion = canMergeWithPrev && !isVersion && prev?.source == ClientCapsSource.VERSION &&
                (now - prevEntry.updatedTimestamp) <= VERSION_TTL_MS
            val entryTimestamp = if (keepPrevVersion) prevEntry!!.updatedTimestamp else now
            val merged = if (canMergeWithPrev && prev != null) {
                val mergedSoftwareName = when {
                    isVersion -> sanitizedCaps.softwareName
                    keepPrevVersion -> prev.softwareName
                    else -> ""
                }
                val mergedVersion = when {
                    isVersion -> sanitizedCaps.version
                    keepPrevVersion -> prev.version
                    else -> ""
                }
                val mergedOs = when {
                    isVersion -> sanitizedCaps.os
                    keepPrevVersion -> prev.os
                    else -> ""
                }
                val mergedSource = when {
                    isVersion -> ClientCapsSource.VERSION
                    keepPrevVersion -> prev.source
                    sanitizedCaps.source != ClientCapsSource.PRESENCE -> sanitizedCaps.source
                    prev.source == ClientCapsSource.VERSION -> ClientCapsSource.PRESENCE
                    else -> prev.source
                }
                sanitizedCaps.copy(
                    clientName = sanitizedCaps.clientName.ifBlank { prev.clientName },
                    softwareName = mergedSoftwareName,
                    version = mergedVersion,
                    os = mergedOs,
                    platform = if (sanitizedCaps.platform != ClientPlatform.UNKNOWN) sanitizedCaps.platform else prev.platform,
                    nodeUri = sanitizedCaps.nodeUri.ifBlank { prev.nodeUri },
                    rawNode = sanitizedCaps.rawNode.ifBlank { prev.rawNode },
                    hash = sanitizedCaps.hash.ifBlank { prev.hash },
                    ver = if (isValidCapsVer(sanitizedCaps.ver)) sanitizedCaps.ver else prev.ver,
                    iconResId = sanitizedCaps.iconResId ?: prev.iconResId,
                    features = if (sanitizedCaps.features.isNotEmpty()) sanitizedCaps.features else prev.features,
                    source = mergedSource
                )
            } else {
                sanitizedCaps
            }

            globalCapsCache[cleanJid] = CachedCapsEntry(merged, entryTimestamp)

            val dao = capabilityDao
            val scope = persistenceScope
            if (dao != null && scope != null) {
                scope.launch(Dispatchers.IO) {
                    try {
                        dao.insertCapability(
                            ClientCapabilityEntity(
                                jid = cleanJid,
                                clientName = merged.clientName,
                                softwareName = merged.softwareName,
                                source = merged.source.name,
                                version = merged.version,
                                os = merged.os,
                                platform = merged.platform,
                                nodeUri = merged.nodeUri,
                                hash = merged.hash,
                                ver = merged.ver,
                                iconResId = merged.iconResId,
                                rawNode = merged.rawNode,
                                updatedTimestamp = entryTimestamp
                            )
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Gagal menyimpan client_capabilities untuk $cleanJid: ${e.message}")
                    }
                }
            }
        }

        val effectiveNode = sanitizedCaps.rawNode.ifBlank { sanitizedCaps.nodeUri }
        buildNodeVerKey(effectiveNode, sanitizedCaps.ver, sanitizedCaps.hash)?.let { key ->
            if (sanitizedCaps.source == com.ndregil.inchat.data.model.ClientCapsSource.PRESENCE ||
                sanitizedCaps.source == com.ndregil.inchat.data.model.ClientCapsSource.DISCO
            ) {
                verCapsCache[key] = sanitizedCaps
            }
        }
        _capsRevision.value += 1
    }

    fun buildOwnInChatCaps(jid: String = "", ver: String? = null): ClientCaps {
        return ClientCaps.resolveFor(
            name = "",
            jid = jid,
            node = "http://ndregil.inchat",
            ver = ver?.takeIf { it.isNotBlank() } ?: PLACEHOLDER_VER
        )
    }

    fun clearAll(clearDatabase: Boolean = false) {
        globalCapsCache.clear()
        verCapsCache.clear()
        queriedVersions.clear()
        if (clearDatabase) {
            val dao = capabilityDao
            val scope = persistenceScope
            if (dao != null && scope != null) {
                scope.launch(Dispatchers.IO) {
                    try {
                        dao.clearAll()
                    } catch (e: Exception) {
                        Log.w(TAG, "Gagal membersihkan client_capabilities: ${e.message}")
                    }
                }
            }
        }
    }

    fun markAsQueried(key: String): Boolean = queriedVersions.add(key)

    // Single static fallback registry inside ClientRegistryManager
    private val staticRegistry: List<ClientDefinition> = listOf(
        ClientDefinition(
            patterns = listOf("http://ndregil.inchat", "ndregil.inchat", "inchat", "inchat-android"),
            clientName = "InChat",
            canonicalNodeUri = "http://ndregil.inchat",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_inchat,
            defaultVersion = "1.0.0",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf(
                "https://dev.narayana.im/narayana/Conversations-Classic",
                "http://dev.narayana.im/narayana/Conversations-Classic",
                "dev.narayana.im/narayana/Conversations-Classic",
                "dev.narayana.im",
                "narayana.im",
                "anotherim",
                "another im"
            ),
            clientName = "Another IM",
            canonicalNodeUri = "https://dev.narayana.im/narayana/Conversations-Classic",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_anotherim,
            defaultVersion = "1.0",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("ndregil.smart-ng", "smartng", "smart-ng", "Smart Next-Gen XMPP Bot", "Smart Next-Gen"),
            clientName = "SmartNG",
            canonicalNodeUri = "http://ndregil.smart-ng",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_smartng,
            defaultVersion = "1.0",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("http://isida-bot.com", "isida-bot", "isida"),
            clientName = "Isida bot",
            canonicalNodeUri = "http://isida-bot.com/",
            platform = ClientPlatform.BOT,
            iconResId = R.drawable.ic_client_isida_bot,
            defaultVersion = "Bot",
            defaultOs = "Server"
        ),
        ClientDefinition(
            patterns = listOf("http://jabbrik.ru/caps", "http://jabrvista.net.ru", "bot", "jabber-bot", "freq"),
            clientName = "Jabber Bot",
            canonicalNodeUri = "http://jabbrik.ru/caps",
            platform = ClientPlatform.BOT,
            iconResId = R.drawable.ic_client_jabber_bot,
            defaultVersion = "Bot",
            defaultOs = "Server"
        ),
        ClientDefinition(
            patterns = listOf("slixmpp.com", "slixmpp"),
            clientName = "Slixmpp",
            canonicalNodeUri = "slixmpp.com",
            platform = ClientPlatform.BOT,
            iconResId = R.drawable.ic_client_slixmpp,
            defaultVersion = "1.0",
            defaultOs = "Python"
        ),
        ClientDefinition(
            patterns = listOf("jtalk.ustyugov.net/caps", "jtalk.ustyugov.net", "jtalk"),
            clientName = "jTalk",
            canonicalNodeUri = "http://jtalk.ustyugov.net/caps",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_jtalk,
            defaultVersion = "1.0",
            defaultOs = "Mobile"
        ),
        ClientDefinition(
            patterns = listOf("bombusmod.net.ru", "bombusmod"),
            clientName = "BombusMod",
            canonicalNodeUri = "http://bombusmod.net.ru/",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_bombusmod,
            defaultVersion = "Mod",
            defaultOs = "Mobile"
        ),
        ClientDefinition(
            patterns = listOf("bombus-im.org", "voffk.org.ru/bombus", "bombus"),
            clientName = "Bombus",
            canonicalNodeUri = "http://bombus-im.org/",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_bombus,
            defaultVersion = "Original",
            defaultOs = "Mobile"
        ),
        ClientDefinition(
            patterns = listOf("bombusmod-qd", "bombus-qd"),
            clientName = "Bombus-QD",
            canonicalNodeUri = "http://bombusmod-qd/",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_bombus_qd,
            defaultVersion = "QD",
            defaultOs = "Mobile"
        ),
        ClientDefinition(
            patterns = listOf("gajim.org", "http://gajim.org", "gajim"),
            clientName = "Gajim",
            canonicalNodeUri = "http://gajim.org",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_gajim,
            defaultVersion = "Desktop",
            defaultOs = "Linux/Windows"
        ),
        ClientDefinition(
            patterns = listOf("google.com", "gmail", "google talk"),
            clientName = "Google",
            canonicalNodeUri = "http://google.com/talk",
            platform = ClientPlatform.WEB,
            iconResId = R.drawable.ic_client_google,
            defaultVersion = "Web",
            defaultOs = "Cloud"
        ),
        ClientDefinition(
            patterns = listOf("jimm.net.ru", "jimm"),
            clientName = "Jimm aspro",
            canonicalNodeUri = "http://jimm.net.ru/",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_jimm,
            defaultVersion = "Aspro",
            defaultOs = "Mobile"
        ),
        ClientDefinition(
            patterns = listOf("kopete.kde.org", "kopete"),
            clientName = "Kopete",
            canonicalNodeUri = "http://kopete.kde.org/",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_kopete,
            defaultVersion = "Desktop",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("miranda-im", "miranda"),
            clientName = "Miranda",
            canonicalNodeUri = "http://miranda-im.org/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_miranda,
            defaultVersion = "Desktop",
            defaultOs = "Windows"
        ),
        ClientDefinition(
            patterns = listOf("miranda-ng.org", "miranda-ng"),
            clientName = "Miranda NG",
            canonicalNodeUri = "http://miranda-ng.org/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_miranda_ng,
            defaultVersion = "Desktop",
            defaultOs = "Windows"
        ),
        ClientDefinition(
            patterns = listOf("pidgin.im", "pidgin", "gaim."),
            clientName = "Pidgin",
            canonicalNodeUri = "http://pidgin.im/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_pidgin,
            defaultVersion = "Desktop",
            defaultOs = "Linux/Windows"
        ),
        ClientDefinition(
            patterns = listOf("psi-plus.com", "psi-dev.googlecode.com", "psi-plus", "psi+"),
            clientName = "Psi+",
            canonicalNodeUri = "http://psi-plus.com/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_psi_plus,
            defaultVersion = "Desktop",
            defaultOs = "Desktop"
        ),
        ClientDefinition(
            patterns = listOf("psi-im.org", "psi"),
            clientName = "Psi",
            canonicalNodeUri = "http://psi-im.org/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_psi,
            defaultVersion = "Desktop",
            defaultOs = "Desktop"
        ),
        ClientDefinition(
            patterns = listOf("pyicqt.googlecode.com", "pyicqt", "pyicq"),
            clientName = "PyICQ-t",
            canonicalNodeUri = "http://pyicqt.googlecode.com/",
            platform = ClientPlatform.BOT,
            iconResId = R.drawable.ic_client_pyicq,
            defaultVersion = "Transport",
            defaultOs = "Server"
        ),
        ClientDefinition(
            patterns = listOf("qip.ru", "qip"),
            clientName = "Qip",
            canonicalNodeUri = "http://qip.ru/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_qip,
            defaultVersion = "Desktop",
            defaultOs = "Windows"
        ),
        ClientDefinition(
            patterns = listOf("tkabber.jabber.ru", "tkabber"),
            clientName = "Tkabber",
            canonicalNodeUri = "http://tkabber.jabber.ru/",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_tkabber,
            defaultVersion = "Desktop",
            defaultOs = "Tcl/Tk"
        ),
        ClientDefinition(
            patterns = listOf("online.yandex.ru", "ajabb", "yandex", "ya.online"),
            clientName = "Ya.Online",
            canonicalNodeUri = "http://online.yandex.ru/",
            platform = ClientPlatform.WEB,
            iconResId = R.drawable.ic_client_ya_online,
            defaultVersion = "Web",
            defaultOs = "Cloud"
        ),
        ClientDefinition(
            patterns = listOf("mcabber.com", "mcabber"),
            clientName = "Mcabber",
            canonicalNodeUri = "http://mcabber.com/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_mcabber,
            defaultVersion = "Console",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("twitter.com", "twitter"),
            clientName = "Twitter bot",
            canonicalNodeUri = "http://twitter.com/bot",
            platform = ClientPlatform.BOT,
            iconResId = R.drawable.ic_client_twitter,
            defaultVersion = "Bot",
            defaultOs = "Server"
        ),
        ClientDefinition(
            patterns = listOf("jabrss.ru", "jabrss", "rss bot"),
            clientName = "RSS Bot",
            canonicalNodeUri = "http://jabrss.ru/caps",
            platform = ClientPlatform.BOT,
            iconResId = R.drawable.ic_client_rss_bot,
            defaultVersion = "Bot",
            defaultOs = "Server"
        ),
        ClientDefinition(
            patterns = listOf("http://conversations.im", "conversations.im", "conversations"),
            clientName = "Conversations",
            canonicalNodeUri = "http://conversations.im",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_conversations,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("blabber.im", "blabber"),
            clientName = "Blabber",
            canonicalNodeUri = "http://blabber.im",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_blabber,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("http://monocles.chat", "monocles.chat", "monocles"),
            clientName = "Monocles",
            canonicalNodeUri = "http://monocles.chat",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_monocles,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("https://cheogram.com/caps", "cheogram.com", "cheogram"),
            clientName = "Cheogram",
            canonicalNodeUri = "https://cheogram.com/caps",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_cheogram,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("http://movim.eu", "movim.eu", "movim"),
            clientName = "Movim",
            canonicalNodeUri = "http://movim.eu",
            platform = ClientPlatform.WEB,
            iconResId = R.drawable.ic_client_movim,
            defaultVersion = "Web",
            defaultOs = "Cloud"
        ),
        ClientDefinition(
            patterns = listOf("http://monal.im", "monal.im", "monal"),
            clientName = "Monal IM",
            canonicalNodeUri = "http://monal.im",
            platform = ClientPlatform.IOS,
            iconResId = R.drawable.ic_client_monal,
            defaultVersion = "iOS",
            defaultOs = "iOS"
        ),
        ClientDefinition(
            patterns = listOf("http://poez.io", "poez.io", "poezio"),
            clientName = "Poezio",
            canonicalNodeUri = "http://poez.io",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_poezio,
            defaultVersion = "Console",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("c0nnect.org", "c0nnect"),
            clientName = "c0nnectPRO",
            canonicalNodeUri = "http://c0nnect.org/",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_c0nnect,
            defaultVersion = "Desktop",
            defaultOs = "Desktop"
        ),
        ClientDefinition(
            patterns = listOf("http://yaxim.org", "yaxim.org", "yaxim"),
            clientName = "Yaxim",
            canonicalNodeUri = "http://yaxim.org",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_yaxim,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("archon-bifrost", "archon.im", "archon"),
            clientName = "Archon",
            canonicalNodeUri = "http://archon.im/caps",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_archon,
            defaultVersion = "Desktop",
            defaultOs = "Desktop"
        ),
        ClientDefinition(
            patterns = listOf("http://dino.im", "dino.im", "dino"),
            clientName = "Dino",
            canonicalNodeUri = "http://dino.im",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_dino,
            defaultVersion = "Desktop",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("http://profanity.im", "profanity.im", "profanity"),
            clientName = "Profanity",
            canonicalNodeUri = "http://profanity.im",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_profanity,
            defaultVersion = "Console",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("http://beagleim.org", "beagleim.org", "beagleim"),
            clientName = "BeagleIM",
            canonicalNodeUri = "http://beagleim.org",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_beagleim,
            defaultVersion = "Desktop",
            defaultOs = "macOS"
        )
    )

    private val dynamicRegistry = mutableListOf<ClientDefinition>().apply {
        addAll(staticRegistry)
    }

    fun resolveExactIconRes(clientName: String): Int? = resolveIconRes(clientName, appContext)

    private fun resolveIconRes(clientName: String, context: Context?): Int? {
        val clean = clientName.trim().lowercase().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return null
        EXACT_ICON_MAP[clean]?.let { return it }

        if (context != null) {
            val iconName = "ic_client_" + clean.replace(" ", "_").replace("+", "_plus").replace("-", "_").replace(".", "_")
            val resId = context.resources.getIdentifier(iconName, "drawable", context.packageName)
            if (resId != 0) return resId
        }
        return null
    }

    fun inferPlatformFromIdentity(
        category: String = "",
        type: String = "",
        softwareName: String = ""
    ): ClientPlatform {
        val cat = category.trim().lowercase()
        val t = type.trim().lowercase()
        val name = softwareName.trim().lowercase()

        return when {
            t == "bot" || cat == "bot" || cat == "automation" -> ClientPlatform.BOT
            t == "web" -> ClientPlatform.WEB
            t == "phone" || t == "handheld" || t == "mobile" || t == "tablet" -> {
                if (name.contains("ios") || name.contains("iphone") || name.contains("ipad") || name.contains("monal") || name.contains("siskin")) {
                    ClientPlatform.IOS
                } else {
                    ClientPlatform.ANDROID
                }
            }
            t == "pc" || t == "console" || t == "desktop" -> ClientPlatform.DESKTOP
            name.isNotBlank() -> {
                if (hasStandaloneBotToken(name)) ClientPlatform.BOT
                else determinePlatformOrUnknown(name)
            }
            else -> ClientPlatform.UNKNOWN
        }
    }

    private fun determinePlatformOrUnknown(name: String): ClientPlatform {
        val n = name.lowercase().trim()
        return when {
            n.contains("ios") || n.contains("iphone") || n.contains("ipad") || n.contains("monal") || n.contains("siskin") -> ClientPlatform.IOS
            n.contains("android") || n == "conversations" || n == "inchat" || n == "another im" -> ClientPlatform.ANDROID
            n.contains("web") || n == "movim" || n == "converse" || n == "converse.js" -> ClientPlatform.WEB
            n.contains("desktop") || n.contains("linux") || n.contains("windows") || n.contains("macos") -> ClientPlatform.DESKTOP
            else -> ClientPlatform.UNKNOWN
        }
    }

    private fun determineDefaultOs(clientName: String): String {
        val clean = clientName.lowercase()
        return when {
            clean.contains("another im") || clean.contains("narayana") || clean.contains("android") || clean == "conversations" || clean == "inchat" || clean == "blabber" || clean == "monocles" || clean == "yaxim" || clean == "cheogram" || clean == "bombusmod" || clean == "bombus" || clean == "smartng" -> "Android"
            clean.contains("ios") || clean.contains("monal") -> "iOS"
            clean.contains("bot") || clean.contains("rss") || clean.contains("pyicq") || clean.contains("slixmpp") -> "Server"
            clean.contains("movim") || clean.contains("web") || clean.contains("google") -> "Web"
            clean.contains("windows") || clean.contains("miranda") || clean.contains("qip") -> "Windows"
            clean.contains("mcabber") || clean.contains("poezio") || clean.contains("profanity") -> "Linux CLI"
            clean.contains("dino") || clean.contains("gajim") -> "Linux/Desktop"
            clean.contains("beagle") -> "macOS"
            else -> "Desktop"
        }
    }

    private fun determinePlatform(name: String): ClientPlatform {
        val n = name.lowercase()
        return when {
            n.contains("another im") || n.contains("narayana") || n.contains("android") || n == "conversations" || n == "inchat" || n == "blabber" || n == "monocles" || n == "yaxim" || n == "cheogram" || n.contains("bombus") || n.contains("jimm") || n == "smartng" -> ClientPlatform.ANDROID
            n.contains("ios") || n.contains("monal") -> ClientPlatform.IOS
            n.contains("bot") || n.contains("pyicq") || n.contains("rss") || n.contains("isida") || n.contains("twitter") || n.contains("slixmpp") -> ClientPlatform.BOT
            n.contains("web") || n == "movim" || n == "google" || n.contains("ya.online") -> ClientPlatform.WEB
            else -> ClientPlatform.DESKTOP
        }
    }

    fun extractCapsTripleFromPresence(presence: Presence?): Triple<String, String, String>? {
        if (presence == null) return null

        val candidates = mutableListOf<Triple<String, String, String>>()
        try {
            presence.extensions.forEach { ext ->
                if ((ext.elementName == "c" && ext.namespace == "http://jabber.org/protocol/caps") ||
                    ext.namespace == "http://jabber.org/protocol/caps"
                ) {
                    when (ext) {
                        is CapsExtension -> {
                            if (!ext.node.isNullOrBlank()) {
                                candidates.add(Triple(ext.node, ext.ver ?: "", ext.hash ?: "sha-1"))
                            }
                        }
                        is StandardExtensionElement -> {
                            val nodeAttr = ext.getAttributeValue("node")
                            val verAttr = ext.getAttributeValue("ver")
                            val hashAttr = ext.getAttributeValue("hash")
                            if (!nodeAttr.isNullOrBlank()) {
                                candidates.add(Triple(nodeAttr, verAttr ?: "", hashAttr ?: "sha-1"))
                            }
                        }
                        else -> {
                            val xml = ext.toXML(null as XmlEnvironment?).toString()
                            val nodeMatch = Regex("""\bnode=["']([^"']+)["']""").find(xml)?.groupValues?.get(1)
                            val verMatch = Regex("""\bver=["']([^"']+)["']""").find(xml)?.groupValues?.get(1)
                            val hashMatch = Regex("""\bhash=["']([^"']+)["']""").find(xml)?.groupValues?.get(1)
                            if (!nodeMatch.isNullOrBlank()) {
                                candidates.add(Triple(nodeMatch, verMatch ?: "", hashMatch ?: "sha-1"))
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        try {
            if (candidates.isEmpty()) {
                val capsExt = CapsExtension.from(presence)
                    ?: (presence.getExtension("c", "http://jabber.org/protocol/caps") as? CapsExtension)
                if (capsExt != null && !capsExt.node.isNullOrBlank()) {
                    candidates.add(Triple(capsExt.node, capsExt.ver ?: "", capsExt.hash ?: "sha-1"))
                }
            }
        } catch (_: Exception) {}

        if (candidates.isEmpty()) {
            try {
                val xml = presence.toXML(null as XmlEnvironment?).toString()
                val cTagRegex = Regex("""<c\b[^>]*xmlns=["']http://jabber\.org/protocol/caps["'][^>]*>""", RegexOption.IGNORE_CASE)
                cTagRegex.findAll(xml).forEach { match ->
                    val tag = match.value
                    val nodeMatch = Regex("""\bnode=["']([^"']+)["']""").find(tag)?.groupValues?.get(1)
                    val verMatch = Regex("""\bver=["']([^"']+)["']""").find(tag)?.groupValues?.get(1)
                    val hashMatch = Regex("""\bhash=["']([^"']+)["']""").find(tag)?.groupValues?.get(1)
                    if (!nodeMatch.isNullOrBlank()) {
                        candidates.add(Triple(nodeMatch, verMatch ?: "", hashMatch ?: "sha-1"))
                    }
                }
            } catch (_: Exception) {}
        }

        return candidates.firstOrNull { isInChatNode(it.first) }
            ?: candidates.firstOrNull { isAnotherIm(it.first) }
            ?: candidates.firstOrNull { isSmartNg(it.first) }
            ?: candidates.firstOrNull { isIsidaBot(it.first) }
            ?: candidates.firstOrNull { resolveByNode(it.first) != null }
            ?: candidates.firstOrNull { hasBotKeywordInNode(it.first) }
            ?: candidates.firstOrNull()
    }

    /**
     * Robustly extracts node and ver attributes from any XEP-0115 presence packet.
     */
    fun extractCapsFromPresence(presence: Presence?): Pair<String, String>? {
        val triple = extractCapsTripleFromPresence(presence) ?: return null
        return Pair(triple.first, triple.second)
    }

    /**
     * Strict check for InChat name/resource/bare node:
     * http://ndregil.inchat, https://ndregil.inchat, ndregil.inchat, inchat, inchat-android
     */
    fun isInChatExact(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val clean = trimmed.lowercase().removeSuffix("/")
        return clean == "http://ndregil.inchat" ||
            clean == "https://ndregil.inchat" ||
            clean == "ndregil.inchat" ||
            clean == "inchat" ||
            clean == "inchat-android" ||
            (clean.startsWith("inchat.") && clean.length > "inchat.".length)
    }

    /**
     * Strict check for InChat XEP-0115 node URI (supports #ver fragment and /caps path).
     */
    fun isInChatNode(node: String): Boolean {
        val trimmed = node.trim()
        if (trimmed.isEmpty()) return false
        val base = trimmed.substringBefore("#").trim().lowercase().removeSuffix("/")
        return base == "http://ndregil.inchat" ||
            base == "https://ndregil.inchat" ||
            base == "http://ndregil.inchat/caps" ||
            base == "https://ndregil.inchat/caps" ||
            base == "ndregil.inchat" ||
            base == "ndregil.inchat/caps" ||
            base == "inchat" ||
            base == "inchat-android"
    }

    fun isMucJid(jid: String): Boolean {
        val bare = jid.trim().substringBefore("/").lowercase()
        return bare.contains("@conference.") || bare.contains("@muc.") ||
            bare.contains("@chat.") || bare.contains("@room.") || bare.contains("@group.")
    }

    fun isAnotherIm(value: String): Boolean {
        val clean = value.trim().lowercase()
        if (clean.isEmpty()) return false
        return clean.contains("narayana.im") ||
            clean.contains("dev.narayana.im") ||
            clean == "another im" ||
            clean == "anotherim" ||
            clean.contains("another im") ||
            clean.contains("anotherim") ||
            clean.contains("conversations-classic")
    }

    fun isSmartNg(value: String): Boolean {
        val clean = value.trim().lowercase()
        if (clean.isEmpty()) return false
        return clean.contains("smartng") ||
            clean.contains("smart-ng") ||
            clean.contains("ndregil.smart-ng") ||
            clean.contains("smart next-gen")
    }

    fun isIsidaBot(value: String): Boolean {
        val clean = value.trim().lowercase()
        if (clean.isEmpty()) return false
        return clean.contains("isida-bot") ||
            clean.contains("isida")
    }

    fun hasStandaloneBotToken(value: String): Boolean {
        val clean = value.trim().lowercase()
        if (clean.isEmpty()) return false
        if (isSmartNg(clean) || isIsidaBot(clean) || isAnotherIm(clean) || isInChatExact(clean) || isInChatNode(clean)) {
            return false
        }
        return STANDALONE_BOT_REGEX.containsMatchIn(clean)
    }

    fun hasBotKeywordInNode(node: String): Boolean {
        val clean = node.trim().lowercase()
        if (clean.isEmpty()) return false
        if (isSmartNg(clean) || isIsidaBot(clean) || isAnotherIm(clean) || isInChatExact(clean) || isInChatNode(clean)) {
            return false
        }
        return clean.contains("bot") || clean.contains("jabbrik") || clean.contains("jabrvista")
    }

    fun hasBotKeyword(value: String): Boolean = hasStandaloneBotToken(value)

    fun isDelimitedOrCamelBot(value: String): Boolean = hasStandaloneBotToken(value)

    fun findDefByName(targetName: String): ClientDefinition? {
        val cleanTarget = targetName.trim().lowercase()
        if (cleanTarget.isBlank()) return null
        return synchronized(dynamicRegistry) {
            dynamicRegistry.firstOrNull { it.clientName.lowercase() == cleanTarget }
        } ?: staticRegistry.firstOrNull { it.clientName.lowercase() == cleanTarget }
    }

    private fun uriMatchesKeyword(
        cleanNode: String,
        nodeHost: String,
        nodePath: String,
        hostLabels: List<String>,
        pathSegments: List<String>,
        keyword: String
    ): Boolean {
        if (keyword.isBlank()) return false

        // 1. Keyword with path component (e.g. "jtalk.ustyugov.net/caps", "voffk.org.ru/bombus")
        if (keyword.contains("/")) {
            if (cleanNode == keyword || cleanNode.startsWith("$keyword/")) return true
            val kwHost = keyword.substringBefore("/")
            val kwPath = keyword.substringAfter("/")
            val hostMatch = nodeHost == kwHost || nodeHost.endsWith(".$kwHost")
            val pathMatch = nodePath == kwPath || nodePath.startsWith("$kwPath/")
            return hostMatch && pathMatch
        }

        // 2. Trailing-dot host prefix pattern (e.g. "gaim.")
        if (keyword.endsWith(".")) {
            val barePrefix = keyword.removeSuffix(".")
            return hostLabels.firstOrNull() == barePrefix || nodeHost.startsWith(keyword)
        }

        // 3. Domain / multi-label host keyword (e.g. "psi-im.org", "gajim.org", "miranda-ng.org")
        if (keyword.contains(".")) {
            if (nodeHost == keyword || nodeHost.endsWith(".$keyword") || cleanNode.startsWith("$keyword/")) {
                return true
            }
            val kwLabels = keyword.split('.').filter { it.isNotBlank() }
            if (kwLabels.isNotEmpty() && hostLabels.size >= kwLabels.size) {
                return hostLabels.windowed(kwLabels.size).any { it == kwLabels }
            }
            return false
        }

        // 4. Single token keyword (e.g. "qip", "psi", "psi-plus", "miranda-im", "kopete", "mcabber", "freq")
        if (nodeHost == keyword) return true
        if (hostLabels.any { it == keyword }) return true
        if (pathSegments.any { it == keyword }) return true

        // Allow exact compound host/path tokens bounded by separators (., /, -, _)
        val escaped = Regex.escape(keyword)
        return Regex("(^|[./\\-_])$escaped($|[./\\-_])").containsMatchIn(cleanNode)
    }

    /**
     * URI host/path-aware matching of an XEP-0115 node against registry patterns,
     * choosing the longest (most specific) pattern match first.
     * InChat, Another IM, SmartNG, and Isida bot are checked first.
     */
    fun resolveByNode(node: String): ClientDefinition? {
        val rawClean = node.trim()
        if (rawClean.isBlank()) return null

        // 1. InChat check
        if (isInChatNode(rawClean)) {
            return findDefByName("InChat") ?: staticRegistry.find { it.clientName.equals("InChat", ignoreCase = true) }
        }

        // 2. Another IM check (must precede Conversations check)
        if (isAnotherIm(rawClean)) {
            return findDefByName("Another IM") ?: staticRegistry.find { it.clientName.equals("Another IM", ignoreCase = true) }
        }

        // 3. SmartNG check (must precede generic bot check)
        if (isSmartNg(rawClean)) {
            return findDefByName("SmartNG") ?: staticRegistry.find { it.clientName.equals("SmartNG", ignoreCase = true) }
        }

        // 4. Isida bot check (must precede generic bot check)
        if (isIsidaBot(rawClean)) {
            return findDefByName("Isida bot") ?: staticRegistry.find { it.clientName.equals("Isida bot", ignoreCase = true) }
        }

        // Try resolving by name/pattern directly for simple node strings (e.g. "gajim", "conversations", "psi-plus")
        resolveByName(rawClean)?.let { return it }

        // Ensure remaining node strings look like a valid node URI or domain (has dots or protocol) or match a client definition by name
        val isLikelyNode = rawClean.contains(".") || rawClean.contains("://") || rawClean.startsWith("http") || resolveByName(rawClean) != null
        if (!isLikelyNode) return null

        val cleanNode = rawClean.substringBefore("#").trim().lowercase()
            .removePrefix("http://").removePrefix("https://").removeSuffix("/")
        val nodeHost = cleanNode.substringBefore("/")
        val nodePath = if (cleanNode.contains("/")) cleanNode.substringAfter("/") else ""
        val hostLabels = nodeHost.split('.').filter { it.isNotBlank() }
        val pathSegments = nodePath.split('/', '-', '_').filter { it.isNotBlank() }

        val registry = synchronized(dynamicRegistry) { dynamicRegistry.toList() }

        // Pass 1: Flatten specific patterns and sort longest-first so "psi-plus" beats "psi" and "miranda-ng.org" beats "miranda"
        val candidates = registry.flatMap { def ->
            if (def.clientName.equals("InChat", ignoreCase = true) ||
                def.clientName.equals("Another IM", ignoreCase = true) ||
                def.clientName.equals("SmartNG", ignoreCase = true) ||
                def.clientName.equals("Isida bot", ignoreCase = true)
            ) {
                emptyList()
            } else {
                def.patterns.mapNotNull { pattern ->
                    val keyword = pattern.trim().lowercase()
                        .removePrefix("http://").removePrefix("https://").removeSuffix("/")
                    if (keyword.isBlank() || keyword == "bot") null else (def to keyword)
                }
            }
        }.sortedByDescending { it.second.length }

        candidates.firstOrNull { (_, keyword) ->
            uriMatchesKeyword(
                cleanNode = cleanNode,
                nodeHost = nodeHost,
                nodePath = nodePath,
                hostLabels = hostLabels,
                pathSegments = pathSegments,
                keyword = keyword
            )
        }?.let { return it.first }

        // Pass 2: Business rule fallback — any "bot" in node caps -> Jabber Bot (except SmartNG & Isida bot)
        if (hasBotKeywordInNode(rawClean)) {
            return findDefByName("Jabber Bot") ?: staticRegistry.find { it.clientName.equals("Jabber Bot", ignoreCase = true) }
        }

        return null
    }

    /**
     * Strict exact matching of software/identity name (for disco#info identity, XEP-0092 version,
     * or exact 1-on-1 resource). NEVER pass user nicknames here.
     */
    fun resolveByName(name: String): ClientDefinition? {
        val cleanName = name.trim().lowercase()
        if (cleanName.isBlank() || cleanName == "unknown" || cleanName.contains("@")) return null

        if (isInChatExact(cleanName)) {
            return findDefByName("InChat") ?: staticRegistry.find { it.clientName.equals("InChat", ignoreCase = true) }
        }
        if (isAnotherIm(cleanName)) {
            return findDefByName("Another IM") ?: staticRegistry.find { it.clientName.equals("Another IM", ignoreCase = true) }
        }
        if (isSmartNg(cleanName)) {
            return findDefByName("SmartNG") ?: staticRegistry.find { it.clientName.equals("SmartNG", ignoreCase = true) }
        }
        if (isIsidaBot(cleanName)) {
            return findDefByName("Isida bot") ?: staticRegistry.find { it.clientName.equals("Isida bot", ignoreCase = true) }
        }

        val registry = synchronized(dynamicRegistry) { dynamicRegistry.toList() }

        val matchedDef = registry.firstOrNull { def ->
            if (def.clientName.equals("InChat", ignoreCase = true) ||
                def.clientName.equals("Another IM", ignoreCase = true) ||
                def.clientName.equals("SmartNG", ignoreCase = true) ||
                def.clientName.equals("Isida bot", ignoreCase = true) ||
                def.clientName.equals("Jabber Bot", ignoreCase = true)
            ) {
                return@firstOrNull false
            }

            if (def.clientName.lowercase() == cleanName) return@firstOrNull true

            def.patterns.any { p ->
                val keyword = p.trim().lowercase().removePrefix("http://").removePrefix("https://").removeSuffix("/")
                if (keyword.isBlank() || keyword == "bot") return@any false
                cleanName == keyword || cleanName.startsWith("$keyword/") || cleanName.startsWith("$keyword ")
            }
        }
        if (matchedDef != null) return matchedDef

        // Pass 2: Substring / keyword containment matching for names/patterns with version/platform suffixes (e.g. "Cheogram Android", "blabber.im 1.0")
        val sortedRegistry = registry.filter { 
            !it.clientName.equals("InChat", ignoreCase = true) &&
            !it.clientName.equals("Another IM", ignoreCase = true) &&
            !it.clientName.equals("SmartNG", ignoreCase = true) &&
            !it.clientName.equals("Isida bot", ignoreCase = true) &&
            !it.clientName.equals("Jabber Bot", ignoreCase = true)
        }.sortedByDescending { def -> maxOf(def.clientName.length, def.patterns.maxOfOrNull { p -> p.length } ?: 0) }

        for (def in sortedRegistry) {
            val cName = def.clientName.lowercase()
            if (cleanName == cName || cleanName.startsWith("$cName/") || cleanName.startsWith("$cName ") || cleanName.contains(" $cName ") || cleanName.contains("/$cName") || cleanName.contains(cName)) {
                return def
            }
            for (p in def.patterns) {
                val kw = p.trim().lowercase().removePrefix("http://").removePrefix("https://").removeSuffix("/")
                if (kw.length >= 3 && kw != "bot" && kw != "android" && kw != "im") {
                    if (cleanName == kw || cleanName.startsWith("$kw/") || cleanName.startsWith("$kw ") || cleanName.contains(" $kw ") || cleanName.contains("/$kw") || cleanName.contains(kw)) {
                        return def
                    }
                }
            }
        }

        if (hasStandaloneBotToken(cleanName)) {
            return findDefByName("Jabber Bot") ?: staticRegistry.find { it.clientName.equals("Jabber Bot", ignoreCase = true) }
        }

        return null
    }

    /**
     * Resolves client definition strictly by priority:
     * 1. node (XEP-0115)
     * 2. 1-on-1 JID resource exact match / standalone bot token on localpart/resource
     * User nickname (`name`) is NEVER used.
     */
    fun resolve(name: String, jid: String, node: String): ClientDefinition? {
        return resolve(
            name = name,
            jid = jid,
            node = node,
            identityName = "",
            versionName = ""
        )
    }

    /**
     * Full priority chain:
     * (1) node (XEP-0115),
     * (2) disco#info identity name,
     * (3) XEP-0092 software name,
     * (4) exact 1-on-1 JID resource + standalone "bot" token in 1-on-1 localpart/resource,
     * (5) user nickname is NEVER used.
     */
    fun resolve(
        name: String,
        jid: String,
        node: String,
        identityName: String,
        versionName: String = ""
    ): ClientDefinition? {
        val cleanNode = node.trim()
        val cleanIdentity = identityName.trim()
        val cleanVersionName = versionName.trim()
        val resource = if (jid.contains("/")) jid.substringAfterLast("/").trim() else ""
        val mucJid = isMucJid(jid)

        // (1) XEP-0115 node from presence
        if (cleanNode.isNotBlank()) {
            resolveByNode(cleanNode)?.let { return it }
        }

        // (2) disco#info identity name
        if (cleanIdentity.isNotBlank()) {
            resolveByName(cleanIdentity)?.let { return it }
        }

        // (3) XEP-0092 version software name
        if (cleanVersionName.isNotBlank()) {
            resolveByName(cleanVersionName)?.let { return it }
        }

        // (4) Exact 1-on-1 JID resource (NEVER for MUC where resource == nickname)
        if (!mucJid) {
            if (resource.isNotBlank()) {
                resolveByName(resource)?.let { return it }
            }
        }

        // (5) Nickname is NEVER used.
        return null
    }

    /**
     * Attempts to resolve client by examining the resource part of a 1-on-1 JID.
     */
    fun resolveByJid(jid: String): ClientDefinition? {
        if (jid.isBlank() || isMucJid(jid)) return null
        val resource = if (jid.contains("/")) jid.substringAfterLast("/") else ""
        if (resource.isNotBlank()) {
            return resolveByName(resource)
        }
        return null
    }

    /**
     * Converts a Smack [DiscoverInfo] into a [ClientCaps], preserving identity name/type/platform
     * and falling back to generic platform icon when no specific client drawable exists.
     */
    fun fromDiscoverInfo(
        discoInfo: DiscoverInfo?,
        node: String = "",
        ver: String = "",
        hash: String = "sha-1",
        jid: String = ""
    ): ClientCaps? {
        if (discoInfo == null) return null

        val primaryIdentity = discoInfo.identities
            .firstOrNull { it.category.equals("client", ignoreCase = true) && !it.name.isNullOrBlank() }
            ?: discoInfo.identities.firstOrNull { !it.name.isNullOrBlank() }
            ?: discoInfo.identities.firstOrNull { it.category.equals("client", ignoreCase = true) }
            ?: discoInfo.identities.firstOrNull()

        val identityName = sanitizeClientField(primaryIdentity?.name, 512)
        val identityCategory = primaryIdentity?.category?.trim()?.lowercase() ?: ""
        val identityType = primaryIdentity?.type?.trim()?.lowercase() ?: ""
        val features = try {
            discoInfo.features.mapNotNull { it.`var` }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }

        if (identityName.isBlank() && identityType.isBlank() && identityCategory.isBlank() && features.isEmpty()) {
            return null
        }

        val definition = resolve(
            name = "",
            jid = jid,
            node = node,
            identityName = identityName,
            versionName = ""
        )

        val effectiveName = sanitizeClientField(definition?.clientName ?: identityName, 512)
        val effectivePlatform = definition?.platform
            ?: inferPlatformFromIdentity(identityCategory, identityType, identityName)
        val effectiveIcon = definition?.iconResId
            ?: if (effectiveName.isNotBlank()) resolveExactIconRes(effectiveName) else null

        val cleanNode = node.substringBefore("#").trim()
        val isLikelyNode = cleanNode.contains(".") || cleanNode.contains("://") || cleanNode.startsWith("http") || resolveByName(cleanNode) != null
        val resolvedNodeUri = if (isLikelyNode) cleanNode else (definition?.canonicalNodeUri ?: "")

        val caps = ClientCaps(
            clientName = effectiveName,
            version = "",
            os = "",
            platform = effectivePlatform,
            nodeUri = resolvedNodeUri,
            hash = hash.ifBlank { "sha-1" },
            ver = ver.ifBlank { PLACEHOLDER_VER },
            iconResId = effectiveIcon,
            rawNode = cleanNode,
            features = features,
            source = com.ndregil.inchat.data.model.ClientCapsSource.DISCO
        )
        return caps.takeIf { it.hasClientInfo() }
    }

    /**
     * One-time cached XEP-0030 disco#info fallback for unknown node#ver values.
     * Checks local EntityCapsManager cache first, then queries full JID once per node#ver.
     */
    suspend fun resolveUnknownNodeViaDisco(
        connection: XMPPConnection?,
        targetFullJid: String,
        node: String,
        ver: String,
        hash: String = "sha-1"
    ): ClientCaps? = withContext(Dispatchers.IO) {
        val cleanNode = node.substringBefore("#").trim()
        val cleanVer = ver.trim()
        if (cleanNode.isBlank() || targetFullJid.isBlank()) return@withContext null

        // Check verCapsCache first
        getCachedCaps(targetFullJid, cleanVer, cleanNode, hash)?.let { cached ->
            if (cached.hasClientInfo()) return@withContext cached
        }

        // Check Smack local EntityCapsManager cache without network round-trip
        try {
            val jidObj = JidCreate.from(targetFullJid.trim())
            val localByUser = EntityCapsManager.getDiscoverInfoByUser(jidObj)
            val localByNodeVer = if (localByUser == null && isValidCapsVer(cleanVer)) {
                EntityCapsManager.getDiscoveryInfoByNodeVer("$cleanNode#$cleanVer")
            } else null
            fromDiscoverInfo(localByUser ?: localByNodeVer, cleanNode, cleanVer, hash, targetFullJid)?.let { caps ->
                putCachedCaps(targetFullJid, caps)
                return@withContext caps
            }
        } catch (_: Exception) {}

        if (connection == null || !connection.isAuthenticated) return@withContext null

        val queryKey = buildNodeVerKey(cleanNode, cleanVer, hash) ?: "$cleanNode#${targetFullJid.trim().lowercase()}"
        if (!markAsQueried(queryKey)) {
            return@withContext null
        }

        discoFallbackSemaphore.withPermit {
            try {
                val jidObj = JidCreate.from(targetFullJid.trim())
                val sdm = ServiceDiscoveryManager.getInstanceFor(connection)
                val queryNode = if (isValidCapsVer(cleanVer)) "$cleanNode#$cleanVer" else cleanNode
                val info = withTimeoutOrNull(4_500L) {
                    try {
                        sdm.discoverInfo(jidObj, queryNode)
                    } catch (_: Exception) {
                        if (jidObj.hasResource()) {
                            try { sdm.discoverInfo(jidObj) } catch (_: Exception) { null }
                        } else null
                    }
                }
                val resolved = fromDiscoverInfo(info, cleanNode, cleanVer, hash, targetFullJid)
                if (resolved != null) {
                    putCachedCaps(targetFullJid, resolved)
                }
                resolved
            } catch (e: Exception) {
                Log.d(TAG, "Disco#info fallback untuk node tidak dikenal $cleanNode ($targetFullJid) gagal: ${e.message}")
                null
            }
        }
    }

    fun getRegistry(): List<ClientDefinition> = synchronized(dynamicRegistry) { dynamicRegistry.toList() }
}

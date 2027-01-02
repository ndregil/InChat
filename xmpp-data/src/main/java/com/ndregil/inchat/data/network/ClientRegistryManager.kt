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
import kotlinx.coroutines.CompletableDeferred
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
import org.jivesoftware.smackx.iqversion.packet.Version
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
    private const val DISCO_FAILURE_COOLDOWN_MS = 60_000L
    private const val MAX_NODE_MEMO_SIZE = 512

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
            override fun inferPlatformFromResource(jid: String): ClientPlatform = this@ClientRegistryManager.inferPlatformFromResource(jid)
            override fun isKnownNodeOrName(node: String): Boolean = this@ClientRegistryManager.isKnownNodeOrName(node)
        }
    }

    private data class CachedCapsEntry(
        val caps: ClientCaps,
        val updatedTimestamp: Long
    )

    private data class MemoizedDef(val def: ClientDefinition?)

    private data class IndexedNodePattern(
        val def: ClientDefinition,
        val keyword: String,
        val hasSlash: Boolean,
        val kwHost: String,
        val kwPath: String,
        val endsWithDot: Boolean,
        val barePrefix: String,
        val hasDot: Boolean,
        val kwLabels: List<String>,
        val boundaryRegex: Regex?
    )

    private data class IndexedDefTokens(
        val def: ClientDefinition,
        val nameLower: String,
        val maxPatternLength: Int,
        val longNodeKeywords: List<String>,
        val exactKeywords: List<String>,
        val subNameKeywords: List<String>
    )

    private class RegistryIndex(definitions: List<ClientDefinition>) {
        val snapshot: List<ClientDefinition> = definitions.toList()
        val byNameLower: Map<String, ClientDefinition>
        val exactPatternMap: Map<String, ClientDefinition>
        val sortedNodePatterns: List<IndexedNodePattern>
        val sortedDefsForNodeSubstring: List<IndexedDefTokens>
        val sortedDefsForNameMatch: List<IndexedDefTokens>

        init {
            val nodePriorityExcluded = setOf("inchat", "another im", "smartng", "isida bot")
            val substringPriorityExcluded = setOf("inchat", "another im", "smartng", "isida bot", "jabber bot")
            val nameMap = HashMap<String, ClientDefinition>(definitions.size * 2)
            val patternMap = HashMap<String, ClientDefinition>(definitions.size * 4)
            val nodePatterns = ArrayList<IndexedNodePattern>(definitions.size * 3)
            val tokensList = ArrayList<IndexedDefTokens>(definitions.size)

            for (def in definitions) {
                val cNameLower = def.clientName.lowercase()
                nameMap.putIfAbsent(cNameLower, def)

                val cleanedPatterns = def.patterns.mapNotNull { raw ->
                    val kw = raw.trim().lowercase()
                        .removePrefix("http://").removePrefix("https://").removeSuffix("/")
                    if (kw.isBlank() || kw == "bot") null else kw
                }

                if (cNameLower !in nodePriorityExcluded) {
                    for (kw in cleanedPatterns) {
                        val hasSlash = kw.contains("/")
                        val endsWithDot = !hasSlash && kw.endsWith(".")
                        val hasDot = !hasSlash && !endsWithDot && kw.contains(".")
                        val boundaryRegex = if (!hasSlash && !endsWithDot && !hasDot) {
                            Regex("(^|[./\\-_])${Regex.escape(kw)}($|[./\\-_])")
                        } else null

                        nodePatterns.add(
                            IndexedNodePattern(
                                def = def,
                                keyword = kw,
                                hasSlash = hasSlash,
                                kwHost = if (hasSlash) kw.substringBefore("/") else "",
                                kwPath = if (hasSlash) kw.substringAfter("/") else "",
                                endsWithDot = endsWithDot,
                                barePrefix = if (endsWithDot) kw.removeSuffix(".") else "",
                                hasDot = hasDot,
                                kwLabels = if (hasDot) kw.split('.').filter { it.isNotBlank() } else emptyList(),
                                boundaryRegex = boundaryRegex
                            )
                        )
                    }
                }

                if (cNameLower !in substringPriorityExcluded) {
                    patternMap.putIfAbsent(cNameLower, def)
                    for (kw in cleanedPatterns) {
                        patternMap.putIfAbsent(kw, def)
                    }
                    val maxPatLen = maxOf(cNameLower.length, def.patterns.maxOfOrNull { it.length } ?: 0)
                    tokensList.add(
                        IndexedDefTokens(
                            def = def,
                            nameLower = cNameLower,
                            maxPatternLength = maxPatLen,
                            longNodeKeywords = cleanedPatterns.filter {
                                it.length >= 4 && it != "android" && it != "server" && it != "desktop" && it != "client" && it != "mobile"
                            },
                            exactKeywords = cleanedPatterns,
                            subNameKeywords = cleanedPatterns.filter {
                                it.length >= 3 && it != "bot" && it != "android" && it != "im"
                            }
                        )
                    )
                }
            }

            byNameLower = nameMap
            exactPatternMap = patternMap
            sortedNodePatterns = nodePatterns.sortedByDescending { it.keyword.length }
            val sortedTokens = tokensList.sortedByDescending { it.maxPatternLength }
            sortedDefsForNodeSubstring = sortedTokens
            sortedDefsForNameMatch = sortedTokens
        }
    }

    // Full JID (or bare 1-on-1 JID) -> CachedCapsEntry
    private val globalCapsCache = ConcurrentHashMap<String, CachedCapsEntry>()

    // node#ver#hash -> ClientCaps (XEP-0115 verified caps key)
    private val verCapsCache = ConcurrentHashMap<String, ClientCaps>()

    // One-time / coalesced disco#info & peer capability query tracking
    private val queriedVersions = ConcurrentHashMap.newKeySet<String>()
    private val inFlightDiscoQueries = ConcurrentHashMap<String, CompletableDeferred<ClientCaps?>>()
    private val inFlightPeerQueries = ConcurrentHashMap<String, CompletableDeferred<ClientCaps?>>()
    private val failedDiscoCooldown = ConcurrentHashMap<String, Long>()
    private val failedAutoProbeCooldown = ConcurrentHashMap<String, Long>()

    // O(1) node resolution memoization cache & dynamic icon resource cache
    private val nodeLookupMemo = ConcurrentHashMap<String, MemoizedDef>()
    private val dynamicIconCache = ConcurrentHashMap<String, Int>()

    private const val MAX_IN_FLIGHT_AUTO_PROBES = 24
    private val discoFallbackSemaphore = Semaphore(3)

    private val STANDALONE_BOT_REGEX = Regex("(?i)(?:^|[^a-z0-9])bot(?:$|[^a-z0-9])")
    private val ISIDA_BOT_REGEX = Regex("(?i)(?:^|[^a-z0-9])isida(?:-bot)?(?:$|[^a-z0-9])")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val tokenBoundaryRegexCache = ConcurrentHashMap<String, Regex>()
    private val C_TAG_REGEX = Regex("""<c\b[^>]*xmlns=["']http://jabber\.org/protocol/caps["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val NODE_ATTR_REGEX = Regex("""\bnode=["']([^"']+)["']""")
    private val VER_ATTR_REGEX = Regex("""\bver=["']([^"']+)["']""")
    private val HASH_ATTR_REGEX = Regex("""\bhash=["']([^"']+)["']""")

    private fun hasWordToken(text: String, token: String): Boolean {
        if (text.isEmpty() || token.isEmpty()) return false
        val regex = tokenBoundaryRegexCache.getOrPut(token) {
            Regex("(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])")
        }
        return regex.containsMatchIn(text)
    }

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
        "blabber.im" to R.drawable.ic_client_blabber,
        "blabber-im" to R.drawable.ic_client_blabber,
        "blabberim" to R.drawable.ic_client_blabber,
        "cheogram" to R.drawable.ic_client_cheogram,
        "cheogram android" to R.drawable.ic_client_cheogram,
        "cheogram-android" to R.drawable.ic_client_cheogram,
        "cheogram.com" to R.drawable.ic_client_cheogram,
        "cheogram.im" to R.drawable.ic_client_cheogram,
        "conversations.im" to R.drawable.ic_client_conversations,
        "monocles.chat" to R.drawable.ic_client_monocles,
        "monocles chat" to R.drawable.ic_client_monocles,
        "dino.im" to R.drawable.ic_client_dino,
        "gajim.org" to R.drawable.ic_client_gajim,
        "yaxim.org" to R.drawable.ic_client_yaxim,
        "movim.eu" to R.drawable.ic_client_movim,
        "monal.im" to R.drawable.ic_client_monal,
        "profanity.im" to R.drawable.ic_client_profanity,
        "beagleim.org" to R.drawable.ic_client_beagleim,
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
                        val mergedPatterns = if (staticMatch != null) {
                            (patterns + staticMatch.patterns).distinctBy { it.lowercase() }
                        } else {
                            patterns
                        }
                        val iconRes = staticMatch?.iconResId ?: resolveIconRes(clientName, context)
                        val canonicalUri = staticMatch?.canonicalNodeUri ?: when {
                            mergedPatterns.any { it.startsWith("http://") || it.startsWith("https://") } ->
                                mergedPatterns.first { it.startsWith("http://") || it.startsWith("https://") }
                            mergedPatterns.any { it.contains(".") } ->
                                "http://" + mergedPatterns.first { it.contains(".") }
                            else ->
                                "http://${mergedPatterns.first()}"
                        }

                        loadedClients.add(
                            ClientDefinition(
                                patterns = mergedPatterns,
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
                    registryIndex = RegistryIndex(dynamicRegistry)
                }
                nodeLookupMemo.clear()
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
                    val rawKey = entity.jid.trim().lowercase()
                    val jidPart = if (rawKey.contains("||")) rawKey.substringAfter("||") else rawKey
                    if (jidPart.isBlank() || isBareMucRoomJid(jidPart)) return@forEach

                    val hasNodeOrVer = entity.rawNode.isNotBlank() ||
                        (entity.ver.isNotBlank() && entity.ver != PLACEHOLDER_VER)
                    val isVersionExpired = (now - entity.updatedTimestamp) > VERSION_TTL_MS

                    // If entry has ONLY XEP-0092 data (no node/ver) and TTL expired, skip/delete
                    if (!hasNodeOrVer && isVersionExpired) {
                        try { dao.deleteCapability(rawKey) } catch (_: Exception) {}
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
                        jid = jidPart,
                        node = effectiveNode,
                        identityName = sanitizedName,
                        versionName = sanitizedSoftware
                    )
                    val resolvedIcon = resolvedDef?.iconResId
                        ?: resolveExactIconRes(sanitizedName)
                        ?: if (sanitizedSoftware.isNotBlank()) resolveExactIconRes(sanitizedSoftware) else null
                    val resolvedPlatform = resolvedDef?.platform?.takeIf { it != ClientPlatform.UNKNOWN }
                        ?: entity.platform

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
                        globalCapsCache[rawKey] = CachedCapsEntry(caps, entity.updatedTimestamp)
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

    private fun scopedCapsKey(jid: String, accountJid: String? = null): String {
        val cleanJid = jid.trim().lowercase()
        val cleanAcct = accountJid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
        return if (cleanAcct.isNotBlank() && cleanJid.isNotBlank()) "$cleanAcct||$cleanJid" else cleanJid
    }

    fun getCachedCaps(
        jid: String,
        ver: String?,
        node: String?,
        hash: String? = null,
        accountJid: String? = null
    ): ClientCaps? {
        val cleanNode = node?.substringBefore("#")?.trim()?.lowercase()?.removeSuffix("/") ?: ""
        val cleanVer = ver?.trim() ?: ""

        // 1. Check account-scoped (or unscoped when accountJid is blank) JID cache first
        val cleanJid = jid.trim().lowercase()
        val cacheKey = scopedCapsKey(cleanJid, accountJid)
        if (cleanJid.isNotBlank() && !isBareMucRoomJid(cleanJid)) {
            val entry = globalCapsCache[cacheKey]
            if (entry != null) {
                val entryNode = entry.caps.rawNode.substringBefore("#").trim().lowercase().removeSuffix("/")
                val nodeMatches = cleanNode.isBlank() || entryNode.isBlank() || entryNode == cleanNode
                val verMatches = !isValidCapsVer(cleanVer) || !isValidCapsVer(entry.caps.ver) || entry.caps.ver == cleanVer
                if (nodeMatches && verMatches) {
                    val hasNodeOrVer = entry.caps.rawNode.isNotBlank() || isValidCapsVer(entry.caps.ver)
                    val isExpired = (System.currentTimeMillis() - entry.updatedTimestamp) > VERSION_TTL_MS
                    if (!hasNodeOrVer && isExpired) {
                        globalCapsCache.remove(cacheKey)
                    } else {
                        return applyVersionTtl(entry)
                    }
                }
            }
        }

        // 2. Fallback to canonical XEP-0115 cache: node#ver#hash (shared across occupants/rooms)
        buildNodeVerKey(cleanNode, cleanVer, hash)?.let { key ->
            verCapsCache[key]?.let { return it }
            if (hash.isNullOrBlank()) {
                val prefix = "$cleanNode#$cleanVer#"
                verCapsCache.entries.firstOrNull { it.key.startsWith(prefix) }?.value?.let { return it }
            }
        }
        return null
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

    fun invalidateJidIfCapsChanged(
        jid: String,
        newNode: String,
        newVer: String,
        accountJid: String? = null
    ) {
        val cleanJid = jid.trim().lowercase()
        if (cleanJid.isBlank() || isBareMucRoomJid(cleanJid)) return
        val cacheKey = scopedCapsKey(cleanJid, accountJid)
        val existing = globalCapsCache[cacheKey] ?: return

        val oldNode = existing.caps.rawNode.substringBefore("#").trim().lowercase().removeSuffix("/")
        val cleanNewNode = newNode.substringBefore("#").trim().lowercase().removeSuffix("/")
        val cleanNewVer = newVer.trim()

        val nodeChanged = cleanNewNode.isNotBlank() && oldNode.isNotBlank() && cleanNewNode != oldNode
        val verChanged = isValidCapsVer(cleanNewVer) && isValidCapsVer(existing.caps.ver) && cleanNewVer != existing.caps.ver
        if (nodeChanged || verChanged) {
            globalCapsCache.remove(cacheKey)
            val dao = capabilityDao
            val scope = persistenceScope
            if (dao != null && scope != null) {
                scope.launch(Dispatchers.IO) {
                    try {
                        dao.deleteCapability(cacheKey)
                    } catch (e: Exception) {
                        Log.w(TAG, "Gagal menghapus caps usang untuk $cacheKey: ${e.message}")
                    }
                }
            }
        }
    }

    private fun hasMeaningfulCapsChange(prev: ClientCaps?, next: ClientCaps): Boolean {
        if (prev == null) return true
        return prev.clientName != next.clientName ||
            prev.softwareName != next.softwareName ||
            prev.version != next.version ||
            prev.os != next.os ||
            prev.platform != next.platform ||
            prev.iconResId != next.iconResId ||
            prev.rawNode != next.rawNode ||
            prev.ver != next.ver ||
            prev.source != next.source ||
            prev.features != next.features
    }

    fun putCachedCaps(jid: String, caps: ClientCaps, accountJid: String? = null) {
        if (!caps.hasClientInfo()) return
        val now = System.currentTimeMillis()
        val cleanJid = jid.trim().lowercase()
        val cacheKey = scopedCapsKey(cleanJid, accountJid)
        val isVersion = caps.source == ClientCapsSource.VERSION
        val sanitizedClientName = sanitizeClientField(caps.clientName, 512)
        val resolvedIconRes = caps.iconResId
            ?: if (sanitizedClientName.isNotBlank()) resolveExactIconRes(sanitizedClientName) else null
        val sanitizedCaps = caps.copy(
            clientName = sanitizedClientName,
            softwareName = if (isVersion) sanitizeClientField(caps.softwareName, 512) else "",
            version = if (isVersion) sanitizeClientField(caps.version, 512) else "",
            os = if (isVersion) sanitizeClientField(caps.os, 512) else "",
            iconResId = resolvedIconRes
        )

        var anyChanged = false

        if (cleanJid.isNotBlank() && !isBareMucRoomJid(cleanJid)) {
            val prevEntry = globalCapsCache[cacheKey]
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
                val mergedClientName = sanitizedCaps.clientName.ifBlank { prev.clientName }
                val mergedIcon = sanitizedCaps.iconResId
                    ?: prev.iconResId
                    ?: if (mergedClientName.isNotBlank()) resolveExactIconRes(mergedClientName) else null
                sanitizedCaps.copy(
                    clientName = mergedClientName,
                    softwareName = mergedSoftwareName,
                    version = mergedVersion,
                    os = mergedOs,
                    platform = if (sanitizedCaps.platform != ClientPlatform.UNKNOWN) sanitizedCaps.platform else prev.platform,
                    nodeUri = sanitizedCaps.nodeUri.ifBlank { prev.nodeUri },
                    rawNode = sanitizedCaps.rawNode.ifBlank { prev.rawNode },
                    hash = sanitizedCaps.hash.ifBlank { prev.hash },
                    ver = if (isValidCapsVer(sanitizedCaps.ver)) sanitizedCaps.ver else prev.ver,
                    iconResId = mergedIcon,
                    features = if (sanitizedCaps.features.isNotEmpty()) sanitizedCaps.features else prev.features,
                    source = mergedSource
                )
            } else {
                sanitizedCaps
            }

            if (hasMeaningfulCapsChange(prev, merged)) {
                anyChanged = true
            }
            globalCapsCache[cacheKey] = CachedCapsEntry(merged, entryTimestamp)

            val dao = capabilityDao
            val scope = persistenceScope
            if (dao != null && scope != null && anyChanged) {
                scope.launch(Dispatchers.IO) {
                    try {
                        dao.insertCapability(
                            ClientCapabilityEntity(
                                jid = cacheKey,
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
                        Log.w(TAG, "Gagal menyimpan client_capabilities untuk $cacheKey: ${e.message}")
                    }
                }
            }
        }

        val effectiveNode = sanitizedCaps.rawNode.ifBlank { sanitizedCaps.nodeUri }
        buildNodeVerKey(effectiveNode, sanitizedCaps.ver, sanitizedCaps.hash)?.let { key ->
            val canonicalVerCaps = if (isVersion) {
                sanitizedCaps.copy(
                    softwareName = "",
                    version = "",
                    os = "",
                    source = ClientCapsSource.DISCO
                )
            } else {
                sanitizedCaps
            }
            val prevVerCaps = verCapsCache[key]
            val shouldUpdateVer = prevVerCaps == null ||
                (canonicalVerCaps.source == ClientCapsSource.DISCO && prevVerCaps.source != ClientCapsSource.DISCO) ||
                (canonicalVerCaps.iconResId != null && prevVerCaps.iconResId == null) ||
                (canonicalVerCaps.features.size > prevVerCaps.features.size)
            if (shouldUpdateVer && hasMeaningfulCapsChange(prevVerCaps, canonicalVerCaps)) {
                verCapsCache[key] = canonicalVerCaps
                anyChanged = true
            }
            queriedVersions.add(key)
            failedDiscoCooldown.remove(key)
        }
        if (anyChanged) {
            _capsRevision.value += 1
        }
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
        inFlightDiscoQueries.clear()
        inFlightPeerQueries.clear()
        failedDiscoCooldown.clear()
        failedAutoProbeCooldown.clear()
        nodeLookupMemo.clear()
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
            patterns = listOf("gajim.org", "http://gajim.org", "https://gajim.org", "org.gajim.Gajim", "gajim"),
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
            patterns = listOf("http://conversations.im", "https://conversations.im", "conversations.im", "eu.siacs.conversations", "conversations"),
            clientName = "Conversations",
            canonicalNodeUri = "http://conversations.im",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_conversations,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("https://blabber.im/caps", "http://blabber.im", "blabber.im", "de.pixart.messenger", "pixart.messenger", "blabber"),
            clientName = "Blabber",
            canonicalNodeUri = "http://blabber.im",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_blabber,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("http://monocles.chat", "https://monocles.chat", "monocles.chat", "de.monocles.chat", "monocles"),
            clientName = "Monocles",
            canonicalNodeUri = "http://monocles.chat",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_monocles,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("https://cheogram.com/caps", "http://cheogram.com/caps", "https://cheogram.com", "http://cheogram.com", "cheogram.com", "com.cheogram.android", "cheogram-android", "cheogram android", "cheogram"),
            clientName = "Cheogram",
            canonicalNodeUri = "https://cheogram.com/caps",
            platform = ClientPlatform.ANDROID,
            iconResId = R.drawable.ic_client_cheogram,
            defaultVersion = "Android",
            defaultOs = "Android"
        ),
        ClientDefinition(
            patterns = listOf("http://movim.eu", "https://movim.eu", "movim.eu", "movim"),
            clientName = "Movim",
            canonicalNodeUri = "http://movim.eu",
            platform = ClientPlatform.WEB,
            iconResId = R.drawable.ic_client_movim,
            defaultVersion = "Web",
            defaultOs = "Cloud"
        ),
        ClientDefinition(
            patterns = listOf("http://monal.im", "https://monal-im.org", "monal.im", "monal-im.org", "monal"),
            clientName = "Monal IM",
            canonicalNodeUri = "http://monal.im",
            platform = ClientPlatform.IOS,
            iconResId = R.drawable.ic_client_monal,
            defaultVersion = "iOS",
            defaultOs = "iOS"
        ),
        ClientDefinition(
            patterns = listOf("http://poez.io", "https://poez.io", "poez.io", "poezio"),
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
            patterns = listOf("http://yaxim.org", "yaxim.org", "org.yaxim.androidclient", "yaxim"),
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
            patterns = listOf("http://dino.im", "https://dino.im", "dino.im", "im.dino", "dino"),
            clientName = "Dino",
            canonicalNodeUri = "http://dino.im",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_dino,
            defaultVersion = "Desktop",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("http://profanity.im", "https://profanity.im", "profanity.im", "profanity"),
            clientName = "Profanity",
            canonicalNodeUri = "http://profanity.im",
            platform = ClientPlatform.DESKTOP,
            iconResId = R.drawable.ic_client_profanity,
            defaultVersion = "Console",
            defaultOs = "Linux"
        ),
        ClientDefinition(
            patterns = listOf("http://beagleim.org", "https://beagleim.org", "beagleim.org", "tigase.org/beagle", "beagleim"),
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

    @Volatile
    private var registryIndex: RegistryIndex = RegistryIndex(dynamicRegistry)

    fun isKnownNodeOrName(node: String): Boolean {
        val clean = node.trim().lowercase().removePrefix("http://").removePrefix("https://").removeSuffix("/")
        if (clean.isEmpty()) return false
        return registryIndex.exactPatternMap.containsKey(clean) ||
            isInChatExact(node) ||
            isInChatNode(node)
    }

    fun resolveExactIconRes(clientName: String): Int? = resolveIconRes(clientName, appContext)

    private fun resolveIconRes(clientName: String, context: Context?): Int? {
        val clean = WHITESPACE_REGEX.replace(clientName.trim().lowercase(), " ")
        if (clean.isEmpty()) return null
        EXACT_ICON_MAP[clean]?.let { return it }

        // Token boundary fallback across known client icons (never infer Jabber Bot from client name)
        val tokenFallback = when {
            hasWordToken(clean, "inchat") -> R.drawable.ic_client_inchat
            hasWordToken(clean, "another im") || hasWordToken(clean, "anotherim") || hasWordToken(clean, "conversations-classic") -> R.drawable.ic_client_anotherim
            hasWordToken(clean, "smartng") || hasWordToken(clean, "smart-ng") -> R.drawable.ic_client_smartng
            isIsidaBot(clean) -> R.drawable.ic_client_isida_bot
            hasWordToken(clean, "conversations") -> R.drawable.ic_client_conversations
            hasWordToken(clean, "cheogram") -> R.drawable.ic_client_cheogram
            hasWordToken(clean, "blabber") || hasWordToken(clean, "pixart.messenger") -> R.drawable.ic_client_blabber
            hasWordToken(clean, "monocles") -> R.drawable.ic_client_monocles
            hasWordToken(clean, "gajim") -> R.drawable.ic_client_gajim
            hasWordToken(clean, "dino") -> R.drawable.ic_client_dino
            hasWordToken(clean, "psi+") || hasWordToken(clean, "psi-plus") || hasWordToken(clean, "psi plus") -> R.drawable.ic_client_psi_plus
            hasWordToken(clean, "psi") -> R.drawable.ic_client_psi
            hasWordToken(clean, "monal") -> R.drawable.ic_client_monal
            hasWordToken(clean, "yaxim") -> R.drawable.ic_client_yaxim
            hasWordToken(clean, "movim") -> R.drawable.ic_client_movim
            hasWordToken(clean, "poezio") || hasWordToken(clean, "poez.io") -> R.drawable.ic_client_poezio
            hasWordToken(clean, "pidgin") || hasWordToken(clean, "gaim") -> R.drawable.ic_client_pidgin
            hasWordToken(clean, "profanity") -> R.drawable.ic_client_profanity
            hasWordToken(clean, "tkabber") -> R.drawable.ic_client_tkabber
            hasWordToken(clean, "beagleim") || hasWordToken(clean, "beagle") -> R.drawable.ic_client_beagleim
            hasWordToken(clean, "mcabber") -> R.drawable.ic_client_mcabber
            hasWordToken(clean, "slixmpp") -> R.drawable.ic_client_slixmpp
            hasWordToken(clean, "c0nnect") || hasWordToken(clean, "c0nnectpro") -> R.drawable.ic_client_c0nnect
            hasWordToken(clean, "bombusmod-qd") || hasWordToken(clean, "bombus-qd") -> R.drawable.ic_client_bombus_qd
            hasWordToken(clean, "bombusmod") -> R.drawable.ic_client_bombusmod
            hasWordToken(clean, "bombus") -> R.drawable.ic_client_bombus
            hasWordToken(clean, "miranda ng") || hasWordToken(clean, "miranda-ng") -> R.drawable.ic_client_miranda_ng
            hasWordToken(clean, "miranda") -> R.drawable.ic_client_miranda
            hasWordToken(clean, "qip") -> R.drawable.ic_client_qip
            hasWordToken(clean, "kopete") -> R.drawable.ic_client_kopete
            hasWordToken(clean, "jtalk") -> R.drawable.ic_client_jtalk
            hasWordToken(clean, "jimm") -> R.drawable.ic_client_jimm
            hasWordToken(clean, "pyicq") || hasWordToken(clean, "pyicqt") || hasWordToken(clean, "pyicq-t") -> R.drawable.ic_client_pyicq
            hasWordToken(clean, "ya.online") || hasWordToken(clean, "yandex") -> R.drawable.ic_client_ya_online
            hasWordToken(clean, "twitter") -> R.drawable.ic_client_twitter
            hasWordToken(clean, "rss bot") || hasWordToken(clean, "jabrss") -> R.drawable.ic_client_rss_bot
            hasWordToken(clean, "google talk") || clean == "google" -> R.drawable.ic_client_google
            hasWordToken(clean, "archon") -> R.drawable.ic_client_archon
            else -> null
        }
        if (tokenFallback != null) return tokenFallback

        if (context != null) {
            val normalizedStem = when (clean) {
                "c0nnectpro" -> "c0nnect"
                "jimm aspro" -> "jimm"
                "monal im" -> "monal"
                "isida-bot", "isida bot" -> "isida_bot"
                "rss bot" -> "rss_bot"
                "jabber bot" -> "jabber_bot"
                else -> clean.replace(" ", "_").replace("+", "_plus").replace("-", "_").replace(".", "_")
            }
            val iconName = "ic_client_$normalizedStem"
            val cachedId = dynamicIconCache[iconName]
            if (cachedId != null) return if (cachedId == 0) null else cachedId
            val resId = context.resources.getIdentifier(iconName, "drawable", context.packageName)
            dynamicIconCache[iconName] = resId
            if (resId != 0) return resId
        }
        return null
    }

    fun inferPlatformFromIdentity(
        category: String = "",
        type: String = "",
        softwareName: String = ""
    ): ClientPlatform = inferPlatformFromIdentity(category, type, softwareName, os = "")

    fun inferPlatformFromIdentity(
        category: String = "",
        type: String = "",
        softwareName: String = "",
        os: String = ""
    ): ClientPlatform {
        val cat = category.trim().lowercase()
        val t = type.trim().lowercase()
        val name = softwareName.trim().lowercase()
        val cleanOs = os.trim().lowercase()
        val combinedSignal = "$name $cleanOs".trim()

        return when {
            t == "bot" || cat == "bot" || cat == "automation" -> ClientPlatform.BOT
            t == "web" -> ClientPlatform.WEB
            t == "phone" || t == "handheld" || t == "mobile" || t == "tablet" -> {
                if (hasIosToken(combinedSignal) || combinedSignal.contains("iphone") || combinedSignal.contains("ipad") || combinedSignal.contains("monal") || combinedSignal.contains("siskin")) {
                    ClientPlatform.IOS
                } else {
                    ClientPlatform.ANDROID
                }
            }
            t == "pc" || t == "console" || t == "desktop" -> ClientPlatform.DESKTOP
            combinedSignal.isNotBlank() -> determinePlatformOrUnknown(combinedSignal)
            else -> ClientPlatform.UNKNOWN
        }
    }

    private fun hasIosToken(signal: String): Boolean {
        if (signal.isBlank()) return false
        return Regex("(?<![a-z0-9])(ios|iphone|ipad|ipados)(?![a-z0-9])").containsMatchIn(signal)
    }

    private fun determinePlatformOrUnknown(signal: String): ClientPlatform {
        val n = signal.lowercase().trim()
        if (n.isBlank()) return ClientPlatform.UNKNOWN
        return when {
            n.contains("android") || n.contains("lineage") || n.contains("graphene") || n.contains("calyx") ||
                n.contains("cheogram") || n.contains("conversations") || n.contains("inchat") || n.contains("another im") ||
                n.contains("blabber") || n.contains("monocles") || n.contains("yaxim") || n.contains("snikket") ||
                n.contains("xabber") || n.contains("moxxy") -> ClientPlatform.ANDROID
            n.contains("macos") || n.contains("mac os") || n.contains("os x") || n.contains("darwin") ||
                n.contains("windows") || n.contains("win32") || n.contains("win64") ||
                n.contains("linux") || n.contains("ubuntu") || n.contains("debian") || n.contains("fedora") ||
                n.contains("freebsd") || n.contains("openbsd") || n.contains("netbsd") ||
                n.contains("desktop") || n.contains("gnome") || n.contains("kde") ||
                Regex("(?<![a-z0-9])(pc|x11|wayland|console|mac)(?![a-z0-9])").containsMatchIn(n) -> ClientPlatform.DESKTOP
            hasIosToken(n) || n.contains("monal") || n.contains("siskin") || n.contains("chatsecure") -> ClientPlatform.IOS
            n.contains("movim") || n.contains("converse") || n.contains("jsxc") || n.contains("kaiwa") ||
                Regex("(?<![a-z0-9])(web|browser)(?![a-z0-9])").containsMatchIn(n) -> ClientPlatform.WEB
            else -> ClientPlatform.UNKNOWN
        }
    }

    fun inferPlatformFromResource(jid: String): ClientPlatform {
        if (jid.isBlank() || isMucJid(jid)) return ClientPlatform.UNKNOWN
        val resource = if (jid.contains("/")) jid.substringAfterLast("/").trim().lowercase() else ""
        if (resource.isBlank()) return ClientPlatform.UNKNOWN
        return when {
            hasIosToken(resource) -> ClientPlatform.IOS
            Regex("(?<![a-z0-9])(android|phone|mobile|handheld|tablet)(?![a-z0-9])").containsMatchIn(resource) -> ClientPlatform.ANDROID
            Regex("(?<![a-z0-9])(desktop|pc|computer|laptop|workstation|linux|ubuntu|debian|fedora|arch|windows|win32|win64|macos|macbook|mac|darwin|console|x11|wayland)(?![a-z0-9])").containsMatchIn(resource) -> ClientPlatform.DESKTOP
            Regex("(?<![a-z0-9])(web|browser)(?![a-z0-9])").containsMatchIn(resource) -> ClientPlatform.WEB
            else -> determinePlatformOrUnknown(resource)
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
                            val nodeMatch = NODE_ATTR_REGEX.find(xml)?.groupValues?.get(1)
                            val verMatch = VER_ATTR_REGEX.find(xml)?.groupValues?.get(1)
                            val hashMatch = HASH_ATTR_REGEX.find(xml)?.groupValues?.get(1)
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
                C_TAG_REGEX.findAll(xml).forEach { match ->
                    val tag = match.value
                    val nodeMatch = NODE_ATTR_REGEX.find(tag)?.groupValues?.get(1)
                    val verMatch = VER_ATTR_REGEX.find(tag)?.groupValues?.get(1)
                    val hashMatch = HASH_ATTR_REGEX.find(tag)?.groupValues?.get(1)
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
        return clean.contains("isida-bot") || ISIDA_BOT_REGEX.containsMatchIn(clean)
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
        return registryIndex.byNameLower[cleanTarget]
            ?: staticRegistry.firstOrNull { it.clientName.lowercase() == cleanTarget }
    }

    private fun uriMatchesIndexedPattern(
        cleanNode: String,
        nodeHost: String,
        nodePath: String,
        hostLabels: List<String>,
        pathSegments: List<String>,
        indexed: IndexedNodePattern
    ): Boolean {
        val keyword = indexed.keyword
        if (keyword.isBlank()) return false

        // 1. Keyword with path component (e.g. "jtalk.ustyugov.net/caps", "voffk.org.ru/bombus")
        if (indexed.hasSlash) {
            if (cleanNode == keyword || cleanNode.startsWith("$keyword/")) return true
            val hostMatch = nodeHost == indexed.kwHost || nodeHost.endsWith(".${indexed.kwHost}")
            val pathMatch = nodePath == indexed.kwPath || nodePath.startsWith("${indexed.kwPath}/")
            return hostMatch && pathMatch
        }

        // 2. Trailing-dot host prefix pattern (e.g. "gaim.")
        if (indexed.endsWithDot) {
            return hostLabels.firstOrNull() == indexed.barePrefix || nodeHost.startsWith(keyword)
        }

        // 3. Domain / multi-label host keyword (e.g. "psi-im.org", "gajim.org", "miranda-ng.org")
        if (indexed.hasDot) {
            if (nodeHost == keyword || nodeHost.endsWith(".$keyword") || cleanNode.startsWith("$keyword/")) {
                return true
            }
            val kwLabels = indexed.kwLabels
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
        return indexed.boundaryRegex?.containsMatchIn(cleanNode) == true
    }

    /**
     * URI host/path-aware matching of an XEP-0115 node against pre-indexed registry patterns,
     * choosing the longest (most specific) pattern match first and memoizing by normalized node string.
     * InChat, Another IM, SmartNG, and Isida bot are checked first.
     */
    fun resolveByNode(node: String): ClientDefinition? {
        val rawClean = node.trim()
        if (rawClean.isBlank()) return null

        val memoKey = rawClean.substringBefore("#").trim().lowercase()
        nodeLookupMemo[memoKey]?.let { return it.def }

        val resolved = resolveByNodeUncached(rawClean)
        if (nodeLookupMemo.size < MAX_NODE_MEMO_SIZE) {
            nodeLookupMemo.putIfAbsent(memoKey, MemoizedDef(resolved))
        }
        return resolved
    }

    private fun resolveByNodeUncached(rawClean: String): ClientDefinition? {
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

        // Ensure remaining node strings look like a valid node URI or domain (has dots or protocol)
        val isLikelyNode = rawClean.contains(".") || rawClean.contains("://") || rawClean.startsWith("http")
        if (!isLikelyNode) {
            // Still classify bare caps node containing "bot" (except isida-bot/smartng/inchat/anotherim) as Jabber Bot
            if (hasBotKeywordInNode(rawClean)) {
                return findDefByName("Jabber Bot") ?: staticRegistry.find { it.clientName.equals("Jabber Bot", ignoreCase = true) }
            }
            return null
        }

        val cleanNode = rawClean.substringBefore("#").trim().lowercase()
            .removePrefix("http://").removePrefix("https://").removeSuffix("/")
        val nodeHost = cleanNode.substringBefore("/")
        val nodePath = if (cleanNode.contains("/")) cleanNode.substringAfter("/") else ""
        val hostLabels = nodeHost.split('.').filter { it.isNotBlank() }
        val pathSegments = nodePath.split('/', '-', '_').filter { it.isNotBlank() }

        val idx = registryIndex

        // Pass 1: Pre-sorted longest-first URI host/path-aware pattern matching
        for (indexed in idx.sortedNodePatterns) {
            if (uriMatchesIndexedPattern(
                    cleanNode = cleanNode,
                    nodeHost = nodeHost,
                    nodePath = nodePath,
                    hostLabels = hostLabels,
                    pathSegments = pathSegments,
                    indexed = indexed
                )
            ) {
                return indexed.def
            }
        }

        // Pass 2: Pre-sorted substring / keyword matching in cleanNode and rawClean
        val rawCleanLower = rawClean.lowercase()
        for (entry in idx.sortedDefsForNodeSubstring) {
            val cName = entry.nameLower
            if (cName.length >= 4 && (cleanNode.contains(cName) || rawCleanLower.contains(cName))) {
                return entry.def
            }
            for (kw in entry.longNodeKeywords) {
                if (cleanNode.contains(kw) || rawCleanLower.contains(kw)) {
                    return entry.def
                }
            }
        }

        // Pass 3: Business rule fallback — any "bot" in node caps -> Jabber Bot (except SmartNG & Isida bot)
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

        val idx = registryIndex

        // O(1) exact name/pattern lookup
        idx.exactPatternMap[cleanName]?.let { return it }

        // Pass 1: Prefix-with-delimiter match (e.g. "conversations/2.12", "gajim 1.9")
        for (entry in idx.sortedDefsForNameMatch) {
            for (keyword in entry.exactKeywords) {
                if (cleanName.startsWith("$keyword/") || cleanName.startsWith("$keyword ")) {
                    return entry.def
                }
            }
        }

        // Pass 2: Word-boundary token matching for names/patterns with version/platform suffixes
        // (never infer Jabber Bot from client/software name, resource, nickname, or JID)
        for (entry in idx.sortedDefsForNameMatch) {
            val cName = entry.nameLower
            if (hasWordToken(cleanName, cName)) {
                return entry.def
            }
            for (kw in entry.subNameKeywords) {
                if (hasWordToken(cleanName, kw)) {
                    return entry.def
                }
            }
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

        // (4) Exact 1-on-1 JID resource matching ONLY (MUC resource is a user nickname, never client software)
        if (!mucJid && resource.isNotBlank()) {
            resolveByName(resource)?.let { return it }
            val lowerRes = resource.lowercase()
            if (lowerRes.contains("cheogram")) {
                (findDefByName("Cheogram") ?: staticRegistry.find { it.clientName.equals("Cheogram", ignoreCase = true) })?.let { return it }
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

        val clientIdentities = discoInfo.identities.filter { it.category.equals("client", ignoreCase = true) }
        val primaryIdentity = clientIdentities
            .firstOrNull { !it.name.isNullOrBlank() && resolveByName(it.name) != null }
            ?: discoInfo.identities.firstOrNull { !it.name.isNullOrBlank() && resolveByName(it.name) != null }
            ?: clientIdentities.firstOrNull { !it.name.isNullOrBlank() }
            ?: discoInfo.identities.firstOrNull { !it.name.isNullOrBlank() }
            ?: clientIdentities.firstOrNull { !it.type.isNullOrBlank() }
            ?: clientIdentities.firstOrNull()
            ?: discoInfo.identities.firstOrNull()

        val identityName = sanitizeClientField(primaryIdentity?.name, 512)
        val identityCategory = primaryIdentity?.category?.trim()?.lowercase() ?: ""
        val identityType = primaryIdentity?.type?.trim()?.lowercase()
            ?.takeIf { it.isNotBlank() }
            ?: clientIdentities.firstOrNull { !it.type.isNullOrBlank() }?.type?.trim()?.lowercase()
            ?: ""
        val features = try {
            discoInfo.features.mapNotNull { it.`var` }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }

        if (identityName.isBlank() && identityType.isBlank() && identityCategory.isBlank() && features.isEmpty()) {
            return null
        }

        val effectiveRawNode = node.ifBlank { discoInfo.node.orEmpty() }
        val definition = resolve(
            name = "",
            jid = jid,
            node = effectiveRawNode,
            identityName = identityName,
            versionName = ""
        )

        val effectiveName = sanitizeClientField(definition?.clientName ?: identityName, 512)
        val effectivePlatform = definition?.platform
            ?: inferPlatformFromIdentity(identityCategory, identityType, identityName)
                .takeIf { it != ClientPlatform.UNKNOWN }
            ?: inferPlatformFromResource(jid)
        val effectiveIcon = definition?.iconResId
            ?: if (effectiveName.isNotBlank()) resolveExactIconRes(effectiveName) else null

        val cleanNode = effectiveRawNode.substringBefore("#").trim()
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

    private fun hasUsableIconOrPlatform(caps: ClientCaps?): Boolean {
        return caps != null && (caps.isIdentified() || caps.platform != ClientPlatform.UNKNOWN)
    }

    private fun buildCandidateJids(primaryFullJid: String, fallbackFullJid: String?): List<String> {
        val result = ArrayList<String>(2)
        val primary = primaryFullJid.trim()
        val fallback = fallbackFullJid?.trim().orEmpty()
        if (primary.isNotBlank()) result.add(primary)
        if (fallback.isNotBlank() && fallback.contains("/") && !fallback.equals(primary, ignoreCase = true)) {
            result.add(fallback)
        }
        return result
    }

    private fun lookupLocalEntityCaps(
        candidates: List<String>,
        cleanNode: String,
        cleanVer: String,
        hash: String,
        targetForResult: String
    ): ClientCaps? {
        for (candidate in candidates) {
            try {
                val jidObj = JidCreate.from(candidate)
                val localByUser = EntityCapsManager.getDiscoverInfoByUser(jidObj)
                if (localByUser != null) {
                    fromDiscoverInfo(localByUser, cleanNode, cleanVer, hash, candidate)?.let { return it }
                }
            } catch (_: Exception) {}
        }
        if (cleanNode.isNotBlank() && isValidCapsVer(cleanVer)) {
            try {
                val byNodeVer = EntityCapsManager.getDiscoveryInfoByNodeVer("$cleanNode#$cleanVer")
                if (byNodeVer != null) {
                    fromDiscoverInfo(byNodeVer, cleanNode, cleanVer, hash, targetForResult)?.let { return it }
                }
            } catch (_: Exception) {}
        }
        return null
    }

    private suspend fun discoverCapsAcrossCandidates(
        connection: XMPPConnection,
        candidates: List<String>,
        cleanNode: String,
        cleanVer: String,
        hash: String
    ): ClientCaps? {
        val sdm = ServiceDiscoveryManager.getInstanceFor(connection)
        val queryNode = if (cleanNode.isNotBlank() && isValidCapsVer(cleanVer)) "$cleanNode#$cleanVer" else cleanNode.takeIf { it.isNotBlank() }
        var partialCaps: ClientCaps? = null

        for (candidate in candidates) {
            val jidObj = try { JidCreate.from(candidate) } catch (_: Exception) { continue }
            val infoFromNode = if (queryNode != null) {
                withTimeoutOrNull(4_000L) {
                    try { sdm.discoverInfo(jidObj, queryNode) } catch (_: Exception) { null }
                }
            } else null

            val capsFromNode = fromDiscoverInfo(infoFromNode, cleanNode, cleanVer, hash, candidate)
            if (hasUsableIconOrPlatform(capsFromNode)) return capsFromNode
            if (partialCaps == null && capsFromNode != null && capsFromNode.hasClientInfo()) {
                partialCaps = capsFromNode
            }

            if (jidObj.hasResource()) {
                val bareInfo = withTimeoutOrNull(4_000L) {
                    try { sdm.discoverInfo(jidObj) } catch (_: Exception) { null }
                }
                val capsFromBare = fromDiscoverInfo(bareInfo, cleanNode, cleanVer, hash, candidate)
                if (hasUsableIconOrPlatform(capsFromBare)) return capsFromBare
                if (partialCaps == null && capsFromBare != null && capsFromBare.hasClientInfo()) {
                    partialCaps = capsFromBare
                }
            }
        }
        return partialCaps
    }

    /**
     * Single-flight cached XEP-0030 disco#info fallback for unknown node#ver values.
     * Checks local EntityCapsManager cache first, coalesces concurrent queries per node#ver,
     * tries both primary (e.g. MUC occupant JID) and optional fallback (e.g. real full JID),
     * and applies a bounded cooldown on transient failures.
     */
    suspend fun resolveUnknownNodeViaDisco(
        connection: XMPPConnection?,
        targetFullJid: String,
        node: String,
        ver: String,
        hash: String = "sha-1",
        fallbackFullJid: String? = null
    ): ClientCaps? = withContext(Dispatchers.IO) {
        val cleanNode = node.substringBefore("#").trim()
        val cleanVer = ver.trim()
        if (cleanNode.isBlank() || targetFullJid.isBlank()) return@withContext null

        val candidates = buildCandidateJids(targetFullJid, fallbackFullJid)
        for (candidate in candidates) {
            getCachedCaps(candidate, cleanVer, cleanNode, hash)?.let { cached ->
                if (cached.hasClientInfo()) return@withContext cached
            }
        }

        lookupLocalEntityCaps(candidates, cleanNode, cleanVer, hash, targetFullJid)?.let { caps ->
            candidates.forEach { putCachedCaps(it, caps) }
            return@withContext caps
        }

        if (connection == null || !connection.isAuthenticated) return@withContext null

        val queryKey = buildNodeVerKey(cleanNode, cleanVer, hash) ?: "$cleanNode#${targetFullJid.trim().lowercase()}"
        val now = System.currentTimeMillis()
        val lastFailedAt = failedDiscoCooldown[queryKey]
        if (lastFailedAt != null && (now - lastFailedAt) < DISCO_FAILURE_COOLDOWN_MS) {
            return@withContext null
        }

        // Coalesce concurrent callers querying the same unknown node#ver
        inFlightDiscoQueries[queryKey]?.let { existingDeferred ->
            return@withContext runCatching { existingDeferred.await() }.getOrNull()
        }

        val deferred = CompletableDeferred<ClientCaps?>()
        val racer = inFlightDiscoQueries.putIfAbsent(queryKey, deferred)
        if (racer != null) {
            return@withContext runCatching { racer.await() }.getOrNull()
        }

        try {
            val resolved = discoFallbackSemaphore.withPermit {
                try {
                    discoverCapsAcrossCandidates(connection, candidates, cleanNode, cleanVer, hash)?.also { caps ->
                        candidates.forEach { putCachedCaps(it, caps) }
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Disco#info fallback untuk node tidak dikenal $cleanNode ($targetFullJid) gagal: ${e.message}")
                    null
                }
            }
            if (resolved == null) {
                failedDiscoCooldown[queryKey] = System.currentTimeMillis()
            } else {
                failedDiscoCooldown.remove(queryKey)
                queriedVersions.add(queryKey)
            }
            deferred.complete(resolved)
            resolved
        } catch (_: Throwable) {
            failedDiscoCooldown[queryKey] = System.currentTimeMillis()
            deferred.complete(null)
            null
        } finally {
            inFlightDiscoQueries.remove(queryKey, deferred)
        }
    }

    /**
     * Automatic, rate-limited background capability resolution for online peers whose client icon
     * or platform is still missing after presence parsing:
     * 1) Local caches & EntityCapsManager (even when <c> is absent from presence),
     * 2) XEP-0030 disco#info across candidate full JIDs (MUC occupant proxy JID first, then real JID),
     * 3) Lightweight XEP-0092 jabber:iq:version fallback when disco#info yields no icon/platform.
     */
    suspend fun resolveUnknownPeerCapabilities(
        connection: XMPPConnection?,
        primaryFullJid: String,
        fallbackFullJid: String? = null,
        node: String = "",
        ver: String = "",
        hash: String = "sha-1",
        existingCaps: ClientCaps? = null
    ): ClientCaps? = withContext(Dispatchers.IO) {
        val cleanNode = node.substringBefore("#").trim()
        val cleanVer = ver.trim()
        val candidates = buildCandidateJids(primaryFullJid, fallbackFullJid)
        if (candidates.isEmpty()) return@withContext null

        if (hasUsableIconOrPlatform(existingCaps)) return@withContext existingCaps

        for (candidate in candidates) {
            getCachedCaps(candidate, cleanVer.takeIf { it.isNotBlank() }, cleanNode.takeIf { it.isNotBlank() }, hash)?.let { cached ->
                if (hasUsableIconOrPlatform(cached)) return@withContext cached
            }
        }

        lookupLocalEntityCaps(candidates, cleanNode, cleanVer, hash, candidates.first())?.let { localCaps ->
            candidates.forEach { putCachedCaps(it, localCaps) }
            if (hasUsableIconOrPlatform(localCaps)) return@withContext localCaps
        }

        if (connection == null || !connection.isAuthenticated) return@withContext null

        val peerKey = buildNodeVerKey(cleanNode, cleanVer, hash)
            ?: "peer:${candidates.first().lowercase()}"
        val now = System.currentTimeMillis()
        val lastFailedAt = failedAutoProbeCooldown[peerKey]
        if (lastFailedAt != null && (now - lastFailedAt) < DISCO_FAILURE_COOLDOWN_MS) {
            return@withContext null
        }

        inFlightPeerQueries[peerKey]?.let { existingDeferred ->
            return@withContext runCatching { existingDeferred.await() }.getOrNull()
        }

        if (inFlightPeerQueries.size >= MAX_IN_FLIGHT_AUTO_PROBES) {
            return@withContext null
        }

        val deferred = CompletableDeferred<ClientCaps?>()
        val racer = inFlightPeerQueries.putIfAbsent(peerKey, deferred)
        if (racer != null) {
            return@withContext runCatching { racer.await() }.getOrNull()
        }

        try {
            val resolved = discoFallbackSemaphore.withPermit {
                var discoCaps = existingCaps?.takeIf { it.hasClientInfo() }
                if (!hasUsableIconOrPlatform(discoCaps)) {
                    val discovered = discoverCapsAcrossCandidates(connection, candidates, cleanNode, cleanVer, hash)
                    if (discovered != null && discovered.hasClientInfo()) {
                        discoCaps = discovered
                        if (hasUsableIconOrPlatform(discovered)) {
                            candidates.forEach { putCachedCaps(it, discovered) }
                            return@withPermit discovered
                        }
                    }
                }

                // Fallback to lightweight XEP-0092 jabber:iq:version when disco#info lacked icon & platform
                val verifiedNodeDef = if (cleanNode.isNotBlank()) resolveByNode(cleanNode) else null
                var versionResolved: ClientCaps? = null
                for (candidate in candidates) {
                    val iqJid = try { JidCreate.from(candidate) } catch (_: Exception) { null } ?: continue
                    if (!iqJid.hasResource()) continue
                    if (!connection.isConnected || !connection.isAuthenticated) break
                    val resp = withTimeoutOrNull(4_000L) {
                        var collector: org.jivesoftware.smack.StanzaCollector? = null
                        try {
                            val versionIq = Version(iqJid)
                            collector = connection.createStanzaCollectorAndSend(versionIq)
                            collector.nextResultOrThrow<Version>(3_500L)
                        } catch (_: Exception) {
                            null
                        } finally {
                            try { collector?.cancel() } catch (_: Exception) {}
                        }
                    }
                    if (resp != null) {
                        val rawSoftwareName = sanitizeClientField(resp.name, 512)
                        val rawVersion = sanitizeClientField(resp.version, 512)
                        val rawOs = sanitizeClientField(resp.os, 512)
                        val versionDef = if (rawSoftwareName.isNotBlank()) resolveByName(rawSoftwareName) else null
                        val capDef = verifiedNodeDef ?: versionDef
                        val capName = capDef?.clientName
                            ?: discoCaps?.clientName?.takeIf { it.isNotBlank() }
                            ?: rawSoftwareName
                        val resolvedPlatform = capDef?.platform
                            ?: discoCaps?.platform?.takeIf { it != ClientPlatform.UNKNOWN }
                            ?: inferPlatformFromIdentity(softwareName = rawSoftwareName, os = rawOs)
                                .takeIf { it != ClientPlatform.UNKNOWN }
                            ?: inferPlatformFromResource(candidate)
                        val resolvedIcon = capDef?.iconResId
                            ?: if (capName.isNotBlank()) resolveExactIconRes(capName) else null
                            ?: discoCaps?.iconResId
                        val finalCaps = ClientCaps(
                            clientName = if (resolvedIcon != null) capName else rawSoftwareName.ifBlank { capName },
                            softwareName = rawSoftwareName,
                            version = rawVersion,
                            os = rawOs,
                            platform = resolvedPlatform,
                            nodeUri = cleanNode.ifBlank { capDef?.canonicalNodeUri ?: discoCaps?.nodeUri.orEmpty() },
                            hash = hash.ifBlank { "sha-1" },
                            ver = cleanVer.ifBlank { discoCaps?.ver.orEmpty().ifBlank { PLACEHOLDER_VER } },
                            iconResId = resolvedIcon,
                            rawNode = cleanNode,
                            features = discoCaps?.features.orEmpty(),
                            source = ClientCapsSource.VERSION
                        )
                        if (finalCaps.hasClientInfo()) {
                            candidates.forEach { putCachedCaps(it, finalCaps) }
                            versionResolved = finalCaps
                            break
                        }
                    }
                }
                val resourceFallbackPlatform = candidates.firstNotNullOfOrNull { candidateJid ->
                    inferPlatformFromResource(candidateJid).takeIf { it != ClientPlatform.UNKNOWN }
                } ?: ClientPlatform.UNKNOWN
                versionResolved ?: discoCaps?.let { partial ->
                    val enriched = if (partial.platform == ClientPlatform.UNKNOWN && resourceFallbackPlatform != ClientPlatform.UNKNOWN) {
                        partial.copy(platform = resourceFallbackPlatform)
                    } else {
                        partial
                    }
                    candidates.forEach { putCachedCaps(it, enriched) }
                    enriched
                } ?: if (resourceFallbackPlatform != ClientPlatform.UNKNOWN) {
                    val resourceOnlyCaps = ClientCaps(
                        clientName = "",
                        platform = resourceFallbackPlatform,
                        nodeUri = cleanNode,
                        hash = hash.ifBlank { "sha-1" },
                        ver = cleanVer.ifBlank { PLACEHOLDER_VER },
                        iconResId = null,
                        rawNode = cleanNode,
                        source = ClientCapsSource.PRESENCE
                    )
                    candidates.forEach { putCachedCaps(it, resourceOnlyCaps) }
                    resourceOnlyCaps
                } else null
            }

            if (resolved == null || !hasUsableIconOrPlatform(resolved)) {
                failedAutoProbeCooldown[peerKey] = System.currentTimeMillis()
            } else {
                failedAutoProbeCooldown.remove(peerKey)
                queriedVersions.add(peerKey)
            }
            deferred.complete(resolved)
            resolved
        } catch (_: Throwable) {
            failedAutoProbeCooldown[peerKey] = System.currentTimeMillis()
            deferred.complete(null)
            null
        } finally {
            inFlightPeerQueries.remove(peerKey, deferred)
        }
    }

    fun getRegistry(): List<ClientDefinition> = registryIndex.snapshot
}

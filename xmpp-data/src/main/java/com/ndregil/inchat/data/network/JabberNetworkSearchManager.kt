package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.DiscoveredRoom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

/**
 * Manager to fetch and search public MUC rooms from https://search.jabber.network
 * Uses the JSON directory API (/api/1.0/rooms/unsafe, fallback /api/1.0/rooms) for
 * full multi-page discovery (25 rooms per page), with resilient HTML pagination
 * (/channels/{page}, /search?q=...&page={page}) and curated fallback directory.
 */
class JabberNetworkSearchManager {
    companion object {
        private const val TAG = "JabberNetworkSearch"
        private const val BASE_URL = "https://search.jabber.network"
        private const val API_ROOMS_UNSAFE_URL = "$BASE_URL/api/1.0/rooms/unsafe"
        private const val API_ROOMS_SAFE_URL = "$BASE_URL/api/1.0/rooms"
        const val PAGE_SIZE = 25
        private const val API_CACHE_TTL_MS = 5 * 60 * 1000L

        // Curated popular global XMPP public rooms for instant offline/network fallback
        private val CURATED_PUBLIC_ROOMS = listOf(
            DiscoveredRoom(
                jid = "indonesia@conference.conversations.im",
                name = "🇮🇩 INDONESIA 🇮🇩 Conversations",
                serviceJid = "conference.conversations.im",
                description = "Komunitas XMPP & Jabber Indonesia: Diskusi Linux, Android, Coding, dan Obrolan santai nusantara.",
                occupantsCount = 28,
                subject = "Selamat datang di ruang publik Indonesia",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "indochat@conference.jabber.ru",
                name = "🇮🇩 💬 Indochat ✉️📲",
                serviceJid = "conference.jabber.ru",
                description = "Komunitas Indochat - Pengguna XMPP & Jabber se-Indonesia dari Sabang sampai Merauke.",
                occupantsCount = 14,
                subject = "Indochat Indonesia",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "conversations@conference.siacs.eu",
                name = "Conversations",
                serviceJid = "conference.siacs.eu",
                description = "Official discussion room for Conversations XMPP client on Android.",
                occupantsCount = 570,
                subject = "Conversations Android Client Support",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "xsf@muc.xmpp.org",
                name = "XSF Discussion",
                serviceJid = "muc.xmpp.org",
                description = "Discussion room of the XMPP Standards Foundation (XSF).",
                occupantsCount = 191,
                subject = "XMPP Standards & Extensions",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "jdev@muc.xmpp.org",
                name = "jdev",
                serviceJid = "muc.xmpp.org",
                description = "Jabber/XMPP Protocol & Software Developers channel.",
                occupantsCount = 152,
                subject = "XMPP development and interoperability",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "gajim@conference.gajim.org",
                name = "Gajim",
                serviceJid = "conference.gajim.org",
                description = "Gajim XMPP Desktop client official support channel.",
                occupantsCount = 490,
                subject = "Gajim Client",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "disroot@chat.disroot.org",
                name = "Disroot Community Hangout",
                serviceJid = "chat.disroot.org",
                description = "Disroot.org community hangout and general discussions.",
                occupantsCount = 464,
                subject = "Disroot Community",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "monal@chat.yax.im",
                name = "Monal IM",
                serviceJid = "chat.yax.im",
                description = "XMPP client for iOS and macOS discussion.",
                occupantsCount = 188,
                subject = "Monal IM Support",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "discuss@conference.soprani.ca",
                name = "Soprani.ca Project Discussion",
                serviceJid = "conference.soprani.ca",
                description = "Soprani.ca decentralized telephony and communication project.",
                occupantsCount = 825,
                subject = "Soprani.ca Project",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            ),
            DiscoveredRoom(
                jid = "linux@conference.jabber.ru",
                name = "Linux",
                serviceJid = "conference.jabber.ru",
                description = "GNU/Linux operating system, open-source software, and system administration.",
                occupantsCount = 120,
                subject = "Linux & Open Source",
                isPasswordProtected = false,
                isMembersOnly = false,
                isPersistent = true
            )
        )
    }

    data class PagedDirectoryResult(
        val rooms: List<DiscoveredRoom>,
        val currentPage: Int = 1,
        val hasNextPage: Boolean = false,
        val nextPageUrl: String? = null
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cacheLock = Any()
    private var cachedApiRooms: List<DiscoveredRoom> = emptyList()
    private var cachedApiLanguages: Map<String, String> = emptyMap()
    private var cachedApiFetchedAtMs: Long = 0L
    private val cachedHtmlPage1Jids = mutableMapOf<String, Set<String>>()

    suspend fun searchRooms(query: String = ""): Result<List<DiscoveredRoom>> =
        searchRoomsPaged(query = query, page = 1).map { it.rooms }

    suspend fun searchRoomsPaged(
        query: String = "",
        page: Int = 1,
        pageUrl: String? = null,
        forceRefresh: Boolean = false
    ): Result<PagedDirectoryResult> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val trimmedQuery = query.trim()

        // 1. Primary path: JSON directory API (/api/1.0/rooms/unsafe -> /api/1.0/rooms)
        // Gives the complete indexed directory so every Next Page slice is distinct and deterministic.
        val apiDirectory = getOrFetchApiDirectory(forceRefresh = forceRefresh)
        if (apiDirectory.first.isNotEmpty()) {
            val paged = paginateRooms(
                allRooms = apiDirectory.first,
                roomLanguages = apiDirectory.second,
                query = trimmedQuery,
                page = safePage
            )
            Log.i(
                TAG,
                "API directory page=$safePage query='$trimmedQuery' -> ${paged.rooms.size} rooms (hasNext=${paged.hasNextPage})"
            )
            return@withContext Result.success(paged)
        }

        // 2. Fallback path: HTML scraping with candidate pagination URLs and duplicate-page guard
        fetchHtmlPaged(
            trimmedQuery = trimmedQuery,
            safePage = safePage,
            pageUrl = pageUrl
        )
    }

    private fun getOrFetchApiDirectory(forceRefresh: Boolean): Pair<List<DiscoveredRoom>, Map<String, String>> {
        val now = System.currentTimeMillis()
        synchronized(cacheLock) {
            if (!forceRefresh && cachedApiRooms.isNotEmpty() && (now - cachedApiFetchedAtMs) < API_CACHE_TTL_MS) {
                return cachedApiRooms to cachedApiLanguages
            }
        }

        val endpoints = listOf(API_ROOMS_UNSAFE_URL, API_ROOMS_SAFE_URL)
        for (endpoint in endpoints) {
            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", "InChat/1.0 (Android; XMPP Public Search)")
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "API $endpoint returned HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val parsed = parseJsonDirectoryResponse(body)
                    if (parsed.first.isNotEmpty()) {
                        synchronized(cacheLock) {
                            cachedApiRooms = parsed.first
                            cachedApiLanguages = parsed.second
                            cachedApiFetchedAtMs = System.currentTimeMillis()
                        }
                        Log.i(TAG, "Cached ${parsed.first.size} rooms from $endpoint")
                        return parsed
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed fetching JSON directory from $endpoint: ${e.message}")
            }
        }

        synchronized(cacheLock) {
            if (cachedApiRooms.isNotEmpty()) {
                return cachedApiRooms to cachedApiLanguages
            }
        }
        return emptyList<DiscoveredRoom>() to emptyMap()
    }

    fun parseJsonDirectoryResponse(jsonBody: String): Pair<List<DiscoveredRoom>, Map<String, String>> {
        val trimmed = jsonBody.trim()
        if (trimmed.isEmpty()) return emptyList<DiscoveredRoom>() to emptyMap()

        val root = try {
            JSONTokener(trimmed).nextValue()
        } catch (e: Exception) {
            Log.w(TAG, "Invalid JSON directory response: ${e.message}")
            return emptyList<DiscoveredRoom>() to emptyMap()
        }

        val itemsArray: JSONArray? = when (root) {
            is JSONArray -> root
            is JSONObject -> {
                root.optJSONArray("items")
                    ?: root.optJSONArray("rooms")
                    ?: root.optJSONArray("results")
                    ?: root.optJSONArray("channels")
            }
            else -> null
        }
        if (itemsArray == null || itemsArray.length() == 0) {
            return emptyList<DiscoveredRoom>() to emptyMap()
        }

        val rooms = ArrayList<DiscoveredRoom>(itemsArray.length())
        val seenJids = HashSet<String>(itemsArray.length())
        val languages = HashMap<String, String>(itemsArray.length())

        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            val rawJid = firstNonBlankString(obj, "address", "jid", "room", "room_jid", "muc")
                .trim()
            if (rawJid.isBlank() || !rawJid.contains("@")) continue
            val dedupKey = rawJid.lowercase(Locale.ROOT)
            if (!seenJids.add(dedupKey)) continue

            val rawName = firstNonBlankString(obj, "name", "title")
            val cleanName = if (rawName.isNotBlank()) rawName else rawJid.substringBefore("@")
            val description = firstNonBlankString(obj, "description", "topic", "subject", "descr")
            val occupants = when {
                obj.has("nusers") && !obj.isNull("nusers") -> obj.optInt("nusers", 0)
                obj.has("users") && !obj.isNull("users") -> obj.optInt("users", 0)
                obj.has("occupants") && !obj.isNull("occupants") -> obj.optInt("occupants", 0)
                obj.has("occupantsCount") && !obj.isNull("occupantsCount") -> obj.optInt("occupantsCount", 0)
                obj.has("num_users") && !obj.isNull("num_users") -> obj.optInt("num_users", 0)
                else -> 0
            }.coerceAtLeast(0)

            val language = firstNonBlankString(obj, "language", "lang")
            if (language.isNotBlank()) {
                languages[dedupKey] = language.lowercase(Locale.ROOT)
            }

            val isPasswordProtected = obj.optBoolean("password_protected", false) ||
                obj.optBoolean("passwordProtected", false) ||
                obj.optBoolean("is_password_protected", false)
            val isOpen = if (obj.has("is_open") && !obj.isNull("is_open")) obj.optBoolean("is_open", true) else true
            val isMembersOnly = obj.optBoolean("members_only", false) ||
                obj.optBoolean("membersOnly", false) ||
                (!isOpen && !isPasswordProtected)

            val rawAvatar = firstNonBlankString(obj, "avatar", "avatar_url", "icon")
            val avatarUrl = normalizeImageUrl(rawAvatar)

            rooms.add(
                DiscoveredRoom(
                    jid = rawJid,
                    name = cleanName,
                    serviceJid = rawJid.substringAfter("@"),
                    description = description,
                    occupantsCount = occupants,
                    subject = description.take(60),
                    isPasswordProtected = isPasswordProtected,
                    isMembersOnly = isMembersOnly,
                    isPersistent = true,
                    avatarUrl = avatarUrl
                )
            )
        }

        val sorted = rooms.sortedWith(
            compareByDescending<DiscoveredRoom> { it.occupantsCount }
                .thenBy { it.name.lowercase(Locale.ROOT) }
                .thenBy { it.jid.lowercase(Locale.ROOT) }
        )
        return sorted to languages
    }

    fun paginateRooms(
        allRooms: List<DiscoveredRoom>,
        roomLanguages: Map<String, String> = emptyMap(),
        query: String,
        page: Int,
        pageSize: Int = PAGE_SIZE
    ): PagedDirectoryResult {
        val safePage = page.coerceAtLeast(1)
        val safeSize = pageSize.coerceAtLeast(1)
        val cleanQuery = query.trim()

        val filtered = if (cleanQuery.isBlank()) {
            allRooms
        } else {
            val tokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
            allRooms.filter { room ->
                val lang = roomLanguages[room.jid.lowercase(Locale.ROOT)].orEmpty()
                tokens.all { token ->
                    if (token.startsWith("lang:", ignoreCase = true)) {
                        val targetLang = token.substringAfter(":").trim().lowercase(Locale.ROOT)
                        targetLang.isBlank() || lang == targetLang || lang.startsWith("$targetLang-")
                    } else {
                        room.name.contains(token, ignoreCase = true) ||
                            room.jid.contains(token, ignoreCase = true) ||
                            room.description.contains(token, ignoreCase = true) ||
                            room.subject.contains(token, ignoreCase = true) ||
                            (lang.isNotBlank() && lang.equals(token, ignoreCase = true))
                    }
                }
            }
        }

        val fromIndex = (safePage - 1) * safeSize
        if (fromIndex >= filtered.size) {
            return PagedDirectoryResult(
                rooms = emptyList(),
                currentPage = safePage,
                hasNextPage = false
            )
        }
        val toIndex = minOf(fromIndex + safeSize, filtered.size)
        return PagedDirectoryResult(
            rooms = filtered.subList(fromIndex, toIndex),
            currentPage = safePage,
            hasNextPage = toIndex < filtered.size
        )
    }

    private fun firstNonBlankString(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                val value = obj.optString(key, "").trim()
                if (value.isNotBlank() && !value.equals("null", ignoreCase = true)) {
                    return value
                }
            }
        }
        return ""
    }

    private fun normalizeImageUrl(rawSrc: String): String? {
        if (rawSrc.isBlank() || rawSrc.startsWith("data:", ignoreCase = true)) return null
        return when {
            rawSrc.startsWith("http://", ignoreCase = true) || rawSrc.startsWith("https://", ignoreCase = true) -> rawSrc
            rawSrc.startsWith("//") -> "https:$rawSrc"
            rawSrc.startsWith("/") -> "$BASE_URL$rawSrc"
            else -> "$BASE_URL/$rawSrc"
        }
    }

    private fun fetchHtmlPaged(
        trimmedQuery: String,
        safePage: Int,
        pageUrl: String?
    ): Result<PagedDirectoryResult> {
        val candidateUrls = buildHtmlCandidateUrls(trimmedQuery, safePage, pageUrl)
        val page1Jids = synchronized(cacheLock) {
            cachedHtmlPage1Jids[trimmedQuery.lowercase(Locale.ROOT)].orEmpty()
        }

        for (url in candidateUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "InChat/1.0 (Android; XMPP Public Search)")
                    .header("Accept", "text/html,application/xhtml+xml")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "HTTP error ${response.code} from $url")
                        return@use
                    }

                    val finalUrl = response.request.url.toString()
                    val html = response.body?.string().orEmpty()
                    val parsedRooms = parseHtmlRoomCards(html)
                    if (parsedRooms.isEmpty()) return@use

                    if (safePage == 1) {
                        val jidSet = parsedRooms.map { it.jid.lowercase(Locale.ROOT) }.toSet()
                        synchronized(cacheLock) {
                            cachedHtmlPage1Jids[trimmedQuery.lowercase(Locale.ROOT)] = jidSet
                        }
                        val nextUrl = parseNextPageUrl(html, trimmedQuery, safePage, parsedRooms.size)
                            ?.takeUnless { it.equals(finalUrl, ignoreCase = true) || it.equals(url, ignoreCase = true) }
                        Log.i(TAG, "HTML parsed ${parsedRooms.size} rooms from $finalUrl (page=1, hasNext=${nextUrl != null})")
                        return Result.success(
                            PagedDirectoryResult(
                                rooms = parsedRooms,
                                currentPage = 1,
                                hasNextPage = nextUrl != null,
                                nextPageUrl = nextUrl
                            )
                        )
                    }

                    // For page > 1: guard against servers ignoring the page param or redirecting back to page 1
                    val distinctNewRooms = if (page1Jids.isNotEmpty()) {
                        parsedRooms.filter { !page1Jids.contains(it.jid.lowercase(Locale.ROOT)) }
                    } else {
                        parsedRooms
                    }
                    if (distinctNewRooms.isEmpty()) {
                        Log.w(TAG, "HTML $finalUrl returned identical rooms to page 1; trying next candidate")
                        return@use
                    }

                    val nextUrl = parseNextPageUrl(html, trimmedQuery, safePage, parsedRooms.size)
                        ?.takeUnless { it.equals(finalUrl, ignoreCase = true) || it.equals(url, ignoreCase = true) }
                    Log.i(TAG, "HTML parsed ${distinctNewRooms.size} new rooms from $finalUrl (page=$safePage)")
                    return Result.success(
                        PagedDirectoryResult(
                            rooms = distinctNewRooms,
                            currentPage = safePage,
                            hasNextPage = nextUrl != null,
                            nextPageUrl = nextUrl
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "HTML fetch failed for $url: ${e.message}")
            }
        }

        if (safePage == 1 && pageUrl == null) {
            return Result.success(
                PagedDirectoryResult(
                    rooms = getFallbackRooms(trimmedQuery),
                    currentPage = 1,
                    hasNextPage = false
                )
            )
        }
        return Result.success(
            PagedDirectoryResult(
                rooms = emptyList(),
                currentPage = safePage,
                hasNextPage = false
            )
        )
    }

    private fun buildHtmlCandidateUrls(
        trimmedQuery: String,
        safePage: Int,
        pageUrl: String?
    ): List<String> {
        val urls = LinkedHashSet<String>()
        if (!pageUrl.isNullOrBlank()) {
            urls.add(normalizePageUrl(pageUrl))
        }
        if (trimmedQuery.isNotBlank()) {
            val encoded = java.net.URLEncoder.encode(trimmedQuery, "UTF-8")
            if (safePage == 1) {
                urls.add("$BASE_URL/search?q=$encoded")
            } else {
                urls.add("$BASE_URL/search?q=$encoded&page=$safePage")
                urls.add("$BASE_URL/search?q=$encoded&p=$safePage")
            }
        } else {
            if (safePage == 1) {
                urls.add("$BASE_URL/channels/1")
            } else {
                urls.add("$BASE_URL/channels/$safePage")
                urls.add("$BASE_URL/channels?page=$safePage")
                urls.add("$BASE_URL/channels?p=$safePage")
            }
        }
        return urls.toList()
    }

    private fun normalizePageUrl(rawUrl: String): String {
        val clean = rawUrl.replace("&amp;", "&").trim()
        return when {
            clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("//") -> "https:$clean"
            clean.startsWith("/") -> "$BASE_URL$clean"
            clean.startsWith("?") -> "$BASE_URL/search$clean"
            else -> "$BASE_URL/$clean"
        }
    }

    private fun parseNextPageUrl(
        html: String,
        trimmedQuery: String,
        currentPage: Int,
        parsedCount: Int
    ): String? {
        val relNextPattern1 = Pattern.compile(
            """<a\b[^>]*rel=['"]next['"][^>]*href=['"]([^'"]+)['"]""",
            Pattern.CASE_INSENSITIVE
        )
        val relNextPattern2 = Pattern.compile(
            """<a\b[^>]*href=['"]([^'"]+)['"][^>]*rel=['"]next['"]""",
            Pattern.CASE_INSENSITIVE
        )
        relNextPattern1.matcher(html).let { if (it.find()) return normalizePageUrl(it.group(1) ?: "") }
        relNextPattern2.matcher(html).let { if (it.find()) return normalizePageUrl(it.group(1) ?: "") }

        val nextPageNum = currentPage + 1
        if (trimmedQuery.isBlank()) {
            val channelsNextPattern = Pattern.compile(
                """href=['"]([^'"]*?/channels(?:/$nextPageNum|\?(?:[^'"]*?&)?(?:page|p)=$nextPageNum)(?:\b|['"&#]))['"]""",
                Pattern.CASE_INSENSITIVE
            )
            channelsNextPattern.matcher(html).let {
                if (it.find()) return normalizePageUrl(it.group(1) ?: "")
            }
        } else {
            val searchNextPattern = Pattern.compile(
                """href=['"]([^'"]*?/search\?[^'"]*?(?:page|p)=$nextPageNum(?:\b|['"&#]))['"]""",
                Pattern.CASE_INSENSITIVE
            )
            searchNextPattern.matcher(html).let {
                if (it.find()) return normalizePageUrl(it.group(1) ?: "")
            }
        }

        val anchorTextPattern = Pattern.compile(
            """<a\b[^>]*href=['"]([^'"]+)['"][^>]*>(.*?)</a>""",
            Pattern.DOTALL or Pattern.CASE_INSENSITIVE
        )
        val anchorMatcher = anchorTextPattern.matcher(html)
        while (anchorMatcher.find()) {
            val href = anchorMatcher.group(1)?.trim().orEmpty()
            val label = cleanHtml(anchorMatcher.group(2).orEmpty()).lowercase(Locale.ROOT)
            val looksLikeNext = label == "next" || label == "next page" || label == "›" || label == "»" || label == "→"
            val looksLikeDirectoryLink = href.contains("/channels") || href.contains("/search")
            if (looksLikeNext && looksLikeDirectoryLink && href.isNotBlank() && !href.startsWith("#")) {
                return normalizePageUrl(href)
            }
        }

        if (trimmedQuery.isBlank() && parsedCount >= 20) {
            return "$BASE_URL/channels/$nextPageNum"
        }
        return null
    }

    private fun parseHtmlRoomCards(html: String): List<DiscoveredRoom> {
        val rooms = mutableListOf<DiscoveredRoom>()
        val cardStartRegex = Regex("<li\\b[^>]*class=['\"][^'\"]*\\broomcard\\b[^'\"]*['\"][^>]*>", RegexOption.IGNORE_CASE)
        val starts = cardStartRegex.findAll(html).toList()
        if (starts.isEmpty()) return emptyList()

        val jidPattern = Pattern.compile("href=['\"]xmpp:([^?\"#\\s]+)\\?join['\"]", Pattern.CASE_INSENSITIVE)
        val altJidPattern = Pattern.compile("class=['\"][^'\"]*\\baddress\\b[^'\"]*['\"][^>]*>([^<]+)<", Pattern.CASE_INSENSITIVE)
        val titlePattern = Pattern.compile("<h3[^>]*class=['\"][^'\"]*\\btitle\\b[^'\"]*['\"][^>]*>(.*?)</h3>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val usersPattern = Pattern.compile("data-content=['\"](\\d+)['\"]", Pattern.CASE_INSENSITIVE)
        val descrPattern = Pattern.compile("<p[^>]*class=['\"][^'\"]*\\bdescr\\b[^'\"]*['\"][^>]*>(.*?)</p>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val imgPattern = Pattern.compile("<img[^>]+(?:src|data-src)=['\"]?([^'\"\\s>]+)['\"]?", Pattern.CASE_INSENSITIVE)

        for (i in starts.indices) {
            val startIdx = starts[i].range.last + 1
            val endIdx = if (i + 1 < starts.size) starts[i + 1].range.first else html.length
            if (startIdx >= endIdx) continue
            val cardHtml = html.substring(startIdx, endIdx)

            // 1. Extract JID
            var jid = ""
            val jidMatcher = jidPattern.matcher(cardHtml)
            if (jidMatcher.find()) {
                jid = jidMatcher.group(1)?.trim() ?: ""
            } else {
                val altJidMatcher = altJidPattern.matcher(cardHtml)
                if (altJidMatcher.find()) {
                    jid = altJidMatcher.group(1)?.trim() ?: ""
                }
            }

            if (jid.isBlank() || !jid.contains("@")) continue

            // 2. Extract Room Title / Name
            var name = jid.substringBefore("@")
            val titleMatcher = titlePattern.matcher(cardHtml)
            if (titleMatcher.find()) {
                val rawTitle = titleMatcher.group(1) ?: ""
                val cleanTitle = cleanHtml(rawTitle)
                if (cleanTitle.isNotBlank()) {
                    name = cleanTitle
                }
            }

            // 3. Extract Online Users Count
            var occupantsCount = 0
            val usersMatcher = usersPattern.matcher(cardHtml)
            if (usersMatcher.find()) {
                occupantsCount = usersMatcher.group(1)?.toIntOrNull() ?: 0
            }

            // 4. Extract Description
            var description = ""
            val descrMatcher = descrPattern.matcher(cardHtml)
            if (descrMatcher.find()) {
                val rawDesc = descrMatcher.group(1) ?: ""
                description = cleanHtml(rawDesc)
            }

            var avatarUrl: String? = null
            val imgMatcher = imgPattern.matcher(cardHtml)
            while (imgMatcher.find()) {
                val rawSrc = imgMatcher.group(1)?.trim() ?: ""
                if (rawSrc.isNotBlank() && !rawSrc.startsWith("data:", ignoreCase = true)) {
                    avatarUrl = when {
                        rawSrc.startsWith("http://", ignoreCase = true) || rawSrc.startsWith("https://", ignoreCase = true) -> rawSrc
                        rawSrc.startsWith("//") -> "https:$rawSrc"
                        rawSrc.startsWith("/") -> "$BASE_URL$rawSrc"
                        else -> "$BASE_URL/$rawSrc"
                    }
                    break
                }
            }

            val serviceJid = jid.substringAfter("@")

            rooms.add(
                DiscoveredRoom(
                    jid = jid,
                    name = name,
                    serviceJid = serviceJid,
                    description = description,
                    occupantsCount = occupantsCount,
                    subject = description.take(60),
                    isPasswordProtected = cardHtml.contains("icon-lock") || cardHtml.contains("password"),
                    isMembersOnly = cardHtml.contains("members_only") || cardHtml.contains("members-only"),
                    isPersistent = true,
                    avatarUrl = avatarUrl
                )
            )
        }

        return rooms
    }

    private fun cleanHtml(html: String): String {
        return html
            .replace(Regex("<[^>]+>"), "") // strip HTML tags
            .replace("&#x2f;", "/")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .trim()
    }

    private fun getFallbackRooms(query: String): List<DiscoveredRoom> {
        if (query.isBlank()) return CURATED_PUBLIC_ROOMS
        val q = query.lowercase()
        return CURATED_PUBLIC_ROOMS.filter {
            it.name.lowercase().contains(q) ||
            it.jid.lowercase().contains(q) ||
            it.description.lowercase().contains(q) ||
            it.subject.lowercase().contains(q)
        }
    }
}

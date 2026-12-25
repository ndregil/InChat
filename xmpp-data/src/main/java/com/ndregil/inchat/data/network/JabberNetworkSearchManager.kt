package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.DiscoveredRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manager to fetch and search public MUC rooms from https://search.jabber.network.
 * - For empty queries (full channel browsing): uses /api/1.0/rooms/unsafe -> /api/1.0/rooms
 *   with single-flight caching and /channels/{page} HTML fallback.
 * - For search queries: uses cached directory (when already warm) or fast direct server search
 *   (POST /api/1.0/search -> GET /search?q=...) with relevance-ranked pagination.
 */
class JabberNetworkSearchManager {
    companion object {
        private const val TAG = "JabberNetworkSearch"
        private const val BASE_URL = "https://search.jabber.network"
        private const val API_ROOMS_UNSAFE_URL = "$BASE_URL/api/1.0/rooms/unsafe"
        private const val API_ROOMS_SAFE_URL = "$BASE_URL/api/1.0/rooms"
        private const val API_SEARCH_URL = "$BASE_URL/api/1.0/search"
        const val PAGE_SIZE = 25
        private const val API_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val QUERY_CACHE_TTL_MS = 2 * 60 * 1000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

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
        val nextPageUrl: String? = null,
        val errorMessage: String? = null
    )

    private data class CachedQueryEntry(
        val rooms: List<DiscoveredRoom>,
        val languages: Map<String, String>,
        val tags: Map<String, List<String>>,
        val fetchedAtMs: Long
    )

    private data class DirectoryIndex(
        val rooms: List<DiscoveredRoom>,
        val languages: Map<String, String>,
        val tags: Map<String, List<String>>
    )

    private data class HttpFetchResult(
        val isSuccess: Boolean,
        val statusCode: Int,
        val finalUrl: String,
        val body: String
    )

    private val searchClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val bulkClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheLock = Any()
    private val apiFetchMutex = Mutex()
    private var inFlightDirectoryFetch: Deferred<Pair<DirectoryIndex, Boolean>>? = null
    private var cachedApiRooms: List<DiscoveredRoom> = emptyList()
    private var cachedApiLanguages: Map<String, String> = emptyMap()
    private var cachedApiTags: Map<String, List<String>> = emptyMap()
    private var cachedApiFetchedAtMs: Long = 0L
    private val cachedQueryResults = mutableMapOf<String, CachedQueryEntry>()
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

        if (trimmedQuery.isNotBlank()) {
            return@withContext searchWithQuery(
                trimmedQuery = trimmedQuery,
                safePage = safePage,
                pageUrl = pageUrl,
                forceRefresh = forceRefresh
            )
        }

        // Empty query (full channel directory): prefer bulk JSON API for deterministic multi-page slicing
        val (apiDirectory, apiFetchFailed) = getOrFetchApiDirectoryWithStatus(forceRefresh = forceRefresh)
        if (apiDirectory.rooms.isNotEmpty()) {
            val paged = paginateRooms(
                allRooms = apiDirectory.rooms,
                roomLanguages = apiDirectory.languages,
                roomTags = apiDirectory.tags,
                query = "",
                page = safePage
            )
            Log.i(
                TAG,
                "API directory page=$safePage -> ${paged.rooms.size} rooms (hasNext=${paged.hasNextPage})"
            )
            val errMsg = if (forceRefresh && apiFetchFailed) "Gagal memperbarui direktori dari server; menampilkan data cache." else null
            return@withContext Result.success(paged.copy(errorMessage = errMsg))
        }

        // Fallback for empty query: HTML /channels/{page}
        val htmlResult = fetchHtmlPaged(
            trimmedQuery = "",
            safePage = safePage,
            pageUrl = pageUrl
        )
        val htmlPaged = htmlResult.getOrNull()
        if (htmlPaged != null && htmlPaged.rooms.isNotEmpty()) {
            return@withContext htmlResult
        }

        if (safePage == 1 && pageUrl == null) {
            return@withContext Result.success(
                PagedDirectoryResult(
                    rooms = CURATED_PUBLIC_ROOMS,
                    currentPage = 1,
                    hasNextPage = false
                )
            )
        }
        return@withContext Result.success(
            PagedDirectoryResult(
                rooms = emptyList(),
                currentPage = safePage,
                hasNextPage = false
            )
        )
    }

    private suspend fun searchWithQuery(
        trimmedQuery: String,
        safePage: Int,
        pageUrl: String?,
        forceRefresh: Boolean
    ): Result<PagedDirectoryResult> {
        val now = System.currentTimeMillis()
        val queryKey = trimmedQuery.lowercase(Locale.ROOT)

        // 1. If full API index is already warm in memory and not force-refreshing, slice with relevance ranking
        val warmIndex = synchronized(cacheLock) {
            if (!forceRefresh && cachedApiRooms.isNotEmpty() && (now - cachedApiFetchedAtMs) < API_CACHE_TTL_MS) {
                DirectoryIndex(cachedApiRooms, cachedApiLanguages, cachedApiTags)
            } else null
        }
        if (warmIndex != null) {
            val paged = paginateRooms(
                allRooms = warmIndex.rooms,
                roomLanguages = warmIndex.languages,
                roomTags = warmIndex.tags,
                query = trimmedQuery,
                page = safePage
            )
            Log.i(TAG, "Warm directory search page=$safePage query='$trimmedQuery' -> ${paged.rooms.size} rooms")
            return Result.success(paged)
        }

        // 2. Check cached server query results for fast deterministic pagination (when not force-refreshing)
        if (!forceRefresh) {
            val cachedQuery = synchronized(cacheLock) {
                cachedQueryResults[queryKey]?.takeIf { (now - it.fetchedAtMs) < QUERY_CACHE_TTL_MS }
            }
            if (cachedQuery != null && cachedQuery.rooms.isNotEmpty()) {
                val paged = paginateRooms(
                    allRooms = cachedQuery.rooms,
                    roomLanguages = cachedQuery.languages,
                    roomTags = cachedQuery.tags,
                    query = trimmedQuery,
                    page = safePage
                )
                return Result.success(paged)
            }
        } else {
            synchronized(cacheLock) {
                cachedQueryResults.remove(queryKey)
            }
        }

        // 3. If full JSON directory fetch is already in flight, wait briefly (not full 25s) so fast direct search isn't stalled.
        var directoryAlreadyAwaited = false
        val existingInFlight = synchronized(cacheLock) { inFlightDirectoryFetch?.takeIf { it.isActive } }
        if (!forceRefresh && existingInFlight != null) {
            val fetchedIndex = kotlinx.coroutines.withTimeoutOrNull(2_500L) {
                existingInFlight.await().first
            }
            if (fetchedIndex != null) {
                directoryAlreadyAwaited = true
                if (fetchedIndex.rooms.isNotEmpty()) {
                    val paged = paginateRooms(
                        allRooms = fetchedIndex.rooms,
                        roomLanguages = fetchedIndex.languages,
                        roomTags = fetchedIndex.tags,
                        query = trimmedQuery,
                        page = safePage
                    )
                    Log.i(TAG, "Awaited directory search page=$safePage query='$trimmedQuery' -> ${paged.rooms.size} rooms")
                    return Result.success(paged)
                }
            }
        }

        // 4. Direct fast Muclumbus JSON search API (only accept results that actually match the query)
        var anyNetworkSucceeded = false
        val apiSearchOutcome = fetchDirectApiSearch(trimmedQuery)
        if (apiSearchOutcome.first) {
            anyNetworkSucceeded = true
        }
        val apiSearchIndex = apiSearchOutcome.second
        if (apiSearchIndex.rooms.isNotEmpty()) {
            val matched = rankRoomsForQuery(
                rooms = apiSearchIndex.rooms,
                roomLanguages = apiSearchIndex.languages,
                roomTags = apiSearchIndex.tags,
                query = trimmedQuery,
                requireLocalMatch = true
            )
            if (matched.isNotEmpty()) {
                synchronized(cacheLock) {
                    cachedQueryResults[queryKey] = CachedQueryEntry(
                        rooms = matched,
                        languages = apiSearchIndex.languages,
                        tags = apiSearchIndex.tags,
                        fetchedAtMs = System.currentTimeMillis()
                    )
                }
                val paged = sliceRoomsPage(matched, safePage, PAGE_SIZE)
                Log.i(TAG, "Direct API search query='$trimmedQuery' page=$safePage -> ${paged.rooms.size} rooms")
                return Result.success(paged)
            }
        }

        // 5. Fallback to full JSON directory (single-flight, survives keystroke cancellation)
        if (!directoryAlreadyAwaited) {
            val (fetchedIndex, dirFailed) = getOrFetchApiDirectoryWithStatus(forceRefresh = forceRefresh)
            if (fetchedIndex.rooms.isNotEmpty()) {
                val paged = paginateRooms(
                    allRooms = fetchedIndex.rooms,
                    roomLanguages = fetchedIndex.languages,
                    roomTags = fetchedIndex.tags,
                    query = trimmedQuery,
                    page = safePage
                )
                Log.i(TAG, "Directory search query='$trimmedQuery' page=$safePage -> ${paged.rooms.size} rooms")
                val errMsg = if (forceRefresh && dirFailed) "Gagal memperbarui hasil pencarian; menampilkan data cache." else null
                return Result.success(paged.copy(errorMessage = errMsg))
            }
        }

        // 6. Direct HTML search fallback (GET /search?q=...) with local match validation
        val htmlOutcome = fetchHtmlSearchPaged(
            trimmedQuery = trimmedQuery,
            safePage = safePage,
            pageUrl = pageUrl
        )
        if (htmlOutcome.first) {
            anyNetworkSucceeded = true
        }
        val htmlPaged = htmlOutcome.second
        if (htmlPaged != null && htmlPaged.rooms.isNotEmpty()) {
            val matchedHtml = rankRoomsForQuery(
                rooms = htmlPaged.rooms,
                roomLanguages = emptyMap(),
                roomTags = emptyMap(),
                query = trimmedQuery,
                requireLocalMatch = true
            )
            if (matchedHtml.isNotEmpty()) {
                Log.i(TAG, "Direct HTML search query='$trimmedQuery' page=$safePage -> ${matchedHtml.size} rooms")
                return Result.success(htmlPaged.copy(rooms = matchedHtml))
            }
        }

        // 7. If the server responded HTTP 200 with genuinely 0 matches, return empty instead of unrelated curated items
        if (anyNetworkSucceeded) {
            return Result.success(
                PagedDirectoryResult(
                    rooms = emptyList(),
                    currentPage = safePage,
                    hasNextPage = false
                )
            )
        }

        // 8. Offline/network-error fallback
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

    private suspend fun fetchDirectApiSearch(trimmedQuery: String): Pair<Boolean, DirectoryIndex> {
        var anyHttpSuccess = false
        // Muclumbus / XEP-0433 compatible POST /api/1.0/search payloads
        val payloads = listOf(
            JSONObject().apply {
                put("keywords", trimmedQuery)
                put("sinname", true)
                put("sindescription", true)
                put("sinaddress", true)
                put("min_users", 0)
            }.toString(),
            JSONObject().apply {
                put("q", trimmedQuery)
                put("min_users", 0)
            }.toString()
        )
        for (payload in payloads) {
            try {
                val request = Request.Builder()
                    .url(API_SEARCH_URL)
                    .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                    .header("User-Agent", "InChat/1.0 (Android; XMPP Public Search)")
                    .header("Accept", "application/json")
                    .build()
                val result = executeCancellable(searchClient, request)
                if (result.statusCode == 404 || result.statusCode == 405) {
                    // POST method unsupported; skip remaining POST payloads and still try GET fallback below
                    break
                }
                if (result.isSuccess) {
                    anyHttpSuccess = true
                    if (result.body.isNotBlank()) {
                        val parsed = parseJsonDirectoryWithTags(result.body)
                        if (parsed.rooms.isNotEmpty()) {
                            return true to parsed
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "POST $API_SEARCH_URL failed: ${e.message}")
            }
        }

        // Try GET /api/1.0/search?q=... as secondary API endpoint
        try {
            val encoded = java.net.URLEncoder.encode(trimmedQuery, "UTF-8")
            val request = Request.Builder()
                .url("$API_SEARCH_URL?q=$encoded")
                .header("User-Agent", "InChat/1.0 (Android; XMPP Public Search)")
                .header("Accept", "application/json")
                .build()
            val result = executeCancellable(searchClient, request)
            if (result.isSuccess) {
                anyHttpSuccess = true
                if (result.body.isNotBlank()) {
                    val parsed = parseJsonDirectoryWithTags(result.body)
                    if (parsed.rooms.isNotEmpty()) {
                        return true to parsed
                    }
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w(TAG, "GET $API_SEARCH_URL failed: ${e.message}")
        }

        return anyHttpSuccess to DirectoryIndex(emptyList(), emptyMap(), emptyMap())
    }

    private suspend fun getOrFetchApiDirectoryWithStatus(forceRefresh: Boolean): Pair<DirectoryIndex, Boolean> {
        val now = System.currentTimeMillis()
        val deferred = synchronized(cacheLock) {
            if (!forceRefresh && cachedApiRooms.isNotEmpty() && (now - cachedApiFetchedAtMs) < API_CACHE_TTL_MS) {
                return DirectoryIndex(cachedApiRooms, cachedApiLanguages, cachedApiTags) to false
            }
            val current = inFlightDirectoryFetch
            if (current != null && current.isActive && !forceRefresh) {
                current
            } else {
                val job = backgroundScope.async {
                    apiFetchMutex.withLock {
                        val recheckNow = System.currentTimeMillis()
                        synchronized(cacheLock) {
                            if (!forceRefresh && cachedApiRooms.isNotEmpty() && (recheckNow - cachedApiFetchedAtMs) < API_CACHE_TTL_MS) {
                                return@withLock DirectoryIndex(cachedApiRooms, cachedApiLanguages, cachedApiTags) to false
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
                                val result = executeCancellable(bulkClient, request)
                                if (!result.isSuccess) {
                                    Log.w(TAG, "API $endpoint returned HTTP ${result.statusCode}")
                                    continue
                                }
                                if (result.body.isBlank()) continue
                                val parsed = parseJsonDirectoryWithTags(result.body)
                                if (parsed.rooms.isNotEmpty()) {
                                    synchronized(cacheLock) {
                                        cachedApiRooms = parsed.rooms
                                        cachedApiLanguages = parsed.languages
                                        cachedApiTags = parsed.tags
                                        cachedApiFetchedAtMs = System.currentTimeMillis()
                                    }
                                    Log.i(TAG, "Cached ${parsed.rooms.size} rooms from $endpoint")
                                    return@withLock parsed to false
                                }
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException) throw e
                                Log.w(TAG, "Failed fetching JSON directory from $endpoint: ${e.message}")
                            }
                        }

                        synchronized(cacheLock) {
                            if (cachedApiRooms.isNotEmpty()) {
                                return@withLock DirectoryIndex(cachedApiRooms, cachedApiLanguages, cachedApiTags) to true
                            }
                        }
                        DirectoryIndex(emptyList(), emptyMap(), emptyMap()) to true
                    }
                }
                inFlightDirectoryFetch = job
                job.invokeOnCompletion {
                    synchronized(cacheLock) {
                        if (inFlightDirectoryFetch === job) {
                            inFlightDirectoryFetch = null
                        }
                    }
                }
                job
            }
        }
        return deferred.await()
    }

    private suspend fun executeCancellable(httpClient: OkHttpClient, request: Request): HttpFetchResult =
        suspendCancellableCoroutine { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val bodyStr = try {
                            res.body?.string().orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        val fetchResult = HttpFetchResult(
                            isSuccess = res.isSuccessful,
                            statusCode = res.code,
                            finalUrl = res.request.url.toString(),
                            body = bodyStr
                        )
                        if (cont.isActive) {
                            cont.resume(fetchResult)
                        }
                    }
                }
            })
        }

    fun parseJsonDirectoryResponse(jsonBody: String): Pair<List<DiscoveredRoom>, Map<String, String>> {
        val parsed = parseJsonDirectoryWithTags(jsonBody)
        return parsed.rooms to parsed.languages
    }

    private fun parseJsonDirectoryWithTags(jsonBody: String): DirectoryIndex {
        val trimmed = jsonBody.trim()
        if (trimmed.isEmpty()) return DirectoryIndex(emptyList(), emptyMap(), emptyMap())

        val root = try {
            JSONTokener(trimmed).nextValue()
        } catch (e: Exception) {
            Log.w(TAG, "Invalid JSON directory response: ${e.message}")
            return DirectoryIndex(emptyList(), emptyMap(), emptyMap())
        }

        val itemsArray: JSONArray? = when (root) {
            is JSONArray -> root
            is JSONObject -> {
                root.optJSONArray("items")
                    ?: root.optJSONArray("rooms")
                    ?: root.optJSONArray("results")
                    ?: root.optJSONArray("channels")
                    ?: root.optJSONArray("data")
                    ?: root.optJSONObject("result")?.let { resObj ->
                        resObj.optJSONArray("items")
                            ?: resObj.optJSONArray("rooms")
                            ?: resObj.optJSONArray("results")
                    }
            }
            else -> null
        }
        if (itemsArray == null || itemsArray.length() == 0) {
            return DirectoryIndex(emptyList(), emptyMap(), emptyMap())
        }

        val rooms = ArrayList<DiscoveredRoom>(itemsArray.length())
        val seenJids = HashSet<String>(itemsArray.length())
        val languages = HashMap<String, String>(itemsArray.length())
        val tagsMap = HashMap<String, List<String>>()

        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            val rawJid = firstNonBlankString(obj, "address", "jid", "room", "room_jid", "muc")
                .removePrefix("xmpp:")
                .substringBefore("?")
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

            val tagsArr = obj.optJSONArray("tags")
            if (tagsArr != null && tagsArr.length() > 0) {
                val roomTags = ArrayList<String>(tagsArr.length())
                for (tIdx in 0 until tagsArr.length()) {
                    val tagVal = tagsArr.optString(tIdx, "").trim()
                    if (tagVal.isNotBlank()) roomTags.add(tagVal.lowercase(Locale.ROOT))
                }
                if (roomTags.isNotEmpty()) {
                    tagsMap[dedupKey] = roomTags
                }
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
        return DirectoryIndex(sorted, languages, tagsMap)
    }

    fun paginateRooms(
        allRooms: List<DiscoveredRoom>,
        roomLanguages: Map<String, String> = emptyMap(),
        query: String,
        page: Int,
        pageSize: Int = PAGE_SIZE
    ): PagedDirectoryResult = paginateRooms(
        allRooms = allRooms,
        roomLanguages = roomLanguages,
        roomTags = emptyMap(),
        query = query,
        page = page,
        pageSize = pageSize
    )

    private fun paginateRooms(
        allRooms: List<DiscoveredRoom>,
        roomLanguages: Map<String, String>,
        roomTags: Map<String, List<String>>,
        query: String,
        page: Int,
        pageSize: Int = PAGE_SIZE
    ): PagedDirectoryResult {
        val cleanQuery = query.trim()
        val ranked = if (cleanQuery.isBlank()) {
            allRooms
        } else {
            rankRoomsForQuery(
                rooms = allRooms,
                roomLanguages = roomLanguages,
                roomTags = roomTags,
                query = cleanQuery,
                requireLocalMatch = true
            )
        }
        return sliceRoomsPage(ranked, page, pageSize)
    }

    private fun sliceRoomsPage(
        rooms: List<DiscoveredRoom>,
        page: Int,
        pageSize: Int
    ): PagedDirectoryResult {
        val safePage = page.coerceAtLeast(1)
        val safeSize = pageSize.coerceAtLeast(1)
        val fromIndex = (safePage - 1) * safeSize
        if (fromIndex >= rooms.size) {
            return PagedDirectoryResult(
                rooms = emptyList(),
                currentPage = safePage,
                hasNextPage = false
            )
        }
        val toIndex = minOf(fromIndex + safeSize, rooms.size)
        return PagedDirectoryResult(
            rooms = rooms.subList(fromIndex, toIndex),
            currentPage = safePage,
            hasNextPage = toIndex < rooms.size
        )
    }

    private fun rankRoomsForQuery(
        rooms: List<DiscoveredRoom>,
        roomLanguages: Map<String, String>,
        roomTags: Map<String, List<String>>,
        query: String,
        requireLocalMatch: Boolean
    ): List<DiscoveredRoom> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return rooms

        val rawTokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        val langFilters = mutableListOf<String>()
        val textTokens = mutableListOf<String>()
        for (token in rawTokens) {
            if (token.startsWith("lang:", ignoreCase = true)) {
                val langCode = token.substringAfter(":").trim().lowercase(Locale.ROOT)
                if (langCode.isNotBlank()) langFilters.add(langCode)
            } else {
                val cleaned = token.removePrefix("#")
                if (cleaned.isNotBlank()) textTokens.add(cleaned)
            }
        }

        val fullTextQuery = textTokens.joinToString(" ").lowercase(Locale.ROOT)
        val scored = ArrayList<Pair<DiscoveredRoom, Int>>(rooms.size)

        for (room in rooms) {
            val jidLower = room.jid.lowercase(Locale.ROOT)
            val lang = roomLanguages[jidLower].orEmpty()
            val tags = roomTags[jidLower].orEmpty()

            if (langFilters.isNotEmpty() && langFilters.none { target -> lang == target || lang.startsWith("$target-") }) {
                if (requireLocalMatch) continue
            }

            val score = computeRelevanceScore(
                room = room,
                lang = lang,
                tags = tags,
                textTokens = textTokens,
                fullTextQuery = fullTextQuery,
                requireAllTokens = requireLocalMatch
            )

            if (score > 0 || !requireLocalMatch) {
                scored.add(room to score)
            }
        }

        // Fallback: if strict short-token matching yielded nothing, retry allowing substring description matches
        if (scored.isEmpty() && requireLocalMatch && textTokens.any { it.length <= 2 }) {
            for (room in rooms) {
                val jidLower = room.jid.lowercase(Locale.ROOT)
                val lang = roomLanguages[jidLower].orEmpty()
                val tags = roomTags[jidLower].orEmpty()
                if (langFilters.isNotEmpty() && langFilters.none { target -> lang == target || lang.startsWith("$target-") }) {
                    continue
                }
                val score = computeRelevanceScore(
                    room = room,
                    lang = lang,
                    tags = tags,
                    textTokens = textTokens,
                    fullTextQuery = fullTextQuery,
                    requireAllTokens = true,
                    allowShortSubstringInDesc = true
                )
                if (score > 0) scored.add(room to score)
            }
        }

        return scored
            .sortedWith(
                compareByDescending<Pair<DiscoveredRoom, Int>> { it.first.occupantsCount }
                    .thenByDescending { it.second }
                    .thenBy { it.first.name.lowercase(Locale.ROOT) }
                    .thenBy { it.first.jid.lowercase(Locale.ROOT) }
            )
            .map { it.first }
    }

    private fun computeRelevanceScore(
        room: DiscoveredRoom,
        lang: String,
        tags: List<String>,
        textTokens: List<String>,
        fullTextQuery: String,
        requireAllTokens: Boolean,
        allowShortSubstringInDesc: Boolean = false
    ): Int {
        if (textTokens.isEmpty()) {
            // Pure lang:xx query
            return 1000 + minOf(room.occupantsCount, 999)
        }

        val nameLower = room.name.lowercase(Locale.ROOT)
        val jidLower = room.jid.lowercase(Locale.ROOT)
        val jidLocalLower = jidLower.substringBefore("@")
        val jidDomainLower = jidLower.substringAfter("@", "")
        val descLower = room.description.lowercase(Locale.ROOT)
        val subjLower = room.subject.lowercase(Locale.ROOT)

        var totalScore = 0

        if (fullTextQuery.isNotBlank()) {
            when {
                nameLower == fullTextQuery -> totalScore += 10_000
                jidLower == fullTextQuery || jidLocalLower == fullTextQuery -> totalScore += 9_500
                (fullTextQuery.length >= 3 || allowShortSubstringInDesc) && nameLower.startsWith(fullTextQuery) -> totalScore += 5_000
                (fullTextQuery.length >= 3 || allowShortSubstringInDesc) && jidLocalLower.startsWith(fullTextQuery) -> totalScore += 4_500
                (fullTextQuery.length >= 3 || allowShortSubstringInDesc) && nameLower.contains(fullTextQuery) -> totalScore += 2_200
                (fullTextQuery.length >= 3 || allowShortSubstringInDesc) && jidLower.contains(fullTextQuery) -> totalScore += 1_800
            }
        }

        for (tokenRaw in textTokens) {
            val token = tokenRaw.lowercase(Locale.ROOT)
            val isShort = token.length <= 2
            var tokenScore = 0

            if (nameLower == token) tokenScore = maxOf(tokenScore, 4000)
            if (jidLocalLower == token || jidLower == token) tokenScore = maxOf(tokenScore, 3800)

            if (containsWord(nameLower, token)) tokenScore = maxOf(tokenScore, 2200)
            if (containsWord(jidLocalLower, token)) tokenScore = maxOf(tokenScore, 1900)
            if (jidDomainLower.contains(token) && token.length >= 3) tokenScore = maxOf(tokenScore, 900)

            if ((!isShort || allowShortSubstringInDesc) && nameLower.contains(token)) {
                tokenScore = maxOf(tokenScore, if (isShort) 650 else 1200)
            }
            if ((!isShort || allowShortSubstringInDesc) && jidLower.contains(token)) {
                tokenScore = maxOf(tokenScore, if (isShort) 550 else 950)
            }

            if (tags.any { it == token }) tokenScore = maxOf(tokenScore, 900)
            else if (!isShort && tags.any { it.contains(token) }) tokenScore = maxOf(tokenScore, 500)

            if (lang.isNotBlank() && (lang == token || lang.startsWith("$token-"))) {
                tokenScore = maxOf(tokenScore, 700)
            }

            if (containsWord(descLower, token) || containsWord(subjLower, token)) {
                tokenScore = maxOf(tokenScore, 320)
            } else if ((!isShort || allowShortSubstringInDesc) && (descLower.contains(token) || subjLower.contains(token))) {
                tokenScore = maxOf(tokenScore, 60)
            }

            if (tokenScore == 0) {
                if (requireAllTokens) return 0
            } else {
                totalScore += tokenScore
            }
        }

        if (totalScore == 0) return 0
        // Bounded popularity tie-breaker so high-occupant unrelated rooms cannot outrank exact name/JID matches
        return totalScore + minOf(room.occupantsCount, 800)
    }

    private fun containsWord(text: String, word: String): Boolean {
        if (text.isEmpty() || word.isEmpty()) return false
        var index = text.indexOf(word)
        while (index >= 0) {
            val beforeOk = index == 0 || !text[index - 1].isLetterOrDigit()
            val afterIdx = index + word.length
            val afterOk = afterIdx == text.length || !text[afterIdx].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            index = text.indexOf(word, startIndex = index + 1)
        }
        return false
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

    private suspend fun fetchHtmlPaged(
        trimmedQuery: String,
        safePage: Int,
        pageUrl: String?
    ): Result<PagedDirectoryResult> {
        val outcome = fetchHtmlSearchPaged(trimmedQuery, safePage, pageUrl)
        val paged = outcome.second
        if (paged != null) {
            return Result.success(paged)
        }
        return Result.success(
            PagedDirectoryResult(
                rooms = emptyList(),
                currentPage = safePage,
                hasNextPage = false
            )
        )
    }

    private suspend fun fetchHtmlSearchPaged(
        trimmedQuery: String,
        safePage: Int,
        pageUrl: String?
    ): Pair<Boolean, PagedDirectoryResult?> {
        val candidateUrls = buildHtmlCandidateUrls(trimmedQuery, safePage, pageUrl)
        val page1Jids = synchronized(cacheLock) {
            cachedHtmlPage1Jids[trimmedQuery.lowercase(Locale.ROOT)].orEmpty()
        }
        var anyHttp200 = false

        for (url in candidateUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "InChat/1.0 (Android; XMPP Public Search)")
                    .header("Accept", "text/html,application/xhtml+xml")
                    .build()

                val res = executeCancellable(searchClient, request)
                if (!res.isSuccess) {
                    Log.w(TAG, "HTTP error ${res.statusCode} from $url")
                    continue
                }
                anyHttp200 = true
                val finalUrl = res.finalUrl
                val html = res.body
                val parsedRooms = parseHtmlRoomCards(html)
                if (parsedRooms.isEmpty()) continue

                if (safePage == 1) {
                    val jidSet = parsedRooms.map { it.jid.lowercase(Locale.ROOT) }.toSet()
                    synchronized(cacheLock) {
                        cachedHtmlPage1Jids[trimmedQuery.lowercase(Locale.ROOT)] = jidSet
                    }
                    val nextUrl = parseNextPageUrl(html, trimmedQuery, safePage, parsedRooms.size)
                        ?.takeUnless { it.equals(finalUrl, ignoreCase = true) || it.equals(url, ignoreCase = true) }
                    Log.i(TAG, "HTML parsed ${parsedRooms.size} rooms from $finalUrl (page=1, hasNext=${nextUrl != null})")
                    return true to PagedDirectoryResult(
                        rooms = parsedRooms,
                        currentPage = 1,
                        hasNextPage = nextUrl != null,
                        nextPageUrl = nextUrl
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
                    continue
                }

                val nextUrl = parseNextPageUrl(html, trimmedQuery, safePage, parsedRooms.size)
                    ?.takeUnless { it.equals(finalUrl, ignoreCase = true) || it.equals(url, ignoreCase = true) }
                Log.i(TAG, "HTML parsed ${distinctNewRooms.size} new rooms from $finalUrl (page=$safePage)")
                return true to PagedDirectoryResult(
                    rooms = distinctNewRooms,
                    currentPage = safePage,
                    hasNextPage = nextUrl != null,
                    nextPageUrl = nextUrl
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "HTML fetch failed for $url: ${e.message}")
            }
        }

        return anyHttp200 to null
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

    fun parseHtmlRoomCards(html: String): List<DiscoveredRoom> {
        val rooms = mutableListOf<DiscoveredRoom>()
        val seenJids = HashSet<String>()
        val cardStartRegex = Regex(
            "<(?:li|div|article|tr)\\b[^>]*class=['\"][^'\"]*\\broomcard\\b[^'\"]*['\"][^>]*>",
            RegexOption.IGNORE_CASE
        )
        val starts = cardStartRegex.findAll(html).toList()

        val jidPattern = Pattern.compile("href=['\"]xmpp:([^?\"#\\s]+)(?:\\?[^'\"#\\s]*)?['\"]", Pattern.CASE_INSENSITIVE)
        val altJidPattern = Pattern.compile("class=['\"][^'\"]*\\baddress\\b[^'\"]*['\"][^>]*>([^<]+)<", Pattern.CASE_INSENSITIVE)
        val titlePattern = Pattern.compile("<h[234][^>]*>(.*?)</h[234]>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val usersPattern = Pattern.compile("data-content=['\"](\\d+)['\"]", Pattern.CASE_INSENSITIVE)
        val altUsersPattern = Pattern.compile("(\\d+)\\s*(?:users|occupants|members|online)", Pattern.CASE_INSENSITIVE)
        val descrPattern = Pattern.compile("<p[^>]*class=['\"][^'\"]*\\bdescr\\b[^'\"]*['\"][^>]*>(.*?)</p>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val altDescrPattern = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.DOTALL or Pattern.CASE_INSENSITIVE)
        val imgPattern = Pattern.compile("<img[^>]+(?:src|data-src)=['\"]?([^'\"\\s>]+)['\"]?", Pattern.CASE_INSENSITIVE)

        fun parseCardBlock(cardHtml: String) {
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
            if (jid.isBlank() || !jid.contains("@")) return
            val dedupKey = jid.lowercase(Locale.ROOT)
            if (!seenJids.add(dedupKey)) return

            var name = jid.substringBefore("@")
            val titleMatcher = titlePattern.matcher(cardHtml)
            if (titleMatcher.find()) {
                val cleanTitle = cleanHtml(titleMatcher.group(1) ?: "")
                if (cleanTitle.isNotBlank()) name = cleanTitle
            }

            var occupantsCount = 0
            val usersMatcher = usersPattern.matcher(cardHtml)
            if (usersMatcher.find()) {
                occupantsCount = usersMatcher.group(1)?.toIntOrNull() ?: 0
            } else {
                val altUsersMatcher = altUsersPattern.matcher(cleanHtml(cardHtml))
                if (altUsersMatcher.find()) {
                    occupantsCount = altUsersMatcher.group(1)?.toIntOrNull() ?: 0
                }
            }

            var description = ""
            val descrMatcher = descrPattern.matcher(cardHtml)
            if (descrMatcher.find()) {
                description = cleanHtml(descrMatcher.group(1) ?: "")
            } else {
                val altDescrMatcher = altDescrPattern.matcher(cardHtml)
                if (altDescrMatcher.find()) {
                    val candidate = cleanHtml(altDescrMatcher.group(1) ?: "")
                    if (!candidate.equals(jid, ignoreCase = true) && !candidate.equals(name, ignoreCase = true)) {
                        description = candidate
                    }
                }
            }

            var avatarUrl: String? = null
            val imgMatcher = imgPattern.matcher(cardHtml)
            while (imgMatcher.find()) {
                val normalized = normalizeImageUrl(imgMatcher.group(1)?.trim().orEmpty())
                if (normalized != null) {
                    avatarUrl = normalized
                    break
                }
            }

            rooms.add(
                DiscoveredRoom(
                    jid = jid,
                    name = name,
                    serviceJid = jid.substringAfter("@"),
                    description = description,
                    occupantsCount = occupantsCount,
                    subject = description.take(60),
                    isPasswordProtected = cardHtml.contains("icon-lock", ignoreCase = true) ||
                        cardHtml.contains("fa-lock", ignoreCase = true) ||
                        cardHtml.contains("password-protected", ignoreCase = true) ||
                        cardHtml.contains("password_protected", ignoreCase = true),
                    isMembersOnly = cardHtml.contains("members_only", ignoreCase = true) ||
                        cardHtml.contains("members-only", ignoreCase = true),
                    isPersistent = true,
                    avatarUrl = avatarUrl
                )
            )
        }

        if (starts.isNotEmpty()) {
            for (i in starts.indices) {
                val startIdx = starts[i].range.last + 1
                val endIdx = if (i + 1 < starts.size) starts[i + 1].range.first else html.length
                if (startIdx >= endIdx) continue
                parseCardBlock(html.substring(startIdx, endIdx))
            }
            if (rooms.isNotEmpty()) return rooms
        }

        // Resilient fallback if HTML template changed from class="roomcard": extract context around xmpp:...?join links
        val xmppLinkRegex = Regex("href=['\"]xmpp:([^?\"#\\s]+)\\?join['\"]", RegexOption.IGNORE_CASE)
        val linkMatches = xmppLinkRegex.findAll(html).toList()
        for (match in linkMatches) {
            val anchorIdx = match.range.first
            val liStart = html.lastIndexOf("<li", anchorIdx, ignoreCase = true)
            val divStart = html.lastIndexOf("<div", anchorIdx, ignoreCase = true)
            val blockStart = maxOf(0, maxOf(liStart, divStart).takeIf { it >= 0 && anchorIdx - it < 1200 } ?: (anchorIdx - 400))
            val liEnd = html.indexOf("</li>", anchorIdx, ignoreCase = true)
            val blockEnd = minOf(html.length, if (liEnd in (anchorIdx + 1)..(anchorIdx + 1500)) liEnd + 5 else (anchorIdx + 900))
            if (blockStart < blockEnd) {
                parseCardBlock(html.substring(blockStart, blockEnd))
            }
        }

        return rooms
    }

    private fun cleanHtml(html: String): String {
        val stripped = html
            .replace(Regex("<[^>]+>"), "") // strip HTML tags
            .replace("&apos;", "'")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&hellip;", "…")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&nbsp;", " ")
        val numericDecoded = Regex("&#(x[0-9a-fA-F]+|\\d+);").replace(stripped) { match ->
            val token = match.groupValues[1]
            val codePoint = if (token.startsWith("x", ignoreCase = true)) {
                token.substring(1).toIntOrNull(16)
            } else {
                token.toIntOrNull(10)
            }
            if (codePoint != null && Character.isValidCodePoint(codePoint)) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
        return numericDecoded.replace("&amp;", "&").trim()
    }

    private fun getFallbackRooms(query: String): List<DiscoveredRoom> {
        if (query.isBlank()) return CURATED_PUBLIC_ROOMS
        return rankRoomsForQuery(
            rooms = CURATED_PUBLIC_ROOMS,
            roomLanguages = emptyMap(),
            roomTags = emptyMap(),
            query = query,
            requireLocalMatch = true
        )
    }
}

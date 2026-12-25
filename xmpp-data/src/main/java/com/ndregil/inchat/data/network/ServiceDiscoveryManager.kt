package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.DiscoveredItem
import com.ndregil.inchat.data.model.DiscoveredRoom
import com.ndregil.inchat.data.model.ServerDiscoResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager as SmackServiceDiscoveryManager
import org.jivesoftware.smackx.disco.packet.DiscoverInfo
import org.jivesoftware.smackx.disco.packet.DiscoverItems
import org.jivesoftware.smackx.muc.MultiUserChatManager as SmackMultiUserChatManager
import org.jivesoftware.smackx.muc.RoomInfo
import org.jxmpp.jid.DomainBareJid
import org.jxmpp.jid.EntityBareJid
import org.jxmpp.jid.impl.JidCreate
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Manager class implementing XMPP Service Discovery (XEP-0030) and MUC Room Discovery.
 */
class ServiceDiscoveryManager(
    private val connectionManager: XmppConnectionManager
) {
    companion object {
        private const val TAG = "ServiceDiscoveryManager"
        const val MUC_FEATURE_NAMESPACE = "http://jabber.org/protocol/muc"
        const val DISCO_INFO_NAMESPACE = "http://jabber.org/protocol/disco#info"
        const val DISCO_ITEMS_NAMESPACE = "http://jabber.org/protocol/disco#items"
        private const val DISCO_TIMEOUT_MS = 8_000L
        private const val ROOM_INFO_ENRICH_LIMIT = 12
        private const val ROOM_INFO_ENRICH_CONCURRENCY = 4
        private const val ROOM_INFO_ENRICH_TIMEOUT_MS = 3_500L
        private val TRAILING_COUNT_REGEX = Regex("""^(.+?)\s*\((\d+)\)\s*$""")
    }

    @Volatile
    var activeLanguageCode: String = "system"

    private fun activeStrings(): com.ndregil.inchat.ui.i18n.AppStrings =
        com.ndregil.inchat.ui.i18n.getAppStrings(activeLanguageCode)

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var enrichmentJob: Job? = null
    private val discoRequestSeq = AtomicLong(0L)

    // State flow of discovered rooms
    private val _discoveredRooms = MutableStateFlow<List<DiscoveredRoom>>(emptyList())
    val discoveredRooms: StateFlow<List<DiscoveredRoom>> = _discoveredRooms.asStateFlow()

    // State flow of discovered MUC service domains
    private val _mucServiceDomains = MutableStateFlow<List<String>>(emptyList())
    val mucServiceDomains: StateFlow<List<String>> = _mucServiceDomains.asStateFlow()

    // Loading status
    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    // Manual Server Disco state
    private val _serverDiscoResult = MutableStateFlow(ServerDiscoResult())
    val serverDiscoResult: StateFlow<ServerDiscoResult> = _serverDiscoResult.asStateFlow()

    private val _isDiscoServerLoading = MutableStateFlow(false)
    val isDiscoServerLoading: StateFlow<Boolean> = _isDiscoServerLoading.asStateFlow()

    private fun getSmackDiscoManager(): SmackServiceDiscoveryManager {
        val conn = connectionManager.getRawConnection()
            ?: throw IllegalStateException("XMPP connection is not established. Please connect first.")
        if (!conn.isAuthenticated) {
            throw IllegalStateException("XMPP user is not authenticated. Please log in first.")
        }
        return SmackServiceDiscoveryManager.getInstanceFor(conn)
    }

    private fun getSmackMucManager(): SmackMultiUserChatManager {
        val conn = connectionManager.getRawConnection()
            ?: throw IllegalStateException("XMPP connection is not established. Please connect first.")
        if (!conn.isAuthenticated) {
            throw IllegalStateException("XMPP user is not authenticated. Please log in first.")
        }
        return SmackMultiUserChatManager.getInstanceFor(conn)
    }

    private fun normalizeDiscoTarget(rawTargetJid: String): String {
        val base = rawTargetJid
            .trim()
            .removePrefix("xmpp:")
            .removePrefix("XMPP:")
            .substringBefore("?")
            .substringBefore("#")
            .trim()
            .trimStart('/')
            .trimEnd('/')
        val withoutResource = if (base.contains("@") && base.contains("/")) {
            base.substringBefore("/")
        } else {
            base.substringBefore("/")
        }
        return withoutResource.trim().lowercase(Locale.ROOT)
    }

    private fun looksLikeMucService(domainOrJid: String): Boolean {
        val lower = domainOrJid.lowercase(Locale.ROOT).substringAfter("@", domainOrJid)
        return lower.startsWith("conference.") ||
            lower.startsWith("muc.") ||
            lower.startsWith("chat.") ||
            lower.startsWith("rooms.") ||
            lower.startsWith("channels.") ||
            lower.startsWith("salas.") ||
            lower.startsWith("groups.") ||
            lower.contains(".conference.") ||
            lower.contains(".muc.")
    }

    private fun parseRoomItem(item: DiscoverItems.Item, serviceJid: String): DiscoveredRoom {
        val itemJid = item.entityID.toString()
        val rawName = item.name?.trim().orEmpty()
        // Keep original room name intact so names like "Diskusi (2)" are never destructively truncated;
        // RoomInfo enrichment updates both name and occupantsCount with authoritative values.
        val cleanName = rawName.ifBlank { itemJid.substringBefore("@") }
        var parsedOccupants = 0

        if (rawName.isNotBlank()) {
            TRAILING_COUNT_REGEX.matchEntire(rawName)?.let { match ->
                val baseName = match.groupValues[1].trim()
                val count = match.groupValues[2].toIntOrNull()
                if (baseName.isNotBlank() && count != null && count >= 0) {
                    parsedOccupants = count
                }
            }
        }

        return DiscoveredRoom(
            jid = itemJid,
            name = cleanName,
            serviceJid = serviceJid,
            description = "",
            occupantsCount = parsedOccupants,
            subject = ""
        )
    }

    /**
     * Performs fast XMPP Service Discovery (disco#info + disco#items) on any target domain or service JID
     * (e.g., "jabber.ru" or "conference.jabber.ru").
     */
    suspend fun discoServer(rawTargetJid: String, node: String? = null): ServerDiscoResult = withContext(Dispatchers.IO) {
        val requestId = discoRequestSeq.incrementAndGet()
        val cleanedTarget = normalizeDiscoTarget(rawTargetJid)
        val cleanNode = node?.trim()?.takeIf { it.isNotBlank() }

        val strings = activeStrings()
        if (cleanedTarget.isBlank()) {
            val emptyResult = ServerDiscoResult(errorMessage = strings.discoEnterDomainError)
            if (discoRequestSeq.get() == requestId) {
                enrichmentJob?.cancel()
                _serverDiscoResult.value = emptyResult
                _isDiscoServerLoading.value = false
            }
            return@withContext emptyResult
        }

        if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
            val offlineResult = ServerDiscoResult(
                targetJid = cleanedTarget,
                node = cleanNode,
                errorMessage = strings.discoNotConnectedError
            )
            if (discoRequestSeq.get() == requestId) {
                enrichmentJob?.cancel()
                _serverDiscoResult.value = offlineResult
                _isDiscoServerLoading.value = false
            }
            return@withContext offlineResult
        }

        enrichmentJob?.cancel()
        _isDiscoServerLoading.value = true

        try {
            val discoManager = getSmackDiscoManager()
            val jid = JidCreate.from(cleanedTarget)

            val (infoOutcome, itemsOutcome) = coroutineScope {
                val infoDeferred = async {
                    withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                        try {
                            val info = if (cleanNode != null) discoManager.discoverInfo(jid, cleanNode)
                            else discoManager.discoverInfo(jid)
                            Result.success(info)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                }
                val itemsDeferred = async {
                    withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                        try {
                            val items = if (cleanNode != null) discoManager.discoverItems(jid, cleanNode)
                            else discoManager.discoverItems(jid)
                            Result.success(items)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                }
                infoDeferred.await() to itemsDeferred.await()
            }

            if (discoRequestSeq.get() != requestId) {
                return@withContext _serverDiscoResult.value
            }

            val infoResult = infoOutcome?.getOrNull()
            val infoError = infoOutcome?.exceptionOrNull()

            val identityLabel = infoResult?.identities
                ?.firstOrNull()
                ?.let { identity ->
                    val namePart = identity.name?.takeIf { it.isNotBlank() }
                    val typePart = listOfNotNull(identity.category, identity.type).joinToString("/")
                    namePart ?: typePart
                }
                .orEmpty()

            val featuresList = infoResult?.features?.mapNotNull { it.`var` } ?: emptyList()
            val isTargetMuc = infoResult?.identities?.any { it.category.equals("conference", ignoreCase = true) } == true ||
                featuresList.any { it.equals(MUC_FEATURE_NAMESPACE, ignoreCase = true) }
            val classifyAtAsRoom = isTargetMuc || (infoResult == null && looksLikeMucService(cleanedTarget))

            if (itemsOutcome == null) {
                val timeoutResult = ServerDiscoResult(
                    targetJid = cleanedTarget,
                    node = cleanNode,
                    serverIdentity = identityLabel,
                    features = featuresList,
                    errorMessage = String.format(strings.discoTimeoutFormat, cleanedTarget)
                )
                if (discoRequestSeq.get() == requestId) {
                    _serverDiscoResult.value = timeoutResult
                }
                return@withContext timeoutResult
            }

            val discoverItems = itemsOutcome.getOrNull()
            if (discoverItems == null) {
                val ex = itemsOutcome.exceptionOrNull() ?: infoError
                val errResult = ServerDiscoResult(
                    targetJid = cleanedTarget,
                    node = cleanNode,
                    serverIdentity = identityLabel,
                    features = featuresList,
                    errorMessage = String.format(
                        strings.discoFailedFormat,
                        cleanedTarget,
                        ex?.localizedMessage ?: strings.discoServerRejectedFallback
                    )
                )
                if (discoRequestSeq.get() == requestId) {
                    _serverDiscoResult.value = errResult
                }
                return@withContext errResult
            }

            val services = mutableListOf<DiscoveredItem>()
            val rooms = mutableListOf<DiscoveredRoom>()

            for (item in discoverItems.items) {
                val itemJid = item.entityID.toString()
                if (itemJid.contains("@") && classifyAtAsRoom) {
                    rooms.add(parseRoomItem(item, cleanedTarget))
                } else {
                    services.add(
                        DiscoveredItem(
                            jid = itemJid,
                            name = item.name?.takeIf { it.isNotBlank() } ?: itemJid,
                            node = item.node
                        )
                    )
                }
            }

            val result = ServerDiscoResult(
                targetJid = cleanedTarget,
                node = cleanNode,
                services = services,
                rooms = rooms,
                serverIdentity = identityLabel,
                features = featuresList,
                errorMessage = null
            )
            if (discoRequestSeq.get() == requestId) {
                _serverDiscoResult.value = result
                Log.i(TAG, "Disco $cleanedTarget completed: ${services.size} services, ${rooms.size} rooms")

                // Enrich top rooms even on large MUC directories without blocking UI loading state
                if (rooms.isNotEmpty()) {
                    launchRoomEnrichmentForServerDisco(requestId, cleanedTarget, cleanNode, rooms)
                }
            }

            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "discoServer error for $cleanedTarget: ${e.message}", e)
            val errResult = ServerDiscoResult(
                targetJid = cleanedTarget,
                node = cleanNode,
                errorMessage = String.format(
                    strings.discoFailedFormat,
                    cleanedTarget,
                    e.localizedMessage ?: strings.unknownErrorDefault
                )
            )
            if (discoRequestSeq.get() == requestId) {
                _serverDiscoResult.value = errResult
            }
            errResult
        } finally {
            if (discoRequestSeq.get() == requestId) {
                _isDiscoServerLoading.value = false
            }
        }
    }

    private fun launchRoomEnrichmentForServerDisco(
        requestId: Long,
        targetJid: String,
        targetNode: String?,
        initialRooms: List<DiscoveredRoom>
    ) {
        enrichmentJob = backgroundScope.launch {
            try {
                if (discoRequestSeq.get() != requestId) return@launch
                if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) return@launch
                val mucManager = getSmackMucManager()
                val toEnrich = initialRooms
                    .sortedByDescending { it.occupantsCount }
                    .take(ROOM_INFO_ENRICH_LIMIT)
                val semaphore = Semaphore(ROOM_INFO_ENRICH_CONCURRENCY)

                val enrichedMap = withTimeoutOrNull(ROOM_INFO_ENRICH_TIMEOUT_MS) {
                    coroutineScope {
                        toEnrich.map { room ->
                            async {
                                semaphore.withPermit {
                                    try {
                                        val info = mucManager.getRoomInfo(JidCreate.entityBareFrom(room.jid))
                                        room.jid to room.copy(
                                            name = info.name?.takeIf { it.isNotBlank() } ?: room.name,
                                            description = info.description ?: room.description,
                                            occupantsCount = if (info.occupantsCount >= 0) info.occupantsCount else room.occupantsCount,
                                            subject = info.subject ?: room.subject,
                                            isPasswordProtected = info.isPasswordProtected,
                                            isMembersOnly = info.isMembersOnly,
                                            isPersistent = info.isPersistent
                                        )
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            }
                        }.awaitAll().filterNotNull().toMap()
                    }
                } ?: emptyMap()

                val current = _serverDiscoResult.value
                if (enrichedMap.isNotEmpty() &&
                    discoRequestSeq.get() == requestId &&
                    current.targetJid == targetJid &&
                    current.node == targetNode
                ) {
                    val updatedRooms = current.rooms.map { room ->
                        enrichedMap[room.jid] ?: room
                    }
                    _serverDiscoResult.value = current.copy(rooms = updatedRooms)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Queries MUC service domains hosted on the connected XMPP server (e.g., "conference.example.org").
     * Uses XEP-0030 service discovery and MUC feature matching.
     */
    suspend fun findMucServices(): Result<List<String>> = withContext(Dispatchers.IO) {
        if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Not connected or authenticated"))
        }

        try {
            val smackMucManager = getSmackMucManager()
            val domains: List<DomainBareJid>? = withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                smackMucManager.mucServiceDomains
            }
            if (domains == null) {
                return@withContext Result.failure(
                    Exception(String.format(activeStrings().discoTimeoutFormat, connectionManager.currentCredentials.domain))
                )
            }
            val domainStrings = domains.map { it.toString() }.filter { it.isNotBlank() }

            val resultList = if (domainStrings.isNotEmpty()) {
                domainStrings
            } else {
                val baseDomain = connectionManager.currentCredentials.domain.trim()
                if (baseDomain.isNotBlank()) listOf("conference.$baseDomain") else emptyList()
            }

            _mucServiceDomains.value = resultList
            Log.d(TAG, "Discovered MUC service domains: $resultList")
            Result.success(resultList)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error finding MUC services via Smack: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Queries items (XEP-0030 disco#items) hosted under a given JID.
     */
    suspend fun discoverItems(targetJid: String): Result<List<DiscoveredItem>> = withContext(Dispatchers.IO) {
        if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Not connected or authenticated"))
        }

        try {
            val discoManager = getSmackDiscoManager()
            val jid = JidCreate.from(targetJid.trim())
            val discoItems: DiscoverItems = withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                discoManager.discoverItems(jid)
            } ?: return@withContext Result.failure(Exception(String.format(activeStrings().discoTimeoutFormat, targetJid)))

            val items = discoItems.items.map { item ->
                DiscoveredItem(
                    jid = item.entityID.toString(),
                    name = item.name?.takeIf { it.isNotBlank() } ?: item.entityID.toString().substringBefore("@"),
                    node = item.node
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: org.jivesoftware.smack.SmackException.NoResponseException) {
            Log.e(TAG, "Discovery items timeout on $targetJid: ${e.message}")
            Result.failure(Exception(String.format(activeStrings().discoTimeoutFormat, targetJid), e))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to discover items on $targetJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Queries information (XEP-0030 disco#info) for a specific entity JID.
     */
    suspend fun discoverInfo(targetJid: String): Result<DiscoverInfo> = withContext(Dispatchers.IO) {
        if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Not connected or authenticated"))
        }

        try {
            val discoManager = getSmackDiscoManager()
            val jid = JidCreate.from(targetJid.trim())
            val info = withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                discoManager.discoverInfo(jid)
            } ?: return@withContext Result.failure(Exception(String.format(activeStrings().discoTimeoutFormat, targetJid)))
            Result.success(info)
        } catch (e: CancellationException) {
            throw e
        } catch (e: org.jivesoftware.smack.SmackException.NoResponseException) {
            Log.e(TAG, "Discovery info timeout on $targetJid: ${e.message}")
            Result.failure(Exception(String.format(activeStrings().discoTimeoutFormat, targetJid), e))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to discover info for $targetJid: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Checks if a target JID advertises support for a specific feature namespace.
     */
    suspend fun supportsFeature(targetJid: String, featureNamespace: String): Boolean = withContext(Dispatchers.IO) {
        if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
            return@withContext false
        }
        try {
            val discoManager = getSmackDiscoManager()
            val jid = JidCreate.from(targetJid.trim())
            withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                discoManager.supportsFeature(jid, featureNamespace)
            } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error checking feature support: ${e.message}")
            false
        }
    }

    /**
     * Fetches detailed information for a specific MUC room using XEP-0045/XEP-0030 RoomInfo.
     */
    suspend fun getRoomDetails(roomJid: String): Result<DiscoveredRoom> = withContext(Dispatchers.IO) {
        if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Not connected or authenticated"))
        }

        try {
            val mucManager = getSmackMucManager()
            val bareJid: EntityBareJid = JidCreate.entityBareFrom(roomJid.trim())
            val roomInfo: RoomInfo = withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                mucManager.getRoomInfo(bareJid)
            } ?: return@withContext Result.failure(Exception(String.format(activeStrings().discoTimeoutFormat, roomJid)))

            val discoveredRoom = DiscoveredRoom(
                jid = roomInfo.room.toString(),
                name = roomInfo.name ?: roomJid.substringBefore("@"),
                serviceJid = bareJid.domain.toString(),
                description = roomInfo.description ?: "",
                occupantsCount = if (roomInfo.occupantsCount >= 0) roomInfo.occupantsCount else 0,
                subject = roomInfo.subject ?: "",
                isPasswordProtected = roomInfo.isPasswordProtected,
                isMembersOnly = roomInfo.isMembersOnly,
                isPersistent = roomInfo.isPersistent
            )

            Result.success(discoveredRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch room info for $roomJid: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Discovers available MUC chat rooms on the server or a specific MUC service quickly via disco#items.
     */
    suspend fun discoverRooms(serviceJid: String? = null): Result<List<DiscoveredRoom>> = withContext(Dispatchers.IO) {
        _isDiscovering.value = true
        try {
            if (!connectionManager.isConnected() || !connectionManager.isAuthenticated()) {
                return@withContext Result.failure(IllegalStateException("Not connected or authenticated"))
            }

            val discoManager = getSmackDiscoManager()

            val servicesToQuery = if (!serviceJid.isNullOrBlank()) {
                listOf(serviceJid.trim())
            } else {
                val foundServices = findMucServices().getOrNull().orEmpty()
                if (foundServices.isNotEmpty()) {
                    foundServices
                } else {
                    val baseDomain = connectionManager.currentCredentials.domain.trim()
                    if (baseDomain.isNotBlank()) listOf("conference.$baseDomain") else emptyList()
                }
            }

            if (servicesToQuery.isEmpty()) {
                _discoveredRooms.value = emptyList()
                return@withContext Result.failure(IllegalStateException("No MUC services available"))
            }

            val allDiscoveredRooms = mutableListOf<DiscoveredRoom>()
            var anySuccess = false
            var lastError: Exception? = null

            for (service in servicesToQuery) {
                try {
                    val serviceDomainJid = JidCreate.from(service)
                    val discoverItems = withTimeoutOrNull(DISCO_TIMEOUT_MS) {
                        discoManager.discoverItems(serviceDomainJid)
                    }
                    if (discoverItems == null) {
                        lastError = Exception(String.format(activeStrings().discoTimeoutFormat, service))
                        continue
                    }
                    anySuccess = true

                    for (item in discoverItems.items) {
                        val itemJid = item.entityID.toString()
                        if (itemJid.contains("@")) {
                            allDiscoveredRooms.add(parseRoomItem(item, service))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (serviceEx: Exception) {
                    lastError = serviceEx
                    Log.w(TAG, "Failed to query rooms from service $service: ${serviceEx.message}")
                }
            }

            val err = lastError
            if (!anySuccess && err != null) {
                return@withContext Result.failure(err)
            }

            _discoveredRooms.value = allDiscoveredRooms
            Log.i(TAG, "Fast-discovered ${allDiscoveredRooms.size} MUC rooms via disco#items")
            Result.success(allDiscoveredRooms)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Service discovery failed: ${e.message}", e)
            Result.failure(e)
        } finally {
            _isDiscovering.value = false
        }
    }
}

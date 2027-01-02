package com.ndregil.inchat.data.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smack.ConnectionConfiguration
import org.jivesoftware.smack.util.DNSUtil
import org.jivesoftware.smack.util.dns.DNSResolver
import org.jivesoftware.smack.util.dns.minidns.MiniDnsResolver
import org.jivesoftware.smack.util.rce.RemoteConnectionEndpointLookupFailure
import org.minidns.dnsname.DnsName
import org.minidns.hla.ResolverApi
import org.minidns.record.SRV
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hybrid DNS resolver for Android Smack 4.4.8:
 * - Uses MiniDNS only for SRV records (Android lacks javax.naming), with a short 60s TTL cache.
 * - Uses Android's native OS resolver (InetAddress.getAllByName) for A/AAAA records when DNSSEC is
 *   disabled, avoiding MiniDNS UDP truncation/TCP fallback delays on DNSSEC domains and matching the
 *   fast OS getaddrinfo() path used by desktop/bot XMPP clients.
 * - Supports Happy Eyeballs preferred-IP ordering and cache invalidation on network changes.
 */
object HybridAndroidDnsResolver : DNSResolver(false) {

    private const val TAG = "HybridAndroidDns"
    private const val SRV_CACHE_TTL_MS = 60_000L
    private const val PREFERRED_IP_TTL_MS = 120_000L
    private const val MAX_RACE_ENDPOINTS = 10
    private const val MAX_IPS_PER_FAMILY_PER_HOST = 2

    private data class CachedSrv(val records: List<SRV>, val cachedAtMs: Long)
    private data class CachedIp(val address: InetAddress, val cachedAtMs: Long)
    private data class ProbeResult(val candidate: Pair<String, Int>, val address: InetAddress)

    private val srvCache = ConcurrentHashMap<String, CachedSrv>()
    private val preferredIpCache = ConcurrentHashMap<String, CachedIp>()

    fun setup() {
        runCatching { MiniDnsResolver.setup() }
            .onFailure { Log.w(TAG, "MiniDnsResolver.setup() warning: ${it.message}") }
        runCatching { DNSUtil.setDNSResolver(this) }
            .onFailure { Log.w(TAG, "DNSUtil.setDNSResolver(HybridAndroidDnsResolver) warning: ${it.message}") }
    }

    fun clearCache() {
        srvCache.clear()
        preferredIpCache.clear()
    }

    fun recordPreferredAddress(host: String, address: InetAddress) {
        val key = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (key.isNotBlank()) {
            preferredIpCache[key] = CachedIp(address, System.currentTimeMillis())
        }
    }

    fun clearPreferredAddress(host: String) {
        val key = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (key.isNotBlank()) {
            preferredIpCache.remove(key)
        }
    }

    fun getPreferredAddress(host: String): InetAddress? {
        val key = host.trim().trimEnd('.').lowercase(Locale.ROOT)
        if (key.isBlank()) return null
        val cached = preferredIpCache[key] ?: return null
        if (System.currentTimeMillis() - cached.cachedAtMs > PREFERRED_IP_TTL_MS) {
            preferredIpCache.remove(key)
            return null
        }
        return cached.address
    }

    override fun lookupSrvRecords0(
        name: DnsName,
        lookupFailures: MutableList<RemoteConnectionEndpointLookupFailure>,
        dnssecMode: ConnectionConfiguration.DnssecMode
    ): Collection<SRV> {
        val key = name.ace.lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        if (dnssecMode == ConnectionConfiguration.DnssecMode.disabled) {
            val cached = srvCache[key]
            if (cached != null && (now - cached.cachedAtMs) < SRV_CACHE_TTL_MS) {
                return cached.records
            }
        }
        val result = MiniDnsResolver.getInstance().lookupSrvRecords(name, lookupFailures, dnssecMode)
        if (dnssecMode == ConnectionConfiguration.DnssecMode.disabled && !result.isNullOrEmpty()) {
            srvCache[key] = CachedSrv(result.toList(), now)
        }
        return result ?: emptyList()
    }

    override fun lookupHostAddress0(
        name: DnsName,
        lookupFailures: MutableList<RemoteConnectionEndpointLookupFailure>,
        dnssecMode: ConnectionConfiguration.DnssecMode
    ): List<InetAddress> {
        if (dnssecMode != ConnectionConfiguration.DnssecMode.disabled) {
            return MiniDnsResolver.getInstance().lookupHostAddress(name, lookupFailures, dnssecMode)
                ?: emptyList()
        }
        val host = name.ace
        val rawAddresses = try {
            InetAddress.getAllByName(host)?.toList().orEmpty()
        } catch (e: Exception) {
            lookupFailures.add(RemoteConnectionEndpointLookupFailure.DnsLookupFailure(name, e))
            // Fallback to MiniDNS only if OS resolver fails
            return try {
                MiniDnsResolver.getInstance().lookupHostAddress(name, lookupFailures, dnssecMode)
                    ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (rawAddresses.isEmpty()) return emptyList()
        return orderAddressesWithPreference(host, rawAddresses)
    }

    private fun orderAddressesWithPreference(host: String, addresses: List<InetAddress>): List<InetAddress> {
        val preferred = getPreferredAddress(host) ?: return addresses
        val preferredBytes = preferred.address
        val exact = mutableListOf<InetAddress>()
        val sameFamily = mutableListOf<InetAddress>()
        val others = mutableListOf<InetAddress>()
        val preferV4 = preferred is Inet4Address
        for (addr in addresses) {
            when {
                addr.address.contentEquals(preferredBytes) -> exact.add(addr)
                (addr is Inet4Address) == preferV4 -> sameFamily.add(addr)
                else -> others.add(addr)
            }
        }
        val ordered = ArrayList<InetAddress>(addresses.size + 1)
        if (exact.isNotEmpty()) {
            ordered.addAll(exact)
        }
        ordered.addAll(sameFamily)
        ordered.addAll(others)
        return ordered
    }

    suspend fun resolveSrvCandidates(
        queryName: String,
        timeoutMs: Long
    ): List<XmppConnectionManager.Companion.SrvCandidate> = withContext(Dispatchers.IO) {
        val key = queryName.trim().trimEnd('.').lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val cached = srvCache[key]
        if (cached != null && (now - cached.cachedAtMs) < SRV_CACHE_TTL_MS) {
            return@withContext cached.records
                .filter { it.isServiceAvailable }
                .map { srv ->
                    XmppConnectionManager.Companion.SrvCandidate(
                        targetHost = srv.target?.ace ?: "",
                        port = srv.port,
                        priority = srv.priority,
                        weight = srv.weight
                    )
                }
        }
        val rawRecords = try {
            withTimeoutOrNull(timeoutMs) {
                val result = ResolverApi.INSTANCE.resolve(queryName, SRV::class.java)
                val primary = if (result.wasSuccessful()) {
                    result.answersOrEmptySet.toList()
                } else {
                    emptyList()
                }
                if (primary.isNotEmpty()) {
                    primary
                } else {
                    runCatching {
                        MiniDnsResolver.getInstance().lookupSrvRecords(
                            DnsName.from(queryName),
                            mutableListOf(),
                            ConnectionConfiguration.DnssecMode.disabled
                        )?.toList().orEmpty()
                    }.getOrDefault(emptyList())
                }
            } ?: emptyList()
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "SRV lookup $queryName gagal: ${e.message}")
            runCatching {
                MiniDnsResolver.getInstance().lookupSrvRecords(
                    DnsName.from(queryName),
                    mutableListOf(),
                    ConnectionConfiguration.DnssecMode.disabled
                )?.toList().orEmpty()
            }.getOrDefault(emptyList())
        }
        if (rawRecords.isNotEmpty()) {
            srvCache[key] = CachedSrv(rawRecords, System.currentTimeMillis())
        }
        rawRecords
            .filter { it.isServiceAvailable }
            .map { srv ->
                XmppConnectionManager.Companion.SrvCandidate(
                    targetHost = srv.target?.ace ?: "",
                    port = srv.port,
                    priority = srv.priority,
                    weight = srv.weight
                )
            }
    }

    /**
     * Lightweight Happy Eyeballs TCP reachability probe:
     * Resolves A/AAAA via Android's native InetAddress.getAllByName() in parallel,
     * races TCP connect across IPv4 and IPv6 addresses (bounded timeout & concurrency),
     * closes all probe sockets immediately, and returns the first reachable (candidate, ip).
     */
    suspend fun raceReachableEndpoint(
        candidates: List<Pair<String, Int>>,
        perAttemptTimeoutMs: Int = 4_000,
        dnsTimeoutMs: Long = 3_500L
    ): Pair<Pair<String, Int>, InetAddress>? = withContext(Dispatchers.IO) {
        val validCandidates = candidates.filter { it.first.isNotBlank() && it.second in 1..65535 }
        if (validCandidates.isEmpty()) return@withContext null

        // Resolve A/AAAA in parallel via OS resolver
        val uniqueHosts = validCandidates.map { it.first.lowercase(Locale.ROOT) }.distinct()
        val resolvedByHost = coroutineScope {
            uniqueHosts.map { host ->
                async {
                    val addrs = try {
                        withTimeoutOrNull(dnsTimeoutMs) {
                            InetAddress.getAllByName(host)?.toList().orEmpty()
                        }.orEmpty()
                    } catch (_: Exception) {
                        emptyList()
                    }
                    host to interleaveFamilies(addrs)
                }
            }.awaitAll().toMap()
        }

        // Build interleaved (candidate, ip) list capped at MAX_RACE_ENDPOINTS
        val targets = ArrayList<Pair<Pair<String, Int>, InetAddress>>()
        for (cand in validCandidates) {
            val addrs = resolvedByHost[cand.first.lowercase(Locale.ROOT)].orEmpty()
            for (addr in addrs) {
                if (targets.size >= MAX_RACE_ENDPOINTS) break
                targets.add(cand to addr)
            }
            if (targets.size >= MAX_RACE_ENDPOINTS) break
        }
        if (targets.isEmpty()) return@withContext null
        if (targets.size == 1) {
            val only = targets.first()
            return@withContext only.first to only.second
        }

        val winnerChannel = Channel<ProbeResult>(capacity = 1)
        val finished = AtomicBoolean(false)
        val activeSockets = ConcurrentHashMap.newKeySet<Socket>()

        val winner = withTimeoutOrNull(perAttemptTimeoutMs.toLong() + 1_000L) {
            coroutineScope {
                val jobs = targets.mapIndexed { index, (cand, addr) ->
                    launch {
                        // RFC 8305-inspired small stagger so first candidate/family pair starts together
                        // without flooding extra endpoints unnecessarily.
                        if (index >= 2) {
                            kotlinx.coroutines.delay(150L * (index - 1))
                        }
                        if (finished.get()) return@launch
                        val sock = Socket()
                        activeSockets.add(sock)
                        try {
                            sock.connect(InetSocketAddress(addr, cand.second), perAttemptTimeoutMs)
                            if (finished.compareAndSet(false, true)) {
                                winnerChannel.trySend(ProbeResult(cand, addr))
                            }
                        } catch (_: Exception) {
                            // Ignored; losing/unreachable endpoint
                        } finally {
                            activeSockets.remove(sock)
                            runCatching { sock.close() }
                        }
                    }
                }
                val result = winnerChannel.receiveCatching().getOrNull()
                finished.set(true)
                activeSockets.forEach { sock -> runCatching { sock.close() } }
                jobs.forEach { it.cancel() }
                result
            }
        }
        winnerChannel.close()
        activeSockets.forEach { sock -> runCatching { sock.close() } }
        winner?.let { it.candidate to it.address }
    }

    private fun interleaveFamilies(addresses: List<InetAddress>): List<InetAddress> {
        val v4 = addresses.filterIsInstance<Inet4Address>().take(MAX_IPS_PER_FAMILY_PER_HOST)
        val v6 = addresses.filterIsInstance<Inet6Address>().take(MAX_IPS_PER_FAMILY_PER_HOST)
        val out = ArrayList<InetAddress>(v4.size + v6.size)
        val maxLen = maxOf(v4.size, v6.size)
        for (i in 0 until maxLen) {
            // Interleave IPv4 and IPv6 so a blackholed family never starves the other
            if (i < v4.size) out.add(v4[i])
            if (i < v6.size) out.add(v6[i])
        }
        return out
    }
}

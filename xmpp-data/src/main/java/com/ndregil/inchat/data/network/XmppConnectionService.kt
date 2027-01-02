package com.ndregil.inchat.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import com.ndregil.inchat.data.model.ConnectionErrorType
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.repository.XmppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Higher-level service that monitors network connectivity and manages the XMPP connection lifecycle.
 * It ensures the application maintains a persistent connection when network is available.
 */
class XmppConnectionService(
    private val context: Context,
    private val repository: XmppRepository,
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "XmppConnectionService"
        private const val RECONNECT_DELAY_MS = 8_000L
        private const val NETWORK_DEBOUNCE_MS = 2_500L
    }

    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    private var lastActiveNetwork: Network? = null

    @Volatile
    private var isNetworkAvailable: Boolean = false

    @Volatile
    private var lastHasValidatedInternet: Boolean = false

    private val probingAccounts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var isNetworkCallbackRegistered: Boolean = false

    private var connectionJob: Job? = null
    private var watchdogJob: Job? = null
    private var statusObserverJob: Job? = null
    private var networkProbeDebounceJob: Job? = null

    @Volatile
    private var isDelayingReconnect = false
    private val reconnectMutex = Mutex()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val wasUnavailable = !isNetworkAvailable
            val previousNetwork = lastActiveNetwork
            lastActiveNetwork = network
            isNetworkAvailable = true
            val isNewNetwork = previousNetwork == null || previousNetwork != network
            Log.i(TAG, "Network available: $network (isNewNetwork=$isNewNetwork, wasUnavailable=$wasUnavailable)")
            if (isNewNetwork || wasUnavailable) {
                HybridAndroidDnsResolver.clearCache()
                scheduleDebouncedNetworkProbe(network, isNew = isNewNetwork || wasUnavailable)
            }
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val hasValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val regainedInternet = hasInternet && !isNetworkAvailable
            val becameValidated = hasInternet && hasValidated && !lastHasValidatedInternet
            lastHasValidatedInternet = hasInternet && hasValidated
            if (regainedInternet || becameValidated) {
                lastActiveNetwork = network
                isNetworkAvailable = true
                Log.i(TAG, "Network capabilities gained/validated internet: $network (regained=$regainedInternet, validated=$becameValidated); scheduling debounced probe.")
                scheduleDebouncedNetworkProbe(network, isNew = true)
            }
        }

        override fun onLost(network: Network) {
            Log.i(TAG, "Network lost: $network")
            val cm = connectivityManager
            val currentActive = runCatching { cm?.activeNetwork }.getOrNull()
            if (lastActiveNetwork == network || currentActive == null) {
                lastActiveNetwork = null
                isNetworkAvailable = checkInternetAvailable()
                if (!isNetworkAvailable) {
                    Log.i(TAG, "All networks lost; pausing reconnect until network returns.")
                    lastHasValidatedInternet = false
                    networkProbeDebounceJob?.cancel()
                    networkProbeDebounceJob = null
                    connectionJob?.cancel()
                    connectionJob = null
                    isDelayingReconnect = false
                    repository.onNetworkLost()
                } else {
                    // Fallback to another active network if available
                    scheduleDebouncedNetworkProbe(currentActive, isNew = false)
                }
            }
        }
    }

    private fun checkInternetAvailable(): Boolean {
        val cm = connectivityManager ?: return false
        return try {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            false
        }
    }

    @Volatile
    private var isStarted = false

    fun start() {
        synchronized(this) {
            if (isStarted) return
            isStarted = true
        }
        registerNetworkCallback()
        observeConnectionStatus()
    }

    private fun registerNetworkCallback() {
        val cm = connectivityManager
        if (cm == null) {
            Log.w(TAG, "ConnectivityManager unavailable; skipping network callback registration")
            startWatchdog()
            return
        }
        if (!isNetworkCallbackRegistered) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    cm.registerDefaultNetworkCallback(networkCallback)
                } else {
                    val request = NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()
                    cm.registerNetworkCallback(request, networkCallback)
                }
                isNetworkCallbackRegistered = true
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to register network callback: ${t.message}")
            }
        }

        // Initial check
        try {
            val activeNetwork = cm.activeNetwork
            val caps = cm.getNetworkCapabilities(activeNetwork)
            if (activeNetwork != null && caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true) {
                lastActiveNetwork = activeNetwork
                isNetworkAvailable = true
                lastHasValidatedInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                repository.onNetworkAvailable()
            } else {
                isNetworkAvailable = checkInternetAvailable()
                lastHasValidatedInternet = false
                if (!isNetworkAvailable) {
                    repository.onNetworkLost()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed checking initial network state: ${t.message}")
            isNetworkAvailable = checkInternetAvailable()
        }

        startWatchdog()
    }

    private fun isNonRecoverableError(errType: ConnectionErrorType?): Boolean {
        return errType == ConnectionErrorType.AUTH_FAILED ||
            errType == ConnectionErrorType.TLS_CERTIFICATE ||
            errType == ConnectionErrorType.TLS_REQUIRED ||
            errType == ConnectionErrorType.CONFLICT
    }

    private fun hasAnyReconnectableAccount(): Boolean {
        val accounts = repository.savedAccountsListSnapshot()
        if (accounts.isEmpty()) {
            return false
        }
        val errorTypes = repository.accountConnectionErrorTypes.value
        val enabledAccounts = accounts.filter { it.isActive }
        if (enabledAccounts.isEmpty()) return false
        return enabledAccounts.any { acct ->
            val key = acct.jid.trim().substringBefore("/").lowercase()
            !isNonRecoverableError(errorTypes[key])
        }
    }

    private fun hasDisconnectedEnabledAccount(): Boolean {
        val accounts = repository.savedAccountsListSnapshot()
        if (accounts.isEmpty()) {
            return false
        }
        val statuses = repository.accountConnectionStatuses.value
        val errorTypes = repository.accountConnectionErrorTypes.value
        return accounts.any { acct ->
            if (!acct.isActive) return@any false
            val key = acct.jid.trim().substringBefore("/").lowercase()
            val status = statuses[key] ?: ConnectionStatus.DISCONNECTED
            if (status == ConnectionStatus.CONNECTED) {
                return@any false
            }
            val errType = errorTypes[key]
            val needsReconnect = (status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.ERROR) &&
                !isNonRecoverableError(errType)
            needsReconnect && !repository.isAccountAutoReconnecting(key)
        }
    }

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            var tickCount = 0
            while (true) {
                delay(30000) // Check every 30 seconds
                tickCount++
                isNetworkAvailable = checkInternetAvailable()
                if (isNetworkAvailable) {
                    val accounts = repository.savedAccountsListSnapshot()
                    val statuses = repository.accountConnectionStatuses.value
                    accounts.forEach { acct ->
                        if (acct.isActive) {
                            val key = acct.jid.trim().substringBefore("/").lowercase()
                            val status = statuses[key]
                            if (status == ConnectionStatus.CONNECTED) {
                                val lastActivity = repository.getSessionLastActivityElapsedMs(acct.jid)
                                if (lastActivity > 4 * 60 * 1000L && probingAccounts.add(key)) {
                                    Log.w(TAG, "Watchdog detected zombie connection for ${acct.jid} (inactive for ${lastActivity}ms > 4m). Probing connection.")
                                    scope.launch(Dispatchers.IO) {
                                        try {
                                            repository.probeConnection(accountJid = acct.jid)
                                        } finally {
                                            probingAccounts.remove(key)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasDisconnectedEnabledAccount()) {
                        Log.d(TAG, "Watchdog detected disconnected enabled account(s) without active Smack reconnect, scheduling fallback.")
                        triggerReconnection(trigger = "service_watchdog")
                    }
                }
                if (tickCount % 2 == 0) {
                    scope.launch(Dispatchers.IO) {
                        repository.verifyRoomMemberships(reason = "watchdog_60s")
                    }
                }
            }
        }
    }

    private fun observeConnectionStatus() {
        statusObserverJob?.cancel()
        statusObserverJob = scope.launch {
            kotlinx.coroutines.flow.combine(
                repository.connectionStatus,
                repository.accountConnectionStatuses,
                repository.accountConnectionErrorTypes,
                repository.savedAccounts
            ) { _, _, _, _ ->
                hasDisconnectedEnabledAccount()
            }.distinctUntilChanged().collectLatest { needsReconnect ->
                if (needsReconnect) {
                    isNetworkAvailable = checkInternetAvailable()
                    if (isNetworkAvailable) {
                        Log.d(TAG, "Enabled account connection lost without active Smack reconnect; scheduling ${RECONNECT_DELAY_MS}ms fallback.")
                        triggerReconnection(trigger = "service_observer")
                    }
                } else {
                    if (isDelayingReconnect) {
                        connectionJob?.cancel()
                        isDelayingReconnect = false
                    }
                }
            }
        }
    }

    private fun scheduleDebouncedNetworkProbe(network: Network?, isNew: Boolean) {
        networkProbeDebounceJob?.cancel()
        networkProbeDebounceJob = scope.launch(Dispatchers.IO) {
            delay(NETWORK_DEBOUNCE_MS)
            isNetworkAvailable = checkInternetAvailable()
            if (!isNetworkAvailable) {
                Log.d(TAG, "Skipping network probe: no internet capability.")
                return@launch
            }
            repository.onNetworkAvailable()

            if (!hasAnyReconnectableAccount()) {
                Log.w(TAG, "Skipping network change probe: no enabled reconnectable accounts.")
                return@launch
            }

            Log.i(TAG, "Executing debounced network probe across enabled accounts for network $network (isNew=$isNew, trigger=network_callback)")
            val results = repository.probeAllConnections()
            if (isNew) {
                repository.forEachSession { session ->
                    val acctKey = session.accountJid.trim().substringBefore("/").lowercase()
                    if (results[acctKey] == false &&
                        session.smackConnectionManager.isAuthenticated() &&
                        session.smackConnectionManager.isStreamResumptionPossible()
                    ) {
                        Log.i(TAG, "Network changed and probe failed for $acctKey; closing socket for stream resumption.")
                        session.smackConnectionManager.closeSocketForStreamResumption("Network changed")
                    }
                }
            }
            val accountsNeedingFallback = repository.savedAccountsListSnapshot().any { acct ->
                if (!acct.isActive) return@any false
                val key = acct.jid.trim().substringBefore("/").lowercase()
                val errType = repository.accountConnectionErrorTypes.value[key]
                val status = repository.accountConnectionStatuses.value[key] ?: ConnectionStatus.DISCONNECTED
                val notConnected = status != ConnectionStatus.CONNECTED && status != ConnectionStatus.CONNECTING
                val probeFailed = results[key] == false
                (notConnected || probeFailed) &&
                    !isNonRecoverableError(errType) &&
                    !repository.isAccountAutoReconnecting(key)
            }
            if (accountsNeedingFallback) {
                Log.i(TAG, "Network callback triggering staggered reconnect for accounts not handled by Smack ReconnectionManager.")
                repository.performReconnectCheckIfNeeded(
                    ignoreCooldown = true,
                    trigger = "network_callback"
                )
            }
        }
    }

    private fun triggerReconnection(ignoreCooldown: Boolean = false, trigger: String = "service_fallback") {
        if (!hasAnyReconnectableAccount()) {
            Log.w(TAG, "Skipping triggerReconnection ($trigger) because no enabled reconnectable account is available.")
            return
        }

        if (reconnectMutex.isLocked && !isDelayingReconnect) {
            Log.d(TAG, "Reconnect check is already executing; skipping duplicate trigger ($trigger).")
            return
        }
        if (isDelayingReconnect) {
            Log.d(TAG, "Cancelling pending reconnect delay to reschedule ($trigger).")
            connectionJob?.cancel()
        } else if (connectionJob?.isActive == true) {
            Log.d(TAG, "Reconnect job already active; not cancelling running checkAndReconnectIfNeeded.")
            return
        }

        connectionJob = scope.launch(Dispatchers.IO) {
            reconnectMutex.withLock {
                try {
                    isDelayingReconnect = true
                    delay(RECONNECT_DELAY_MS)
                } finally {
                    isDelayingReconnect = false
                }
                isNetworkAvailable = checkInternetAvailable()
                if (isNetworkAvailable && hasDisconnectedEnabledAccount()) {
                    Log.i(TAG, "Attempting fallback reconnect for disconnected XMPP account(s) (trigger=$trigger)...")
                    repository.performReconnectCheckIfNeeded(
                        ignoreCooldown = ignoreCooldown,
                        trigger = trigger
                    )
                }
            }
        }
    }

    /**
     * Call this when the application is being terminated or connection is no longer needed.
     */
    fun release() {
        synchronized(this) {
            isStarted = false
        }
        if (isNetworkCallbackRegistered) {
            try {
                connectivityManager?.unregisterNetworkCallback(networkCallback)
            } catch (t: Throwable) {
                Log.w(TAG, "Error unregistering network callback: ${t.message}")
            } finally {
                isNetworkCallbackRegistered = false
            }
        }
        watchdogJob?.cancel()
        watchdogJob = null
        statusObserverJob?.cancel()
        statusObserverJob = null
        connectionJob?.cancel()
        connectionJob = null
        networkProbeDebounceJob?.cancel()
        networkProbeDebounceJob = null
        isDelayingReconnect = false
        lastActiveNetwork = null
        lastHasValidatedInternet = false
        probingAccounts.clear()
    }
}

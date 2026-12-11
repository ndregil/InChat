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
        private const val RECONNECT_DELAY_MS = 3000L
        private const val NETWORK_DEBOUNCE_MS = 500L
    }

    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    
    @Volatile
    private var lastActiveNetwork: Network? = null

    @Volatile
    private var isNetworkAvailable: Boolean = false

    private var connectionJob: Job? = null
    private var watchdogJob: Job? = null
    private var statusObserverJob: Job? = null
    private var networkProbeDebounceJob: Job? = null

    @Volatile
    private var isDelayingReconnect = false
    private val reconnectMutex = Mutex()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val previousNetwork = lastActiveNetwork
            lastActiveNetwork = network
            isNetworkAvailable = true
            val isNewNetwork = previousNetwork == null || previousNetwork != network
            Log.i(TAG, "Network available: $network (isNewNetwork=$isNewNetwork)")
            if (isNewNetwork) {
                scheduleDebouncedNetworkProbe(network, isNew = true)
            }
        }

        override fun onLost(network: Network) {
            Log.i(TAG, "Network lost: $network")
            if (lastActiveNetwork == network || connectivityManager.activeNetwork == null) {
                lastActiveNetwork = null
                isNetworkAvailable = checkInternetAvailable()
                if (!isNetworkAvailable) {
                    Log.i(TAG, "All networks lost; marking network unavailable.")
                } else {
                    // Fallback to another active network if available
                    scheduleDebouncedNetworkProbe(connectivityManager.activeNetwork, isNew = false)
                }
            }
        }
    }

    private fun checkInternetAvailable(): Boolean {
        return try {
            val active = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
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
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connectivityManager.registerDefaultNetworkCallback(networkCallback)
            } else {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                connectivityManager.registerNetworkCallback(request, networkCallback)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register network callback: ${e.message}")
        }

        // Initial check
        try {
            val activeNetwork = connectivityManager.activeNetwork
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            if (activeNetwork != null && caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true) {
                lastActiveNetwork = activeNetwork
                isNetworkAvailable = true
            } else {
                isNetworkAvailable = checkInternetAvailable()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed checking initial network state: ${e.message}")
            isNetworkAvailable = checkInternetAvailable()
        }

        startWatchdog()
    }

    private fun hasAnyReconnectableAccount(): Boolean {
        val accounts = repository.savedAccountsListSnapshot()
        if (accounts.isEmpty()) {
            return repository.connectionErrorType.value != ConnectionErrorType.AUTH_FAILED
        }
        val errorTypes = repository.accountConnectionErrorTypes.value
        val enabledAccounts = accounts.filter { it.isActive }
        if (enabledAccounts.isEmpty()) return false
        return enabledAccounts.any { acct ->
            val key = acct.jid.trim().substringBefore("/").lowercase()
            errorTypes[key] != ConnectionErrorType.AUTH_FAILED
        }
    }

    private fun hasDisconnectedEnabledAccount(): Boolean {
        val accounts = repository.savedAccountsListSnapshot()
        if (accounts.isEmpty()) {
            val status = repository.connectionStatus.value
            return (status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.ERROR) &&
                repository.connectionErrorType.value != ConnectionErrorType.AUTH_FAILED
        }
        val statuses = repository.accountConnectionStatuses.value
        val errorTypes = repository.accountConnectionErrorTypes.value
        return accounts.any { acct ->
            if (!acct.isActive) return@any false
            val key = acct.jid.trim().substringBefore("/").lowercase()
            val status = statuses[key] ?: ConnectionStatus.DISCONNECTED
            val errType = errorTypes[key]
            (status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.ERROR) &&
                errType != ConnectionErrorType.AUTH_FAILED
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
                if (isNetworkAvailable && hasDisconnectedEnabledAccount()) {
                    Log.d(TAG, "Watchdog detected disconnected enabled account(s), triggering reconnection.")
                    triggerReconnection()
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
                repository.savedAccounts
            ) { _, _, _ ->
                hasDisconnectedEnabledAccount()
            }.collectLatest { needsReconnect ->
                if (needsReconnect) {
                    isNetworkAvailable = checkInternetAvailable()
                    if (isNetworkAvailable) {
                        Log.d(TAG, "Enabled account connection lost while network is available, scheduling retry.")
                        triggerReconnection()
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

            if (!hasAnyReconnectableAccount()) {
                Log.w(TAG, "Skipping network change probe: no enabled reconnectable accounts (or all AUTH_FAILED).")
                return@launch
            }

            Log.i(TAG, "Executing network change probe across enabled accounts for network $network (isNew=$isNew)")
            val results = repository.probeAllConnections(timeoutMs = 2500L)
            if (results.isEmpty() || results.values.any { !it }) {
                Log.w(TAG, "Network change probe found unreachable session(s); triggering reconnection check.")
                repository.performReconnectCheckIfNeeded(ignoreCooldown = true)
            }
        }
    }

    private fun triggerReconnection(ignoreCooldown: Boolean = false) {
        if (!hasAnyReconnectableAccount()) {
            Log.w(TAG, "Skipping triggerReconnection because no enabled reconnectable account is available.")
            return
        }

        if (reconnectMutex.isLocked && !isDelayingReconnect) {
            Log.d(TAG, "Reconnect check is already executing; skipping duplicate trigger.")
            return
        }
        if (isDelayingReconnect) {
            Log.d(TAG, "Cancelling pending reconnect delay to reschedule.")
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
                if (isNetworkAvailable && hasAnyReconnectableAccount()) {
                    Log.i(TAG, "Attempting to reconnect enabled XMPP account(s)...")
                    repository.performReconnectCheckIfNeeded(ignoreCooldown = ignoreCooldown)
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
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering network callback: ${e.message}")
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
    }
}

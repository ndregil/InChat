package com.ndregil.inchat.data.network.fcm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ndregil.inchat.MainActivity
import com.ndregil.inchat.R
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.repository.XmppRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground Service yang menjaga koneksi XMPP saat aplikasi hidup
 * (satu-satunya notifikasi persisten dengan foregroundServiceType = dataSync).
 */
class XmppForegroundService : Service() {

    companion object {
        private const val TAG = "XmppForegroundService"
        private const val NOTIFICATION_ID = 9999
        private const val CHANNEL_ID = "xmpp_foreground_channel"
        private const val CONTENT_REQUEST_CODE = 9999
        private const val WAKELOCK_TAG = "InChat::XmppKeepAliveWakeLock"
        private const val WAKELOCK_TIMEOUT_MS = 10 * 60 * 1000L
        private const val INITIAL_BACKOFF_MS = 2_000L
        private const val MAX_BACKOFF_MS = 5 * 60 * 1000L
        private const val NETWORK_CALLBACK_DEBOUNCE_MS = 4_000L
        private const val COLOR_CONNECTED = 0xFF1F89E8.toInt()
        private const val COLOR_WARNING = 0xFFFFA000.toInt()

        fun startService(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, XmppForegroundService::class.java)
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start foreground service: ${e.message}")
            }
        }

        fun stopService(context: Context) {
            val appContext = context.applicationContext
            appContext.stopService(Intent(appContext, XmppForegroundService::class.java))
        }
    }

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)

    private var wakeLock: PowerManager.WakeLock? = null
    private var connectivityManager: ConnectivityManager? = null
    private var monitorJob: Job? = null
    private var reconnectJob: Job? = null
    private var networkDebounceJob: Job? = null

    @Volatile
    private var isNetworkAvailable = false

    private val pendingRecoveryIgnoreCooldown = AtomicBoolean(false)

    @Volatile
    private var networkCallbackRegistered = false

    @Volatile
    private var latestStatus: ConnectionStatus = ConnectionStatus.CONNECTING

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val recoveredFromLoss = !isNetworkAvailable
            isNetworkAvailable = true
            if (recoveredFromLoss) {
                pendingRecoveryIgnoreCooldown.set(true)
            }
            Log.d(TAG, "Network available (recoveredFromLoss=$recoveredFromLoss), debouncing XMPP check")
            scheduleDebouncedNetworkCheck()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val recoveredFromLoss = hasInternet && !isNetworkAvailable
            isNetworkAvailable = hasInternet
            if (recoveredFromLoss) {
                pendingRecoveryIgnoreCooldown.set(true)
            }
            if (hasInternet && latestStatus != ConnectionStatus.CONNECTED) {
                scheduleDebouncedNetworkCheck()
            }
        }

        override fun onLost(network: Network) {
            isNetworkAvailable = checkActiveNetworkAvailable()
            Log.d(TAG, "Network lost, remaining internet available=$isNetworkAvailable")
            if (!isNetworkAvailable) {
                networkDebounceJob?.cancel()
                reconnectJob?.cancel()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundCompat(createForegroundNotification(latestStatus))

        initWakeLock()
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        isNetworkAvailable = checkActiveNetworkAvailable()
        registerNetworkCallback()
        startStatusObserver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand: Ensuring foreground state")
        startForegroundCompat(createForegroundNotification(latestStatus))
        acquireTimedWakeLock()
        scheduleReconnectWithBackoff(immediate = true)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.d(TAG, "Task removed; marking userClosedApp and stopping foreground service so FCM handles background delivery")
        FcmPushManager.setUserClosedApp(applicationContext, true)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service dataSync time limit reached (startId=$startId, fgsType=$fgsType); stopping gracefully")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            super.onTimeout(startId, fgsType)
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterNetworkCallback()
        networkDebounceJob?.cancel()
        networkDebounceJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        monitorJob?.cancel()
        monitorJob = null
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun initWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
                setReferenceCounted(false)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to initialize WakeLock: ${e.message}")
        }
    }

    private fun acquireTimedWakeLock() {
        try {
            wakeLock?.acquire(WAKELOCK_TIMEOUT_MS)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to acquire timed WakeLock: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing WakeLock: ${e.message}")
        }
    }

    private fun registerNetworkCallback() {
        val cm = connectivityManager ?: return
        if (networkCallbackRegistered) return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register network callback: ${e.message}")
        }
    }

    private fun unregisterNetworkCallback() {
        val cm = connectivityManager ?: return
        if (!networkCallbackRegistered) return
        try {
            cm.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to unregister network callback: ${e.message}")
        } finally {
            networkCallbackRegistered = false
        }
    }

    private fun checkActiveNetworkAvailable(): Boolean {
        val cm = connectivityManager ?: return false
        return try {
            val network = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun startStatusObserver() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            try {
                val repo = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    XmppRepository.getInstance(applicationContext)
                }
                repo.connectionStatus.collectLatest { status ->
                    latestStatus = status
                    updateNotification(status)
                    if ((status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.ERROR) &&
                        isNetworkAvailable &&
                        reconnectJob?.isActive != true
                    ) {
                        scheduleReconnectWithBackoff(immediate = false)
                    } else if (status == ConnectionStatus.CONNECTED) {
                        reconnectJob?.cancel()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error monitoring connection status", e)
            }
        }
    }

    private fun scheduleDebouncedNetworkCheck() {
        networkDebounceJob?.cancel()
        networkDebounceJob = scope.launch {
            delay(NETWORK_CALLBACK_DEBOUNCE_MS)
            if (!isNetworkAvailable && !checkActiveNetworkAvailable()) {
                return@launch
            }
            if (latestStatus == ConnectionStatus.CONNECTED) {
                pendingRecoveryIgnoreCooldown.set(false)
                return@launch
            }
            if (reconnectJob?.isActive == true) {
                Log.d(TAG, "Reconnect job already active after network debounce; keeping current backoff")
                return@launch
            }
            scheduleReconnectWithBackoff(immediate = false)
        }
    }

    private fun scheduleReconnectWithBackoff(immediate: Boolean) {
        if (reconnectJob?.isActive == true) {
            return
        }
        reconnectJob = scope.launch(Dispatchers.IO) {
            var backoffMs = INITIAL_BACKOFF_MS
            var useImmediateOnce = immediate

            val repo = XmppRepository.getInstance(applicationContext)
            while (isActive) {
                if (!isNetworkAvailable && !checkActiveNetworkAvailable()) {
                    break
                }
                val currentStatus = repo.connectionStatus.value
                if (currentStatus == ConnectionStatus.CONNECTED) {
                    pendingRecoveryIgnoreCooldown.set(false)
                    break
                }
                val recoveredIgnoreCooldown = pendingRecoveryIgnoreCooldown.getAndSet(false)
                if (!useImmediateOnce && !recoveredIgnoreCooldown) {
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                }
                val ignoreCooldownOnce = useImmediateOnce || recoveredIgnoreCooldown
                useImmediateOnce = false

                val statusNow = repo.connectionStatus.value
                if (statusNow != ConnectionStatus.CONNECTED &&
                    statusNow != ConnectionStatus.CONNECTING &&
                    statusNow != ConnectionStatus.AUTHENTICATING
                ) {
                    acquireTimedWakeLock()
                    repo.performReconnectCheckIfNeeded(ignoreCooldown = ignoreCooldownOnce)
                }
                if (repo.connectionStatus.value == ConnectionStatus.CONNECTED) {
                    pendingRecoveryIgnoreCooldown.set(false)
                    break
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.fgs_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.fgs_channel_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(status: ConnectionStatus) {
        val managerCompat = NotificationManagerCompat.from(this)
        if (!canPostNotifications(managerCompat)) {
            return
        }
        val notification = createForegroundNotification(status)
        try {
            managerCompat.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied while updating foreground notification", e)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update foreground notification: ${e.message}")
        }
    }

    private fun canPostNotifications(managerCompat: NotificationManagerCompat): Boolean {
        if (!managerCompat.areNotificationsEnabled()) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return true
    }

    private fun createForegroundNotification(status: ConnectionStatus = latestStatus): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            CONTENT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = when (status) {
            ConnectionStatus.CONNECTED -> getString(R.string.fgs_status_connected)
            ConnectionStatus.CONNECTING -> getString(R.string.fgs_status_connecting)
            ConnectionStatus.AUTHENTICATING -> getString(R.string.fgs_status_authenticating)
            ConnectionStatus.ERROR -> getString(R.string.fgs_status_error)
            ConnectionStatus.DISCONNECTED -> getString(R.string.fgs_status_disconnected)
        }

        val contentText = when (status) {
            ConnectionStatus.CONNECTED -> getString(R.string.fgs_content_connected)
            ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> getString(R.string.fgs_content_connecting)
            ConnectionStatus.ERROR -> getString(R.string.fgs_content_error)
            ConnectionStatus.DISCONNECTED -> getString(R.string.fgs_content_disconnected)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_small)
            .setColor(if (status == ConnectionStatus.CONNECTED) COLOR_CONNECTED else COLOR_WARNING)
            .setContentTitle(statusText)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pendingIntent)
            .build()
    }
}

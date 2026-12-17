package com.ndregil.inchat.data.network.fcm

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.ThemePreferencesManager
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.repository.XmppRepository
import com.ndregil.inchat.ui.i18n.getAppStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground Service yang menjaga koneksi XMPP saat aplikasi hidup
 * (satu-satunya notifikasi persisten dengan foregroundServiceType = specialUse).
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
        private const val ALARM_INTERVAL_MS = 5 * 60 * 1000L
        private const val ALARM_REQUEST_CODE = 9998
        const val ACTION_PERIODIC_PING = "com.ndregil.inchat.ACTION_PERIODIC_PING"

        fun startService(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, XmppForegroundService::class.java)
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to start foreground service: ${t.message}")
            }
        }

        fun startServiceIfAccountsEnabled(
            context: Context,
            externalScope: CoroutineScope? = null
        ) {
            val appContext = context.applicationContext
            val runnerScope = externalScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO)
            runnerScope.launch(Dispatchers.IO) {
                try {
                    val hasEnabled = XmppRepository.getInstance(appContext).hasAnyEnabledAccount()
                    if (hasEnabled && !FcmPushManager.isUserClosedApp(appContext)) {
                        startService(appContext)
                    } else {
                        Log.d(TAG, "Skipping XmppForegroundService start: no enabled accounts or user closed app")
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "Unable to check enabled accounts before starting FGS: ${t.message}")
                }
            }
        }

        fun stopService(context: Context) {
            val appContext = context.applicationContext
            try {
                appContext.stopService(Intent(appContext, XmppForegroundService::class.java))
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to stop foreground service: ${t.message}")
            }
        }

        fun scheduleAlarmStatic(context: Context) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, PeriodicPingReceiver::class.java).apply {
                    action = ACTION_PERIODIC_PING
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    ALARM_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val triggerTime = System.currentTimeMillis() + ALARM_INTERVAL_MS
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    } else {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                    }
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed scheduling periodic alarm: ${t.message}")
            }
        }

        fun cancelAlarmStatic(context: Context) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val intent = Intent(context, PeriodicPingReceiver::class.java).apply {
                    action = ACTION_PERIODIC_PING
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    ALARM_REQUEST_CODE,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.cancel(pendingIntent)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed cancelling periodic alarm: ${t.message}")
            }
        }
    }

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var connectivityManager: ConnectivityManager? = null
    private var monitorJob: Job? = null
    private var reconnectJob: Job? = null
    private var networkDebounceJob: Job? = null

    @Volatile
    private var latestStatus: ConnectionStatus = ConnectionStatus.CONNECTING

    @Volatile
    private var latestSummaryLine: String? = null

    private data class ForegroundStatusSnapshot(
        val aggregateStatus: ConnectionStatus,
        val connectedCount: Int,
        val enabledCount: Int,
        val savedCount: Int
    )

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (!promoteToForegroundSafely()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        initWakeLock()
        initWifiLock()
        acquireWifiLock()
        scheduleAlarmStatic(applicationContext)
        startStatusObserver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand: Ensuring foreground state")
        createNotificationChannel()
        if (!promoteToForegroundSafely()) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        acquireTimedWakeLock()
        acquireWifiLock()
        scope.launch(Dispatchers.IO) {
            try {
                val repo = XmppRepository.getInstance(applicationContext)
                repo.connectionService.start()
                repo.performReconnectCheckIfNeeded(ignoreCooldown = false, trigger = "foreground_service")
            } catch (t: Throwable) {
                Log.w(TAG, "Error initializing connection from foreground service: ${t.message}")
            }
        }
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
        Log.w(TAG, "Foreground service time limit reached (startId=$startId, fgsType=$fgsType); stopping gracefully")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            super.onTimeout(startId, fgsType)
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        monitorJob?.cancel()
        monitorJob = null
        releaseWakeLock()
        releaseWifiLock()
        cancelAlarmStatic(applicationContext)
        scope.cancel()
        super.onDestroy()
    }

    private fun promoteToForegroundSafely(): Boolean {
        val primaryNotification = runCatching {
            createForegroundNotification(latestStatus)
        }.onFailure { err ->
            Log.w(TAG, "Failed building primary foreground notification: ${err.message}")
        }.getOrNull()

        if (primaryNotification != null && startForegroundCompat(primaryNotification)) {
            return true
        }
        // Fallback minimal notification ensures startForeground() still executes before stopSelf(),
        // preventing ForegroundServiceDidNotStartInTimeException on Android 8–15.
        val fallbackNotification = runCatching { buildMinimalFallbackNotification() }.getOrNull()
        if (fallbackNotification != null) {
            startForegroundCompat(fallbackNotification)
        }
        return false
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to promote service to foreground: ${t.message}")
            false
        }
    }

    private fun initWifiLock() {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                wifiLock = @Suppress("DEPRECATION")
                wifiManager.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, WAKELOCK_TAG).apply {
                    setReferenceCounted(false)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to initialize WifiLock: ${e.message}")
        }
    }

    private fun acquireWifiLock() {
        try {
            wifiLock?.acquire()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to acquire WifiLock: ${e.message}")
        }
    }

    private fun releaseWifiLock() {
        try {
            wifiLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing WifiLock: ${e.message}")
        }
    }

    private fun initWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKELOCK_TAG).apply {
                setReferenceCounted(false)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to initialize WakeLock: ${t.message}")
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

    private fun startStatusObserver() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            try {
                val repo = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    XmppRepository.getInstance(applicationContext)
                }
                val resolvedLang = runCatching {
                    val prefLang = ThemePreferencesManager(applicationContext).themePreferences.first().appLanguage
                    if (prefLang.equals("system", ignoreCase = true) || prefLang.isBlank()) {
                        Locale.getDefault().language
                    } else {
                        prefLang
                    }
                }.getOrDefault(Locale.getDefault().language)
                val appStrings = getAppStrings(resolvedLang)

                combine(
                    repo.connectionStatus,
                    repo.accountConnectionStatuses,
                    repo.savedAccounts
                ) { aggregateStatus, accountStatuses, accounts ->
                    val enabledAccounts = accounts.filter { it.isActive }
                    val connectedCount = enabledAccounts.count { acct ->
                        val key = acct.jid.trim().substringBefore("/").lowercase(Locale.ROOT)
                        accountStatuses[key] == ConnectionStatus.CONNECTED
                    }
                    ForegroundStatusSnapshot(
                        aggregateStatus = aggregateStatus,
                        connectedCount = connectedCount,
                        enabledCount = enabledAccounts.size,
                        savedCount = accounts.size
                    )
                }.collectLatest { snapshot ->
                    latestStatus = snapshot.aggregateStatus
                    FcmPushManager.hasMultipleAccounts = snapshot.savedCount > 1
                    latestSummaryLine = if (snapshot.savedCount > 1) {
                        String.format(
                            appStrings.accountsOnlineSummaryFormat,
                            snapshot.connectedCount,
                            snapshot.savedCount
                        )
                    } else {
                        null
                    }
                    updateNotification(snapshot.aggregateStatus)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error monitoring connection status", e)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    AppRes.str(this, "fgs_channel_name"),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = AppRes.str(this@XmppForegroundService, "fgs_channel_desc")
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.createNotificationChannel(channel)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to create FGS notification channel: ${t.message}")
            }
        }
    }

    private fun buildMinimalFallbackNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("InChat")
            .setContentText("")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun updateNotification(status: ConnectionStatus) {
        val managerCompat = NotificationManagerCompat.from(this)
        if (!canPostNotifications(managerCompat)) {
            return
        }
        try {
            val notification = createForegroundNotification(status)
            managerCompat.notify(NOTIFICATION_ID, notification)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to update foreground notification: ${t.message}")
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
        val launchClass = AppBuildInfo.launchActivityClass
        val intent = (if (launchClass != null) {
            Intent(this, launchClass)
        } else {
            packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
        }).apply {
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
            ConnectionStatus.CONNECTED -> AppRes.str(this, "fgs_status_connected")
            ConnectionStatus.CONNECTING -> AppRes.str(this, "fgs_status_connecting")
            ConnectionStatus.AUTHENTICATING -> AppRes.str(this, "fgs_status_authenticating")
            ConnectionStatus.ERROR -> AppRes.str(this, "fgs_status_error")
            ConnectionStatus.DISCONNECTED -> AppRes.str(this, "fgs_status_disconnected")
        }

        val defaultContentText = when (status) {
            ConnectionStatus.CONNECTED -> AppRes.str(this, "fgs_content_connected")
            ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AppRes.str(this, "fgs_content_connecting")
            ConnectionStatus.ERROR -> AppRes.str(this, "fgs_content_error")
            ConnectionStatus.DISCONNECTED -> AppRes.str(this, "fgs_content_disconnected")
        }
        val contentText = latestSummaryLine ?: defaultContentText

        val smallIconId = AppRes.drawableId(this, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.ic_dialog_info

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIconId)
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

class PeriodicPingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == XmppForegroundService.ACTION_PERIODIC_PING) {
            val appContext = context.applicationContext
            Log.d("PeriodicPingReceiver", "Received periodic ping alarm; probing connections.")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = XmppRepository.getInstance(appContext)
                    repo.probeAllConnections()
                    repo.performReconnectCheckIfNeeded(ignoreCooldown = false, trigger = "periodic_alarm_ping")
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w("PeriodicPingReceiver", "Error in periodic ping alarm: ${t.message}")
                } finally {
                    runCatching { pendingResult.finish() }
                    XmppForegroundService.scheduleAlarmStatic(appContext)
                }
            }
        }
    }
}

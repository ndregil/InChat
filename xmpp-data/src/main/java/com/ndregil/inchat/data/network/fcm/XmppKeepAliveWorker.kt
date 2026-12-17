package com.ndregil.inchat.data.network.fcm

import android.app.ForegroundServiceStartNotAllowedException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ndregil.inchat.data.repository.XmppRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Watchdog berkala tanpa notifikasi untuk memastikan koneksi XMPP tetap sehat.
 * Strategi background konsisten:
 * - XmppForegroundService hanya dijalankan saat aplikasi aktif (foreground / tidak ditutup user).
 * - Saat aplikasi di-swipe atau ditutup user, XmppKeepAliveWorker tidak menyalakan FGS
 *   dan pengiriman pesan background mengandalkan FCM data messages.
 */
class XmppKeepAliveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "XmppKeepAliveWorker"
        private const val WORK_NAME = "XmppKeepAliveWork"
        private const val RECONNECT_TIMEOUT_MS = 30_000L
        private val hasEnqueuedOnce = AtomicBoolean(false)

        fun enqueue(context: Context) {
            if (!hasEnqueuedOnce.compareAndSet(false, true)) {
                return
            }
            val appContext = context.applicationContext
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val workRequest = PeriodicWorkRequestBuilder<XmppKeepAliveWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    workRequest
                )
            } catch (t: Throwable) {
                hasEnqueuedOnce.set(false)
                Log.w(TAG, "Failed to enqueue keep-alive watchdog: ${t.message}")
            }
        }

        fun stop(context: Context) {
            hasEnqueuedOnce.set(false)
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to stop keep-alive watchdog: ${t.message}")
            }
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            FcmPushManager.ensureInitialized(applicationContext)
            Log.d(TAG, "Running one-shot XMPP keep-alive watchdog")
            val repo = XmppRepository.getInstance(applicationContext)
            withTimeout(RECONNECT_TIMEOUT_MS) {
                repo.performReconnectCheckIfNeeded()
            }

            if (repo.hasAnyEnabledAccount()) {
                ensureForegroundServiceRunningIfActive()
            }
            Result.success()
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "XMPP keep-alive watchdog reconnect timed out after ${RECONNECT_TIMEOUT_MS}ms; scheduling retry")
            Result.retry()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Transient failure in keep-alive watchdog, scheduling retry", t)
            Result.retry()
        }
    }

    private fun ensureForegroundServiceRunningIfActive() {
        if (FcmPushManager.isUserClosedApp(applicationContext) || !FcmPushManager.isAppInForeground) {
            Log.d(TAG, "Skipping XmppForegroundService start: app is inactive or closed by user; relying on FCM")
            return
        }
        val intent = Intent(applicationContext, XmppForegroundService::class.java)
        try {
            ContextCompat.startForegroundService(applicationContext, intent)
        } catch (t: Throwable) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                t is ForegroundServiceStartNotAllowedException
            ) {
                Log.w(TAG, "Cannot start XmppForegroundService from background (Android 12+ restriction); relying on FCM data messages")
            } else {
                Log.w(TAG, "Unable to ensure XmppForegroundService running: ${t.message}")
            }
        }
    }
}

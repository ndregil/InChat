package com.ndregil.inchat.data.network.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.ThemePreferencesManager
import com.ndregil.inchat.ui.i18n.AppStrings
import com.ndregil.inchat.ui.i18n.getAppStrings
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker that checks GitHub releases once a day for new InChat APK versions.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "UpdateCheckWorker"
        const val WORK_NAME = "InChatDailyUpdateCheck"
        const val CHANNEL_ID = "inchat_app_updates"
        const val NOTIFICATION_ID = 9001
        const val EXTRA_OPEN_UPDATE_DIALOG = "open_update_dialog"

        fun scheduleDaily(context: Context) {
            try {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                    .setConstraints(constraints)
                    .build()

                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to schedule daily update check: ${t.message}")
            }
        }

        fun cancelDaily(context: Context) {
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to cancel daily update check: ${t.message}")
            }
        }
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "Running daily update check via WorkManager")
        val manager = AppUpdateManager.getInstance(applicationContext)
        val result = manager.checkForUpdates(isManual = false)
        val release = result.getOrNull()
        if (release != null) {
            val langCode = runCatching {
                ThemePreferencesManager(applicationContext).themePreferences.first().appLanguage
            }.getOrDefault("system")
            showUpdateAvailableNotification(release, getAppStrings(langCode))
        }
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    private fun showUpdateAvailableNotification(release: GitHubReleaseDto, strings: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        createNotificationChannel(strings)

        val launchClass = AppBuildInfo.launchActivityClass
        val intent = if (launchClass != null) {
            Intent(applicationContext, launchClass)
        } else {
            applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
                ?: Intent()
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val versionLabel = release.tagName.ifBlank { release.name.orEmpty() }
        val smallIconId = AppRes.drawableId(applicationContext, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.stat_sys_download_done
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(smallIconId)
            .setContentTitle("${strings.appName} $versionLabel")
            .setContentText(strings.updateNotifText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        } catch (t: Throwable) {
            Log.w(TAG, "Missing notification permission or error when notifying update: ${t.message}")
        }
    }

    private fun createNotificationChannel(strings: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    strings.updateChannelName,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = strings.updateChannelDesc
                }
                val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.createNotificationChannel(channel)
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to create update notification channel: ${t.message}")
            }
        }
    }
}

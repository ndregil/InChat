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
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.ThemePreferencesManager
import com.ndregil.inchat.ui.i18n.AppStrings
import com.ndregil.inchat.ui.i18n.getAppStrings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

/**
 * Dedicated Foreground Service for active audio/video calls on Android 14+ (API 34+).
 * Uses microphone/camera foreground service types strictly when the corresponding
 * runtime permissions are granted so backgrounding a call does not lose media access
 * and never triggers SecurityException.
 */
class CallForegroundService : Service() {

    companion object {
        private const val TAG = "CallForegroundService"
        private const val NOTIFICATION_ID = 9997
        private const val CHANNEL_ID = "xmpp_active_call_channel"
        private const val CONTENT_REQUEST_CODE = 9997
        private const val EXTRA_CALL_ID = "extra_call_id"
        private const val EXTRA_REMOTE_NAME = "extra_remote_name"
        private const val EXTRA_IS_VIDEO = "extra_is_video"
        private const val EXTRA_LANGUAGE = "extra_language"

        fun start(
            context: Context,
            callId: String,
            remoteName: String,
            isVideo: Boolean,
            languageCode: String = ""
        ) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, CallForegroundService::class.java).apply {
                putExtra(EXTRA_CALL_ID, callId)
                putExtra(EXTRA_REMOTE_NAME, remoteName)
                putExtra(EXTRA_IS_VIDEO, isVideo)
                if (languageCode.isNotBlank()) {
                    putExtra(EXTRA_LANGUAGE, languageCode)
                }
            }
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to start CallForegroundService: ${t.message}")
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            try {
                appContext.stopService(Intent(appContext, CallForegroundService::class.java))
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to stop CallForegroundService: ${t.message}")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val callId = intent?.getStringExtra(EXTRA_CALL_ID).orEmpty()
        val remoteName = intent?.getStringExtra(EXTRA_REMOTE_NAME).orEmpty().ifBlank { "InChat" }
        val isVideo = intent?.getBooleanExtra(EXTRA_IS_VIDEO, false) == true
        val strings = resolveCallStrings(intent?.getStringExtra(EXTRA_LANGUAGE).orEmpty())

        ensureChannel(strings)
        val notification = buildNotification(callId, remoteName, isVideo, strings)

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            var types = 0
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val hasCam = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (isVideo && hasCam) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            types
        } else {
            0
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && fgsType == 0) {
                // No mic/cam permission granted yet; avoid starting a typed FGS that would throw SecurityException.
                stopSelf()
                return START_NOT_STICKY
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground failed: ${t.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    private fun resolveCallStrings(explicitLang: String): AppStrings {
        val resolved = if (explicitLang.isNotBlank() && !explicitLang.equals("system", ignoreCase = true)) {
            explicitLang
        } else {
            runCatching {
                runBlocking {
                    val pref = ThemePreferencesManager(applicationContext).themePreferences.first().appLanguage
                    if (pref.isBlank() || pref.equals("system", ignoreCase = true)) {
                        Locale.getDefault().language
                    } else {
                        pref
                    }
                }
            }.getOrDefault(Locale.getDefault().language)
        }
        return getAppStrings(resolved)
    }

    private fun ensureChannel(strings: AppStrings) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            strings.callActiveChannelName,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(
        callId: String,
        remoteName: String,
        isVideo: Boolean,
        strings: AppStrings
    ): Notification {
        val launchClass = AppBuildInfo.launchActivityClass
        val openIntent = (if (launchClass != null) {
            Intent(this, launchClass)
        } else {
            packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
        }).apply {
            action = FcmPushManager.ACTION_OPEN_CALL
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (callId.isNotBlank()) putExtra(FcmPushManager.EXTRA_CALL_ID, callId)
        }
        val contentPi = PendingIntent.getActivity(
            this,
            CONTENT_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val smallIconId = AppRes.drawableId(this, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.sym_call_outgoing
        val text = if (isVideo) strings.callActiveVideoNotif else strings.callActiveVoiceNotif
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIconId)
            .setContentTitle(remoteName)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPi)
            .build()
    }
}

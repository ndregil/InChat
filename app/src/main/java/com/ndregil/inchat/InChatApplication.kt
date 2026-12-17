package com.ndregil.inchat

import android.app.Application
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.WorkManager
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.data.network.ClientRegistryManager
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.data.network.fcm.XmppForegroundService
import com.ndregil.inchat.data.network.fcm.XmppKeepAliveWorker
import com.ndregil.inchat.util.DebugCrashReporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class InChatApplication : Application(), DefaultLifecycleObserver {

    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super<Application>.onCreate()
        AppBuildInfo.isDebug = BuildConfig.DEBUG
        AppBuildInfo.versionName = BuildConfig.VERSION_NAME
        AppBuildInfo.launchActivityClass = MainActivity::class.java
        runCatching { DebugCrashReporter.install(this) }
        runCatching { ClientRegistryManager.init(this) }
            .onFailure { Log.w(TAG, "ClientRegistryManager init failed: ${it.message}") }
        runCatching { FcmPushManager.ensureInitialized(this) }
            .onFailure { Log.w(TAG, "FcmPushManager init failed: ${it.message}") }
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        cleanupLegacyFeedAndExploreArtifacts()
    }

    private fun cleanupLegacyFeedAndExploreArtifacts() {
        cleanupScope.launch {
            runCatching {
                val wm = WorkManager.getInstance(this@InChatApplication)
                wm.cancelUniqueWork("InChatFeedPendingDeleteWork")
                wm.cancelUniqueWork("InChatExplorePendingPublishWork")
            }.onFailure { e ->
                Log.w(TAG, "Unable to cancel legacy Feed/Explore workers: ${e.message}")
            }

            for (prefsName in LEGACY_FEED_PREFS) {
                runCatching {
                    deleteSharedPreferences(prefsName)
                }.onFailure { e ->
                    Log.w(TAG, "Unable to delete legacy SharedPreferences $prefsName: ${e.message}")
                }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        FcmPushManager.isAppInForeground = true
        runCatching { FcmPushManager.setUserClosedApp(this, false) }
        XmppForegroundService.startServiceIfAccountsEnabled(this, cleanupScope)
        XmppKeepAliveWorker.enqueue(this)
        Log.d(TAG, "ProcessLifecycleOwner ON_START: app entered foreground")
    }

    override fun onStop(owner: LifecycleOwner) {
        FcmPushManager.isAppInForeground = false
        Log.d(TAG, "ProcessLifecycleOwner ON_STOP: app entered background")
    }

    companion object {
        private const val TAG = "InChatApplication"
        private val LEGACY_FEED_PREFS = listOf(
            "inchat_explore_pending_publish",
            "inchat_explore_state",
            "inchat_feed_prefs"
        )
    }
}

package com.ndregil.inchat

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.data.network.ClientRegistryManager
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.data.network.fcm.XmppForegroundService
import com.ndregil.inchat.data.network.fcm.XmppKeepAliveWorker
import com.ndregil.inchat.data.network.update.UpdateCheckWorker
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.AppUpdateDialog
import com.ndregil.inchat.ui.screens.MultiRoomMainScreen
import com.ndregil.inchat.ui.screens.WelcomeScreen
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.MyApplicationTheme
import com.ndregil.inchat.util.BatteryOptimizationHelper
import com.ndregil.inchat.util.DebugCrashReporter

class MainActivity : ComponentActivity() {

    private val viewModel: XmppViewModel by viewModels()

    private var showNotificationSettingsDialog by mutableStateOf(false)
    private var pendingBatteryOptimizationRequest = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                showNotificationSettingsDialog = true
            }
        }
        if (!showNotificationSettingsDialog) {
            maybeShowBatteryOptimizationPrompt()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.ndregil.inchat.core.AppBuildInfo.isDebug = BuildConfig.DEBUG
        com.ndregil.inchat.core.AppBuildInfo.versionName = BuildConfig.VERSION_NAME
        com.ndregil.inchat.core.AppBuildInfo.launchActivityClass = MainActivity::class.java

        DebugCrashReporter.install(this)

        // Prevent sudden app crashes / unexpected exits
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("MainActivity", "Uncaught exception on thread ${thread.name}: ${throwable.message}", throwable)
            try {
                defaultHandler?.uncaughtException(thread, throwable)
            } catch (e: Exception) {
                Log.e("MainActivity", "Error in default uncaught exception handler", e)
            }
        }

        // Initialize client registry and FCM push channels
        runCatching { ClientRegistryManager.init(this) }
            .onFailure { Log.w("MainActivity", "ClientRegistryManager init warning: ${it.message}") }
        runCatching { FcmPushManager.init(this) }
            .onFailure { Log.w("MainActivity", "FcmPushManager init warning: ${it.message}") }

        // Start foreground service only when enabled accounts exist,
        // while respecting explicit user-closed-app preference.
        if (!FcmPushManager.isUserClosedApp(this)) {
            XmppForegroundService.startServiceIfAccountsEnabled(this)
            XmppKeepAliveWorker.enqueue(this)
        }

        runCatching { handleNotificationIntent(intent) }
            .onFailure { Log.w("MainActivity", "handleNotificationIntent warning: ${it.message}") }
        runCatching { viewModel.checkUpdatesOnAppStart() }
            .onFailure { Log.w("MainActivity", "checkUpdatesOnAppStart warning: ${it.message}") }
        runCatching { checkAndRequestNotificationPermission() }
            .onFailure { Log.w("MainActivity", "checkAndRequestNotificationPermission warning: ${it.message}") }

        setContent {
            val isDarkModeOverride by viewModel.isDarkMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkMode = isDarkModeOverride ?: systemDark

            val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
            val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
            val themePrefs by viewModel.themePreferences.collectAsStateWithLifecycle()
            val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
            val currentCall by viewModel.currentCall.collectAsStateWithLifecycle()
            var onboardingTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) }

            LaunchedEffect(currentCall?.state) {
                val isIncomingRinging = currentCall?.state == com.ndregil.inchat.data.model.CallState.INCOMING_RINGING
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setShowWhenLocked(isIncomingRinging)
                    setTurnScreenOn(isIncomingRinging)
                } else {
                    @Suppress("DEPRECATION")
                    if (isIncomingRinging) {
                        window.addFlags(
                            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        )
                    } else {
                        window.clearFlags(
                            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                        )
                    }
                }
            }
            var lastCrashReport by remember {
                mutableStateOf(
                    if (BuildConfig.DEBUG) DebugCrashReporter.readLastCrash(this@MainActivity) else null
                )
            }

            val customAccent = if (themePrefs.isCustomThemeEnabled) {
                try {
                    Color(android.graphics.Color.parseColor(themePrefs.accentColorHex))
                } catch (_: Exception) {
                    null
                }
            } else null

            MyApplicationTheme(
                darkTheme = useDarkMode,
                dynamicColor = false,
                customAccentColor = customAccent,
                themePreferences = themePrefs
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (savedAccounts.isEmpty() && currentAccount.jid.isBlank() && onboardingTarget == null) {
                        WelcomeScreen(
                            onLoginClick = { onboardingTarget = Pair(4, 1) },
                            onRegisterClick = { onboardingTarget = Pair(4, 2) },
                            themePreferences = themePrefs,
                            onUpdateThemePreferences = { viewModel.updateThemePreferences(it) }
                        )
                    } else {
                        val initialNav = onboardingTarget?.first ?: 0
                        val initialTab = onboardingTarget?.second ?: 1

                        MultiRoomMainScreen(
                            viewModel = viewModel,
                            initialNavIndex = initialNav,
                            initialAccountTab = initialTab,
                            onExitOnboarding = if (onboardingTarget != null && savedAccounts.isEmpty() && currentAccount.jid.isBlank()) {
                                { onboardingTarget = null }
                            } else {
                                null
                            }
                        )

                        // Clear onboarding state once successfully logged in or when saved accounts exist
                        LaunchedEffect(currentAccount.jid, savedAccounts.size) {
                            if (savedAccounts.isNotEmpty() || currentAccount.jid.isNotBlank()) {
                                onboardingTarget = null
                            }
                        }
                    }

                    AppUpdateDialog(
                        updateState = updateUiState,
                        onUpdateClick = { viewModel.downloadAndInstallUpdate() },
                        onDismiss = { viewModel.dismissUpdateDialog() },
                        buildUnknownAppsIntent = { viewModel.buildUnknownAppsSettingsIntent() },
                        onUnknownAppsSettingsReturned = { viewModel.onUnknownAppsSettingsReturned() }
                    )

                    if (showNotificationSettingsDialog) {
                        ClayAlertDialog(
                            onDismissRequest = {
                                showNotificationSettingsDialog = false
                                maybeShowBatteryOptimizationPrompt()
                            },
                            modifier = Modifier.testTag("dialog_notification_permission"),
                            title = {
                                Text(text = stringResource(R.string.notif_perm_dialog_title))
                            },
                            text = {
                                Text(text = stringResource(R.string.notif_perm_dialog_message))
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showNotificationSettingsDialog = false
                                        pendingBatteryOptimizationRequest = true
                                        openAppNotificationSettings()
                                    },
                                    modifier = Modifier.testTag("btn_notif_perm_open_settings")
                                ) {
                                    Text(text = stringResource(R.string.notif_perm_dialog_open_settings))
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        showNotificationSettingsDialog = false
                                        maybeShowBatteryOptimizationPrompt()
                                    },
                                    modifier = Modifier.testTag("btn_notif_perm_later")
                                ) {
                                    Text(text = stringResource(R.string.notif_perm_dialog_later))
                                }
                            }
                        )
                    }

                    val crashReportText = lastCrashReport
                    if (BuildConfig.DEBUG && crashReportText != null) {
                        ClayAlertDialog(
                            onDismissRequest = {
                                DebugCrashReporter.clearLastCrash(this@MainActivity)
                                lastCrashReport = null
                            },
                            modifier = Modifier.testTag("dialog_last_crash"),
                            title = {
                                Text(text = stringResource(R.string.debug_last_crash_title))
                            },
                            text = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    SelectionContainer {
                                        Text(
                                            text = crashReportText,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            )
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText(
                                                getString(R.string.debug_last_crash_title),
                                                crashReportText
                                            )
                                        )
                                        Toast.makeText(
                                            this@MainActivity,
                                            R.string.debug_last_crash_copied,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.testTag("btn_last_crash_copy")
                                ) {
                                    Text(text = stringResource(R.string.debug_last_crash_copy))
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        DebugCrashReporter.clearLastCrash(this@MainActivity)
                                        lastCrashReport = null
                                    },
                                    modifier = Modifier.testTag("btn_last_crash_close")
                                ) {
                                    Text(text = stringResource(R.string.debug_last_crash_close))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            maybeShowBatteryOptimizationPrompt()
            return
        }
        val status = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        if (status == PackageManager.PERMISSION_GRANTED) {
            maybeShowBatteryOptimizationPrompt()
            return
        }

        val alreadyRequested = FcmPushManager.hasRequestedNotificationPermission(this)
        val shouldShowRationale = shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)

        if (!alreadyRequested || shouldShowRationale) {
            FcmPushManager.markNotificationPermissionRequested(this)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // Permanently denied: avoid spamming the system prompt and show a concise settings dialog.
            showNotificationSettingsDialog = true
        }
    }

    private fun maybeShowBatteryOptimizationPrompt() {
        if (showNotificationSettingsDialog) return
        if (BuildConfig.DEBUG && DebugCrashReporter.readLastCrash(this) != null) return
        if (FcmPushManager.hasShownBatteryOptimizationPrompt(this)) return
        if (BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)) {
            FcmPushManager.markBatteryOptimizationPromptShown(this)
            return
        }
        FcmPushManager.markBatteryOptimizationPromptShown(this)
        BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(this)
    }

    private fun openAppNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", packageName, null)
                    }
                )
            } catch (e: Exception) {
                Log.w("MainActivity", "Unable to open notification settings: ${e.message}")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.probeConnectionOnForeground()
        if (pendingBatteryOptimizationRequest) {
            pendingBatteryOptimizationRequest = false
            maybeShowBatteryOptimizationPrompt()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent?.action == FcmPushManager.ACTION_OPEN_CALL || intent?.action == FcmPushManager.ACTION_ACCEPT_CALL) {
            val callId = intent.getStringExtra(FcmPushManager.EXTRA_CALL_ID)
            val accountJid = intent.getStringExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
            val shouldAccept = intent.action == FcmPushManager.ACTION_ACCEPT_CALL
            intent.removeExtra(FcmPushManager.EXTRA_CALL_ID)
            intent.removeExtra(FcmPushManager.EXTRA_CALL_TYPE)
            intent.removeExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
            FcmPushManager.cancelIncomingCallNotification(this, callId)
            if (shouldAccept) {
                viewModel.acceptIncomingCallFromNotification(callId, accountJid)
            }
            return
        }
        if (intent?.action == FcmPushManager.ACTION_OPEN_FEED) {
            val postId = intent.getStringExtra(FcmPushManager.EXTRA_FEED_POST_ID)
            val commentId = intent.getStringExtra(FcmPushManager.EXTRA_FEED_COMMENT_ID)
            val openComments = intent.getBooleanExtra(
                FcmPushManager.EXTRA_FEED_OPEN_COMMENTS,
                !commentId.isNullOrBlank()
            )
            intent.removeExtra(FcmPushManager.EXTRA_FEED_POST_ID)
            intent.removeExtra(FcmPushManager.EXTRA_FEED_COMMENT_ID)
            intent.removeExtra(FcmPushManager.EXTRA_FEED_OPEN_COMMENTS)
            viewModel.openFeedFromNotification(
                postId = postId,
                commentId = commentId,
                openComments = openComments
            )
            return
        }
        val targetRoomJid = intent?.getStringExtra(FcmPushManager.EXTRA_ROOM_JID)
        val targetAccountJid = intent?.getStringExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
        val isWhisper = intent?.action == FcmPushManager.ACTION_OPEN_WHISPER ||
            intent?.getBooleanExtra(FcmPushManager.EXTRA_IS_WHISPER, false) == true
        val senderNickname = intent?.getStringExtra(FcmPushManager.EXTRA_SENDER_NICKNAME).orEmpty()
        if (!targetRoomJid.isNullOrBlank()) {
            intent.removeExtra(FcmPushManager.EXTRA_ROOM_JID)
            intent.removeExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
            intent.removeExtra(FcmPushManager.EXTRA_IS_WHISPER)
            intent.removeExtra(FcmPushManager.EXTRA_IS_DIRECT)
            intent.removeExtra(FcmPushManager.EXTRA_SENDER_NICKNAME)
            intent.removeExtra(FcmPushManager.EXTRA_WHISPER_TOKEN)
            FcmPushManager.clearRoomNotificationHistory(this, targetRoomJid, targetAccountJid.orEmpty())
            if (isWhisper && senderNickname.isNotBlank()) {
                viewModel.openWhisperFromNotification(targetRoomJid, senderNickname, targetAccountJid)
            } else {
                viewModel.selectRoom(targetRoomJid, targetAccountJid)
            }
        }
        val openUpdate = intent?.getBooleanExtra(
            UpdateCheckWorker.EXTRA_OPEN_UPDATE_DIALOG,
            false
        ) == true
        if (openUpdate) {
            intent?.removeExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATE_DIALOG)
            viewModel.openUpdateDialogFromNotification()
        }
    }
}

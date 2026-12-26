package com.ndregil.inchat.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Outline
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.SurfaceHolder
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.data.model.CallInfo
import com.ndregil.inchat.data.model.CallState
import com.ndregil.inchat.data.network.fcm.CallForegroundService
import com.ndregil.inchat.featurechat.R
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.rememberAvatarBitmap
import com.ndregil.inchat.ui.components.rememberAvatarBytesByKey
import com.ndregil.inchat.ui.i18n.AppStrings
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OnlineGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val TAG_CALL_SCREEN = "PanggilanScreen"

@Composable
fun PanggilanOverlay(viewModel: XmppViewModel) {
    val currentCall by viewModel.currentCall.collectAsStateWithLifecycle()
    val localVideoTrack by viewModel.callLocalVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.callRemoteVideoTrack.collectAsStateWithLifecycle()
    val avatarRevision by viewModel.avatarRevision.collectAsStateWithLifecycle()
    var lastDisplayedCall by remember { mutableStateOf<CallInfo?>(null) }
    LaunchedEffect(currentCall) {
        if (currentCall != null) {
            lastDisplayedCall = currentCall
        }
    }
    val renderCall = currentCall ?: lastDisplayedCall

    AnimatedVisibility(
        visible = currentCall != null,
        enter = slideInVertically(initialOffsetY = { it }),
        exit = slideOutVertically(targetOffsetY = { it })
    ) {
        renderCall?.let { call ->
            val remoteBareJid = remember(call.remoteJid) {
                call.remoteJid.substringBefore("/").trim()
            }
            val accountAvatarBytes = remember(remoteBareJid, call.accountJid, avatarRevision) {
                if (remoteBareJid.isNotBlank()) {
                    viewModel.getRoomAvatar(remoteBareJid, call.accountJid.ifBlank { null })
                } else null
            }
            val reactiveAvatarBytes = rememberAvatarBytesByKey(remoteBareJid)
            val remoteAvatarBytes = accountAvatarBytes ?: reactiveAvatarBytes
            PanggilanScreen(
                call = call,
                remoteAvatarBytes = remoteAvatarBytes,
                localVideoTrack = localVideoTrack,
                remoteVideoTrack = remoteVideoTrack,
                eglBaseContext = viewModel.callEglBaseContext,
                onAccept = { viewModel.acceptCall() },
                onReject = { viewModel.rejectCall() },
                onEnd = { viewModel.endCall() },
                onToggleMute = { viewModel.toggleMute() },
                onToggleVideo = { viewModel.toggleVideo() },
                onToggleSpeaker = { viewModel.toggleSpeaker() },
                onSwitchCamera = { viewModel.switchCamera() },
                onDismissEnded = { viewModel.dismissEndedCall() },
                onPermissionsUpdated = { viewModel.refreshCallPermissions() }
            )
        }
    }
}

@Composable
fun PanggilanScreen(
    call: CallInfo,
    remoteAvatarBytes: ByteArray? = null,
    localVideoTrack: VideoTrack? = null,
    remoteVideoTrack: VideoTrack? = null,
    eglBaseContext: EglBase.Context? = null,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleVideo: () -> Unit,
    onToggleSpeaker: () -> Unit = {},
    onSwitchCamera: () -> Unit = {},
    onDismissEnded: () -> Unit = {},
    onPermissionsUpdated: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val windowInfo = LocalWindowInfo.current
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isVideoCall = call.callType.equals("Video", ignoreCase = true)

    LaunchedEffect(call.callId, call.state, windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    BackHandler {
        when (call.state) {
            CallState.ENDED -> onDismissEnded()
            CallState.INCOMING_RINGING -> onReject()
            else -> onEnd()
        }
    }

    // Runtime permission state
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasPromptedPermissions by remember(call.callId) { mutableStateOf(false) }
    var hasBluetoothPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraUnavailable by remember(call.callId) { mutableStateOf(false) }

    LaunchedEffect(call.statusDetail) {
        if (call.statusDetail.contains("kamera", ignoreCase = true) &&
            (call.statusDetail.contains("tidak tersedia", ignoreCase = true) ||
                call.statusDetail.contains("gagal dibuka", ignoreCase = true))
        ) {
            cameraUnavailable = true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPromptedPermissions = true
        results[Manifest.permission.RECORD_AUDIO]?.let { hasMicPermission = it }
        results[Manifest.permission.CAMERA]?.let { hasCameraPermission = it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_CONNECT]?.let { hasBluetoothPermission = it }
        }
        if (results.values.any { it }) {
            onPermissionsUpdated()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val micNow = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val camNow = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                val newlyGranted = (!hasMicPermission && micNow) || (!hasCameraPermission && camNow)
                hasMicPermission = micNow
                hasCameraPermission = camNow
                if (newlyGranted) {
                    onPermissionsUpdated()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(call.callId, isVideoCall) {
        hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val btNow = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        hasBluetoothPermission = btNow

        val missing = buildList {
            if (!hasMicPermission) add(Manifest.permission.RECORD_AUDIO)
            if (isVideoCall && !hasCameraPermission) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !btNow) {
                val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (hasBluetoothAudioOutput(am)) {
                    add(Manifest.permission.BLUETOOTH_CONNECT)
                }
            }
        }
        if (missing.isNotEmpty() && !hasPromptedPermissions) {
            hasPromptedPermissions = true
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Manage AudioManager routing, AudioFocus, headset hotplug, mic mute, and cleanup
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val latestIsSpeakerOn by rememberUpdatedState(call.isSpeakerOn)
    val isAudioRoutingActive = call.state == CallState.OUTGOING_RINGING ||
        call.state == CallState.CONNECTING ||
        call.state == CallState.CONNECTED

    DisposableEffect(audioManager, isAudioRoutingActive) {
        val am = audioManager
        if (am == null || !isAudioRoutingActive) {
            onDispose { }
        } else {
            val focusGainResult = requestCallAudioFocus(am)
            val deviceCallback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    runCatching { applySpeakerRouting(am, latestIsSpeakerOn) }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    runCatching { applySpeakerRouting(am, latestIsSpeakerOn) }
                }
            }
            runCatching {
                am.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
            }
            onDispose {
                runCatching { am.unregisterAudioDeviceCallback(deviceCallback) }
                abandonCallAudioFocus(am, focusGainResult)
            }
        }
    }

    // Re-apply audio routing when Bluetooth permission is granted mid-call
    LaunchedEffect(hasBluetoothPermission, isAudioRoutingActive) {
        val am = audioManager ?: return@LaunchedEffect
        if (isAudioRoutingActive && hasBluetoothPermission) {
            runCatching { applySpeakerRouting(am, latestIsSpeakerOn) }
        }
    }

    // Keep active calls alive with microphone/camera Foreground Service on Android 14+
    val keepCallServiceAlive = isAudioRoutingActive && (hasMicPermission || (isVideoCall && hasCameraPermission))
    DisposableEffect(context, call.callId, keepCallServiceAlive, isVideoCall, hasMicPermission, hasCameraPermission, strings.languageCode) {
        if (keepCallServiceAlive) {
            CallForegroundService.start(
                context = context,
                callId = call.callId,
                remoteName = call.remoteNickname.ifBlank { call.remoteJid },
                isVideo = isVideoCall,
                languageCode = strings.languageCode
            )
        }
        onDispose {
            if (keepCallServiceAlive) {
                CallForegroundService.stop(context)
            }
        }
    }

    LaunchedEffect(call.state, call.isSpeakerOn) {
        val am = audioManager ?: return@LaunchedEffect
        try {
            if (isAudioRoutingActive) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                applySpeakerRouting(am, call.isSpeakerOn)
            } else if (call.state == CallState.ENDED) {
                resetAudioRouting(am)
            }
        } catch (e: Exception) {
            Log.w(TAG_CALL_SCREEN, "Audio routing error: ${e.message}")
        }
    }

    DisposableEffect(audioManager) {
        onDispose {
            audioManager?.let { resetAudioRouting(it) }
        }
    }

    // Proximity sensor screen-off wake lock for voice earpiece calls
    val enableProximityLock = !isVideoCall &&
        !call.isSpeakerOn &&
        (call.state == CallState.OUTGOING_RINGING ||
            call.state == CallState.CONNECTING ||
            call.state == CallState.CONNECTED)

    @SuppressLint("WakelockTimeout")
    DisposableEffect(context, enableProximityLock) {
        val wakeLock = if (enableProximityLock) {
            try {
                val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (pm != null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                    pm.newWakeLock(
                        PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                        "InChat:ProximityCallLock"
                    ).apply {
                        acquire(4 * 60 * 60 * 1000L)
                    }
                } else null
            } catch (e: Exception) {
                Log.w(TAG_CALL_SCREEN, "Proximity wake lock acquire error: ${e.message}")
                null
            }
        } else null

        onDispose {
            if (wakeLock != null) {
                try {
                    if (wakeLock.isHeld) {
                        wakeLock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    // Incoming ringtone & vibration playback respecting device ringer mode
    DisposableEffect(call.state, call.callId, audioManager) {
        val am = audioManager
        val ringerMode = am?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val ringtone = if (call.state == CallState.INCOMING_RINGING && ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                RingtoneManager.getRingtone(context, uri)?.apply {
                    audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        isLooping = true
                    }
                    play()
                }
            } catch (e: Exception) {
                Log.w(TAG_CALL_SCREEN, "Ringtone play error: ${e.message}")
                null
            }
        } else {
            null
        }
        val vibrator = if (call.state == CallState.INCOMING_RINGING && ringerMode != AudioManager.RINGER_MODE_SILENT) {
            startIncomingCallVibration(context)
        } else {
            null
        }
        onDispose {
            try {
                if (ringtone?.isPlaying == true) {
                    ringtone.stop()
                }
            } catch (_: Exception) {
            }
            try {
                vibrator?.cancel()
            } catch (_: Exception) {
            }
        }
    }

    // Outgoing ringback tone
    LaunchedEffect(call.state, call.callId) {
        if (call.state == CallState.OUTGOING_RINGING) {
            var toneGen: ToneGenerator? = null
            try {
                toneGen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 45)
                while (isActive) {
                    toneGen.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1000)
                    delay(3500)
                }
            } catch (e: Exception) {
                Log.w(TAG_CALL_SCREEN, "Ringback tone error: ${e.message}")
            } finally {
                try {
                    toneGen?.stopTone()
                    toneGen?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    val showLocalVideo = isVideoCall &&
        call.isVideoEnabled &&
        hasCameraPermission &&
        call.state != CallState.ENDED &&
        !cameraUnavailable &&
        localVideoTrack != null &&
        eglBaseContext != null

    val showRemoteVideo = isVideoCall &&
        call.state == CallState.CONNECTED &&
        call.isRemoteVideoEnabled &&
        remoteVideoTrack != null &&
        eglBaseContext != null

    val showLiveVideo = showRemoteVideo || showLocalVideo

    val backdropBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0B131E),
            Color(0xFF102235),
            Color(0xFF0A101A)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        event.changes.forEach { change ->
                            if (!change.isConsumed &&
                                (change.changedToDownIgnoreConsumed() || change.changedToUpIgnoreConsumed())
                            ) {
                                change.consume()
                            }
                        }
                    }
                }
            }
    ) {
        // Real WebRTC Remote Video (or full-screen Local preview while ringing)
        val primaryVideoTrack = when {
            showRemoteVideo -> remoteVideoTrack
            showLocalVideo -> localVideoTrack
            else -> null
        }
        val primaryVideoMirror = !showRemoteVideo && call.isFrontCamera
        if (primaryVideoTrack != null && eglBaseContext != null) {
            WebRtcVideoSurface(
                viewId = R.id.webrtc_primary_video_surface,
                track = primaryVideoTrack,
                eglBaseContext = eglBaseContext,
                mirror = primaryVideoMirror,
                isOverlay = false,
                onSurfaceError = {
                    if (!showRemoteVideo) {
                        cameraUnavailable = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (showLiveVideo) {
            // Subtle top & bottom gradient scrims for crisp readability over video
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                        )
                    )
            )
        }

        // Local camera Picture-in-Picture when remote video is active
        if (showRemoteVideo && showLocalVideo && localVideoTrack != null && eglBaseContext != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 16.dp)
                    .width(112.dp)
                    .height(156.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        width = 1.5.dp,
                        color = Color.White.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                WebRtcVideoSurface(
                    viewId = R.id.webrtc_pip_video_surface,
                    track = localVideoTrack,
                    eglBaseContext = eglBaseContext,
                    mirror = call.isFrontCamera,
                    isOverlay = true,
                    cornerRadiusDp = 18f,
                    onSurfaceError = { cameraUnavailable = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header & Caller Info
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(top = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isVideoCall) Icons.Default.Videocam else Icons.Default.Call,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isVideoCall) strings.callVideo else strings.callVoice,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                val remoteAvatarBitmap = rememberAvatarBitmap(remoteAvatarBytes)
                val showCallerAvatar = !showRemoteVideo || call.state != CallState.CONNECTED

                Spacer(modifier = Modifier.height(if (!showCallerAvatar) 12.dp else 28.dp))

                if (showCallerAvatar) {
                    Surface(
                        modifier = Modifier
                            .size(96.dp)
                            .border(
                                width = 2.dp,
                                color = if (call.state == CallState.CONNECTED) OnlineGreen else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            ),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (remoteAvatarBitmap != null) {
                                Image(
                                    bitmap = remoteAvatarBitmap,
                                    contentDescription = String.format(
                                        strings.avatarOfUserFormat,
                                        call.remoteNickname.ifBlank { call.remoteJid }
                                    ),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = call.remoteNickname.ifBlank { call.remoteJid }.take(1).uppercase(Locale.getDefault()),
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                }

                if (!showCallerAvatar && remoteAvatarBitmap != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(32.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                        ) {
                            Image(
                                bitmap = remoteAvatarBitmap,
                                contentDescription = String.format(
                                    strings.avatarOfUserFormat,
                                    call.remoteNickname.ifBlank { call.remoteJid }
                                ),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Text(
                            text = call.remoteNickname,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Text(
                        text = call.remoteNickname,
                        color = Color.White,
                        fontSize = if (!showCallerAvatar) 20.sp else 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = call.remoteJid,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                val localizedDetail = remember(call.statusDetail, strings) {
                    localizeCallStatusDetail(call.statusDetail, strings)
                }

                val statusText = when (call.state) {
                    CallState.OUTGOING_RINGING -> localizedDetail.ifBlank { strings.calling }
                    CallState.INCOMING_RINGING -> localizedDetail.ifBlank {
                        "${strings.incomingCall} (${if (isVideoCall) strings.callVideo else strings.callVoice})"
                    }
                    CallState.CONNECTING -> localizedDetail.ifBlank { strings.callConnecting }
                    CallState.CONNECTED -> formatDuration(call.durationSeconds)
                    CallState.ENDED -> localizedDetail.ifBlank { strings.callEnded }
                    CallState.IDLE -> ""
                }

                Text(
                    text = statusText,
                    color = when (call.state) {
                        CallState.CONNECTED -> OnlineGreen
                        CallState.CONNECTING -> Color(0xFF93C5FD)
                        CallState.ENDED -> Color(0xFFFF8A80)
                        else -> Color.White
                    },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                if (call.state == CallState.CONNECTED &&
                    localizedDetail.isNotBlank() &&
                    !call.statusDetail.equals("Terhubung", ignoreCase = true)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = localizedDetail,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Middle Banners (Missing Permissions / Camera Off / Camera Unavailable)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val missingMic = !hasMicPermission && call.state != CallState.ENDED
                val missingCam = isVideoCall && !hasCameraPermission && call.state != CallState.ENDED

                if (missingMic || missingCam) {
                    val missingList = buildList {
                        if (missingMic) add(Manifest.permission.RECORD_AUDIO)
                        if (missingCam) add(Manifest.permission.CAMERA)
                    }
                    val permLabel = when {
                        missingMic && missingCam -> "${strings.permissionMicRequired} ${strings.permissionCamRequired}"
                        missingCam -> strings.permissionCamRequired
                        else -> strings.permissionMicRequired
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1E293B).copy(alpha = 0.88f),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = Color(0xFFFBBF24),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = permLabel,
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    val activity = context.findActivity()
                                    val permanentlyDenied = hasPromptedPermissions && activity != null &&
                                        missingList.none { perm ->
                                            ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                                        }
                                    if (permanentlyDenied) {
                                        openAppSettingsForCallPermissions(context)
                                    } else {
                                        hasPromptedPermissions = true
                                        permissionLauncher.launch(missingList.toTypedArray())
                                    }
                                },
                                modifier = Modifier.testTag("grant_call_permission_button")
                            ) {
                                Text(strings.grantPermission, color = OnlineGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                val showRemoteCamOffBanner = isVideoCall &&
                    call.state == CallState.CONNECTED &&
                    !showRemoteVideo &&
                    !call.isRemoteVideoEnabled
                val showLocalCamBanner = isVideoCall &&
                    call.state != CallState.ENDED &&
                    !showLiveVideo &&
                    hasCameraPermission

                if (showRemoteCamOffBanner || showLocalCamBanner) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.12f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideocamOff,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when {
                                    cameraUnavailable -> strings.cameraUnavailable
                                    showRemoteCamOffBanner -> strings.remoteCameraOff
                                    else -> strings.cameraOff
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Bottom Control Dock
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.82f),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (call.state) {
                        CallState.ENDED -> {
                            Button(
                                onClick = onDismissEnded,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("call_dismiss_button")
                            ) {
                                Text(strings.close, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        CallState.INCOMING_RINGING -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CallActionButton(
                                    icon = Icons.Default.Close,
                                    color = DndRed,
                                    onClick = onReject,
                                    label = strings.rejectCall,
                                    buttonSize = 64.dp,
                                    testTag = "call_reject_button"
                                )
                                CallActionButton(
                                    icon = if (isVideoCall) Icons.Default.VideoCall else Icons.Default.Call,
                                    color = OnlineGreen,
                                    onClick = onAccept,
                                    label = strings.acceptCall,
                                    buttonSize = 64.dp,
                                    testTag = "call_accept_button"
                                )
                            }
                        }

                        else -> {
                            if (isVideoCall) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CallActionButton(
                                        icon = if (call.isAudioMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                        color = if (call.isAudioMuted) Color(0xFF475569) else Color.White.copy(alpha = 0.18f),
                                        onClick = onToggleMute,
                                        label = if (call.isAudioMuted) strings.unmute else strings.mute,
                                        buttonSize = 52.dp,
                                        testTag = "call_mute_button"
                                    )
                                    CallActionButton(
                                        icon = if (call.isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeDown,
                                        color = if (call.isSpeakerOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f),
                                        onClick = onToggleSpeaker,
                                        label = strings.speaker,
                                        buttonSize = 52.dp,
                                        testTag = "call_speaker_button"
                                    )
                                    CallActionButton(
                                        icon = if (call.isVideoEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                        color = if (call.isVideoEnabled) Color.White.copy(alpha = 0.18f) else Color(0xFF475569),
                                        onClick = onToggleVideo,
                                        label = strings.callVideoLabel,
                                        buttonSize = 52.dp,
                                        testTag = "call_video_button"
                                    )
                                    CallActionButton(
                                        icon = Icons.Default.Cameraswitch,
                                        color = Color.White.copy(alpha = 0.18f),
                                        onClick = onSwitchCamera,
                                        label = strings.switchCamera,
                                        buttonSize = 52.dp,
                                        testTag = "call_switch_camera_button"
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = onEnd,
                                    colors = ButtonDefaults.buttonColors(containerColor = DndRed),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .width(160.dp)
                                        .height(54.dp)
                                        .testTag("call_end_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CallEnd,
                                        contentDescription = strings.endCall,
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.endCall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CallActionButton(
                                        icon = if (call.isAudioMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                        color = if (call.isAudioMuted) Color(0xFF475569) else Color.White.copy(alpha = 0.18f),
                                        onClick = onToggleMute,
                                        label = if (call.isAudioMuted) strings.unmute else strings.mute,
                                        buttonSize = 56.dp,
                                        testTag = "call_mute_button"
                                    )
                                    CallActionButton(
                                        icon = Icons.Default.CallEnd,
                                        color = DndRed,
                                        onClick = onEnd,
                                        label = strings.endCall,
                                        buttonSize = 64.dp,
                                        testTag = "call_end_button"
                                    )
                                    CallActionButton(
                                        icon = if (call.isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeDown,
                                        color = if (call.isSpeakerOn) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f),
                                        onClick = onToggleSpeaker,
                                        label = strings.speaker,
                                        buttonSize = 56.dp,
                                        testTag = "call_speaker_button"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebRtcVideoSurface(
    viewId: Int,
    track: VideoTrack,
    eglBaseContext: EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean,
    cornerRadiusDp: Float = 0f,
    onSurfaceError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(context, viewId, isOverlay) {
        SurfaceViewRenderer(context).apply {
            id = viewId
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(false)
            setZOrderMediaOverlay(isOverlay)
            isFocusable = false
            isFocusableInTouchMode = false
            if (cornerRadiusDp > 0f) {
                val radiusPx = cornerRadiusDp * context.resources.displayMetrics.density
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
                    }
                }
                clipToOutline = true
            }
        }
    }

    val isInitialized = remember(renderer) { AtomicBoolean(false) }
    val hasValidSurface = remember(renderer) { AtomicBoolean(false) }
    val attachedTrackRef = remember(renderer) { AtomicReference<VideoTrack?>(null) }

    DisposableEffect(renderer, eglBaseContext) {
        val surfaceCallback = object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                hasValidSurface.set(holder.surface?.isValid == true)
            }

            override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int
            ) {
                hasValidSurface.set(holder.surface?.isValid == true)
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                hasValidSurface.set(false)
            }
        }
        renderer.holder.addCallback(surfaceCallback)
        hasValidSurface.set(renderer.holder.surface?.isValid == true)
        try {
            renderer.init(eglBaseContext, null)
            isInitialized.set(true)
        } catch (e: Exception) {
            Log.w(TAG_CALL_SCREEN, "SurfaceViewRenderer init error: ${e.message}")
            onSurfaceError()
        }
        onDispose {
            attachedTrackRef.getAndSet(null)?.let { prevTrack ->
                runCatching { prevTrack.removeSink(renderer) }
            }
            hasValidSurface.set(false)
            runCatching { renderer.holder.removeCallback(surfaceCallback) }
            if (isInitialized.compareAndSet(true, false)) {
                runCatching { renderer.release() }
            }
        }
    }

    DisposableEffect(renderer, eglBaseContext, track) {
        if (isInitialized.get()) {
            try {
                track.addSink(renderer)
                attachedTrackRef.set(track)
            } catch (e: Exception) {
                Log.w(TAG_CALL_SCREEN, "VideoTrack addSink error: ${e.message}")
                onSurfaceError()
            }
        }
        onDispose {
            if (attachedTrackRef.compareAndSet(track, null)) {
                runCatching { track.removeSink(renderer) }
            }
        }
    }

    AndroidView(
        factory = { renderer },
        update = { view ->
            view.setMirror(mirror)
        },
        modifier = modifier
    )
}

@Composable
fun CallActionButton(
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    label: String,
    buttonSize: Dp = 60.dp,
    testTag: String? = null
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .background(color)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

private fun applySpeakerRouting(audioManager: AudioManager, enableSpeaker: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        try {
            val devices = audioManager.availableCommunicationDevices
            val target = if (enableSpeaker) {
                devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            } else {
                val nonSpeakerPriority = listOf(
                    AudioDeviceInfo.TYPE_BLE_HEADSET,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_HEARING_AID,
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET
                )
                nonSpeakerPriority.firstNotNullOfOrNull { prefType ->
                    devices.firstOrNull { it.type == prefType }
                } ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            }
            if (target != null) {
                audioManager.setCommunicationDevice(target)
                return
            }
        } catch (se: SecurityException) {
            Log.w(TAG_CALL_SCREEN, "Bluetooth/audio device permission note: ${se.message}")
        } catch (e: Exception) {
            Log.w(TAG_CALL_SCREEN, "setCommunicationDevice warning: ${e.message}")
        }
    }
    @Suppress("DEPRECATION")
    try {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasBtSco = outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
        if (!enableSpeaker && hasBtSco) {
            audioManager.isSpeakerphoneOn = false
            audioManager.startBluetoothSco()
            audioManager.isBluetoothScoOn = true
        } else {
            if (audioManager.isBluetoothScoOn) {
                audioManager.isBluetoothScoOn = false
                audioManager.stopBluetoothSco()
            }
            audioManager.isSpeakerphoneOn = enableSpeaker
        }
    } catch (_: Exception) {
        audioManager.isSpeakerphoneOn = enableSpeaker
    }
}

private fun resetAudioRouting(audioManager: AudioManager) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.clearCommunicationDevice()
        }
        @Suppress("DEPRECATION")
        if (audioManager.isBluetoothScoOn) {
            audioManager.isBluetoothScoOn = false
            audioManager.stopBluetoothSco()
        }
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = false
        audioManager.mode = AudioManager.MODE_NORMAL
    } catch (_: Exception) {
    }
}

private fun hasBluetoothAudioOutput(audioManager: AudioManager?): Boolean {
    if (audioManager == null) return false
    return runCatching {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }.getOrDefault(false)
}

private fun requestCallAudioFocus(audioManager: AudioManager): Any? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .build()
            audioManager.requestAudioFocus(req)
            req
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
            null
        }
    } catch (_: Exception) {
        null
    }
}

private fun abandonCallAudioFocus(audioManager: AudioManager, focusToken: Any?) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusToken is AudioFocusRequest) {
            audioManager.abandonAudioFocusRequest(focusToken)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    } catch (_: Exception) {
    }
}

private fun startIncomingCallVibration(context: Context): Vibrator? {
    return try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator != null && vibrator.hasVibrator()) {
            val pattern = longArrayOf(0L, 700L, 500L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, 0)
            }
            vibrator
        } else null
    } catch (_: Exception) {
        null
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppSettingsForCallPermissions(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

private fun formatDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private val WAITING_DEVICE_REGEX = Regex("^Menunggu respons perangkat \\((.+)\\)\\.\\.\\.$")
private val PARENS_DETAIL_REGEX = Regex("\\(([^)]+)\\)$")

private fun localizeCallStatusDetail(rawDetail: String, strings: AppStrings): String {
    val trimmed = rawDetail.trim()
    if (trimmed.isEmpty()) return ""
    WAITING_DEVICE_REGEX.matchEntire(trimmed)?.let { match ->
        return String.format(strings.callStatusWaitingDeviceFormat, match.groupValues[1])
    }
    return when (trimmed) {
        "Panggilan masuk..." -> strings.callStatusIncoming
        "Menyiapkan media & menghubungi..." -> strings.callStatusPreparingMedia
        "Memanggil perangkat kontak..." -> strings.callStatusCallingDevice
        "Kontak tidak terlihat online, memanggil..." -> strings.callStatusContactOfflineCalling
        "Menyambung media (ICE)..." -> strings.callStatusConnectingIce
        "Terhubung" -> strings.callConnected
        "Koneksi media terganggu..." -> strings.callStatusMediaInterrupted
        "Dijawab di perangkat lain" -> strings.callStatusAnsweredElsewhere
        "Panggilan ditolak" -> strings.callRejected
        "Panggilan dibatalkan" -> strings.callStatusCancelled
        "Panggilan berakhir" -> strings.callEnded
        "Tidak ada jawaban" -> strings.callTimeout
        "Koneksi XMPP terputus" -> strings.callStatusXmppDisconnected
        "Gagal menginisialisasi WebRTC" -> strings.callStatusWebRtcInitFailed
        "Gagal memulai WebRTC" -> strings.callStatusWebRtcStartFailed
        "Gagal menyiapkan panggilan" -> strings.callStatusPrepareFailed
        "Gagal menyambungkan panggilan" -> strings.callStatusConnectFailed
        "Gagal membuat Offer SDP" -> strings.callStatusSdpOfferFailed
        "Gagal mengonversi SDP ke Jingle" -> strings.callStatusSdpToJingleFailed
        "Gagal negosiasi media" -> strings.callStatusMediaNegotiationFailed
        "Gagal negosiasi SDP" -> strings.callStatusSdpNegotiationFailed
        "Gagal menyusun jawaban Jingle" -> strings.callStatusJingleAnswerFailed
        "Lawan tidak mengirim transport WebRTC" -> strings.callStatusNoWebRtcTransport
        "Lawan tidak mendukung WebRTC" -> strings.callStatusPeerNoWebRtc
        "Koneksi media gagal (NAT/Firewall)" -> strings.callStatusMediaFailedNat
        "Koneksi media gagal (timeout ICE)" -> strings.callStatusMediaFailedTimeout
        "Lawan sedang sibuk" -> strings.callErrBusy
        "Lawan tidak mendukung/menolak panggilan" -> strings.callErrGeneric
        "Mikrofon gagal diinisialisasi" -> strings.callErrMicInit
        "Mikrofon gagal diaktifkan" -> strings.callErrMicStart
        "Gangguan input mikrofon" -> strings.callErrMicInput
        "Speaker gagal diinisialisasi" -> strings.callErrSpeakerInit
        "Output suara gagal diaktifkan" -> strings.callErrAudioOutputStart
        "Gangguan output suara" -> strings.callErrAudioOutput
        "Kamera perangkat tidak tersedia (mode audio)" -> strings.callErrCamUnavailableAudioMode
        "Kamera gagal dibuka (mode audio)" -> strings.callErrCamOpenFailedAudioMode
        else -> {
            val detail = PARENS_DETAIL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
            when {
                trimmed.startsWith("Lawan sedang offline / tidak terjangkau") && detail != null ->
                    String.format(strings.callErrRecipientUnavailable, detail)
                trimmed.startsWith("Lawan belum mendukung panggilan") && detail != null ->
                    String.format(strings.callErrUnsupported, detail)
                trimmed.startsWith("Tujuan panggilan tidak ditemukan") && detail != null ->
                    String.format(strings.callErrNotFound, detail)
                trimmed.startsWith("Panggilan diblokir/ditolak server") && detail != null ->
                    String.format(strings.callErrBlocked, detail)
                trimmed.startsWith("Format panggilan ditolak lawan") && detail != null ->
                    String.format(strings.callErrNotAcceptable, detail)
                trimmed.startsWith("Lawan tidak mendukung/menolak panggilan") && detail != null ->
                    String.format(strings.callErrGenericWithDetail, detail)
                else -> trimmed
            }
        }
    }
}

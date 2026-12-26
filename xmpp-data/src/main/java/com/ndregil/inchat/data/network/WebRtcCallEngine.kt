package com.ndregil.inchat.data.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native WebRTC media engine backed by Stream WebRTC Android (`org.webrtc`).
 * Serializes all PeerConnection & camera operations onto a dedicated single-thread dispatcher
 * to guarantee thread-safe lifecycle and clean resource teardown.
 */
class WebRtcCallEngine(context: Context) {

    companion object {
        private const val TAG = "WebRtcCallEngine"
        private const val STREAM_ID = "inchat-stream"
        private const val AUDIO_TRACK_ID = "inchat-audio"
        private const val VIDEO_TRACK_ID = "inchat-video"
        private const val CAPTURE_WIDTH = 640
        private const val CAPTURE_HEIGHT = 480
        private const val CAPTURE_FPS = 24

        private val factoryInitialized = AtomicBoolean(false)

        private fun ensureWebRtcInitialized(appContext: Context) {
            if (factoryInitialized.compareAndSet(false, true)) {
                try {
                    val options = PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                    PeerConnectionFactory.initialize(options)
                } catch (t: Throwable) {
                    factoryInitialized.set(false)
                    Log.e(TAG, "PeerConnectionFactory.initialize failed: ${t.message}", t)
                }
            }
        }
    }

    interface Callbacks {
        fun onLocalIceCandidate(candidate: IceCandidate)
        fun onIceConnectionStateChanged(state: PeerConnection.IceConnectionState)
        fun onEngineError(message: String)
        fun onCameraUnavailable(message: String) {}
        fun onRenegotiationRequired(mediaTypes: List<String>) {}
    }

    private val appContext: Context = context.applicationContext
    private val webrtcExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "InChat-WebRTC").apply { isDaemon = true }
    }
    private val webrtcDispatcher = webrtcExecutor.asCoroutineDispatcher()
    private val engineScope = CoroutineScope(SupervisorJob() + webrtcDispatcher)

    @Volatile
    private var eglBaseInstance: EglBase? = null
    private val eglBaseLock = Any()
    private val eglBase: EglBase
        get() = eglBaseInstance ?: synchronized(eglBaseLock) {
            eglBaseInstance ?: EglBase.create().also { eglBaseInstance = it }
        }
    val eglBaseContext: EglBase.Context
        get() = eglBase.eglBaseContext

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private var activeCallId: String? = null
    private var isVideoSession: Boolean = false
    private var isFrontCameraDesired: Boolean = true
    private var isVideoDesired: Boolean = false
    private var isAudioMutedDesired: Boolean = false
    private var isCapturing: Boolean = false
    private var callbacks: Callbacks? = null

    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var audioSender: RtpSender? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackObj: VideoTrack? = null
    private var videoSender: RtpSender? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var remoteDescriptionApplied: Boolean = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()

    suspend fun startSession(
        callId: String,
        isVideo: Boolean,
        iceServers: List<PeerConnection.IceServer>,
        callbacks: Callbacks
    ): Result<Unit> = withContext(webrtcDispatcher) {
        runCatching {
            disposeSessionInternal()
            ensureWebRtcInitialized(appContext)

            this@WebRtcCallEngine.activeCallId = callId
            this@WebRtcCallEngine.isVideoSession = isVideo
            this@WebRtcCallEngine.isVideoDesired = isVideo
            this@WebRtcCallEngine.isFrontCameraDesired = true
            this@WebRtcCallEngine.isAudioMutedDesired = false
            this@WebRtcCallEngine.callbacks = callbacks
            this@WebRtcCallEngine.remoteDescriptionApplied = false
            this@WebRtcCallEngine.pendingRemoteCandidates.clear()

            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(
                    JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
                )
                .setUseHardwareNoiseSuppressor(
                    JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
                )
                .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                    override fun onWebRtcAudioRecordInitError(errorMessage: String) {
                        Log.w(TAG, "AudioRecord init error: $errorMessage")
                        callbacks?.onEngineError("Mikrofon gagal diinisialisasi")
                    }

                    override fun onWebRtcAudioRecordStartError(
                        errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode,
                        errorMessage: String
                    ) {
                        Log.w(TAG, "AudioRecord start error ($errorCode): $errorMessage")
                        callbacks?.onEngineError("Mikrofon gagal diaktifkan")
                    }

                    override fun onWebRtcAudioRecordError(errorMessage: String) {
                        Log.w(TAG, "AudioRecord error: $errorMessage")
                        callbacks?.onEngineError("Gangguan input mikrofon")
                    }
                })
                .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                    override fun onWebRtcAudioTrackInitError(errorMessage: String) {
                        Log.w(TAG, "AudioTrack init error: $errorMessage")
                        callbacks?.onEngineError("Speaker gagal diinisialisasi")
                    }

                    override fun onWebRtcAudioTrackStartError(
                        errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode,
                        errorMessage: String
                    ) {
                        Log.w(TAG, "AudioTrack start error ($errorCode): $errorMessage")
                        callbacks?.onEngineError("Output suara gagal diaktifkan")
                    }

                    override fun onWebRtcAudioTrackError(errorMessage: String) {
                        Log.w(TAG, "AudioTrack error: $errorMessage")
                        callbacks?.onEngineError("Gangguan output suara")
                    }
                })
                .createAudioDeviceModule()
            audioDeviceModule = adm

            val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
            val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
            val pcf = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .setVideoEncoderFactory(encoderFactory)
                .setVideoDecoderFactory(decoderFactory)
                .createPeerConnectionFactory()
            factory = pcf

            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                iceTransportsType = PeerConnection.IceTransportsType.ALL
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            }

            val pc = pcf.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    if (newState != null) {
                        Log.d(TAG, "ICE state -> $newState (callId=$callId)")
                        callbacks.onIceConnectionStateChanged(newState)
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}

                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null) {
                        callbacks.onLocalIceCandidate(candidate)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onAddStream(stream: org.webrtc.MediaStream?) {
                    val track = stream?.videoTracks?.firstOrNull()
                    if (track != null) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onRemoveStream(stream: org.webrtc.MediaStream?) {
                    _remoteVideoTrack.value = null
                }

                override fun onDataChannel(dataChannel: org.webrtc.DataChannel?) {}

                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(
                    receiver: RtpReceiver?,
                    mediaStreams: Array<out org.webrtc.MediaStream>?
                ) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onRemoveTrack(receiver: RtpReceiver?) {
                    val track = receiver?.track()
                    if (track is VideoTrack && _remoteVideoTrack.value?.id() == track.id()) {
                        _remoteVideoTrack.value = null
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }
            }) ?: throw IllegalStateException("Gagal membuat WebRTC PeerConnection")

            peerConnection = pc

            // Attach local audio (if permission granted) or reserve audio transceiver
            setupLocalAudioInternal(pcf, pc)

            // Attach local video if video call
            if (isVideo) {
                setupLocalVideoInternal(pcf, pc)
            }
        }
    }

    private fun setupLocalAudioInternal(pcf: PeerConnectionFactory, pc: PeerConnection): Boolean {
        if (localAudioTrack != null) return false
        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            Log.w(TAG, "RECORD_AUDIO not granted yet; reserving audio transceiver")
            val existingAudioTransceiver = pc.transceivers.firstOrNull {
                it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
            }
            if (existingAudioTransceiver == null) {
                pc.addTransceiver(
                    MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
                )
            }
            return false
        }

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
        }
        val aSource = pcf.createAudioSource(constraints)
        val aTrack = pcf.createAudioTrack(AUDIO_TRACK_ID, aSource).apply {
            setEnabled(!isAudioMutedDesired)
        }
        audioSource = aSource
        localAudioTrack = aTrack

        val audioTransceiver = pc.transceivers.firstOrNull {
            it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
        }
        val existingAudioSender = pc.senders.firstOrNull {
            it.track()?.kind() == MediaStreamTrack.AUDIO_TRACK_KIND
        } ?: audioTransceiver?.sender

        audioSender = if (existingAudioSender != null && existingAudioSender.track() == null) {
            runCatching {
                if (audioTransceiver != null &&
                    audioTransceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_RECV &&
                    audioTransceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_ONLY
                ) {
                    audioTransceiver.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
                }
            }
            existingAudioSender.setTrack(aTrack, false)
            existingAudioSender
        } else {
            pc.addTrack(aTrack, listOf(STREAM_ID))
        }
        return true
    }

    private fun setupLocalVideoInternal(pcf: PeerConnectionFactory, pc: PeerConnection): Boolean {
        if (localVideoTrackObj != null) return false
        val hasCam = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasCam) {
            Log.w(TAG, "CAMERA not granted yet; reserving video transceiver")
            val existingVideoTransceiver = pc.transceivers.firstOrNull {
                it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
            }
            if (existingVideoTransceiver == null) {
                pc.addTransceiver(
                    MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                    RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
                )
            }
            return false
        }

        val capturer = createCameraCapturer(isFrontCameraDesired)
        if (capturer == null) {
            Log.w(TAG, "No camera device found on device")
            callbacks?.onCameraUnavailable("Kamera perangkat tidak tersedia (mode audio)")
            return false
        }

        var createdTexHelper: SurfaceTextureHelper? = null
        var createdVideoSource: VideoSource? = null
        var createdVideoTrack: VideoTrack? = null
        try {
            val texHelper = SurfaceTextureHelper.create("InChatCaptureThread", eglBase.eglBaseContext)
                ?: throw IllegalStateException("Gagal membuat SurfaceTextureHelper")
            createdTexHelper = texHelper
            val vSource = pcf.createVideoSource(capturer.isScreencast)
            createdVideoSource = vSource
            capturer.initialize(texHelper, appContext, vSource.capturerObserver)

            val vTrack = pcf.createVideoTrack(VIDEO_TRACK_ID, vSource).apply {
                setEnabled(isVideoDesired)
            }
            createdVideoTrack = vTrack

            surfaceTextureHelper = texHelper
            videoSource = vSource
            videoCapturer = capturer
            localVideoTrackObj = vTrack
            _localVideoTrack.value = vTrack

            if (isVideoDesired) {
                startCapturerSafe(capturer)
            }

            val videoTransceiver = pc.transceivers.firstOrNull {
                it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
            }
            val existingVideoSender = pc.senders.firstOrNull {
                it.track()?.kind() == MediaStreamTrack.VIDEO_TRACK_KIND
            } ?: videoTransceiver?.sender

            videoSender = if (existingVideoSender != null && existingVideoSender.track() == null) {
                runCatching {
                    if (videoTransceiver != null &&
                        videoTransceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_RECV &&
                        videoTransceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_ONLY
                    ) {
                        videoTransceiver.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
                    }
                }
                existingVideoSender.setTrack(vTrack, false)
                existingVideoSender
            } else {
                pc.addTrack(vTrack, listOf(STREAM_ID))
            }
            return true
        } catch (t: Throwable) {
            Log.w(TAG, "Camera initialization failed, continuing audio-only: ${t.message}", t)
            runCatching { capturer.dispose() }
            runCatching { createdVideoTrack?.dispose() }
            runCatching { createdVideoSource?.dispose() }
            runCatching { createdTexHelper?.dispose() }
            videoCapturer = null
            localVideoTrackObj = null
            videoSource = null
            surfaceTextureHelper = null
            _localVideoTrack.value = null
            val existingVideoTransceiver = pc.transceivers.firstOrNull {
                it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
            }
            if (existingVideoTransceiver == null) {
                runCatching {
                    pc.addTransceiver(
                        MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                        RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
                    )
                }
            }
            callbacks?.onCameraUnavailable("Kamera gagal dibuka (mode audio)")
            return false
        }
    }

    private fun createCameraCapturer(preferFront: Boolean): CameraVideoCapturer? {
        val enumerator = if (Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(true)
        }
        val names = enumerator.deviceNames
        val preferred = names.firstOrNull { name ->
            if (preferFront) enumerator.isFrontFacing(name) else enumerator.isBackFacing(name)
        }
        val fallback = names.firstOrNull()
        val chosen = preferred ?: fallback ?: return null
        return try {
            enumerator.createCapturer(chosen, null)
        } catch (e: Exception) {
            Log.w(TAG, "createCapturer failed for $chosen: ${e.message}")
            null
        }
    }

    private fun startCapturerSafe(capturer: CameraVideoCapturer) {
        if (isCapturing) return
        try {
            capturer.startCapture(CAPTURE_WIDTH, CAPTURE_HEIGHT, CAPTURE_FPS)
            isCapturing = true
        } catch (e: Exception) {
            Log.w(TAG, "startCapture failed: ${e.message}")
        }
    }

    private fun stopCapturerSafe(capturer: CameraVideoCapturer?) {
        if (capturer == null || !isCapturing) return
        try {
            capturer.stopCapture()
        } catch (e: Exception) {
            Log.w(TAG, "stopCapture warning: ${e.message}")
        } finally {
            isCapturing = false
        }
    }

    fun refreshPermissionsAfterGrant(callId: String) {
        engineScope.launch {
            if (activeCallId != callId) return@launch
            val pcf = factory ?: return@launch
            val pc = peerConnection ?: return@launch
            val addedTypes = mutableListOf<String>()
            if (setupLocalAudioInternal(pcf, pc)) {
                addedTypes.add("audio")
            }
            if (isVideoSession && setupLocalVideoInternal(pcf, pc)) {
                addedTypes.add("video")
            }
            if (addedTypes.isNotEmpty() && pc.localDescription != null) {
                callbacks?.onRenegotiationRequired(addedTypes)
            }
        }
    }

    suspend fun createOfferAndSetLocal(callId: String): Result<SessionDescription> =
        withContext(webrtcDispatcher) {
            runCatching {
                if (activeCallId != callId) throw IllegalStateException("Sesi WebRTC tidak cocok")
                val pc = peerConnection ?: throw IllegalStateException("PeerConnection belum siap")
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(
                        MediaConstraints.KeyValuePair(
                            "OfferToReceiveVideo",
                            if (isVideoSession) "true" else "false"
                        )
                    )
                }
                ensureDesiredTransceiverDirections(pc)
                val offer = awaitCreateSdp { observer -> pc.createOffer(observer, constraints) }
                awaitSetSdp { observer -> pc.setLocalDescription(observer, offer) }
                offer
            }
        }

    suspend fun applyRemoteOfferAndCreateAnswer(
        callId: String,
        remoteOfferSdp: String
    ): Result<SessionDescription> = withContext(webrtcDispatcher) {
        runCatching {
            if (activeCallId != callId) throw IllegalStateException("Sesi WebRTC tidak cocok")
            val pc = peerConnection ?: throw IllegalStateException("PeerConnection belum siap")
            val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, remoteOfferSdp)
            awaitSetSdp { observer -> pc.setRemoteDescription(observer, remoteDesc) }
            remoteDescriptionApplied = true
            flushPendingRemoteCandidates(pc)

            ensureDesiredTransceiverDirections(pc)
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(
                    MediaConstraints.KeyValuePair(
                        "OfferToReceiveVideo",
                        if (isVideoSession) "true" else "false"
                    )
                )
            }
            val answer = awaitCreateSdp { observer -> pc.createAnswer(observer, constraints) }
            awaitSetSdp { observer -> pc.setLocalDescription(observer, answer) }
            answer
        }
    }

    private fun ensureDesiredTransceiverDirections(pc: PeerConnection) {
        pc.transceivers.forEach { transceiver ->
            when (transceiver.mediaType) {
                MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO -> {
                    if (transceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_RECV &&
                        transceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_ONLY
                    ) {
                        runCatching {
                            transceiver.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
                        }
                    }
                }
                MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO -> {
                    if (isVideoSession && localVideoTrackObj != null &&
                        transceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_RECV &&
                        transceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_ONLY
                    ) {
                        runCatching {
                            transceiver.setDirection(RtpTransceiver.RtpTransceiverDirection.SEND_RECV)
                        }
                    }
                }
                else -> {}
            }
        }
    }

    suspend fun applyRemoteAnswer(
        callId: String,
        remoteAnswerSdp: String
    ): Result<Unit> = withContext(webrtcDispatcher) {
        runCatching {
            if (activeCallId != callId) throw IllegalStateException("Sesi WebRTC tidak cocok")
            val pc = peerConnection ?: throw IllegalStateException("PeerConnection belum siap")
            val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, remoteAnswerSdp)
            awaitSetSdp { observer -> pc.setRemoteDescription(observer, remoteDesc) }
            remoteDescriptionApplied = true
            flushPendingRemoteCandidates(pc)
        }
    }

    fun addRemoteIceCandidate(callId: String, candidate: IceCandidate) {
        engineScope.launch {
            if (activeCallId != callId) return@launch
            val pc = peerConnection ?: return@launch
            if (!remoteDescriptionApplied) {
                pendingRemoteCandidates.add(candidate)
            } else {
                try {
                    pc.addIceCandidate(candidate)
                } catch (e: Exception) {
                    Log.w(TAG, "addIceCandidate failed: ${e.message}")
                }
            }
        }
    }

    private fun flushPendingRemoteCandidates(pc: PeerConnection) {
        if (pendingRemoteCandidates.isEmpty()) return
        val copy = pendingRemoteCandidates.toList()
        pendingRemoteCandidates.clear()
        copy.forEach { cand ->
            try {
                pc.addIceCandidate(cand)
            } catch (e: Exception) {
                Log.w(TAG, "flush addIceCandidate failed: ${e.message}")
            }
        }
    }

    fun setAudioMuted(muted: Boolean) {
        engineScope.launch {
            isAudioMutedDesired = muted
            localAudioTrack?.setEnabled(!muted)
        }
    }

    fun setVideoEnabled(enabled: Boolean) {
        engineScope.launch {
            isVideoDesired = enabled
            localVideoTrackObj?.setEnabled(enabled)
            val capturer = videoCapturer
            if (capturer != null) {
                if (enabled) {
                    startCapturerSafe(capturer)
                } else {
                    stopCapturerSafe(capturer)
                }
            } else if (enabled && isVideoSession) {
                val pcf = factory
                val pc = peerConnection
                if (pcf != null && pc != null) {
                    setupLocalVideoInternal(pcf, pc)
                }
            }
        }
    }

    fun switchCamera(onSwitched: (Boolean) -> Unit) {
        engineScope.launch {
            val capturer = videoCapturer ?: return@launch
            capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                    isFrontCameraDesired = isFrontCamera
                    onSwitched(isFrontCamera)
                }

                override fun onCameraSwitchError(errorDescription: String?) {
                    Log.w(TAG, "switchCamera error: $errorDescription")
                }
            })
        }
    }

    fun endSession(callId: String? = null) {
        engineScope.launch {
            if (callId != null && activeCallId != null && activeCallId != callId) {
                return@launch
            }
            val hadVideoTracks = _localVideoTrack.value != null || _remoteVideoTrack.value != null
            stopCapturerSafe(videoCapturer)
            _localVideoTrack.value = null
            _remoteVideoTrack.value = null
            if (hadVideoTracks) {
                // Allow Compose SurfaceViewRenderer DisposableEffect to removeSink before track.dispose()
                delay(120L)
            }
            if (callId != null && activeCallId != null && activeCallId != callId) {
                return@launch
            }
            disposeSessionInternal()
        }
    }

    fun release() {
        engineScope.launch {
            _localVideoTrack.value = null
            _remoteVideoTrack.value = null
            stopCapturerSafe(videoCapturer)
            disposeSessionInternal()
            synchronized(eglBaseLock) {
                try {
                    eglBaseInstance?.release()
                } catch (_: Exception) {
                }
                eglBaseInstance = null
            }
        }
    }

    private fun disposeSessionInternal() {
        activeCallId = null
        callbacks = null
        remoteDescriptionApplied = false
        pendingRemoteCandidates.clear()

        _localVideoTrack.value = null
        _remoteVideoTrack.value = null

        stopCapturerSafe(videoCapturer)

        // Detach tracks from senders and dispose PeerConnection BEFORE disposing tracks/sources
        // to avoid libwebrtc native use-after-free crashes.
        try {
            audioSender?.setTrack(null, false)
        } catch (_: Exception) {
        }
        try {
            videoSender?.setTrack(null, false)
        } catch (_: Exception) {
        }
        audioSender = null
        videoSender = null

        try {
            peerConnection?.close()
            peerConnection?.dispose()
        } catch (_: Exception) {
        }
        peerConnection = null

        try {
            videoCapturer?.dispose()
        } catch (_: Exception) {
        }
        videoCapturer = null

        try {
            localVideoTrackObj?.dispose()
        } catch (_: Exception) {
        }
        localVideoTrackObj = null

        try {
            videoSource?.dispose()
        } catch (_: Exception) {
        }
        videoSource = null

        try {
            surfaceTextureHelper?.dispose()
        } catch (_: Exception) {
        }
        surfaceTextureHelper = null

        try {
            localAudioTrack?.dispose()
        } catch (_: Exception) {
        }
        localAudioTrack = null

        try {
            audioSource?.dispose()
        } catch (_: Exception) {
        }
        audioSource = null

        try {
            factory?.dispose()
        } catch (_: Exception) {
        }
        factory = null

        try {
            audioDeviceModule?.release()
        } catch (_: Exception) {
        }
        audioDeviceModule = null
    }

    private suspend fun awaitCreateSdp(
        action: (SdpObserver) -> Unit
    ): SessionDescription {
        val deferred = CompletableDeferred<SessionDescription>()
        action(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp != null) {
                    deferred.complete(sdp)
                } else {
                    deferred.completeExceptionally(IllegalStateException("SDP kosong"))
                }
            }

            override fun onSetSuccess() {}

            override fun onCreateFailure(error: String?) {
                deferred.completeExceptionally(IllegalStateException(error ?: "Gagal membuat SDP"))
            }

            override fun onSetFailure(error: String?) {}
        })
        return deferred.await()
    }

    private suspend fun awaitSetSdp(
        action: (SdpObserver) -> Unit
    ) {
        val deferred = CompletableDeferred<Unit>()
        action(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {}

            override fun onSetSuccess() {
                deferred.complete(Unit)
            }

            override fun onCreateFailure(error: String?) {}

            override fun onSetFailure(error: String?) {
                deferred.completeExceptionally(IllegalStateException(error ?: "Gagal menerapkan SDP"))
            }
        })
        deferred.await()
    }
}

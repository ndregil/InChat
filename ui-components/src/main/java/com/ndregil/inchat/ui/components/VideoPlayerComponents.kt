package com.ndregil.inchat.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ndregil.inchat.ui.util.appStringResource
import com.ndregil.inchat.util.MediaUrlUtils
import com.ndregil.inchat.util.openExternalUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val VIDEO_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) InChat/1.0"

fun isVideoUri(context: Context, uri: Uri): Boolean {
    val mimeType = try {
        context.contentResolver.getType(uri)
    } catch (_: Exception) {
        null
    }
    if (!mimeType.isNullOrBlank() && mimeType.startsWith("video/", ignoreCase = true)) {
        return true
    }

    var displayName: String? = null
    try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && !cursor.isNull(idx)) {
                    displayName = cursor.getString(idx)
                }
            }
        }
    } catch (_: Exception) {
    }

    return MediaUrlUtils.isKnownVideoUrl(displayName ?: uri.toString(), mimeType)
}

fun resolveVideoPlaybackUri(source: String): Uri {
    val trimmed = source.trim()
    return when {
        trimmed.startsWith("/") -> Uri.fromFile(File(trimmed))
        trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true) -> Uri.parse(trimmed)
        else -> Uri.parse(MediaUrlUtils.normalizeUrl(trimmed))
    }
}

fun formatVideoDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

private fun configureMediaPlayerDataSource(
    context: Context,
    mp: MediaPlayer,
    source: Any
) {
    when (source) {
        is Uri -> {
            val scheme = source.scheme?.lowercase(Locale.ROOT)
            val filePath = source.path
            if (scheme == "http" || scheme == "https") {
                mp.setDataSource(context, source, mapOf("User-Agent" to VIDEO_USER_AGENT))
            } else if (scheme == "file" && !filePath.isNullOrBlank()) {
                mp.setDataSource(filePath)
            } else {
                mp.setDataSource(context, source)
            }
        }
        is File -> mp.setDataSource(source.absolutePath)
        is String -> {
            val uri = resolveVideoPlaybackUri(source)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val filePath = uri.path
            if (scheme == "http" || scheme == "https") {
                mp.setDataSource(context, uri, mapOf("User-Agent" to VIDEO_USER_AGENT))
            } else if (scheme == "file" && !filePath.isNullOrBlank()) {
                mp.setDataSource(filePath)
            } else {
                mp.setDataSource(context, uri)
            }
        }
        else -> throw IllegalArgumentException("Unsupported video source: $source")
    }
}

private fun applyVideoAspectFitTransform(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewWidth / viewHeight

    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    } else {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    }

    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    textureView.setTransform(matrix)
}

private fun seekMediaPlayerPrecisely(mp: MediaPlayer, positionMs: Int) {
    val target = positionMs.coerceAtLeast(0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        mp.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST)
    } else {
        mp.seekTo(target)
    }
}

private data class VideoThumbnailResult(
    val bitmap: Bitmap?,
    val durationMs: Long
)

private object VideoThumbnailCache {
    private val cache = object : android.util.LruCache<String, VideoThumbnailResult>(48) {}

    fun get(key: String): VideoThumbnailResult? {
        val entry = cache.get(key) ?: return null
        val bmp = entry.bitmap
        if (bmp != null && bmp.isRecycled) {
            cache.remove(key)
            return null
        }
        return entry
    }

    fun put(key: String, value: VideoThumbnailResult) {
        if (value.bitmap != null && !value.bitmap.isRecycled) {
            cache.put(key, value)
        }
    }
}

@Composable
fun VideoFrameThumbnail(
    source: Any?,
    modifier: Modifier = Modifier,
    showPlayBadge: Boolean = true,
    showDurationBadge: Boolean = false,
    badgeSize: Dp = 22.dp,
    contentScale: ContentScale = ContentScale.Crop,
    maxThumbSizePx: Int = 720
) {
    val context = LocalContext.current
    val cacheKey = remember(source, maxThumbSizePx) {
        if (source == null) null else "${source}|$maxThumbSizePx"
    }
    val thumbResult by produceState(
        initialValue = cacheKey?.let { VideoThumbnailCache.get(it) } ?: VideoThumbnailResult(null, 0L),
        key1 = cacheKey
    ) {
        if (source == null || cacheKey == null) {
            value = VideoThumbnailResult(null, 0L)
            return@produceState
        }
        VideoThumbnailCache.get(cacheKey)?.let { cached ->
            value = cached
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                when (source) {
                    is Uri -> retriever.setDataSource(context, source)
                    is File -> retriever.setDataSource(source.absolutePath)
                    is String -> {
                        val s = source.trim()
                        when {
                            s.startsWith("/") -> retriever.setDataSource(s)
                            s.startsWith("file://", ignoreCase = true) -> {
                                val path = Uri.parse(s).path
                                if (!path.isNullOrBlank()) retriever.setDataSource(path)
                            }
                            s.startsWith("content://", ignoreCase = true) -> {
                                retriever.setDataSource(context, Uri.parse(s))
                            }
                            else -> {
                                retriever.setDataSource(
                                    MediaUrlUtils.normalizeUrl(s),
                                    mapOf("User-Agent" to VIDEO_USER_AGENT)
                                )
                            }
                        }
                    }
                    else -> return@withContext VideoThumbnailResult(null, 0L)
                }

                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.coerceAtLeast(0L)
                    ?: 0L

                val targetDim = maxThumbSizePx.coerceIn(128, 1280)
                val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        0L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        targetDim,
                        targetDim
                    ) ?: retriever.getScaledFrameAtTime(
                        500_000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        targetDim,
                        targetDim
                    ) ?: retriever.frameAtTime
                } else {
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                }

                val safeBitmap = rawBitmap?.let { bmp ->
                    val maxDim = maxOf(bmp.width, bmp.height)
                    if (maxDim > targetDim) {
                        val scale = targetDim.toFloat() / maxDim.toFloat()
                        val w = (bmp.width * scale).toInt().coerceAtLeast(1)
                        val h = (bmp.height * scale).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(bmp, w, h, true).also {
                            if (it !== bmp) bmp.recycle()
                        }
                    } else {
                        bmp
                    }
                }
                VideoThumbnailResult(safeBitmap, durationMs).also { res ->
                    VideoThumbnailCache.put(cacheKey, res)
                }
            } catch (_: Exception) {
                VideoThumbnailResult(null, 0L)
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    Box(
        modifier = modifier.background(Color(0xFF111827)),
        contentAlignment = Alignment.Center
    ) {
        val frame = thumbResult.bitmap
        if (frame != null && !frame.isRecycled) {
            androidx.compose.foundation.Image(
                bitmap = frame.asImageBitmap(),
                contentDescription = appStringResource("story_video_label"),
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = appStringResource("story_video_label"),
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(badgeSize)
            )
        }

        if (showPlayBadge) {
            Box(
                modifier = Modifier
                    .size(badgeSize + 10.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayCircle,
                    contentDescription = appStringResource("cd_play_pause_video"),
                    tint = Color.White,
                    modifier = Modifier.size(badgeSize)
                )
            }
        }

        if (showDurationBadge && thumbResult.durationMs > 0L) {
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                Text(
                    text = formatVideoDuration(thumbResult.durationMs),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/**
 * Reliable TextureView-backed MediaPlayer surface that:
 * - Renders inside Compose layouts/Dialogs without SurfaceView Z-order or clipping bugs
 * - Preserves exact aspect ratio (including portrait/landscape rotation)
 * - Supports seeking, mute/unmute, looping, buffering, and lifecycle pause
 */
@Composable
private fun ManagedTextureVideoSurface(
    source: Any,
    reloadToken: Int,
    shouldPlay: Boolean,
    isMuted: Boolean,
    isLooping: Boolean,
    seekRequestMs: Pair<Int, Int>?,
    onPrepared: (durationMs: Int) -> Unit,
    onProgress: (positionMs: Int, durationMs: Int) -> Unit,
    onFirstFrameRendered: () -> Unit,
    onBufferingChanged: (Boolean) -> Unit,
    onCompletion: () -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestShouldPlay by rememberUpdatedState(shouldPlay)
    val latestMuted by rememberUpdatedState(isMuted)
    val latestLooping by rememberUpdatedState(isLooping)
    val latestOnPrepared by rememberUpdatedState(onPrepared)
    val latestOnProgress by rememberUpdatedState(onProgress)
    val latestOnFirstFrame by rememberUpdatedState(onFirstFrameRendered)
    val latestOnBuffering by rememberUpdatedState(onBufferingChanged)
    val latestOnCompletion by rememberUpdatedState(onCompletion)
    val latestOnError by rememberUpdatedState(onError)

    var mediaPlayerRef by remember(source, reloadToken) { mutableStateOf<MediaPlayer?>(null) }
    var textureViewRef by remember(source, reloadToken) { mutableStateOf<TextureView?>(null) }
    var surfaceRef by remember(source, reloadToken) { mutableStateOf<Surface?>(null) }
    var isPrepared by remember(source, reloadToken) { mutableStateOf(false) }
    var videoWidth by remember(source, reloadToken) { mutableIntStateOf(0) }
    var videoHeight by remember(source, reloadToken) { mutableIntStateOf(0) }

    val disposedFlag = remember(source, reloadToken) { booleanArrayOf(false) }

    DisposableEffect(source, reloadToken) {
        disposedFlag[0] = false
        onDispose {
            disposedFlag[0] = true
            val mp = mediaPlayerRef
            mediaPlayerRef = null
            if (mp != null) {
                runCatching {
                    if (mp.isPlaying) mp.stop()
                }
                runCatching { mp.setSurface(null) }
                runCatching { mp.release() }
            }
            runCatching { surfaceRef?.release() }
            surfaceRef = null
            textureViewRef = null
        }
    }

    LaunchedEffect(mediaPlayerRef, isPrepared, shouldPlay) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared || disposedFlag[0]) return@LaunchedEffect
        if (shouldPlay) {
            runCatching {
                if (!mp.isPlaying) {
                    mp.start()
                }
            }
            while (latestShouldPlay && !disposedFlag[0]) {
                val dur = runCatching { mp.duration }.getOrDefault(0).coerceAtLeast(0)
                val pos = runCatching { mp.currentPosition }.getOrDefault(0).coerceAtLeast(0)
                if (pos > 0) {
                    latestOnFirstFrame()
                }
                latestOnProgress(pos, dur)
                delay(80L)
            }
        } else {
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                }
            }
            val dur = runCatching { mp.duration }.getOrDefault(0).coerceAtLeast(0)
            val pos = runCatching { mp.currentPosition }.getOrDefault(0).coerceAtLeast(0)
            latestOnProgress(pos, dur)
        }
    }

    LaunchedEffect(mediaPlayerRef, isPrepared, isMuted) {
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared || disposedFlag[0]) return@LaunchedEffect
        val vol = if (isMuted) 0f else 1f
        runCatching { mp.setVolume(vol, vol) }
    }

    LaunchedEffect(mediaPlayerRef, isPrepared, seekRequestMs) {
        val req = seekRequestMs ?: return@LaunchedEffect
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        if (!isPrepared || disposedFlag[0]) return@LaunchedEffect
        runCatching {
            seekMediaPlayerPrecisely(mp, req.second)
            val dur = runCatching { mp.duration }.getOrDefault(0).coerceAtLeast(0)
            latestOnProgress(req.second.coerceIn(0, dur.coerceAtLeast(req.second)), dur)
        }
    }

    key(source, reloadToken) {
        AndroidView(
            factory = { ctx ->
                val tv = TextureView(ctx).apply {
                    isOpaque = false
                }
                tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        if (disposedFlag[0]) return
                        val surface = Surface(surfaceTexture)
                        surfaceRef = surface
                        val mp = MediaPlayer()
                        mediaPlayerRef = mp
                        try {
                            mp.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                    .build()
                            )
                            mp.setSurface(surface)
                            mp.isLooping = latestLooping
                            configureMediaPlayerDataSource(ctx, mp, source)

                            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                if (disposedFlag[0]) return@setOnVideoSizeChangedListener
                                videoWidth = vw
                                videoHeight = vh
                                applyVideoAspectFitTransform(tv, vw, vh)
                            }

                            mp.setOnSeekCompleteListener { player ->
                                if (disposedFlag[0]) return@setOnSeekCompleteListener
                                val dur = runCatching { player.duration }.getOrDefault(0).coerceAtLeast(0)
                                val pos = runCatching { player.currentPosition }.getOrDefault(0).coerceAtLeast(0)
                                latestOnProgress(pos, dur)
                            }

                            mp.setOnInfoListener { _, what, _ ->
                                if (disposedFlag[0]) return@setOnInfoListener false
                                when (what) {
                                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                        latestOnFirstFrame()
                                        latestOnBuffering(false)
                                    }
                                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                        latestOnBuffering(true)
                                    }
                                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                                        latestOnBuffering(false)
                                    }
                                }
                                false
                            }

                            mp.setOnPreparedListener { preparedMp ->
                                if (disposedFlag[0]) {
                                    runCatching { preparedMp.setSurface(null) }
                                    runCatching { preparedMp.release() }
                                    return@setOnPreparedListener
                                }
                                isPrepared = true
                                latestOnBuffering(false)
                                val vol = if (latestMuted) 0f else 1f
                                runCatching { preparedMp.setVolume(vol, vol) }
                                preparedMp.isLooping = latestLooping

                                val vw = runCatching { preparedMp.videoWidth }.getOrDefault(0)
                                val vh = runCatching { preparedMp.videoHeight }.getOrDefault(0)
                                if (vw > 0 && vh > 0) {
                                    videoWidth = vw
                                    videoHeight = vh
                                    applyVideoAspectFitTransform(tv, vw, vh)
                                }

                                val dur = runCatching { preparedMp.duration }.getOrDefault(0).coerceAtLeast(0)
                                latestOnPrepared(dur)

                                if (latestShouldPlay) {
                                    runCatching { preparedMp.start() }
                                }
                            }

                            mp.setOnCompletionListener {
                                if (disposedFlag[0]) return@setOnCompletionListener
                                latestOnCompletion()
                            }

                            mp.setOnErrorListener { _, _, _ ->
                                if (disposedFlag[0]) return@setOnErrorListener true
                                latestOnBuffering(false)
                                latestOnError()
                                true
                            }

                            latestOnBuffering(true)
                            mp.prepareAsync()
                        } catch (_: Exception) {
                            runCatching { mp.setSurface(null) }
                            runCatching { mp.release() }
                            mediaPlayerRef = null
                            latestOnBuffering(false)
                            latestOnError()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        if (videoWidth > 0 && videoHeight > 0) {
                            applyVideoAspectFitTransform(tv, videoWidth, videoHeight)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                        disposedFlag[0] = true
                        val mp = mediaPlayerRef
                        mediaPlayerRef = null
                        if (mp != null) {
                            runCatching {
                                if (mp.isPlaying) mp.stop()
                            }
                            runCatching { mp.setSurface(null) }
                            runCatching { mp.release() }
                        }
                        runCatching { surfaceRef?.release() }
                        surfaceRef = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                }
                textureViewRef = tv
                tv
            },
            update = { tv ->
                textureViewRef = tv
                if (videoWidth > 0 && videoHeight > 0) {
                    applyVideoAspectFitTransform(tv, videoWidth, videoHeight)
                }
            },
            modifier = modifier
        )
    }
}

@Composable
fun PreviewVideoPlayer(
    uri: Uri,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var reloadToken by remember(uri) { mutableIntStateOf(0) }
    var isPlaying by remember(uri) { mutableStateOf(autoPlay) }
    var isMuted by remember(uri) { mutableStateOf(false) }
    var isPrepared by remember(uri) { mutableStateOf(false) }
    var isBuffering by remember(uri) { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember(uri) { mutableStateOf(false) }
    var hasError by remember(uri) { mutableStateOf(false) }
    var durationMs by remember(uri) { mutableIntStateOf(0) }
    var currentPosMs by remember(uri) { mutableIntStateOf(0) }
    var isScrubbing by remember(uri) { mutableStateOf(false) }
    var scrubFraction by remember(uri) { mutableFloatStateOf(0f) }
    var seekRequest by remember(uri) { mutableStateOf<Pair<Int, Int>?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!hasError && isPrepared) {
                    isPlaying = !isPlaying
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (!hasError) {
            ManagedTextureVideoSurface(
                source = uri,
                reloadToken = reloadToken,
                shouldPlay = isPlaying,
                isMuted = isMuted,
                isLooping = true,
                seekRequestMs = seekRequest,
                onPrepared = { dur ->
                    durationMs = dur
                    isPrepared = true
                },
                onProgress = { pos, dur ->
                    if (dur > 0) durationMs = dur
                    if (!isScrubbing) {
                        currentPosMs = pos
                    }
                },
                onFirstFrameRendered = {
                    hasRenderedFirstFrame = true
                },
                onBufferingChanged = { buffering ->
                    isBuffering = buffering
                },
                onCompletion = {
                    // Looping handles replay; keep currentPos accurate
                },
                onError = {
                    hasError = true
                    isPlaying = false
                    isBuffering = false
                },
                modifier = Modifier.fillMaxSize()
            )

            // Show crisp poster frame underneath/above until the first video frame renders
            if (!hasRenderedFirstFrame) {
                VideoFrameThumbnail(
                    source = uri,
                    modifier = Modifier.fillMaxSize(),
                    showPlayBadge = false,
                    contentScale = ContentScale.Fit
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = appStringResource("story_video_error"),
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(
                    onClick = {
                        hasError = false
                        isPrepared = false
                        isBuffering = true
                        hasRenderedFirstFrame = false
                        reloadToken++
                        isPlaying = autoPlay
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = appStringResource("action_retry"),
                        color = Color.White
                    )
                }
            }
        }

        if ((isBuffering && isPlaying && !hasRenderedFirstFrame) && !hasError) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp)
            )
        }

        if (!isPlaying && !hasError) {
            IconButton(
                onClick = { isPlaying = true },
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .testTag("btn_preview_play_pause")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = appStringResource("cd_play_pause_video"),
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        if (!hasError) {
            val safeDuration = durationMs.coerceAtLeast(1)
            val displayedPosMs = if (isScrubbing) {
                (scrubFraction * safeDuration).toInt()
            } else {
                currentPosMs.coerceIn(0, safeDuration)
            }
            val sliderProgress = if (isScrubbing) {
                scrubFraction
            } else if (durationMs > 0) {
                (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = appStringResource("cd_play_pause_video"),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = formatVideoDuration(displayedPosMs.toLong()),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )

                Slider(
                    value = sliderProgress,
                    onValueChange = { fraction ->
                        isScrubbing = true
                        scrubFraction = fraction.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        val targetMs = (scrubFraction * safeDuration).toInt()
                        currentPosMs = targetMs
                        isScrubbing = false
                        if (isPrepared) {
                            seekRequest = ((seekRequest?.first ?: 0) + 1) to targetMs
                        }
                    },
                    enabled = durationMs > 0,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .testTag("slider_preview_seek")
                )

                Text(
                    text = formatVideoDuration(durationMs.toLong()),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )

                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("btn_toggle_preview_mute")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = appStringResource("cd_mute_unmute_video"),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StoryVideoPlayer(
    mediaSource: String,
    isPaused: Boolean,
    onProgressUpdate: (Float) -> Unit,
    onVideoCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val playbackUri = remember(mediaSource) { resolveVideoPlaybackUri(mediaSource) }

    var reloadToken by remember(mediaSource) { mutableIntStateOf(0) }
    var isPrepared by remember(mediaSource) { mutableStateOf(false) }
    var isBuffering by remember(mediaSource) { mutableStateOf(true) }
    var hasError by remember(mediaSource) { mutableStateOf(false) }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (!hasError) {
            ManagedTextureVideoSurface(
                source = playbackUri,
                reloadToken = reloadToken,
                shouldPlay = !isPaused,
                isMuted = false,
                isLooping = false,
                seekRequestMs = null,
                onPrepared = {
                    isPrepared = true
                    isBuffering = false
                },
                onProgress = { pos, dur ->
                    if (dur > 0) {
                        onProgressUpdate((pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
                    }
                },
                onFirstFrameRendered = {
                    isBuffering = false
                },
                onBufferingChanged = { buffering ->
                    isBuffering = buffering
                },
                onCompletion = {
                    onProgressUpdate(1f)
                    onVideoCompleted()
                },
                onError = {
                    hasError = true
                    isBuffering = false
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if ((!isPrepared || isBuffering) && !hasError) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 3.dp,
                modifier = Modifier.size(36.dp)
            )
        }

        if (hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = appStringResource("story_video_error"),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            hasError = false
                            isPrepared = false
                            isBuffering = true
                            reloadToken++
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(appStringResource("action_retry"), color = Color.White)
                    }
                    if (mediaSource.startsWith("http", ignoreCase = true)) {
                        Button(
                            onClick = {
                                MediaUrlUtils.openExternalUrl(context, uriHandler, mediaSource, strings.cannotOpenUrlToast)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(appStringResource("story_video_tap_open"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatVideoPlayerDialog(
    videoSource: String,
    title: String,
    onDismiss: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val playbackUri = remember(videoSource) { resolveVideoPlaybackUri(videoSource) }

    var reloadToken by remember(videoSource) { mutableIntStateOf(0) }
    var hasError by remember(videoSource) { mutableStateOf(false) }
    var isPrepared by remember(videoSource) { mutableStateOf(false) }
    var isBuffering by remember(videoSource) { mutableStateOf(true) }
    var isPlaying by remember(videoSource) { mutableStateOf(true) }
    var isMuted by remember(videoSource) { mutableStateOf(false) }
    var showControls by remember(videoSource) { mutableStateOf(true) }
    var durationMs by remember(videoSource) { mutableIntStateOf(0) }
    var currentPosMs by remember(videoSource) { mutableIntStateOf(0) }
    var isScrubbing by remember(videoSource) { mutableStateOf(false) }
    var scrubFraction by remember(videoSource) { mutableFloatStateOf(0f) }
    var seekRequest by remember(videoSource) { mutableStateOf<Pair<Int, Int>?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                isPlaying = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        showControls = !showControls
                    }
            ) {
                if (!hasError) {
                    ManagedTextureVideoSurface(
                        source = playbackUri,
                        reloadToken = reloadToken,
                        shouldPlay = isPlaying,
                        isMuted = isMuted,
                        isLooping = false,
                        seekRequestMs = seekRequest,
                        onPrepared = { dur ->
                            durationMs = dur
                            isPrepared = true
                            isBuffering = false
                        },
                        onProgress = { pos, dur ->
                            if (dur > 0) durationMs = dur
                            if (!isScrubbing) {
                                currentPosMs = pos
                            }
                        },
                        onFirstFrameRendered = {
                            isBuffering = false
                        },
                        onBufferingChanged = { buffering ->
                            isBuffering = buffering
                        },
                        onCompletion = {
                            isPlaying = false
                            showControls = true
                            if (durationMs > 0) {
                                currentPosMs = durationMs
                            }
                        },
                        onError = {
                            hasError = true
                            isPlaying = false
                            isBuffering = false
                            showControls = true
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if ((!isPrepared || isBuffering) && !hasError) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                if (hasError) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = appStringResource("story_video_error"),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    hasError = false
                                    isPrepared = false
                                    isBuffering = true
                                    isPlaying = true
                                    reloadToken++
                                }
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(appStringResource("action_retry"), color = Color.White)
                            }
                            Button(onClick = onOpenExternal) {
                                Icon(
                                    Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(appStringResource("story_video_tap_open"))
                            }
                        }
                    }
                }

                // Top Header Bar (clean Row without overlapping title & buttons)
                if (showControls || !isPlaying || hasError) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                        )

                        IconButton(
                            onClick = onOpenExternal,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("btn_video_open_external")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = appStringResource("story_video_tap_open"),
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("btn_close_video_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = appStringResource("action_cancel"),
                                tint = Color.White
                            )
                        }
                    }
                }

                // Center Play/Pause overlay when controls are visible and prepared
                if (!hasError && isPrepared && (showControls || !isPlaying)) {
                    IconButton(
                        onClick = {
                            if (!isPlaying && durationMs > 0 && currentPosMs >= durationMs - 200) {
                                seekRequest = ((seekRequest?.first ?: 0) + 1) to 0
                                currentPosMs = 0
                            }
                            isPlaying = !isPlaying
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .testTag("btn_chat_video_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = appStringResource("cd_play_pause_video"),
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                // Bottom Scrub & Audio Bar
                if (!hasError && (showControls || !isPlaying)) {
                    val safeDuration = durationMs.coerceAtLeast(1)
                    val displayedPosMs = if (isScrubbing) {
                        (scrubFraction * safeDuration).toInt()
                    } else {
                        currentPosMs.coerceIn(0, safeDuration)
                    }
                    val sliderProgress = if (isScrubbing) {
                        scrubFraction
                    } else if (durationMs > 0) {
                        (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatVideoDuration(displayedPosMs.toLong()),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Slider(
                            value = sliderProgress,
                            onValueChange = { fraction ->
                                isScrubbing = true
                                scrubFraction = fraction.coerceIn(0f, 1f)
                            },
                            onValueChangeFinished = {
                                val targetMs = (scrubFraction * safeDuration).toInt()
                                currentPosMs = targetMs
                                isScrubbing = false
                                if (isPrepared) {
                                    seekRequest = ((seekRequest?.first ?: 0) + 1) to targetMs
                                }
                            },
                            enabled = durationMs > 0,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                                .testTag("slider_chat_video_seek")
                        )

                        Text(
                            text = formatVideoDuration(durationMs.toLong()),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )

                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("btn_chat_video_mute")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = appStringResource("cd_mute_unmute_video"),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

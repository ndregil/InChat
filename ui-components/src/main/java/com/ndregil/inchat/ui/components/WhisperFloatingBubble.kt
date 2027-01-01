package com.ndregil.inchat.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.TranslationPreferencesManager
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.TranslationPreferences
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.network.TranslationLanguages
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.clayBubble
import com.ndregil.inchat.ui.theme.clayOrb
import com.ndregil.inchat.ui.theme.claySurface
import com.ndregil.inchat.ui.util.appStringResource
import com.ndregil.inchat.util.VoiceRecorderManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Represents a single private whisper source inside the unified floating Air Bubble.
 */
data class WhisperBubbleSource(
    val sessionKey: String,
    val occupant: RoomOccupant,
    val roomJid: String,
    val roomName: String = "",
    val accountJid: String = "",
    val unreadCount: Int = 0,
    val lastMessageTime: Long = 0L
) {
    val roomShort: String
        get() = roomName.takeIf { it.isNotBlank() } ?: roomJid.substringBefore("@")
    val accountShort: String
        get() = accountJid.substringBefore("@")
    val effectiveAvatarKey: String
        get() = occupant.avatarKey.ifBlank {
            occupant.jid.ifBlank {
                if (roomJid.isNotBlank()) "$roomJid/${occupant.nickname}" else ""
            }
        }
}

private val SOURCE_ORIGIN_ACCENTS = listOf(
    Color(0xFF38BDF8), // Cyan
    Color(0xFFA855F7), // Purple
    Color(0xFFEC4899), // Pink
    Color(0xFF10B981), // Emerald
    Color(0xFFF59E0B)  // Amber
)

private fun sourceOriginAccent(accountJid: String, roomJid: String): Color {
    val key = "${accountJid.trim().lowercase()}|${roomJid.trim().lowercase()}"
    val idx = (key.hashCode() and 0x7FFFFFFF) % SOURCE_ORIGIN_ACCENTS.size
    return SOURCE_ORIGIN_ACCENTS[idx]
}

/**
 * Single floating translucent air-bubble ("Gelembung Udara") overlay for all Room private whispers.
 * Consolidates private messages from any room and any account into ONE draggable air bubble orb
 * while keeping every conversation source strictly separated inside the expanded panel.
 */
@Composable
fun WhisperFloatingBubbleOverlay(
    sources: List<WhisperBubbleSource>,
    activeSessionKey: String?,
    messagesByRoom: Map<String, List<XmppMessage>>,
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onMinimize: () -> Unit,
    onSelectSource: (sessionKey: String) -> Unit,
    onCloseSource: (sessionKey: String) -> Unit,
    onCloseAll: () -> Unit,
    onSendWhisper: (source: WhisperBubbleSource, text: String) -> Unit,
    onTranslateClick: ((XmppMessage) -> Unit)? = null,
    translatingMessageIds: Set<String> = emptySet(),
    onAttachClick: (() -> Unit)? = null,
    onAttachFile: ((WhisperBubbleSource, android.net.Uri, String, Long, String, String) -> Unit)? = null,
    onAttachPhoto: ((WhisperBubbleSource, android.net.Uri, String, Long) -> Unit)? = null,
    onShareLocation: ((WhisperBubbleSource, Double, Double, String, String) -> Unit)? = null,
    onSendVoice: ((WhisperBubbleSource, java.io.File, Int) -> Unit)? = null,
    defaultOffsetYDp: Float = 84f,
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    modifier: Modifier = Modifier
) {
    if (sources.isEmpty()) return

    val activeSource = remember(sources, activeSessionKey) {
        sources.firstOrNull { it.sessionKey == activeSessionKey } ?: sources.last()
    }
    val orderedSources = remember(sources) {
        sources.sortedWith(
            compareBy<WhisperBubbleSource>(
                { it.accountJid.trim().lowercase() },
                { it.roomJid.trim().lowercase() },
                { it.occupant.nickname.trim().lowercase() }
            )
        )
    }
    val totalUnreadCount = remember(sources) { sources.sumOf { it.unreadCount } }
    val collapsedBadgeSource = remember(sources, activeSource) {
        sources.filter { it.unreadCount > 0 }.maxByOrNull { it.lastMessageTime } ?: activeSource
    }

    val activeRoomMessages = remember(messagesByRoom, activeSource.accountJid, activeSource.roomJid) {
        val normAcct = activeSource.accountJid.trim().substringBefore("/").lowercase()
        val normRoom = activeSource.roomJid.trim().lowercase()
        val compositeKey = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else normRoom
        messagesByRoom[compositeKey]
            ?: messagesByRoom[normRoom]
            ?: emptyList()
    }

    val activePartnerMessages = remember(activeRoomMessages, activeSource.occupant.nickname) {
        val targetNick = activeSource.occupant.nickname
        activeRoomMessages.filter { msg ->
            msg.messageType == MessageType.WHISPER && (
                (!msg.isMine && msg.senderNickname.equals(targetNick, ignoreCase = true)) ||
                    (msg.isMine && msg.recipientNickname.equals(targetNick, ignoreCase = true))
                )
        }
    }

    BackHandler(enabled = isExpanded) {
        onMinimize()
    }

    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val bubbleSizeDp = 64.dp
        val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
        val edgeMarginPx = with(density) { 12.dp.toPx() }

        val maxX = (containerWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val maxY = (containerHeightPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val defaultX = maxX
        val defaultY = with(density) { defaultOffsetYDp.dp.toPx() }.coerceIn(edgeMarginPx, maxY)

        var dragOffsetX by rememberSaveable { mutableFloatStateOf(-1f) }
        var dragOffsetY by rememberSaveable { mutableFloatStateOf(-1f) }

        val currentX = if (dragOffsetX < 0f) defaultX else dragOffsetX.coerceIn(edgeMarginPx, maxX)
        val currentY = if (dragOffsetY < 0f) defaultY else dragOffsetY.coerceIn(edgeMarginPx, maxY)
        val latestDefaultX by rememberUpdatedState(defaultX)
        val latestDefaultY by rememberUpdatedState(defaultY)

        // Spacious Full-Size Whisper Overlay with slim compact controls
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(200)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            WhisperExpandedCard(
                activeSource = activeSource,
                sources = orderedSources,
                messages = activePartnerMessages,
                isDark = isDark,
                onSelectSource = onSelectSource,
                onMinimize = onMinimize,
                onCloseSource = onCloseSource,
                onCloseAll = onCloseAll,
                onSendWhisper = onSendWhisper,
                onTranslateClick = onTranslateClick,
                translatingMessageIds = translatingMessageIds,
                onAttachClick = onAttachClick,
                onAttachFile = onAttachFile,
                onAttachPhoto = onAttachPhoto,
                onShareLocation = onShareLocation,
                onSendVoice = onSendVoice,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Single Collapsed Draggable Air Bubble ("Gelembung Udara")
        AnimatedVisibility(
            visible = !isExpanded,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.7f),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.7f),
            modifier = Modifier
                .offset { IntOffset(currentX.roundToInt(), currentY.roundToInt()) }
                .pointerInput(containerWidthPx, containerHeightPx) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val boundMaxX = (containerWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                        val boundMaxY = (containerHeightPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                        val baseX = if (dragOffsetX < 0f) latestDefaultX else dragOffsetX
                        val baseY = if (dragOffsetY < 0f) latestDefaultY else dragOffsetY
                        dragOffsetX = (baseX + dragAmount.x).coerceIn(edgeMarginPx, boundMaxX)
                        dragOffsetY = (baseY + dragAmount.y).coerceIn(edgeMarginPx, boundMaxY)
                    }
                }
        ) {
            AirBubbleChatHead(
                activeSource = collapsedBadgeSource,
                totalSources = sources.size,
                totalUnreadCount = totalUnreadCount,
                onClick = onExpand,
                onCloseAll = onCloseAll
            )
        }
    }
}

@Composable
private fun AirBubbleChatHead(
    activeSource: WhisperBubbleSource,
    totalSources: Int,
    totalUnreadCount: Int,
    onClick: () -> Unit,
    onCloseAll: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val infiniteTransition = rememberInfiniteTransition(label = "air_bubble_float")
    val floatOffsetDp by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )

    Box(
        modifier = Modifier
            .offset(y = floatOffsetDp.dp)
            .size(72.dp),
        contentAlignment = Alignment.Center
    ) {
        val avatarBitmap = rememberAvatarBitmapByKey(activeSource.effectiveAvatarKey)

        // Single iridescent spherical air bubble body
        Box(
            modifier = Modifier
                .size(62.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF38BDF8),
                    spotColor = Color(0xFFA855F7)
                )
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag("whisper_floating_bubble"),
            contentAlignment = Alignment.Center
        ) {
            if (avatarBitmap != null) {
                Image(
                    bitmap = avatarBitmap,
                    contentDescription = activeSource.occupant.nickname,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                if (avatarBitmap != null) {
                    // Subtle iridescent glass sheen over avatar so the bubble remains glossy & legible
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFECFEFF).copy(alpha = 0.14f),
                                Color(0xFF38BDF8).copy(alpha = 0.08f),
                                Color(0xFF6D28D9).copy(alpha = 0.24f)
                            ),
                            center = Offset(size.width * 0.32f, size.height * 0.28f),
                            radius = radius * 1.35f
                        ),
                        radius = radius,
                        center = center
                    )
                } else {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFECFEFF).copy(alpha = 0.42f),
                                Color(0xFF38BDF8).copy(alpha = 0.48f),
                                Color(0xFF8B5CF6).copy(alpha = 0.72f),
                                Color(0xFF6D28D9).copy(alpha = 0.88f)
                            ),
                            center = Offset(size.width * 0.32f, size.height * 0.28f),
                            radius = radius * 1.35f
                        ),
                        radius = radius,
                        center = center
                    )
                }

                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color(0xFF67E8F9).copy(alpha = if (totalUnreadCount > 0) glowAlpha else 0.75f),
                            Color(0xFFC084FC).copy(alpha = 0.85f)
                        )
                    ),
                    radius = radius - 1.5.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.2.dp.toPx())
                )

                drawCircle(
                    color = Color.White.copy(alpha = if (avatarBitmap != null) 0.42f else 0.72f),
                    radius = radius * 0.19f,
                    center = Offset(size.width * 0.30f, size.height * 0.26f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = if (avatarBitmap != null) 0.24f else 0.45f),
                    radius = radius * 0.08f,
                    center = Offset(size.width * 0.22f, size.height * 0.42f)
                )
            }

            if (avatarBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF0F172A).copy(alpha = 0.70f),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.38f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = strings.whisper,
                            tint = Color.White,
                            modifier = Modifier.size(8.dp)
                        )
                        if (totalSources > 1) {
                            Text(
                                text = "$totalSources",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = activeSource.occupant.nickname.take(2).uppercase(Locale.getDefault()),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = strings.whisper,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(9.dp)
                        )
                        Text(
                            text = if (totalSources > 1) {
                                "$totalSources"
                            } else {
                                strings.whisper
                            },
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Dismiss "x" mini pill at top-left (48.dp touch target around 22.dp visual badge)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-10).dp, y = (-10).dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onCloseAll)
                .testTag("whisper_bubble_dismiss_mini"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1E293B).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.closeWhisperBubbleDesc,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        // Total unread count badge at top-right
        if (totalUnreadCount > 0) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFEC4899),
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (totalUnreadCount > 9) "9+" else totalUnreadCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun WhisperExpandedCard(
    activeSource: WhisperBubbleSource,
    sources: List<WhisperBubbleSource>,
    messages: List<XmppMessage>,
    isDark: Boolean,
    onSelectSource: (sessionKey: String) -> Unit,
    onMinimize: () -> Unit,
    onCloseSource: (sessionKey: String) -> Unit,
    onCloseAll: () -> Unit,
    onSendWhisper: (source: WhisperBubbleSource, text: String) -> Unit,
    onTranslateClick: ((XmppMessage) -> Unit)? = null,
    translatingMessageIds: Set<String> = emptySet(),
    onAttachClick: (() -> Unit)? = null,
    onAttachFile: ((WhisperBubbleSource, android.net.Uri, String, Long, String, String) -> Unit)? = null,
    onAttachPhoto: ((WhisperBubbleSource, android.net.Uri, String, Long) -> Unit)? = null,
    onShareLocation: ((WhisperBubbleSource, Double, Double, String, String) -> Unit)? = null,
    onSendVoice: ((WhisperBubbleSource, java.io.File, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var draftsBySession by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val draft = draftsBySession[activeSource.sessionKey].orEmpty()
    val setDraft: (String) -> Unit = { newValue ->
        val key = activeSource.sessionKey
        draftsBySession = if (newValue.isEmpty()) {
            draftsBySession - key
        } else {
            draftsBySession + (key to newValue)
        }
    }

    LaunchedEffect(sources) {
        val validKeys = sources.map { it.sessionKey }.toSet()
        val stale = draftsBySession.keys.filterNot { it in validKeys }
        if (stale.isNotEmpty()) {
            draftsBySession = draftsBySession.filterKeys { it in validKeys }
        }
    }

    var showEmojiKeyboard by remember(activeSource.sessionKey) { mutableStateOf(false) }
    val whisperFocusRequester = remember { FocusRequester() }
    val whisperFocusManager = LocalFocusManager.current
    val whisperKeyboardController = LocalSoftwareKeyboardController.current
    var allowWhisperFocus by remember(activeSource.sessionKey) { mutableStateOf(true) }
    var pendingWhisperKeyboard by remember(activeSource.sessionKey) { mutableStateOf(false) }

    LaunchedEffect(pendingWhisperKeyboard) {
        if (pendingWhisperKeyboard) {
            allowWhisperFocus = true
            androidx.compose.runtime.withFrameNanos { }
            runCatching { whisperFocusRequester.requestFocus() }
            runCatching { whisperKeyboardController?.show() }
            pendingWhisperKeyboard = false
        }
    }
    var showAttachMenu by remember(activeSource.sessionKey) { mutableStateOf(false) }
    var showTranslationMenu by remember(activeSource.sessionKey) { mutableStateOf(false) }
    var showLocationDialog by remember(activeSource.sessionKey) { mutableStateOf(false) }
    var pendingAttachment by remember(activeSource.sessionKey) { mutableStateOf<PendingAttachment?>(null) }
    var pendingTempAttachmentPath by remember(activeSource.sessionKey) { mutableStateOf<String?>(null) }
    var actionTargetSource by remember { mutableStateOf<WhisperBubbleSource?>(null) }
    val latestActiveSource by rememberUpdatedState(activeSource)

    // Voice recording states (kept unkeyed so source switches can cleanly cancel active recording)
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var currentAmpRatio by remember { mutableFloatStateOf(0f) }
    val latestIsRecording by rememberUpdatedState(isRecording)

    // Cancel any active voice recording if the user switches whisper source
    LaunchedEffect(activeSource.sessionKey) {
        if (latestIsRecording) {
            VoiceRecorderManager.cancelRecording()
            isRecording = false
            recordingSeconds = 0
            currentAmpRatio = 0f
        }
    }

    // Translation preferences sync
    val translationPrefsManager = remember { TranslationPreferencesManager(context) }
    val translationPreferences by translationPrefsManager.translationPreferences.collectAsState(
        initial = TranslationPreferences()
    )

    // Voice recording loop
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(100)
                recordingSeconds = VoiceRecorderManager.getElapsedSeconds()
                currentAmpRatio = VoiceRecorderManager.getAmplitudeRatio()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (latestIsRecording) {
                VoiceRecorderManager.cancelRecording()
            }
        }
    }

    // Camera photo & video capture handling
    var pendingCameraUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVideoUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var pendingVideoFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraMode by rememberSaveable { mutableStateOf("PHOTO") }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val targetSrc = actionTargetSource ?: latestActiveSource
        if (success) {
            val uri = pendingCameraUri
            if (uri != null) {
                val file = pendingCameraFilePath?.let { File(it) }
                val fileName = file?.name ?: "camera_photo_${System.currentTimeMillis()}.jpg"
                val fileSize = file?.length() ?: 0L
                if (onAttachPhoto != null) {
                    onAttachPhoto(targetSrc, uri, fileName, fileSize)
                } else {
                    pendingTempAttachmentPath = file?.absolutePath
                    pendingAttachment = resolvePendingAttachment(
                        context = context,
                        uri = uri,
                        fallbackName = fileName,
                        fallbackSize = fileSize,
                        fallbackMime = "image/jpeg"
                    )
                }
                Toast.makeText(context, strings.photoCapturedToast, Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingCameraFilePath?.let { path ->
                try { File(path).delete() } catch (_: Exception) {}
            }
        }
        pendingCameraUri = null
        pendingCameraFilePath = null
        actionTargetSource = null
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingVideoUri
        val file = pendingVideoFilePath?.let { File(it) }
        if (success && uri != null && file != null && file.exists() && file.length() > 0L) {
            pendingTempAttachmentPath = file.absolutePath
            pendingAttachment = resolvePendingAttachment(
                context = context,
                uri = uri,
                fallbackName = file.name,
                fallbackSize = file.length(),
                fallbackMime = "video/mp4"
            )
            Toast.makeText(context, AppRes.str(context, "video_recorded_toast"), Toast.LENGTH_SHORT).show()
        } else {
            pendingVideoFilePath?.let { path ->
                try { File(path).delete() } catch (_: Exception) {}
            }
        }
        pendingVideoUri = null
        pendingVideoFilePath = null
        actionTargetSource = null
    }

    val videoGalleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            pendingAttachment = resolvePendingAttachment(context = context, uri = it)
        }
    }

    val launchPhotoCapture: () -> Unit = {
        try {
            actionTargetSource = latestActiveSource
            val photoFile = File(context.cacheDir, "whisper_photo_${System.currentTimeMillis()}.jpg")
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraUri = uri
            pendingCameraFilePath = photoFile.absolutePath
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            pendingCameraUri = null
            pendingCameraFilePath = null
            actionTargetSource = null
            Toast.makeText(context, "${strings.photoSaveFailedPrefix} ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val launchVideoCapture: () -> Unit = {
        try {
            actionTargetSource = latestActiveSource
            val videoFile = File(context.cacheDir, "whisper_video_${System.currentTimeMillis()}.mp4")
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )
            pendingVideoUri = uri
            pendingVideoFilePath = videoFile.absolutePath
            captureVideoLauncher.launch(uri)
        } catch (e: Exception) {
            pendingVideoUri = null
            pendingVideoFilePath = null
            actionTargetSource = null
            Toast.makeText(context, "${AppRes.str(context, "video_save_failed_prefix")} ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            if (pendingCameraMode == "VIDEO") {
                launchVideoCapture()
            } else {
                launchPhotoCapture()
            }
        } else {
            Toast.makeText(context, strings.cameraPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }

    // Audio recording permission launcher
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val result = VoiceRecorderManager.startRecording(context)
            if (result.isSuccess) {
                isRecording = true
                showEmojiKeyboard = false
            } else {
                Toast.makeText(context, "${strings.audioRecordFailedPrefix} ${result.exceptionOrNull()?.message}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, strings.micPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }

    // Document / file picker launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            pendingAttachment = resolvePendingAttachment(context = context, uri = it)
        }
    }

    val sendWhisperContact: (ContactAttachmentData?) -> Unit = { contact ->
        val targetSrc = actionTargetSource ?: latestActiveSource
        actionTargetSource = null
        if (contact != null) {
            onSendWhisper(targetSrc, ContactAttachmentHelper.formatContactMessage(contact))
        } else {
            Toast.makeText(
                context,
                AppRes.str(context, "contact_read_failed_toast"),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { contactUri ->
        contactUri?.let { uri ->
            sendWhisperContact(ContactAttachmentHelper.extractContactFromUri(context, uri))
        }
    }

    val fallbackPhonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { phoneUri ->
                sendWhisperContact(ContactAttachmentHelper.extractContactFromPhoneUri(context, phoneUri))
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            actionTargetSource = latestActiveSource
            pickContactLauncher.launch(null)
        } else {
            try {
                actionTargetSource = latestActiveSource
                fallbackPhonePickerLauncher.launch(
                    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                )
            } catch (_: Exception) {
                pickContactLauncher.launch(null)
            }
        }
    }

    val uniqueMessages = remember(messages) { messages.distinctBy { it.id } }
    val listState = rememberLazyListState()
    val lastWhisperId = uniqueMessages.lastOrNull()?.id

    LaunchedEffect(activeSource.sessionKey, lastWhisperId, uniqueMessages.size) {
        if (uniqueMessages.isNotEmpty()) {
            val target = uniqueMessages.size - 1
            try {
                listState.animateScrollToItem(target)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                val safeTarget = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                runCatching { listState.scrollToItem(safeTarget) }
            }
        }
    }

    val whisperBackdropBase = if (isDark) Color(0xFF0E1124) else Color(0xFFF3F7FF)
    val cardTextColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val cardSubTextColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFCBD5E1).copy(alpha = 0.65f)
    val closeAccentColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
    val closeTintColor = if (isDark) Color(0xFF3B1522) else Color(0xFFFEE2E2)
    val unselectedChipBg = if (isDark) Color(0xFF1E2240) else Color(0xFFF8FAFC)
    val inputBgColor = if (isDark) Color(0xFF1C213E) else Color(0xFFFFFFFF)
    val inputBorderColor = if (isDark) Color(0xFFA78BFA) else Color(0xFF8B5CF6)
    val inputCursorColor = if (isDark) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val activeOriginAccent = remember(activeSource.accountJid, activeSource.roomJid) {
        sourceOriginAccent(activeSource.accountJid, activeSource.roomJid)
    }

    Surface(
        shape = RoundedCornerShape(0.dp),
        color = Color.Transparent,
        contentColor = cardTextColor,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxSize()
            .clayBackdrop(
                isDark = isDark,
                primary = Color(0xFF38BDF8),
                secondary = Color(0xFF8B5CF6),
                tertiary = Color(0xFFEC4899),
                baseColor = whisperBackdropBase
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .imePadding()
            .testTag("whisper_expanded_card")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact 3D Clay Header for Active Whisper Source
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .claySurface(
                        shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                        isDark = isDark,
                        tintColor = if (isDark) Color(0xFF182040) else Color(0xFFEFF6FF),
                        elevation = 5.dp,
                        borderWidth = 1.dp,
                        cornerRadius = 16.dp,
                        accentGlow = activeOriginAccent
                    )
                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val activeHeaderAvatar = rememberAvatarBitmapByKey(activeSource.effectiveAvatarKey)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clayOrb(
                                shape = CircleShape,
                                ringColor = activeOriginAccent,
                                isDark = isDark,
                                elevation = 4.dp
                            )
                            .background(
                                Brush.radialGradient(
                                    listOf(activeOriginAccent, Color(0xFF7C3AED))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (activeHeaderAvatar != null) {
                            Image(
                                bitmap = activeHeaderAvatar,
                                contentDescription = activeSource.occupant.nickname,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = activeSource.occupant.nickname.take(1).uppercase(Locale.getDefault()),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "@${activeSource.occupant.nickname}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = cardTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val headerOriginLine = buildString {
                            if (activeSource.roomJid.isNotBlank()) {
                                append(activeSource.roomShort)
                            }
                            if (activeSource.accountJid.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(activeSource.accountShort.ifBlank { activeSource.accountJid })
                            }
                        }
                        if (headerOriginLine.isNotBlank()) {
                            Text(
                                text = headerOriginLine,
                                fontSize = 10.sp,
                                color = if (isDark) Color(0xFF93C5FD) else Color(0xFF0369A1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Minimize back into the single Floating Air Bubble
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier.testTag("btn_minimize_whisper_bubble")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = strings.minimizeToAirBubbleDesc,
                            tint = cardTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Close only this active source (switches to next remaining source or closes bubble)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 32.dp)
                            .claySurface(
                                shape = RoundedCornerShape(12.dp),
                                isDark = isDark,
                                tintColor = closeTintColor,
                                elevation = 3.dp,
                                borderWidth = 1.dp,
                                cornerRadius = 12.dp,
                                accentGlow = Color(0xFFEF4444)
                            )
                            .clickable { onCloseSource(activeSource.sessionKey) }
                            .testTag("btn_close_whisper_bubble")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.endWhisper,
                                tint = closeAccentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = strings.endWhisper,
                                color = closeAccentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Compact Horizontal Source Switcher Strip (shown whenever 2+ whisper sources are active)
            if (sources.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sources.forEach { source ->
                        val selected = source.sessionKey == activeSource.sessionKey
                        val originAccent = sourceOriginAccent(source.accountJid, source.roomJid)
                        Surface(
                            onClick = { onSelectSource(source.sessionKey) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .widthIn(min = 112.dp, max = 185.dp)
                                .claySurface(
                                    shape = RoundedCornerShape(12.dp),
                                    isDark = isDark,
                                    tintColor = if (selected) {
                                        if (isDark) Color(0xFF4C1D95) else Color(0xFF7C3AED)
                                    } else {
                                        unselectedChipBg
                                    },
                                    elevation = if (selected) 4.dp else 2.dp,
                                    borderWidth = if (selected) 1.3.dp else 0.9.dp,
                                    cornerRadius = 12.dp,
                                    accentGlow = originAccent,
                                    isSelected = selected
                                )
                                .testTag("whisper_source_tab_${source.sessionKey}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 7.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                val sourceAvatar = rememberAvatarBitmapByKey(source.effectiveAvatarKey)
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(originAccent.copy(alpha = 0.85f))
                                        .border(1.2.dp, originAccent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (sourceAvatar != null) {
                                        Image(
                                            bitmap = sourceAvatar,
                                            contentDescription = source.occupant.nickname,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = source.occupant.nickname.take(1).uppercase(Locale.getDefault()),
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f, fill = false)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "@${source.occupant.nickname}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else cardTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (source.unreadCount > 0) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFFEC4899)
                                            ) {
                                                Text(
                                                    text = if (source.unreadCount > 9) "9+" else source.unreadCount.toString(),
                                                    color = Color.White,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    val originLabel = buildString {
                                        append("#")
                                        append(source.roomShort)
                                        if (source.accountShort.isNotBlank()) {
                                            append(" • ")
                                            append(source.accountShort)
                                        }
                                    }
                                    Text(
                                        text = originLabel,
                                        fontSize = 9.sp,
                                        color = if (selected) Color(0xFFE0E7FF) else cardSubTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable { onCloseSource(source.sessionKey) }
                                        .testTag("btn_close_source_${source.sessionKey}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.whisperCloseSourceDesc,
                                        tint = if (selected) Color.White.copy(alpha = 0.85f) else cardSubTextColor,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Compact "End All" pill at the end of the source strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .claySurface(
                                shape = RoundedCornerShape(12.dp),
                                isDark = isDark,
                                tintColor = closeTintColor,
                                elevation = 2.dp,
                                borderWidth = 0.9.dp,
                                cornerRadius = 12.dp,
                                accentGlow = Color(0xFFEF4444)
                            )
                            .clickable(onClick = onCloseAll)
                            .testTag("btn_close_all_whisper_sources")
                    ) {
                        Text(
                            text = strings.whisperEndAllSources,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = closeAccentColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = dividerColor)

            // Whisper Messages Stream
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uniqueMessages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BubbleChart,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFFA78BFA).copy(alpha = 0.75f) else Color(0xFF7C3AED).copy(alpha = 0.65f),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.whisperHint} @${activeSource.occupant.nickname}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = cardSubTextColor,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = strings.whisperOnlyTwoOfYou,
                            fontSize = 11.sp,
                            color = cardSubTextColor.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(uniqueMessages, key = { it.id }) { msg ->
                            WhisperMiniAirBubble(
                                msg = msg,
                                isDark = isDark,
                                isTranslating = translatingMessageIds.contains(msg.id),
                                onTranslateClick = onTranslateClick
                            )
                        }
                    }
                }
            }

            // Outgoing translation active banner (matches room behavior)
            AnimatedVisibility(visible = translationPreferences.translateOutgoing) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val outgoingLangCode = translationPreferences.outgoingLanguageCode?.takeIf { it.isNotBlank() } ?: translationPreferences.targetLanguageCode
                        val activeLangName = TranslationLanguages.getLanguageName(outgoingLangCode)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${strings.translateOutgoingLabel}: $activeLangName (${outgoingLangCode.uppercase(Locale.getDefault())})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    translationPrefsManager.updatePreferences(
                                        translationPreferences.copy(translateOutgoing = false)
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.close,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = dividerColor)

            // Emoji Keyboard panel if visible
            AnimatedVisibility(visible = showEmojiKeyboard) {
                EmojiKeyboard(
                    onEmojiSelected = { emoji ->
                        setDraft(draft + emoji)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                )
            }

            // Room-like Comprehensive Whisper Input & Action Row
            if (isRecording) {
                // Real-time Voice Recording Bar inside Whisper
                VoiceRecordingActiveBar(
                    recordingSeconds = recordingSeconds,
                    amplitudeRatio = currentAmpRatio,
                    onCancel = {
                        VoiceRecorderManager.cancelRecording()
                        isRecording = false
                    },
                    onSend = {
                        val (file, duration) = VoiceRecorderManager.stopRecording()
                        isRecording = false
                        if (file != null && file.exists() && file.length() > 0) {
                            if (onSendVoice != null) {
                                onSendVoice(latestActiveSource, file, duration)
                            } else {
                                runCatching { file.delete() }
                                Toast.makeText(context, strings.audioRecordFailedPrefix, Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, strings.voiceRecordingTooShort, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } else {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Animated Emoji / Keyboard toggle button
                        AnimatedEmojiKeyboardToggleButton(
                            showEmojiKeyboard = showEmojiKeyboard,
                            onToggle = {
                                if (!showEmojiKeyboard) {
                                    allowWhisperFocus = false
                                    whisperFocusManager.clearFocus(force = true)
                                    whisperKeyboardController?.hide()
                                    showEmojiKeyboard = true
                                } else {
                                    showEmojiKeyboard = false
                                    allowWhisperFocus = true
                                    pendingWhisperKeyboard = true
                                }
                            },
                            emojiContentDescription = appStringResource("cd_emoji"),
                            keyboardContentDescription = appStringResource("cd_keyboard"),
                            modifier = Modifier
                                .size(width = 32.dp, height = 40.dp)
                                .testTag("btn_emoji_whisper"),
                            iconSize = 20.dp,
                            inactiveTint = cardSubTextColor
                        )

                        // Text Input Box
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .claySurface(
                                    shape = RoundedCornerShape(20.dp),
                                    isDark = isDark,
                                    tintColor = inputBgColor,
                                    elevation = 4.dp,
                                    borderWidth = 1.dp,
                                    cornerRadius = 20.dp,
                                    accentGlow = inputBorderColor
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Initial
                                        )
                                        showEmojiKeyboard = false
                                        allowWhisperFocus = true
                                    }
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = "${strings.whisperTargetTo} @${activeSource.occupant.nickname}...",
                                    color = cardSubTextColor.copy(alpha = 0.78f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { setDraft(it) },
                                textStyle = TextStyle(
                                    color = cardTextColor,
                                    fontSize = 14.sp
                                ),
                                cursorBrush = SolidColor(inputCursorColor),
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val trimmed = draft.trim()
                                        if (trimmed.isNotEmpty()) {
                                            onSendWhisper(latestActiveSource, trimmed)
                                            setDraft("")
                                            showEmojiKeyboard = false
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusProperties { canFocus = allowWhisperFocus }
                                    .focusRequester(whisperFocusRequester)
                                    .testTag("whisper_bubble_input")
                            )
                        }

                        // Right Action Row (Translate, Attach/Location, Voice/Send)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            // Translate Button & Dropdown Menu
                            Box {
                                IconButton(
                                    onClick = { showTranslationMenu = true },
                                    modifier = Modifier
                                        .size(width = 30.dp, height = 40.dp)
                                        .testTag("btn_translate_input_whisper")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Translate,
                                        contentDescription = strings.translationLanguageOptionsDesc,
                                        tint = if (translationPreferences.translateOutgoing) MaterialTheme.colorScheme.primary else cardSubTextColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                            DropdownMenu(
                                expanded = showTranslationMenu,
                                onDismissRequest = { showTranslationMenu = false },
                                modifier = Modifier
                                    .width(260.dp)
                                    .heightIn(max = 380.dp)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = strings.translateOutgoingTitleShort,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp
                                            )
                                            Switch(
                                                checked = translationPreferences.translateOutgoing,
                                                onCheckedChange = { isChecked: Boolean ->
                                                    coroutineScope.launch {
                                                        translationPrefsManager.updatePreferences(
                                                            translationPreferences.copy(translateOutgoing = isChecked)
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.scale(0.85f)
                                            )
                                        }
                                    },
                                    onClick = {
                                        coroutineScope.launch {
                                            translationPrefsManager.updatePreferences(
                                                translationPreferences.copy(
                                                    translateOutgoing = !translationPreferences.translateOutgoing
                                                )
                                            )
                                        }
                                    }
                                )

                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                                Text(
                                    text = strings.chooseOutgoingTranslationLang,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )

                                val outgoingLangCode = translationPreferences.outgoingLanguageCode?.takeIf { it.isNotBlank() } ?: translationPreferences.targetLanguageCode
                                TranslationLanguages.SUPPORTED_LANGUAGES.forEach { lang ->
                                    val isSelected = lang.code.equals(outgoingLangCode, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "${lang.displayName} (${lang.nativeName})",
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        leadingIcon = {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = {
                                            coroutineScope.launch {
                                                translationPrefsManager.updatePreferences(
                                                    translationPreferences.copy(
                                                        translateOutgoing = true,
                                                        outgoingLanguageCode = lang.code
                                                    )
                                                )
                                            }
                                            showTranslationMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        if (draft.isBlank()) {
                            // Attachment Menu Button (Pick File, Camera, Send Location)
                            Box {
                                IconButton(
                                    onClick = { showAttachMenu = true },
                                    modifier = Modifier
                                        .size(width = 30.dp, height = 40.dp)
                                        .testTag("btn_attach_whisper")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = strings.attachment,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showAttachMenu,
                                    onDismissRequest = { showAttachMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(appStringResource("menu_pick_file_or_image")) },
                                        leadingIcon = {
                                            Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            showAttachMenu = false
                                            if (onAttachClick != null) {
                                                onAttachClick.invoke()
                                            } else {
                                                filePickerLauncher.launch(arrayOf("*/*"))
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(appStringResource("choose_video_gallery")) },
                                        leadingIcon = {
                                            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        modifier = Modifier.testTag("menu_attach_video_gallery_whisper"),
                                        onClick = {
                                            showAttachMenu = false
                                            videoGalleryPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.takePhotoCamera) },
                                        leadingIcon = {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        onClick = {
                                            showAttachMenu = false
                                            pendingCameraMode = "PHOTO"
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                launchPhotoCapture()
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(appStringResource("record_video_camera")) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        modifier = Modifier.testTag("menu_attach_video_camera_whisper"),
                                        onClick = {
                                            showAttachMenu = false
                                            pendingCameraMode = "VIDEO"
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                launchVideoCapture()
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.sendContact) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        },
                                        modifier = Modifier.testTag("menu_attach_contact_whisper"),
                                        onClick = {
                                            showAttachMenu = false
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                                                pickContactLauncher.launch(null)
                                            } else {
                                                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.sendLocationTitle) },
                                        leadingIcon = {
                                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFEF4444))
                                        },
                                        onClick = {
                                            showAttachMenu = false
                                            showEmojiKeyboard = false
                                            showLocationDialog = true
                                        }
                                    )
                                }
                            }

                            // Voice Recording Button
                            IconButton(
                                onClick = {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier
                                    .size(width = 30.dp, height = 40.dp)
                                    .testTag("btn_voice_whisper")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = appStringResource("cd_record_voice"),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            // Send Button
                            IconButton(
                                onClick = {
                                    val trimmed = draft.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onSendWhisper(latestActiveSource, trimmed)
                                        setDraft("")
                                        showEmojiKeyboard = false
                                    }
                                },
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .size(36.dp)
                                    .clayOrb(
                                        shape = CircleShape,
                                        ringColor = Color(0xFF38BDF8),
                                        isDark = isDark,
                                        elevation = 6.dp
                                    )
                                    .background(
                                        Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF7C3AED)))
                                    )
                                    .testTag("btn_send_whisper_bubble")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.sendWhisperDesc,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                    }
                }
            }

            // Interactive Location Picker Dialog
            if (showLocationDialog) {
                InteractiveMapPickerDialog(
                    onDismiss = { showLocationDialog = false },
                    onShareLocation = { lat, lng, label, desc ->
                        val targetSrc = latestActiveSource
                        if (onShareLocation != null) {
                            onShareLocation(targetSrc, lat, lng, label, desc)
                        } else {
                            val cleanLabel = label.trim().ifBlank { strings.currentLocationTitle }
                            val cleanDesc = desc.trim()
                            val header = if (cleanDesc.isNotBlank()) "📍 $cleanLabel\n$cleanDesc" else "📍 $cleanLabel"
                            val coordsFormatted = String.format(Locale.US, "%.6f,%.6f", lat, lng)
                            val locationText = "$header\nhttps://maps.google.com/?q=$coordsFormatted\ngeo:$coordsFormatted?z=16"
                            onSendWhisper(targetSrc, locationText)
                        }
                        showLocationDialog = false
                    }
                )
            }

            // Attachment Confirmation Dialog for photo/file
            pendingAttachment?.let { pending ->
                AttachmentSendDialog(
                    attachment = pending,
                    initialDescription = draft,
                    onDismiss = {
                        pendingTempAttachmentPath?.let { path ->
                            runCatching { File(path).delete() }
                        }
                        pendingTempAttachmentPath = null
                        pendingAttachment = null
                    },
                    onConfirm = { desc ->
                        if (onAttachFile != null) {
                            onAttachFile(latestActiveSource, pending.uri, pending.fileName, pending.fileSize, pending.mimeType, desc)
                        } else {
                            Toast.makeText(context, strings.attachment, Toast.LENGTH_SHORT).show()
                        }
                        pendingTempAttachmentPath = null
                        pendingAttachment = null
                        setDraft("")
                    }
                )
            }
        }
    }
}

@Composable
private fun VoiceRecordingActiveBar(
    recordingSeconds: Int,
    amplitudeRatio: Float,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_rec_whisper")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha_whisper"
    )

    val isDarkVoice = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Cancel / Delete Trash Button
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .clayOrb(
                    shape = CircleShape,
                    ringColor = MaterialTheme.colorScheme.error,
                    isDark = isDarkVoice,
                    elevation = 4.dp
                )
                .background(MaterialTheme.colorScheme.errorContainer)
                .clickable(onClick = onCancel)
                .testTag("btn_cancel_voice_whisper"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = strings.cancelRecordingDesc,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
        }

        // Recording Visualizer Capsule
        Surface(
            modifier = Modifier
                .weight(1f)
                .claySurface(
                    shape = RoundedCornerShape(20.dp),
                    isDark = isDarkVoice,
                    tintColor = MaterialTheme.colorScheme.surfaceVariant,
                    elevation = 4.dp,
                    borderWidth = 1.dp,
                    cornerRadius = 20.dp,
                    accentGlow = MaterialTheme.colorScheme.error
                ),
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = alphaAnim))
                    )
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", recordingSeconds / 60, recordingSeconds % 60),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Audio Equalizer Waveform Bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val baseBars = listOf(0.4f, 0.7f, 0.5f, 0.9f, 0.6f, 0.8f, 0.4f, 0.7f)
                    baseBars.forEach { base ->
                        val barHeight = (base * 14.dp.value * (0.35f + amplitudeRatio * 0.65f)).coerceIn(3f, 16f)
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(barHeight.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }

        // Send Voice Recording Button
        IconButton(
            onClick = onSend,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(40.dp)
                .clayOrb(
                    shape = CircleShape,
                    ringColor = MaterialTheme.colorScheme.primary,
                    isDark = isDarkVoice,
                    elevation = 5.dp
                )
                .background(MaterialTheme.colorScheme.primary)
                .testTag("btn_send_voice_whisper")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = strings.sendVoiceMessageDesc,
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun WhisperMiniAirBubble(
    msg: XmppMessage,
    isDark: Boolean,
    isTranslating: Boolean = false,
    onTranslateClick: ((XmppMessage) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showOriginal by remember(msg.id, msg.translatedBody, msg.translationLanguage) { mutableStateOf(false) }
    val isTranslated = !msg.translatedBody.isNullOrBlank()

    val timeText = remember(msg.timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestamp))
    }
    val isMine = msg.isMine
    val clayBubbleBase = if (isMine) {
        if (isDark) Color(0xFF6D28D9) else Color(0xFF7C3AED)
    } else {
        if (isDark) Color(0xFF282B58) else Color(0xFFE0F2FE)
    }
    val textColor = when {
        isMine -> Color.White
        isDark -> Color(0xFFF5F3FF)
        else -> Color(0xFF1E1B4B)
    }
    val linkColor = when {
        isMine -> Color(0xFFBAE6FD)
        isDark -> Color(0xFF7DD3FC)
        else -> Color(0xFF1D4ED8)
    }
    val shape = RoundedCornerShape(
        topStart = if (isMine) 18.dp else 6.dp,
        topEnd = if (isMine) 6.dp else 18.dp,
        bottomStart = 18.dp,
        bottomEnd = 18.dp
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clayBubble(
                    shape = shape,
                    baseColor = clayBubbleBase,
                    isDark = isDark,
                    isMine = isMine,
                    elevation = 6.dp,
                    cornerRadius = 18.dp
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column {
                if (isTranslated) {
                    val langName = TranslationLanguages.getLanguageName(
                        msg.translationLanguage ?: "id"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = "${strings.translatedToPrefix} $langName",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showOriginal) strings.showTranslationLabel else strings.viewOriginalLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = linkColor,
                            modifier = Modifier.clickable { showOriginal = !showOriginal }
                        )
                    }
                }
                if (ContactAttachmentHelper.isContactMessage(msg.body)) {
                    ContactMessageBubbleContent(
                        message = msg,
                        textColor = textColor,
                        accentColor = linkColor,
                        isCompact = true
                    )
                } else {
                    LinkifiedText(
                        text = if (isTranslated && !showOriginal) (msg.translatedBody ?: msg.body) else msg.body,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = textColor,
                        linkColor = linkColor,
                        enableRichFormatting = true
                    )
                    InlineUrlImagePreviews(
                        text = msg.body,
                        extraUrls = listOfNotNull(msg.fileUrl),
                        mimeTypeHint = msg.fileMimeType,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (onTranslateClick != null && msg.body.isNotBlank()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(enabled = !isTranslating) {
                                    showOriginal = false
                                    onTranslateClick(msg)
                                }
                                .testTag("btn_translate_whisper_${msg.id}")
                        ) {
                            if (isTranslating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 1.6.dp,
                                    color = textColor.copy(alpha = 0.85f)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = strings.translateMessageAction,
                                    tint = textColor.copy(alpha = 0.82f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = timeText,
                        color = textColor.copy(alpha = 0.78f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

package com.ndregil.inchat.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Translate
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.ndregil.inchat.core.AvatarCacheRegistry
import com.ndregil.inchat.core.OmemoPlaceholderHelper
import com.ndregil.inchat.core.Xep0245SlashMeHelper
import com.ndregil.inchat.ui.util.appStringResource
import com.ndregil.inchat.util.openExternalUrl
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.model.ThemePreferences
import androidx.compose.ui.draw.shadow
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.semi3dGlassBubble
import com.ndregil.inchat.ui.theme.semi3dGlassSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BubbleColorPalette(
    val mineBg: Color,
    val mineText: Color,
    val otherBg: Color,
    val otherText: Color,
    val accentColor: Color
)

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = maxOf(a.luminance(), b.luminance())
    val l2 = minOf(a.luminance(), b.luminance())
    return (l1 + 0.05f) / (l2 + 0.05f)
}

private fun bestContrastText(
    bg: Color,
    darkText: Color = Color(0xFF0F172A),
    lightText: Color = Color(0xFFF8FAFC)
): Color {
    return if (contrastRatio(bg, darkText) >= contrastRatio(bg, lightText)) darkText else lightText
}

private fun customBubblePalette(baseColor: Color, isDark: Boolean): BubbleColorPalette {
    return if (isDark) {
        val mineBg = lerp(baseColor, Color(0xFF0F172A), 0.18f)
        val mineText = bestContrastText(mineBg)
        val otherBg = lerp(Color(0xFF0F172A), baseColor, 0.25f)
        val tintedLight = lerp(baseColor, Color.White, 0.86f)
        val otherText = bestContrastText(otherBg, lightText = tintedLight)
        val accentColor = lerp(baseColor, Color.White, 0.25f)
        BubbleColorPalette(
            mineBg = mineBg,
            mineText = mineText,
            otherBg = otherBg,
            otherText = otherText,
            accentColor = accentColor
        )
    } else {
        val mineBg = lerp(Color.White, baseColor, 0.22f)
        val tintedDark = lerp(baseColor, Color.Black, 0.65f)
        val mineText = bestContrastText(mineBg, darkText = tintedDark)
        val otherBg = lerp(Color.White, baseColor, 0.09f)
        val otherTintedDark = lerp(baseColor, Color.Black, 0.58f)
        val otherText = bestContrastText(otherBg, darkText = otherTintedDark)
        BubbleColorPalette(
            mineBg = mineBg,
            mineText = mineText,
            otherBg = otherBg,
            otherText = otherText,
            accentColor = baseColor
        )
    }
}

fun getBubblePalette(theme: String, isDark: Boolean): BubbleColorPalette {
    val trimmed = theme.trim()
    if (trimmed.startsWith("#")) {
        val parsed = runCatching { Color(android.graphics.Color.parseColor(trimmed)) }.getOrNull()
        if (parsed != null) {
            return customBubblePalette(parsed, isDark)
        }
    }
    return when (trimmed.lowercase()) {
        "purple" -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFF7E22CE) else Color(0xFFF3E8FF),
            mineText = if (isDark) Color(0xFFFAF5FF) else Color(0xFF581C87),
            otherBg = if (isDark) Color(0xFF3B0764) else Color(0xFFFDF4FF),
            otherText = if (isDark) Color(0xFFF3E8FF) else Color(0xFF701A75),
            accentColor = Color(0xFFC084FC)
        )
        "green" -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFF059669) else Color(0xFFD1FAE5),
            mineText = if (isDark) Color(0xFFECFDF5) else Color(0xFF064E3B),
            otherBg = if (isDark) Color(0xFF064E3B) else Color(0xFFF0FDF4),
            otherText = if (isDark) Color(0xFFD1FAE5) else Color(0xFF14532D),
            accentColor = Color(0xFF34D399)
        )
        "orange" -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFFEA580C) else Color(0xFFFFEDD5),
            mineText = if (isDark) Color(0xFFFFF7ED) else Color(0xFF7C2D12),
            otherBg = if (isDark) Color(0xFF7C2D12) else Color(0xFFFFF7ED),
            otherText = if (isDark) Color(0xFFFFEDD5) else Color(0xFF9A3412),
            accentColor = Color(0xFFFB923C)
        )
        "pink" -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFFDB2777) else Color(0xFFFCE7F3),
            mineText = if (isDark) Color(0xFFFDF2F8) else Color(0xFF831843),
            otherBg = if (isDark) Color(0xFF831843) else Color(0xFFFDF2F8),
            otherText = if (isDark) Color(0xFFFCE7F3) else Color(0xFF9D174D),
            accentColor = Color(0xFFF472B6)
        )
        "blue" -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFF0284C7) else Color(0xFFE0F2FE),
            mineText = if (isDark) Color(0xFFF0F9FF) else Color(0xFF0C4A6E),
            otherBg = if (isDark) Color(0xFF0C4A6E) else Color(0xFFF0F9FF),
            otherText = if (isDark) Color(0xFFE0F2FE) else Color(0xFF075985),
            accentColor = Color(0xFF38BDF8)
        )
        "dregil-theme" -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFF4F46E5) else Color(0xFFE0E7FF),
            mineText = if (isDark) Color(0xFFEEF2FF) else Color(0xFF1E1B4B),
            otherBg = if (isDark) Color(0xFF1E1B4B) else Color(0xFFEEF2FF),
            otherText = if (isDark) Color(0xFFE0E7FF) else Color(0xFF312E81),
            accentColor = Color(0xFF818CF8)
        )
        else -> BubbleColorPalette(
            mineBg = if (isDark) Color(0xFF4F46E5) else Color(0xFFE0E7FF),
            mineText = if (isDark) Color(0xFFEEF2FF) else Color(0xFF1E1B4B),
            otherBg = if (isDark) Color(0xFF1E1B4B) else Color(0xFFEEF2FF),
            otherText = if (isDark) Color(0xFFE0E7FF) else Color(0xFF312E81),
            accentColor = Color(0xFF818CF8)
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: XmppMessage,
    myNickname: String = "",
    onSenderClick: (String) -> Unit = {},
    onReplyClick: (XmppMessage) -> Unit = {},
    onQuoteClick: (XmppMessage) -> Unit = {},
    onWhisperClick: (XmppMessage) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onViewProfile: ((XmppMessage) -> Unit)? = null,
    onAvatarClick: ((XmppMessage) -> Unit)? = null,
    onQuerySoftwareVersion: ((targetJid: String, onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit) -> Unit)? = null,
    onQuerySoftwareVersionWithRefresh: ((targetJid: String, forceRefresh: Boolean, onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit) -> Unit)? = null,
    onTranslateClick: ((XmppMessage) -> Unit)? = null,
    isTranslating: Boolean = false,
    onEditClick: ((XmppMessage) -> Unit)? = null,
    bubbleTheme: String = "dregil-theme",
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    themePrefs: ThemePreferences = LocalThemePreferences.current,
    modifier: Modifier = Modifier
) {
    var showCapsDialog by remember { mutableStateOf(false) }
    var showAvatarMenu by remember { mutableStateOf(false) }
    var showVCardDialog by remember { mutableStateOf(false) }
    var showActionMenu by remember { mutableStateOf(false) }
    var showOriginal by remember(message.id, message.translatedBody, message.translationLanguage) { mutableStateOf(false) }
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current

    if (message.messageType == MessageType.SYSTEM_JOIN ||
        message.messageType == MessageType.SYSTEM_LEAVE ||
        message.messageType == MessageType.SYSTEM_STATUS ||
        message.messageType == MessageType.SYSTEM_TOPIC ||
        message.messageType == MessageType.MODERATION
    ) {
        SystemMessagePill(message = message, onQuoteClick = onQuoteClick, modifier = modifier)
        return
    }

    val isMine = message.isMine
    val isWhisper = message.messageType == MessageType.WHISPER
    val palette = remember(bubbleTheme, isDark) { getBubblePalette(bubbleTheme, isDark) }

    val senderColor = if (themePrefs.isCustomThemeEnabled) {
        try { Color(android.graphics.Color.parseColor(themePrefs.nicknameColorHex)) } catch (e: Exception) { getSenderColor(message.senderNickname) }
    } else {
        getSenderColor(message.senderNickname)
    }

    val bubbleBg = if (themePrefs.isCustomThemeEnabled) {
        try {
            when {
                isWhisper && isMine -> Color(0xFF4C1D95)
                isWhisper && !isMine -> Color(0xFF581C87)
                isMine -> Color(android.graphics.Color.parseColor(themePrefs.outgoingBubbleColorHex))
                else -> Color(android.graphics.Color.parseColor(themePrefs.incomingBubbleColorHex))
            }
        } catch (e: Exception) {
            when {
                isWhisper && isMine -> Color(0xFF4C1D95)
                isWhisper && !isMine -> Color(0xFF581C87)
                isMine -> palette.mineBg
                else -> palette.otherBg
            }
        }
    } else {
        when {
            isWhisper && isMine -> Color(0xFF4C1D95)
            isWhisper && !isMine -> Color(0xFF581C87)
            isMine -> palette.mineBg
            else -> palette.otherBg
        }
    }

    val textColor = if (themePrefs.isCustomThemeEnabled && !isWhisper) {
        try {
            if (isMine) Color(android.graphics.Color.parseColor(themePrefs.outgoingTextColorHex))
            else Color(android.graphics.Color.parseColor(themePrefs.incomingTextColorHex))
        } catch (e: Exception) {
            if (bubbleBg.luminance() > 0.5f) Color(0xFF1E293B) else Color.White
        }
    } else {
        when {
            isWhisper -> if (isMine || isDark) Color(0xFFF8FAFC) else Color(0xFF1E1B4B)
            isMine -> palette.mineText
            else -> palette.otherText
        }
    }

    val effectiveAccentColor = if (isWhisper) {
        if (textColor.luminance() > 0.5f) Color(0xFF7DD3FC) else Color(0xFF5B21B6)
    } else {
        palette.accentColor
    }

    val bubbleShape = when {
        isWhisper && isMine -> RoundedCornerShape(topStart = 22.dp, topEnd = 12.dp, bottomEnd = 22.dp, bottomStart = 22.dp)
        isWhisper && !isMine -> RoundedCornerShape(topStart = 12.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 22.dp)
        isMine -> RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
        else -> RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
    }

    val whisperAirBubbleBrush = remember(isMine, isDark) {
        when {
            isMine && isDark -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFF5B21B6).copy(alpha = 0.94f),
                    Color(0xFF1D4ED8).copy(alpha = 0.90f),
                    Color(0xFF0369A1).copy(alpha = 0.92f)
                ),
                start = Offset(0f, 0f),
                end = Offset(400f, 400f)
            )
            isMine -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFF6D28D9).copy(alpha = 0.92f),
                    Color(0xFF2563EB).copy(alpha = 0.88f),
                    Color(0xFF0284C7).copy(alpha = 0.90f)
                ),
                start = Offset(0f, 0f),
                end = Offset(400f, 400f)
            )
            isDark -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFF1E1B4B).copy(alpha = 0.95f),
                    Color(0xFF3B0764).copy(alpha = 0.92f),
                    Color(0xFF134E4A).copy(alpha = 0.90f)
                ),
                start = Offset(0f, 0f),
                end = Offset(400f, 400f)
            )
            else -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE0F2FE).copy(alpha = 0.96f),
                    Color(0xFFEDE9FE).copy(alpha = 0.96f),
                    Color(0xFFCCFBF1).copy(alpha = 0.94f)
                ),
                start = Offset(0f, 0f),
                end = Offset(400f, 400f)
            )
        }
    }

    val whisperRimBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF7DD3FC).copy(alpha = 0.55f),
                    Color(0xFFC084FC).copy(alpha = 0.65f),
                    Color(0xFF38BDF8).copy(alpha = 0.55f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFF38BDF8).copy(alpha = 0.72f),
                    Color(0xFFA855F7).copy(alpha = 0.65f)
                )
            )
        }
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val maxBubbleWidth = remember(screenWidthDp, isWhisper) {
        (screenWidthDp * if (isWhisper) 0.85f else 0.80f).dp.coerceAtMost(420.dp)
    }

    val openAvatarAction: () -> Unit = {
        if (onAvatarClick != null) {
            onAvatarClick(message)
        } else {
            showAvatarMenu = true
        }
    }

    val isBubbleContentLight = textColor.luminance() > 0.5f
    val headerDividerColor = textColor.copy(alpha = if (isBubbleContentLight) 0.22f else 0.14f)
    val headerDividerPx = with(LocalDensity.current) { 0.8.dp.toPx() }
    val actionPillBg = if (isBubbleContentLight) Color.White.copy(alpha = 0.16f) else textColor.copy(alpha = 0.08f)
    val actionPillBorder = BorderStroke(0.6.dp, if (isBubbleContentLight) Color.White.copy(alpha = 0.24f) else textColor.copy(alpha = 0.14f))
    val replyTint = if (isBubbleContentLight) textColor.copy(alpha = 0.94f) else MaterialTheme.colorScheme.primary
    val quoteTint = if (isBubbleContentLight) textColor.copy(alpha = 0.90f) else MaterialTheme.colorScheme.secondary
    val translateTint = if (isBubbleContentLight) textColor.copy(alpha = 0.94f) else MaterialTheme.colorScheme.tertiary
    val whisperActionBg = if (isBubbleContentLight) Color(0xFFC084FC).copy(alpha = 0.24f) else Color(0xFF8B5CF6).copy(alpha = 0.16f)
    val whisperActionBorder = BorderStroke(0.6.dp, if (isBubbleContentLight) Color(0xFFE9D5FF).copy(alpha = 0.42f) else Color(0xFF8B5CF6).copy(alpha = 0.38f))
    val whisperActionTint = if (isBubbleContentLight) Color(0xFFE9D5FF) else Color(0xFF9333EA)
    val headerNameColor = if (isMine) textColor.copy(alpha = 0.95f) else senderColor
    val canTranslateMessage = message.body.isNotBlank() &&
        !OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(message.messageType, message.body) &&
        message.messageType != MessageType.FILE &&
        message.messageType != MessageType.VOICE

    val bubbleHeaderRow: @Composable (Modifier) -> Unit = { headerModifier ->
        if (!isMine || isWhisper) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                modifier = headerModifier
            ) {
                if (isWhisper) {
                    val whisperPillTint = if (isBubbleContentLight) Color(0xFFE0F2FE) else Color(0xFF0369A1)
                    val whisperPillBg = if (isBubbleContentLight) Color.White.copy(alpha = 0.16f) else Color(0xFF0284C7).copy(alpha = 0.14f)
                    val whisperPillBorder = if (isBubbleContentLight) Color(0xFFBAE6FD).copy(alpha = 0.45f) else Color(0xFF38BDF8).copy(alpha = 0.45f)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = whisperPillBg,
                        border = BorderStroke(0.9.dp, whisperPillBorder),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onWhisperClick(message) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BubbleChart,
                                contentDescription = strings.whisperBubble,
                                tint = whisperPillTint,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isMine) "${strings.whisperBubbleToPrefix} @${message.recipientNickname ?: strings.userFallbackLabel}" else "${strings.whisperBubbleFromPrefix} ${message.senderNickname.substringBefore("/")}",
                                fontSize = (themePrefs.contactFontSizeSp - 2f).coerceAtLeast(10f).sp,
                                fontWeight = FontWeight.Bold,
                                color = whisperPillTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Text(
                        text = message.senderNickname,
                        fontSize = (themePrefs.contactFontSizeSp - 1f).coerceAtLeast(10f).sp,
                        fontWeight = FontWeight.Bold,
                        color = headerNameColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable {
                                if (onAvatarClick != null) {
                                    onAvatarClick(message)
                                } else {
                                    showAvatarMenu = true
                                }
                            }
                    )
                }

                if (message.senderClientCaps.hasClientInfo()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    ClientCapsIcon(
                        platform = message.senderClientCaps.platform,
                        clientCaps = message.senderClientCaps,
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { showCapsDialog = true }
                            .testTag("msg_client_icon_${message.id}"),
                        showFallbackForUnknown = false
                    )
                }

                // Action buttons grouped tightly while keeping 48dp minimum touch targets
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-16).dp)
                ) {
                    // Reply Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onReplyClick(message) }
                            .testTag("btn_reply_msg_${message.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = actionPillBg,
                            border = actionPillBorder,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Reply,
                                    contentDescription = strings.replyMessageAction,
                                    modifier = Modifier.size(12.dp),
                                    tint = replyTint
                                )
                            }
                        }
                    }

                    // Quote Button
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onQuoteClick(message) }
                            .testTag("btn_quote_msg_${message.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = actionPillBg,
                            border = actionPillBorder,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = strings.quoteMessageAction,
                                    modifier = Modifier.size(12.dp),
                                    tint = quoteTint
                                )
                            }
                        }
                    }

                    // Translate Button
                    if (canTranslateMessage) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(enabled = !isTranslating) {
                                    showOriginal = false
                                    onTranslateClick?.invoke(message)
                                }
                                .testTag("btn_translate_msg_${message.id}")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = actionPillBg,
                                border = actionPillBorder,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isTranslating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 1.6.dp,
                                            color = translateTint
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Translate,
                                            contentDescription = strings.translateMessageAction,
                                            modifier = Modifier.size(12.dp),
                                            tint = translateTint
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Private Message / Whisper Button
                    if (!isMine && !isWhisper) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { onWhisperClick(message) }
                                .testTag("btn_whisper_msg_${message.id}")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = whisperActionBg,
                                border = whisperActionBorder,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Chat,
                                        contentDescription = strings.privateMessageDesc,
                                        modifier = Modifier.size(11.dp),
                                        tint = whisperActionTint
                                    )
                                }
                            }
                        }
                    }
                }

                if (isMine) {
                    Text(
                        text = strings.meSenderLabel,
                        fontSize = (themePrefs.contactFontSizeSp - 1f).coerceAtLeast(10f).sp,
                        fontWeight = FontWeight.Bold,
                        color = headerNameColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable { openAvatarAction() }
                            .testTag("outgoing_sender_name_${message.id}")
                    )
                }
            }
        } else {
            // Own standard message: Translate & Quote icons + sender label ("Saya") inside bubble header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                modifier = headerModifier
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-16).dp)
                ) {
                    if (canTranslateMessage) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(enabled = !isTranslating) {
                                    showOriginal = false
                                    onTranslateClick?.invoke(message)
                                }
                                .testTag("btn_translate_msg_${message.id}")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = actionPillBg,
                                border = actionPillBorder,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isTranslating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 1.6.dp,
                                            color = translateTint
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Translate,
                                            contentDescription = strings.translateMessageAction,
                                            modifier = Modifier.size(12.dp),
                                            tint = translateTint
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { onQuoteClick(message) }
                            .testTag("btn_quote_msg_${message.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = actionPillBg,
                            border = actionPillBorder,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = strings.quoteOwnMessageDesc,
                                    modifier = Modifier.size(12.dp),
                                    tint = quoteTint
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(2.dp))

                Text(
                    text = strings.meSenderLabel,
                    fontSize = (themePrefs.contactFontSizeSp - 1f).coerceAtLeast(10f).sp,
                    fontWeight = FontWeight.Bold,
                    color = headerNameColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable { openAvatarAction() }
                        .testTag("outgoing_sender_name_${message.id}")
                )
            }
        }
    }

    val bubbleBox: @Composable () -> Unit = {
        var headerHeightPx by remember { mutableIntStateOf(0) }
        // Message Bubble (Semi-3D Frosted Glass volume)
        Box(
            modifier = Modifier
                .then(
                    if (isWhisper) {
                        Modifier
                            .shadow(
                                elevation = 7.dp,
                                shape = bubbleShape,
                                ambientColor = Color(0xFF38BDF8).copy(alpha = if (isDark) 0.45f else 0.25f),
                                spotColor = Color(0xFF8B5CF6).copy(alpha = if (isDark) 0.60f else 0.35f)
                            )
                            .clip(bubbleShape)
                            .background(whisperAirBubbleBrush)
                            .border(BorderStroke(1.5.dp, whisperRimBrush), bubbleShape)
                    } else {
                        Modifier.semi3dGlassBubble(
                            shape = bubbleShape,
                            baseColor = bubbleBg,
                            isDark = isDark,
                            isMine = isMine,
                            elevation = 4.dp
                        )
                    }
                )
                .combinedClickable(
                    onClick = { onReplyClick(message) },
                    onLongClick = { onQuoteClick(message) }
                )
                .padding(start = 10.dp, end = 10.dp, top = 0.dp, bottom = 6.dp)
        ) {
            // Gloss specular highlight at top of air bubble
            if (isWhisper) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val dotX = if (isMine) size.width - 24.dp.toPx() else 24.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = if (isDark) 0.24f else 0.45f),
                        radius = 4.dp.toPx(),
                        center = Offset(dotX, 10.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = if (isDark) 0.14f else 0.25f),
                        radius = 2.dp.toPx(),
                        center = Offset(dotX + (if (isMine) -6.dp.toPx() else 6.dp.toPx()), 15.dp.toPx())
                    )
                }
            }
            Column(
                modifier = Modifier.drawBehind {
                    if (headerHeightPx > 0) {
                        val y = headerHeightPx.toFloat()
                        drawLine(
                            color = headerDividerColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = headerDividerPx
                        )
                    }
                }
            ) {
                bubbleHeaderRow(
                    Modifier
                        .then(if (isMine && !isWhisper) Modifier.align(Alignment.End) else Modifier)
                        .onSizeChanged { headerHeightPx = it.height }
                )
                val isTranslatedTextMessage = !message.translatedBody.isNullOrBlank() &&
                    message.messageType != MessageType.FILE &&
                    message.messageType != MessageType.VOICE &&
                    message.messageType != MessageType.CALL_SIGNALLING &&
                    message.messageType != MessageType.OMEMO_DECRYPT_FAILED &&
                    !OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(message.messageType, message.body) &&
                    !message.body.contains("geo:") &&
                    !message.body.contains("Berbagi Lokasi") &&
                    !ContactAttachmentHelper.isContactMessage(message.body)

                if (isTranslatedTextMessage) {
                    val toggleLabel = if (showOriginal) "Original" else "Translated"
                    val toggleDesc = if (showOriginal) strings.showTranslationLabel else strings.viewOriginalLabel
                    val toggleBg = if (isBubbleContentLight) {
                        Color.White.copy(alpha = if (showOriginal) 0.10f else 0.18f)
                    } else {
                        effectiveAccentColor.copy(alpha = if (showOriginal) 0.08f else 0.16f)
                    }
                    val toggleTextColor = if (isBubbleContentLight) {
                        textColor.copy(alpha = if (showOriginal) 0.72f else 0.96f)
                    } else {
                        effectiveAccentColor.copy(alpha = if (showOriginal) 0.72f else 1f)
                    }
                    val tabShape = RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp)

                    Surface(
                        shape = tabShape,
                        color = toggleBg,
                        border = if (showOriginal) {
                            BorderStroke(0.5.dp, toggleTextColor.copy(alpha = 0.45f))
                        } else null,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(tabShape)
                            .clickable { showOriginal = !showOriginal }
                            .semantics { contentDescription = toggleDesc }
                            .testTag("btn_toggle_original_${message.id}")
                    ) {
                        Text(
                            text = toggleLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Medium,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = toggleTextColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                }
                val legacyQuoteMatch = remember(message.body) {
                    if (message.replyToSender.isNullOrBlank() && message.replyToText.isNullOrBlank()) {
                        Regex("""^@([^\s(]+)\s*\([^)]+\)\s*"([^"]*)"\s*\n*([\s\S]*)""").find(message.body)
                    } else null
                }
                val effectiveReplySender = message.replyToSender?.takeIf { it.isNotBlank() }
                    ?: legacyQuoteMatch?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                val effectiveReplyText = message.replyToText?.takeIf { it.isNotBlank() }
                    ?: legacyQuoteMatch?.groupValues?.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() }

                val displayBody = remember(message.body, effectiveReplySender, effectiveReplyText) {
                    var b = message.body
                    if (legacyQuoteMatch != null) {
                        val rem = legacyQuoteMatch.groupValues.getOrNull(3)?.trimStart('\r', '\n').orEmpty()
                        if (rem.isNotBlank()) {
                            b = rem
                        }
                    }
                    if (!effectiveReplySender.isNullOrBlank() || !effectiveReplyText.isNullOrBlank()) {
                        val legacy = Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*""").find(b)
                        if (legacy != null) {
                            val rem = b.removeRange(legacy.range).trimStart('\r', '\n')
                            if (rem.isNotBlank()) b = rem
                        }
                        val quoteLines = Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+""").find(b)
                        if (quoteLines != null) {
                            val rem = b.removeRange(quoteLines.range).trimStart('\r', '\n')
                            if (rem.isNotBlank()) b = rem
                        }
                        effectiveReplyText?.takeIf { it.isNotBlank() }?.let { q ->
                            val inQuotes = "\"$q\""
                            if (b.startsWith(inQuotes)) {
                                val rem = b.removePrefix(inQuotes).trimStart('\r', '\n')
                                if (rem.isNotBlank()) b = rem
                            } else if (b.startsWith(q)) {
                                val rem = b.removePrefix(q).trimStart('\r', '\n')
                                if (rem.isNotBlank()) b = rem
                            }
                        }
                    }
                    b
                }

                // Render Quoted/Reply Preview Header if present
                if (!effectiveReplySender.isNullOrBlank() || !effectiveReplyText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(textColor.copy(alpha = 0.12f))
                            .border(
                                BorderStroke(1.dp, effectiveAccentColor.copy(alpha = 0.45f)),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(24.dp)
                                    .background(effectiveAccentColor, RoundedCornerShape(2.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${strings.replyingToAtPrefix} @${effectiveReplySender ?: strings.userFallbackLabel}",
                                    fontSize = (themePrefs.messageFontSizeSp - 3f).coerceAtLeast(10f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = effectiveAccentColor
                                )
                                val replyPreviewText = effectiveReplyText?.takeIf { it.isNotBlank() }?.let { rawReply ->
                                    if (OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(null, rawReply)) {
                                        appStringResource("omemo_decrypt_failed_placeholder")
                                    } else {
                                        rawReply
                                    }
                                } ?: ""
                                Text(
                                    text = replyPreviewText,
                                    fontSize = (themePrefs.messageFontSizeSp - 2f).coerceAtLeast(10f).sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = textColor.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                // Main Content (with snippet preview if translated and toggle Pesan Asli)
                Column {
                    SelectionContainer {
                        when (message.messageType) {
                            MessageType.FILE -> {
                                FileMessageBubbleContent(message = message, textColor = textColor)
                            }
                            MessageType.VOICE -> {
                                VoiceMessageBubbleContent(message = message, textColor = textColor, isMine = isMine)
                            }
                            MessageType.CALL_SIGNALLING -> {
                                CallSignallingBubble(message = message, textColor = textColor)
                            }
                            MessageType.OMEMO_DECRYPT_FAILED -> {
                                Text(
                                    text = appStringResource("omemo_decrypt_failed_placeholder"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = themePrefs.messageFontSizeSp.sp,
                                    color = textColor.copy(alpha = 0.85f)
                                )
                            }
                            else -> {
                                if (message.body.contains("geo:") || message.body.contains("Berbagi Lokasi")) {
                                    LocationMessageBubbleContent(message = message, textColor = textColor)
                                } else if (ContactAttachmentHelper.isContactMessage(message.body)) {
                                    ContactMessageBubbleContent(
                                        message = message,
                                        textColor = textColor,
                                        accentColor = effectiveAccentColor
                                    )
                                } else {
                                    val isTranslated = !message.translatedBody.isNullOrBlank()

                                    Column {
                                        if (isTranslated) {

                                            val meNick = if (isMine && myNickname.isNotBlank()) myNickname else message.senderNickname.ifBlank { strings.meSenderLabel }
                                            if (showOriginal) {
                                                if (Xep0245SlashMeHelper.isSlashMeCommand(displayBody)) {
                                                    Text(
                                                        text = Xep0245SlashMeHelper.formatDisplayAction(meNick, displayBody),
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            color = effectiveAccentColor,
                                                            fontSize = themePrefs.messageFontSizeSp.sp,
                                                            lineHeight = (themePrefs.messageFontSizeSp * 1.4f).sp,
                                                            fontStyle = FontStyle.Italic,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    )
                                                } else {
                                                    FormattedMessageText(
                                                        text = displayBody,
                                                        myNickname = myNickname,
                                                        textColor = textColor,
                                                        accentColor = effectiveAccentColor,
                                                        fontSizeSp = themePrefs.messageFontSizeSp,
                                                        onMentionClick = onMentionClick,
                                                        onQuoteClick = { onReplyClick(message) }
                                                    )
                                                }
                                            } else {
                                                val shownText = message.translatedBody ?: displayBody
                                                if (Xep0245SlashMeHelper.isSlashMeCommand(shownText)) {
                                                    Text(
                                                        text = Xep0245SlashMeHelper.formatDisplayAction(meNick, shownText),
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            color = effectiveAccentColor,
                                                            fontSize = themePrefs.messageFontSizeSp.sp,
                                                            lineHeight = (themePrefs.messageFontSizeSp * 1.4f).sp,
                                                            fontStyle = FontStyle.Italic,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    )
                                                } else {
                                                    FormattedMessageText(
                                                        text = shownText,
                                                        myNickname = myNickname,
                                                        textColor = textColor,
                                                        accentColor = effectiveAccentColor,
                                                        fontSizeSp = themePrefs.messageFontSizeSp,
                                                        onMentionClick = onMentionClick,
                                                        onQuoteClick = { onReplyClick(message) }
                                                    )
                                                }
                                            }
                                        } else {
                                            val meNick = if (isMine && myNickname.isNotBlank()) myNickname else message.senderNickname.ifBlank { strings.meSenderLabel }
                                            if (Xep0245SlashMeHelper.isSlashMeCommand(displayBody)) {
                                                Text(
                                                    text = Xep0245SlashMeHelper.formatDisplayAction(meNick, displayBody),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        color = effectiveAccentColor,
                                                        fontSize = themePrefs.messageFontSizeSp.sp,
                                                        lineHeight = (themePrefs.messageFontSizeSp * 1.4f).sp,
                                                        fontStyle = FontStyle.Italic,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                )
                                            } else {
                                                FormattedMessageText(
                                                    text = displayBody,
                                                    myNickname = myNickname,
                                                    textColor = textColor,
                                                    accentColor = effectiveAccentColor,
                                                    fontSizeSp = themePrefs.messageFontSizeSp,
                                                    onMentionClick = onMentionClick,
                                                    onQuoteClick = { onReplyClick(message) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (message.messageType != MessageType.FILE &&
                        message.messageType != MessageType.VOICE &&
                        message.messageType != MessageType.CALL_SIGNALLING &&
                        !OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(message.messageType, message.body) &&
                        !message.body.contains("geo:") &&
                        !message.body.contains("Berbagi Lokasi") &&
                        !ContactAttachmentHelper.isContactMessage(message.body)
                    ) {
                        InlineUrlImagePreviews(
                            text = displayBody,
                            extraUrls = listOfNotNull(message.fileUrl),
                            mimeTypeHint = message.fileMimeType,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Timestamp and Status
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.isEncrypted && message.status != DeliveryStatus.FAILED) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = strings.omemoEncryptedDesc,
                            tint = when {
                                isWhisper && textColor.luminance() > 0.5f -> Color(0xFF6EE7B7)
                                isWhisper -> Color(0xFF047857)
                                isMine -> textColor.copy(alpha = 0.85f)
                                else -> Color(0xFF10B981)
                            },
                            modifier = Modifier.size(11.dp).padding(end = 3.dp)
                        )
                    }
                    if (message.isEdited) {
                        Text(
                            text = "(${strings.editedLabel})",
                            fontSize = 10.sp,
                            fontStyle = FontStyle.Italic,
                            color = textColor.copy(alpha = 0.72f),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("msg_edited_badge_${message.id}")
                        )
                    }
                    Text(
                        text = formatTime(message.timestamp),
                        fontSize = 10.sp,
                        color = textColor.copy(alpha = 0.78f)
                    )
                    if (isMine) {
                        Spacer(modifier = Modifier.width(4.dp))
                        when (message.status) {
                            DeliveryStatus.SENDING -> Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = strings.statusSending,
                                tint = textColor.copy(alpha = 0.5f),
                                modifier = Modifier.size(13.dp)
                            )
                            DeliveryStatus.SENT -> Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = strings.statusSent,
                                tint = textColor.copy(alpha = 0.75f),
                                modifier = Modifier.size(13.dp)
                            )
                            DeliveryStatus.DELIVERED -> Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = strings.statusDelivered,
                                tint = textColor.copy(alpha = 0.88f),
                                modifier = Modifier.size(14.dp)
                            )
                            DeliveryStatus.READ -> Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = strings.statusRead,
                                tint = if (isWhisper) Color(0xFF67E8F9) else Color(0xFF3B82F6),
                                modifier = Modifier.size(14.dp)
                            )
                            DeliveryStatus.FAILED -> Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = strings.statusFailed,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .testTag("message_bubble_${message.id}"),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isMine) {
            IncomingAvatar(
                message = message,
                senderColor = senderColor,
                onClick = { openAvatarAction() },
                onLongClick = openAvatarAction,
                size = 28.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = maxBubbleWidth)
        ) {
            bubbleBox()
        }

        if (isMine) {
            Spacer(modifier = Modifier.width(6.dp))
            OutgoingAvatar(
                message = message,
                senderColor = senderColor,
                onClick = { openAvatarAction() },
                onLongClick = openAvatarAction,
                size = 28.dp
            )
        }
    }

    // Context Menu for Reply, Quote, Mention
    DropdownMenu(
        expanded = showActionMenu,
        onDismissRequest = { showActionMenu = false }
    ) {
        DropdownMenuItem(
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Reply, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.replyMessageAction, fontSize = 13.sp)
                }
            },
            onClick = {
                showActionMenu = false
                onReplyClick(message)
            }
        )
        DropdownMenuItem(
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.quoteMessageAction, fontSize = 13.sp)
                }
            },
            onClick = {
                showActionMenu = false
                onQuoteClick(message)
            }
        )
        if (message.body.isNotBlank() &&
            !OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(message.messageType, message.body)
        ) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.translateMessageAction, fontSize = 13.sp)
                    }
                },
                onClick = {
                    showActionMenu = false
                    onTranslateClick?.invoke(message)
                }
            )
        }
        if (isMine &&
            onEditClick != null &&
            message.status != DeliveryStatus.FAILED &&
            message.messageType != MessageType.FILE &&
            message.messageType != MessageType.VOICE &&
            message.messageType != MessageType.CALL_SIGNALLING &&
            message.messageType != MessageType.OMEMO_DECRYPT_FAILED &&
            message.body.isNotBlank() &&
            !OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(message.messageType, message.body)
        ) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.editMessageAction, fontSize = 13.sp)
                    }
                },
                modifier = Modifier.testTag("menu_edit_msg_${message.id}"),
                onClick = {
                    showActionMenu = false
                    onEditClick(message)
                }
            )
        }
        if (!isMine) {
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AlternateEmail, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.mentionPrefix} @${message.senderNickname}", fontSize = 13.sp)
                    }
                },
                onClick = {
                    showActionMenu = false
                    onMentionClick(message.senderNickname)
                }
            )
        }
    }

    if (showCapsDialog) {
        val resolvedTarget = when {
            message.senderJid.contains("/") -> message.senderJid
            (message.messageType == MessageType.GROUPCHAT || message.messageType == MessageType.WHISPER) &&
                message.roomJid.isNotBlank() && message.senderNickname.isNotBlank() ->
                "${message.roomJid}/${message.senderNickname}"
            else -> message.senderJid.ifBlank {
                if (message.roomJid.isNotBlank() && message.senderNickname.isNotBlank()) {
                    "${message.roomJid}/${message.senderNickname}"
                } else ""
            }
        }
        ClientCapsDialog(
            clientCaps = message.senderClientCaps,
            userName = "${message.senderNickname} (${if (message.isMine) strings.youLabel else message.senderJid.ifBlank { strings.userFallbackLabel }})",
            targetJid = resolvedTarget,
            onQuerySoftwareVersion = onQuerySoftwareVersion,
            onQuerySoftwareVersionWithRefresh = onQuerySoftwareVersionWithRefresh,
            onDismiss = { showCapsDialog = false }
        )
    }

    if (showAvatarMenu) {
        ClayAlertDialog(
            onDismissRequest = { showAvatarMenu = false },
            accentGlow = senderColor,
            icon = {
                Surface(
                    shape = CircleShape,
                    color = senderColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, senderColor),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val avatarBitmap = rememberAvatarBitmapByKey(message.avatarKey)
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = String.format(strings.avatarOfUserFormat, message.senderNickname),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = message.senderNickname.take(1).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = senderColor
                            )
                        }
                    }
                }
            },
            title = {
                Text(
                    text = message.senderNickname,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    if (!isMine) {
                        DropdownMenuItem(
                            text = { Text("${strings.mentionPrefix} (@${message.senderNickname})") },
                            leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showAvatarMenu = false
                                onMentionClick(message.senderNickname)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.sendPrivateWhisperMenu) },
                            leadingIcon = { Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                            onClick = {
                                showAvatarMenu = false
                                onSenderClick(message.senderNickname)
                                onWhisperClick(message)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(strings.checkClientVersionMenu) },
                        leadingIcon = { Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = {
                            showAvatarMenu = false
                            showCapsDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.memberProfileInfoMenu) },
                        leadingIcon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.testTag("btn_avatar_menu_view_profile"),
                        onClick = {
                            showAvatarMenu = false
                            if (onViewProfile != null) {
                                onViewProfile(message)
                            } else {
                                showVCardDialog = true
                            }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAvatarMenu = false }) {
                    Text(strings.close)
                }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showVCardDialog) {
        VCardProfileDialog(
            message = message,
            onDismiss = { showVCardDialog = false }
        )
    }
}

@Composable
fun FormattedMessageText(
    text: String,
    myNickname: String,
    textColor: Color,
    accentColor: Color,
    fontSizeSp: Float = LocalThemePreferences.current.messageFontSizeSp,
    onMentionClick: ((String) -> Unit)? = null,
    onQuoteClick: (() -> Unit)? = null
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val linkColor = if (textColor.luminance() > 0.5f) Color(0xFF60A5FA) else Color(0xFF2563EB)

    val annotatedString = remember(text, myNickname, textColor, accentColor, linkColor) {
        buildRichAnnotatedText(
            text = text,
            linkColor = linkColor,
            textColor = textColor,
            accentColor = accentColor,
            myNickname = myNickname,
            enableMentions = true,
            enableQuotes = true,
            enableRichFormatting = true,
            onUrlClick = { url ->
                com.ndregil.inchat.util.MediaUrlUtils.openExternalUrl(
                    context = context,
                    uriHandler = uriHandler,
                    rawUrl = url,
                    errorToastPrefix = strings.cannotOpenUrlToast
                )
            },
            onMentionClick = onMentionClick
        )
    }

    Text(
        text = annotatedString,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = textColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.4f).sp
        )
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun SystemMessagePill(
    message: XmppMessage,
    onQuoteClick: (XmppMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    val cleanBody = message.body
        .removePrefix("• ")
        .removePrefix("→ ")
        .removePrefix("← ")
        .trim()

    val formattedDateTime = formatFullDateTime(message.timestamp)
    val fullText = "$formattedDateTime $cleanBody"

    val textColor = when (message.messageType) {
        MessageType.SYSTEM_JOIN -> OnlineGreen
        MessageType.SYSTEM_LEAVE -> Color(0xFFEA580C)
        MessageType.SYSTEM_STATUS -> {
            when {
                cleanBody.contains("[Away]", ignoreCase = true) || cleanBody.contains("[Extended Away]", ignoreCase = true) -> AwayAmber
                cleanBody.contains("[Jangan Ganggu", ignoreCase = true) || cleanBody.contains("[DND]", ignoreCase = true) -> DndRed
                cleanBody.contains("[Bebas Mengobrol]", ignoreCase = true) || cleanBody.contains("[Online]", ignoreCase = true) -> OnlineGreen
                cleanBody.contains("Offline", ignoreCase = true) -> OfflineGray
                cleanBody.contains("mengganti nickname", ignoreCase = true) -> Color(0xFF06B6D4)
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            }
        }
        MessageType.MODERATION -> Color(0xFF8B5CF6)
        MessageType.SYSTEM_TOPIC -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val systemFontSizeSp = (LocalThemePreferences.current.messageFontSizeSp - 3f).coerceAtLeast(10f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp, horizontal = 12.dp)
            .combinedClickable(
                onClick = {},
                onLongClick = { onQuoteClick(message) }
            )
            .testTag("system_msg_${message.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .semi3dGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    isDark = isDark,
                    tintColor = if (isDark) Color(0xFF1E293B) else Color.White,
                    elevation = 2.dp,
                    borderWidth = 0.8.dp,
                    cornerRadius = 14.dp,
                    surfaceAlpha = if (isDark) 0.52f else 0.72f,
                    accentGlow = textColor
                )
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            LinkifiedText(
                text = fullText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = systemFontSizeSp.sp,
                    lineHeight = (systemFontSizeSp * 1.3f).sp,
                    fontWeight = FontWeight.Normal
                ),
                color = textColor,
                linkColor = MaterialTheme.colorScheme.primary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }

        InlineUrlImagePreviews(
            text = cleanBody,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .padding(top = 6.dp)
        )
    }
}

private fun formatFullDateTime(timestamp: Long): String {
    val sdf = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", java.util.Locale.getDefault())
    return "(${sdf.format(java.util.Date(timestamp))})"
}

@Composable
fun CallSignallingBubble(message: XmppMessage, textColor: Color) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isVideo = message.body.lowercase().contains("video")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(textColor.copy(alpha = 0.1f))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isVideo) Icons.Default.VideoCall else Icons.Default.Call,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = message.body,
            color = textColor,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = { /* Answer call */ }) {
            Text(strings.answerCallBtn, color = textColor)
        }
    }
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

private fun getSenderColor(nickname: String): Color {
    val palette = listOf(
        Color(0xFF0284C7),
        Color(0xFF0D9488),
        Color(0xFF8B5CF6),
        Color(0xFFD97706),
        Color(0xFFE11D48),
        Color(0xFF059669),
        Color(0xFF7C3AED),
        Color(0xFF2563EB)
    )
    val hash = kotlin.math.abs(nickname.hashCode())
    return palette[hash % palette.size]
}

@Composable
fun LocationMessageBubbleContent(message: XmppMessage, textColor: Color) {
    val context = LocalContext.current
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val body = message.body

    // Extract lat/lng coordinates (prioritize geo: or maps link so numbers in manual descriptions don't collide)
    val (lat, lng) = remember(body) {
        val geoRegex = "geo:(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)".toRegex(RegexOption.IGNORE_CASE)
        val mapsRegex = "q=(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)".toRegex(RegexOption.IGNORE_CASE)
        val fallbackRegex = "(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)".toRegex()
        val match = geoRegex.find(body) ?: mapsRegex.find(body) ?: fallbackRegex.find(body)
        if (match != null && match.groupValues.size >= 3) {
            val latitude = match.groupValues[1].toDoubleOrNull()
            val longitude = match.groupValues[2].toDoubleOrNull()
            if (latitude != null && longitude != null && latitude in -90.0..90.0 && longitude in -180.0..180.0) {
                Pair(latitude, longitude)
            } else Pair(-6.200000, 106.816666)
        } else Pair(-6.200000, 106.816666)
    }

    val (displayTitle, displayDescription) = remember(body) {
        val rawHeader = body
            .substringBefore("https://")
            .substringBefore("http://")
            .substringBefore("geo:")
            .replace("📍", "")
            .trim()
        val lines = rawHeader.lines().map { it.trim() }.filter { it.isNotBlank() }
        val title = lines.firstOrNull() ?: strings.currentLocationTitle
        val desc = if (lines.size > 1) lines.drop(1).joinToString("\n") else ""
        Pair(title, desc)
    }

    val openInMaps = {
        val labelEncoded = java.net.URLEncoder.encode(displayTitle, "UTF-8")
        val geoUrl = "geo:$lat,$lng?q=$lat,$lng($labelEncoded)"
        val webMapsUrl = "https://www.google.com/maps/search/?api=1&query=$lat,$lng"
        
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(geoUrl))
        val chooser = android.content.Intent.createChooser(intent, strings.chooseMapAppTitle)
        chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        
        try {
            context.startActivity(chooser)
        } catch (e: Exception) {
            try {
                val webIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(webMapsUrl))
                webIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(webIntent)
            } catch (e2: Exception) {
                Toast.makeText(context, strings.cannotOpenMapAppToast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { openInMaps() }
            .testTag("location_bubble_${message.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = strings.currentLocationTitle,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textColor
                )
                if (displayDescription.isNotBlank()) {
                    Text(
                        text = displayDescription,
                        fontSize = 13.sp,
                        color = textColor.copy(alpha = 0.92f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Text(
                    text = "${strings.coordinatesPrefix} %.5f, %.5f".format(Locale.getDefault(), lat, lng),
                    fontSize = 12.sp,
                    color = textColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Simple location link bubble as requested

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFEF4444).copy(alpha = 0.15f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { openInMaps() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.openInMapsBtn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }
        }
    }
}

@Composable
fun StaticMapPreview(lat: Double, lng: Double) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Map,
                contentDescription = strings.currentLocationTitle,
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "%.5f, %.5f".format(Locale.US, lat, lng),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun IncomingAvatar(
    message: XmppMessage,
    senderColor: Color,
    onClick: (XmppMessage) -> Unit,
    onLongClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 32.dp
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(senderColor.copy(alpha = 0.2f))
            .border(1.dp, senderColor, CircleShape)
            .combinedClickable(
                onClick = { onClick(message) },
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        val avatarBitmap = rememberAvatarBitmapByKey(message.avatarKey)
        if (avatarBitmap != null) {
            Image(
                bitmap = avatarBitmap,
                contentDescription = String.format(strings.avatarOfUserFormat, message.senderNickname),
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
        } else {
            Text(
                text = message.senderNickname.take(1).uppercase(Locale.getDefault()),
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = senderColor
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun OutgoingAvatar(
    message: XmppMessage,
    senderColor: Color,
    onClick: (XmppMessage) -> Unit,
    onLongClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 32.dp
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val resolvedAvatarKey = message.avatarKey.ifBlank { message.accountJid.ifBlank { message.senderJid } }
    val fallbackInitial = message.senderNickname.ifBlank { strings.meSenderLabel }
        .take(1)
        .uppercase(Locale.getDefault())
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(senderColor.copy(alpha = 0.2f))
            .border(1.dp, senderColor, CircleShape)
            .combinedClickable(
                onClick = { onClick(message) },
                onLongClick = onLongClick
            )
            .testTag("outgoing_avatar_${message.id}"),
        contentAlignment = Alignment.Center
    ) {
        val avatarBitmap = rememberAvatarBitmapByKey(resolvedAvatarKey)
        if (avatarBitmap != null) {
            Image(
                bitmap = avatarBitmap,
                contentDescription = strings.myAvatarDesc,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
        } else {
            Text(
                text = fallbackInitial,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = senderColor
            )
        }
    }
}

@Composable
fun VCardProfileDialog(
    message: XmppMessage,
    onDismiss: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val senderColor = getSenderColor(message.senderNickname)
    val avatarBitmap = rememberAvatarBitmapByKey(message.avatarKey)
    var showFullPhoto by remember { mutableStateOf(false) }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        accentGlow = senderColor,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(senderColor.copy(alpha = 0.2f))
                            .border(1.5.dp, senderColor, RoundedCornerShape(16.dp))
                            .clickable { if (avatarBitmap != null) showFullPhoto = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = "${strings.vcardPhotoDesc} ${message.senderNickname}",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = message.senderNickname.take(1).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                fontSize = 32.sp,
                                color = senderColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = message.senderNickname,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "@${message.senderNickname}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.jidXmppAddressLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(message.senderJid.ifBlank { strings.userFallbackLabel }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        },
        shape = RoundedCornerShape(20.dp)
    )

    if (showFullPhoto && avatarBitmap != null) {
        ClayAlertDialog(
            onDismissRequest = { showFullPhoto = false },
            accentGlow = senderColor,
            title = { Text("${strings.vcardPhotoDesc} ${message.senderNickname}") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = strings.vcardPhotoDesc,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullPhoto = false }) {
                    Text(strings.closePhotoBtn)
                }
            }
        )
    }
}



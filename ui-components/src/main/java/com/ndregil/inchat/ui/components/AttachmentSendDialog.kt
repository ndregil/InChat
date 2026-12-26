package com.ndregil.inchat.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.view.WindowManager
import android.webkit.MimeTypeMap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface
import com.ndregil.inchat.ui.util.appStringResource
import com.ndregil.inchat.util.MediaUrlUtils
import java.io.File
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.log10
import kotlin.math.pow

data class PendingAttachment(
    val uri: Uri,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val targetJid: String? = null
)

fun resolvePendingAttachment(
    context: Context,
    uri: Uri,
    fallbackName: String? = null,
    fallbackSize: Long = 0L,
    fallbackMime: String? = null,
    targetJid: String? = null
): PendingAttachment {
    var displayName: String? = null
    var queriedSize: Long = -1L

    try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    displayName = cursor.getString(nameIdx)
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    queriedSize = cursor.getLong(sizeIdx)
                }
            }
        }
    } catch (_: Exception) {
    }

    if (queriedSize <= 0L) {
        try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) queriedSize = afd.length
            }
        } catch (_: Exception) {
        }
    }

    if (queriedSize <= 0L && uri.scheme == "file") {
        uri.path?.let { path ->
            val f = File(path)
            if (f.exists() && f.length() > 0L) queriedSize = f.length()
        }
    }

    val rawName = displayName?.takeIf { it.isNotBlank() }
        ?: fallbackName?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "berkas_${System.currentTimeMillis()}"

    val resolverMime = try {
        context.contentResolver.getType(uri)?.takeIf { it.isNotBlank() && it != "*/*" }
    } catch (_: Exception) {
        null
    }

    val extFromName = rawName.substringAfterLast('.', "").takeIf {
        rawName.contains('.') && it.isNotBlank() && it.length <= 15
    }?.lowercase(Locale.ROOT)

    val extMime = extFromName?.let {
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(it)
    }

    val resolvedMime = fallbackMime?.takeIf { it.isNotBlank() && it != "*/*" }
        ?: resolverMime
        ?: extMime
        ?: "application/octet-stream"

    val finalName = if (extFromName == null && resolvedMime != "application/octet-stream") {
        val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime)
        if (!extFromMime.isNullOrBlank()) "$rawName.$extFromMime" else rawName
    } else {
        rawName
    }

    val finalSize = when {
        queriedSize > 0L -> queriedSize
        fallbackSize > 0L -> fallbackSize
        else -> 0L
    }

    return PendingAttachment(
        uri = uri,
        fileName = finalName,
        fileSize = finalSize,
        mimeType = resolvedMime,
        targetJid = targetJid
    )
}

@Composable
fun AttachmentSendDialog(
    attachment: PendingAttachment,
    initialDescription: String = "",
    onDismiss: () -> Unit,
    onConfirm: (description: String) -> Unit,
    allowJingleP2p: Boolean = false,
    onConfirmJingleP2p: (() -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var description by remember(attachment.uri) { mutableStateOf(initialDescription) }
    var useJingleP2p by remember(attachment.uri) { mutableStateOf(false) }
    var isDescriptionFocused by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val isVideo = remember(attachment) {
        attachment.mimeType.startsWith("video/", ignoreCase = true) ||
            MediaUrlUtils.isKnownVideoUrl(attachment.fileName, attachment.mimeType)
    }
    val isImage = remember(attachment, isVideo) {
        !isVideo && (
            attachment.mimeType.startsWith("image/", ignoreCase = true) ||
                MediaUrlUtils.isKnownImageUrl(attachment.fileName, attachment.mimeType)
            )
    }
    val extBadge = remember(attachment.fileName) {
        val ext = attachment.fileName.substringAfterLast('.', "")
        if (attachment.fileName.contains('.') && ext.isNotBlank() && ext.length <= 8) {
            ext.uppercase(Locale.ROOT)
        } else {
            "FILE"
        }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val compactPreviewForKeyboard = isImeVisible || isDescriptionFocused

    LaunchedEffect(isDescriptionFocused, isImeVisible) {
        if (isDescriptionFocused || isImeVisible) {
            delay(180)
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            (dialogView.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                @Suppress("DEPRECATION")
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(
                    horizontal = 16.dp,
                    vertical = if (compactPreviewForKeyboard) 4.dp else 12.dp
                ),
            contentAlignment = if (compactPreviewForKeyboard) Alignment.TopCenter else Alignment.Center
        ) {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .then(if (compactPreviewForKeyboard) Modifier.heightIn(max = 420.dp) else Modifier)
                    .claySurface(
                        shape = RoundedCornerShape(24.dp),
                        isDark = isDark,
                        tintColor = MaterialTheme.colorScheme.surface,
                        elevation = 12.dp,
                        borderWidth = 1.5.dp,
                        cornerRadius = 24.dp,
                        accentGlow = MaterialTheme.colorScheme.primary
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("attachment_send_dialog"),
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isImage -> Icons.Default.Image
                                    isVideo -> Icons.Default.Videocam
                                    else -> Icons.Default.AttachFile
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when {
                                    isImage -> strings.attachmentSendImageTitle
                                    isVideo -> appStringResource("send_video_title")
                                    else -> strings.attachmentSendFileTitle
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isImage) {
                            AsyncImage(
                                model = attachment.uri,
                                contentDescription = attachment.fileName,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(
                                        min = if (compactPreviewForKeyboard) 72.dp else 120.dp,
                                        max = if (compactPreviewForKeyboard) 100.dp else 220.dp
                                    )
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Crop
                            )
                        } else if (isVideo) {
                            PreviewVideoPlayer(
                                uri = attachment.uri,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (compactPreviewForKeyboard) 110.dp else 220.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                autoPlay = false
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clayCard(
                                    cornerRadius = 14.dp,
                                    tintColor = MaterialTheme.colorScheme.surfaceVariant,
                                    elevation = 4.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isImage || isVideo) {
                                        Icon(
                                            imageVector = if (isImage) Icons.Default.Image else Icons.Default.PlayCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = extBadge,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attachment.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val sizeLabel = if (attachment.fileSize > 0L) {
                                        formatAttachmentSize(attachment.fileSize)
                                    } else {
                                        strings.attachmentSizeOnUpload
                                    }
                                    Text(
                                        text = "$sizeLabel • ${attachment.mimeType}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(strings.attachmentDescOptionalLabel) },
                            placeholder = { Text(strings.attachmentDescPlaceholder) },
                            enabled = !useJingleP2p,
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { focusState ->
                                    isDescriptionFocused = focusState.isFocused
                                }
                                .testTag("attachment_description_input")
                        )

                        if (allowJingleP2p &&
                            onConfirmJingleP2p != null &&
                            (attachment.fileSize <= 0L || attachment.fileSize <= 25L * 1024L * 1024L)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { useJingleP2p = !useJingleP2p }
                                    .testTag("row_jingle_p2p_toggle")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = strings.sendViaJingleP2pOption,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = strings.sendViaJingleP2pHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = useJingleP2p,
                                        onCheckedChange = { useJingleP2p = it },
                                        modifier = Modifier.testTag("switch_jingle_p2p")
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_cancel_attachment")
                        ) {
                            Text(strings.cancel)
                        }
                        Button(
                            onClick = {
                                if (useJingleP2p && onConfirmJingleP2p != null) {
                                    onConfirmJingleP2p()
                                } else {
                                    onConfirm(description.trim())
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("btn_send_attachment")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.send)
                        }
                    }
                }
            }
        }
    }
}

private fun formatAttachmentSize(size: Long): String {
    if (size <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    return String.format(Locale.getDefault(), "%.1f %s", size / 1024.0.pow(digitGroups.toDouble()), units[digitGroups])
}

package com.ndregil.inchat.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.data.model.ThemePreferences
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ndregil.inchat.core.OmemoPlaceholderHelper
import com.ndregil.inchat.ui.util.appStringResource

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RoomItemCard(
    room: XmppRoom,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    roomAvatar: ByteArray? = null,
    themePrefs: ThemePreferences = LocalThemePreferences.current,
    showAccountBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val roomColor = try {
        Color(android.graphics.Color.parseColor(room.colorHex))
    } catch (e: Exception) {
        MaterialTheme.colorScheme.primary
    }

    val cardBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val cardBorder = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    )
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .testTag("room_item_${room.jid}"),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(if (isSelected) 1.5.dp else 1.dp, cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Room Avatar Icon with bitmap or initial
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(roomColor.copy(alpha = 0.2f))
                    .border(1.5.dp, roomColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = room.name.trimStart('#', ' ').take(2).uppercase(Locale.getDefault()),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = roomColor
                )

                val bitmap = remember(roomAvatar) {
                    if (roomAvatar != null && roomAvatar.isNotEmpty()) {
                        try {
                            BitmapFactory.decodeByteArray(roomAvatar, 0, roomAvatar.size)
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Avatar ${room.name}",
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else if (roomAvatar != null && roomAvatar.isNotEmpty()) {
                    val context = LocalContext.current
                    val bytesRequest = remember(roomAvatar) {
                        ImageRequest.Builder(context)
                            .data(roomAvatar)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = bytesRequest,
                        contentDescription = "Avatar ${room.name}",
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (room.isBookmarked) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = strings.favoriteDesc,
                            modifier = Modifier.size(13.dp),
                            tint = Color(0xFFFFD700)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    Text(
                        text = room.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = themePrefs.contactFontSizeSp.sp,
                        lineHeight = (themePrefs.contactFontSizeSp * 1.25f).sp,
                        fontWeight = if (room.unreadCount > 0 || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        color = if (themePrefs.isCustomThemeEnabled) {
                            try { Color(android.graphics.Color.parseColor(themePrefs.contactColorHex)) } catch (e: Exception) { Color.Unspecified }
                        } else {
                            Color.Unspecified
                        }
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    if (room.isGroupChat) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = strings.membersDesc,
                                modifier = Modifier.size(11.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${room.occupantCount}",
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = strings.privateMessageDesc,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    Text(
                        text = formatTime(room.lastMessageTime),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewText = if (
                        OmemoPlaceholderHelper.isOmemoDecryptFailedOrLegacyPlaceholder(
                            messageType = null,
                            body = room.lastMessageText
                        )
                    ) {
                        appStringResource("omemo_encrypted_message_placeholder")
                    } else {
                        room.lastMessageText.ifBlank { room.topic.ifBlank { strings.defaultMucTopic } }
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = (themePrefs.contactFontSizeSp - 2f).coerceAtLeast(10f).sp,
                        lineHeight = ((themePrefs.contactFontSizeSp - 2f).coerceAtLeast(10f) * 1.25f).sp,
                        color = if (room.unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (room.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text(
                                text = "${room.unreadCount}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                if (showAccountBadge && room.accountJid.isNotBlank()) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = String.format(strings.viaAccountPrefix, room.accountJid),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatTime(timestamp: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

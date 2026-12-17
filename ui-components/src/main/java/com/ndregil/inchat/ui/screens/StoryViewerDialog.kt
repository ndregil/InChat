package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.ContactStoryGroup
import com.ndregil.inchat.data.model.StoryMediaType
import com.ndregil.inchat.ui.components.StoryVideoPlayer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * WhatsApp-style Story Viewer with top timer progress bars, tapping left/right to navigate,
 * auto-progress after 5 seconds, reply button, and delete for own stories.
 */
@Composable
fun StoryViewerDialog(
    storyGroup: ContactStoryGroup,
    onDismiss: () -> Unit,
    onMarkViewed: (storyId: String) -> Unit,
    onDeleteStory: (storyId: String) -> Unit,
    onReplyClick: ((jid: String, name: String) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var currentIndex by remember { mutableIntStateOf(0) }
    val stories = storyGroup.stories
    val currentStory = stories.getOrNull(currentIndex) ?: stories.firstOrNull()

    // Mark current story as viewed
    LaunchedEffect(currentStory?.id) {
        currentStory?.let {
            if (!it.isViewed && !it.isMine) {
                onMarkViewed(it.id)
            }
        }
    }

    // Auto-advance timer (5 seconds per photo/text story; video stories advance on completion)
    var progress by remember(currentIndex) { mutableFloatStateOf(0f) }
    var isViewersSheetOpen by remember { mutableStateOf(false) }
    val isPaused = isViewersSheetOpen
    val isVideoStory = currentStory?.mediaType == StoryMediaType.VIDEO && !currentStory.mediaUrl.isNullOrBlank()

    LaunchedEffect(currentIndex, isPaused, isVideoStory) {
        if (!isPaused && !isVideoStory) {
            val totalSteps = 100
            for (step in 1..totalSteps) {
                delay(50) // 50ms * 100 = 5000ms = 5 seconds
                progress = step / 100f
            }
            if (currentIndex < stories.size - 1) {
                currentIndex++
            } else {
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            if (currentStory == null) {
                onDismiss()
                return@Surface
            }

            val storyBgColor = remember(currentStory.backgroundColorHex) {
                try {
                    Color(android.graphics.Color.parseColor(currentStory.backgroundColorHex))
                } catch (_: Exception) {
                    Color(0xFF0284C7)
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                // Story Content View: Video, Image, or Text
                val currentMediaUrl = currentStory.mediaUrl
                if (currentStory.mediaType == StoryMediaType.VIDEO && currentMediaUrl != null) {
                    StoryVideoPlayer(
                        mediaSource = currentMediaUrl,
                        isPaused = isPaused,
                        onProgressUpdate = { progress = it },
                        onVideoCompleted = {
                            if (currentIndex < stories.size - 1) {
                                currentIndex++
                                progress = 0f
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (currentStory.mediaType == StoryMediaType.IMAGE && currentMediaUrl != null) {
                    AsyncImage(
                        model = currentMediaUrl,
                        contentDescription = "Foto Status",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    // Full Screen Text Story
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(storyBgColor)
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = currentStory.text,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        )
                    }
                }

                // Invisible touch zones for previous / next navigation
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable {
                                if (currentIndex > 0) {
                                    currentIndex--
                                    progress = 0f
                                }
                            }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable {
                                if (currentIndex < stories.size - 1) {
                                    currentIndex++
                                    progress = 0f
                                } else {
                                    onDismiss()
                                }
                            }
                    )
                }

                // Top Header Overlay: Segmented Progress Bars & User Info
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Progress segments
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        stories.indices.forEach { idx ->
                            val segProgress = when {
                                idx < currentIndex -> 1f
                                idx == currentIndex -> progress
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.35f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(segProgress)
                                        .height(3.dp)
                                        .background(Color.White)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Contact Header: Back button, Avatar, Name, Time, and Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = Color.White)
                        }

                        // Avatar
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            val groupAvatarBytes = storyGroup.avatar
                            if (groupAvatarBytes != null) {
                                val bmp = remember(groupAvatarBytes) {
                                    BitmapFactory.decodeByteArray(groupAvatarBytes, 0, groupAvatarBytes.size)
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = storyGroup.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    StoryViewerDefaultAvatar(name = storyGroup.name)
                                }
                            } else {
                                StoryViewerDefaultAvatar(name = storyGroup.name)
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = storyGroup.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val timeLabel = formatStoryViewerTime(currentStory.timestamp)
                            val ownAccountLabel = if (currentStory.isMine) {
                                currentStory.accountJid.ifBlank { currentStory.senderJid }
                                    .trim()
                                    .substringBefore("/")
                                    .takeIf { it.isNotBlank() }
                            } else null
                            Text(
                                text = if (ownAccountLabel != null) "$timeLabel • $ownAccountLabel" else timeLabel,
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // If it's my story: Delete button
                        if (currentStory.isMine) {
                            IconButton(
                                onClick = {
                                    onDeleteStory(currentStory.id)
                                    if (stories.size <= 1) {
                                        onDismiss()
                                    } else {
                                        if (currentIndex >= stories.size - 1) {
                                            currentIndex = stories.size - 2
                                        }
                                        progress = 0f
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = strings.deleteStatus, tint = Color.White)
                            }
                        }
                    }
                }

                // Bottom Section: Optional Photo Caption stacked cleanly ABOVE Viewers / Reply bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if ((currentStory.mediaType == StoryMediaType.IMAGE || currentStory.mediaType == StoryMediaType.VIDEO) && currentStory.text.isNotBlank()) {
                        Text(
                            text = currentStory.text,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (currentStory.isMine) {
                        // Interactive viewer count bar ("Dilihat oleh X orang")
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable { isViewersSheetOpen = true }
                                .testTag("btn_story_viewers_bar")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = strings.viewedByLabel,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${strings.viewedByLabel} ${currentStory.viewers.size} ${strings.viewersUnit}",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else if (onReplyClick != null) {
                        Button(
                            onClick = { onReplyClick(storyGroup.jid, storyGroup.name) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Black.copy(alpha = 0.65f),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${strings.replyStatusTo} ${storyGroup.name}", fontSize = 13.sp)
                        }
                    }
                }

                // Expandable Viewers List Sheet inside the Story Viewer
                if (isViewersSheetOpen && currentStory.isMine) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { isViewersSheetOpen = false }
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .clickable(enabled = false) {},
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 20.dp, vertical = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Visibility,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${strings.viewedByLabel} ${currentStory.viewers.size} ${strings.viewersUnit}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(onClick = { isViewersSheetOpen = false }) {
                                        Icon(Icons.Default.Close, contentDescription = strings.close)
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                                if (currentStory.viewers.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Belum ada yang melihat status ini.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(260.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(currentStory.viewers.distinctBy { it.viewerJid }, key = { it.viewerJid }) { viewer ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val viewerBmp = remember(viewer.viewerAvatar) {
                                                        viewer.viewerAvatar?.takeIf { it.isNotEmpty() }?.let {
                                                            try {
                                                                BitmapFactory.decodeByteArray(it, 0, it.size)
                                                            } catch (_: Exception) {
                                                                null
                                                            }
                                                        }
                                                    }
                                                    if (viewerBmp != null) {
                                                        Image(
                                                            bitmap = viewerBmp.asImageBitmap(),
                                                            contentDescription = viewer.viewerName,
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    } else {
                                                        StoryViewerDefaultAvatar(name = viewer.viewerName)
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = viewer.viewerName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = viewer.viewerJid,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = formatStoryViewerTime(viewer.viewedAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }
    }
}

@Composable
private fun StoryViewerDefaultAvatar(name: String) {
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun formatStoryViewerTime(timestamp: Long): String {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val now = System.currentTimeMillis()
    val diff = now - timestamp
    val minutes = diff / (60 * 1000)
    val hours = diff / (60 * 60 * 1000)

    return when {
        minutes < 1 -> strings.justNow
        minutes < 60 -> "$minutes ${strings.minutesAgoSuffix}"
        hours < 24 -> "$hours ${strings.hoursAgoSuffix}"
        else -> SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
}

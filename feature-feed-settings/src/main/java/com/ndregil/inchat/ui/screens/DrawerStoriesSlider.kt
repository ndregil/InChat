package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.ContactStoryGroup
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.StoryMediaType
import com.ndregil.inchat.data.model.UserStory
import com.ndregil.inchat.ui.components.VideoFrameThumbnail
import java.util.Locale

@Composable
fun DrawerStoriesSlider(
    stories: List<UserStory>,
    rosterContacts: List<RosterContact>,
    ownJids: Set<String>,
    myJid: String,
    myName: String,
    myAvatar: ByteArray?,
    onAddStory: () -> Unit,
    onOpenStoryGroup: (ContactStoryGroup) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current

    val myStories = remember(stories, ownJids) {
        stories.filter {
            val clean = it.senderJid.trim().substringBefore("/").lowercase()
            it.isMine || ownJids.contains(clean)
        }
            .sortedByDescending { it.isMine }
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
    }

    val contactStoryGroups = remember(stories, rosterContacts, ownJids) {
        stories.filter {
            val clean = it.senderJid.trim().substringBefore("/").lowercase()
            !it.isMine && !ownJids.contains(clean)
        }
            .groupBy { it.senderJid.trim().substringBefore("/").lowercase() }
            .map { (jid, list) ->
                val contact = rosterContacts.find {
                    it.jid.trim().substringBefore("/").equals(jid, ignoreCase = true)
                }
                val name = contact?.displayName?.takeIf { it.isNotBlank() }
                    ?: list.firstOrNull()?.senderName?.ifBlank { jid.substringBefore("@") }
                    ?: jid.substringBefore("@")
                ContactStoryGroup(
                    jid = jid,
                    name = name,
                    avatar = contact?.avatar ?: list.firstOrNull()?.senderAvatar,
                    stories = list.sortedBy { it.timestamp }
                )
            }
            .sortedByDescending { it.lastUpdated }
    }

    val myStoryGroup = remember(myStories, myJid, myAvatar, strings.myStatus) {
        if (myStories.isEmpty()) null
        else ContactStoryGroup(
            jid = myJid,
            name = strings.myStatus,
            avatar = myAvatar,
            stories = myStories
        )
    }

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .testTag("drawer_stories_slider"),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "drawer_story_add") {
            DrawerAddStoryCard(
                label = strings.addStatusDesc,
                contentDesc = strings.addStatusDesc,
                onClick = onAddStory
            )
        }

        if (myStoryGroup != null) {
            item(key = "drawer_story_mine") {
                DrawerPortraitStoryCard(
                    story = myStories.first(),
                    label = strings.myStatus,
                    avatarBytes = myAvatar,
                    avatarInitialName = myName.ifBlank { myJid },
                    storyCount = myStories.size,
                    isHighlighted = true,
                    onClick = { onOpenStoryGroup(myStoryGroup) },
                    modifier = Modifier.testTag("drawer_story_my_card")
                )
            }
        }

        items(contactStoryGroups.distinctBy { it.jid }, key = { "drawer_story_${it.jid}" }) { group ->
            val previewStory = group.stories.lastOrNull() ?: group.stories.first()
            DrawerPortraitStoryCard(
                story = previewStory,
                label = group.name,
                avatarBytes = group.avatar,
                avatarInitialName = group.name,
                storyCount = group.stories.size,
                isHighlighted = group.hasUnseen,
                onClick = { onOpenStoryGroup(group) },
                modifier = Modifier.testTag("drawer_story_contact_${group.jid}")
            )
        }
    }
}

@Composable
private fun DrawerAddStoryCard(
    label: String,
    contentDesc: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(68.dp)
            .height(102.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("drawer_story_add_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    )
                )
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = contentDesc,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                ),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DrawerPortraitStoryCard(
    story: UserStory,
    label: String,
    avatarBytes: ByteArray?,
    avatarInitialName: String,
    storyCount: Int,
    isHighlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarBitmap = remember(avatarBytes) {
        if (avatarBytes != null && avatarBytes.isNotEmpty()) {
            runCatching { BitmapFactory.decodeByteArray(avatarBytes, 0, avatarBytes.size) }.getOrNull()
        } else null
    }
    val defaultBg = MaterialTheme.colorScheme.primary
    val textBgColor = remember(story.backgroundColorHex, defaultBg) {
        runCatching { Color(android.graphics.Color.parseColor(story.backgroundColorHex)) }
            .getOrElse { defaultBg }
    }
    val borderColor = if (isHighlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .width(68.dp)
            .height(102.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Story media background preview
            when {
                story.mediaType == StoryMediaType.IMAGE && !story.mediaUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = story.mediaUrl,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                story.mediaType == StoryMediaType.VIDEO && !story.mediaUrl.isNullOrBlank() -> {
                    VideoFrameThumbnail(
                        source = story.mediaUrl,
                        modifier = Modifier.fillMaxSize(),
                        showPlayBadge = true,
                        badgeSize = 20.dp
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        textBgColor,
                                        textBgColor.copy(alpha = 0.82f)
                                    )
                                )
                            )
                            .padding(horizontal = 5.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = story.text.ifBlank { label },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 11.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom dark scrim for legible author name
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )

            // Top-left avatar badge with story ring
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = if (isHighlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                        shape = CircleShape
                    )
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = avatarInitialName.trim().take(1).uppercase(Locale.getDefault()).ifBlank { "?" },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Subtle count badge when multiple stories exist
            if (storyCount > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$storyCount",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            // Bottom label
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                ),
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )
        }
    }
}

package com.ndregil.inchat.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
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
import com.ndregil.inchat.ui.theme.claySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Arrays
import java.util.Locale

private data class DrawerOwnStoryEntry(
    val key: String,
    val accountJid: String,
    val label: String,
    val avatar: ByteArray?,
    val group: ContactStoryGroup
)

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
    modifier: Modifier = Modifier,
    accountAvatars: Map<String, ByteArray?> = emptyMap(),
    onOpenStoryTarget: ((jid: String, isMine: Boolean, accountJid: String) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current

    val ownStoryEntries = remember(stories, ownJids, myJid, myAvatar, accountAvatars, strings.myStatus) {
        val normalizedMyJid = myJid.trim().substringBefore("/").lowercase(Locale.ROOT)
        val ownStories = stories.filter {
            val clean = it.senderJid.trim().substringBefore("/").lowercase(Locale.ROOT)
            it.isMine || ownJids.contains(clean)
        }
            .sortedByDescending { it.isMine }
            .distinctBy { it.id }

        val groupedByAccount = ownStories.groupBy { story ->
            story.accountJid.trim().substringBefore("/").lowercase(Locale.ROOT)
                .ifBlank {
                    story.senderJid.trim().substringBefore("/").lowercase(Locale.ROOT)
                        .ifBlank { normalizedMyJid }
                }
        }

        val showAccountSuffix = groupedByAccount.size > 1
        groupedByAccount.entries.mapNotNull { (acctJid, list) ->
            val ordered = list.sortedBy { it.timestamp }
            if (ordered.isEmpty()) return@mapNotNull null
            val resolvedAvatar = accountAvatars[acctJid]
                ?: if (acctJid == normalizedMyJid) myAvatar else ordered.lastOrNull()?.senderAvatar
            val label = if (showAccountSuffix && acctJid.isNotBlank()) {
                acctJid.substringBefore("@")
            } else {
                strings.myStatus
            }
            val group = ContactStoryGroup(
                jid = acctJid.ifBlank { normalizedMyJid },
                name = label,
                avatar = resolvedAvatar,
                stories = ordered
            )
            DrawerOwnStoryEntry(
                key = acctJid.ifBlank { "default" },
                accountJid = acctJid,
                label = label,
                avatar = resolvedAvatar,
                group = group
            )
        }.sortedByDescending { entry ->
            if (entry.accountJid == normalizedMyJid) Long.MAX_VALUE else entry.group.lastUpdated
        }
    }

    val contactStoryGroups = remember(stories, rosterContacts, ownJids) {
        stories.filter {
            val clean = it.senderJid.trim().substringBefore("/").lowercase(Locale.ROOT)
            !it.isMine && !ownJids.contains(clean)
        }
            .groupBy { it.senderJid.trim().substringBefore("/").lowercase(Locale.ROOT) }
            .mapNotNull { (jid, list) ->
                val ordered = list.sortedBy { it.timestamp }
                if (ordered.isEmpty()) return@mapNotNull null
                val contact = rosterContacts.find {
                    it.jid.trim().substringBefore("/").equals(jid, ignoreCase = true)
                }
                val name = contact?.displayName?.takeIf { it.isNotBlank() }
                    ?: ordered.lastOrNull()?.senderName?.ifBlank { jid.substringBefore("@") }
                    ?: jid.substringBefore("@")
                ContactStoryGroup(
                    jid = jid,
                    name = name,
                    avatar = contact?.avatar ?: ordered.lastOrNull()?.senderAvatar,
                    stories = ordered
                )
            }
            .sortedByDescending { it.lastUpdated }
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

        items(ownStoryEntries, key = { "drawer_story_mine_${it.key}" }) { entry ->
            val previewStory = entry.group.stories.lastOrNull() ?: return@items
            DrawerPortraitStoryCard(
                story = previewStory,
                label = entry.label,
                avatarBytes = entry.avatar,
                avatarInitialName = entry.accountJid.substringBefore("@").ifBlank { myName.ifBlank { myJid } },
                storyCount = entry.group.stories.size,
                isHighlighted = false,
                isOwn = true,
                onClick = {
                    if (onOpenStoryTarget != null) {
                        onOpenStoryTarget(entry.group.jid, true, entry.accountJid)
                    } else {
                        onOpenStoryGroup(entry.group)
                    }
                },
                modifier = Modifier.testTag(
                    if (ownStoryEntries.size == 1) "drawer_story_my_card"
                    else "drawer_story_my_card_${entry.key}"
                )
            )
        }

        items(contactStoryGroups.distinctBy { it.jid }, key = { "drawer_story_${it.jid}" }) { group ->
            val previewStory = group.stories.lastOrNull() ?: return@items
            val latestAccountJid = previewStory.accountJid.trim().substringBefore("/").lowercase(Locale.ROOT)
            DrawerPortraitStoryCard(
                story = previewStory,
                label = group.name,
                avatarBytes = group.avatar,
                avatarInitialName = group.name,
                storyCount = group.stories.size,
                isHighlighted = group.hasUnseen,
                isOwn = false,
                onClick = {
                    if (onOpenStoryTarget != null) {
                        onOpenStoryTarget(group.jid, false, latestAccountJid)
                    } else {
                        onOpenStoryGroup(group)
                    }
                },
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
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier
            .width(68.dp)
            .heightIn(min = 102.dp)
            .claySurface(
                shape = RoundedCornerShape(14.dp),
                isDark = isDark,
                tintColor = MaterialTheme.colorScheme.primaryContainer,
                elevation = 5.dp,
                borderWidth = 1.2.dp,
                cornerRadius = 14.dp,
                accentGlow = MaterialTheme.colorScheme.primary
            )
            .clickable(onClick = onClick)
            .testTag("drawer_story_add_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 102.dp)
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
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 11.sp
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
    isOwn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarKey = remember(avatarBytes) {
        avatarBytes?.takeIf { it.isNotEmpty() }?.let { Arrays.hashCode(it) }
    }
    val avatarBitmap by produceState<Bitmap?>(initialValue = null, key1 = avatarKey) {
        val bytes = avatarBytes
        value = if (bytes == null || bytes.isEmpty()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                decodeDownsampledAvatar(bytes, targetSizePx = 64)
            }
        }
    }

    val defaultBg = MaterialTheme.colorScheme.primary
    val textBgColor = remember(story.backgroundColorHex, defaultBg) {
        runCatching { Color(android.graphics.Color.parseColor(story.backgroundColorHex)) }
            .getOrElse { defaultBg }
    }
    val isTextStory = !(
        (story.mediaType == StoryMediaType.IMAGE || story.mediaType == StoryMediaType.VIDEO) &&
            !story.mediaUrl.isNullOrBlank()
        )
    val isLightTextBg = isTextStory && textBgColor.luminance() > 0.55f
    val previewTextColor = if (isLightTextBg) Color(0xFF111827) else Color.White

    val borderColor = when {
        isHighlighted -> MaterialTheme.colorScheme.primary
        isOwn -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
    }
    val borderWidth = if (isHighlighted) 2.dp else 1.25.dp
    val avatarRingColor = when {
        isHighlighted -> MaterialTheme.colorScheme.primary
        isOwn -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
            .width(68.dp)
            .height(102.dp)
            .claySurface(
                shape = RoundedCornerShape(14.dp),
                isDark = isDark,
                tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                elevation = if (isHighlighted) 7.dp else 4.dp,
                borderWidth = if (isHighlighted) 1.6.dp else 1.1.dp,
                cornerRadius = 14.dp,
                accentGlow = if (isHighlighted || isOwn) MaterialTheme.colorScheme.primary else null,
                isSelected = isHighlighted
            )
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                        badgeSize = 14.dp,
                        maxThumbSizePx = 256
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
                                        textBgColor.copy(alpha = 0.86f)
                                    )
                                )
                            )
                            .padding(start = 6.dp, end = 6.dp, top = 28.dp, bottom = 30.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = story.text.ifBlank { label },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                lineHeight = 11.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = previewTextColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom scrim sized to avoid covering text story body
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(if (isTextStory) 0.34f else 0.42f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isTextStory) 0.52f else 0.72f)
                            )
                        )
                    )
            )

            // Top-left avatar badge with theme-aware story ring
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.5.dp,
                        color = avatarRingColor,
                        shape = CircleShape
                    )
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                val bmp = avatarBitmap
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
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

            if (storyCount > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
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

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 11.sp
                ),
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
            )
        }
    }
}

private fun decodeDownsampledAvatar(bytes: ByteArray, targetSizePx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val outWidth = bounds.outWidth
        val outHeight = bounds.outHeight
        if (outWidth <= 0 || outHeight <= 0) return@runCatching null
        var inSampleSize = 1
        while ((outHeight / inSampleSize) / 2 >= targetSizePx && (outWidth / inSampleSize) / 2 >= targetSizePx) {
            inSampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()
}

package com.ndregil.inchat.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ndregil.inchat.ui.theme.clayCard
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ndregil.inchat.ui.util.appStringResource
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.ContactStoryGroup
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.StoryMediaType
import com.ndregil.inchat.data.model.UserStory
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.PreviewVideoPlayer
import com.ndregil.inchat.ui.components.StoryVideoPlayer
import com.ndregil.inchat.ui.components.VideoFrameThumbnail
import com.ndregil.inchat.ui.components.isVideoUri
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * WhatsApp-style Stories / Status Tab screen.
 * Shows "Status Saya" at the top with options to create text or photo story,
 * followed by "Pembaruan Terkini" (unviewed updates from contacts) and
 * "Pembaruan yang Dilihat" (already viewed updates).
 */
@Composable
fun StoriesTabContent(
    stories: List<UserStory>,
    contacts: List<RosterContact>,
    myAvatar: ByteArray?,
    myNickname: String,
    myJid: String,
    ownJids: Set<String> = emptySet(),
    onPublishStory: (text: String, mediaUri: Uri?, bgColor: String) -> Unit,
    onDeleteStory: (storyId: String) -> Unit,
    onMarkViewed: (storyId: String) -> Unit,
    onStartDirectChat: ((jid: String, name: String) -> Unit)? = null,
    onStartDirectChatWithAccount: ((jid: String, name: String, accountJid: String?) -> Unit)? = null,
    onOpenTextComposer: (() -> Unit)? = null,
    onOpenMediaComposer: ((Uri) -> Unit)? = null,
    isPublishing: Boolean = false,
    paddingValues: PaddingValues = PaddingValues(0.dp)
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    var showCreateTextDialog by remember { mutableStateOf(false) }
    var selectedMediaUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateMediaDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCameraPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraVideoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraAction by rememberSaveable { mutableStateOf("PHOTO") }
    var showMediaSourceMenu by remember { mutableStateOf(false) }
    var viewingGroupTarget by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }

    val selectedMediaUri = remember(selectedMediaUriString) {
        selectedMediaUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
    }

    val openTextEditor: () -> Unit = {
        if (onOpenTextComposer != null) {
            onOpenTextComposer()
        } else {
            showCreateTextDialog = true
        }
    }

    val openMediaEditor: (Uri) -> Unit = { uri ->
        if (onOpenMediaComposer != null) {
            onOpenMediaComposer(uri)
        } else {
            selectedMediaUriString = uri.toString()
            showCreateMediaDialog = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            openMediaEditor(uri)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val filePath = pendingCameraPhotoPath
        pendingCameraPhotoPath = null
        val capturedFile = filePath?.let { File(it) }
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            val contentUri = try {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    capturedFile
                )
            } catch (_: Exception) {
                Uri.fromFile(capturedFile)
            }
            openMediaEditor(contentUri)
        } else {
            if (capturedFile != null && capturedFile.exists() && capturedFile.length() == 0L) {
                runCatching { capturedFile.delete() }
            }
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success: Boolean ->
        val filePath = pendingCameraVideoPath
        pendingCameraVideoPath = null
        val capturedFile = filePath?.let { File(it) }
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            val contentUri = try {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    capturedFile
                )
            } catch (_: Exception) {
                Uri.fromFile(capturedFile)
            }
            openMediaEditor(contentUri)
        } else {
            if (capturedFile != null && capturedFile.exists() && capturedFile.length() == 0L) {
                runCatching { capturedFile.delete() }
            }
        }
    }

    fun launchCameraCapture() {
        try {
            val photoFile = File(context.cacheDir, "story_cam_${System.currentTimeMillis()}.jpg")
            val photoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingCameraPhotoPath = photoFile.absolutePath
            takePictureLauncher.launch(photoUri)
        } catch (_: Exception) {
            pendingCameraPhotoPath?.let { path -> runCatching { File(path).delete() } }
            pendingCameraPhotoPath = null
            Toast.makeText(context, strings.cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }

    fun launchVideoCameraCapture() {
        try {
            val videoFile = File(context.cacheDir, "story_vid_${System.currentTimeMillis()}.mp4")
            val videoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )
            pendingCameraVideoPath = videoFile.absolutePath
            captureVideoLauncher.launch(videoUri)
        } catch (_: Exception) {
            pendingCameraVideoPath?.let { path -> runCatching { File(path).delete() } }
            pendingCameraVideoPath = null
            Toast.makeText(context, strings.cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            if (pendingCameraAction == "VIDEO") {
                launchVideoCameraCapture()
            } else {
                launchCameraCapture()
            }
        } else {
            Toast.makeText(context, strings.cameraPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }

    val effectiveOwnJids = remember(ownJids, myJid) {
        val cleanMy = myJid.trim().substringBefore("/").lowercase()
        if (cleanMy.isNotBlank()) ownJids + cleanMy else ownJids
    }

    // Separate my stories from contacts' stories
    val myStories = remember(stories, effectiveOwnJids) {
        stories.filter {
            val cleanSender = it.senderJid.trim().substringBefore("/").lowercase()
            it.isMine || effectiveOwnJids.contains(cleanSender)
        }
            .sortedByDescending { it.isMine }
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
    }

    val totalMyUniqueViewers = remember(myStories) {
        myStories.flatMap { it.viewers }
            .distinctBy { it.viewerJid.trim().substringBefore("/").lowercase() }
            .size
    }

    // Group contacts stories by (accountJid, bareSenderJid)
    val contactStoryGroups = remember(stories, contacts, effectiveOwnJids) {
        val nonMyStories = stories.filter {
            val cleanSender = it.senderJid.trim().substringBefore("/").lowercase()
            !it.isMine && !effectiveOwnJids.contains(cleanSender)
        }
        val grouped = nonMyStories.groupBy { story ->
            val acctKey = story.accountJid.trim().substringBefore("/").lowercase()
            val bareSender = story.senderJid.trim().substringBefore("/").lowercase()
            acctKey to bareSender
        }
        grouped.map { (key, storyList) ->
            val (acctKey, bareSender) = key
            val contact = contacts.find {
                (acctKey.isBlank() || it.accountJid.trim().substringBefore("/").equals(acctKey, ignoreCase = true)) &&
                    it.jid.trim().substringBefore("/").equals(bareSender, ignoreCase = true)
            }
            val name = contact?.displayName ?: storyList.lastOrNull()?.senderName ?: bareSender.substringBefore("@")
            val avatar = contact?.avatar ?: storyList.lastOrNull()?.senderAvatar
            ContactStoryGroup(
                jid = bareSender,
                name = name,
                avatar = avatar,
                stories = storyList.sortedBy { it.timestamp },
                accountJid = acctKey
            )
        }.sortedByDescending { it.lastUpdated }
    }

    val activeViewingGroup = remember(viewingGroupTarget, myStories, contactStoryGroups, myAvatar, myJid, strings.myStatus) {
        val target = viewingGroupTarget ?: return@remember null
        if (target.third) {
            if (myStories.isEmpty()) null
            else ContactStoryGroup(
                jid = myJid,
                name = strings.myStatus,
                avatar = myAvatar,
                stories = myStories,
                accountJid = myJid.trim().substringBefore("/").lowercase()
            )
        } else {
            contactStoryGroups.find {
                it.accountJid.equals(target.first, ignoreCase = true) &&
                    it.jid.trim().substringBefore("/").equals(target.second, ignoreCase = true)
            }
        }
    }

    val recentUpdates = remember(contactStoryGroups) {
        contactStoryGroups.filter { it.hasUnseen }
    }

    val viewedUpdates = remember(contactStoryGroups) {
        contactStoryGroups.filter { !it.hasUnseen }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Section: Status Saya (My Status)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 18.dp, elevation = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar with ring or + icon
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clickable {
                                    if (myStories.isNotEmpty()) {
                                        viewingGroupTarget = Triple(myJid.trim().substringBefore("/").lowercase(), myJid, true)
                                    } else {
                                        openTextEditor()
                                    }
                                }
                        ) {
                            val latestStory = myStories.firstOrNull()
                            if (latestStory != null) {
                                // Show story thumbnail as requested by user
                                StoryThumbnail(
                                    story = latestStory,
                                    modifier = Modifier.then(
                                        if (myStories.isNotEmpty()) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                        else Modifier
                                    )
                                )
                            } else {
                                // No stories: Show normal avatar
                                if (myAvatar != null) {
                                    val bmp = remember(myAvatar) {
                                        BitmapFactory.decodeByteArray(myAvatar, 0, myAvatar.size)
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = strings.myAvatarDesc,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        DefaultAvatar(name = myNickname, hasStories = false)
                                    }
                                } else {
                                    DefaultAvatar(name = myNickname, hasStories = false)
                                }
                            }

                            // Green '+' badge if no stories or to add more
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = strings.addStatusDesc,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (myStories.isNotEmpty()) {
                                        viewingGroupTarget = Triple(myJid.trim().substringBefore("/").lowercase(), myJid, true)
                                    } else {
                                        openTextEditor()
                                    }
                                }
                        ) {
                            Text(
                                text = strings.myStatus,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            if (myStories.isNotEmpty()) {
                                val count = myStories.size
                                val timeStr = formatStoryTime(myStories.first().timestamp)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "$count • $timeStr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        modifier = Modifier.testTag("badge_my_story_viewers")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Visibility,
                                                contentDescription = strings.viewedByLabel,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "$totalMyUniqueViewers",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = strings.tapToAddStatus,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Section: Pembaruan Terkini (Recent Updates)
            if (recentUpdates.isNotEmpty()) {
                item {
                    Text(
                        text = strings.recentUpdates,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                    )
                }

                items(
                    items = recentUpdates.distinctBy { "${it.accountJid.lowercase()}|${it.jid.lowercase()}" },
                    key = { "${it.accountJid.lowercase()}|${it.jid.lowercase()}" }
                ) { group ->
                    ContactStoryRowItem(
                        group = group,
                        showAccountBadge = effectiveOwnJids.size > 1 && group.accountJid.isNotBlank(),
                        onClick = { viewingGroupTarget = Triple(group.accountJid, group.jid, false) }
                    )
                }
            }

            // Section: Pembaruan yang Dilihat (Viewed Updates)
            if (viewedUpdates.isNotEmpty()) {
                item {
                    Text(
                        text = strings.viewedUpdates,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                    )
                }

                items(
                    items = viewedUpdates.distinctBy { "${it.accountJid.lowercase()}|${it.jid.lowercase()}" },
                    key = { "${it.accountJid.lowercase()}|${it.jid.lowercase()}" }
                ) { group ->
                    ContactStoryRowItem(
                        group = group,
                        showAccountBadge = effectiveOwnJids.size > 1 && group.accountJid.isNotBlank(),
                        onClick = { viewingGroupTarget = Triple(group.accountJid, group.jid, false) }
                    )
                }
            }

            // Empty State when no stories at all
            if (contactStoryGroups.isEmpty() && myStories.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Text(
                                text = strings.noStoriesYet,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.noStoriesDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = openTextEditor,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.createFirstStory)
                            }
                        }
                    }
                }
            }
        }

        // Floating action buttons for creating Text Story (Pencil) and Camera/Gallery Story
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmallFloatingActionButton(
                onClick = openTextEditor,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_add_text_story")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = strings.writeStatusAction,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box {
                FloatingActionButton(
                    onClick = { showMediaSourceMenu = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                    modifier = Modifier.testTag("btn_add_image_story")
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = strings.sendPhotoStatusAction
                    )
                }

                DropdownMenu(
                    expanded = showMediaSourceMenu,
                    onDismissRequest = { showMediaSourceMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.takePhotoCamera) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.testTag("menu_story_camera"),
                        onClick = {
                            showMediaSourceMenu = false
                            pendingCameraAction = "PHOTO"
                            val hasCamPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCamPerm) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(appStringResource("record_video_camera")) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.testTag("menu_story_video_camera"),
                        onClick = {
                            showMediaSourceMenu = false
                            pendingCameraAction = "VIDEO"
                            val hasCamPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCamPerm) {
                                launchVideoCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.chooseFromGallery) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.testTag("menu_story_gallery"),
                        onClick = {
                            showMediaSourceMenu = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(appStringResource("choose_video_gallery")) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        modifier = Modifier.testTag("menu_story_video_gallery"),
                        onClick = {
                            showMediaSourceMenu = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    )
                }
            }
        }
    }

    // Modal Dialog: Create Text Story
    if (showCreateTextDialog) {
        CreateTextStoryDialog(
            onDismiss = { showCreateTextDialog = false },
            onPublish = { text, bgColor ->
                onPublishStory(text, null, bgColor)
                showCreateTextDialog = false
            },
            isPublishing = isPublishing
        )
    }

    // Modal Dialog: Create Media Story with Caption
    if (showCreateMediaDialog && selectedMediaUri != null) {
        val targetMediaUri = selectedMediaUri
        CreateMediaStoryDialog(
            imageUri = targetMediaUri,
            onDismiss = {
                showCreateMediaDialog = false
                selectedMediaUriString = null
            },
            onPublish = { caption ->
                showCreateMediaDialog = false
                selectedMediaUriString = null
                onPublishStory(caption, targetMediaUri, "#0284C7")
            },
            isPublishing = isPublishing
        )
    }

    // Full-screen Story Viewer (WhatsApp style with animated progress bars)
    if (activeViewingGroup != null) {
        StoryViewerDialog(
            storyGroup = activeViewingGroup,
            onDismiss = { viewingGroupTarget = null },
            onMarkViewed = onMarkViewed,
            onDeleteStory = onDeleteStory,
            onReplyClick = { jid, name ->
                val replyAcct = activeViewingGroup.accountJid
                    .ifBlank { activeViewingGroup.stories.lastOrNull()?.accountJid.orEmpty() }
                    .ifBlank { null }
                viewingGroupTarget = null
                if (onStartDirectChatWithAccount != null) {
                    onStartDirectChatWithAccount(jid, name, replyAcct)
                } else {
                    onStartDirectChat?.invoke(jid, name)
                }
            }
        )
    }
}

@Composable
fun ContactStoryRowItem(
    group: ContactStoryGroup,
    showAccountBadge: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Story ring circle
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .border(
                    width = 2.5.dp,
                    color = if (group.hasUnseen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            val groupAvatar = group.avatar
            if (groupAvatar != null) {
                val bmp = remember(groupAvatar) {
                    BitmapFactory.decodeByteArray(groupAvatar, 0, groupAvatar.size)
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = group.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    DefaultAvatar(name = group.name, hasStories = false)
                }
            } else {
                DefaultAvatar(name = group.name, hasStories = false)
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (group.hasUnseen) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = formatStoryTime(group.lastUpdated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (showAccountBadge && group.accountJid.isNotBlank()) {
                Text(
                    text = group.accountJid,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StoryThumbnail(
    story: com.ndregil.inchat.data.model.UserStory,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(
                if (story.mediaType == com.ndregil.inchat.data.model.StoryMediaType.TEXT) {
                    try {
                        Color(android.graphics.Color.parseColor(story.backgroundColorHex))
                    } catch (_: Exception) {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                } else {
                    Color.LightGray
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (story.mediaType == StoryMediaType.IMAGE && story.mediaUrl != null) {
            AsyncImage(
                model = story.mediaUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (story.mediaType == StoryMediaType.VIDEO && story.mediaUrl != null) {
            VideoFrameThumbnail(
                source = story.mediaUrl,
                modifier = Modifier.fillMaxSize(),
                showPlayBadge = true,
                badgeSize = 18.dp
            )
        } else if (story.mediaType == StoryMediaType.TEXT) {
            Text(
                text = story.text.take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black
                ),
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DefaultAvatar(name: String, hasStories: Boolean) {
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
fun StoryComposerOverlay(viewModel: XmppViewModel) {
    val composerState by viewModel.storyComposerState.collectAsStateWithLifecycle()
    val composerInitialAccountJid by viewModel.storyComposerAccountJid.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishingStory.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val accountConnectionStatuses by viewModel.accountConnectionStatuses.collectAsStateWithLifecycle()

    val defaultAccountJid = remember(composerInitialAccountJid, currentAccount.jid, savedAccounts) {
        (composerInitialAccountJid?.takeIf { it.isNotBlank() }
            ?: currentAccount.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }
            ?: savedAccounts.firstOrNull()?.jid?.trim()?.substringBefore("/")?.lowercase())
    }
    var selectedAccountJid by rememberSaveable(composerState, defaultAccountJid) {
        mutableStateOf(defaultAccountJid)
    }

    AnimatedVisibility(
        visible = composerState !is XmppViewModel.StoryComposerState.None,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        when (val state = composerState) {
            is XmppViewModel.StoryComposerState.TextStory -> {
                CreateTextStoryContent(
                    onDismiss = { viewModel.closeStoryComposer() },
                    onPublish = { text, bgColor ->
                        viewModel.publishStory(text, null, bgColor, accountJid = selectedAccountJid)
                        viewModel.closeStoryComposer()
                    },
                    isPublishing = isPublishing,
                    savedAccounts = savedAccounts,
                    selectedAccountJid = selectedAccountJid,
                    onSelectAccountJid = { selectedAccountJid = it },
                    accountConnectionStatuses = accountConnectionStatuses
                )
            }
            is XmppViewModel.StoryComposerState.MediaStory -> {
                CreateMediaStoryContent(
                    imageUri = state.imageUri,
                    onDismiss = { viewModel.closeStoryComposer() },
                    onPublish = { caption ->
                        viewModel.publishStory(caption, state.imageUri, "#0284C7", accountJid = selectedAccountJid)
                        viewModel.closeStoryComposer()
                    },
                    isPublishing = isPublishing,
                    savedAccounts = savedAccounts,
                    selectedAccountJid = selectedAccountJid,
                    onSelectAccountJid = { selectedAccountJid = it },
                    accountConnectionStatuses = accountConnectionStatuses
                )
            }
            is XmppViewModel.StoryComposerState.None -> Unit
        }
    }
}

@Composable
private fun StoryAccountSelectorRow(
    savedAccounts: List<XmppAccount>,
    selectedAccountJid: String?,
    onSelectAccountJid: (String) -> Unit,
    accountConnectionStatuses: Map<String, ConnectionStatus>,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    com.ndregil.inchat.ui.components.AccountDropdownSelector(
        label = strings.postAsAccountPrefix,
        accounts = savedAccounts,
        selectedAccountJid = selectedAccountJid,
        onSelectAccountJid = onSelectAccountJid,
        accountConnectionStatuses = accountConnectionStatuses,
        testTagPrefix = "story_composer_account",
        labelColor = Color.White.copy(alpha = 0.9f),
        containerColor = Color.Black.copy(alpha = 0.35f),
        contentColor = Color.White,
        borderColor = Color.White.copy(alpha = 0.4f),
        iconTint = Color.White,
        modifier = modifier
    )
}

/**
 * Text Story Creation Screen (color selector, big text input)
 */
@Composable
fun CreateTextStoryDialog(
    onDismiss: () -> Unit,
    onPublish: (text: String, bgColor: String) -> Unit,
    isPublishing: Boolean
) {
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
        CreateTextStoryContent(
            onDismiss = onDismiss,
            onPublish = onPublish,
            isPublishing = isPublishing
        )
    }
}

@Composable
fun CreateTextStoryContent(
    onDismiss: () -> Unit,
    onPublish: (text: String, bgColor: String) -> Unit,
    isPublishing: Boolean,
    savedAccounts: List<XmppAccount> = emptyList(),
    selectedAccountJid: String? = null,
    onSelectAccountJid: ((String) -> Unit)? = null,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val presetColors = listOf(
        "#0284C7", "#059669", "#7C3AED", "#DB2777",
        "#D97706", "#DC2626", "#1E293B", "#0D9488"
    )
    var selectedColorIndex by remember { mutableIntStateOf(0) }
    var textContent by remember { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    val currentColorHex = presetColors[selectedColorIndex]
    val currentColor = try {
        Color(android.graphics.Color.parseColor(currentColorHex))
    } catch (_: Exception) {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = currentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(16.dp)
        ) {
            // Top bar: Close & Color picker cycle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = Color.White)
                }

                // Cycle color button
                IconButton(
                    onClick = {
                        selectedColorIndex = (selectedColorIndex + 1) % presetColors.size
                    }
                ) {
                    Icon(Icons.Default.Palette, contentDescription = strings.changeColor, tint = Color.White)
                }
            }

            if (savedAccounts.size > 1 && onSelectAccountJid != null) {
                StoryAccountSelectorRow(
                    savedAccounts = savedAccounts,
                    selectedAccountJid = selectedAccountJid,
                    onSelectAccountJid = onSelectAccountJid,
                    accountConnectionStatuses = accountConnectionStatuses,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Center big text (scrollable when keyboard reduces height)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                OutlinedTextField(
                    value = textContent,
                    onValueChange = { if (it.length <= 300) textContent = it },
                    placeholder = {
                        Text(
                            strings.typeStatusPlaceholder,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 24.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("input_story_text"),
                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = Color.White
                    )
                )
            }

            // Bottom bar: character count and publish FAB
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp, start = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${textContent.length}/300",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )

                FloatingActionButton(
                    onClick = {
                        if (textContent.isNotBlank() && !isPublishing) {
                            onPublish(textContent.trim(), currentColorHex)
                        }
                    },
                    containerColor = Color.White,
                    contentColor = currentColor,
                    modifier = Modifier.testTag("btn_publish_text_story")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = currentColor)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.sendStatus)
                    }
                }
            }
        }
    }
}

/**
 * Media Story Creation Screen (preview selected photo, add caption)
 */
@Composable
fun CreateMediaStoryDialog(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onPublish: (caption: String) -> Unit,
    isPublishing: Boolean
) {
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
        CreateMediaStoryContent(
            imageUri = imageUri,
            onDismiss = onDismiss,
            onPublish = onPublish,
            isPublishing = isPublishing
        )
    }
}

@Composable
fun CreateMediaStoryContent(
    imageUri: Uri,
    onDismiss: () -> Unit,
    onPublish: (caption: String) -> Unit,
    isPublishing: Boolean,
    savedAccounts: List<XmppAccount> = emptyList(),
    selectedAccountJid: String? = null,
    onSelectAccountJid: ((String) -> Unit)? = null,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val isVideo = remember(imageUri) { isVideoUri(context, imageUri) }
    var caption by remember(imageUri) { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {},
        color = Color.Black
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Media Preview & Top Bar share the upper flexible space above the caption bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isVideo) {
                    PreviewVideoPlayer(
                        uri = imageUri,
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = true
                    )
                } else {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = strings.statusPreviewDesc,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }

                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = Color.White)
                    }

                    if (isVideo) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = appStringResource("story_video_label"),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Caption & Send Bar stays pinned above keyboard & navigation bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.96f))
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (savedAccounts.size > 1 && onSelectAccountJid != null) {
                    StoryAccountSelectorRow(
                        savedAccounts = savedAccounts,
                        selectedAccountJid = selectedAccountJid,
                        onSelectAccountJid = onSelectAccountJid,
                        accountConnectionStatuses = accountConnectionStatuses,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 500) caption = it },
                        placeholder = {
                            Text(
                                strings.addCaptionPlaceholder,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_story_caption"),
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Default
                        ),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF1F2937).copy(alpha = 0.92f),
                            unfocusedContainerColor = Color(0xFF1F2937).copy(alpha = 0.85f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.45f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                            cursorColor = Color.White
                        ),
                        maxLines = 4
                    )

                    FloatingActionButton(
                        onClick = { if (!isPublishing) onPublish(caption.trim()) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("btn_publish_media_story")
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.sendStatus)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatStoryTime(timestamp: Long): String {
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

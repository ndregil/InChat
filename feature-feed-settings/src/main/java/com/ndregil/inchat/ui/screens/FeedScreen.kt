package com.ndregil.inchat.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.ContactStoryGroup
import com.ndregil.inchat.data.model.StoryMediaType
import com.ndregil.inchat.data.model.ThemePreferences
import com.ndregil.inchat.data.model.UserStory
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.network.Xep0055SearchState
import com.ndregil.inchat.data.network.Xep0055UserResult
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.ChatVideoPlayerDialog
import com.ndregil.inchat.ui.components.LinkifiedText
import com.ndregil.inchat.ui.components.PendingAttachment
import com.ndregil.inchat.ui.components.VideoFrameThumbnail
import com.ndregil.inchat.ui.components.resolvePendingAttachment
import com.ndregil.inchat.ui.model.FeedComment
import com.ndregil.inchat.ui.model.FeedMediaType
import com.ndregil.inchat.ui.model.FeedPost
import com.ndregil.inchat.ui.model.FeedSource
import com.ndregil.inchat.ui.util.appStringResource
import com.ndregil.inchat.util.MediaUrlUtils
import com.ndregil.inchat.util.openExternalUrl
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

private val FEED_STORY_COLORS = listOf(
    "#0284C7", "#059669", "#7C3AED", "#DB2777",
    "#D97706", "#DC2626", "#1E293B", "#0D9488"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: XmppViewModel,
    themePrefs: ThemePreferences,
    onOpenDrawer: () -> Unit,
    onOverlayOpenChanged: (Boolean) -> Unit = {},
    onStartDirectChat: (String, String) -> Unit = { jid, name -> viewModel.startDirectChat(jid, name) }
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    val berandaPosts by viewModel.berandaFeedPosts.collectAsStateWithLifecycle()
    val jelajahPosts by viewModel.jelajahFeedPosts.collectAsStateWithLifecycle()
    val jelajahTopic by viewModel.jelajahTopic.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val rosterContacts by viewModel.rosterContacts.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val accountConnectionStatuses by viewModel.accountConnectionStatuses.collectAsStateWithLifecycle()
    val myAvatar by viewModel.myAvatar.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshingFeed.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishingFeed.collectAsStateWithLifecycle()
    val exploreFeedStatus by viewModel.exploreFeedStatus.collectAsStateWithLifecycle()
    val feedPublishError by viewModel.feedPublishError.collectAsStateWithLifecycle()
    val isSendingComment by viewModel.isSendingFeedComment.collectAsStateWithLifecycle()
    val feedCommentError by viewModel.feedCommentError.collectAsStateWithLifecycle()
    val xep0055State by viewModel.xep0055State.collectAsStateWithLifecycle()
    val followedFeedJids by viewModel.followedFeedJids.collectAsStateWithLifecycle()
    val isAddingContact by viewModel.isAddingContact.collectAsStateWithLifecycle()
    val addContactError by viewModel.addContactError.collectAsStateWithLifecycle()
    val googleAdminState by viewModel.googleAdminState.collectAsStateWithLifecycle()
    val jelajahReports by viewModel.jelajahReports.collectAsStateWithLifecycle()
    val jelajahBannedUsers by viewModel.jelajahBannedUsers.collectAsStateWithLifecycle()
    val currentUserJelajahBan by viewModel.currentUserJelajahBan.collectAsStateWithLifecycle()
    val moderationFeedback by viewModel.moderationFeedback.collectAsStateWithLifecycle()

    val openReportCount = remember(jelajahReports) { jelajahReports.count { it.status == "OPEN" } }
    val bannedJidSet = remember(jelajahBannedUsers) { jelajahBannedUsers.map { it.jid.lowercase() }.toSet() }

    val myJid = currentAccount.jid.trim().substringBefore("/").lowercase()
    val myNick = currentAccount.nickname.ifBlank {
        currentAccount.username.ifBlank { myJid.substringBefore("@").ifBlank { "Saya" } }
    }
    val ownJids = remember(savedAccounts, myJid) {
        buildSet {
            if (myJid.isNotBlank()) add(myJid)
            savedAccounts.forEach { acc ->
                val clean = acc.jid.trim().substringBefore("/").lowercase()
                if (clean.isNotBlank()) add(clean)
            }
        }
    }
    val defaultFeedAccountJid = remember(myJid, savedAccounts) {
        myJid.takeIf { it.isNotBlank() }
            ?: savedAccounts.firstOrNull()?.jid?.trim()?.substringBefore("/")?.lowercase()
    }
    var selectedFeedAccountJid by rememberSaveable(defaultFeedAccountJid) {
        mutableStateOf(defaultFeedAccountJid)
    }
    LaunchedEffect(savedAccounts, myJid) {
        if (savedAccounts.size <= 1) {
            selectedFeedAccountJid = myJid.takeIf { it.isNotBlank() }
        } else if (selectedFeedAccountJid.isNullOrBlank() || savedAccounts.none {
                it.jid.trim().substringBefore("/").equals(selectedFeedAccountJid, ignoreCase = true)
            }
        ) {
            selectedFeedAccountJid = defaultFeedAccountJid
        }
    }
    val activePostingAccount = remember(selectedFeedAccountJid, savedAccounts, currentAccount) {
        selectedFeedAccountJid?.let { tj ->
            savedAccounts.find { it.jid.trim().substringBefore("/").equals(tj, ignoreCase = true) }
        } ?: currentAccount
    }
    val activePostingNick = activePostingAccount.nickname.ifBlank {
        activePostingAccount.username.ifBlank {
            activePostingAccount.jid.substringBefore("@").ifBlank { myNick }
        }
    }
    val activePostingAvatar = remember(selectedFeedAccountJid, myAvatar, savedAccounts) {
        val tj = selectedFeedAccountJid
        if (!tj.isNullOrBlank() && savedAccounts.size > 1) {
            viewModel.getAccountAvatar(tj) ?: myAvatar
        } else {
            myAvatar
        }
    }
    val isBannedFromJelajah = remember(savedAccounts, bannedJidSet, currentUserJelajahBan, googleAdminState.isAdmin) {
        if (googleAdminState.isAdmin) false
        else if (savedAccounts.size > 1) {
            savedAccounts.all { bannedJidSet.contains(it.jid.trim().substringBefore("/").lowercase()) }
        } else {
            currentUserJelajahBan != null
        }
    }
    val isSelectedAccountBannedFromJelajah = remember(selectedFeedAccountJid, bannedJidSet, currentUserJelajahBan, googleAdminState.isAdmin) {
        if (googleAdminState.isAdmin) false
        else {
            val clean = selectedFeedAccountJid.orEmpty().trim().substringBefore("/").lowercase()
            if (clean.isNotBlank()) bannedJidSet.contains(clean) || (currentUserJelajahBan?.jid?.equals(clean, ignoreCase = true) == true)
            else currentUserJelajahBan != null
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Beranda, 1 = Jelajah, 2 = Temukan
    var xep0055Query by rememberSaveable { mutableStateOf("") }

    var showCreateDialog by remember { mutableStateOf(false) }
    var newPostText by remember { mutableStateOf("") }
    var selectedAttachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var selectedColorIndex by remember { mutableIntStateOf(0) }
    var alsoShareToOtherTab by remember { mutableStateOf(false) }

    var showQuickAttachMenu by remember { mutableStateOf(false) }
    var showDialogAttachMenu by remember { mutableStateOf(false) }
    var showCommentAttachMenu by remember { mutableStateOf(false) }
    var attachmentTargetIsComment by rememberSaveable { mutableStateOf(false) }

    var pendingCameraPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraVideoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraAction by rememberSaveable { mutableStateOf("PHOTO") }

    var activeCommentPostId by remember { mutableStateOf<String?>(null) }
    var targetScrollCommentId by remember { mutableStateOf<String?>(null) }
    var pendingScrollPostId by remember { mutableStateOf<String?>(null) }
    var newCommentText by remember { mutableStateOf("") }
    var pendingCommentAttachment by remember { mutableStateOf<PendingAttachment?>(null) }
    var replyingToComment by remember { mutableStateOf<FeedComment?>(null) }

    var viewingStoryGroupTarget by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var activeVideoPlayerPost by remember { mutableStateOf<FeedPost?>(null) }
    var activeCommentVideoSource by remember { mutableStateOf<Pair<String, String>?>(null) }
    var activeFullscreenImageUrl by remember { mutableStateOf<String?>(null) }

    var showModerationPanel by remember { mutableStateOf(false) }
    var banDialogTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // jid to defaultReason
    var reportDialogTarget by remember { mutableStateOf<Pair<FeedPost, FeedComment?>?>(null) }
    var adminDeleteConfirmPostId by remember { mutableStateOf<String?>(null) }
    var adminDeleteConfirmComment by remember { mutableStateOf<Pair<String, String>?>(null) } // postId to commentId

    val feedNotificationToken by viewModel.feedNotificationToken.collectAsStateWithLifecycle()
    val feedListState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.refreshFeed()
    }

    LaunchedEffect(feedNotificationToken?.token) {
        val token = feedNotificationToken ?: return@LaunchedEffect
        if (token.postId.isNullOrBlank()) return@LaunchedEffect
        viewModel.refreshFeed()
        delay(8_000L)
        if (viewModel.feedNotificationToken.value?.token == token.token) {
            viewModel.consumeFeedNotificationToken()
        }
    }

    LaunchedEffect(feedNotificationToken, berandaPosts, jelajahPosts) {
        val token = feedNotificationToken ?: return@LaunchedEffect
        val targetPostId = token.postId?.trim()?.takeIf { it.isNotBlank() } ?: run {
            viewModel.consumeFeedNotificationToken()
            return@LaunchedEffect
        }
        val inBeranda = berandaPosts.find { it.id == targetPostId || it.idAliases.contains(targetPostId) }
        val inJelajah = jelajahPosts.find { it.id == targetPostId || it.idAliases.contains(targetPostId) }
        val targetPost = inJelajah ?: inBeranda ?: return@LaunchedEffect

        val targetTab = if (inJelajah != null && (inBeranda == null || targetPost.source == FeedSource.PUBSUB)) 1 else 0
        selectedTab = targetTab
        viewingStoryGroupTarget = null
        activeVideoPlayerPost = null
        activeCommentVideoSource = null
        activeFullscreenImageUrl = null
        showCreateDialog = false
        showModerationPanel = false
        showQuickAttachMenu = false
        showDialogAttachMenu = false
        showCommentAttachMenu = false
        replyingToComment = null
        attachmentTargetIsComment = false

        if (token.openComments || !token.commentId.isNullOrBlank()) {
            if (activeCommentPostId != targetPost.id) {
                newCommentText = ""
                pendingCommentAttachment = null
            }
            targetScrollCommentId = token.commentId
            activeCommentPostId = targetPost.id
        } else {
            activeCommentPostId = null
            targetScrollCommentId = null
            pendingScrollPostId = targetPost.id
        }
        viewModel.consumeFeedNotificationToken()
    }

    LaunchedEffect(selectedTab, connectionStatus) {
        if (selectedTab == 1) {
            viewModel.onJelajahTabSelected()
        } else if (selectedTab == 2 && !xep0055State.isDiscoveringServices) {
            viewModel.discoverXep0055Services()
        }
    }

    LaunchedEffect(feedPublishError) {
        val err = feedPublishError
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearFeedPublishError()
        }
    }

    LaunchedEffect(feedCommentError) {
        val err = feedCommentError
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearFeedCommentError()
        }
    }

    LaunchedEffect(addContactError) {
        val err = addContactError
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearAddContactError()
        }
    }

    LaunchedEffect(moderationFeedback) {
        val msg = moderationFeedback
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearModerationFeedback()
        }
    }

    val handleAttachmentPicked: (Uri, String?, Long, String?) -> Unit = { uri, name, size, mime ->
        val resolved = resolvePendingAttachment(
            context = context,
            uri = uri,
            fallbackName = name?.takeIf { it.isNotBlank() },
            fallbackSize = size,
            fallbackMime = mime
        )
        if (attachmentTargetIsComment && activeCommentPostId != null) {
            pendingCommentAttachment = resolved
        } else {
            selectedAttachment = resolved
            showCreateDialog = true
        }
        attachmentTargetIsComment = false
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            handleAttachmentPicked(uri, null, 0L, null)
        }
    }

    val videoGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            handleAttachmentPicked(uri, null, 0L, null)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val path = pendingCameraPhotoPath
        pendingCameraPhotoPath = null
        val file = path?.let { File(it) }
        if (success && file != null && file.exists() && file.length() > 0L) {
            val contentUri = try {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (_: Exception) {
                Uri.fromFile(file)
            }
            handleAttachmentPicked(contentUri, file.name, file.length(), "image/jpeg")
        } else if (file != null && file.exists() && file.length() == 0L) {
            runCatching { file.delete() }
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success: Boolean ->
        val path = pendingCameraVideoPath
        pendingCameraVideoPath = null
        val file = path?.let { File(it) }
        if (success && file != null && file.exists() && file.length() > 0L) {
            val contentUri = try {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (_: Exception) {
                Uri.fromFile(file)
            }
            handleAttachmentPicked(contentUri, file.name, file.length(), "video/mp4")
        } else if (file != null && file.exists() && file.length() == 0L) {
            runCatching { file.delete() }
        }
    }

    fun launchCameraPhoto() {
        try {
            val photoFile = File(context.cacheDir, "feed_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraPhotoPath = photoFile.absolutePath
            takePictureLauncher.launch(uri)
        } catch (_: Exception) {
            pendingCameraPhotoPath?.let { runCatching { File(it).delete() } }
            pendingCameraPhotoPath = null
            Toast.makeText(context, strings.cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }

    fun launchCameraVideo() {
        try {
            val videoFile = File(context.cacheDir, "feed_vid_${System.currentTimeMillis()}.mp4")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", videoFile)
            pendingCameraVideoPath = videoFile.absolutePath
            captureVideoLauncher.launch(uri)
        } catch (_: Exception) {
            pendingCameraVideoPath?.let { runCatching { File(it).delete() } }
            pendingCameraVideoPath = null
            Toast.makeText(context, strings.cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            if (pendingCameraAction == "VIDEO") launchCameraVideo() else launchCameraPhoto()
        } else {
            Toast.makeText(context, strings.cameraPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerCameraAction(mode: String) {
        pendingCameraAction = mode
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (mode == "VIDEO") launchCameraVideo() else launchCameraPhoto()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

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
                val contact = rosterContacts.find { it.jid.trim().substringBefore("/").equals(jid, ignoreCase = true) }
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

    val activeViewingStoryGroup = remember(viewingStoryGroupTarget, myStories, contactStoryGroups, myAvatar, myJid, strings.myStatus) {
        val target = viewingStoryGroupTarget ?: return@remember null
        if (target.second) {
            if (myStories.isEmpty()) null
            else ContactStoryGroup(
                jid = myJid,
                name = strings.myStatus,
                avatar = myAvatar,
                stories = myStories
            )
        } else {
            contactStoryGroups.find { it.jid.equals(target.first, ignoreCase = true) }
        }
    }

    val displayedPosts = if (selectedTab == 0) berandaPosts else jelajahPosts
    val activeCommentPost = remember(activeCommentPostId, berandaPosts, jelajahPosts) {
        activeCommentPostId?.let { postId ->
            (berandaPosts + jelajahPosts).find { it.id == postId || it.idAliases.contains(postId) }
        }
    }
    val hasFeedOverlayOpen = showCreateDialog ||
        activeCommentPost != null ||
        activeVideoPlayerPost != null ||
        activeCommentVideoSource != null ||
        activeFullscreenImageUrl != null ||
        showModerationPanel

    LaunchedEffect(hasFeedOverlayOpen) {
        onOverlayOpenChanged(hasFeedOverlayOpen)
    }

    BackHandler(enabled = hasFeedOverlayOpen) {
        when {
            activeFullscreenImageUrl != null -> activeFullscreenImageUrl = null
            activeCommentVideoSource != null -> activeCommentVideoSource = null
            activeVideoPlayerPost != null -> activeVideoPlayerPost = null
            showModerationPanel -> showModerationPanel = false
            activeCommentPost != null && !isSendingComment -> {
                activeCommentPostId = null
                targetScrollCommentId = null
                pendingCommentAttachment = null
                replyingToComment = null
                showCommentAttachMenu = false
                attachmentTargetIsComment = false
            }
            showCreateDialog -> showCreateDialog = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    // Compact Title Bar: Menu + "InChat Feed" + Refresh
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_open_drawer_feed")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = strings.tabSettings)
                        }

                        Text(
                            text = "InChat Feed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        )

                        if (selectedTab == 1 && googleAdminState.isAdmin) {
                            IconButton(
                                onClick = { showModerationPanel = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_jelajah_moderation_panel")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (openReportCount > 0) {
                                            Badge {
                                                Text(openReportCount.coerceAtMost(99).toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = "Moderasi Jelajah",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        val isHeaderBusy = isRefreshing
                        IconButton(
                            onClick = {
                                when (selectedTab) {
                                    1 -> viewModel.refreshJelajahMuc()
                                    else -> viewModel.refreshFeed()
                                }
                            },
                            enabled = !isHeaderBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_refresh_feed")
                        ) {
                            if (isHeaderBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = strings.refreshAction)
                            }
                        }
                    }

                    // Compact 2-tab Icon Row (Beranda & Jelajah)
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent,
                        divider = {},
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FeedIconTab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = Icons.Default.Home,
                            label = strings.feedTabBeranda,
                            testTag = "tab_feed_beranda"
                        )
                        FeedIconTab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                viewModel.onJelajahTabSelected()
                            },
                            icon = Icons.Default.Explore,
                            label = strings.feedTabJelajah,
                            testTag = "tab_feed_jelajah"
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    if (isRefreshing || isPublishing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
                    }
                }
            }
        }
    ) { paddingValues ->
        val hasQuickComposer = !(selectedTab == 1 && isBannedFromJelajah)
        val hasStoriesTray = selectedTab == 0 && (myStories.isNotEmpty() || contactStoryGroups.isNotEmpty())
        val hasExploreStatusBanner = selectedTab == 1 && !exploreFeedStatus.isNullOrBlank()
        LaunchedEffect(pendingScrollPostId, selectedTab, displayedPosts, hasQuickComposer, hasStoriesTray, hasExploreStatusBanner) {
            val targetId = pendingScrollPostId ?: return@LaunchedEffect
            val postIndex = displayedPosts.indexOfFirst { it.id == targetId || it.idAliases.contains(targetId) }
            if (postIndex >= 0) {
                val headerCount = (if (hasQuickComposer) 1 else 0) +
                    (if (hasStoriesTray) 1 else 0) +
                    (if (hasExploreStatusBanner) 1 else 0)
                val targetIndex = (headerCount + postIndex).coerceAtLeast(0)
                try {
                    feedListState.animateScrollToItem(targetIndex)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val safeIdx = targetIndex.coerceAtMost((feedListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                    runCatching { feedListState.scrollToItem(safeIdx) }
                }
                pendingScrollPostId = null
            }
        }
        LazyColumn(
            state = feedListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedTab == 2) {
                when {
                    xep0055State.isDiscoveringServices && !xep0055State.hasCompletedDiscovery -> {
                        item(key = "xep0055_discovering") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 56.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = strings.feedDiscoveringText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    xep0055State.discoveredServices.isEmpty() -> {
                        // Server does not advertise jabber:iq:search -> hide search form and display clear unsupported message
                        item(key = "xep0055_unsupported_server") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                                    .testTag("xep0055_unsupported_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 36.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = if (!xep0055State.hasCompletedDiscovery && !xep0055State.errorMessage.isNullOrBlank()) {
                                            xep0055State.errorMessage ?: strings.feedUnsupportedServerText
                                        } else {
                                            strings.feedUnsupportedServerText
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    if (xep0055State.hasCompletedDiscovery && xep0055State.currentServerDomain.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = appStringResource("feed_discover_unsupported_detail", xep0055State.currentServerDomain),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    OutlinedButton(
                                        onClick = { viewModel.discoverXep0055Services() },
                                        enabled = !xep0055State.isDiscoveringServices,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.feedRedetectBtn)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item(key = "xep0055_search_card") {
                            TemukanSearchCard(
                                query = xep0055Query,
                                onQueryChange = { xep0055Query = it },
                                searchState = xep0055State,
                                onSelectService = { svc -> viewModel.selectXep0055Service(svc) },
                                onSearch = {
                                    val svc = xep0055State.activeService.takeIf { it.isNotBlank() }
                                        ?: xep0055State.discoveredServices.firstOrNull()
                                    viewModel.searchUsersXep0055(xep0055Query, svc)
                                },
                                strings = strings
                            )
                        }

                        if (!xep0055State.errorMessage.isNullOrBlank()) {
                            item(key = "xep0055_error_banner") {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = xep0055State.errorMessage ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { viewModel.clearXep0055Error() },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = strings.close,
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (xep0055State.results.isEmpty()) {
                            item(key = "xep0055_empty_state") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonSearch,
                                        contentDescription = null,
                                        modifier = Modifier.size(60.dp),
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (xep0055State.hasSearched && !xep0055State.isSearching) {
                                            strings.feedUsersNotFoundText
                                        } else {
                                            strings.feedSearchUsersTitle
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (xep0055State.hasSearched && !xep0055State.isSearching) {
                                            appStringResource("feed_discover_not_found_desc", xep0055State.lastQuery, xep0055State.activeService)
                                        } else {
                                            appStringResource("feed_discover_empty_desc", xep0055State.activeService)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            item(key = "xep0055_results_header") {
                                val formatNote = xep0055State.detectedFormFormat.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                Text(
                                    text = "${strings.feedSearchResultsTitle} (${xep0055State.results.size}) • ${xep0055State.activeService}$formatNote",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            items(xep0055State.results.distinctBy { it.jid }, key = { "xep0055_${it.jid}" }) { user ->
                                val cleanUserJid = user.jid.trim().substringBefore("/").lowercase()
                                val matchedContact = rosterContacts.find {
                                    it.jid.trim().substringBefore("/").equals(cleanUserJid, ignoreCase = true)
                                }
                                val isFollowed = followedFeedJids.contains(cleanUserJid)
                                Xep0055UserResultCard(
                                    user = user,
                                    avatarBytes = matchedContact?.avatar,
                                    isAlreadyContact = matchedContact != null,
                                    isFollowing = isFollowed,
                                    isAddingContact = isAddingContact,
                                    onFollowClick = { viewModel.toggleFollowAuthor(cleanUserJid) },
                                    onAddContactClick = {
                                        viewModel.addRosterContact(
                                            jid = cleanUserJid,
                                            name = user.displayName.ifBlank { user.username }
                                        )
                                    },
                                    onChatClick = {
                                        onStartDirectChat(cleanUserJid, user.displayName.ifBlank { user.username })
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Banned notice banner when current user XMPP JID is banned on Jelajah
                if (selectedTab == 1 && isBannedFromJelajah) {
                    item(key = "jelajah_banned_banner") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_jelajah_banned")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Akun Anda Diblokir di Jelajah",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = "Alasan: ${currentUserJelajahBan?.reason?.ifBlank { "Melanggar aturan komunitas" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Post Composer Bar with Attachment Button (mirrors room ChatInputBar)
                if (!(selectedTab == 1 && isBannedFromJelajah)) {
                    item(key = "quick_composer") {
                        FeedQuickComposerCard(
                            myAvatar = activePostingAvatar,
                            myName = activePostingNick,
                            placeholder = if (selectedTab == 0) {
                                strings.feedQuickHomePlaceholder
                            } else {
                                strings.feedQuickExplorePlaceholder
                            },
                            showAttachMenu = showQuickAttachMenu,
                            onShowAttachMenu = { showQuickAttachMenu = it },
                            onOpenComposer = {
                                alsoShareToOtherTab = false
                                showCreateDialog = true
                            },
                            onPickFileOrImage = {
                                attachmentTargetIsComment = false
                                filePickerLauncher.launch(arrayOf("*/*"))
                            },
                            onPickVideoGallery = {
                                attachmentTargetIsComment = false
                                videoGalleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onTakeCameraPhoto = {
                                attachmentTargetIsComment = false
                                triggerCameraAction("PHOTO")
                            },
                            onRecordCameraVideo = {
                                attachmentTargetIsComment = false
                                triggerCameraAction("VIDEO")
                            },
                            takePhotoLabel = strings.takePhotoCamera
                        )
                    }
                }

                // Stories Tray inside Beranda Tab (only shown when real stories exist)
                if (selectedTab == 0 && (myStories.isNotEmpty() || contactStoryGroups.isNotEmpty())) {
                    item(key = "beranda_stories_tray") {
                        FeedStoriesTray(
                            myStories = myStories,
                            myAvatar = myAvatar,
                            myName = myNick,
                            contactGroups = contactStoryGroups,
                            onOpenMyStories = { viewingStoryGroupTarget = myJid to true },
                            onOpenContactStories = { jid -> viewingStoryGroupTarget = jid to false },
                            onCreateStory = {
                                alsoShareToOtherTab = false
                                showCreateDialog = true
                            }
                        )
                    }
                }

                // Optional MUC status info banner on Jelajah tab
                if (selectedTab == 1 && !exploreFeedStatus.isNullOrBlank()) {
                    item(key = "explore_status_banner") {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = exploreFeedStatus ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }


                if (displayedPosts.isEmpty()) {
                    item(key = "empty_feed_state") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Default.Forum else Icons.Default.Public,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = strings.noFeedPostsYet,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (selectedTab == 0) {
                                    strings.feedEmptyHomeDesc
                                } else {
                                    strings.feedEmptyExploreDesc
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(displayedPosts.distinctBy { "${it.source.name}_${it.id}" }, key = { "${it.source.name}_${it.id}" }) { post ->
                        val authorClean = post.authorJid.trim().substringBefore("/").lowercase()
                        val isJelajahPost = post.source == FeedSource.PUBSUB
                        val storyRef = post.storyRef
                        val isOwnPost = ownJids.contains(authorClean) || (storyRef?.isMine == true)
                        val canOwnerDelete = when {
                            storyRef != null && isOwnPost -> true
                            isJelajahPost && googleAdminState.uid != null && post.authorUid == googleAdminState.uid -> true
                            else -> false
                        }
                        val isAuthorBanned = isJelajahPost && bannedJidSet.contains(authorClean)
                        FeedPostCard(
                            post = post,
                            myJid = myJid,
                            ownJids = ownJids,
                            showCommentButton = true,
                            isJelajahAdmin = isJelajahPost && googleAdminState.isAdmin,
                            isAuthorBanned = isAuthorBanned,
                            onLikeClick = { viewModel.toggleLikePost(post, selectedFeedAccountJid) },
                            onCommentClick = {
                                if (activeCommentPostId != post.id) {
                                    newCommentText = ""
                                    replyingToComment = null
                                    pendingCommentAttachment = null
                                }
                                targetScrollCommentId = null
                                activeCommentPostId = post.id
                            },
                            onShareClick = { viewModel.sharePost(context, post) },
                            onFollowClick = { viewModel.toggleFollowAuthor(post.authorJid) },
                            onSendMessageClick = { onStartDirectChat(post.authorJid, post.authorName) },
                            onDeleteStoryClick = when {
                                storyRef != null && isOwnPost -> {
                                    { viewModel.deleteStory(post.id) }
                                }
                                canOwnerDelete && !googleAdminState.isAdmin -> {
                                    { adminDeleteConfirmPostId = post.id }
                                }
                                else -> null
                            },
                            onAdminDeletePostClick = if (isJelajahPost && googleAdminState.isAdmin) {
                                { adminDeleteConfirmPostId = post.id }
                            } else null,
                            onAdminBanAuthorClick = if (isJelajahPost && googleAdminState.isAdmin && authorClean.length >= 3) {
                                { banDialogTarget = authorClean to "" }
                            } else null,
                            onAdminUnbanAuthorClick = if (isJelajahPost && googleAdminState.isAdmin && authorClean.length >= 3) {
                                { viewModel.unbanJelajahUser(authorClean) }
                            } else null,
                            onReportPostClick = if (isJelajahPost && !isBannedFromJelajah) {
                                { reportDialogTarget = post to null }
                            } else null,
                            onMediaClick = {
                                val postMediaUrl = post.mediaUrl
                                when {
                                    storyRef != null -> {
                                        val isMine = storyRef.isMine || ownJids.contains(authorClean)
                                        viewingStoryGroupTarget = post.authorJid to isMine
                                    }
                                    post.mediaType == FeedMediaType.VIDEO && !postMediaUrl.isNullOrBlank() -> {
                                        activeVideoPlayerPost = post
                                    }
                                    post.mediaType == FeedMediaType.IMAGE && !postMediaUrl.isNullOrBlank() -> {
                                        activeFullscreenImageUrl = postMediaUrl
                                    }
                                    post.mediaType == FeedMediaType.FILE && !postMediaUrl.isNullOrBlank() -> {
                                        MediaUrlUtils.openExternalUrl(context, uriHandler, postMediaUrl, strings.cannotOpenUrlToast)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Full-Screen Comments View rendered inside the main Activity window so IME/keyboard resizes input cleanly
    if (activeCommentPost != null) {
        val isJelajahComments = activeCommentPost.source == FeedSource.PUBSUB
        FeedCommentsFullScreenView(
            post = activeCommentPost,
            targetCommentId = targetScrollCommentId,
            myNickname = activePostingNick,
            savedAccounts = savedAccounts,
            selectedAccountJid = selectedFeedAccountJid,
            onSelectAccountJid = { selectedFeedAccountJid = it },
            accountConnectionStatuses = accountConnectionStatuses,
            commentText = newCommentText,
            onCommentTextChange = { if (it.length <= 1000) newCommentText = it },
            pendingAttachment = pendingCommentAttachment,
            onRemoveAttachment = { pendingCommentAttachment = null },
            replyingToComment = replyingToComment,
            onReplyToComment = { target -> replyingToComment = target },
            onCancelReply = { replyingToComment = null },
            onLikeComment = { comment -> viewModel.toggleLikeComment(activeCommentPost, comment, selectedFeedAccountJid) },
            isJelajahAdmin = isJelajahComments && googleAdminState.isAdmin,
            isJelajahPost = isJelajahComments,
            isJelajahBanned = isJelajahComments && isSelectedAccountBannedFromJelajah,
            onAdminDeleteComment = { comment ->
                adminDeleteConfirmComment = activeCommentPost.id to comment.id
            },
            onAdminBanCommentAuthor = { comment ->
                val target = comment.authorJid.trim().substringBefore("/").lowercase()
                if (target.length >= 3) {
                    banDialogTarget = target to ""
                }
            },
            onReportComment = { comment ->
                reportDialogTarget = activeCommentPost to comment
            },
            avatarForJid = { authorJid ->
                val clean = authorJid.trim().substringBefore("/").lowercase()
                if (ownJids.contains(clean)) {
                    viewModel.getAccountAvatar(clean) ?: myAvatar
                } else {
                    rosterContacts.find {
                        it.jid.trim().substringBefore("/").equals(clean, ignoreCase = true)
                    }?.avatar ?: viewModel.getFeedAvatar(authorJid)
                }
            },
            showAttachMenu = showCommentAttachMenu,
            onShowAttachMenu = { showCommentAttachMenu = it },
            isSendingComment = isSendingComment,
            onPickFileOrImage = {
                attachmentTargetIsComment = true
                filePickerLauncher.launch(arrayOf("*/*"))
            },
            onPickVideoGallery = {
                attachmentTargetIsComment = true
                videoGalleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onTakeCameraPhoto = {
                attachmentTargetIsComment = true
                triggerCameraAction("PHOTO")
            },
            onRecordCameraVideo = {
                attachmentTargetIsComment = true
                triggerCameraAction("VIDEO")
            },
            onSendComment = {
                val trimmed = newCommentText.trim()
                val attUri = pendingCommentAttachment?.uri
                if (trimmed.isNotBlank() || attUri != null) {
                    val replyTarget = replyingToComment
                    val rootParentId = replyTarget?.let { target ->
                        target.parentCommentId?.takeIf { it.isNotBlank() } ?: target.id
                    }
                    val targetNick = replyTarget?.let { target ->
                        (target.senderNickname?.takeIf { it.isNotBlank() } ?: target.authorName).trim()
                    }
                    viewModel.addComment(
                        post = activeCommentPost,
                        text = trimmed,
                        mediaUri = attUri,
                        parentCommentId = rootParentId,
                        replyToAuthorName = replyTarget?.authorName,
                        replyTargetJid = replyTarget?.authorJid,
                        replyTargetMessageId = replyTarget?.id,
                        replyToTargetNick = targetNick,
                        accountJid = selectedFeedAccountJid
                    )
                    newCommentText = ""
                    pendingCommentAttachment = null
                    replyingToComment = null
                    targetScrollCommentId = null
                }
            },
            onPostMediaClick = {
                val commentPostStoryRef = activeCommentPost.storyRef
                val commentPostMediaUrl = activeCommentPost.mediaUrl
                val commentAuthorClean = activeCommentPost.authorJid.trim().substringBefore("/").lowercase()
                when {
                    commentPostStoryRef != null -> {
                        val isMine = commentPostStoryRef.isMine || ownJids.contains(commentAuthorClean)
                        viewingStoryGroupTarget = activeCommentPost.authorJid to isMine
                    }
                    activeCommentPost.mediaType == FeedMediaType.VIDEO && !commentPostMediaUrl.isNullOrBlank() -> {
                        activeVideoPlayerPost = activeCommentPost
                    }
                    activeCommentPost.mediaType == FeedMediaType.IMAGE && !commentPostMediaUrl.isNullOrBlank() -> {
                        activeFullscreenImageUrl = commentPostMediaUrl
                    }
                    activeCommentPost.mediaType == FeedMediaType.FILE && !commentPostMediaUrl.isNullOrBlank() -> {
                        MediaUrlUtils.openExternalUrl(context, uriHandler, commentPostMediaUrl, strings.cannotOpenUrlToast)
                    }
                }
            },
            onCommentImageClick = { url -> activeFullscreenImageUrl = url },
            onCommentVideoClick = { author, url -> activeCommentVideoSource = author to url },
            onCommentFileClick = { url ->
                MediaUrlUtils.openExternalUrl(context, uriHandler, url, strings.cannotOpenUrlToast)
            },
            onDismiss = {
                if (!isSendingComment) {
                    activeCommentPostId = null
                    targetScrollCommentId = null
                    pendingCommentAttachment = null
                    replyingToComment = null
                    showCommentAttachMenu = false
                    attachmentTargetIsComment = false
                }
            }
        )
    }
    }

    // Create Post / Story Modal Dialog with Attachment Button (mirrors Room ChatInputBar)
    if (showCreateDialog) {
        Dialog(
            onDismissRequest = { if (!isPublishing) showCreateDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedTab == 0) strings.feedCreateHomeTitle else strings.feedCreateExploreTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedTab == 0) {
                                    strings.feedCreateHomeSubtitle
                                } else {
                                    strings.feedCreateExploreSubtitle
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { if (!isPublishing) showCreateDialog = false },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.close)
                        }
                    }

                    if (savedAccounts.size > 1) {
                        FeedAccountSelectorRow(
                            savedAccounts = savedAccounts,
                            selectedAccountJid = selectedFeedAccountJid,
                            onSelectAccountJid = { selectedFeedAccountJid = it },
                            accountConnectionStatuses = accountConnectionStatuses,
                            testTagPrefix = "feed_dialog_account"
                        )
                    }

                    OutlinedTextField(
                        value = newPostText,
                        onValueChange = { if (it.length <= 1000) newPostText = it },
                        placeholder = {
                            Text(
                                if (selectedAttachment != null) {
                                    strings.addCaptionPlaceholder
                                } else {
                                    strings.writePostPlaceholder
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp, max = 200.dp)
                            .testTag("input_new_post"),
                        shape = RoundedCornerShape(14.dp),
                        maxLines = 6
                    )

                    // Attachment Preview if selected
                    selectedAttachment?.let { att ->
                        FeedPendingAttachmentPreview(
                            attachment = att,
                            onRemove = { selectedAttachment = null }
                        )
                    }

                    // Story background color selector when posting text-only
                    if (selectedAttachment == null && (selectedTab == 0 || alsoShareToOtherTab)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.feedStoryBgColorLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(FEED_STORY_COLORS.indices.toList()) { idx ->
                                    val hex = FEED_STORY_COLORS[idx]
                                    val c = remember(hex) {
                                        runCatching { Color(android.graphics.Color.parseColor(hex)) }
                                            .getOrDefault(Color(0xFF0284C7))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(
                                                width = if (selectedColorIndex == idx) 2.5.dp else 1.dp,
                                                color = if (selectedColorIndex == idx) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f),
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColorIndex = idx },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selectedColorIndex == idx) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Optional cross-post toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { alsoShareToOtherTab = !alsoShareToOtherTab }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = alsoShareToOtherTab,
                            onCheckedChange = { alsoShareToOtherTab = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (selectedTab == 0) {
                                strings.feedCrosspostExploreText
                            } else {
                                strings.feedCrosspostHomeText
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Bottom toolbar: Attachment Button (mirrors ChatInputBar) + Cancel & Publish
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isPublishing) { showDialogAttachMenu = true }
                                    .testTag("btn_feed_attach")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = appStringResource("cd_attach_file_or_photo"),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.feedAttachmentLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            FeedAttachmentDropdownMenu(
                                expanded = showDialogAttachMenu,
                                onDismissRequest = { showDialogAttachMenu = false },
                                onPickFileOrImage = {
                                    attachmentTargetIsComment = false
                                    filePickerLauncher.launch(arrayOf("*/*"))
                                },
                                onPickVideoGallery = {
                                    attachmentTargetIsComment = false
                                    videoGalleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onTakeCameraPhoto = {
                                    attachmentTargetIsComment = false
                                    triggerCameraAction("PHOTO")
                                },
                                onRecordCameraVideo = {
                                    attachmentTargetIsComment = false
                                    triggerCameraAction("VIDEO")
                                },
                                takePhotoLabel = strings.takePhotoCamera
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(
                                onClick = { showCreateDialog = false },
                                enabled = !isPublishing,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.cancel)
                            }
                            Button(
                                onClick = {
                                    val trimmed = newPostText.trim()
                                    val attUri = selectedAttachment?.uri
                                    if (trimmed.isNotBlank() || attUri != null) {
                                        val bgHex = FEED_STORY_COLORS.getOrElse(selectedColorIndex) { "#0284C7" }
                                        viewModel.publishFeedPost(
                                            text = trimmed,
                                            mediaUri = attUri,
                                            backgroundColorHex = bgHex,
                                            targetTab = selectedTab,
                                            alsoShareToOther = alsoShareToOtherTab,
                                            accountJid = selectedFeedAccountJid
                                        )
                                        newPostText = ""
                                        selectedAttachment = null
                                        alsoShareToOtherTab = false
                                        showCreateDialog = false
                                    }
                                },
                                enabled = !isPublishing &&
                                    (newPostText.isNotBlank() || selectedAttachment != null) &&
                                    !(selectedTab == 1 && isSelectedAccountBannedFromJelajah),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_publish_post")
                            ) {
                                if (isPublishing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(strings.publishPostBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Fullscreen Story Viewer when clicking Story rings or Story cards
    if (activeViewingStoryGroup != null) {
        StoryViewerDialog(
            storyGroup = activeViewingStoryGroup,
            onDismiss = { viewingStoryGroupTarget = null },
            onMarkViewed = { viewModel.markStoryViewed(it) },
            onDeleteStory = { viewModel.deleteStory(it) },
            onReplyClick = { jid, name ->
                viewingStoryGroupTarget = null
                onStartDirectChat(jid, name)
            }
        )
    }

    // Video Player Dialog for Jelajah/Feed videos
    activeVideoPlayerPost?.let { videoPost ->
        val src = videoPost.mediaUrl
        if (!src.isNullOrBlank()) {
            ChatVideoPlayerDialog(
                videoSource = src,
                title = videoPost.authorName,
                onDismiss = { activeVideoPlayerPost = null },
                onOpenExternal = {
                    MediaUrlUtils.openExternalUrl(context, uriHandler, src, strings.cannotOpenUrlToast)
                }
            )
        }
    }

    // Video Player Dialog for comment video attachments
    activeCommentVideoSource?.let { (authorName, src) ->
        if (src.isNotBlank()) {
            ChatVideoPlayerDialog(
                videoSource = src,
                title = authorName,
                onDismiss = { activeCommentVideoSource = null },
                onOpenExternal = {
                    MediaUrlUtils.openExternalUrl(context, uriHandler, src, strings.cannotOpenUrlToast)
                }
            )
        }
    }

    // Fullscreen Image Dialog for non-story Feed images
    activeFullscreenImageUrl?.let { imgUrl ->
        Dialog(
            onDismissRequest = { activeFullscreenImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { activeFullscreenImageUrl = null }
            ) {
                AsyncImage(
                    model = imgUrl,
                    contentDescription = strings.imagePreviewDesc,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { activeFullscreenImageUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = strings.close, tint = Color.White)
                }
            }
        }
    }

    if (showModerationPanel && googleAdminState.isAdmin) {
        JelajahModerationPanelDialog(
            adminEmail = googleAdminState.email,
            reports = jelajahReports,
            bannedUsers = jelajahBannedUsers,
            onDeleteReportedPost = { postId -> viewModel.deleteJelajahPost(postId) },
            onDeleteReportedComment = { postId, commentId -> viewModel.deleteJelajahComment(postId, commentId) },
            onUpdateReportStatus = { reportId, status -> viewModel.updateJelajahReportStatus(reportId, status) },
            onDeleteReport = { reportId -> viewModel.deleteJelajahReport(reportId) },
            onRequestBanUser = { jid, reason -> banDialogTarget = jid to reason },
            onUnbanUser = { jid -> viewModel.unbanJelajahUser(jid) },
            onDismiss = { showModerationPanel = false }
        )
    }

    banDialogTarget?.let { (targetJid, defaultReason) ->
        JelajahBanUserDialog(
            targetJid = targetJid,
            initialReason = defaultReason,
            onConfirm = { reason ->
                viewModel.banJelajahUser(targetJid, reason)
                banDialogTarget = null
            },
            onDismiss = { banDialogTarget = null }
        )
    }

    reportDialogTarget?.let { (post, comment) ->
        JelajahReportDialog(
            targetAuthorName = comment?.authorName ?: post.authorName,
            isComment = comment != null,
            onConfirm = { reason ->
                viewModel.reportJelajahContent(post = post, reason = reason, comment = comment)
                reportDialogTarget = null
            },
            onDismiss = { reportDialogTarget = null }
        )
    }

    adminDeleteConfirmPostId?.let { targetPostId ->
        JelajahAdminDeleteConfirmDialog(
            title = "Hapus Postingan Jelajah?",
            message = "Postingan ini akan dihapus permanen dari Jelajah untuk semua pengguna.",
            onConfirm = {
                viewModel.deleteJelajahPost(targetPostId)
                adminDeleteConfirmPostId = null
            },
            onDismiss = { adminDeleteConfirmPostId = null }
        )
    }

    adminDeleteConfirmComment?.let { (targetPostId, targetCommentId) ->
        JelajahAdminDeleteConfirmDialog(
            title = "Hapus Komentar?",
            message = "Komentar ini akan dihapus permanen dari postingan Jelajah.",
            onConfirm = {
                viewModel.deleteJelajahComment(targetPostId, targetCommentId)
                adminDeleteConfirmComment = null
            },
            onDismiss = { adminDeleteConfirmComment = null }
        )
    }
}

@Composable
private fun FeedAttachmentDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onPickFileOrImage: () -> Unit,
    onPickVideoGallery: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onRecordCameraVideo: () -> Unit,
    takePhotoLabel: String
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest
    ) {
        DropdownMenuItem(
            text = { Text(appStringResource("menu_pick_file_or_image")) },
            leadingIcon = {
                Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            modifier = Modifier.testTag("feed_menu_attach_file"),
            onClick = {
                onDismissRequest()
                onPickFileOrImage()
            }
        )
        DropdownMenuItem(
            text = { Text(appStringResource("choose_video_gallery")) },
            leadingIcon = {
                Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            modifier = Modifier.testTag("feed_menu_attach_video_gallery"),
            onClick = {
                onDismissRequest()
                onPickVideoGallery()
            }
        )
        DropdownMenuItem(
            text = { Text(takePhotoLabel) },
            leadingIcon = {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            modifier = Modifier.testTag("feed_menu_attach_camera"),
            onClick = {
                onDismissRequest()
                onTakeCameraPhoto()
            }
        )
        DropdownMenuItem(
            text = { Text(appStringResource("record_video_camera")) },
            leadingIcon = {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            modifier = Modifier.testTag("feed_menu_attach_video_camera"),
            onClick = {
                onDismissRequest()
                onRecordCameraVideo()
            }
        )
    }
}

@Composable
private fun FeedQuickComposerCard(
    myAvatar: ByteArray?,
    myName: String,
    placeholder: String,
    showAttachMenu: Boolean,
    onShowAttachMenu: (Boolean) -> Unit,
    onOpenComposer: () -> Unit,
    onPickFileOrImage: () -> Unit,
    onPickVideoGallery: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onRecordCameraVideo: () -> Unit,
    takePhotoLabel: String
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.5.dp,
            pressedElevation = 4.dp
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeedAvatarCircle(
                name = myName,
                avatarBytes = myAvatar,
                sizeDp = 40
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenComposer)
                    .testTag("feed_quick_composer_input")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { onShowAttachMenu(true) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_feed_quick_attach")
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = appStringResource("cd_attach_file_or_photo"),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                FeedAttachmentDropdownMenu(
                    expanded = showAttachMenu,
                    onDismissRequest = { onShowAttachMenu(false) },
                    onPickFileOrImage = onPickFileOrImage,
                    onPickVideoGallery = onPickVideoGallery,
                    onTakeCameraPhoto = onTakeCameraPhoto,
                    onRecordCameraVideo = onRecordCameraVideo,
                    takePhotoLabel = takePhotoLabel
                )
            }
        }
    }
}

@Composable
private fun FeedStoriesTray(
    myStories: List<UserStory>,
    myAvatar: ByteArray?,
    myName: String,
    contactGroups: List<ContactStoryGroup>,
    onOpenMyStories: () -> Unit,
    onOpenContactStories: (String) -> Unit,
    onCreateStory: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.5.dp,
            pressedElevation = 4.dp
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Stories",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (myStories.isNotEmpty()) {
                    item(key = "tray_my_story") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clickable(onClick = onOpenMyStories)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .border(2.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    .padding(3.dp)
                            ) {
                                FeedAvatarCircle(name = myName, avatarBytes = myAvatar, sizeDp = 48)
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .clickable(onClick = onCreateStory),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = strings.addStatusDesc,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.myStatus,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                items(contactGroups.distinctBy { it.jid }, key = { it.jid }) { group ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(64.dp)
                            .clickable { onOpenContactStories(group.jid) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .border(
                                    width = 2.5.dp,
                                    color = if (group.hasUnseen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                        ) {
                            FeedAvatarCircle(name = group.name, avatarBytes = group.avatar, sizeDp = 48)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (group.hasUnseen) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedPendingAttachmentPreview(
    attachment: PendingAttachment,
    onRemove: () -> Unit,
    previewHeightDp: Int = 170
) {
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

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            when {
                isImage -> {
                    AsyncImage(
                        model = attachment.uri,
                        contentDescription = attachment.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeightDp.dp)
                    )
                }
                isVideo -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(previewHeightDp.dp)
                    ) {
                        VideoFrameThumbnail(
                            source = attachment.uri,
                            modifier = Modifier.fillMaxSize(),
                            showPlayBadge = true,
                            showDurationBadge = true,
                            badgeSize = 36.dp
                        )
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 44.dp, start = 12.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attachment.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = attachment.mimeType,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = com.ndregil.inchat.ui.i18n.LocalAppStrings.current.feedRemoveAttachmentDesc,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedPostCard(
    post: FeedPost,
    myJid: String,
    ownJids: Set<String> = emptySet(),
    showCommentButton: Boolean = true,
    isJelajahAdmin: Boolean = false,
    isAuthorBanned: Boolean = false,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onFollowClick: () -> Unit,
    onSendMessageClick: (() -> Unit)? = null,
    onDeleteStoryClick: (() -> Unit)? = null,
    onAdminDeletePostClick: (() -> Unit)? = null,
    onAdminBanAuthorClick: (() -> Unit)? = null,
    onAdminUnbanAuthorClick: (() -> Unit)? = null,
    onReportPostClick: (() -> Unit)? = null,
    onMediaClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val cleanMyJid = myJid.trim().substringBefore("/").lowercase()
    val authorBare = post.authorJid.trim().substringBefore("/").lowercase()
    val isMyPost = (cleanMyJid.isNotBlank() && authorBare.equals(cleanMyJid, ignoreCase = true)) ||
        ownJids.contains(authorBare)
    val canFollowAuthor = !isMyPost &&
        authorBare.contains("@") &&
        !authorBare.equals(com.ndregil.inchat.data.repository.XmppRepository.JELAJAH_MUC_JID, ignoreCase = true)
    val canMessageAuthor = canFollowAuthor && onSendMessageClick != null
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    var showModMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.5.dp,
            pressedElevation = 4.dp
        ),
        border = BorderStroke(
            width = 1.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("feed_post_card_${post.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    FeedAvatarCircle(
                        name = post.authorName,
                        avatarBytes = post.authorAvatar,
                        sizeDp = 40
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = post.authorName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (post.source == FeedSource.STORY) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)
                                }
                            ) {
                                Text(
                                    text = if (post.source == FeedSource.STORY) strings.feedStoryBadgeLabel else strings.feedTabJelajah,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (post.source == FeedSource.STORY) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val timestampStr = sdf.format(Date(post.timestamp))
                        Text(
                            text = if (isMyPost && ownJids.size > 1 && authorBare.isNotBlank()) {
                                "$authorBare • $timestampStr"
                            } else {
                                timestampStr
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDeleteStoryClick != null) {
                        IconButton(
                            onClick = onDeleteStoryClick,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = strings.delete,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else if (canFollowAuthor) {
                        TextButton(
                            onClick = onFollowClick,
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("btn_follow_${post.authorJid}")
                        ) {
                            Text(
                                text = if (post.isFollowing) strings.unfollowAction else strings.followAction,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (isJelajahAdmin) {
                        Box {
                            IconButton(
                                onClick = { showModMenu = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_moderate_post_${post.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "Moderasi Postingan",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showModMenu,
                                onDismissRequest = { showModMenu = false }
                            ) {
                                if (onAdminDeletePostClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Hapus Postingan (Admin)") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        modifier = Modifier.testTag("menu_admin_delete_post_${post.id}"),
                                        onClick = {
                                            showModMenu = false
                                            onAdminDeletePostClick()
                                        }
                                    )
                                }
                                if (isAuthorBanned && onAdminUnbanAuthorClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Buka Blokir Penulis") },
                                        leadingIcon = {
                                            Icon(Icons.Default.LockOpen, contentDescription = null)
                                        },
                                        modifier = Modifier.testTag("menu_admin_unban_post_${post.id}"),
                                        onClick = {
                                            showModMenu = false
                                            onAdminUnbanAuthorClick()
                                        }
                                    )
                                } else if (onAdminBanAuthorClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Blokir Penulis") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Block,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        modifier = Modifier.testTag("menu_admin_ban_post_${post.id}"),
                                        onClick = {
                                            showModMenu = false
                                            onAdminBanAuthorClick()
                                        }
                                    )
                                }
                            }
                        }
                    } else if (onReportPostClick != null && !isMyPost) {
                        IconButton(
                            onClick = onReportPostClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_report_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Laporkan Postingan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Body / Media Rendering
            when (post.mediaType) {
                FeedMediaType.IMAGE -> {
                    if (!post.mediaUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 280.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(onClick = onMediaClick)
                        ) {
                            AsyncImage(
                                model = post.mediaUrl,
                                contentDescription = strings.imagePreviewDesc,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 160.dp, max = 280.dp)
                            )
                        }
                    }
                    if (post.text.isNotBlank()) {
                        LinkifiedText(
                            text = post.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                FeedMediaType.VIDEO -> {
                    if (!post.mediaUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onMediaClick)
                        ) {
                            VideoFrameThumbnail(
                                source = post.mediaUrl,
                                modifier = Modifier.fillMaxSize(),
                                showPlayBadge = true,
                                showDurationBadge = true,
                                badgeSize = 42.dp
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = appStringResource("story_video_label"),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (post.text.isNotBlank()) {
                        LinkifiedText(
                            text = post.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                FeedMediaType.FILE -> {
                    val fileMediaUrl = post.mediaUrl
                    if (!fileMediaUrl.isNullOrBlank()) {
                        val label = post.fileName?.takeIf { it.isNotBlank() }
                            ?: fileMediaUrl.substringAfterLast('/').substringBefore('?').ifBlank { strings.defaultFileLabel }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onMediaClick)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (post.text.isNotBlank()) {
                        LinkifiedText(
                            text = post.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                FeedMediaType.TEXT -> {
                    val bgHex = post.backgroundColorHex
                    if (!bgHex.isNullOrBlank() && post.source == FeedSource.STORY) {
                        val bgColor = remember(bgHex) {
                            runCatching { Color(android.graphics.Color.parseColor(bgHex)) }
                                .getOrDefault(Color(0xFF0284C7))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 128.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .clickable(enabled = post.storyRef != null, onClick = onMediaClick)
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = post.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (post.text.isNotBlank()) {
                        LinkifiedText(
                            text = post.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                thickness = 1.dp
            )

            // Interaction row (Like, Comment, Send Message, Share — icon only)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onLikeClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_like_${post.id}")
                ) {
                    BadgedBox(
                        badge = {
                            if (post.likesCount > 0) {
                                Badge(
                                    containerColor = if (post.isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (post.isLiked) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                ) {
                                    Text(
                                        text = if (post.likesCount > 99) "99+" else post.likesCount.toString(),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (post.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = strings.likeAction,
                            tint = if (post.isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (showCommentButton) {
                    IconButton(
                        onClick = onCommentClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_comment_${post.id}")
                    ) {
                        BadgedBox(
                            badge = {
                                if (post.comments.isNotEmpty()) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = if (post.comments.size > 99) "99+" else post.comments.size.toString(),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = strings.commentAction,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                if (canMessageAuthor) {
                    IconButton(
                        onClick = { onSendMessageClick?.invoke() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_send_message_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = strings.feedSendMessageBtn,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_share_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = strings.shareAction,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedAvatarCircle(
    name: String,
    avatarBytes: ByteArray?,
    sizeDp: Int
) {
    val bmp = remember(avatarBytes) {
        avatarBytes?.takeIf { it.isNotEmpty() }?.let {
            runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull()
        }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.take(1).uppercase().ifBlank { "?" },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun FeedAccountSelectorRow(
    savedAccounts: List<XmppAccount>,
    selectedAccountJid: String?,
    onSelectAccountJid: (String) -> Unit,
    accountConnectionStatuses: Map<String, ConnectionStatus>,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    if (savedAccounts.size <= 1) return

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_row"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "${testTagPrefix}_label") {
            Text(
                text = strings.postAsAccountPrefix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 2.dp)
            )
        }
        items(
            items = savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() },
            key = { it.jid.trim().substringBefore("/").lowercase() }
        ) { acc ->
            val cleanJid = acc.jid.trim().substringBefore("/").lowercase()
            val isSelected = selectedAccountJid.equals(cleanJid, ignoreCase = true)
            val isConnected = accountConnectionStatuses[cleanJid] == ConnectionStatus.CONNECTED
            FilterChip(
                selected = isSelected,
                onClick = { onSelectAccountJid(cleanJid) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) Color(0xFF22C55E) else Color(0xFF9CA3AF))
                    )
                },
                label = {
                    Text(
                        text = cleanJid,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                modifier = Modifier.testTag("${testTagPrefix}_$cleanJid")
            )
        }
    }
}

@Composable
private fun FeedCommentsFullScreenView(
    post: FeedPost,
    targetCommentId: String? = null,
    myNickname: String = "",
    savedAccounts: List<XmppAccount> = emptyList(),
    selectedAccountJid: String? = null,
    onSelectAccountJid: ((String) -> Unit)? = null,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    commentText: String,
    onCommentTextChange: (String) -> Unit,
    pendingAttachment: PendingAttachment?,
    onRemoveAttachment: () -> Unit,
    replyingToComment: FeedComment?,
    onReplyToComment: (FeedComment) -> Unit,
    onCancelReply: () -> Unit,
    onLikeComment: (FeedComment) -> Unit,
    isJelajahAdmin: Boolean = false,
    isJelajahPost: Boolean = false,
    isJelajahBanned: Boolean = false,
    onAdminDeleteComment: (FeedComment) -> Unit = {},
    onAdminBanCommentAuthor: (FeedComment) -> Unit = {},
    onReportComment: (FeedComment) -> Unit = {},
    avatarForJid: (String) -> ByteArray?,
    showAttachMenu: Boolean,
    onShowAttachMenu: (Boolean) -> Unit,
    isSendingComment: Boolean,
    onPickFileOrImage: () -> Unit,
    onPickVideoGallery: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onRecordCameraVideo: () -> Unit,
    onSendComment: () -> Unit,
    onPostMediaClick: () -> Unit,
    onCommentImageClick: (String) -> Unit,
    onCommentVideoClick: (String, String) -> Unit,
    onCommentFileClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val commentFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val uniqueComments = remember(post.comments) { post.comments.distinctBy { it.id } }
    val commentIds = remember(uniqueComments) { uniqueComments.map { it.id }.toSet() }
    val rootComments = remember(uniqueComments, commentIds) {
        uniqueComments
            .filter { it.parentCommentId.isNullOrBlank() || !commentIds.contains(it.parentCommentId) }
            .sortedBy { it.timestamp }
    }
    val repliesByRoot = remember(uniqueComments, commentIds) {
        uniqueComments
            .filter { !it.parentCommentId.isNullOrBlank() && commentIds.contains(it.parentCommentId) }
            .sortedBy { it.timestamp }
            .groupBy { it.parentCommentId.orEmpty() }
    }
    val commentItemIndexMap = remember(rootComments, repliesByRoot) {
        val indexMap = HashMap<String, Int>()
        var itemIdx = 2 // 0 = comment_post_summary, 1 = comment_section_divider
        rootComments.forEach { root ->
            indexMap[root.id] = itemIdx++
            repliesByRoot[root.id].orEmpty().forEach { reply ->
                indexMap[reply.id] = itemIdx++
            }
        }
        indexMap
    }

    LaunchedEffect(replyingToComment?.id) {
        if (replyingToComment != null) {
            runCatching { commentFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    LaunchedEffect(post.id, targetCommentId, uniqueComments.size) {
        if (uniqueComments.isNotEmpty() && replyingToComment == null) {
            val targetedIdx = targetCommentId?.takeIf { it.isNotBlank() }?.let { commentItemIndexMap[it] }
            if (targetedIdx != null) {
                try {
                    listState.animateScrollToItem(targetedIdx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val safeIdx = targetedIdx.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                    runCatching { listState.scrollToItem(safeIdx) }
                }
            } else {
                val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                if (lastIdx > 0) {
                    try {
                        listState.animateScrollToItem(lastIdx)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        val fallbackIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        runCatching { listState.scrollToItem(fallbackIdx) }
                    }
                }
            }
        }
    }

    LaunchedEffect(isImeVisible) {
        if (isImeVisible && uniqueComments.isNotEmpty() && replyingToComment == null) {
            val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            if (lastIdx > 0) {
                try {
                    listState.animateScrollToItem(lastIdx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val fallbackIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    runCatching { listState.scrollToItem(fallbackIdx) }
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            // Full-screen Top Bar
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSendingComment,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_close_comments")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.close
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.commentAction} (${post.comments.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = post.authorName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Scrollable Post Summary + Facebook-style Threaded Comments List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "comment_post_summary") {
                    FeedCommentPostSummaryCard(
                        post = post,
                        onMediaClick = onPostMediaClick
                    )
                }

                item(key = "comment_section_divider") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${strings.commentAction} (${post.comments.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }
                }

                if (post.comments.isEmpty()) {
                    item(key = "empty_comments") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = strings.noCommentsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    rootComments.forEach { rootComment ->
                        item(key = "root_${rootComment.id}") {
                            CommentItem(
                                comment = rootComment,
                                avatarBytes = avatarForJid(rootComment.authorJid),
                                isReply = false,
                                isHighlighted = !targetCommentId.isNullOrBlank() && rootComment.id == targetCommentId,
                                myNickname = myNickname,
                                onLikeClick = { onLikeComment(rootComment) },
                                onReplyClick = { onReplyToComment(rootComment) },
                                isJelajahAdmin = isJelajahAdmin,
                                showReportAction = isJelajahPost && !isJelajahBanned,
                                onAdminDeleteClick = { onAdminDeleteComment(rootComment) },
                                onAdminBanClick = { onAdminBanCommentAuthor(rootComment) },
                                onReportClick = { onReportComment(rootComment) },
                                onImageClick = onCommentImageClick,
                                onVideoClick = { url -> onCommentVideoClick(rootComment.authorName, url) },
                                onFileClick = onCommentFileClick
                            )
                        }
                        val replies = repliesByRoot[rootComment.id].orEmpty()
                        items(replies, key = { "reply_${it.id}" }) { reply ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 24.dp)
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    CommentItem(
                                        comment = reply,
                                        avatarBytes = avatarForJid(reply.authorJid),
                                        isReply = true,
                                        isHighlighted = !targetCommentId.isNullOrBlank() && reply.id == targetCommentId,
                                        myNickname = myNickname,
                                        onLikeClick = { onLikeComment(reply) },
                                        onReplyClick = { onReplyToComment(reply) },
                                        isJelajahAdmin = isJelajahAdmin,
                                        showReportAction = isJelajahPost && !isJelajahBanned,
                                        onAdminDeleteClick = { onAdminDeleteComment(reply) },
                                        onAdminBanClick = { onAdminBanCommentAuthor(reply) },
                                        onReportClick = { onReportComment(reply) },
                                        onImageClick = onCommentImageClick,
                                        onVideoClick = { url -> onCommentVideoClick(reply.authorName, url) },
                                        onFileClick = onCommentFileClick
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Comment Input Bar with Reply Banner + Attachment Button
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    if (isSendingComment) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                        )
                    }

                    if (replyingToComment != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${strings.feedReplyingToPrefix} ${replyingToComment.authorName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val snippet = replyingToComment.text.ifBlank {
                                        replyingToComment.fileName ?: strings.feedAttachmentLabel
                                    }
                                    Text(
                                        text = snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onCancelReply,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_cancel_reply_comment")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.cancel,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (pendingAttachment != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            FeedPendingAttachmentPreview(
                                attachment = pendingAttachment,
                                onRemove = onRemoveAttachment,
                                previewHeightDp = 115
                            )
                        }
                    }

                    if (savedAccounts.size > 1 && onSelectAccountJid != null) {
                        FeedAccountSelectorRow(
                            savedAccounts = savedAccounts,
                            selectedAccountJid = selectedAccountJid,
                            onSelectAccountJid = onSelectAccountJid,
                            accountConnectionStatuses = accountConnectionStatuses,
                            testTagPrefix = "feed_comment_account",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    if (isJelajahBanned) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Akun Anda sedang diblokir dari mengirim komentar di Jelajah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box {
                                IconButton(
                                    onClick = { onShowAttachMenu(true) },
                                    enabled = !isSendingComment,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_comment_attach")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AttachFile,
                                        contentDescription = appStringResource("cd_attach_file_or_photo"),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                FeedAttachmentDropdownMenu(
                                    expanded = showAttachMenu,
                                    onDismissRequest = { onShowAttachMenu(false) },
                                    onPickFileOrImage = onPickFileOrImage,
                                    onPickVideoGallery = onPickVideoGallery,
                                    onTakeCameraPhoto = onTakeCameraPhoto,
                                    onRecordCameraVideo = onRecordCameraVideo,
                                    takePhotoLabel = strings.takePhotoCamera
                                )
                            }

                            OutlinedTextField(
                                value = commentText,
                                onValueChange = onCommentTextChange,
                                placeholder = {
                                    Text(
                                        text = if (replyingToComment != null) {
                                            "${strings.feedReplyToPlaceholderPrefix} ${replyingToComment.authorName}..."
                                        } else {
                                            strings.writeCommentPlaceholder
                                        },
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                maxLines = 4,
                                enabled = !isSendingComment,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(commentFocusRequester)
                                    .testTag("input_new_comment"),
                                shape = RoundedCornerShape(22.dp)
                            )

                            FilledIconButton(
                                onClick = onSendComment,
                                enabled = !isSendingComment && (commentText.isNotBlank() || pendingAttachment != null),
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("btn_send_comment")
                            ) {
                                if (isSendingComment) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = strings.sendCommentBtn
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

@Composable
private fun FeedCommentPostSummaryCard(
    post: FeedPost,
    onMediaClick: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp,
            pressedElevation = 4.dp
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FeedAvatarCircle(name = post.authorName, avatarBytes = post.authorAvatar, sizeDp = 36)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sdf.format(Date(post.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (post.text.isNotBlank()) {
                LinkifiedText(
                    text = post.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            when (post.mediaType) {
                FeedMediaType.IMAGE -> {
                    if (!post.mediaUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = post.mediaUrl,
                            contentDescription = strings.imagePreviewDesc,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 200.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onMediaClick)
                        )
                    }
                }
                FeedMediaType.VIDEO -> {
                    if (!post.mediaUrl.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onMediaClick)
                        ) {
                            VideoFrameThumbnail(
                                source = post.mediaUrl,
                                modifier = Modifier.fillMaxSize(),
                                showPlayBadge = true,
                                showDurationBadge = true,
                                badgeSize = 36.dp
                            )
                        }
                    }
                }
                FeedMediaType.FILE -> {
                    val summaryFileMediaUrl = post.mediaUrl
                    if (!summaryFileMediaUrl.isNullOrBlank()) {
                        val label = post.fileName?.takeIf { it.isNotBlank() }
                            ?: summaryFileMediaUrl.substringAfterLast('/').substringBefore('?').ifBlank { strings.defaultFileLabel }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onMediaClick)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                FeedMediaType.TEXT -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommentItem(
    comment: FeedComment,
    avatarBytes: ByteArray? = null,
    isReply: Boolean = false,
    isHighlighted: Boolean = false,
    myNickname: String = "",
    onLikeClick: () -> Unit = {},
    onReplyClick: () -> Unit = {},
    isJelajahAdmin: Boolean = false,
    showReportAction: Boolean = false,
    onAdminDeleteClick: () -> Unit = {},
    onAdminBanClick: () -> Unit = {},
    onReportClick: () -> Unit = {},
    onImageClick: (String) -> Unit = {},
    onVideoClick: (String) -> Unit = {},
    onFileClick: (String) -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val sdf = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        FeedAvatarCircle(
            name = comment.authorName,
            avatarBytes = avatarBytes,
            sizeDp = if (isReply) 28 else 34
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isHighlighted) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(
                    width = if (isHighlighted) 1.8.dp else 1.2.dp,
                    color = if (isHighlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = comment.authorName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!comment.replyToAuthorName.isNullOrBlank()) {
                            Text(
                                text = "↳ @${comment.replyToAuthorName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val commentMediaUrl = comment.mediaUrl
                    if (!commentMediaUrl.isNullOrBlank()) {
                        when (comment.mediaType) {
                            FeedMediaType.IMAGE -> {
                                AsyncImage(
                                    model = commentMediaUrl,
                                    contentDescription = strings.imagePreviewDesc,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp, max = 220.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onImageClick(commentMediaUrl) }
                                )
                            }
                            FeedMediaType.VIDEO -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(175.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onVideoClick(commentMediaUrl) }
                                ) {
                                    VideoFrameThumbnail(
                                        source = commentMediaUrl,
                                        modifier = Modifier.fillMaxSize(),
                                        showPlayBadge = true,
                                        showDurationBadge = true,
                                        badgeSize = 38.dp
                                    )
                                }
                            }
                            FeedMediaType.FILE, FeedMediaType.TEXT -> {
                                val label = comment.fileName?.takeIf { it.isNotBlank() }
                                    ?: commentMediaUrl.substringAfterLast('/').substringBefore('?').ifBlank { strings.defaultFileLabel }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onFileClick(commentMediaUrl) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (comment.text.isNotBlank()) {
                        LinkifiedText(
                            text = comment.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            enableMentions = true,
                            myNickname = myNickname
                        )
                    }
                }
            }

            // Facebook-style action row: Timestamp • Suka • Balas • Admin/Laporkan
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = sdf.format(Date(comment.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(end = 6.dp)
                )

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onLikeClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("btn_like_comment_${comment.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (comment.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = strings.likeAction,
                            tint = if (comment.isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (comment.likesCount > 0) {
                                "${strings.likeAction} (${comment.likesCount})"
                            } else {
                                strings.likeAction
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (comment.isLiked) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (comment.isLiked) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onReplyClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("btn_reply_comment_${comment.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Reply,
                            contentDescription = strings.feedReplyBtn,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = strings.feedReplyBtn,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isJelajahAdmin) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onAdminDeleteClick)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("btn_admin_delete_comment_${comment.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Hapus",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (comment.authorJid.trim().substringBefore("/").length >= 3) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onAdminBanClick)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("btn_admin_ban_comment_${comment.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Blokir",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else if (showReportAction) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onReportClick)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("btn_report_comment_${comment.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Laporkan",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedIconTab(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Tab(
        selected = selected,
        onClick = onClick,
        selectedContentColor = MaterialTheme.colorScheme.primary,
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tint,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TemukanSearchCard(
    query: String,
    onQueryChange: (String) -> Unit,
    searchState: Xep0055SearchState,
    onSelectService: (String) -> Unit,
    onSearch: () -> Unit,
    strings: com.ndregil.inchat.ui.i18n.AppStrings
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.5.dp,
            pressedElevation = 4.dp
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.PersonSearch,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.feedSearchXmppTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = appStringResource("feed_discover_service_label", searchState.activeService),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Nama, username, email, atau JID...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Hapus")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (query.isNotBlank()) {
                                keyboardController?.hide()
                                onSearch()
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_xep0055_query")
                )

                FilledIconButton(
                    onClick = {
                        keyboardController?.hide()
                        onSearch()
                    },
                    enabled = query.isNotBlank() && !searchState.isSearching,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("btn_xep0055_search")
                ) {
                    if (searchState.isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.Search, contentDescription = "Cari")
                    }
                }
            }

            if (searchState.discoveredServices.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(searchState.discoveredServices.distinct(), key = { "svc_$it" }) { service ->
                        val isSelected = service.equals(searchState.activeService, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectService(service) },
                            label = {
                                Text(
                                    text = service,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Xep0055UserResultCard(
    user: Xep0055UserResult,
    avatarBytes: ByteArray?,
    isAlreadyContact: Boolean,
    isFollowing: Boolean,
    isAddingContact: Boolean,
    onFollowClick: () -> Unit,
    onAddContactClick: () -> Unit,
    onChatClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.5.dp,
            pressedElevation = 4.dp
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_xep0055_${user.jid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeedAvatarCircle(
                    name = user.displayName.ifBlank { user.username },
                    avatarBytes = avatarBytes,
                    sizeDp = 46
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName.ifBlank { user.username },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = user.jid,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val userEmail = user.email
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onFollowClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_xep0055_follow_${user.jid}")
                ) {
                    Text(
                        text = if (isFollowing) "Mengikuti" else "Ikuti",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onAddContactClick,
                    enabled = !isAlreadyContact && !isAddingContact,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_xep0055_add_${user.jid}")
                ) {
                    Icon(
                        imageVector = if (isAlreadyContact) Icons.Default.Check else Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isAlreadyContact) "Kontak" else "Tambah",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onChatClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_xep0055_chat_${user.jid}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Chat",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

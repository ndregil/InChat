package com.ndregil.inchat.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Badge
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.scale
import androidx.compose.material3.Switch
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.ndregil.inchat.util.VoiceRecorderManager
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalContext
import com.ndregil.inchat.R
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.ui.components.AccountDropdownSelector
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge as M3Badge
import androidx.compose.material3.HorizontalDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.TabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.data.model.CallInfo
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.ClientCapsBadge
import com.ndregil.inchat.ui.components.ClientCapsDialog
import com.ndregil.inchat.ui.components.ClientCapsIcon
import com.ndregil.inchat.ui.components.getClientPlatformColor
import com.ndregil.inchat.data.network.OmemoEncryptionManager
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.ui.components.JoinCreateRoomDialog
import com.ndregil.inchat.ui.components.MessageBubble
import com.ndregil.inchat.ui.components.OccupantRosterSheet
import com.ndregil.inchat.ui.components.RoomConfigurationDialog
import com.ndregil.inchat.ui.components.RoomItemCard
import com.ndregil.inchat.ui.components.StanzaConsoleSheet
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.semi3dGlassBackdrop
import com.ndregil.inchat.ui.theme.semi3dGlassSurface
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import kotlinx.coroutines.launch
import java.util.Locale

internal enum class RoomActionConfirmationType {
    DELETE_ROOM_OR_BOOKMARK,
    CLEAR_CHAT_HISTORY,
    LEAVE_ROOM,
    CLOSE_CONVERSATION,
    BLOCK_CONTACT
}

internal data class RoomActionDialogUiData(
    val title: String,
    val message: String,
    val confirmText: String,
    val isDestructive: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiRoomMainScreen(
    viewModel: XmppViewModel,
    initialNavIndex: Int = 5,
    initialAccountTab: Int = 1,
    onExitOnboarding: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var activeNavIndex by rememberSaveable { mutableIntStateOf(initialNavIndex) } // 0 = Rooms Chat, 1 = Direct Chat, 2 = Contacts, 3 = Directory, 4 = Settings
    var isDirectConversationOpen by rememberSaveable { mutableStateOf(false) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var showRoomMenu by remember { mutableStateOf(false) }
    val overlayState = remember { MultiRoomOverlayState() }
    var showAccountSettingsDirectly by rememberSaveable { mutableStateOf(initialNavIndex == 4) }
    var initialAccountTabSet by rememberSaveable { mutableIntStateOf(initialAccountTab) }
    var showBookmarksScreen by rememberSaveable { mutableStateOf(false) }
    var bookmarksOpenedFromSettings by rememberSaveable { mutableStateOf(false) }
    var showCustomThemeScreen by rememberSaveable { mutableStateOf(false) }
    var rosterSubTabRequest by rememberSaveable { mutableIntStateOf(1) }
    var rosterSubTabToken by rememberSaveable { mutableIntStateOf(0) }
    var pendingConfirmActionType by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomAccountJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomIsGroup by rememberSaveable { mutableStateOf(false) }

    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val connectionError by viewModel.connectionError.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val accountConnectionStatuses by viewModel.accountConnectionStatuses.collectAsStateWithLifecycle()
    val accountConnectionErrors by viewModel.accountConnectionErrors.collectAsStateWithLifecycle()
    val accountPresences by viewModel.accountPresences.collectAsStateWithLifecycle()
    val accountStatusMessages by viewModel.accountStatusMessages.collectAsStateWithLifecycle()
    val blockedJidsByAccount by viewModel.blockedJidsByAccount.collectAsStateWithLifecycle()
    val focusedConnectionStatus = remember(
        currentAccount.jid,
        currentAccount.isActive,
        accountConnectionStatuses,
        connectionStatus,
        savedAccounts.size
    ) {
        val key = currentAccount.jid.trim().substringBefore("/").lowercase()
        when {
            !currentAccount.isActive -> ConnectionStatus.DISCONNECTED
            key.isNotBlank() && accountConnectionStatuses.containsKey(key) ->
                accountConnectionStatuses[key] ?: ConnectionStatus.DISCONNECTED
            savedAccounts.size <= 1 -> connectionStatus
            else -> ConnectionStatus.DISCONNECTED
        }
    }
    val registrationState by viewModel.registrationState.collectAsStateWithLifecycle()
    val allRooms by viewModel.allRooms.collectAsStateWithLifecycle()
    val filteredRooms by viewModel.filteredRooms.collectAsStateWithLifecycle()
    val isDarkModeOverride by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val isDarkMode = isDarkModeOverride ?: systemDark

    val savedRooms by viewModel.savedRooms.collectAsStateWithLifecycle()
    val themePrefs by viewModel.themePreferences.collectAsStateWithLifecycle()
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val distinctSavedAccounts = remember(savedAccounts) {
        savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }
    }
    var selectedRoomAccountFilter by rememberSaveable { mutableStateOf("") }
    var selectedDirectAccountFilter by rememberSaveable { mutableStateOf("") }
    val effectiveRoomAccountFilter = remember(selectedRoomAccountFilter, distinctSavedAccounts) {
        val clean = selectedRoomAccountFilter.trim().substringBefore("/").lowercase()
        if (clean.isNotBlank() && distinctSavedAccounts.any {
                it.jid.trim().substringBefore("/").equals(clean, ignoreCase = true)
            }
        ) clean else ""
    }
    val effectiveDirectAccountFilter = remember(selectedDirectAccountFilter, distinctSavedAccounts) {
        val clean = selectedDirectAccountFilter.trim().substringBefore("/").lowercase()
        if (clean.isNotBlank() && distinctSavedAccounts.any {
                it.jid.trim().substringBefore("/").equals(clean, ignoreCase = true)
            }
        ) clean else ""
    }
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val messages by viewModel.activeRoomMessages.collectAsStateWithLifecycle()
    val directoryRooms by viewModel.directoryRooms.collectAsStateWithLifecycle()
    val directoryCurrentPage by viewModel.directoryCurrentPage.collectAsStateWithLifecycle()
    val directoryHasNextPage by viewModel.directoryHasNextPage.collectAsStateWithLifecycle()
    val directoryQuery by viewModel.directoryQuery.collectAsStateWithLifecycle()
    val hasLoadedDirectoryOnce by viewModel.hasLoadedDirectoryOnce.collectAsStateWithLifecycle()
    val isDirectoryLoading by viewModel.isDirectoryLoading.collectAsStateWithLifecycle()
    val replyingToMessage by viewModel.replyingToMessage.collectAsStateWithLifecycle()
    val inputFocusTrigger by viewModel.inputFocusTrigger.collectAsStateWithLifecycle()
    val backupStatus by viewModel.backupStatus.collectAsStateWithLifecycle()
    val isBackupLoading by viewModel.isBackupLoading.collectAsStateWithLifecycle()
    val currentInput by viewModel.currentInputText.collectAsStateWithLifecycle()
    val pendingInputCursor by viewModel.pendingInputCursor.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val discoverAccountJid by viewModel.discoverAccountJid.collectAsStateWithLifecycle()
    var joinCreatePreferredAccountJid by rememberSaveable { mutableStateOf("") }
    var joinCreatePreferredMucDomain by rememberSaveable { mutableStateOf("") }
    val isLoadingOlder by viewModel.isLoadingOlderMessages.collectAsStateWithLifecycle()
    val translationPrefs by viewModel.translationPreferences.collectAsStateWithLifecycle()
    val translatingMessageIds by viewModel.translatingMessageIds.collectAsStateWithLifecycle()
    val omemoEnabledJids by viewModel.omemoEnabledJids.collectAsStateWithLifecycle()
    val omemoEnabledCompositeKeys by viewModel.omemoEnabledCompositeKeys.collectAsStateWithLifecycle()
    val contactOmemoSupport by viewModel.contactOmemoSupport.collectAsStateWithLifecycle()
    val contactOmemoSupportComposite by viewModel.contactOmemoSupportComposite.collectAsStateWithLifecycle()
    val blockedJids by viewModel.blockedJids.collectAsStateWithLifecycle()
    val rosterContactsList by viewModel.rosterContacts.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val typingUsersByRoom by viewModel.typingUsersByRoom.collectAsStateWithLifecycle()
    val pendingDirectMucInvites by viewModel.pendingDirectMucInvites.collectAsStateWithLifecycle()
    val jingleFileTransfers by viewModel.jingleFileTransfers.collectAsStateWithLifecycle()
    var showInviteToRoomDialog by rememberSaveable { mutableStateOf(false) }
    var inviteTargetRoomJid by rememberSaveable { mutableStateOf("") }
    var inviteTargetAccountJid by rememberSaveable { mutableStateOf("") }
    var inviteRecipientJid by rememberSaveable { mutableStateOf("") }
    var inviteReasonText by rememberSaveable { mutableStateOf("") }
    var isSendingInvite by rememberSaveable { mutableStateOf(false) }
    var inviteErrorText by rememberSaveable { mutableStateOf<String?>(null) }

    val isOmemoActiveFor: (String, String?) -> Boolean = remember(omemoEnabledCompositeKeys, omemoEnabledJids, currentAccount.jid, activeRoom?.accountJid) {
        { targetJid, accountJid ->
            val cleanBare = targetJid.trim().substringBefore("/").lowercase()
            if (cleanBare.isBlank()) false
            else {
                val resolvedAcct = accountJid?.trim()?.substringBefore("/")?.lowercase()
                    ?.takeIf { it.isNotBlank() }
                    ?: activeRoom?.accountJid?.trim()?.substringBefore("/")?.lowercase()
                    ?: currentAccount.jid.trim().substringBefore("/").lowercase()
                val compKey = "$resolvedAcct|$cleanBare"
                omemoEnabledCompositeKeys.contains(compKey) ||
                    (resolvedAcct == currentAccount.jid.trim().substringBefore("/").lowercase() && omemoEnabledJids.contains(cleanBare)) ||
                    viewModel.isOmemoEnabledFor(cleanBare, resolvedAcct)
            }
        }
    }

    val groupRoomsList by viewModel.groupRooms.collectAsStateWithLifecycle()
    val activeGroupRooms = remember(groupRoomsList) { groupRoomsList.filter { it.isJoined } }
    val displayedRooms = remember(filteredRooms) {
        filteredRooms.filter { it.isJoined }
    }
    val activeWindows = remember(groupRoomsList, activeRoom?.jid, activeRoom?.accountJid, activeRoom?.isGroupChat) {
        val base = groupRoomsList
        val activeGroup = activeRoom?.takeIf { it.isGroupChat }
        val sameRoom: (XmppRoom, XmppRoom) -> Boolean = { a, b ->
            a.jid.equals(b.jid, ignoreCase = true) &&
                (a.accountJid.isBlank() || b.accountJid.isBlank() || a.accountJid.equals(b.accountJid, ignoreCase = true))
        }
        val combined = base.filter {
            it.isJoined || (activeGroup != null && sameRoom(it, activeGroup))
        }.toMutableList()
        if (activeGroup != null && combined.none { sameRoom(it, activeGroup) }) {
            val fromAll = groupRoomsList.find { sameRoom(it, activeGroup) } ?: activeGroup
            combined.add(fromAll)
        }
        combined
            .distinctBy { "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.lowercase()}" }
            .sortedWith(compareBy({ it.accountJid.lowercase() }, { it.jid.lowercase() }))
    }
    val roomPagerState = rememberPagerState(initialPage = 0) { activeWindows.size + 1 }
    val isDirectActive = isDirectConversationOpen && activeRoom?.let { !it.isGroupChat } == true
    val isInsideRoomConversation = activeNavIndex == 0 && (activeRoom?.isGroupChat == true && roomPagerState.currentPage > 0)
    val isChatMode = activeNavIndex == 0 || activeNavIndex == 1
    val showMainChatTabs = isChatMode && !isDirectActive && !isInsideRoomConversation

    LaunchedEffect(isInsideRoomConversation, isDirectActive) {
        if (isInsideRoomConversation || isDirectActive) {
            isSearchExpanded = false
        }
    }

    LaunchedEffect(activeNavIndex) {
        if (activeNavIndex != 0 && activeNavIndex != 1) {
            isSearchExpanded = false
            isDirectConversationOpen = false
        }
    }


    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    val isUploadingFile by viewModel.isUploadingFile.collectAsStateWithLifecycle()

    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            overlayState.pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                context = context,
                uri = it
            )
        }
    }

    val profileAvatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.updateAvatar(it) }
    }

    var pendingStoryMediaAccountJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStoryCameraPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStoryCameraVideoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStoryCameraAction by rememberSaveable { mutableStateOf<String?>(null) }
    val accountStoryMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetJid = pendingStoryMediaAccountJid
        pendingStoryMediaAccountJid = null
        if (uri != null) {
            viewModel.openMediaStoryComposer(uri, targetJid)
        }
    }
    val accountStoryTakePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val filePath = pendingStoryCameraPhotoPath
        val targetJid = pendingStoryMediaAccountJid
        pendingStoryCameraPhotoPath = null
        pendingStoryMediaAccountJid = null
        val capturedFile = filePath?.let { java.io.File(it) }
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            val contentUri = try {
                androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    capturedFile
                )
            } catch (_: Exception) {
                Uri.fromFile(capturedFile)
            }
            viewModel.openMediaStoryComposer(contentUri, targetJid)
        } else if (capturedFile != null && capturedFile.exists() && capturedFile.length() == 0L) {
            runCatching { capturedFile.delete() }
        }
    }
    val accountStoryCaptureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val filePath = pendingStoryCameraVideoPath
        val targetJid = pendingStoryMediaAccountJid
        pendingStoryCameraVideoPath = null
        pendingStoryMediaAccountJid = null
        val capturedFile = filePath?.let { java.io.File(it) }
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            val contentUri = try {
                androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    capturedFile
                )
            } catch (_: Exception) {
                Uri.fromFile(capturedFile)
            }
            viewModel.openMediaStoryComposer(contentUri, targetJid)
        } else if (capturedFile != null && capturedFile.exists() && capturedFile.length() == 0L) {
            runCatching { capturedFile.delete() }
        }
    }
    fun launchStoryCameraPhoto() {
        try {
            val photoFile = java.io.File(context.cacheDir, "story_cam_${System.currentTimeMillis()}.jpg")
            val photoUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingStoryCameraPhotoPath = photoFile.absolutePath
            accountStoryTakePictureLauncher.launch(photoUri)
        } catch (_: Exception) {
            pendingStoryCameraPhotoPath?.let { path -> runCatching { java.io.File(path).delete() } }
            pendingStoryCameraPhotoPath = null
            pendingStoryMediaAccountJid = null
            Toast.makeText(context, strings.cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }
    fun launchStoryCameraVideo() {
        try {
            val videoFile = java.io.File(context.cacheDir, "story_vid_${System.currentTimeMillis()}.mp4")
            val videoUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )
            pendingStoryCameraVideoPath = videoFile.absolutePath
            accountStoryCaptureVideoLauncher.launch(videoUri)
        } catch (_: Exception) {
            pendingStoryCameraVideoPath?.let { path -> runCatching { java.io.File(path).delete() } }
            pendingStoryCameraVideoPath = null
            pendingStoryMediaAccountJid = null
            Toast.makeText(context, strings.cameraUnavailable, Toast.LENGTH_SHORT).show()
        }
    }
    val accountStoryCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val action = pendingStoryCameraAction
        pendingStoryCameraAction = null
        if (isGranted) {
            if (action == "VIDEO") launchStoryCameraVideo() else launchStoryCameraPhoto()
        } else {
            pendingStoryMediaAccountJid = null
            Toast.makeText(context, strings.cameraPermissionRequiredToast, Toast.LENGTH_SHORT).show()
        }
    }
    fun requestStoryCamera(mode: String, targetJid: String) {
        pendingStoryMediaAccountJid = targetJid
        pendingStoryCameraAction = mode
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            pendingStoryCameraAction = null
            if (mode == "VIDEO") launchStoryCameraVideo() else launchStoryCameraPhoto()
        } else {
            accountStoryCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val roomMessages = remember(messages, themePrefs.showRoomPresenceMessages) {
        messages.filter {
            it.messageType != com.ndregil.inchat.data.model.MessageType.WHISPER &&
            (themePrefs.showRoomPresenceMessages || (
                it.messageType != com.ndregil.inchat.data.model.MessageType.SYSTEM_JOIN &&
                it.messageType != com.ndregil.inchat.data.model.MessageType.SYSTEM_LEAVE &&
                it.messageType != com.ndregil.inchat.data.model.MessageType.SYSTEM_STATUS
            ))
        }
    }

    // Handle token-based navigation for whispered notifications from status bar
    val whisperNotificationToken by viewModel.whisperNotificationToken.collectAsStateWithLifecycle()
    LaunchedEffect(whisperNotificationToken, activeWindows.size) {
        val token = whisperNotificationToken ?: return@LaunchedEffect
        val targetRoomJid = token.roomJid.trim()
        val senderNick = token.senderNickname.trim()
        val targetAcct = token.accountJid.trim().lowercase()
        if (targetRoomJid.isBlank() || senderNick.isBlank()) {
            viewModel.consumeWhisperNotificationToken()
            return@LaunchedEffect
        }

        // 1. Switch immediately to the room chat tab
        activeNavIndex = 0
        showBookmarksScreen = false
        showCustomThemeScreen = false
        showAccountSettingsDirectly = false
        isDirectConversationOpen = false

        // 2. Resolve occupant using account-scoped composite key first
        val normRoomJid = targetRoomJid.lowercase()
        val compositeKey = if (targetAcct.isNotBlank()) "$targetAcct|$normRoomJid" else ""
        val found = viewModel.activeRoomOccupants.value.find {
            it.nickname.equals(senderNick, ignoreCase = true)
        } ?: (if (compositeKey.isNotBlank()) viewModel.allRoomOccupants.value[compositeKey] else null)?.find {
            it.nickname.equals(senderNick, ignoreCase = true)
        } ?: viewModel.allRoomOccupants.value[targetRoomJid]?.find {
            it.nickname.equals(senderNick, ignoreCase = true)
        } ?: viewModel.allRoomOccupants.value[normRoomJid]?.find {
            it.nickname.equals(senderNick, ignoreCase = true)
        } ?: com.ndregil.inchat.data.model.RoomOccupant(
            nickname = senderNick,
            jid = "$targetRoomJid/$senderNick"
        )

        // 3. Set whisper target and expand the floating bubble
        viewModel.setWhisperTarget(found, roomJid = targetRoomJid, accountJid = targetAcct)

        // 4. Scroll HorizontalPager to target room page matching both roomJid and accountJid
        val targetIdx = activeWindows.indexOfFirst {
            it.jid.equals(targetRoomJid, ignoreCase = true) &&
                (targetAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(targetAcct, ignoreCase = true))
        }
        if (targetIdx >= 0) {
            val targetPage = targetIdx + 1
            if (targetPage in 0 until roomPagerState.pageCount) {
                roomPagerState.scrollToPage(targetPage)
            }
            // 5. Consume token only once the room page exists and navigation completed
            viewModel.consumeWhisperNotificationToken()
        }
    }

    // Handle token-based navigation for Feed notifications from status bar
    val feedNotificationToken by viewModel.feedNotificationToken.collectAsStateWithLifecycle()
    var lastHandledFeedNavToken by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(feedNotificationToken?.token) {
        val token = feedNotificationToken ?: return@LaunchedEffect
        if (lastHandledFeedNavToken == token.token) return@LaunchedEffect
        lastHandledFeedNavToken = token.token
        viewModel.clearSelectedRoom()
        isDirectConversationOpen = false
        showBookmarksScreen = false
        showCustomThemeScreen = false
        showAccountSettingsDirectly = false
        activeNavIndex = 5
        if (token.postId.isNullOrBlank()) {
            viewModel.consumeFeedNotificationToken()
        }
    }

    val currentOccupantsList by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()

    // Keep active room in sync with FcmPushManager to suppress redundant notifications
    LaunchedEffect(activeNavIndex, activeRoom?.jid, activeRoom?.isGroupChat, isDirectActive, roomPagerState.currentPage) {
        FcmPushManager.activeRoomJid = when {
            activeNavIndex == 0 && activeRoom?.isGroupChat == true && roomPagerState.currentPage > 0 -> activeRoom?.jid
            activeNavIndex == 1 && isDirectActive -> activeRoom?.jid
            else -> null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            FcmPushManager.activeRoomJid = null
        }
    }

    LaunchedEffect(activeRoom?.jid, activeRoom?.accountJid, activeRoom?.isGroupChat) {
        val room = activeRoom ?: return@LaunchedEffect
        if (room.isGroupChat) {
            if (activeNavIndex != 0) {
                activeNavIndex = 0
            }
        } else {
            isDirectConversationOpen = true
            if (activeNavIndex != 1) {
                activeNavIndex = 1
            }
        }
    }

    // Show Toast for profile avatar update status
    val avatarUpdateStatus by viewModel.avatarUpdateStatus.collectAsStateWithLifecycle()
    LaunchedEffect(avatarUpdateStatus) {
        val status = avatarUpdateStatus
        if (!status.isNullOrBlank()) {
            android.widget.Toast.makeText(context, status, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.clearAvatarUpdateStatus()
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var isDrawerAccountSwitcherExpanded by rememberSaveable { mutableStateOf(false) }

    // Redirect user to Contacts menu after successful login or registration
    val navigateToContactsToken by viewModel.navigateToContactsToken.collectAsStateWithLifecycle()
    LaunchedEffect(navigateToContactsToken) {
        if (navigateToContactsToken > 0L) {
            activeNavIndex = 2
            overlayState.showAddAccountDialog = false
            overlayState.returnToDrawerFromEditAccount = false
            isDrawerAccountSwitcherExpanded = false
            showAccountSettingsDirectly = false
            showBookmarksScreen = false
            showCustomThemeScreen = false
            isDirectConversationOpen = false
            if (drawerState.isOpen) {
                drawerState.close()
            }
            viewModel.resetRegistrationState()
            viewModel.refreshRoster()
            viewModel.consumeNavigateToContactsToken()
        }
    }

    // Show Toast for room config status
    val roomConfigStatus by viewModel.roomConfigStatus.collectAsStateWithLifecycle()
    LaunchedEffect(roomConfigStatus) {
        val status = roomConfigStatus
        if (!status.isNullOrBlank()) {
            android.widget.Toast.makeText(context, status, android.widget.Toast.LENGTH_SHORT).show()
            viewModel.clearRoomConfigStatus()
        }
    }

    // Show Toast for automatic MUC room join status upon app startup
    val autoJoinToastStatus by viewModel.autoJoinToastStatus.collectAsStateWithLifecycle()
    LaunchedEffect(autoJoinToastStatus) {
        val status = autoJoinToastStatus
        if (!status.isNullOrBlank()) {
            android.widget.Toast.makeText(context, status, android.widget.Toast.LENGTH_LONG).show()
            viewModel.clearAutoJoinToastStatus()
        }
    }

    val roomConfigs by viewModel.roomConfigs.collectAsStateWithLifecycle()

    var isFeedOverlayOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(activeNavIndex) {
        if (activeNavIndex != 5) isFeedOverlayOpen = false
    }
    val directChatsList by viewModel.directChats.collectAsStateWithLifecycle()
    val currentCall by viewModel.currentCall.collectAsStateWithLifecycle()
    val callFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val callKeyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val hasActiveCall = currentCall != null
    LaunchedEffect(hasActiveCall) {
        if (hasActiveCall) {
            callFocusManager.clearFocus(force = true)
            callKeyboardController?.hide()
            showRoomMenu = false
            overlayState.showTopicDetailDialog = false
            overlayState.selectedOccupantForMenu = null
            overlayState.returnToOccupantMenu = null
            overlayState.returnToRosterAfterAdmin = false
            overlayState.returnToDrawerFromEditAccount = false
            isDrawerAccountSwitcherExpanded = false
            overlayState.selectedProfileOccupant = null
            overlayState.selectedCapsOccupant = null
            viewModel.isRosterSheetOpen.value = false
            if (drawerState.isOpen) {
                drawerState.close()
            }
        }
    }
    LaunchedEffect(activeRoom?.jid, activeRoom?.accountJid, activeNavIndex, isDirectConversationOpen) {
        callFocusManager.clearFocus(force = true)
        callKeyboardController?.hide()
    }
    val roomUnread = remember(activeGroupRooms) { activeGroupRooms.sumOf { it.unreadCount } }
    val directUnread = remember(directChatsList) { directChatsList.sumOf { it.unreadCount } }
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var lastNotifiedMs = 0L
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            val now = System.currentTimeMillis()
                            if (now - lastNotifiedMs >= 3_000L) {
                                lastNotifiedMs = now
                                viewModel.notifyUserActivity()
                            }
                        }
                    }
                }
            }
    ) {
    // Registered BEFORE ModalNavigationDrawer so Compose LIFO BackHandler dispatch
    // lets inner screens/overlays (Settings sub-menus, search bars, emoji picker,
    // Feed overlays, expanded whisper bubbles) handle Back first.
    val hasActiveSubScreenOnSettings = activeNavIndex == 4 &&
        (showBookmarksScreen || showCustomThemeScreen || showAccountSettingsDirectly)
    val isSearchBarVisible = isSearchExpanded &&
        ((activeNavIndex == 0 && !isInsideRoomConversation) || (activeNavIndex == 1 && !isDirectActive))
    val isDirectBackActive = (activeNavIndex == 0 || activeNavIndex == 1) && isDirectActive
    val canHandleNavigationBack = isSearchBarVisible ||
        hasActiveSubScreenOnSettings ||
        (activeNavIndex == 0 && roomPagerState.currentPage > 0) ||
        isDirectBackActive ||
        ((activeNavIndex == 0 || activeNavIndex == 1) && activeRoom != null) ||
        (activeNavIndex != 0 && !(activeNavIndex == 5 && isFeedOverlayOpen)) ||
        (activeNavIndex == 0 && onExitOnboarding != null)

    BackHandler(enabled = canHandleNavigationBack) {
        coroutineScope.launch {
            when {
                isSearchBarVisible -> {
                    viewModel.updateSearchQuery("")
                    isSearchExpanded = false
                }
                activeNavIndex == 4 && showBookmarksScreen -> {
                    showBookmarksScreen = false
                    if (!bookmarksOpenedFromSettings) {
                        activeNavIndex = 0
                    }
                    bookmarksOpenedFromSettings = false
                }
                activeNavIndex == 4 && showCustomThemeScreen -> showCustomThemeScreen = false
                activeNavIndex == 4 && showAccountSettingsDirectly -> {
                    if (onExitOnboarding != null) {
                        onExitOnboarding()
                    } else if (overlayState.returnToDrawerFromEditAccount) {
                        overlayState.returnToDrawerFromEditAccount = false
                        showAccountSettingsDirectly = false
                        activeNavIndex = overlayState.navIndexBeforeDrawerEditAccount
                        isDrawerAccountSwitcherExpanded = true
                        drawerState.open()
                    } else {
                        showAccountSettingsDirectly = false
                    }
                }
                activeNavIndex == 0 && roomPagerState.currentPage > 0 -> {
                    val hadActiveRoom = activeRoom != null
                    viewModel.clearSelectedRoom()
                    if (!hadActiveRoom && roomPagerState.currentPage > 0) {
                        roomPagerState.scrollToPage(0)
                    }
                }
                isDirectBackActive -> {
                    isDirectConversationOpen = false
                    viewModel.clearSelectedRoom()
                }
                (activeNavIndex == 0 || activeNavIndex == 1) && activeRoom != null -> {
                    isDirectConversationOpen = false
                    viewModel.clearSelectedRoom()
                }
                activeNavIndex != 0 -> {
                    if (activeNavIndex == 4 && onExitOnboarding != null) {
                        onExitOnboarding()
                    } else {
                        activeNavIndex = 0
                    }
                }
                onExitOnboarding != null -> onExitOnboarding()
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !hasActiveCall,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.background,
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                modifier = Modifier
                    .width(300.dp)
                    .semi3dGlassBackdrop(
                        isDark = isDarkMode,
                        primary = MaterialTheme.colorScheme.primary,
                        secondary = MaterialTheme.colorScheme.secondary,
                        tertiary = MaterialTheme.colorScheme.tertiary,
                        baseColor = MaterialTheme.colorScheme.background
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                ) {
                    val myAvatar by viewModel.myAvatar.collectAsStateWithLifecycle()
                    val myPresence by viewModel.myPresence.collectAsStateWithLifecycle()
                    val myStatusMessage by viewModel.myStatusMessage.collectAsStateWithLifecycle()
                    val stories by viewModel.stories.collectAsStateWithLifecycle()
                    val drawerOwnJids = remember(currentAccount.jid, savedAccounts) {
                        buildSet {
                            currentAccount.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }?.let(::add)
                            savedAccounts.forEach { acc ->
                                acc.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }
                    val drawerAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                    val drawerAccountAvatars = remember(savedAccounts, currentAccount.jid, myAvatar, drawerAvatarRev) {
                        buildMap<String, ByteArray?> {
                            val normCurrent = currentAccount.jid.trim().substringBefore("/").lowercase()
                            if (normCurrent.isNotBlank()) put(normCurrent, myAvatar)
                            savedAccounts.forEach { acc ->
                                val key = acc.jid.trim().substringBefore("/").lowercase()
                                if (key.isNotBlank()) {
                                    put(key, viewModel.getAccountAvatar(acc.jid) ?: if (key == normCurrent) myAvatar else null)
                                }
                            }
                        }
                    }
                    DrawerBrandHeader()
                    HorizontalDivider(modifier = Modifier.padding(bottom = 10.dp))
                    DrawerStoriesSlider(
                        stories = stories,
                        rosterContacts = rosterContactsList,
                        ownJids = drawerOwnJids,
                        myJid = currentAccount.jid.trim().substringBefore("/").lowercase(),
                        myName = currentAccount.nickname.ifBlank { currentAccount.username.ifBlank { currentAccount.jid.substringBefore("@") } },
                        myAvatar = myAvatar,
                        accountAvatars = drawerAccountAvatars,
                        onAddStory = {
                            val targetJid = currentAccount.jid.ifBlank { null }
                            overlayState.pendingDrawerStoryActionJob?.cancel()
                            overlayState.pendingDrawerStoryActionJob = coroutineScope.launch {
                                drawerState.close()
                                overlayState.createStoryAccountJid = targetJid
                            }
                        },
                        onOpenStoryGroup = { group ->
                            overlayState.pendingDrawerStoryActionJob?.cancel()
                            overlayState.pendingDrawerStoryActionJob = coroutineScope.launch {
                                drawerState.close()
                                overlayState.drawerViewingStoryTarget = Triple(group.jid, false, group.stories.lastOrNull()?.accountJid.orEmpty())
                            }
                        },
                        onOpenStoryTarget = { jid, isMine, accountJid ->
                            overlayState.pendingDrawerStoryActionJob?.cancel()
                            overlayState.pendingDrawerStoryActionJob = coroutineScope.launch {
                                drawerState.close()
                                overlayState.drawerViewingStoryTarget = Triple(jid, isMine, accountJid)
                            }
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Forum,
                                contentDescription = strings.feedMenuTitle
                            )
                        },
                        label = {
                            Text(
                                text = strings.feedMenuTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = activeNavIndex == 5,
                        onClick = {
                            activeNavIndex = 5
                            showBookmarksScreen = false
                            showCustomThemeScreen = false
                            viewModel.refreshFeed()
                            coroutineScope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Color.Transparent,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .padding(vertical = 2.dp)
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                isDark = isDarkMode,
                                tintColor = if (activeNavIndex == 5) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (activeNavIndex == 5) 7.dp else 3.dp,
                                borderWidth = 1.2.dp,
                                cornerRadius = 18.dp,
                                accentGlow = if (activeNavIndex == 5) MaterialTheme.colorScheme.primary else null,
                                isSelected = activeNavIndex == 5
                            )
                            .testTag("nav_tab_feed")
                    )

                    val totalChatUnread = roomUnread + directUnread
                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = strings.tabChat
                            )
                        },
                        label = {
                            Text(
                                text = strings.tabChat,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = activeNavIndex == 0 || activeNavIndex == 1,
                        onClick = {
                            if (activeNavIndex != 0 && activeNavIndex != 1) {
                                activeNavIndex = 0
                            }
                            showBookmarksScreen = false
                            showCustomThemeScreen = false
                            coroutineScope.launch { drawerState.close() }
                        },
                        badge = if (totalChatUnread > 0) {
                            {
                                M3Badge(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ) {
                                    Text(
                                        text = if (totalChatUnread > 99) "99+" else "$totalChatUnread",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else null,
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Color.Transparent,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .padding(vertical = 2.dp)
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                isDark = isDarkMode,
                                tintColor = if (activeNavIndex == 0 || activeNavIndex == 1) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (activeNavIndex == 0 || activeNavIndex == 1) 7.dp else 3.dp,
                                borderWidth = 1.2.dp,
                                cornerRadius = 18.dp,
                                accentGlow = if (activeNavIndex == 0 || activeNavIndex == 1) MaterialTheme.colorScheme.primary else null,
                                isSelected = activeNavIndex == 0 || activeNavIndex == 1
                            )
                            .testTag("nav_tab_chat")
                    )

                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Contacts,
                                contentDescription = strings.tabContacts
                            )
                        },
                        label = {
                            Text(
                                text = strings.tabContacts,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = activeNavIndex == 2,
                        onClick = {
                            rosterSubTabRequest = 1
                            rosterSubTabToken++
                            activeNavIndex = 2
                            showBookmarksScreen = false
                            showCustomThemeScreen = false
                            viewModel.refreshRoster()
                            coroutineScope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Color.Transparent,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .padding(vertical = 2.dp)
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                isDark = isDarkMode,
                                tintColor = if (activeNavIndex == 2) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (activeNavIndex == 2) 7.dp else 3.dp,
                                borderWidth = 1.2.dp,
                                cornerRadius = 18.dp,
                                accentGlow = if (activeNavIndex == 2) MaterialTheme.colorScheme.primary else null,
                                isSelected = activeNavIndex == 2
                            )
                            .testTag("nav_tab_roster")
                    )

                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = strings.tabDiscover
                            )
                        },
                        label = {
                            Text(
                                text = strings.tabDiscover,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = activeNavIndex == 3,
                        onClick = {
                            activeNavIndex = 3
                            showBookmarksScreen = false
                            showCustomThemeScreen = false
                            coroutineScope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Color.Transparent,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .padding(vertical = 2.dp)
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                isDark = isDarkMode,
                                tintColor = if (activeNavIndex == 3) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (activeNavIndex == 3) 7.dp else 3.dp,
                                borderWidth = 1.2.dp,
                                cornerRadius = 18.dp,
                                accentGlow = if (activeNavIndex == 3) MaterialTheme.colorScheme.primary else null,
                                isSelected = activeNavIndex == 3
                            )
                            .testTag("nav_tab_discover")
                    )

                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = strings.bookmarkTitle
                            )
                        },
                        label = {
                            Text(
                                text = strings.bookmarkTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = activeNavIndex == 4 && showBookmarksScreen,
                        onClick = {
                            activeNavIndex = 4
                            showAccountSettingsDirectly = false
                            bookmarksOpenedFromSettings = false
                            showBookmarksScreen = true
                            showCustomThemeScreen = false
                            coroutineScope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Color.Transparent,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .padding(vertical = 2.dp)
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                isDark = isDarkMode,
                                tintColor = if (activeNavIndex == 4 && showBookmarksScreen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (activeNavIndex == 4 && showBookmarksScreen) 7.dp else 3.dp,
                                borderWidth = 1.2.dp,
                                cornerRadius = 18.dp,
                                accentGlow = if (activeNavIndex == 4 && showBookmarksScreen) MaterialTheme.colorScheme.primary else null,
                                isSelected = activeNavIndex == 4 && showBookmarksScreen
                            )
                            .testTag("nav_drawer_bookmarks")
                    )

                    NavigationDrawerItem(
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = strings.tabSettings
                            )
                        },
                        label = {
                            Text(
                                text = strings.tabSettings,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = activeNavIndex == 4 && !showBookmarksScreen,
                        onClick = {
                            activeNavIndex = 4
                            showAccountSettingsDirectly = false
                            showBookmarksScreen = false
                            showCustomThemeScreen = false
                            coroutineScope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = Color.Transparent,
                            unselectedContainerColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .padding(vertical = 2.dp)
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                isDark = isDarkMode,
                                tintColor = if (activeNavIndex == 4 && !showBookmarksScreen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                elevation = if (activeNavIndex == 4 && !showBookmarksScreen) 7.dp else 3.dp,
                                borderWidth = 1.2.dp,
                                cornerRadius = 18.dp,
                                accentGlow = if (activeNavIndex == 4 && !showBookmarksScreen) MaterialTheme.colorScheme.primary else null,
                                isSelected = activeNavIndex == 4 && !showBookmarksScreen
                            )
                            .testTag("nav_tab_settings")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    DrawerAccountHeader(
                        currentAccount = currentAccount,
                        connectionStatus = focusedConnectionStatus,
                        myAvatar = myAvatar,
                        savedAccounts = savedAccounts,
                        onSwitchAccount = { jid ->
                            isDirectConversationOpen = false
                            showAccountSettingsDirectly = false
                            showBookmarksScreen = false
                            showCustomThemeScreen = false
                            viewModel.switchToSavedAccount(jid)
                            coroutineScope.launch { drawerState.close() }
                        },
                        onAddAccount = {
                            viewModel.resetRegistrationState()
                            overlayState.showAddAccountDialog = true
                        },
                        onRemoveAccount = { jid ->
                            coroutineScope.launch { drawerState.close() }
                            viewModel.removeSavedAccount(jid)
                        },
                        accountConnectionStatuses = accountConnectionStatuses,
                        accountConnectionErrors = accountConnectionErrors,
                        accountPresences = accountPresences,
                        accountStatusMessages = accountStatusMessages,
                        onSetAccountEnabled = { jid, enabled ->
                            viewModel.setAccountEnabled(jid, enabled)
                        },
                        onReconnectAccount = { jid ->
                            viewModel.reconnectAccount(jid)
                        },
                        onCreateStory = { jid ->
                            overlayState.createStoryAccountJid = jid
                        },
                        onSetStatus = { jid ->
                            overlayState.setStatusAccountJid = jid
                        },
                        onEditProfile = { jid ->
                            overlayState.editVCardAccountJid = jid
                        },
                        onEditAccount = { jid ->
                            val previousNav = activeNavIndex
                            viewModel.focusAccount(jid) {
                                overlayState.returnToDrawerFromEditAccount = true
                                overlayState.navIndexBeforeDrawerEditAccount = previousNav
                                activeNavIndex = 4
                                showBookmarksScreen = false
                                showCustomThemeScreen = false
                                initialAccountTabSet = 1
                                showAccountSettingsDirectly = true
                                coroutineScope.launch { drawerState.close() }
                            }
                        },
                        getAccountAvatar = { jid ->
                            viewModel.getAccountAvatar(jid)
                        },
                        avatarRevision = drawerAvatarRev,
                        showLogo = false,
                        isAccountSwitcherExpanded = isDrawerAccountSwitcherExpanded,
                        onAccountSwitcherExpandedChange = { isDrawerAccountSwitcherExpanded = it }
                    )
                }
            }
        }
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .semi3dGlassBackdrop(
                isDark = isDarkMode,
                primary = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.secondary,
                tertiary = MaterialTheme.colorScheme.tertiary,
                baseColor = MaterialTheme.colorScheme.background
            )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (activeNavIndex == 0 || (activeNavIndex == 1 && !isDirectActive)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CompactTopBar(
                        height = 48.dp,
                        navigationIcon = {
                            IconButton(
                                onClick = { coroutineScope.launch { drawerState.open() } },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("btn_open_drawer")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = strings.menuDesc,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        title = {
                            if (isSearchExpanded && ((activeNavIndex == 0 && !isInsideRoomConversation) || (activeNavIndex == 1 && !isDirectActive))) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .semi3dGlassSurface(
                                            shape = RoundedCornerShape(14.dp),
                                            isDark = isDarkMode,
                                            tintColor = MaterialTheme.colorScheme.surfaceVariant,
                                            elevation = 4.dp,
                                            borderWidth = 1.dp,
                                            surfaceAlpha = if (isDarkMode) 0.56f else 0.78f,
                                            accentGlow = MaterialTheme.colorScheme.primary
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(start = 10.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = if (activeNavIndex == 1) strings.searchChatOrContact else strings.searchHint,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = { viewModel.updateSearchQuery(it) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("search_rooms_input"),
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontSize = 14.sp
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                viewModel.updateSearchQuery("")
                                                isSearchExpanded = false
                                            },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = strings.closeSearchDesc,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                val currentRoom = if (activeNavIndex == 0 && activeRoom?.isGroupChat == true && roomPagerState.currentPage > 0) {
                                    activeRoom
                                } else if (activeNavIndex == 0 && roomPagerState.currentPage > 0) {
                                    activeWindows.getOrNull(roomPagerState.currentPage - 1)
                                } else if (activeNavIndex == 0 && activeRoom?.isGroupChat == true) {
                                    activeRoom
                                } else {
                                    null
                                }

                                val currentRoomAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                                val currentRoomAvatar = remember(currentRoom?.jid, currentRoom?.accountJid, currentRoomAvatarRev) {
                                    currentRoom?.let { viewModel.getRoomAvatar(it.jid, it.accountJid.ifBlank { null }) }
                                }
                                val roomAcctBare = remember(currentRoom?.accountJid, currentAccount.jid) {
                                    currentRoom?.accountJid
                                        ?.trim()
                                        ?.substringBefore("/")
                                        ?.lowercase()
                                        ?.ifBlank { null }
                                        ?: currentAccount.jid.trim().substringBefore("/").lowercase()
                                }
                                val currentRoomColor = remember(currentRoom?.colorHex) {
                                    try {
                                        Color(android.graphics.Color.parseColor(currentRoom?.colorHex ?: "#0284C7"))
                                    } catch (_: Exception) {
                                        Color(0xFF0284C7)
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (currentRoom != null) {
                                                if (activeRoom == null) {
                                                    viewModel.selectRoom(currentRoom.jid)
                                                }
                                                viewModel.loadRoomInfo(currentRoom.jid, currentRoom.accountJid.ifBlank { null })
                                                overlayState.showTopicDetailDialog = true
                                            } else {
                                                viewModel.isRosterSheetOpen.value = true
                                            }
                                        }
                                        .testTag("top_bar_room_header")
                                ) {
                                    if (currentRoom != null) {
                                        val roomAcctStatus = remember(currentRoom.accountJid, accountConnectionStatuses, focusedConnectionStatus) {
                                            val key = currentRoom.accountJid.trim().substringBefore("/").lowercase()
                                            if (key.isNotBlank()) accountConnectionStatuses[key] ?: focusedConnectionStatus else focusedConnectionStatus
                                        }
                                        // Room Avatar with Connection Status Badge
                                        Box(
                                            modifier = Modifier.size(32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(currentRoomColor.copy(alpha = 0.2f))
                                                    .border(1.dp, currentRoomColor.copy(alpha = 0.7f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = currentRoom.name.trimStart('#', ' ').take(2).uppercase(Locale.getDefault()).ifBlank { "R" },
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = currentRoomColor
                                                )
                                                val roomBmp = com.ndregil.inchat.ui.components.rememberAvatarBitmap(currentRoomAvatar)
                                                if (roomBmp != null) {
                                                    Image(
                                                        bitmap = roomBmp,
                                                        contentDescription = stringResource(R.string.cd_room_avatar, currentRoom.name),
                                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                            }

                                            // Connection Status Indicator on avatar corner
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .align(Alignment.BottomEnd)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .padding(1.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape)
                                                        .background(
                                                            when (roomAcctStatus) {
                                                                ConnectionStatus.CONNECTED -> OnlineGreen
                                                                ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber
                                                                ConnectionStatus.ERROR -> DndRed
                                                                ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                                                            }
                                                        )
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        if (roomAcctStatus == ConnectionStatus.ERROR || roomAcctStatus == ConnectionStatus.DISCONNECTED) {
                                            OutlinedButton(
                                                onClick = {
                                                    val targetAcct = currentRoom.accountJid.trim()
                                                    if (targetAcct.isNotBlank()) {
                                                        viewModel.reconnectAccount(targetAcct)
                                                    } else {
                                                        viewModel.reconnect()
                                                    }
                                                },
                                                enabled = roomAcctStatus != ConnectionStatus.CONNECTING && roomAcctStatus != ConnectionStatus.AUTHENTICATING,
                                                modifier = Modifier.height(28.dp).padding(end = 6.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.connectBtn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = currentRoom.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                lineHeight = 18.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (savedAccounts.size > 1 && roomAcctBare.isNotBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                                        modifier = Modifier
                                                            .widthIn(max = 140.dp)
                                                            .testTag("room_topbar_account_badge")
                                                    ) {
                                                        Text(
                                                            text = String.format(strings.viaAccountPrefix, roomAcctBare),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            lineHeight = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = currentRoom.jid,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        lineHeight = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = currentRoom.jid,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 10.sp,
                                                    lineHeight = 12.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    } else {
                                        // Connection Status Dot
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when (focusedConnectionStatus) {
                                                        ConnectionStatus.CONNECTED -> OnlineGreen
                                                        ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber
                                                        ConnectionStatus.ERROR -> DndRed
                                                        ConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                        )

                                        Spacer(modifier = Modifier.width(6.dp))

                                        if (focusedConnectionStatus == ConnectionStatus.ERROR || focusedConnectionStatus == ConnectionStatus.DISCONNECTED) {
                                            OutlinedButton(
                                                onClick = { viewModel.reconnect() },
                                                enabled = focusedConnectionStatus != ConnectionStatus.CONNECTING && focusedConnectionStatus != ConnectionStatus.AUTHENTICATING,
                                                modifier = Modifier.height(28.dp).padding(end = 8.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.connectBtn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(
                                            text = strings.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    IconButton(
                                        onClick = { viewModel.toggleDarkMode(systemDark) },
                                        modifier = Modifier.size(width = 30.dp, height = 44.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isDarkMode) Icons.Default.WbSunny else Icons.Default.NightsStay,
                                            contentDescription = strings.toggleThemeDesc,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    if (activeNavIndex == 0) {
                                        val pageRoom = if (roomPagerState.currentPage > 0) {
                                            activeWindows.getOrNull(roomPagerState.currentPage - 1)
                                        } else {
                                            null
                                        }
                                        val menuRoom = pageRoom ?: activeRoom?.takeIf { it.isGroupChat }
                                        val isInsideGroupRoomPage = menuRoom?.isGroupChat == true && roomPagerState.currentPage > 0

                                        if (!isInsideGroupRoomPage && !isSearchExpanded) {
                                            IconButton(
                                                onClick = { isSearchExpanded = true },
                                                modifier = Modifier.size(width = 30.dp, height = 44.dp)
                                            ) {
                                                Icon(Icons.Default.Search, contentDescription = strings.searchRoomDesc, modifier = Modifier.size(19.dp))
                                            }

                                            IconButton(
                                                onClick = {
                                                    joinCreatePreferredAccountJid = effectiveRoomAccountFilter
                                                    viewModel.isJoinCreateDialogOpen.value = true
                                                },
                                                modifier = Modifier
                                                    .size(width = 32.dp, height = 44.dp)
                                                    .testTag("btn_join_create_room_top")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = strings.joinOrCreateRoom,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        } else if (isInsideGroupRoomPage) {
                                            Box {
                                                IconButton(
                                                    onClick = { showRoomMenu = true },
                                                    modifier = Modifier.size(width = 30.dp, height = 44.dp)
                                                ) {
                                                    Icon(Icons.Default.MoreVert, contentDescription = strings.menuDesc, modifier = Modifier.size(19.dp))
                                                }

                                        DropdownMenu(
                                            expanded = showRoomMenu,
                                            onDismissRequest = { showRoomMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(strings.viewTopicRoomInfoMenu) },
                                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                                onClick = {
                                                    showRoomMenu = false
                                                    menuRoom?.let { viewModel.loadRoomInfo(it.jid, it.accountJid.ifBlank { null }) }
                                                    overlayState.showTopicDetailDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.createOrJoinNewRoomMenu) },
                                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                                onClick = {
                                                    showRoomMenu = false
                                                    joinCreatePreferredAccountJid = menuRoom?.accountJid.orEmpty()
                                                    viewModel.isJoinCreateDialogOpen.value = true
                                                }
                                            )
                                            val isBookmarked = menuRoom?.isBookmarked == true
                                            DropdownMenuItem(
                                                text = { Text(if (isBookmarked) strings.removeFromSavedRoomsMenu else strings.saveRoomToFavoritesMenu) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                        contentDescription = null,
                                                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                },
                                                modifier = Modifier.testTag("menu_toggle_bookmark"),
                                                onClick = {
                                                    showRoomMenu = false
                                                    menuRoom?.let { viewModel.toggleSaveRoom(it.jid, it.accountJid.ifBlank { null }) }
                                                }
                                            )
                                            if (menuRoom != null && menuRoom.isGroupChat) {
                                                DropdownMenuItem(
                                                    text = { Text(strings.inviteToRoomMenu) },
                                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                                    modifier = Modifier.testTag("menu_invite_to_room"),
                                                    onClick = {
                                                        showRoomMenu = false
                                                        inviteTargetRoomJid = menuRoom.jid
                                                        inviteTargetAccountJid = menuRoom.accountJid
                                                        inviteRecipientJid = ""
                                                        inviteReasonText = ""
                                                        inviteErrorText = null
                                                        isSendingInvite = false
                                                        showInviteToRoomDialog = true
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text(strings.chatColorsAndWallpaperMenu) },
                                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                                onClick = {
                                                    showRoomMenu = false
                                                    viewModel.isThemeWallpaperDialogOpen.value = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.changeNicknameTitle) },
                                                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                                onClick = {
                                                    showRoomMenu = false
                                                    menuRoom?.let { room ->
                                                        viewModel.clearTargetManagementRoom()
                                                        overlayState.roomConfigInfo = null
                                                        overlayState.isConfigNicknameOnly = true
                                                        viewModel.isRoomConfigOpen.value = true
                                                        val requestedJid = room.jid
                                                        coroutineScope.launch {
                                                            val info = viewModel.repository.getRoomInfo(requestedJid, room.accountJid.ifBlank { null })
                                                            if (viewModel.isRoomConfigOpen.value && overlayState.isConfigNicknameOnly &&
                                                                (activeRoom?.jid?.equals(requestedJid, ignoreCase = true) == true)
                                                            ) {
                                                                overlayState.roomConfigInfo = info.getOrNull()
                                                            }
                                                        }
                                                    }
                                                }
                                            )
                                            val menuIsOwner = menuRoom?.myRole == OccupantRole.OWNER || menuRoom?.myAffiliation == OccupantAffiliation.OWNER
                                            val menuIsAdmin = !menuIsOwner && (menuRoom?.myRole == OccupantRole.ADMIN || menuRoom?.myAffiliation == OccupantAffiliation.ADMIN)
                                            val menuIsModerator = !menuIsOwner && !menuIsAdmin && menuRoom?.myRole == OccupantRole.MODERATOR
                                            if (menuIsOwner || menuIsAdmin) {
                                                DropdownMenuItem(
                                                    text = { Text(if (menuIsOwner) strings.configAndManageRoomMenu else strings.roomModerationMenu) },
                                                    leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                                    onClick = {
                                                        showRoomMenu = false
                                                        menuRoom?.let { room ->
                                                            viewModel.openAdminPanel(room.jid, room.accountJid.ifBlank { null })
                                                        }
                                                    }
                                                )
                                            } else if (menuIsModerator) {
                                                DropdownMenuItem(
                                                    text = { Text(strings.editTopicDesc) },
                                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                                    onClick = {
                                                        showRoomMenu = false
                                                        overlayState.editTopicText = menuRoom?.topic.orEmpty()
                                                        viewModel.isTopicModalOpen.value = true
                                                    }
                                                )
                                            }
                                            if (menuRoom != null) {
                                                if (menuRoom.isJoined) {
                                                    DropdownMenuItem(
                                                        text = { Text(strings.leaveThisRoomMenu) },
                                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                        modifier = Modifier.testTag("menu_leave_room"),
                                                        onClick = {
                                                            showRoomMenu = false
                                                            pendingConfirmActionType = RoomActionConfirmationType.LEAVE_ROOM.name
                                                            pendingConfirmRoomJid = menuRoom.jid
                                                            pendingConfirmRoomAccountJid = menuRoom.accountJid.ifBlank { null }
                                                            pendingConfirmRoomName = menuRoom.name
                                                            pendingConfirmRoomIsGroup = menuRoom.isGroupChat
                                                        }
                                                    )
                                                } else {
                                                    DropdownMenuItem(
                                                        text = { Text(strings.joinThisRoomMenu) },
                                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                                        onClick = {
                                                            showRoomMenu = false
                                                            val menuAcctBare = menuRoom.accountJid.trim().substringBefore("/").lowercase()
                                                            val menuAcct = savedAccounts.find {
                                                                it.jid.trim().substringBefore("/").lowercase().equals(menuAcctBare, ignoreCase = true)
                                                            } ?: currentAccount
                                                            val nick = menuRoom.myNickname.ifBlank { menuAcct.nickname.ifBlank { menuAcct.username } }
                                                            viewModel.joinRoom(
                                                                roomJid = menuRoom.jid,
                                                                nickname = nick,
                                                                password = menuRoom.password,
                                                                accountJid = menuRoom.accountJid.ifBlank { null }
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                            DropdownMenuItem(
                                                text = { Text(strings.clearChatHistoryMenu) },
                                                leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
                                                onClick = {
                                                    showRoomMenu = false
                                                    menuRoom?.let { room ->
                                                        pendingConfirmActionType = RoomActionConfirmationType.CLEAR_CHAT_HISTORY.name
                                                        pendingConfirmRoomJid = room.jid
                                                        pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                        pendingConfirmRoomName = room.name
                                                        pendingConfirmRoomIsGroup = room.isGroupChat
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.deleteRoomBookmarkMenu) },
                                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    showRoomMenu = false
                                                    menuRoom?.let { room ->
                                                        pendingConfirmActionType = RoomActionConfirmationType.DELETE_ROOM_OR_BOOKMARK.name
                                                        pendingConfirmRoomJid = room.jid
                                                        pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                        pendingConfirmRoomName = room.name
                                                        pendingConfirmRoomIsGroup = room.isGroupChat
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            } else if (activeNavIndex == 1 && !isDirectActive && !isSearchExpanded) {
                                IconButton(
                                    onClick = { isSearchExpanded = true },
                                    modifier = Modifier
                                        .size(width = 30.dp, height = 44.dp)
                                        .testTag("btn_search_direct_top")
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = strings.searchChatOrContact,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                                }
                            }
                        }
                    )

                if (showMainChatTabs && !isSearchExpanded) {
                    TabRow(
                        selectedTabIndex = if (activeNavIndex == 0) 0 else 1,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkMode) 0.58f else 0.74f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val tabRoomsLabel = strings.tabRooms
                        val tabDirectLabel = strings.directChatTitle

                        Tab(
                            selected = activeNavIndex == 0,
                            onClick = { activeNavIndex = 0 },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Forum,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tabRoomsLabel,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (activeNavIndex == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (roomUnread > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        M3Badge(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ) {
                                            Text(
                                                text = if (roomUnread > 99) "99+" else "$roomUnread",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("tab_chat_rooms")
                        )

                        Tab(
                            selected = activeNavIndex == 1,
                            onClick = { activeNavIndex = 1 },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tabDirectLabel,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (activeNavIndex == 1) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (directUnread > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        M3Badge(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ) {
                                            Text(
                                                text = if (directUnread > 99) "99+" else "$directUnread",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("tab_chat_direct")
                        )
                    }
                }
            }
        }
    }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = paddingValues.calculateStartPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    end = paddingValues.calculateEndPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    top = if (activeNavIndex == 0 || (activeNavIndex == 1 && !isDirectActive)) paddingValues.calculateTopPadding() else 0.dp
                )
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).union(WindowInsets.ime))
        ) {
            when (activeNavIndex) {
                0 -> {
                    // Multi-Room Chat View with dynamic horizontal multi-room switcher tabs
                    // Page 0 = Room List, Page 1..N = Active Rooms
                    
                    val activeWindowKeys = remember(activeWindows) {
                        activeWindows.map { "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.lowercase()}" }
                    }

                    LaunchedEffect(activeRoom?.jid, activeRoom?.accountJid, activeRoom?.isGroupChat, activeWindowKeys) {
                        val currentActive = activeRoom
                        val targetPage = if (currentActive == null || !currentActive.isGroupChat) {
                            0
                        } else {
                            val index = activeWindows.indexOfFirst {
                                it.jid.equals(currentActive.jid, ignoreCase = true) &&
                                    (currentActive.accountJid.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(currentActive.accountJid, ignoreCase = true))
                            }.let { exact ->
                                if (exact >= 0) exact else activeWindows.indexOfFirst { it.jid.equals(currentActive.jid, ignoreCase = true) }
                            }
                            if (index >= 0) index + 1 else 0
                        }
                        if (roomPagerState.currentPage != targetPage) {
                            roomPagerState.scrollToPage(targetPage)
                        }
                    }



                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = roomPagerState,
                            modifier = Modifier.fillMaxSize(),
                            userScrollEnabled = false,
                            key = { page ->
                                if (page == 0) "room_list"
                                else {
                                    val w = activeWindows.getOrNull(page - 1)
                                    if (w != null) "room_${w.accountJid.lowercase()}|${w.jid.lowercase()}" else "room_$page"
                                }
                            }
                        ) { page ->
                            if (page == 0) {
                                // Page 0: Active Group Chat List (Daftar Ruangan Aktif)
                                val roomUnreadByAccount = remember(displayedRooms) {
                                    displayedRooms
                                        .groupBy { it.accountJid.trim().substringBefore("/").lowercase() }
                                        .mapValues { (_, list) -> list.sumOf { it.unreadCount } }
                                }
                                val filteredAccountRooms = remember(displayedRooms, effectiveRoomAccountFilter) {
                                    val base = if (effectiveRoomAccountFilter.isBlank()) {
                                        displayedRooms
                                    } else {
                                        displayedRooms.filter {
                                            it.accountJid.trim().substringBefore("/")
                                                .equals(effectiveRoomAccountFilter, ignoreCase = true)
                                        }
                                    }
                                    base.distinctBy {
                                        "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.lowercase()}"
                                    }
                                }
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (distinctSavedAccounts.size > 1) {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkMode) 0.72f else 0.90f),
                                            shadowElevation = 1.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = strings.accountsButtonLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                AccountDropdownSelector(
                                                    label = "",
                                                    accounts = distinctSavedAccounts,
                                                    selectedAccountJid = effectiveRoomAccountFilter,
                                                    onSelectAccountJid = { selectedRoomAccountFilter = it },
                                                    accountConnectionStatuses = accountConnectionStatuses,
                                                    testTagPrefix = "rooms_account_filter",
                                                    includeAllOption = true,
                                                    allOptionLabel = strings.allAccountsOption,
                                                    unreadCountByAccount = roomUnreadByAccount,
                                                    compact = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    if (filteredAccountRooms.isEmpty()) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Forum, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Text(
                                                text = if (effectiveRoomAccountFilter.isNotBlank() && displayedRooms.isNotEmpty()) {
                                                    strings.emptyAccountSectionLabel
                                                } else {
                                                    strings.noRoomsYetTitle
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                            )
                                            if (effectiveRoomAccountFilter.isBlank() || displayedRooms.isEmpty()) {
                                                Text(
                                                    text = strings.noRoomsYetDesc,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(24.dp))
                                            Button(onClick = {
                                                joinCreatePreferredAccountJid = effectiveRoomAccountFilter
                                                viewModel.isJoinCreateDialogOpen.value = true
                                            }) {
                                                Icon(Icons.Default.Add, null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(strings.joinOrCreateRoom)
                                            }
                                        }
                                    } else {
                                        val roomListAvatarRevision by viewModel.avatarRevision.collectAsStateWithLifecycle()
                                        val showAccountBadges = effectiveRoomAccountFilter.isBlank() && distinctSavedAccounts.size > 1
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            items(
                                                items = filteredAccountRooms,
                                                key = { room -> "${room.accountJid.lowercase()}|${room.jid.lowercase()}" }
                                            ) { room ->
                                                val roomAvatar = remember(room.jid, room.accountJid, roomListAvatarRevision) {
                                                    viewModel.getRoomAvatar(room.jid, room.accountJid.ifBlank { null })
                                                }
                                                val roomLongPressKey = "${room.accountJid.trim().substringBefore("/").lowercase()}|${room.jid.lowercase()}"
                                                val isSelectedRoom = activeRoom?.jid.equals(room.jid, ignoreCase = true) &&
                                                    (activeRoom?.accountJid.isNullOrBlank() || room.accountJid.isBlank() || activeRoom?.accountJid.equals(room.accountJid, ignoreCase = true))
                                                Box(modifier = Modifier.fillMaxWidth()) {
                                                    RoomItemCard(
                                                        room = room,
                                                        isSelected = isSelectedRoom,
                                                        onClick = {
                                                            viewModel.selectRoom(room.jid, room.accountJid.ifBlank { null })
                                                        },
                                                        onLongClick = {
                                                            overlayState.roomLongPressMenuKey = roomLongPressKey
                                                        },
                                                        roomAvatar = roomAvatar,
                                                        themePrefs = themePrefs,
                                                        showAccountBadge = showAccountBadges
                                                    )
                                                    DropdownMenu(
                                                        expanded = overlayState.roomLongPressMenuKey == roomLongPressKey,
                                                        onDismissRequest = { overlayState.roomLongPressMenuKey = null },
                                                        modifier = Modifier.testTag("room_long_press_menu_${room.jid}")
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = { Text(stringResource(R.string.room_action_clear_history)) },
                                                            leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
                                                            onClick = {
                                                                overlayState.roomLongPressMenuKey = null
                                                                pendingConfirmActionType = RoomActionConfirmationType.CLEAR_CHAT_HISTORY.name
                                                                pendingConfirmRoomJid = room.jid
                                                                pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                                pendingConfirmRoomName = room.name
                                                                pendingConfirmRoomIsGroup = room.isGroupChat
                                                            },
                                                            modifier = Modifier.testTag("room_menu_clear_history_${room.jid}")
                                                        )
                                                        DropdownMenuItem(
                                                            text = { Text(stringResource(R.string.room_action_change_nick)) },
                                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                                            onClick = {
                                                                overlayState.roomLongPressMenuKey = null
                                                                overlayState.changeNickTargetRoom = room
                                                            },
                                                            modifier = Modifier.testTag("room_menu_change_nick_${room.jid}")
                                                        )
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = stringResource(R.string.room_action_leave_room),
                                                                    color = MaterialTheme.colorScheme.error
                                                                )
                                                            },
                                                            leadingIcon = {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.error
                                                                )
                                                            },
                                                            onClick = {
                                                                overlayState.roomLongPressMenuKey = null
                                                                pendingConfirmActionType = RoomActionConfirmationType.LEAVE_ROOM.name
                                                                pendingConfirmRoomJid = room.jid
                                                                pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                                pendingConfirmRoomName = room.name
                                                                pendingConfirmRoomIsGroup = room.isGroupChat
                                                            },
                                                            modifier = Modifier.testTag("room_menu_leave_room_${room.jid}")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                            // Page 1..N: Individual Chat Room Content
                            val room = activeWindows.getOrNull(page - 1)
                            if (room != null) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Room Occupancy and Capabilities Indicator + Room List icon button
                                    RoomOccupantsCapsBarHost(
                                        viewModel = viewModel,
                                        onOccupantClick = { occ -> 
                                            overlayState.selectedOccupantForMenu = occ
                                        },
                                        onOpenRosterClick = { viewModel.isRosterSheetOpen.value = true },
                                        onOpenRoomListClick = { viewModel.clearSelectedRoom() }
                                    )

                                    // Message Feed
                                    val paneMessages = remember(roomMessages, room.jid) {
                                        roomMessages
                                            .filter { it.roomJid.equals(room.jid, ignoreCase = true) }
                                            .distinctBy { it.id }
                                    }
                                    val roomListState = remember(room.jid) { androidx.compose.foundation.lazy.LazyListState() }

                                    ChatAutoScrollEffect(
                                        listState = roomListState,
                                        conversationKey = room.jid,
                                        messages = paneMessages,
                                        bottomAnchorIndex = paneMessages.size + 1,
                                        isActivelyViewed = activeNavIndex == 0 &&
                                            roomPagerState.currentPage == page &&
                                            activeRoom?.jid.equals(room.jid, ignoreCase = true),
                                        unreadCount = room.unreadCount,
                                        onMarkRead = { viewModel.markRoomAsRead(room.jid, room.accountJid.ifBlank { null }) }
                                    )

                                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        com.ndregil.inchat.ui.components.WallpaperBackground(
                                            wallpaperStyle = room.wallpaperStyle ?: "default",
                                            customWallpaperUri = themePrefs.customWallpaperUri,
                                            opacity = themePrefs.wallpaperOpacity
                                        )

                                        if (paneMessages.isEmpty()) {
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(32.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(Icons.Default.Forum, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Text("${strings.noMessagesRoom} (${room.name})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text(strings.firstMessageHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        } else {
                                            LazyColumn(
                                                state = roomListState,
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                item(key = "load_older_header") {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 6.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (isLoadingOlder) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                                Text(
                                                                    text = strings.loadingOlderMessages,
                                                                    style = MaterialTheme.typography.labelMedium,
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                            }
                                                        } else {
                                                            androidx.compose.material3.TextButton(
                                                                onClick = { viewModel.loadOlderMessagesForActiveRoom() }
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Refresh,
                                                                    contentDescription = strings.loadOlderMessages,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    text = strings.loadOlderMessages,
                                                                    style = MaterialTheme.typography.labelMedium
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                items(paneMessages, key = { msg -> msg.id }, contentType = { msg -> msg.messageType }) { msg ->
                                                    val bubbleAcctBare = room.accountJid.trim().substringBefore("/").lowercase()
                                                    val bubbleAcct = savedAccounts.find {
                                                        it.jid.trim().substringBefore("/").lowercase().equals(bubbleAcctBare, ignoreCase = true)
                                                    } ?: currentAccount
                                                    MessageBubble(
                                                        message = msg,
                                                        myNickname = room.myNickname.ifBlank { bubbleAcct.nickname },
                                                        onSenderClick = { senderNick ->
                                                            val found = currentOccupantsList.find { it.nickname.equals(senderNick, ignoreCase = true) }
                                                            if (found != null) {
                                                                viewModel.setWhisperTarget(found, roomJid = room.jid, accountJid = room.accountJid)
                                                            }
                                                        },
                                                        onReplyClick = { replyMsg -> viewModel.setReplyMessage(replyMsg) },
                                                        onQuoteClick = { quoteMsg -> viewModel.quoteMessage(quoteMsg) },
                                                        onWhisperClick = { whisperMsg ->
                                                            val targetNick = whisperMsg.senderNickname
                                                            val found = currentOccupantsList.find { it.nickname.equals(targetNick, ignoreCase = true) }
                                                                ?: com.ndregil.inchat.data.model.RoomOccupant(nickname = targetNick, jid = whisperMsg.senderJid, avatarKey = whisperMsg.avatarKey)
                                                            viewModel.setWhisperTarget(found, roomJid = room.jid, accountJid = room.accountJid)
                                                        },
                                                        onMentionClick = { nick -> viewModel.insertMention(nick) },
                                                        onTranslateClick = { translateMsg ->
                                                            viewModel.translateMessage(
                                                                messageId = translateMsg.id,
                                                                accountJid = translateMsg.accountJid.ifBlank { room.accountJid }
                                                            )
                                                        },
                                                        isTranslating = translatingMessageIds.contains(msg.id),
                                                        onEditClick = { editMsg -> viewModel.startEditingMessage(editMsg) },
                                                        onAvatarClick = { clickedMsg ->
                                                            val targetNick = clickedMsg.senderNickname
                                                            val occ = currentOccupantsList.find {
                                                                it.nickname.equals(targetNick, ignoreCase = true)
                                                            } ?: com.ndregil.inchat.data.model.RoomOccupant(
                                                                nickname = targetNick,
                                                                jid = clickedMsg.senderJid,
                                                                fullJid = if (room.jid.isNotBlank() && targetNick.isNotBlank()) "${room.jid}/$targetNick" else "",
                                                                role = OccupantRole.NONE,
                                                                affiliation = OccupantAffiliation.NONE,
                                                                isMe = clickedMsg.isMine,
                                                                avatarKey = clickedMsg.avatarKey.ifBlank { clickedMsg.senderJid },
                                                                clientCaps = if (clickedMsg.senderClientCaps.isIdentified()) {
                                                                    clickedMsg.senderClientCaps
                                                                } else {
                                                                    val cached = com.ndregil.inchat.data.network.ClientRegistryManager.getCachedCaps(
                                                                        jid = clickedMsg.senderJid.ifBlank { "${room.jid}/$targetNick" },
                                                                        ver = clickedMsg.senderClientCaps.ver.takeIf { it.isNotBlank() },
                                                                        node = clickedMsg.senderClientCaps.rawNode.takeIf { it.isNotBlank() },
                                                                        hash = clickedMsg.senderClientCaps.hash.takeIf { it.isNotBlank() }
                                                                    )
                                                                    if (cached != null && (cached.isIdentified() || !clickedMsg.senderClientCaps.hasClientInfo())) {
                                                                        cached
                                                                    } else {
                                                                        clickedMsg.senderClientCaps
                                                                    }
                                                                }
                                                            )
                                                            overlayState.selectedOccupantForMenu = occ
                                                        },
                                                        onViewProfile = { profileMsg ->
                                                            val targetNick = profileMsg.senderNickname
                                                            val occ = viewModel.activeRoomOccupants.value.find {
                                                                it.nickname.equals(targetNick, ignoreCase = true)
                                                            } ?: com.ndregil.inchat.data.model.RoomOccupant(
                                                                nickname = targetNick,
                                                                jid = profileMsg.senderJid,
                                                                isMe = profileMsg.isMine,
                                                                avatarKey = profileMsg.avatarKey.ifBlank { profileMsg.senderJid }
                                                            )
                                                            val targets = resolveProfileLookupTargets(
                                                                occupantJid = occ.jid.ifBlank { profileMsg.senderJid },
                                                                occupantFullJid = occ.fullJid,
                                                                roomJid = room.takeIf { it.isGroupChat }?.jid ?: "",
                                                                nickname = targetNick,
                                                                isMe = occ.isMe || profileMsg.isMine,
                                                                ownAccountJid = room.accountJid.ifBlank { currentAccount.jid }
                                                            )
                                                            if (targets.isNotEmpty()) {
                                                                overlayState.isLoadingProfile = true
                                                                coroutineScope.launch {
                                                                    val profile = loadOccupantProfileForDialog(
                                                                        viewModel = viewModel,
                                                                        occupant = occ.copy(jid = occ.jid.ifBlank { profileMsg.senderJid }),
                                                                        room = room,
                                                                        ownAccountJid = currentAccount.jid
                                                                    )
                                                                    if (overlayState.isLoadingProfile) {
                                                                        overlayState.isLoadingProfile = false
                                                                        overlayState.selectedProfileOccupant = Pair(occ, profile)
                                                                    }
                                                                }
                                                            } else {
                                                                overlayState.selectedProfileOccupant = Pair(occ, null)
                                                            }
                                                        },
                                                        onQuerySoftwareVersion = { jid, callback -> viewModel.querySoftwareVersion(jid, callback) },
                                                        onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, callback -> viewModel.querySoftwareVersion(jid, forceRefresh, callback) },
                                                        bubbleTheme = room.bubbleTheme ?: "dregil-theme",
                                                        isDark = isDarkMode,
                                                        themePrefs = themePrefs
                                                    )
                                                }
                                                item(key = "bottom_anchor") {
                                                    Spacer(modifier = Modifier.height(1.dp))
                                                }
                                            }
                                        }

                                        ScrollNavigationButtons(
                                            listState = roomListState,
                                            totalMessagesCount = paneMessages.size,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 12.dp, bottom = 12.dp)
                                        )
                                    }

                                    if (room.isGroupChat && !room.isJoined) {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = strings.leftRoomNotice,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = strings.rejoinRoomHint,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Button(
                                                    onClick = {
                                                        val rejoinAcctBare = room.accountJid.trim().substringBefore("/").lowercase()
                                                        val rejoinAcct = savedAccounts.find {
                                                            it.jid.trim().substringBefore("/").lowercase().equals(rejoinAcctBare, ignoreCase = true)
                                                        } ?: currentAccount
                                                        val nick = room.myNickname.ifBlank { rejoinAcct.nickname.ifBlank { rejoinAcct.username } }
                                                        viewModel.joinRoom(
                                                            roomJid = room.jid,
                                                            nickname = nick,
                                                            password = room.password,
                                                            accountJid = room.accountJid.ifBlank { null }
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(strings.join)
                                                }
                                            }
                                        }
                                    } else {
                                        // Input Bar
                                        val allowOmemoForRoom = !room.isGroupChat
                                        val roomSenderAcctBare = room.accountJid.trim().substringBefore("/").lowercase()
                                        val roomSenderAcct = savedAccounts.find {
                                            it.jid.trim().substringBefore("/").lowercase().equals(roomSenderAcctBare, ignoreCase = true)
                                        } ?: currentAccount
                                        val roomSenderNickname = room.myNickname.ifBlank {
                                            roomSenderAcct.nickname.ifBlank {
                                                roomSenderAcct.username.ifBlank {
                                                    roomSenderAcct.jid.substringBefore("@")
                                                }
                                            }
                                        }
                                        val roomAcctKey = room.accountJid.trim().substringBefore("/").lowercase()
                                        val roomBareKey = room.jid.trim().substringBefore("/").lowercase()
                                        val roomTypingUsers = typingUsersByRoom["$roomAcctKey|$roomBareKey"]
                                            ?: typingUsersByRoom[roomBareKey].orEmpty()
                                        ChatInputBar(
                                            inputText = currentInput,
                                            onInputChange = {
                                                viewModel.currentInputText.value = it
                                                viewModel.notifyTypingChanged(it)
                                            },
                                            onSendMessage = { viewModel.sendMessage(it) },
                                            editingMessage = editingMessage,
                                            onCancelEdit = { viewModel.cancelEditingMessage() },
                                            typingUsers = roomTypingUsers,
                                            onShareLocation = { lat, lng, label, desc -> viewModel.shareLocation(lat, lng, label, desc) },
                                            onAttachPhoto = { uri, name, size ->
                                                overlayState.pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                                                    context = context,
                                                    uri = uri,
                                                    fallbackName = name,
                                                    fallbackSize = size,
                                                    fallbackMime = "image/jpeg"
                                                )
                                            },
                                            onAttachMedia = { uri, name, size, mime ->
                                                overlayState.pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                                                    context = context,
                                                    uri = uri,
                                                    fallbackName = name.takeIf { it.isNotBlank() },
                                                    fallbackSize = size,
                                                    fallbackMime = mime
                                                )
                                            },
                                            onAttachClick = { filePicker.launch(arrayOf("*/*")) },
                                            onCallClick = { viewModel.initiateCall(it) },
                                            whisperTarget = null,
                                            senderNickname = roomSenderNickname,
                                            replyingToMessage = replyingToMessage,
                                            inputFocusTrigger = inputFocusTrigger,
                                            focusResetKey = "${activeRoom?.accountJid.orEmpty()}|${activeRoom?.jid.orEmpty()}|${roomPagerState.currentPage}",
                                            pendingInputCursor = pendingInputCursor,
                                            onSelectionChange = { start, end -> viewModel.updateInputSelection(start, end) },
                                            onCancelReply = { viewModel.clearReplyMessage() },
                                            onSendVoice = { audioFile, durationSeconds -> viewModel.sendVoiceMessage(audioFile, durationSeconds) },
                                            translationPreferences = translationPrefs,
                                            onUpdateTranslationPreferences = { viewModel.updateTranslationPreferences(it) },
                                            isUploadingFile = isUploadingFile,
                                            isOmemoEnabled = if (allowOmemoForRoom) isOmemoActiveFor(room.jid, room.accountJid) else false,
                                            onToggleOmemo = if (allowOmemoForRoom) {
                                                {
                                                    val on = isOmemoActiveFor(room.jid, room.accountJid)
                                                    viewModel.setOmemoEnabledFor(room.jid, !on, room.accountJid)
                                                }
                                            } else null,
                                            onOpenOmemoDetails = if (allowOmemoForRoom) {
                                                {
                                                    overlayState.omemoSecurityTargetJid = room.jid
                                                    overlayState.omemoSecurityTargetAccountJid = room.accountJid
                                                    overlayState.showOmemoSecurityDialog = true
                                                }
                                            } else null
                                        )
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }

                1 -> {
                    // Direct Chats (1-on-1) View - Swipeable Dual Mode (List View / Active Conversation Screen)
                    val directChats by viewModel.filteredDirectChats.collectAsStateWithLifecycle()
                    val savedDirects by viewModel.savedDirectChats.collectAsStateWithLifecycle()
                    val filteredSavedDirects = remember(savedDirects, searchQuery) {
                        if (searchQuery.isBlank()) {
                            savedDirects
                        } else {
                            savedDirects.filter {
                                it.name.contains(searchQuery, ignoreCase = true) ||
                                    it.jid.contains(searchQuery, ignoreCase = true)
                            }
                        }
                    }
                    var showOnlySavedDirects by rememberSaveable { mutableStateOf(false) }

                    val hasDirectRoom = activeRoom?.let { !it.isGroupChat } == true
                    val chatPagerState = rememberPagerState(initialPage = if (isDirectActive) 1 else 0) {
                        if (hasDirectRoom) 2 else 1
                    }
                    var wasOnDirectPage1 by remember { mutableStateOf(isDirectActive) }

                    LaunchedEffect(isDirectActive, activeRoom?.jid) {
                        val target = if (isDirectActive) 1 else 0
                        if (chatPagerState.currentPage != target) {
                            if (!hasDirectRoom) {
                                chatPagerState.scrollToPage(0)
                            } else {
                                chatPagerState.animateScrollToPage(target)
                            }
                        }
                    }

                    LaunchedEffect(chatPagerState) {
                        androidx.compose.runtime.snapshotFlow {
                            chatPagerState.settledPage to chatPagerState.isScrollInProgress
                        }.collect { (settled, scrolling) ->
                            if (settled == 1) {
                                wasOnDirectPage1 = true
                            } else if (wasOnDirectPage1 && !scrolling && settled == 0 && isDirectActive) {
                                wasOnDirectPage1 = false
                                isDirectConversationOpen = false
                                viewModel.clearSelectedRoom()
                            }
                        }
                    }



                    HorizontalPager(
                        state = chatPagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = (chatPagerState.currentPage == 0 && isDirectActive),
                        key = { p -> "direct_page_$p" }
                    ) { page ->
                        if (page == 0) {
                            // MODE A: Direct Chat List View
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                            val baseDirectList = if (showOnlySavedDirects) filteredSavedDirects else directChats
                            val directUnreadByAccount = remember(baseDirectList) {
                                baseDirectList
                                    .groupBy { it.accountJid.trim().substringBefore("/").lowercase() }
                                    .mapValues { (_, list) -> list.sumOf { it.unreadCount } }
                            }
                            val displayedList = remember(baseDirectList, effectiveDirectAccountFilter) {
                                if (effectiveDirectAccountFilter.isBlank()) {
                                    baseDirectList
                                } else {
                                    baseDirectList.filter {
                                        it.accountJid.trim().substringBefore("/")
                                            .equals(effectiveDirectAccountFilter, ignoreCase = true)
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                // Filter Chips + Compact Account Dropdown Bar for Direct Chats List
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 1.dp
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        val chipDirectChatsCount = displayedList.size.takeIf { effectiveDirectAccountFilter.isNotBlank() && !showOnlySavedDirects }
                                            ?: if (effectiveDirectAccountFilter.isBlank()) directChats.size else directChats.count {
                                                it.accountJid.trim().substringBefore("/").equals(effectiveDirectAccountFilter, ignoreCase = true)
                                            }
                                        val chipSavedDirectsCount = displayedList.size.takeIf { effectiveDirectAccountFilter.isNotBlank() && showOnlySavedDirects }
                                            ?: if (effectiveDirectAccountFilter.isBlank()) filteredSavedDirects.size else filteredSavedDirects.count {
                                                it.accountJid.trim().substringBefore("/").equals(effectiveDirectAccountFilter, ignoreCase = true)
                                            }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilterChip(
                                                selected = !showOnlySavedDirects,
                                                onClick = { showOnlySavedDirects = false },
                                                label = { Text("${strings.allChats} ($chipDirectChatsCount)", fontSize = 12.sp) }
                                            )
                                            FilterChip(
                                                selected = showOnlySavedDirects,
                                                onClick = { showOnlySavedDirects = true },
                                                label = { Text("${strings.favoriteRooms} ($chipSavedDirectsCount)", fontSize = 12.sp) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Default.Star,
                                                        contentDescription = null,
                                                        tint = if (showOnlySavedDirects) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            )
                                        }
                                        if (distinctSavedAccounts.size > 1) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = strings.accountsButtonLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                AccountDropdownSelector(
                                                    label = "",
                                                    accounts = distinctSavedAccounts,
                                                    selectedAccountJid = effectiveDirectAccountFilter,
                                                    onSelectAccountJid = { selectedDirectAccountFilter = it },
                                                    accountConnectionStatuses = accountConnectionStatuses,
                                                    testTagPrefix = "direct_account_filter",
                                                    includeAllOption = true,
                                                    allOptionLabel = strings.allAccountsOption,
                                                    unreadCountByAccount = directUnreadByAccount,
                                                    compact = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (displayedList.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = when {
                                                searchQuery.isNotBlank() -> strings.noMatchingChats
                                                effectiveDirectAccountFilter.isNotBlank() && baseDirectList.isNotEmpty() -> strings.emptyAccountSectionLabel
                                                else -> strings.noDirectChats
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = if (searchQuery.isNotBlank()) strings.noMatchingChatsDesc else strings.noDirectChatsDesc,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        Button(
                                            onClick = {
                                                rosterSubTabRequest = 1
                                                rosterSubTabToken++
                                                activeNavIndex = 2
                                                viewModel.refreshRoster()
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(strings.chooseContact)
                                        }
                                    }
                                } else {
                                    val directListAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                                    val uniqueDisplayedDirects = remember(displayedList) {
                                        displayedList.distinctBy {
                                            "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.lowercase()}"
                                        }
                                    }
                                    val showAccountBadges = effectiveDirectAccountFilter.isBlank() && distinctSavedAccounts.size > 1
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 84.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(
                                            items = uniqueDisplayedDirects,
                                            key = { room -> "${room.accountJid.lowercase()}|${room.jid.lowercase()}" }
                                        ) { room ->
                                            val avatar = remember(room.jid, room.accountJid, directListAvatarRev) {
                                                viewModel.getRoomAvatar(room.jid, room.accountJid.ifBlank { null })
                                            }
                                            val isSelectedDirect = activeRoom?.jid.equals(room.jid, ignoreCase = true) &&
                                                (activeRoom?.accountJid.isNullOrBlank() || room.accountJid.isBlank() || activeRoom?.accountJid.equals(room.accountJid, ignoreCase = true))
                                            RoomItemCard(
                                                room = room,
                                                isSelected = isSelectedDirect,
                                                onClick = {
                                                    viewModel.selectRoom(room.jid, room.accountJid.ifBlank { null })
                                                    isDirectConversationOpen = true
                                                },
                                                roomAvatar = avatar,
                                                themePrefs = themePrefs,
                                                showAccountBadge = showAccountBadges
                                            )
                                        }
                                    }
                                }
                            }

                            FloatingActionButton(
                                onClick = {
                                    rosterSubTabRequest = 1
                                    rosterSubTabToken++
                                    activeNavIndex = 2
                                    viewModel.refreshRoster()
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp)
                                    .testTag("fab_new_direct_chat")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = strings.newChat
                                )
                            }
                            }
                        } else if (activeRoom?.let { !it.isGroupChat } == true) {
                            // MODE B: Active Direct Conversation Screen
                            val activeBareJid = activeRoom?.jid?.substringBefore("/")?.trim().orEmpty()
                            val activeAcct = activeRoom?.accountJid?.trim().orEmpty()
                            val allRosterContacts = viewModel.rosterContacts.collectAsStateWithLifecycle().value
                            val activeContact = allRosterContacts.find {
                                it.jid.substringBefore("/").trim().equals(activeBareJid, ignoreCase = true) &&
                                    (activeAcct.isBlank() || it.accountJid.equals(activeAcct, ignoreCase = true))
                            } ?: allRosterContacts.find {
                                it.jid.substringBefore("/").trim().equals(activeBareJid, ignoreCase = true)
                            }
                            val directDisplayName = activeContact?.displayName?.takeIf { it.isNotBlank() }
                                ?: activeRoom?.name
                                ?: ""
                            val directHeaderAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                            val roomAvatar = remember(activeRoom?.jid, activeRoom?.accountJid, directHeaderAvatarRev) {
                                activeRoom?.let { viewModel.getRoomAvatar(it.jid, it.accountJid.ifBlank { null }) }
                            }
                            var showDirectMenu by remember { mutableStateOf(false) }

                            Column(modifier = Modifier.fillMaxSize()) {
                                // Top Bar Header for Active Direct Conversation with Status Bar Inset
                                CompactTopBar(
                                    height = 48.dp,
                                    shadowElevation = 3.dp,
                                    navigationIcon = {
                                        IconButton(
                                            onClick = {
                                                isDirectConversationOpen = false
                                                viewModel.clearSelectedRoom()
                                            },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("btn_back_to_direct_list")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = strings.backToDirectChatListDesc,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    },
                                    title = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            // Avatar & Presence Indicator
                                            Box(contentAlignment = Alignment.BottomEnd) {
                                                val directBmp = com.ndregil.inchat.ui.components.rememberAvatarBitmap(roomAvatar)
                                                if (directBmp != null) {
                                                    Image(
                                                        bitmap = directBmp,
                                                        contentDescription = null,
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape),
                                                        contentScale = ContentScale.Crop
                                                    )
                                                } else {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = directDisplayName.ifBlank { "?" }.take(1).uppercase(Locale.getDefault()),
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 15.sp,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                    }
                                                }

                                                if (activeContact != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(11.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.surface)
                                                            .padding(1.5.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .clip(CircleShape)
                                                                .background(
                                                                    when (activeContact.presence) {
                                                                        UserPresence.ONLINE, UserPresence.CHAT -> OnlineGreen
                                                                        UserPresence.AWAY, UserPresence.XA -> AwayAmber
                                                                        UserPresence.DND -> DndRed
                                                                        else -> OfflineGray
                                                                    }
                                                                )
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            // Name & Presence Status
                                            val directAcctBare = remember(activeAcct, currentAccount.jid) {
                                                activeAcct.substringBefore("/").lowercase()
                                                    .ifBlank { null }
                                                    ?: currentAccount.jid.trim().substringBefore("/").lowercase()
                                            }
                                            val directSubText = if (activeContact != null) {
                                                val presText = activeContact.presence.name.lowercase(Locale.getDefault()).replaceFirstChar { it.uppercase() }
                                                if (activeContact.statusMessage.isNotBlank()) "${activeContact.statusMessage} • $presText" else presText
                                            } else {
                                                activeRoom?.jid ?: strings.directChatDefaultSub
                                            }
                                            val directSubColor = if (themePrefs.isCustomThemeEnabled) {
                                                try { Color(android.graphics.Color.parseColor(themePrefs.presenceOnlineColorHex)) } catch (e: Exception) { MaterialTheme.colorScheme.onSurfaceVariant }
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = directDisplayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontSize = themePrefs.contactFontSizeSp.sp,
                                                    lineHeight = (themePrefs.contactFontSizeSp * 1.15f).sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (themePrefs.isCustomThemeEnabled) {
                                                        try { Color(android.graphics.Color.parseColor(themePrefs.contactColorHex)) } catch (e: Exception) { Color.Unspecified }
                                                    } else {
                                                        Color.Unspecified
                                                    }
                                                )
                                                if (savedAccounts.size > 1 && directAcctBare.isNotBlank()) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                                            modifier = Modifier
                                                                .widthIn(max = 140.dp)
                                                                .testTag("direct_topbar_account_badge")
                                                        ) {
                                                            Text(
                                                                text = String.format(strings.viaAccountPrefix, directAcctBare),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontSize = 9.sp,
                                                                lineHeight = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = directSubText,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            lineHeight = 13.sp,
                                                            color = directSubColor,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = directSubText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        lineHeight = 13.sp,
                                                        color = directSubColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    actions = {
                                        // Action Buttons
                                        IconButton(
                                            onClick = { viewModel.initiateCall("Audio") }
                                        ) {
                                            Icon(
                                                Icons.Default.Call,
                                                contentDescription = strings.audioCallDesc,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.initiateCall("Video") }
                                        ) {
                                            Icon(
                                                Icons.Default.VideoCall,
                                                contentDescription = strings.videoCallDesc,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        val directTargetJid = activeRoom?.jid ?: ""
                                        val bareDirectJid = directTargetJid.trim().substringBefore("/").lowercase()
                                        val directAccountJid = activeRoom?.accountJid?.trim()?.substringBefore("/")?.lowercase()
                                        LaunchedEffect(bareDirectJid, directAccountJid) {
                                            if (bareDirectJid.isNotBlank()) {
                                                viewModel.refreshOmemoSupportFor(bareDirectJid, directAccountJid)
                                            }
                                        }
                                        val isDirectOmemo = bareDirectJid.isNotBlank() && isOmemoActiveFor(bareDirectJid, directAccountJid)
                                        val directOmemoSupport = if (bareDirectJid.isNotBlank()) {
                                            contactOmemoSupportComposite["$directAccountJid|$bareDirectJid"] ?: contactOmemoSupport[bareDirectJid]
                                        } else null
                                        val isDirectOmemoSupported = directOmemoSupport == true
                                        val isDirectOmemoUnsupported = isDirectOmemo && directOmemoSupport == false
                                        val warningLockColor = Color(0xFFF59E0B)
                                        IconButton(
                                            onClick = {
                                                overlayState.omemoSecurityTargetJid = bareDirectJid.ifBlank { directTargetJid }
                                                overlayState.omemoSecurityTargetAccountJid = directAccountJid
                                                overlayState.showOmemoSecurityDialog = true
                                            },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("btn_direct_omemo_lock")
                                        ) {
                                            Icon(
                                                imageVector = if (isDirectOmemo && isDirectOmemoSupported) {
                                                    Icons.Default.Lock
                                                } else {
                                                    Icons.Default.LockOpen
                                                },
                                                contentDescription = when {
                                                    isDirectOmemoUnsupported -> stringResource(R.string.omemo_cd_unsupported)
                                                    isDirectOmemo && isDirectOmemoSupported -> stringResource(R.string.omemo_cd_active)
                                                    else -> stringResource(R.string.omemo_title_xep)
                                                },
                                                tint = when {
                                                    isDirectOmemoUnsupported -> warningLockColor
                                                    isDirectOmemo && isDirectOmemoSupported -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Box {
                                            IconButton(
                                                onClick = { showDirectMenu = true },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Icon(Icons.Default.MoreVert, contentDescription = strings.chatMenuDesc, modifier = Modifier.size(20.dp))
                                            }

                                            DropdownMenu(
                                                expanded = showDirectMenu,
                                                onDismissRequest = { showDirectMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            when {
                                                                isDirectOmemoUnsupported -> stringResource(R.string.omemo_status_unsupported)
                                                                isDirectOmemo && isDirectOmemoSupported -> stringResource(R.string.omemo_status_active)
                                                                isDirectOmemo -> stringResource(R.string.omemo_status_checking)
                                                                else -> stringResource(R.string.omemo_status_disabled)
                                                            }
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (isDirectOmemo && isDirectOmemoSupported) {
                                                                Icons.Default.Lock
                                                            } else {
                                                                Icons.Default.LockOpen
                                                            },
                                                            contentDescription = null,
                                                            tint = when {
                                                                isDirectOmemoUnsupported -> warningLockColor
                                                                isDirectOmemo && isDirectOmemoSupported -> MaterialTheme.colorScheme.primary
                                                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                            }
                                                        )
                                                    },
                                                    onClick = {
                                                        showDirectMenu = false
                                                        overlayState.omemoSecurityTargetJid = bareDirectJid.ifBlank { directTargetJid }
                                                        overlayState.omemoSecurityTargetAccountJid = directAccountJid
                                                        overlayState.showOmemoSecurityDialog = true
                                                    }
                                                )
                                                val isCurrentBookmarked = activeRoom?.isBookmarked == true
                                                DropdownMenuItem(
                                                    text = { Text(if (isCurrentBookmarked) strings.removeFromFavorites else strings.addToFavoritesMenu) },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (isCurrentBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                            contentDescription = null
                                                        )
                                                    },
                                                    onClick = {
                                                        showDirectMenu = false
                                                        activeRoom?.let { viewModel.toggleSaveRoom(it.jid, it.accountJid.ifBlank { null }) }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(strings.chatColorsAndWallpaperMenu) },
                                                    leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                                    onClick = {
                                                        showDirectMenu = false
                                                        viewModel.isThemeWallpaperDialogOpen.value = true
                                                    }
                                                )
                                                val isDirectContactBlocked = bareDirectJid.isNotBlank() && blockedJids.contains(bareDirectJid)
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = if (isDirectContactBlocked) strings.unblockContact else strings.blockContact,
                                                            color = if (isDirectContactBlocked) OnlineGreen else DndRed
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (isDirectContactBlocked) Icons.Default.CheckCircle else Icons.Default.Block,
                                                            contentDescription = null,
                                                            tint = if (isDirectContactBlocked) OnlineGreen else DndRed
                                                        )
                                                    },
                                                    onClick = {
                                                        showDirectMenu = false
                                                        activeRoom?.let { room ->
                                                            val targetBare = room.jid.trim().substringBefore("/").lowercase()
                                                            if (isDirectContactBlocked) {
                                                                viewModel.unblockContact(targetBare, room.accountJid.ifBlank { null })
                                                                Toast.makeText(context, strings.contactUnblockedToast, Toast.LENGTH_SHORT).show()
                                                            } else {
                                                                pendingConfirmActionType = RoomActionConfirmationType.BLOCK_CONTACT.name
                                                                pendingConfirmRoomJid = targetBare
                                                                pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                                pendingConfirmRoomName = directDisplayName.ifBlank { targetBare }
                                                                pendingConfirmRoomIsGroup = false
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("menu_direct_toggle_block")
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(strings.clearChatHistoryMenu) },
                                                    leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
                                                    onClick = {
                                                        showDirectMenu = false
                                                        activeRoom?.let { room ->
                                                            pendingConfirmActionType = RoomActionConfirmationType.CLEAR_CHAT_HISTORY.name
                                                            pendingConfirmRoomJid = room.jid
                                                            pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                            pendingConfirmRoomName = room.name
                                                            pendingConfirmRoomIsGroup = room.isGroupChat
                                                        }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(strings.closeConversationMenu) },
                                                    leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                                                    onClick = {
                                                        showDirectMenu = false
                                                        activeRoom?.let { room ->
                                                            pendingConfirmActionType = RoomActionConfirmationType.CLOSE_CONVERSATION.name
                                                            pendingConfirmRoomJid = room.jid
                                                            pendingConfirmRoomAccountJid = room.accountJid.ifBlank { null }
                                                            pendingConfirmRoomName = room.name
                                                            pendingConfirmRoomIsGroup = room.isGroupChat
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                )

                                if (activeBareJid.isNotBlank() && blockedJids.contains(activeBareJid.lowercase())) {
                                    Surface(
                                        color = DndRed.copy(alpha = 0.12f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Block,
                                                    contentDescription = null,
                                                    tint = DndRed,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "${strings.blockedStatusLabel}: ${directDisplayName.ifBlank { activeBareJid }}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = DndRed,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    viewModel.unblockContact(activeBareJid)
                                                    Toast.makeText(context, strings.contactUnblockedToast, Toast.LENGTH_SHORT).show()
                                                },
                                                modifier = Modifier.testTag("btn_direct_banner_unblock")
                                            ) {
                                                Text(
                                                    text = strings.unblockContact,
                                                    color = OnlineGreen,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                // Message Feed (Direct Chat)
                                val directRoomJid = activeRoom?.jid ?: ""
                                val directMessages = remember(messages, directRoomJid) {
                                    if (directRoomJid.isBlank()) emptyList()
                                    else messages
                                        .filter { it.roomJid.equals(directRoomJid, ignoreCase = true) }
                                        .distinctBy { it.id }
                                }
                                val directListState = remember(directRoomJid) { androidx.compose.foundation.lazy.LazyListState() }

                                if (directRoomJid.isNotBlank()) {
                                    ChatAutoScrollEffect(
                                        listState = directListState,
                                        conversationKey = directRoomJid,
                                        messages = directMessages,
                                        bottomAnchorIndex = directMessages.size + 1,
                                        isActivelyViewed = activeNavIndex == 1 && isDirectActive,
                                        unreadCount = activeRoom?.unreadCount ?: 0,
                                        onMarkRead = { viewModel.markRoomAsRead(directRoomJid) }
                                    )
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    com.ndregil.inchat.ui.components.WallpaperBackground(
                                        wallpaperStyle = activeRoom?.wallpaperStyle ?: "default",
                                        customWallpaperUri = themePrefs.customWallpaperUri,
                                        opacity = themePrefs.wallpaperOpacity
                                    )

                                    if (directMessages.isEmpty()) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Person, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text("${strings.noDirectMessagesWithPrefix} ${activeRoom?.name ?: strings.thisContactFallback}", style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(strings.sendFirstDirectMessageHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    } else {
                                        LazyColumn(
                                            state = directListState,
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            item(key = "load_older_header_direct") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 6.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isLoadingOlder) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                            Text(
                                                                text = strings.loadingOlderMessages,
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    } else {
                                                        androidx.compose.material3.TextButton(
                                                            onClick = { viewModel.loadOlderMessagesForActiveRoom() }
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Refresh,
                                                                contentDescription = strings.loadOlderMessages,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = strings.loadOlderMessages,
                                                                style = MaterialTheme.typography.labelMedium
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            items(directMessages, key = { msg -> msg.id }, contentType = { msg -> msg.messageType }) { msg ->
                                                val directBubbleAcctBare = activeRoom?.accountJid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                                                val directBubbleAcct = savedAccounts.find {
                                                    it.jid.trim().substringBefore("/").lowercase().equals(directBubbleAcctBare, ignoreCase = true)
                                                } ?: currentAccount
                                                MessageBubble(
                                                    message = msg,
                                                    myNickname = activeRoom?.myNickname?.ifBlank { directBubbleAcct.nickname } ?: directBubbleAcct.nickname,
                                                    onSenderClick = { },
                                                    onReplyClick = { replyMsg -> viewModel.setReplyMessage(replyMsg) },
                                                    onQuoteClick = { quoteMsg -> viewModel.quoteMessage(quoteMsg) },
                                                    onMentionClick = { nick -> viewModel.insertMention(nick) },
                                                    onTranslateClick = { translateMsg ->
                                                        viewModel.translateMessage(
                                                            messageId = translateMsg.id,
                                                            accountJid = translateMsg.accountJid.ifBlank { activeRoom?.accountJid }
                                                        )
                                                    },
                                                    isTranslating = translatingMessageIds.contains(msg.id),
                                                    onEditClick = { editMsg -> viewModel.startEditingMessage(editMsg) },
                                                    onViewProfile = { profileMsg ->
                                                        val roomSnapshot = activeRoom
                                                        val targetNick = profileMsg.senderNickname
                                                        val occ = viewModel.activeRoomOccupants.value.find {
                                                            it.nickname.equals(targetNick, ignoreCase = true)
                                                        } ?: com.ndregil.inchat.data.model.RoomOccupant(
                                                            nickname = targetNick,
                                                            jid = profileMsg.senderJid,
                                                            isMe = profileMsg.isMine,
                                                            avatarKey = profileMsg.avatarKey.ifBlank { profileMsg.senderJid }
                                                        )
                                                        val targets = resolveProfileLookupTargets(
                                                            occupantJid = occ.jid.ifBlank { profileMsg.senderJid },
                                                            occupantFullJid = occ.fullJid,
                                                            roomJid = roomSnapshot?.takeIf { it.isGroupChat }?.jid ?: "",
                                                            nickname = targetNick,
                                                            isMe = occ.isMe || profileMsg.isMine,
                                                            ownAccountJid = roomSnapshot?.accountJid?.ifBlank { currentAccount.jid } ?: currentAccount.jid
                                                        )
                                                        if (targets.isNotEmpty()) {
                                                            overlayState.isLoadingProfile = true
                                                            coroutineScope.launch {
                                                                val profile = loadOccupantProfileForDialog(
                                                                    viewModel = viewModel,
                                                                    occupant = occ.copy(jid = occ.jid.ifBlank { profileMsg.senderJid }),
                                                                    room = roomSnapshot,
                                                                    ownAccountJid = currentAccount.jid
                                                                )
                                                                if (overlayState.isLoadingProfile) {
                                                                    overlayState.isLoadingProfile = false
                                                                    overlayState.selectedProfileOccupant = Pair(occ, profile)
                                                                }
                                                            }
                                                        } else {
                                                            overlayState.selectedProfileOccupant = Pair(occ, null)
                                                        }
                                                    },
                                                    onQuerySoftwareVersion = { jid, callback -> viewModel.querySoftwareVersion(jid, callback) },
                                                    onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, callback -> viewModel.querySoftwareVersion(jid, forceRefresh, callback) },
                                                    bubbleTheme = activeRoom?.bubbleTheme ?: "dregil-theme",
                                                    isDark = isDarkMode,
                                                    themePrefs = themePrefs
                                                )
                                            }
                                            item(key = "bottom_anchor_direct") {
                                                Spacer(modifier = Modifier.height(1.dp))
                                            }
                                        }

                                        ScrollNavigationButtons(
                                            listState = directListState,
                                            totalMessagesCount = directMessages.size,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 12.dp, bottom = 12.dp)
                                        )
                                    }
                                }

                                // Chat Input Bar
                                val directSenderAcctBare = activeAcct.substringBefore("/").lowercase()
                                val directSenderAcct = savedAccounts.find {
                                    it.jid.trim().substringBefore("/").lowercase().equals(directSenderAcctBare, ignoreCase = true)
                                } ?: currentAccount
                                val directSenderNickname = activeRoom?.myNickname?.ifBlank {
                                    directSenderAcct.nickname.ifBlank {
                                        directSenderAcct.username.ifBlank {
                                            directSenderAcct.jid.substringBefore("@")
                                        }
                                    }
                                }.orEmpty()
                                val directAcctKey = (activeRoom?.accountJid ?: activeAcct).trim().substringBefore("/").lowercase()
                                val directBareKey = directRoomJid.trim().substringBefore("/").lowercase()
                                val directTypingUsers = typingUsersByRoom["$directAcctKey|$directBareKey"]
                                    ?: typingUsersByRoom[directBareKey].orEmpty()
                                val activeDirectTransfers = jingleFileTransfers.filter {
                                    it.peerJid.trim().substringBefore("/").equals(directBareKey, ignoreCase = true) &&
                                        it.state == com.ndregil.inchat.data.model.JingleTransferState.TRANSFERRING
                                }
                                activeDirectTransfers.forEach { xfer ->
                                    val pct = if (xfer.fileSize > 0L) ((xfer.bytesTransferred * 100L) / xfer.fileSize).toInt().coerceIn(0, 100) else 0
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth().testTag("jingle_transfer_progress_${xfer.sid}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = String.format(strings.fileTransferProgressFormat, xfer.fileName, pct),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { viewModel.dismissJingleFileTransfer(xfer.sid, xfer.accountJid.ifBlank { null }) },
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                                ChatInputBar(
                                    inputText = currentInput,
                                    onInputChange = {
                                        viewModel.currentInputText.value = it
                                        viewModel.notifyTypingChanged(it)
                                    },
                                    onSendMessage = { viewModel.sendMessage(it) },
                                    editingMessage = editingMessage,
                                    onCancelEdit = { viewModel.cancelEditingMessage() },
                                    typingUsers = directTypingUsers,
                                    onShareLocation = { lat, lng, label, desc -> viewModel.shareLocation(lat, lng, label, desc) },
                                    onAttachPhoto = { uri, name, size ->
                                        overlayState.pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                                            context = context,
                                            uri = uri,
                                            fallbackName = name,
                                            fallbackSize = size,
                                            fallbackMime = "image/jpeg"
                                        )
                                    },
                                    onAttachMedia = { uri, name, size, mime ->
                                        overlayState.pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                                            context = context,
                                            uri = uri,
                                            fallbackName = name.takeIf { it.isNotBlank() },
                                            fallbackSize = size,
                                            fallbackMime = mime
                                        )
                                    },
                                    onAttachClick = { filePicker.launch(arrayOf("*/*")) },
                                    onCallClick = { viewModel.initiateCall(it) },
                                    whisperTarget = null,
                                    senderNickname = directSenderNickname,
                                    replyingToMessage = replyingToMessage,
                                    inputFocusTrigger = inputFocusTrigger,
                                    focusResetKey = "${activeRoom?.accountJid.orEmpty()}|${activeRoom?.jid.orEmpty()}|$isDirectConversationOpen",
                                    pendingInputCursor = pendingInputCursor,
                                    onSelectionChange = { start, end -> viewModel.updateInputSelection(start, end) },
                                    onCancelReply = { viewModel.clearReplyMessage() },
                                    onSendVoice = { audioFile, durationSeconds ->
                                        viewModel.sendVoiceMessage(audioFile, durationSeconds)
                                    },
                                    translationPreferences = translationPrefs,
                                    onUpdateTranslationPreferences = { viewModel.updateTranslationPreferences(it) },
                                    isUploadingFile = isUploadingFile,
                                    isOmemoEnabled = activeRoom?.let { room -> isOmemoActiveFor(room.jid, room.accountJid) } == true,
                                    isOmemoSupportedByContact = activeRoom?.let { room ->
                                        val bare = room.jid.trim().substringBefore("/").lowercase()
                                        val acct = room.accountJid.trim().substringBefore("/").lowercase()
                                        contactOmemoSupportComposite["$acct|$bare"] ?: contactOmemoSupport[bare]
                                    },
                                    onToggleOmemo = {
                                        activeRoom?.let { room ->
                                            val bare = room.jid.trim().substringBefore("/").lowercase()
                                            val acct = room.accountJid.trim().substringBefore("/").lowercase()
                                            val on = isOmemoActiveFor(bare, acct)
                                            viewModel.setOmemoEnabledFor(bare, !on, acct)
                                        }
                                    },
                                    onOpenOmemoDetails = {
                                        overlayState.omemoSecurityTargetJid = activeRoom?.jid?.trim()?.substringBefore("/")?.lowercase()
                                        overlayState.omemoSecurityTargetAccountJid = activeRoom?.accountJid
                                        overlayState.showOmemoSecurityDialog = true
                                    }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // XMPP Roster & Contacts (RFC 6121 / XEP-0115 / XEP-0172)
                    LaunchedEffect(Unit) {
                        viewModel.refreshRoster()
                    }
                    RosterContactsScreen(
                        viewModel = viewModel,
                        onStartDirectChat = { jid, name ->
                            viewModel.startDirectChat(jid, name)
                            isDirectConversationOpen = true
                            activeNavIndex = 1
                        },
                        themePrefs = themePrefs,
                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                        initialSubTab = rosterSubTabRequest,
                        subTabRequestToken = rosterSubTabToken,
                        onStartDirectChatWithAccount = { jid, name, acct ->
                            viewModel.startDirectChat(jid, name, acct)
                            isDirectConversationOpen = true
                            activeNavIndex = 1
                        }
                    )
                }

                3 -> {
                    // Public MUC Directory, Manual Disco Server & Local Service Discovery
                    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
                    val isServicesLoading by viewModel.isServicesLoading.collectAsStateWithLifecycle()
                    val localServicesError by viewModel.localServicesError.collectAsStateWithLifecycle()
                    val hasAttemptedLocalServices by viewModel.hasAttemptedLocalServices.collectAsStateWithLifecycle()
                    val directoryError by viewModel.directoryError.collectAsStateWithLifecycle()
                    val serverDiscoResult by viewModel.discoverServerDiscoResult.collectAsStateWithLifecycle()
                    val isDiscoServerLoading by viewModel.isDiscoverServerDiscoLoading.collectAsStateWithLifecycle()
                    val directoryAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                    val mergedJoinedAndSavedRooms = remember(savedRooms, allRooms) {
                        (savedRooms + allRooms).distinctBy {
                            "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.lowercase()}"
                        }
                    }
                    val activeDiscoverAccount = remember(discoverAccountJid, savedAccounts, currentAccount) {
                        val clean = discoverAccountJid.trim().substringBefore("/").lowercase()
                        savedAccounts.find {
                            it.jid.trim().substringBefore("/").equals(clean, ignoreCase = true)
                        } ?: currentAccount
                    }
                    val activeDiscoverConnStatus = remember(activeDiscoverAccount.jid, accountConnectionStatuses, focusedConnectionStatus) {
                        val clean = activeDiscoverAccount.jid.trim().substringBefore("/").lowercase()
                        if (clean.isNotBlank()) accountConnectionStatuses[clean] ?: focusedConnectionStatus else focusedConnectionStatus
                    }

                    LaunchedEffect(activeDiscoverAccount.jid, activeDiscoverConnStatus) {
                        if (directoryRooms.isEmpty() && !isDirectoryLoading && directoryQuery.isBlank() && !hasLoadedDirectoryOnce) {
                            viewModel.loadDirectory(accountJid = activeDiscoverAccount.jid.ifBlank { null })
                        }
                        if (activeDiscoverConnStatus == ConnectionStatus.CONNECTED && discoveredServices.isEmpty() && !hasAttemptedLocalServices) {
                            viewModel.discoverLocalServices(activeDiscoverAccount.jid.ifBlank { null })
                        }
                    }

                    RoomDirectoryScreen(
                        directoryRooms = directoryRooms,
                        discoveredServices = discoveredServices,
                        joinedRooms = mergedJoinedAndSavedRooms,
                        isLoading = isDirectoryLoading,
                        isServicesLoading = isServicesLoading,
                        activeSearchQuery = directoryQuery,
                        serverDomain = activeDiscoverAccount.domain.ifBlank { currentAccount.domain },
                        onRefresh = { query ->
                            viewModel.loadDirectory(query, accountJid = activeDiscoverAccount.jid.ifBlank { null })
                        },
                        onDiscoverLocal = {
                            viewModel.discoverLocalServices(activeDiscoverAccount.jid.ifBlank { null })
                        },
                        onJoinRoom = { dirRoom ->
                            viewModel.joinOrCreateRoom(
                                roomJid = dirRoom.jid,
                                roomName = dirRoom.name,
                                nickname = activeDiscoverAccount.nickname,
                                topic = dirRoom.description,
                                accountJid = activeDiscoverAccount.jid.ifBlank { null }
                            )
                            activeNavIndex = 0
                        },
                        onSaveRoom = { dirRoom ->
                            val cleanAcct = activeDiscoverAccount.jid.trim().substringBefore("/").lowercase()
                            val alreadyBookmarked = mergedJoinedAndSavedRooms.any {
                                it.jid.equals(dirRoom.jid, ignoreCase = true) && it.isBookmarked &&
                                    (cleanAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.trim().substringBefore("/").lowercase() == cleanAcct)
                            }
                            if (alreadyBookmarked) {
                                viewModel.toggleSaveRoom(dirRoom.jid, activeDiscoverAccount.jid.ifBlank { null })
                            } else {
                                viewModel.saveRoom(
                                    roomJid = dirRoom.jid,
                                    roomName = dirRoom.name,
                                    nickname = activeDiscoverAccount.nickname,
                                    topic = dirRoom.description,
                                    accountJid = activeDiscoverAccount.jid.ifBlank { null }
                                )
                            }
                        },
                        onSelectJoinedRoom = { jid ->
                            val acctArg = activeDiscoverAccount.jid.ifBlank { null }
                            val cleanAcct = acctArg?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                            val matchedRoom = mergedJoinedAndSavedRooms.find {
                                it.jid.equals(jid, ignoreCase = true) &&
                                    (cleanAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.trim().substringBefore("/").lowercase() == cleanAcct)
                            }
                            val isDirect = matchedRoom != null && !matchedRoom.isGroupChat
                            viewModel.selectRoom(jid, acctArg)
                            if (isDirect) isDirectConversationOpen = true
                            activeNavIndex = if (isDirect) 1 else 0
                        },
                        onOpenCreateRoom = {
                            joinCreatePreferredAccountJid = activeDiscoverAccount.jid
                            joinCreatePreferredMucDomain = ""
                            viewModel.isJoinCreateDialogOpen.value = true
                        },
                        serverDiscoResult = serverDiscoResult,
                        isDiscoServerLoading = isDiscoServerLoading,
                        onDiscoServer = { targetJid, node ->
                            viewModel.discoServer(targetJid, node, accountJid = activeDiscoverAccount.jid.ifBlank { null })
                        },
                        onJoinDiscoveredRoom = { discRoom ->
                            viewModel.joinOrCreateRoom(
                                roomJid = discRoom.jid,
                                roomName = discRoom.name,
                                nickname = activeDiscoverAccount.nickname,
                                topic = discRoom.description.ifBlank { discRoom.subject },
                                accountJid = activeDiscoverAccount.jid.ifBlank { null }
                            )
                            activeNavIndex = 0
                        },
                        avatarRevision = directoryAvatarRev,
                        getRoomAvatar = { jid ->
                            viewModel.getRoomAvatar(jid, activeDiscoverAccount.jid.ifBlank { null })
                        },
                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                        availableAccounts = savedAccounts,
                        selectedAccountJid = discoverAccountJid,
                        onSelectAccountJid = { acct -> viewModel.selectDiscoverAccount(acct) },
                        accountConnectionStatuses = accountConnectionStatuses,
                        onJoinRoomWithAccount = { dirRoom, acct ->
                            val targetAcctObj = savedAccounts.find {
                                it.jid.trim().substringBefore("/").equals(acct?.trim()?.substringBefore("/"), ignoreCase = true)
                            } ?: activeDiscoverAccount
                            viewModel.joinOrCreateRoom(
                                roomJid = dirRoom.jid,
                                roomName = dirRoom.name,
                                nickname = targetAcctObj.nickname,
                                topic = dirRoom.description,
                                accountJid = acct
                            )
                            activeNavIndex = 0
                        },
                        onSaveRoomWithAccount = { dirRoom, acct ->
                            val cleanAcct = acct?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                            val targetAcctObj = savedAccounts.find {
                                it.jid.trim().substringBefore("/").equals(cleanAcct, ignoreCase = true)
                            } ?: activeDiscoverAccount
                            val alreadyBookmarked = mergedJoinedAndSavedRooms.any {
                                it.jid.equals(dirRoom.jid, ignoreCase = true) && it.isBookmarked &&
                                    (cleanAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.trim().substringBefore("/").lowercase() == cleanAcct)
                            }
                            if (alreadyBookmarked) {
                                viewModel.toggleSaveRoom(dirRoom.jid, acct)
                            } else {
                                viewModel.saveRoom(
                                    roomJid = dirRoom.jid,
                                    roomName = dirRoom.name,
                                    nickname = targetAcctObj.nickname,
                                    topic = dirRoom.description,
                                    accountJid = acct
                                )
                            }
                        },
                        onSelectJoinedRoomWithAccount = { jid, acct ->
                            val cleanAcct = acct?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                            val matchedRoom = mergedJoinedAndSavedRooms.find {
                                it.jid.equals(jid, ignoreCase = true) &&
                                    (cleanAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.trim().substringBefore("/").lowercase() == cleanAcct)
                            }
                            val isDirect = matchedRoom != null && !matchedRoom.isGroupChat
                            viewModel.selectRoom(jid, acct)
                            if (isDirect) isDirectConversationOpen = true
                            activeNavIndex = if (isDirect) 1 else 0
                        },
                        onJoinDiscoveredRoomWithAccount = { discRoom, acct ->
                            val targetAcctObj = savedAccounts.find {
                                it.jid.trim().substringBefore("/").equals(acct?.trim()?.substringBefore("/"), ignoreCase = true)
                            } ?: activeDiscoverAccount
                            viewModel.joinOrCreateRoom(
                                roomJid = discRoom.jid,
                                roomName = discRoom.name,
                                nickname = targetAcctObj.nickname,
                                topic = discRoom.description.ifBlank { discRoom.subject },
                                saveToBookmarks = false,
                                autoJoin = false,
                                accountJid = acct
                            )
                            activeNavIndex = 0
                        },
                        onJoinRoomWithOptions = { dirRoom, acct, saveToBookmarks, autoJoin ->
                            val resolvedAcct = acct?.takeIf { it.isNotBlank() } ?: activeDiscoverAccount.jid.ifBlank { null }
                            val cleanAcct = resolvedAcct?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                            val targetAcctObj = savedAccounts.find {
                                it.jid.trim().substringBefore("/").equals(cleanAcct, ignoreCase = true)
                            } ?: activeDiscoverAccount
                            val wasBookmarked = mergedJoinedAndSavedRooms.any {
                                it.jid.equals(dirRoom.jid, ignoreCase = true) && it.isBookmarked &&
                                    (cleanAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.trim().substringBefore("/").lowercase() == cleanAcct)
                            }
                            viewModel.joinOrCreateRoom(
                                roomJid = dirRoom.jid,
                                roomName = dirRoom.name,
                                nickname = targetAcctObj.nickname,
                                topic = dirRoom.description,
                                saveToBookmarks = saveToBookmarks,
                                autoJoin = autoJoin,
                                accountJid = resolvedAcct,
                                onResult = { res ->
                                    if (res.isSuccess && wasBookmarked && !saveToBookmarks) {
                                        viewModel.toggleSaveRoom(dirRoom.jid, resolvedAcct)
                                    }
                                }
                            )
                            activeNavIndex = 0
                        },
                        onJoinDiscoveredRoomWithOptions = { discRoom, acct, saveToBookmarks, autoJoin ->
                            val resolvedAcct = acct?.takeIf { it.isNotBlank() } ?: activeDiscoverAccount.jid.ifBlank { null }
                            val cleanAcct = resolvedAcct?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                            val targetAcctObj = savedAccounts.find {
                                it.jid.trim().substringBefore("/").equals(cleanAcct, ignoreCase = true)
                            } ?: activeDiscoverAccount
                            val wasBookmarked = mergedJoinedAndSavedRooms.any {
                                it.jid.equals(discRoom.jid, ignoreCase = true) && it.isBookmarked &&
                                    (cleanAcct.isBlank() || it.accountJid.isBlank() || it.accountJid.trim().substringBefore("/").lowercase() == cleanAcct)
                            }
                            viewModel.joinOrCreateRoom(
                                roomJid = discRoom.jid,
                                roomName = discRoom.name,
                                nickname = targetAcctObj.nickname,
                                topic = discRoom.description.ifBlank { discRoom.subject },
                                saveToBookmarks = saveToBookmarks,
                                autoJoin = autoJoin,
                                accountJid = resolvedAcct,
                                onResult = { res ->
                                    if (res.isSuccess && wasBookmarked && !saveToBookmarks) {
                                        viewModel.toggleSaveRoom(discRoom.jid, resolvedAcct)
                                    }
                                }
                            )
                            activeNavIndex = 0
                        },
                        onDiscoverLocalForAccount = { acct ->
                            viewModel.discoverLocalServices(acct)
                        },
                        onDiscoServerForAccount = { targetJid, node, acct ->
                            viewModel.discoServer(targetJid, node, accountJid = acct)
                        },
                        onOpenCreateRoomForAccount = { acct ->
                            joinCreatePreferredAccountJid = acct.orEmpty()
                            joinCreatePreferredMucDomain = ""
                            viewModel.isJoinCreateDialogOpen.value = true
                        },
                        onOpenCreateRoomForService = { serviceJid, acct ->
                            joinCreatePreferredAccountJid = acct.orEmpty()
                            joinCreatePreferredMucDomain = serviceJid
                            viewModel.isJoinCreateDialogOpen.value = true
                        },
                        getRoomAvatarForAccount = { jid, acct ->
                            viewModel.getRoomAvatar(jid, acct)
                        },
                        currentPage = directoryCurrentPage,
                        hasNextPage = directoryHasNextPage,
                        onLoadPage = { query, page ->
                            viewModel.loadDirectory(
                                query = query,
                                accountJid = activeDiscoverAccount.jid.ifBlank { null },
                                page = page
                            )
                        },
                        onRefreshPage = { query, page ->
                            viewModel.loadDirectory(
                                query = query,
                                accountJid = activeDiscoverAccount.jid.ifBlank { null },
                                page = page,
                                forceRefresh = true
                            )
                        },
                        directoryError = directoryError,
                        localServicesError = localServicesError
                    )
                }

                4 -> {
                    if (showBookmarksScreen) {
                        val bookmarksAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                        val isSyncingBookmarks by viewModel.isSyncingBookmarks.collectAsStateWithLifecycle()
                        ManageBookmarksScreen(
                            savedRooms = savedRooms,
                            onToggleAutoJoin = { jid, autoJoin -> viewModel.updateRoomAutoJoin(jid, autoJoin) },
                            onRemoveBookmark = { jid -> viewModel.removeSavedRoom(jid) },
                            onUpdateRoomColor = { jid, color -> viewModel.updateRoomColor(jid, color) },
                            onJoinRoom = { room ->
                                val acctArg = room.accountJid.ifBlank { null }
                                val cleanRoomAcct = room.accountJid.trim().substringBefore("/")
                                val acctObj = savedAccounts.find {
                                    cleanRoomAcct.isNotBlank() && it.jid.trim().substringBefore("/").equals(cleanRoomAcct, ignoreCase = true)
                                } ?: currentAccount
                                val nick = room.myNickname.ifBlank { acctObj.nickname.ifBlank { acctObj.username } }
                                if (room.isJoined) {
                                    showBookmarksScreen = false
                                    bookmarksOpenedFromSettings = false
                                    activeNavIndex = if (room.isGroupChat) 0 else 1
                                    viewModel.selectRoom(room.jid, acctArg, skipAutoJoin = true)
                                } else {
                                    viewModel.joinOrCreateRoom(
                                        roomJid = room.jid,
                                        roomName = room.name,
                                        nickname = nick,
                                        topic = room.topic,
                                        password = room.password.orEmpty(),
                                        saveToBookmarks = false,
                                        selectOnSuccess = false,
                                        accountJid = acctArg
                                    ) { result ->
                                        if (result.isSuccess) {
                                            showBookmarksScreen = false
                                            bookmarksOpenedFromSettings = false
                                            activeNavIndex = if (room.isGroupChat) 0 else 1
                                            viewModel.selectRoom(room.jid, acctArg, skipAutoJoin = true)
                                        }
                                    }
                                }
                            },
                            onUpdateBookmarkDetails = { jid, name, nick ->
                                val targetRoom = savedRooms.find { it.jid.equals(jid, ignoreCase = true) }
                                viewModel.updateBookmarkDetails(jid, name, nick, targetRoom?.accountJid?.ifBlank { null })
                            },
                            onOpenRoomConfig = { jid -> viewModel.openRoomManagementForBookmark(jid, "config") },
                            onAddBookmark = { jid, name, nick, password, autoJoin ->
                                viewModel.saveRoom(
                                    roomJid = jid,
                                    roomName = name,
                                    nickname = nick,
                                    password = password,
                                    isAutoJoin = autoJoin
                                )
                            },
                            onOpenJoinRoom = {
                                viewModel.clearJoinStatus()
                                viewModel.isJoinCreateDialogOpen.value = true
                            },
                            defaultNickname = currentAccount.nickname,
                            defaultMucDomain = currentAccount.domain.trim().takeIf { it.isNotBlank() }?.let { "conference.$it" } ?: "",
                            onBack = {
                                showBookmarksScreen = false
                                if (!bookmarksOpenedFromSettings) {
                                    activeNavIndex = 0
                                }
                                bookmarksOpenedFromSettings = false
                            },
                            avatarRevision = bookmarksAvatarRev,
                            getRoomAvatar = { jid -> viewModel.getRoomAvatar(jid) },
                            onToggleAutoJoinForRoom = { room, autoJoin ->
                                viewModel.updateRoomAutoJoin(room.jid, autoJoin, room.accountJid.ifBlank { null })
                            },
                            onRemoveBookmarkForRoom = { room ->
                                viewModel.removeSavedRoom(room.jid, room.accountJid.ifBlank { null })
                            },
                            onUpdateRoomColorForRoom = { room, color ->
                                viewModel.updateRoomColor(room.jid, color, room.accountJid.ifBlank { null })
                            },
                            onUpdateBookmarkDetailsForRoom = { room, name, nick ->
                                viewModel.updateBookmarkDetails(room.jid, name, nick, room.accountJid.ifBlank { null })
                            },
                            onOpenRoomConfigForRoom = { room ->
                                viewModel.openRoomManagementForBookmark(room.jid, "config", room.accountJid.ifBlank { null })
                            },
                            onOpenRoomAdminPanel = { jid ->
                                viewModel.openRoomManagementForBookmark(jid, "admin")
                            },
                            onOpenRoomAdminPanelForRoom = { room ->
                                viewModel.openRoomManagementForBookmark(room.jid, "admin", room.accountJid.ifBlank { null })
                            },
                            getRoomAvatarForRoom = { room ->
                                viewModel.getRoomAvatar(room.jid, room.accountJid.ifBlank { null })
                            },
                            availableAccounts = savedAccounts,
                            onAddBookmarkWithAccount = { jid, name, nick, password, acct, autoJoin ->
                                viewModel.saveRoom(
                                    roomJid = jid,
                                    roomName = name,
                                    nickname = nick,
                                    password = password,
                                    accountJid = acct,
                                    isAutoJoin = autoJoin
                                )
                            },
                            currentAccountJid = currentAccount.jid,
                            accountConnectionStatuses = accountConnectionStatuses,
                            getAccountAvatar = { jid -> viewModel.getAccountAvatar(jid) },
                            onUpdateBookmarkDetailsWithResult = { room, name, nick, onResult ->
                                viewModel.updateBookmarkDetails(room.jid, name, nick, room.accountJid.ifBlank { null }, onResult)
                            },
                            onAddBookmarkWithResult = { jid, name, nick, password, acct, autoJoin, onResult ->
                                viewModel.saveRoom(
                                    roomJid = jid,
                                    roomName = name,
                                    nickname = nick,
                                    password = password,
                                    accountJid = acct,
                                    isAutoJoin = autoJoin,
                                    onResult = onResult
                                )
                            },
                            onSyncBookmarks = {
                                viewModel.syncBookmarks(null)
                            },
                            isSyncingBookmarks = isSyncingBookmarks,
                            onUpdateBookmarkPassword = { room, password, onResult ->
                                viewModel.updateBookmarkPassword(room.jid, password, room.accountJid.ifBlank { null }, onResult)
                            },
                            onRemoveBookmarkWithResult = { room, onResult ->
                                viewModel.removeSavedRoom(room.jid, room.accountJid.ifBlank { null }, onResult)
                            },
                            onToggleAutoJoinWithResult = { room, autoJoin, onResult ->
                                viewModel.updateRoomAutoJoin(room.jid, autoJoin, room.accountJid.ifBlank { null }, onResult)
                            }
                        )
                    } else if (showCustomThemeScreen) {
                        CustomThemeScreen(
                            currentPrefs = themePrefs,
                            onPrefsChange = { viewModel.updateThemePreferences(it) },
                            onBack = { showCustomThemeScreen = false }
                        )
                    } else if (!showAccountSettingsDirectly) {
                        val settingsAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
                        var omemoRefreshTick by remember { mutableIntStateOf(0) }
                        LaunchedEffect(focusedConnectionStatus, currentAccount.jid) {
                            if (focusedConnectionStatus == ConnectionStatus.CONNECTED) {
                                repeat(10) {
                                    if (viewModel.getOwnOmemoFingerprint() != null && viewModel.getOwnOmemoDeviceId() != null) {
                                        return@LaunchedEffect
                                    }
                                    kotlinx.coroutines.delay(1000L)
                                    omemoRefreshTick += 1
                                }
                            }
                        }
                        SettingsScreen(
                            currentAccount = currentAccount,
                            connectionStatus = focusedConnectionStatus,
                            onConnect = { acc, pwd -> viewModel.connectAccount(acc, pwd) },
                            onDisconnect = { viewModel.disconnectAccount(currentAccount.jid) },
                            backupStatus = backupStatus,
                            isBackupLoading = isBackupLoading,
                            onExportBackup = { uri, pwd -> viewModel.exportBackup(uri, pwd) },
                            onImportBackup = { uri, pwd -> viewModel.importBackup(uri, pwd) },
                            onClearBackupStatus = { viewModel.clearBackupStatus() },
                            onUpdateAvatar = { viewModel.updateAvatar(it) },
                            myAvatar = viewModel.myAvatar.collectAsStateWithLifecycle().value,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = { viewModel.toggleDarkMode(systemDark) },
                            onNavigateToBookmarks = {
                                bookmarksOpenedFromSettings = true
                                showBookmarksScreen = true
                            },
                            onNavigateToCustomTheme = { showCustomThemeScreen = true },
                            onSwitchToAccountTab = {
                                viewModel.switchAccount {
                                    initialAccountTabSet = 1
                                    showAccountSettingsDirectly = true
                                }
                            },
                            autoApproveSubscription = viewModel.autoApproveSubscription.collectAsStateWithLifecycle().value,
                            onToggleAutoApproveSubscription = { viewModel.setAutoApproveSubscription(it) },
                            translationPreferences = viewModel.translationPreferences.collectAsStateWithLifecycle().value,
                            onUpdateTranslationPreferences = { viewModel.updateTranslationPreferences(it) },
                            themePreferences = viewModel.themePreferences.collectAsStateWithLifecycle().value,
                            onUpdateThemePreferences = { viewModel.updateThemePreferences(it) },
                            onSignOut = {
                                viewModel.signOut {
                                    initialAccountTabSet = 1
                                    showAccountSettingsDirectly = true
                                }
                            },
                            onExitApp = {
                                viewModel.exitApp {
                                    try {
                                        android.os.Process.killProcess(android.os.Process.myPid())
                                    } catch (_: Exception) {}
                                    kotlin.system.exitProcess(0)
                                }
                            },
                            updateUiState = viewModel.updateUiState.collectAsStateWithLifecycle().value,
                            onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                            onToggleAutoCheckUpdates = { viewModel.setAutoCheckUpdates(it) },
                            onOpenUpdateDialog = { viewModel.openUpdateDialogFromNotification() },
                            buildUnknownAppsSettingsIntent = { viewModel.buildUnknownAppsSettingsIntent() },
                            onUnknownAppsSettingsReturned = { viewModel.onUnknownAppsSettingsReturned() },
                            onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                            autoTrustOmemo = viewModel.autoTrustOmemo.collectAsStateWithLifecycle().value,
                            ownOmemoFingerprint = remember(focusedConnectionStatus, currentAccount.jid, omemoRefreshTick) { viewModel.getOwnOmemoFingerprint() },
                            ownOmemoDeviceId = remember(focusedConnectionStatus, currentAccount.jid, omemoRefreshTick) { viewModel.getOwnOmemoDeviceId() },
                            onToggleAutoTrustOmemo = { viewModel.setAutoTrustOmemo(it) },
                            onOpenStanzaDebug = { viewModel.isStanzaConsoleOpen.value = true },
                            googleAdminState = viewModel.googleAdminState.collectAsStateWithLifecycle().value,
                            openReportCount = viewModel.jelajahReports.collectAsStateWithLifecycle().value.count { it.status == "OPEN" },
                            bannedUserCount = viewModel.jelajahBannedUsers.collectAsStateWithLifecycle().value.size,
                            jelajahAdmins = viewModel.jelajahAdmins.collectAsStateWithLifecycle().value,
                            onGoogleAdminSignedIn = { viewModel.refreshGoogleAdminState() },
                            onVerifyGoogleAdminSignIn = { rejectedMsg -> viewModel.verifyGoogleAdminSignIn(rejectedMsg) },
                            onGoogleAdminSignOut = { viewModel.signOutGoogleAdmin() },
                            onAddJelajahAdmin = { email, name -> viewModel.addJelajahAdmin(email, name) },
                            onRemoveJelajahAdmin = { docId -> viewModel.removeJelajahAdmin(docId) },
                            blockedJids = blockedJids,
                            rosterContacts = rosterContactsList,
                            onUnblockContact = { jid -> viewModel.unblockContact(jid) },
                            savedAccounts = viewModel.savedAccounts.collectAsStateWithLifecycle().value,
                            onSwitchAccount = { jid -> viewModel.switchToSavedAccount(jid) },
                            onAddAccount = {
                                viewModel.resetRegistrationState()
                                overlayState.showAddAccountDialog = true
                            },
                            onRemoveAccount = { jid -> viewModel.removeSavedAccount(jid) },
                            accountConnectionStatuses = accountConnectionStatuses,
                            accountConnectionErrors = accountConnectionErrors,
                            accountPresences = accountPresences,
                            accountStatusMessages = accountStatusMessages,
                            onSetAccountEnabled = { jid, enabled -> viewModel.setAccountEnabled(jid, enabled) },
                            onReconnectAccount = { jid -> viewModel.reconnectAccount(jid) },
                            onEditAccount = { jid ->
                                overlayState.returnToDrawerFromEditAccount = false
                                viewModel.focusAccount(jid)
                                activeNavIndex = 4
                                showBookmarksScreen = false
                                showCustomThemeScreen = false
                                initialAccountTabSet = 1
                                showAccountSettingsDirectly = true
                            },
                            onCreateStory = { jid ->
                                overlayState.createStoryAccountJid = jid
                            },
                            onSetStatus = { jid ->
                                overlayState.setStatusAccountJid = jid
                            },
                            onEditProfile = { jid ->
                                overlayState.editVCardAccountJid = jid
                            },
                            getAccountAvatar = { jid -> viewModel.getAccountAvatar(jid) },
                            avatarRevision = settingsAvatarRev,
                            blockedJidsByAccount = blockedJidsByAccount,
                            onUnblockContactWithAccount = { blockedJid, acctJid ->
                                viewModel.unblockContact(blockedJid, acctJid)
                            },
                            onUnblockContactWithResult = { blockedJid, acctJid, onResult ->
                                viewModel.unblockContact(blockedJid, acctJid, onResult)
                            }
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth().statusBarsPadding()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (onExitOnboarding != null) {
                                                onExitOnboarding()
                                            } else if (overlayState.returnToDrawerFromEditAccount) {
                                                overlayState.returnToDrawerFromEditAccount = false
                                                showAccountSettingsDirectly = false
                                                activeNavIndex = overlayState.navIndexBeforeDrawerEditAccount
                                                isDrawerAccountSwitcherExpanded = true
                                                coroutineScope.launch { drawerState.open() }
                                            } else {
                                                showAccountSettingsDirectly = false
                                            }
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = strings.back,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.accountAndServerConfigTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            AccountConnectionScreen(
                                currentAccount = currentAccount,
                                connectionStatus = focusedConnectionStatus,
                                registrationState = registrationState,
                                initialTab = initialAccountTabSet,
                                onConnect = { acc, pwd -> viewModel.connectAccount(acc, pwd) },
                                onDisconnect = { viewModel.disconnectAccount(currentAccount.jid) },
                                onRegisterAccount = { user, pass, dom, host, port, nick, email, tls ->
                                    viewModel.registerAccount(
                                        username = user,
                                        password = pass,
                                        domain = dom,
                                        host = host,
                                        port = port,
                                        nickname = nick,
                                        email = email,
                                        useTls = tls,
                                        autoLogin = true
                                    )
                                },
                                onResetRegistrationState = { viewModel.resetRegistrationState() },
                                onSolveCaptcha = { challenge, answer, extraFields ->
                                    viewModel.submitCaptchaAnswer(challenge, answer, extraFields)
                                },
                                backupStatus = backupStatus,
                                isBackupLoading = isBackupLoading,
                                onExportBackup = { uri, pwd -> viewModel.exportBackup(uri, pwd) },
                                onImportBackup = { uri, pwd -> viewModel.importBackup(uri, pwd) },
                                onClearBackupStatus = { viewModel.clearBackupStatus() },
                                onUpdateAvatar = { viewModel.updateAvatar(it) },
                                onSwitchAccount = { viewModel.switchAccount() },
                                savedAccounts = viewModel.savedAccounts.collectAsStateWithLifecycle().value,
                                myAvatar = viewModel.myAvatar.collectAsStateWithLifecycle().value,
                                lastErrorMessage = connectionError,
                                accountConnectionStatuses = accountConnectionStatuses,
                                accountConnectionErrors = accountConnectionErrors
                            )
                        }
                    }
                }

                5 -> {
                    FeedScreen(
                        viewModel = viewModel,
                        themePrefs = themePrefs,
                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                        onOverlayOpenChanged = { isFeedOverlayOpen = it },
                        onStartDirectChat = { jid, name ->
                            viewModel.startDirectChat(jid, name)
                            activeNavIndex = 1
                        }
                    )
                }
            }

            GlobalWhisperFloatingBubblesHost(
                viewModel = viewModel,
                activeRoom = activeRoom,
                activeRoomMessages = messages,
                currentOccupantsList = currentOccupantsList,
                needsTopInset = !(activeNavIndex == 0 || (activeNavIndex == 1 && !isDirectActive)),
                isDarkMode = isDarkMode
            )
        }
    }
    }
}

    // Registered AFTER ModalNavigationDrawer so closing an open drawer takes priority
    // over inner screens, while dialogs/story composer/calls below stay even higher.
    BackHandler(enabled = drawerState.isOpen) {
        if (isDrawerAccountSwitcherExpanded) {
            isDrawerAccountSwitcherExpanded = false
        } else {
            coroutineScope.launch { drawerState.close() }
        }
    }

    PrimaryDialogsHost(
        viewModel = viewModel,
        activeRoom = activeRoom,
        currentAccount = currentAccount,
        savedAccounts = savedAccounts,
        rosterContactsList = rosterContactsList,
        accountConnectionStatuses = accountConnectionStatuses,
        focusedConnectionStatus = focusedConnectionStatus,
        selectedOccupantForMenu = overlayState.selectedOccupantForMenu,
        onClearSelectedOccupantForMenu = { overlayState.selectedOccupantForMenu = null },
        onSaveReturnToOccupantMenu = { overlayState.returnToOccupantMenu = it },
        onRestoreOccupantMenuIfPending = {
            overlayState.returnToOccupantMenu?.let { prev ->
                overlayState.selectedOccupantForMenu = prev
                overlayState.returnToOccupantMenu = null
            }
        },
        onSetCapsOccupant = { overlayState.selectedCapsOccupant = it },
        isLoadingProfile = overlayState.isLoadingProfile,
        onSetLoadingProfile = { overlayState.isLoadingProfile = it },
        isLoadingProfileActive = { overlayState.isLoadingProfile },
        selectedProfileOccupant = overlayState.selectedProfileOccupant,
        onSetSelectedProfileOccupant = { overlayState.selectedProfileOccupant = it },
        drawerViewingStoryTarget = overlayState.drawerViewingStoryTarget,
        onClearDrawerViewingStoryTarget = { overlayState.drawerViewingStoryTarget = null },
        onNavigateToDirectChat = { activeNavIndex = 1 },
        createStoryAccountJid = overlayState.createStoryAccountJid,
        onSetCreateStoryAccountJid = { overlayState.createStoryAccountJid = it },
        onLaunchStoryMediaPicker = { jid, req ->
            pendingStoryMediaAccountJid = jid
            accountStoryMediaPicker.launch(req)
        },
        onRequestStoryCamera = { mode, jid -> requestStoryCamera(mode, jid) },
        setStatusAccountJid = overlayState.setStatusAccountJid,
        onClearSetStatusAccountJid = { overlayState.setStatusAccountJid = null },
        editVCardAccountJid = overlayState.editVCardAccountJid,
        onClearEditVCardAccountJid = { overlayState.editVCardAccountJid = null },
        onClosingForStoryAction = {
            if (drawerState.isOpen) {
                coroutineScope.launch { drawerState.close() }
            }
        }
    )

    RoomManagementDialogsHost(
        viewModel = viewModel,
        activeRoom = activeRoom,
        roomConfigs = roomConfigs,
        isConfigNicknameOnly = overlayState.isConfigNicknameOnly,
        roomConfigInfo = overlayState.roomConfigInfo,
        onClearConfigNicknameOnly = { overlayState.isConfigNicknameOnly = false },
        onClearRoomConfigInfo = { overlayState.roomConfigInfo = null },
        onAdminPanelDismissed = {
            if (overlayState.returnToRosterAfterAdmin) {
                overlayState.returnToRosterAfterAdmin = false
                viewModel.isRosterSheetOpen.value = true
            }
        }
    )

    SecondaryDialogsHost(
        viewModel = viewModel,
        activeRoom = activeRoom,
        allRooms = allRooms,
        currentAccount = currentAccount,
        savedAccounts = savedAccounts,
        accountConnectionStatuses = accountConnectionStatuses,
        registrationState = registrationState,
        activeNavIndex = activeNavIndex,
        discoverAccountJid = discoverAccountJid,
        joinCreatePreferredAccountJid = joinCreatePreferredAccountJid,
        onClearJoinCreatePreferredAccountJid = { joinCreatePreferredAccountJid = "" },
        joinCreatePreferredMucDomain = joinCreatePreferredMucDomain,
        onClearJoinCreatePreferredMucDomain = { joinCreatePreferredMucDomain = "" },
        showAddAccountDialog = overlayState.showAddAccountDialog,
        onDismissAddAccountDialog = { overlayState.showAddAccountDialog = false },
        pendingAttachment = overlayState.pendingAttachment,
        currentInput = currentInput,
        onClearPendingAttachment = { overlayState.pendingAttachment = null },
        selectedCapsOccupant = overlayState.selectedCapsOccupant,
        onClearCapsOccupant = {
            overlayState.selectedCapsOccupant = null
            overlayState.returnToOccupantMenu?.let { prev ->
                overlayState.selectedOccupantForMenu = prev
                overlayState.returnToOccupantMenu = null
            }
        },
        showTopicDetailDialog = overlayState.showTopicDetailDialog,
        onDismissTopicDetailDialog = { overlayState.showTopicDetailDialog = false },
        editTopicText = overlayState.editTopicText,
        onEditTopicTextChange = { overlayState.editTopicText = it },
        pendingConfirmActionType = pendingConfirmActionType,
        pendingConfirmRoomJid = pendingConfirmRoomJid,
        pendingConfirmRoomAccountJid = pendingConfirmRoomAccountJid,
        pendingConfirmRoomName = pendingConfirmRoomName,
        pendingConfirmRoomIsGroup = pendingConfirmRoomIsGroup,
        onClearPendingConfirmAction = {
            pendingConfirmActionType = null
            pendingConfirmRoomJid = null
            pendingConfirmRoomAccountJid = null
            pendingConfirmRoomName = null
            pendingConfirmRoomIsGroup = false
        },
        onCloseDirectConversation = { isDirectConversationOpen = false },
        changeNickTargetRoom = overlayState.changeNickTargetRoom,
        onClearChangeNickTargetRoom = { overlayState.changeNickTargetRoom = null },
        showOmemoSecurityDialog = overlayState.showOmemoSecurityDialog,
        omemoSecurityTargetJid = overlayState.omemoSecurityTargetJid,
        omemoSecurityTargetAccountJid = overlayState.omemoSecurityTargetAccountJid,
        isOmemoActiveFor = isOmemoActiveFor,
        onDismissOmemoSecurityDialog = {
            overlayState.showOmemoSecurityDialog = false
            overlayState.omemoSecurityTargetAccountJid = null
        },
        onViewOccupantProfile = { occ ->
            overlayState.returnToOccupantMenu = null
            val roomSnapshot = activeRoom
            val targets = resolveProfileLookupTargets(
                occupantJid = occ.jid,
                occupantFullJid = occ.fullJid,
                roomJid = roomSnapshot?.takeIf { it.isGroupChat }?.jid ?: "",
                nickname = occ.nickname,
                isMe = occ.isMe,
                ownAccountJid = roomSnapshot?.accountJid?.ifBlank { currentAccount.jid } ?: currentAccount.jid
            )
            if (targets.isNotEmpty()) {
                overlayState.isLoadingProfile = true
                coroutineScope.launch {
                    val profile = loadOccupantProfileForDialog(
                        viewModel = viewModel,
                        occupant = occ,
                        room = roomSnapshot,
                        ownAccountJid = currentAccount.jid
                    )
                    if (overlayState.isLoadingProfile) {
                        overlayState.isLoadingProfile = false
                        overlayState.selectedProfileOccupant = Pair(occ, profile)
                    }
                }
            } else {
                overlayState.selectedProfileOccupant = Pair(occ, null)
            }
        },
        onMarkReturnToRosterAfterAdmin = {
            overlayState.returnToRosterAfterAdmin = true
        }
    )

    StoryComposerOverlay(viewModel = viewModel)
    PanggilanOverlay(viewModel = viewModel)

    // XEP-0045 / XEP-0249 Invite to MUC Room Dialog
    if (showInviteToRoomDialog && inviteTargetRoomJid.isNotBlank()) {
        val targetAcctNorm = inviteTargetAccountJid.trim().substringBefore("/").lowercase()
            .ifBlank { currentAccount.jid.trim().substringBefore("/").lowercase() }
        val filteredInviteContacts = remember(rosterContactsList, targetAcctNorm, inviteRecipientJid) {
            val query = inviteRecipientJid.trim().lowercase()
            val seenBare = HashSet<String>()
            rosterContactsList.filter { contact ->
                val contactAcct = contact.accountJid.trim().substringBefore("/").lowercase()
                val matchesAccount = targetAcctNorm.isBlank() || contactAcct.isBlank() || contactAcct == targetAcctNorm
                val bare = contact.jid.trim().substringBefore("/").lowercase()
                val matchesSelf = targetAcctNorm.isNotBlank() && bare == targetAcctNorm
                val matchesQuery = query.isEmpty() ||
                    bare.contains(query) ||
                    contact.displayName.lowercase().contains(query)
                matchesAccount && !matchesSelf && matchesQuery && seenBare.add(bare)
            }.take(20)
        }
        val isRecipientValid = remember(inviteRecipientJid) {
            com.ndregil.inchat.data.network.Xep0249DirectInviteManager.isValidBareJid(inviteRecipientJid)
        }
        ClayAlertDialog(
            onDismissRequest = {
                if (!isSendingInvite) {
                    showInviteToRoomDialog = false
                    inviteErrorText = null
                }
            },
            title = { Text(strings.inviteToRoomDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = inviteTargetRoomJid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = inviteRecipientJid,
                        onValueChange = {
                            inviteRecipientJid = it
                            inviteErrorText = null
                        },
                        enabled = !isSendingInvite,
                        isError = inviteErrorText != null,
                        label = { Text(strings.inviteJidOrContactLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_recipient_jid_input")
                    )
                    if (filteredInviteContacts.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                items = filteredInviteContacts,
                                key = { "${it.accountJid.lowercase()}|${it.jid.trim().substringBefore("/").lowercase()}" }
                            ) { contact ->
                                AssistChip(
                                    enabled = !isSendingInvite,
                                    onClick = {
                                        inviteRecipientJid = contact.jid.trim().substringBefore("/")
                                        inviteErrorText = null
                                    },
                                    label = {
                                        Text(
                                            text = contact.displayName.ifBlank { contact.jid },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = inviteReasonText,
                        onValueChange = { inviteReasonText = it },
                        enabled = !isSendingInvite,
                        label = { Text(strings.inviteReasonOptionalLabel) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("invite_reason_input")
                    )
                    inviteErrorText?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = isRecipientValid && !isSendingInvite,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("btn_send_muc_invite"),
                    onClick = {
                        val target = inviteRecipientJid.trim().substringBefore("/")
                        val room = inviteTargetRoomJid
                        val acct = inviteTargetAccountJid.ifBlank { null }
                        val reason = inviteReasonText.trim().ifBlank { null }
                        isSendingInvite = true
                        inviteErrorText = null
                        viewModel.sendDirectMucInvite(
                            targetJid = target,
                            roomJid = room,
                            reason = reason,
                            accountJid = acct
                        ) { success, errMsg ->
                            isSendingInvite = false
                            if (success) {
                                showInviteToRoomDialog = false
                                inviteErrorText = null
                                Toast.makeText(context, strings.inviteSentToast, Toast.LENGTH_SHORT).show()
                            } else {
                                val message = errMsg ?: strings.unknownErrorDefault
                                inviteErrorText = message
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    if (isSendingInvite) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(strings.sendInviteBtn)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSendingInvite,
                    onClick = {
                        showInviteToRoomDialog = false
                        inviteErrorText = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // XEP-0249 / XEP-0045 Incoming MUC Invitation Dialog
    pendingDirectMucInvites.firstOrNull()?.let { invite ->
        var isAcceptingInvite by remember(invite.id) { mutableStateOf(false) }
        ClayAlertDialog(
            onDismissRequest = {
                if (!isAcceptingInvite) {
                    viewModel.declineDirectMucInvite(invite)
                }
            },
            title = { Text(strings.incomingMucInviteTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = String.format(strings.incomingMucInviteBodyFormat, invite.fromJid, invite.roomJid),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (invite.accountJid.isNotBlank()) {
                        Text(
                            text = invite.accountJid,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!invite.reason.isNullOrBlank()) {
                        Text(
                            text = "${strings.reasonPrefix} ${invite.reason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isAcceptingInvite,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("btn_accept_muc_invite"),
                    onClick = {
                        isAcceptingInvite = true
                        viewModel.acceptDirectMucInvite(invite) { success, errMsg ->
                            isAcceptingInvite = false
                            if (success) {
                                isDirectConversationOpen = false
                                activeNavIndex = 0
                            } else if (!errMsg.isNullOrBlank()) {
                                Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    if (isAcceptingInvite) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(strings.acceptInviteBtn)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isAcceptingInvite,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("btn_decline_muc_invite"),
                    onClick = { viewModel.declineDirectMucInvite(invite) }
                ) {
                    Text(strings.declineInviteBtn)
                }
            }
        )
    }

    // XEP-0234 / XEP-0261 Incoming Jingle File Transfer Acceptance Dialog
    jingleFileTransfers.firstOrNull {
        it.direction == com.ndregil.inchat.data.model.JingleTransferDirection.INCOMING &&
            it.state == com.ndregil.inchat.data.model.JingleTransferState.PENDING_APPROVAL
    }?.let { transfer ->
        val sizeKb = ((transfer.fileSize + 1023L) / 1024L).coerceAtLeast(1L)
        ClayAlertDialog(
            onDismissRequest = { viewModel.declineJingleFileTransfer(transfer.sid, transfer.accountJid.ifBlank { null }) },
            title = { Text(strings.incomingFileTransferTitle, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = String.format(
                        strings.incomingFileTransferBodyFormat,
                        transfer.peerJid,
                        transfer.fileName,
                        "$sizeKb KB"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("btn_accept_jingle_file"),
                    onClick = {
                        viewModel.acceptJingleFileTransfer(transfer.sid, transfer.accountJid.ifBlank { null })
                    }
                ) {
                    Text(strings.fileTransferAcceptBtn)
                }
            },
            dismissButton = {
                TextButton(
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("btn_decline_jingle_file"),
                    onClick = {
                        viewModel.declineJingleFileTransfer(transfer.sid, transfer.accountJid.ifBlank { null })
                    }
                ) {
                    Text(strings.fileTransferDeclineBtn)
                }
            }
        )
    }
    }
}

private fun isMucJid(jid: String): Boolean {
    val domain = jid.substringAfter("@", "")
    return domain.contains("conference", true) || 
           domain.contains("muc.", true) || 
           domain.contains("chat.", true) ||
           domain.contains("rooms.", true)
}

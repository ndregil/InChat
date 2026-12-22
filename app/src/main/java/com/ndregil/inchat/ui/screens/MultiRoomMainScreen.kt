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
import com.ndregil.inchat.ui.components.groupItemsByAccountJid
import com.ndregil.inchat.ui.components.jidAccordionSections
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

private enum class RoomActionConfirmationType {
    DELETE_ROOM_OR_BOOKMARK,
    CLEAR_CHAT_HISTORY,
    LEAVE_ROOM,
    CLOSE_CONVERSATION,
    BLOCK_CONTACT
}

private data class RoomActionDialogUiData(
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
    modifier: Modifier = Modifier
) {
    var activeNavIndex by rememberSaveable { mutableIntStateOf(initialNavIndex) } // 0 = Rooms Chat, 1 = Direct Chat, 2 = Contacts, 3 = Directory, 4 = Settings
    var isDirectConversationOpen by rememberSaveable { mutableStateOf(false) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var showRoomMenu by remember { mutableStateOf(false) }
    var selectedCapsOccupant by remember { mutableStateOf<RoomOccupant?>(null) }
    var showAccountSettingsDirectly by rememberSaveable { mutableStateOf(initialNavIndex == 4) }
    var initialAccountTabSet by rememberSaveable { mutableIntStateOf(initialAccountTab) }
    var showBookmarksScreen by rememberSaveable { mutableStateOf(false) }
    var bookmarksOpenedFromSettings by rememberSaveable { mutableStateOf(false) }
    var showCustomThemeScreen by rememberSaveable { mutableStateOf(false) }
    var rosterSubTabRequest by rememberSaveable { mutableIntStateOf(1) }
    var rosterSubTabToken by rememberSaveable { mutableIntStateOf(0) }
    var isConfigNicknameOnly by remember { mutableStateOf(false) }
    var roomConfigInfo by remember { mutableStateOf<org.jivesoftware.smackx.muc.RoomInfo?>(null) }
    var pendingConfirmActionType by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomAccountJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingConfirmRoomIsGroup by rememberSaveable { mutableStateOf(false) }
    var roomLongPressMenuKey by remember { mutableStateOf<String?>(null) }
    var changeNickTargetRoom by remember { mutableStateOf<XmppRoom?>(null) }

    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val connectionError by viewModel.connectionError.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val savedAccounts by viewModel.savedAccounts.collectAsStateWithLifecycle()
    val accountConnectionStatuses by viewModel.accountConnectionStatuses.collectAsStateWithLifecycle()
    val accountConnectionErrors by viewModel.accountConnectionErrors.collectAsStateWithLifecycle()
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
    var expandedRoomAccounts by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var expandedDirectAccounts by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val messages by viewModel.activeRoomMessages.collectAsStateWithLifecycle()
    val stanzaLogs by viewModel.stanzaLogs.collectAsStateWithLifecycle()
    val directoryRooms by viewModel.directoryRooms.collectAsStateWithLifecycle()
    val directoryCurrentPage by viewModel.directoryCurrentPage.collectAsStateWithLifecycle()
    val directoryHasNextPage by viewModel.directoryHasNextPage.collectAsStateWithLifecycle()
    val directoryQuery by viewModel.directoryQuery.collectAsStateWithLifecycle()
    val hasLoadedDirectoryOnce by viewModel.hasLoadedDirectoryOnce.collectAsStateWithLifecycle()
    val isDirectoryLoading by viewModel.isDirectoryLoading.collectAsStateWithLifecycle()
    val whisperTarget by viewModel.whisperTargetOccupant.collectAsStateWithLifecycle()
    val replyingToMessage by viewModel.replyingToMessage.collectAsStateWithLifecycle()
    val inputFocusTrigger by viewModel.inputFocusTrigger.collectAsStateWithLifecycle()
    val moderationHistory by viewModel.managementRoomModerationHistory.collectAsStateWithLifecycle()
    val backupStatus by viewModel.backupStatus.collectAsStateWithLifecycle()
    val isBackupLoading by viewModel.isBackupLoading.collectAsStateWithLifecycle()
    val currentInput by viewModel.currentInputText.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val isRosterOpen by viewModel.isRosterSheetOpen.collectAsStateWithLifecycle()
    val isStanzaConsoleOpen by viewModel.isStanzaConsoleOpen.collectAsStateWithLifecycle()
    val isJoinCreateOpen by viewModel.isJoinCreateDialogOpen.collectAsStateWithLifecycle()
    val discoverAccountJid by viewModel.discoverAccountJid.collectAsStateWithLifecycle()
    var joinCreatePreferredAccountJid by rememberSaveable { mutableStateOf("") }
    val isThemeWallpaperOpen by viewModel.isThemeWallpaperDialogOpen.collectAsStateWithLifecycle()
    val isRoomConfigOpen by viewModel.isRoomConfigOpen.collectAsStateWithLifecycle()
    val isAdminPanelOpen by viewModel.isAdminPanelOpen.collectAsStateWithLifecycle()
    val roomAdminInfo by viewModel.roomAdminInfo.collectAsStateWithLifecycle()
    val roomServerConfig by viewModel.roomServerConfig.collectAsStateWithLifecycle()
    val targetManagementRoom by viewModel.targetManagementRoom.collectAsStateWithLifecycle()
    val isTopicModalOpen by viewModel.isTopicModalOpen.collectAsStateWithLifecycle()
    val isLoadingOlder by viewModel.isLoadingOlderMessages.collectAsStateWithLifecycle()
    val translationPrefs by viewModel.translationPreferences.collectAsStateWithLifecycle()
    var showTopicDetailDialog by remember { mutableStateOf(false) }
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var editTopicText by remember(isTopicModalOpen) { mutableStateOf(activeRoom?.topic ?: "") }
    var isWhisperBubbleExpanded by rememberSaveable { mutableStateOf(false) }
    var showOmemoSecurityDialog by remember { mutableStateOf(false) }
    var omemoSecurityTargetJid by remember { mutableStateOf<String?>(null) }
    var omemoSecurityTargetAccountJid by remember { mutableStateOf<String?>(null) }
    val omemoEnabledJids by viewModel.omemoEnabledJids.collectAsStateWithLifecycle()
    val omemoEnabledCompositeKeys by viewModel.omemoEnabledCompositeKeys.collectAsStateWithLifecycle()
    val contactOmemoSupport by viewModel.contactOmemoSupport.collectAsStateWithLifecycle()
    val contactOmemoSupportComposite by viewModel.contactOmemoSupportComposite.collectAsStateWithLifecycle()
    val pendingOmemoBypass by viewModel.pendingOmemoBypass.collectAsStateWithLifecycle()
    val pendingOmemoTrust by viewModel.pendingOmemoTrust.collectAsStateWithLifecycle()
    val blockedJids by viewModel.blockedJids.collectAsStateWithLifecycle()
    val rosterContactsList by viewModel.rosterContacts.collectAsStateWithLifecycle()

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
    var selectedOccupantForMenu by remember { mutableStateOf<RoomOccupant?>(null) }
    var selectedProfileOccupant by remember { mutableStateOf<Pair<RoomOccupant, org.jivesoftware.smackx.vcardtemp.packet.VCard?>?>(null) }
    var isLoadingProfile by remember { mutableStateOf(false) }
    val roomPagerState = rememberPagerState(initialPage = 0) { activeWindows.size + 1 }
    val isDirectActive = isDirectConversationOpen && activeRoom?.let { !it.isGroupChat } == true
    val isInsideRoomConversation = activeNavIndex == 0 && (activeRoom?.isGroupChat == true && roomPagerState.currentPage > 0)
    val isChatMode = activeNavIndex == 0 || activeNavIndex == 1
    val showMainChatTabs = isChatMode && !isDirectActive && !isInsideRoomConversation


    val rosterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stanzaSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    val isUploadingFile by viewModel.isUploadingFile.collectAsStateWithLifecycle()
    var pendingAttachment by remember { mutableStateOf<com.ndregil.inchat.ui.components.PendingAttachment?>(null) }

    val filePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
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

    var editVCardAccountJid by remember { mutableStateOf<String?>(null) }
    var setStatusAccountJid by remember { mutableStateOf<String?>(null) }
    var createStoryAccountJid by remember { mutableStateOf<String?>(null) }
    var drawerViewingStoryTarget by remember { mutableStateOf<Triple<String, Boolean, String>?>(null) }
    var pendingDrawerStoryActionJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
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

    val whisperRoomKey = remember(activeRoom?.accountJid, activeRoom?.jid) {
        val acct = activeRoom?.accountJid?.trim()?.lowercase().orEmpty()
        val jid = activeRoom?.jid?.trim()?.lowercase().orEmpty()
        if (acct.isNotBlank()) "$acct|$jid" else jid
    }
    var lastReadWhisperIdByPartner by remember(whisperRoomKey) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(isWhisperBubbleExpanded, whisperTarget?.nickname, messages.size, messages.lastOrNull()?.id) {
        val partnerNick = whisperTarget?.nickname?.trim()?.lowercase().orEmpty()
        if (isWhisperBubbleExpanded && partnerNick.isNotBlank()) {
            val latestIncomingId = messages.lastOrNull {
                it.messageType == com.ndregil.inchat.data.model.MessageType.WHISPER &&
                    !it.isMine &&
                    it.senderNickname.equals(partnerNick, ignoreCase = true)
            }?.id
            if (latestIncomingId != null && lastReadWhisperIdByPartner[partnerNick] != latestIncomingId) {
                lastReadWhisperIdByPartner = lastReadWhisperIdByPartner + (partnerNick to latestIncomingId)
            }
        }
    }
    val whisperUnreadCount = remember(messages, isWhisperBubbleExpanded, whisperTarget?.nickname, lastReadWhisperIdByPartner) {
        if (isWhisperBubbleExpanded || whisperTarget == null) 0
        else {
            val partnerNick = whisperTarget?.nickname?.trim()?.lowercase().orEmpty()
            val partnerIncoming = messages.filter {
                it.messageType == com.ndregil.inchat.data.model.MessageType.WHISPER &&
                    !it.isMine &&
                    it.senderNickname.equals(partnerNick, ignoreCase = true)
            }
            val lastReadId = lastReadWhisperIdByPartner[partnerNick]
            if (lastReadId == null) partnerIncoming.size
            else {
                val idx = partnerIncoming.indexOfLast { it.id == lastReadId }
                if (idx == -1) partnerIncoming.size else (partnerIncoming.size - 1 - idx).coerceAtLeast(0)
            }
        }
    }

    var lastWhisperCheckRoomJid by remember { mutableStateOf<String?>(null) }
    var roomChangedAtMs by remember { mutableStateOf(0L) }
    var previousActiveRoomJid by remember { mutableStateOf<String?>(null) }

    // Reset whisper target only when actively switching between different rooms
    LaunchedEffect(activeRoom?.jid) {
        val currentJid = activeRoom?.jid
        roomChangedAtMs = System.currentTimeMillis()
        lastWhisperCheckRoomJid = currentJid

        val isDifferentRoom = previousActiveRoomJid != null &&
            !previousActiveRoomJid.equals(currentJid, ignoreCase = true)
        previousActiveRoomJid = currentJid

        val pendingToken = viewModel.whisperNotificationToken.value
        val isPendingForCurrentRoom = pendingToken != null &&
            currentJid != null &&
            pendingToken.roomJid.equals(currentJid, ignoreCase = true)

        if (isDifferentRoom && !isPendingForCurrentRoom) {
            viewModel.setWhisperTarget(null)
            isWhisperBubbleExpanded = false
        }
    }

    // Automatically expand whisper bubble when whisper target is set
    LaunchedEffect(whisperTarget) {
        if (whisperTarget != null) {
            isWhisperBubbleExpanded = true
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
        viewModel.setWhisperTarget(found)
        isWhisperBubbleExpanded = true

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

    // Update whisperTarget with real occupant once activeRoomOccupants finishes loading
    val currentOccupantsList by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
    LaunchedEffect(currentOccupantsList, whisperTarget?.nickname) {
        val target = whisperTarget ?: return@LaunchedEffect
        if (target.jid.isBlank() || target.jid.endsWith("/${target.nickname}")) {
            val matched = currentOccupantsList.find { it.nickname.equals(target.nickname, ignoreCase = true) }
            if (matched != null && matched.jid.isNotBlank()) {
                viewModel.setWhisperTarget(matched)
            }
        }
    }

    // Automatically open whisper session when incoming whisper arrives and no other partner is active
    val lastIncomingMsg = messages.lastOrNull()
    LaunchedEffect(lastIncomingMsg?.id, activeRoom?.jid, activeRoom?.accountJid) {
        val currentRoomJid = activeRoom?.jid
        val currentRoomAcct = activeRoom?.accountJid.orEmpty()
        if (lastIncomingMsg == null || currentRoomJid.isNullOrBlank()) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val sameAccount = currentRoomAcct.isBlank() || lastIncomingMsg.accountJid.isBlank() ||
            lastIncomingMsg.accountJid.equals(currentRoomAcct, ignoreCase = true)
        val justSwitchedRoom = !lastIncomingMsg.roomJid.equals(currentRoomJid, ignoreCase = true) ||
            !sameAccount ||
            (now - roomChangedAtMs) < 1_500L ||
            lastWhisperCheckRoomJid != currentRoomJid
        if (justSwitchedRoom) return@LaunchedEffect

        val isRecent = (now - lastIncomingMsg.timestamp) <= 30_000L
        if (lastIncomingMsg.messageType == com.ndregil.inchat.data.model.MessageType.WHISPER &&
            !lastIncomingMsg.isMine &&
            !lastIncomingMsg.isHistory &&
            isRecent
        ) {
            val senderNick = lastIncomingMsg.senderNickname
            val activeNick = whisperTarget?.nickname
            // Do not hijack an active whisper session with a different partner
            if (senderNick.isNotBlank() && (activeNick.isNullOrBlank() || activeNick.equals(senderNick, ignoreCase = true))) {
                val found = currentOccupantsList.find { it.nickname.equals(senderNick, ignoreCase = true) }
                    ?: com.ndregil.inchat.data.model.RoomOccupant(
                        nickname = senderNick,
                        jid = lastIncomingMsg.senderJid,
                        avatarKey = lastIncomingMsg.avatarKey
                    )
                if (activeNick.isNullOrBlank()) {
                    viewModel.setWhisperTarget(found)
                }
            }
        }
    }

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

    // Redirect user to Contacts menu after successful login or registration
    val navigateToContactsToken by viewModel.navigateToContactsToken.collectAsStateWithLifecycle()
    LaunchedEffect(navigateToContactsToken) {
        if (navigateToContactsToken > 0L) {
            activeNavIndex = 2
            showAddAccountDialog = false
            showAccountSettingsDirectly = false
            showBookmarksScreen = false
            showCustomThemeScreen = false
            isDirectConversationOpen = false
            viewModel.resetRegistrationState()
            viewModel.refreshRoster()
            viewModel.consumeNavigateToContactsToken()
        }
    }

    // Show Toast for room config status
    val roomConfigStatus by viewModel.roomConfigStatus.collectAsStateWithLifecycle()
    val isRoomConfigLoading by viewModel.isRoomConfigLoading.collectAsStateWithLifecycle()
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

    val ownersList by viewModel.ownersList.collectAsStateWithLifecycle()
    val adminsList by viewModel.adminsList.collectAsStateWithLifecycle()
    val membersList by viewModel.membersList.collectAsStateWithLifecycle()
    val outcastsList by viewModel.outcastsList.collectAsStateWithLifecycle()
    val isLoadingAffiliations by viewModel.isLoadingAffiliations.collectAsStateWithLifecycle()
    val roomConfigs by viewModel.roomConfigs.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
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
            showTopicDetailDialog = false
            selectedOccupantForMenu = null
            selectedProfileOccupant = null
            selectedCapsOccupant = null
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
                            pendingDrawerStoryActionJob?.cancel()
                            pendingDrawerStoryActionJob = coroutineScope.launch {
                                drawerState.close()
                                createStoryAccountJid = targetJid
                            }
                        },
                        onOpenStoryGroup = { group ->
                            pendingDrawerStoryActionJob?.cancel()
                            pendingDrawerStoryActionJob = coroutineScope.launch {
                                drawerState.close()
                                drawerViewingStoryTarget = Triple(group.jid, false, group.stories.lastOrNull()?.accountJid.orEmpty())
                            }
                        },
                        onOpenStoryTarget = { jid, isMine, accountJid ->
                            pendingDrawerStoryActionJob?.cancel()
                            pendingDrawerStoryActionJob = coroutineScope.launch {
                                drawerState.close()
                                drawerViewingStoryTarget = Triple(jid, isMine, accountJid)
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
                            if (directoryRooms.isEmpty() && !isDirectoryLoading && directoryQuery.isBlank() && !hasLoadedDirectoryOnce) {
                                viewModel.loadDirectory()
                            }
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
                            showAddAccountDialog = true
                            coroutineScope.launch { drawerState.close() }
                        },
                        onRemoveAccount = { jid ->
                            coroutineScope.launch { drawerState.close() }
                            viewModel.removeSavedAccount(jid)
                        },
                        accountConnectionStatuses = accountConnectionStatuses,
                        accountConnectionErrors = accountConnectionErrors,
                        onSetAccountEnabled = { jid, enabled ->
                            viewModel.setAccountEnabled(jid, enabled)
                        },
                        onReconnectAccount = { jid ->
                            viewModel.reconnectAccount(jid)
                        },
                        onCreateStory = { jid ->
                            createStoryAccountJid = jid
                            coroutineScope.launch { drawerState.close() }
                        },
                        onSetStatus = { jid ->
                            setStatusAccountJid = jid
                            coroutineScope.launch { drawerState.close() }
                        },
                        onEditProfile = { jid ->
                            editVCardAccountJid = jid
                            coroutineScope.launch { drawerState.close() }
                        },
                        onEditAccount = { jid ->
                            viewModel.focusAccount(jid) {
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
                        showLogo = false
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
                            if (isSearchExpanded && activeNavIndex == 0) {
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
                                                    text = strings.searchHint,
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
                                                showTopicDetailDialog = true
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

                                    if (activeNavIndex == 0 && !isSearchExpanded) {
                                        IconButton(
                                            onClick = { isSearchExpanded = true },
                                            modifier = Modifier.size(width = 30.dp, height = 44.dp)
                                        ) {
                                            Icon(Icons.Default.Search, contentDescription = strings.searchRoomDesc, modifier = Modifier.size(19.dp))
                                        }

                                        val pageRoom = if (roomPagerState.currentPage > 0) {
                                            activeWindows.getOrNull(roomPagerState.currentPage - 1)
                                        } else {
                                            null
                                        }
                                        val menuRoom = activeRoom?.takeIf { it.isGroupChat } ?: pageRoom
                                        val isInsideGroupRoomPage = menuRoom?.isGroupChat == true && roomPagerState.currentPage > 0
                                        if (isInsideGroupRoomPage) {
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
                                                    showTopicDetailDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.createOrJoinNewRoomMenu) },
                                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                                onClick = {
                                                    showRoomMenu = false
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
                                                        roomConfigInfo = null
                                                        isConfigNicknameOnly = true
                                                        viewModel.isRoomConfigOpen.value = true
                                                        val requestedJid = room.jid
                                                        coroutineScope.launch {
                                                            val info = viewModel.repository.getRoomInfo(requestedJid, room.accountJid.ifBlank { null })
                                                            if (viewModel.isRoomConfigOpen.value && isConfigNicknameOnly &&
                                                                (activeRoom?.jid?.equals(requestedJid, ignoreCase = true) == true)
                                                            ) {
                                                                roomConfigInfo = info.getOrNull()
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
                                                        editTopicText = menuRoom?.topic.orEmpty()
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
                            } else if (activeNavIndex == 1) {
                                IconButton(
                                    onClick = {
                                        activeNavIndex = 2
                                        viewModel.refreshRoster()
                                    },
                                    modifier = Modifier
                                        .size(width = 32.dp, height = 44.dp)
                                        .testTag("btn_new_direct_chat_top")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = strings.newChat,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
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
                                Column(modifier = Modifier.fillMaxSize()) {
                                if (displayedRooms.isEmpty()) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Default.Forum, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(strings.noRoomsYetTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(strings.noRoomsYetDesc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                        Spacer(modifier = Modifier.height(24.dp))
                                        Button(onClick = { viewModel.isJoinCreateDialogOpen.value = true }) {
                                            Icon(Icons.Default.Add, null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(strings.joinOrCreateRoom)
                                        }
                                    }
                                } else {
                                    val roomListAvatarRevision by viewModel.avatarRevision.collectAsStateWithLifecycle()
                                    val uniqueDisplayedRooms = remember(displayedRooms) {
                                        displayedRooms.distinctBy {
                                            "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.lowercase()}"
                                        }
                                    }
                                    val groupedRooms = remember(uniqueDisplayedRooms, savedAccounts, currentAccount.jid, searchQuery) {
                                        groupItemsByAccountJid(
                                            items = uniqueDisplayedRooms,
                                            accountJidSelector = { it.accountJid },
                                            savedAccounts = savedAccounts,
                                            fallbackAccountJid = currentAccount.jid,
                                            includeEmptySavedAccounts = searchQuery.isBlank() && savedAccounts.size > 1,
                                            defaultGroupLabel = strings.activeAccountBadge
                                        )
                                    }
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        jidAccordionSections(
                                            groups = groupedRooms,
                                            expandedKeys = expandedRoomAccounts,
                                            onToggleGroup = { key, expanded ->
                                                expandedRoomAccounts = expandedRoomAccounts + (key to expanded)
                                            },
                                            sectionTagPrefix = "rooms",
                                            accountConnectionStatuses = accountConnectionStatuses,
                                            getAccountAvatar = { jid -> viewModel.getAccountAvatar(jid) },
                                            avatarRevision = roomListAvatarRevision,
                                            unreadCountForGroup = { g -> g.items.sumOf { it.unreadCount } },
                                            forceExpandMatching = searchQuery.isNotBlank(),
                                            emptySectionText = strings.emptyAccountSectionLabel,
                                            itemKey = { _, room -> "${room.accountJid.lowercase()}|${room.jid.lowercase()}" }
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
                                                        roomLongPressMenuKey = roomLongPressKey
                                                    },
                                                    roomAvatar = roomAvatar,
                                                    themePrefs = themePrefs,
                                                    showAccountBadge = false
                                                )
                                                DropdownMenu(
                                                    expanded = roomLongPressMenuKey == roomLongPressKey,
                                                    onDismissRequest = { roomLongPressMenuKey = null },
                                                    modifier = Modifier.testTag("room_long_press_menu_${room.jid}")
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.room_action_clear_history)) },
                                                        leadingIcon = { Icon(Icons.Default.Clear, contentDescription = null) },
                                                        onClick = {
                                                            roomLongPressMenuKey = null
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
                                                            roomLongPressMenuKey = null
                                                            changeNickTargetRoom = room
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
                                                            roomLongPressMenuKey = null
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
                                            selectedOccupantForMenu = occ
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
                                                                viewModel.setWhisperTarget(found)
                                                            }
                                                        },
                                                        onReplyClick = { replyMsg -> viewModel.setReplyMessage(replyMsg) },
                                                        onQuoteClick = { quoteMsg -> viewModel.quoteMessage(quoteMsg) },
                                                        onWhisperClick = { whisperMsg ->
                                                            val targetNick = whisperMsg.senderNickname
                                                            val found = currentOccupantsList.find { it.nickname.equals(targetNick, ignoreCase = true) }
                                                                ?: com.ndregil.inchat.data.model.RoomOccupant(nickname = targetNick, jid = whisperMsg.senderJid, avatarKey = whisperMsg.avatarKey)
                                                            viewModel.setWhisperTarget(found)
                                                            isWhisperBubbleExpanded = true
                                                        },
                                                        onMentionClick = { nick -> viewModel.insertMention(nick) },
                                                         onTranslateClick = { translateMsg -> viewModel.translateMessage(translateMsg.id) },
                                                        onViewProfile = { profileMsg ->
                                                            val targetNick = profileMsg.senderNickname
                                                            val occ = viewModel.activeRoomOccupants.value.find { it.nickname == targetNick }
                                                                ?: com.ndregil.inchat.data.model.RoomOccupant(nickname = targetNick, jid = profileMsg.senderJid, isMe = profileMsg.isMine, avatarKey = profileMsg.avatarKey.ifBlank { profileMsg.senderJid })
                                                            val targets = resolveProfileLookupTargets(
                                                                occupantJid = occ.jid.ifBlank { profileMsg.senderJid },
                                                                occupantFullJid = occ.fullJid,
                                                                roomJid = room.jid,
                                                                nickname = targetNick,
                                                                isMe = occ.isMe || profileMsg.isMine,
                                                                ownAccountJid = currentAccount.jid
                                                            )
                                                            if (targets.isNotEmpty()) {
                                                                isLoadingProfile = true
                                                                coroutineScope.launch {
                                                                    var profile: org.jivesoftware.smackx.vcardtemp.packet.VCard? = null
                                                                    var fetchedAvatar: ByteArray? = null
                                                                    for (t in targets) {
                                                                        if (profile == null) profile = viewModel.repository.loadVCard(t)
                                                                        if (fetchedAvatar == null) fetchedAvatar = viewModel.repository.smackAvatarManager.getAvatar(t)
                                                                        if (profile != null && (profile.avatar != null || fetchedAvatar != null)) break
                                                                    }
                                                                    if (profile != null && fetchedAvatar != null && profile.avatar == null) {
                                                                        profile.avatar = fetchedAvatar
                                                                    }
                                                                    isLoadingProfile = false
                                                                    selectedProfileOccupant = Pair(occ, profile)
                                                                }
                                                            } else {
                                                                selectedProfileOccupant = Pair(occ, null)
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
                                        ChatInputBar(
                                            inputText = currentInput,
                                            onInputChange = { viewModel.currentInputText.value = it },
                                            onSendMessage = { viewModel.sendMessage(it) },
                                            onShareLocation = { lat, lng, label, desc -> viewModel.shareLocation(lat, lng, label, desc) },
                                            onAttachPhoto = { uri, name, size ->
                                                pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                                                    context = context,
                                                    uri = uri,
                                                    fallbackName = name,
                                                    fallbackSize = size,
                                                    fallbackMime = "image/jpeg"
                                                )
                                            },
                                            onAttachMedia = { uri, name, size, mime ->
                                                pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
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
                                                    omemoSecurityTargetJid = room.jid
                                                    omemoSecurityTargetAccountJid = room.accountJid
                                                    showOmemoSecurityDialog = true
                                                }
                                            } else null
                                        )
                                    }
                                }
                                }
                            }
                        }
                    }

                    // Floating Air Bubble ("Gelembung Udara") for room whispers (full-area when expanded)
                    val activeWhisperTarget = whisperTarget
                    if (activeWhisperTarget != null) {
                        val whisperPartnerNick = activeWhisperTarget.nickname
                        com.ndregil.inchat.ui.components.WhisperFloatingBubbleOverlay(
                            targetOccupant = activeWhisperTarget,
                            allWhisperMessages = messages,
                            availableOccupants = currentOccupantsList,
                            unreadCount = whisperUnreadCount,
                            isExpanded = isWhisperBubbleExpanded,
                            onExpand = { isWhisperBubbleExpanded = true },
                            onMinimize = { isWhisperBubbleExpanded = false },
                            onClose = {
                                isWhisperBubbleExpanded = false
                                viewModel.setWhisperTarget(null)
                            },
                            onSelectPartner = { occ -> viewModel.setWhisperTarget(occ) },
                            onSendWhisper = { targetNick, text ->
                                viewModel.sendWhisper(targetNick, text)
                            },
                            onTranslateClick = { translateMsg ->
                                viewModel.translateMessage(translateMsg.id)
                            },
                            onAttachFile = { uri, fileName, fileSize, mimeType, desc ->
                                viewModel.sendWhisperFile(
                                    targetNickname = whisperPartnerNick,
                                    uri = uri,
                                    fileName = fileName,
                                    fileSize = fileSize,
                                    mimeType = mimeType,
                                    description = desc
                                )
                            },
                            onAttachPhoto = { uri, fileName, fileSize ->
                                viewModel.sendWhisperFile(
                                    targetNickname = whisperPartnerNick,
                                    uri = uri,
                                    fileName = fileName,
                                    fileSize = fileSize,
                                    mimeType = "image/jpeg"
                                )
                            },
                            onShareLocation = { lat, lng, label, desc ->
                                val cleanLabel = label.trim().ifBlank { strings.currentLocationTitle }
                                val cleanDesc = desc.trim()
                                val header = if (cleanDesc.isNotBlank()) "📍 $cleanLabel\n$cleanDesc" else "📍 $cleanLabel"
                                val coordsFormatted = String.format(java.util.Locale.US, "%.6f,%.6f", lat, lng)
                                val locationText = "$header\nhttps://maps.google.com/?q=$coordsFormatted\ngeo:$coordsFormatted?z=16"
                                viewModel.sendWhisper(whisperPartnerNick, locationText)
                            },
                            onSendVoice = { audioFile, durationSeconds ->
                                viewModel.sendWhisperVoice(
                                    targetNickname = whisperPartnerNick,
                                    audioFile = audioFile,
                                    durationSeconds = durationSeconds
                                )
                            },
                            isDark = isDarkMode
                        )
                    }
                }
            }

                1 -> {
                    // Direct Chats (1-on-1) View - Swipeable Dual Mode (List View / Active Conversation Screen)
                    val directChats by viewModel.filteredDirectChats.collectAsStateWithLifecycle()
                    val savedDirects by viewModel.savedDirectChats.collectAsStateWithLifecycle()
                    var showOnlySavedDirects by rememberSaveable { mutableStateOf(false) }
                    var searchDirectQuery by rememberSaveable { mutableStateOf("") }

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
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                // Header for Direct Chats List
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 1.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = strings.directChatTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = strings.directChatSubtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            // Button to Start New Chat from Roster
                                            Button(
                                                onClick = {
                                                    activeNavIndex = 2
                                                    viewModel.refreshRoster()
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp).testTag("btn_new_direct_chat")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.newChat, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(10.dp))

                                        // Search Field for Direct Chats
                                        OutlinedTextField(
                                            value = searchDirectQuery,
                                            onValueChange = { searchDirectQuery = it },
                                            placeholder = { Text(strings.searchChatOrContact, fontSize = 13.5.sp) },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                            trailingIcon = {
                                                if (searchDirectQuery.isNotEmpty()) {
                                                    IconButton(onClick = { searchDirectQuery = "" }) {
                                                        Icon(Icons.Default.Close, contentDescription = strings.close, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        // Filter Chips (Semua / Favorit)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilterChip(
                                                selected = !showOnlySavedDirects,
                                                onClick = { showOnlySavedDirects = false },
                                                label = { Text("${strings.allChats} (${directChats.size})", fontSize = 12.sp) }
                                            )
                                            FilterChip(
                                                selected = showOnlySavedDirects,
                                                onClick = { showOnlySavedDirects = true },
                                                label = { Text("${strings.favoriteRooms} (${savedDirects.size})", fontSize = 12.sp) },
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
                                    }
                                }

                                val displayedList = (if (showOnlySavedDirects) savedDirects else directChats).filter {
                                    searchDirectQuery.isBlank() || it.name.contains(searchDirectQuery, ignoreCase = true) || it.jid.contains(searchDirectQuery, ignoreCase = true)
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
                                            text = if (searchDirectQuery.isNotBlank()) strings.noMatchingChats else strings.noDirectChats,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = if (searchDirectQuery.isNotBlank()) strings.noMatchingChatsDesc else strings.noDirectChatsDesc,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        Button(
                                            onClick = {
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
                                    val groupedDirects = remember(uniqueDisplayedDirects, savedAccounts, currentAccount.jid, showOnlySavedDirects, searchDirectQuery) {
                                        groupItemsByAccountJid(
                                            items = uniqueDisplayedDirects,
                                            accountJidSelector = { it.accountJid },
                                            savedAccounts = savedAccounts,
                                            fallbackAccountJid = currentAccount.jid,
                                            includeEmptySavedAccounts = !showOnlySavedDirects && searchDirectQuery.isBlank() && savedAccounts.size > 1,
                                            defaultGroupLabel = strings.activeAccountBadge
                                        )
                                    }
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp, horizontal = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(0.dp)
                                    ) {
                                        jidAccordionSections(
                                            groups = groupedDirects,
                                            expandedKeys = expandedDirectAccounts,
                                            onToggleGroup = { key, expanded ->
                                                expandedDirectAccounts = expandedDirectAccounts + (key to expanded)
                                            },
                                            sectionTagPrefix = "direct",
                                            accountConnectionStatuses = accountConnectionStatuses,
                                            getAccountAvatar = { jid -> viewModel.getAccountAvatar(jid) },
                                            avatarRevision = directListAvatarRev,
                                            unreadCountForGroup = { g -> g.items.sumOf { it.unreadCount } },
                                            forceExpandMatching = searchDirectQuery.isNotBlank() || showOnlySavedDirects,
                                            emptySectionText = strings.emptyAccountSectionLabel,
                                            itemKey = { _, room -> "${room.accountJid.lowercase()}|${room.jid.lowercase()}" }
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
                                                showAccountBadge = false
                                            )
                                        }
                                    }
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
                                            onClick = { viewModel.initiateCall("Audio") },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Call,
                                                contentDescription = strings.audioCallDesc,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.initiateCall("Video") },
                                            modifier = Modifier.size(44.dp)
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
                                                omemoSecurityTargetJid = bareDirectJid.ifBlank { directTargetJid }
                                                omemoSecurityTargetAccountJid = directAccountJid
                                                showOmemoSecurityDialog = true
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
                                                        omemoSecurityTargetJid = bareDirectJid.ifBlank { directTargetJid }
                                                        omemoSecurityTargetAccountJid = directAccountJid
                                                        showOmemoSecurityDialog = true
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
                                                    onTranslateClick = { translateMsg -> viewModel.translateMessage(translateMsg.id) },
                                                    onViewProfile = { profileMsg ->
                                                        val targetNick = profileMsg.senderNickname
                                                        val occ = viewModel.activeRoomOccupants.value.find { it.nickname == targetNick }
                                                            ?: com.ndregil.inchat.data.model.RoomOccupant(nickname = targetNick, jid = profileMsg.senderJid, isMe = profileMsg.isMine, avatarKey = profileMsg.avatarKey.ifBlank { profileMsg.senderJid })
                                                        val targets = resolveProfileLookupTargets(
                                                            occupantJid = occ.jid.ifBlank { profileMsg.senderJid },
                                                            occupantFullJid = occ.fullJid,
                                                            roomJid = activeRoom?.jid ?: "",
                                                            nickname = targetNick,
                                                            isMe = occ.isMe || profileMsg.isMine,
                                                            ownAccountJid = currentAccount.jid
                                                        )
                                                        if (targets.isNotEmpty()) {
                                                            isLoadingProfile = true
                                                            coroutineScope.launch {
                                                                var profile: org.jivesoftware.smackx.vcardtemp.packet.VCard? = null
                                                                var fetchedAvatar: ByteArray? = null
                                                                for (t in targets) {
                                                                    if (profile == null) profile = viewModel.repository.loadVCard(t)
                                                                    if (fetchedAvatar == null) fetchedAvatar = viewModel.repository.smackAvatarManager.getAvatar(t)
                                                                    if (profile != null && (profile.avatar != null || fetchedAvatar != null)) break
                                                                }
                                                                if (profile != null && fetchedAvatar != null && profile.avatar == null) {
                                                                    profile.avatar = fetchedAvatar
                                                                }
                                                                isLoadingProfile = false
                                                                selectedProfileOccupant = Pair(occ, profile)
                                                            }
                                                        } else {
                                                            selectedProfileOccupant = Pair(occ, null)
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
                                ChatInputBar(
                                    inputText = currentInput,
                                    onInputChange = { viewModel.currentInputText.value = it },
                                    onSendMessage = { viewModel.sendMessage(it) },
                                    onShareLocation = { lat, lng, label, desc -> viewModel.shareLocation(lat, lng, label, desc) },
                                    onAttachPhoto = { uri, name, size ->
                                        pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
                                            context = context,
                                            uri = uri,
                                            fallbackName = name,
                                            fallbackSize = size,
                                            fallbackMime = "image/jpeg"
                                        )
                                    },
                                    onAttachMedia = { uri, name, size, mime ->
                                        pendingAttachment = com.ndregil.inchat.ui.components.resolvePendingAttachment(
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
                                        omemoSecurityTargetJid = activeRoom?.jid?.trim()?.substringBefore("/")?.lowercase()
                                        omemoSecurityTargetAccountJid = activeRoom?.accountJid
                                        showOmemoSecurityDialog = true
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
                            activeNavIndex = 1
                        },
                        themePrefs = themePrefs,
                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                        initialSubTab = rosterSubTabRequest,
                        subTabRequestToken = rosterSubTabToken,
                        onStartDirectChatWithAccount = { jid, name, acct ->
                            viewModel.startDirectChat(jid, name, acct)
                            activeNavIndex = 1
                        }
                    )
                }

                3 -> {
                    // Public MUC Directory, Manual Disco Server & Local Service Discovery
                    val discoveredServices by viewModel.discoveredServices.collectAsStateWithLifecycle()
                    val isServicesLoading by viewModel.isServicesLoading.collectAsStateWithLifecycle()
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
                        if (activeDiscoverConnStatus == ConnectionStatus.CONNECTED && discoveredServices.isEmpty()) {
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
                            activeNavIndex = if (isMucJid(dirRoom.jid)) 0 else 1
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
                            viewModel.selectRoom(jid, acctArg)
                            if (!isMucJid(jid)) isDirectConversationOpen = true
                            activeNavIndex = if (isMucJid(jid)) 0 else 1
                        },
                        onOpenCreateRoom = {
                            joinCreatePreferredAccountJid = activeDiscoverAccount.jid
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
                            activeNavIndex = if (isMucJid(discRoom.jid)) 0 else 1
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
                            activeNavIndex = if (isMucJid(dirRoom.jid)) 0 else 1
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
                            viewModel.selectRoom(jid, acct)
                            if (!isMucJid(jid)) isDirectConversationOpen = true
                            activeNavIndex = if (isMucJid(jid)) 0 else 1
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
                                accountJid = acct
                            )
                            activeNavIndex = if (isMucJid(discRoom.jid)) 0 else 1
                        },
                        onDiscoverLocalForAccount = { acct ->
                            viewModel.discoverLocalServices(acct)
                        },
                        onDiscoServerForAccount = { targetJid, node, acct ->
                            viewModel.discoServer(targetJid, node, accountJid = acct)
                        },
                        onOpenCreateRoomForAccount = { acct ->
                            joinCreatePreferredAccountJid = acct.orEmpty()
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
                        }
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
                                viewModel.joinOrCreateRoom(
                                    roomJid = room.jid,
                                    roomName = room.name,
                                    nickname = nick,
                                    topic = room.topic,
                                    password = room.password.orEmpty(),
                                    saveToBookmarks = false,
                                    accountJid = acctArg
                                )
                                showBookmarksScreen = false
                                bookmarksOpenedFromSettings = false
                                activeNavIndex = if (room.isGroupChat) 0 else 1
                                viewModel.selectRoom(room.jid, acctArg, skipAutoJoin = true)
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
                                viewModel.syncBookmarks(currentAccount.jid.ifBlank { null })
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
                                showAddAccountDialog = true
                            },
                            onRemoveAccount = { jid -> viewModel.removeSavedAccount(jid) },
                            accountConnectionStatuses = accountConnectionStatuses,
                            accountConnectionErrors = accountConnectionErrors,
                            onSetAccountEnabled = { jid, enabled -> viewModel.setAccountEnabled(jid, enabled) },
                            onReconnectAccount = { jid -> viewModel.reconnectAccount(jid) },
                            onEditAccount = { jid ->
                                viewModel.focusAccount(jid)
                                activeNavIndex = 4
                                showBookmarksScreen = false
                                showCustomThemeScreen = false
                                initialAccountTabSet = 1
                                showAccountSettingsDirectly = true
                            },
                            onCreateStory = { jid ->
                                createStoryAccountJid = jid
                            },
                            onSetStatus = { jid ->
                                setStatusAccountJid = jid
                            },
                            onEditProfile = { jid ->
                                editVCardAccountJid = jid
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
                                        onClick = { showAccountSettingsDirectly = false },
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
        }
    }
    }
}

    val hasActiveSubScreenOnSettings = activeNavIndex == 4 &&
        (showBookmarksScreen || showCustomThemeScreen || showAccountSettingsDirectly)
    val canHandleBack = drawerState.isOpen ||
        hasActiveSubScreenOnSettings ||
        (activeNavIndex == 0 && roomPagerState.currentPage > 0) ||
        ((activeNavIndex == 0 || activeNavIndex == 1) && isDirectConversationOpen) ||
        ((activeNavIndex == 0 || activeNavIndex == 1) && activeRoom != null) ||
        (activeNavIndex != 0 && !(activeNavIndex == 5 && isFeedOverlayOpen))

    BackHandler(enabled = canHandleBack) {
        coroutineScope.launch {
            when {
                drawerState.isOpen -> drawerState.close()
                activeNavIndex == 4 && showBookmarksScreen -> {
                    showBookmarksScreen = false
                    if (!bookmarksOpenedFromSettings) {
                        activeNavIndex = 0
                    }
                    bookmarksOpenedFromSettings = false
                }
                activeNavIndex == 4 && showCustomThemeScreen -> showCustomThemeScreen = false
                activeNavIndex == 4 && showAccountSettingsDirectly -> showAccountSettingsDirectly = false
                activeNavIndex == 0 && roomPagerState.currentPage > 0 -> {
                    roomPagerState.scrollToPage(0)
                    viewModel.clearSelectedRoom()
                }
                (activeNavIndex == 0 || activeNavIndex == 1) && isDirectConversationOpen -> {
                    isDirectConversationOpen = false
                    viewModel.clearSelectedRoom()
                }
                (activeNavIndex == 0 || activeNavIndex == 1) && activeRoom != null -> {
                    viewModel.clearSelectedRoom()
                }
                activeNavIndex != 0 -> {
                    activeNavIndex = 0
                }
            }
        }
    }

    // Modal Bottom Sheets & Dialogs
    selectedOccupantForMenu?.let { occ ->
        val roomSnapshot = activeRoom
        OccupantActionDialog(
            occupant = occ,
            roomJid = roomSnapshot?.jid ?: "",
            onDismiss = { selectedOccupantForMenu = null },
            onMention = {
                viewModel.insertMention(occ.nickname)
            },
            onWhisper = {
                viewModel.setWhisperTarget(occ)
            },
            onQueryVersion = {
                // Open ClientCapsDialog directly for this occupant
                val populatedOcc = if (occ.fullJid.isBlank() && roomSnapshot != null && occ.nickname.isNotBlank()) {
                    occ.copy(fullJid = "${roomSnapshot.jid}/${occ.nickname}")
                } else occ
                selectedCapsOccupant = populatedOcc
            },
            onViewProfile = {
                val targets = resolveProfileLookupTargets(
                    occupantJid = occ.jid,
                    occupantFullJid = occ.fullJid,
                    roomJid = roomSnapshot?.jid ?: "",
                    nickname = occ.nickname,
                    isMe = occ.isMe,
                    ownAccountJid = currentAccount.jid
                )
                if (targets.isNotEmpty()) {
                    isLoadingProfile = true
                    coroutineScope.launch {
                        var profile: org.jivesoftware.smackx.vcardtemp.packet.VCard? = null
                        var fetchedAvatar: ByteArray? = null
                        for (t in targets) {
                            if (profile == null) profile = viewModel.repository.loadVCard(t)
                            if (fetchedAvatar == null) fetchedAvatar = viewModel.repository.smackAvatarManager.getAvatar(t)
                            if (profile != null && (profile.avatar != null || fetchedAvatar != null)) break
                        }
                        if (profile != null && fetchedAvatar != null && profile.avatar == null) {
                            profile.avatar = fetchedAvatar
                        }
                        isLoadingProfile = false
                        selectedProfileOccupant = Pair(occ, profile)
                    }
                } else {
                    selectedProfileOccupant = Pair(occ, null)
                }
            }
        )
    }

    // Loading overlay for profile fetch
    if (isLoadingProfile) {
        ClayAlertDialog(
            onDismissRequest = { isLoadingProfile = false },
            title = { Text(strings.loadingProfileTitle) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(strings.fetchingVcardDesc)
                }
            },
            confirmButton = {}
        )
    }

    // Story viewer triggered from the navigation drawer slider (reactive to live updates)
    val drawerViewerStories by viewModel.stories.collectAsStateWithLifecycle()
    val drawerViewerAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
    val drawerViewerMyAvatar by viewModel.myAvatar.collectAsStateWithLifecycle()
    val liveDrawerViewingGroup = remember(
        drawerViewingStoryTarget,
        drawerViewerStories,
        rosterContactsList,
        savedAccounts,
        currentAccount.jid,
        drawerViewerMyAvatar,
        drawerViewerAvatarRev,
        strings.myStatus
    ) {
        val target = drawerViewingStoryTarget ?: return@remember null
        val (targetJidRaw, isMineTarget, targetAccountRaw) = target
        val targetJid = targetJidRaw.trim().substringBefore("/").lowercase()
        val targetAccount = targetAccountRaw.trim().substringBefore("/").lowercase()
        val ownJids = buildSet {
            currentAccount.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }?.let(::add)
            savedAccounts.forEach { acc ->
                acc.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        if (isMineTarget) {
            val ownList = drawerViewerStories.filter {
                val senderClean = it.senderJid.trim().substringBefore("/").lowercase()
                val acctClean = it.accountJid.trim().substringBefore("/").lowercase()
                (it.isMine || ownJids.contains(senderClean)) &&
                    (targetAccount.isBlank() || acctClean == targetAccount || senderClean == targetAccount)
            }
                .sortedByDescending { it.isMine }
                .distinctBy { it.id }
                .sortedBy { it.timestamp }
            if (ownList.isEmpty()) null
            else {
                val resolvedAvatar = viewModel.getAccountAvatar(targetAccount.ifBlank { currentAccount.jid })
                    ?: drawerViewerMyAvatar
                    ?: ownList.lastOrNull()?.senderAvatar
                val label = if (targetAccount.isNotBlank() && savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }.size > 1) {
                    targetAccount.substringBefore("@")
                } else {
                    strings.myStatus
                }
                com.ndregil.inchat.data.model.ContactStoryGroup(
                    jid = targetAccount.ifBlank { currentAccount.jid.trim().substringBefore("/").lowercase() },
                    name = label,
                    avatar = resolvedAvatar,
                    stories = ownList
                )
            }
        } else {
            val contactList = drawerViewerStories.filter {
                val senderClean = it.senderJid.trim().substringBefore("/").lowercase()
                !it.isMine && !ownJids.contains(senderClean) && senderClean == targetJid
            }
                .sortedBy { it.timestamp }
            if (contactList.isEmpty()) null
            else {
                val contact = rosterContactsList.find {
                    it.jid.trim().substringBefore("/").equals(targetJid, ignoreCase = true)
                }
                val name = contact?.displayName?.takeIf { it.isNotBlank() }
                    ?: contactList.lastOrNull()?.senderName?.ifBlank { targetJid.substringBefore("@") }
                    ?: targetJid.substringBefore("@")
                com.ndregil.inchat.data.model.ContactStoryGroup(
                    jid = targetJid,
                    name = name,
                    avatar = contact?.avatar ?: contactList.lastOrNull()?.senderAvatar,
                    stories = contactList
                )
            }
        }
    }
    LaunchedEffect(drawerViewingStoryTarget, liveDrawerViewingGroup) {
        if (drawerViewingStoryTarget != null && liveDrawerViewingGroup == null) {
            drawerViewingStoryTarget = null
        }
    }
    liveDrawerViewingGroup?.let { group ->
        val replyAccountJid = drawerViewingStoryTarget?.third?.takeIf { it.isNotBlank() }
            ?: group.stories.lastOrNull()?.accountJid?.takeIf { it.isNotBlank() }
        StoryViewerDialog(
            storyGroup = group,
            onDismiss = { drawerViewingStoryTarget = null },
            onMarkViewed = { storyId -> viewModel.markStoryViewed(storyId) },
            onDeleteStory = { storyId ->
                viewModel.deleteStory(storyId)
            },
            onReplyClick = { jid, name ->
                drawerViewingStoryTarget = null
                viewModel.startDirectChat(jid, name, replyAccountJid)
                activeNavIndex = 1
            }
        )
    }

    // Create Story Choice Dialog (per JID)
    createStoryAccountJid?.let { targetJid ->
        ClayAlertDialog(
            onDismissRequest = { createStoryAccountJid = null },
            title = {
                Column {
                    Text(
                        text = strings.createStoryDialogTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }.size <= 1) {
                        Text(
                            text = targetJid,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    com.ndregil.inchat.ui.components.AccountDropdownSelector(
                        label = strings.postAsAccountPrefix,
                        accounts = savedAccounts,
                        selectedAccountJid = targetJid,
                        onSelectAccountJid = { selectedJid ->
                            createStoryAccountJid = selectedJid
                        },
                        accountConnectionStatuses = accountConnectionStatuses,
                        testTagPrefix = "create_story_dialog_account"
                    )
                    Surface(
                        onClick = {
                            val jid = targetJid
                            createStoryAccountJid = null
                            viewModel.openTextStoryComposer(jid)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("create_story_text_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TextFields,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.createTextStoryOption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.createTextStoryDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            pendingStoryMediaAccountJid = targetJid
                            createStoryAccountJid = null
                            accountStoryMediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("create_story_photo_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.createPhotoStoryOption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.createPhotoStoryDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            pendingStoryMediaAccountJid = targetJid
                            createStoryAccountJid = null
                            accountStoryMediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("create_story_video_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.createVideoStoryOption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.createVideoStoryDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            val jid = targetJid
                            createStoryAccountJid = null
                            requestStoryCamera("PHOTO", jid)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("create_story_camera_photo_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.createCameraPhotoOption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.createCameraPhotoDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            val jid = targetJid
                            createStoryAccountJid = null
                            requestStoryCamera("VIDEO", jid)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("create_story_camera_video_option")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.createCameraVideoOption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.createCameraVideoDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { createStoryAccountJid = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Set Account Status Dialog (per JID)
    setStatusAccountJid?.let { targetJid ->
        val cleanKey = targetJid.trim().substringBefore("/").lowercase()
        val currentKey = currentAccount.jid.trim().substringBefore("/").lowercase()
        val isTargetCurrent = cleanKey.isNotBlank() && cleanKey == currentKey
        val accountPresences by viewModel.accountPresences.collectAsStateWithLifecycle()
        val accountStatusMessages by viewModel.accountStatusMessages.collectAsStateWithLifecycle()
        val myPresence by viewModel.myPresence.collectAsStateWithLifecycle()
        val myStatusMessage by viewModel.myStatusMessage.collectAsStateWithLifecycle()
        val targetAccObj = savedAccounts.firstOrNull {
            it.jid.trim().substringBefore("/").equals(cleanKey, ignoreCase = true)
        }
        val targetStatus = when {
            targetAccObj != null && !targetAccObj.isActive -> ConnectionStatus.DISCONNECTED
            accountConnectionStatuses.containsKey(cleanKey) -> accountConnectionStatuses[cleanKey] ?: ConnectionStatus.DISCONNECTED
            isTargetCurrent -> focusedConnectionStatus
            else -> ConnectionStatus.DISCONNECTED
        }
        val initialPresence = accountPresences[cleanKey]
            ?: if (isTargetCurrent) myPresence else com.ndregil.inchat.data.model.UserPresence.ONLINE
        val savedStatusFallback = targetAccObj?.statusMessage.orEmpty()
        val rawInitialMessage = accountStatusMessages[cleanKey]
            ?: if (isTargetCurrent) myStatusMessage else savedStatusFallback
        val initialMessage = rawInitialMessage
            .trim()
            .takeUnless {
                it.equals("Active on InChat", ignoreCase = true) ||
                    it.equals("Aktif di InChat", ignoreCase = true)
            }
            .orEmpty()
        val autoStatusConfigs by viewModel.autoStatusConfigs.collectAsStateWithLifecycle()
        val initialAutoStatusConfig = autoStatusConfigs[cleanKey]
            ?: com.ndregil.inchat.data.model.AutoStatusConfig()
        com.ndregil.inchat.ui.components.SetAccountStatusDialog(
            accountJid = targetJid,
            isConnected = targetStatus == ConnectionStatus.CONNECTED,
            initialPresence = initialPresence,
            initialStatusMessage = initialMessage,
            initialAutoStatusConfig = initialAutoStatusConfig,
            onSaveStatus = { presence, message, autoConfig ->
                viewModel.setAutoStatusConfig(targetJid, autoConfig)
                viewModel.updateMyPresence(
                    presence = presence,
                    statusMessage = message,
                    accountJid = targetJid
                )
            },
            onDismiss = { setStatusAccountJid = null }
        )
    }

    // Edit Own vCard Profile Dialog (XEP-0054)
    editVCardAccountJid?.let { targetJid ->
        val cleanKey = targetJid.trim().substringBefore("/").lowercase()
        val currentKey = currentAccount.jid.trim().substringBefore("/").lowercase()
        val isTargetCurrent = cleanKey.isNotBlank() && cleanKey == currentKey
        val targetAccObj = savedAccounts.firstOrNull {
            it.jid.trim().substringBefore("/").equals(cleanKey, ignoreCase = true)
        }
        val targetStatus = when {
            targetAccObj != null && !targetAccObj.isActive -> ConnectionStatus.DISCONNECTED
            accountConnectionStatuses.containsKey(cleanKey) -> accountConnectionStatuses[cleanKey] ?: ConnectionStatus.DISCONNECTED
            isTargetCurrent -> focusedConnectionStatus
            else -> ConnectionStatus.DISCONNECTED
        }
        val vCardAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
        com.ndregil.inchat.ui.components.EditVCardProfileDialog(
            accountJid = targetJid,
            isConnected = targetStatus == ConnectionStatus.CONNECTED,
            initialAvatarBytes = remember(targetJid, vCardAvatarRev) { viewModel.getAccountAvatar(targetJid) },
            onLoadVCard = { viewModel.loadOwnVCardProfile(targetJid) },
            onSaveVCard = { profile, newAvatarUri, removeAvatar ->
                viewModel.saveOwnVCardProfile(
                    accountJid = targetJid,
                    profile = profile,
                    newAvatarUri = newAvatarUri,
                    removeAvatar = removeAvatar
                )
            },
            onDismiss = { editVCardAccountJid = null }
        )
    }

    // Rich Profile Dialog (vCard)
    selectedProfileOccupant?.let { (occupant, vCard) ->
        val roomSnapshot = activeRoom
        val effectiveJid = resolveProfileLookupTargets(
            occupantJid = occupant.jid,
            occupantFullJid = occupant.fullJid,
            roomJid = roomSnapshot?.jid ?: "",
            nickname = occupant.nickname,
            isMe = occupant.isMe,
            ownAccountJid = currentAccount.jid
        ).firstOrNull() ?: ""
        val displayName = if (vCard != null) {
            val nick = vCard.nickName ?: occupant.nickname
            val first = vCard.firstName ?: ""
            val last = vCard.lastName ?: ""
            "$first $last".trim().ifBlank { nick }
        } else {
            occupant.nickname
        }
        val org = vCard?.organization ?: "-"
        val email = vCard?.emailHome ?: vCard?.emailWork ?: "-"
        val fallbackAvatarKey = if (occupant.isMe && currentAccount.jid.contains("@")) {
            currentAccount.jid.trim().substringBefore("/").lowercase()
        } else {
            occupant.avatarKey
        }
        val reactiveAvatar = com.ndregil.inchat.ui.components.rememberAvatarBytesByKey(fallbackAvatarKey)
        val avatarBytes = vCard?.avatar ?: reactiveAvatar
        var showFullPhoto by remember { mutableStateOf(false) }

        ClayAlertDialog(
            onDismissRequest = { selectedProfileOccupant = null },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(130.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                            .clickable { if (avatarBytes != null) showFullPhoto = true },
                        contentAlignment = Alignment.Center
                    ) {
                        val occupantBmp = com.ndregil.inchat.ui.components.rememberAvatarBitmap(avatarBytes)
                        if (occupantBmp != null) {
                            Image(
                                bitmap = occupantBmp,
                                contentDescription = "${strings.profilePhotoOfPrefix} ${occupant.nickname}",
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = occupant.nickname.take(1).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = displayName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "@${occupant.nickname}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.presenceStatusLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(occupant.statusText.ifBlank { occupant.presence.name }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.roomRoleLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${occupant.role.name} (${occupant.affiliation.name})", style = MaterialTheme.typography.bodyMedium)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.organizationLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(org, style = MaterialTheme.typography.bodyMedium)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.emailLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(email, style = MaterialTheme.typography.bodyMedium)
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(strings.jidXmppAddressLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(effectiveJid, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedProfileOccupant = null }) {
                    Text(strings.close)
                }
            },
            shape = RoundedCornerShape(20.dp)
        )

        if (showFullPhoto && avatarBytes != null) {
            ClayAlertDialog(
                onDismissRequest = { showFullPhoto = false },
                title = { Text("${strings.vcardPhotoDesc} ${occupant.nickname}") },
                text = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val fullBmp = com.ndregil.inchat.ui.components.rememberAvatarBitmap(avatarBytes)
                        if (fullBmp != null) {
                            Image(
                                bitmap = fullBmp,
                                contentDescription = strings.profilePhotoDesc,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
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

    if (isRosterOpen) {
        val occupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            viewModel.refreshRoomOccupants()
        }
        OccupantRosterSheet(
            occupants = occupants,
            roomName = activeRoom?.name ?: strings.roomTitle,
            sheetState = rosterSheetState,
            roomJid = activeRoom?.jid ?: "",
            onDismiss = { viewModel.isRosterSheetOpen.value = false },
            onRefresh = { viewModel.refreshRoomOccupants() },
            onWhisperClick = { occ -> viewModel.setWhisperTarget(occ) },
            onMentionClick = { occ ->
                viewModel.currentInputText.value = "${viewModel.currentInputText.value} @${occ.nickname} ".trimStart()
                viewModel.isRosterSheetOpen.value = false
            },
            onOpenAdminPanel = {
                activeRoom?.let { viewModel.openAdminPanel(it.jid, it.accountJid.ifBlank { null }) }
            },
            onQuerySoftwareVersion = { jid, callback -> viewModel.querySoftwareVersion(jid, callback) },
            onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, callback -> viewModel.querySoftwareVersion(jid, forceRefresh, callback) },
            onGrantOwnership = { jid -> activeRoom?.let { room -> viewModel.grantOwnership(room.jid, jid) } },
            onGrantAdmin = { jid -> activeRoom?.let { room -> viewModel.grantAdmin(room.jid, jid) } },
            onGrantModerator = { nick -> activeRoom?.let { room -> viewModel.grantModerator(room.jid, nick) } },
            onGrantMembership = { jid -> activeRoom?.let { room -> viewModel.grantMembership(room.jid, jid) } },
            onGrantVoice = { nick -> activeRoom?.let { room -> viewModel.grantVoice(room.jid, nick) } },
            onRevokeVoice = { nick -> activeRoom?.let { room -> viewModel.revokeVoice(room.jid, nick) } },
            onKickUser = { nick, reason -> activeRoom?.let { room -> viewModel.kickParticipant(room.jid, nick, reason) } },
            onBanUser = { jid, reason -> activeRoom?.let { room -> viewModel.banUser(room.jid, jid, reason) } },
            myFallbackRole = activeRoom?.myRole ?: OccupantRole.NONE,
            myFallbackAffiliation = activeRoom?.myAffiliation ?: OccupantAffiliation.NONE
        )
    }

    if (isStanzaConsoleOpen) {
        StanzaConsoleSheet(
            logs = stanzaLogs,
            sheetState = stanzaSheetState,
            onDismiss = { viewModel.isStanzaConsoleOpen.value = false },
            onSendRawStanza = { xml -> viewModel.sendRawXmlStanza(xml) }
        )
    }

    if (isJoinCreateOpen) {
        val joinStatus by viewModel.joinStatus.collectAsStateWithLifecycle()
        val isJoinLoading by viewModel.isJoinLoading.collectAsStateWithLifecycle()
        val initialJoinAcct = joinCreatePreferredAccountJid.ifBlank {
            if (activeNavIndex == 3) discoverAccountJid else currentAccount.jid
        }

        JoinCreateRoomDialog(
            defaultNickname = currentAccount.nickname,
            isLoading = isJoinLoading,
            status = joinStatus,
            defaultMucDomain = currentAccount.domain.trim().takeIf { it.isNotBlank() }?.let { "conference.$it" } ?: "",
            onDismiss = {
                joinCreatePreferredAccountJid = ""
                viewModel.isJoinCreateDialogOpen.value = false
                viewModel.clearJoinStatus()
            },
            onJoinOrCreate = { jid, name, nick, topic, pwd, save ->
                viewModel.joinOrCreateRoom(jid, name, nick, topic, pwd, save)
            },
            availableAccounts = savedAccounts,
            selectedAccountJid = initialJoinAcct,
            onJoinOrCreateWithAccount = { jid, name, nick, topic, pwd, save, acct ->
                viewModel.joinOrCreateRoom(jid, name, nick, topic, pwd, save, accountJid = acct)
            },
            accountConnectionStatuses = accountConnectionStatuses
        )
    }

    if (isRoomConfigOpen) {
        (targetManagementRoom ?: activeRoom)?.let { room ->
            val config = roomConfigs.find {
                it.roomJid.equals(room.jid, ignoreCase = true) &&
                    (room.accountJid.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(room.accountJid, ignoreCase = true))
            }
            val dialogAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
            val roomAccountJid = room.accountJid.ifBlank { null }
            RoomConfigurationDialog(
                roomJid = room.jid,
                initialInfo = roomConfigInfo ?: roomAdminInfo,
                initialServerConfig = roomServerConfig,
                fallbackRoomName = room.name,
                fallbackSubject = room.topic,
                fallbackPassword = room.password.orEmpty(),
                fallbackMyNickname = room.myNickname,
                moderationMessages = moderationHistory,
                isLoading = isRoomConfigLoading,
                isPersonalOnly = false,
                isNicknameOnly = isConfigNicknameOnly,
                ownersList = ownersList,
                adminsList = adminsList,
                membersList = membersList,
                outcastsList = outcastsList,
                isLoadingAffiliations = isLoadingAffiliations,
                onLoadAffiliations = { viewModel.loadRoomAffiliations(room.jid, roomAccountJid) },
                onGrantOwnership = { jid -> viewModel.grantOwnership(room.jid, jid, roomAccountJid) },
                onGrantAdmin = { jid -> viewModel.grantAdmin(room.jid, jid, roomAccountJid) },
                onGrantMembership = { jid -> viewModel.grantMembership(room.jid, jid, roomAccountJid) },
                onBanUser = { jid, reason -> viewModel.banUser(room.jid, jid, reason, roomAccountJid) },
                onRevokeAffiliation = { jid -> viewModel.grantNone(room.jid, jid, roomAccountJid) },
                myRole = room.myRole,
                myAffiliation = room.myAffiliation,
                initialNotificationMode = config?.notificationMode ?: 0,
                onDismiss = {
                    viewModel.isRoomConfigOpen.value = false
                    isConfigNicknameOnly = false
                    roomConfigInfo = null
                    viewModel.clearTargetManagementRoom()
                },
                onUpdateNickname = { newNick -> viewModel.updateRoomNickname(room.jid, newNick, roomAccountJid) },
                onUpdateNicknameWithResult = { newNick, callback ->
                    viewModel.updateRoomNickname(
                        roomJid = room.jid,
                        nickname = newNick,
                        accountJid = roomAccountJid,
                        onResultWithStatus = { result ->
                            result.fold(
                                onSuccess = { outcome ->
                                    callback(
                                        true,
                                        if (outcome.appliedLive) strings.nicknameUpdatedSuccess else strings.nicknameSavedOfflineNotice
                                    )
                                },
                                onFailure = { err ->
                                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                        ?: err.message?.takeIf { it.isNotBlank() }
                                        ?: strings.nicknameConflictError
                                    callback(false, msg)
                                }
                            )
                        }
                    )
                },
                onUpdateTopic = { newTopic -> viewModel.updateTopic(newTopic, room.jid, roomAccountJid) },
                onUpdateRoomAvatar = { uri -> viewModel.updateRoomAvatar(room.jid, room.name, uri, roomAccountJid) },
                roomAvatar = remember(room.jid, dialogAvatarRev) { viewModel.getRoomAvatar(room.jid, roomAccountJid) },
                onSaveConfig = { name, desc, subj, persistent, public, membersOnly, moderated, allowSubjChange, pass, notifMode, maxUsers, enableLogging, allowInvites, whois ->
                    viewModel.configureRoom(
                        roomJid = room.jid,
                        roomName = name,
                        description = desc,
                        subject = subj,
                        isPersistent = persistent,
                        isPublic = public,
                        isMembersOnly = membersOnly,
                        isModerated = moderated,
                        allowSubjectChange = allowSubjChange,
                        password = pass,
                        notificationMode = notifMode,
                        maxUsers = maxUsers,
                        enableLogging = enableLogging,
                        allowInvites = allowInvites,
                        whois = whois,
                        accountJid = roomAccountJid
                    )
                }
            )
        }
    }

    if (isThemeWallpaperOpen) {
        com.ndregil.inchat.ui.components.ChatThemeSettingsDialog(
            currentTheme = activeRoom?.bubbleTheme ?: "dregil-theme",
            currentWallpaper = activeRoom?.wallpaperStyle ?: "default",
            onSave = { theme: String, wallpaper: String ->
                activeRoom?.let { room ->
                    viewModel.updateRoomThemeAndWallpaper(room.jid, theme, wallpaper)
                }
            },
            onDismiss = { viewModel.isThemeWallpaperDialogOpen.value = false }
        )
    }

    if (showAddAccountDialog) {
        AddOrRegisterAccountDialog(
            registrationState = registrationState,
            onDismiss = {
                viewModel.resetRegistrationState()
                showAddAccountDialog = false
            },
            onAddAccount = { jid, pwd, host, port, useTls ->
                viewModel.addAndConnectAccount(jid, pwd, host, port, useTls)
                showAddAccountDialog = false
            },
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
                viewModel.submitCaptchaAnswer(challenge, answer, extraFields, autoLogin = true)
            }
        )
    }

    pendingAttachment?.let { pending ->
        com.ndregil.inchat.ui.components.AttachmentSendDialog(
            attachment = pending,
            initialDescription = currentInput,
            onDismiss = { pendingAttachment = null },
            onConfirm = { description ->
                viewModel.sendFile(
                    uri = pending.uri,
                    fileName = pending.fileName,
                    fileSize = pending.fileSize,
                    mimeType = pending.mimeType,
                    description = description
                )
                if (currentInput.isNotBlank()) {
                    viewModel.currentInputText.value = ""
                }
                pendingAttachment = null
            }
        )
    }

    if (isAdminPanelOpen) {
        (targetManagementRoom ?: activeRoom)?.let { adminRoom ->
            val roomJid = adminRoom.jid
            val allRoomOccupants by viewModel.allRoomOccupants.collectAsStateWithLifecycle()
            val activeOccupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
            val adminAccountJid = adminRoom.accountJid.ifBlank { null }
            val occupants = remember(allRoomOccupants, activeOccupants, activeRoom, roomJid, adminAccountJid) {
                val normRoom = roomJid.trim().substringBefore("/").lowercase()
                val normAcct = adminAccountJid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                val compositeKey = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else ""
                val fromAll = when {
                    compositeKey.isNotBlank() -> {
                        allRoomOccupants[compositeKey]
                            ?: allRoomOccupants.entries.firstOrNull {
                                it.key.equals(compositeKey, ignoreCase = true)
                            }?.value
                    }
                    else -> {
                        allRoomOccupants[normRoom]
                            ?: allRoomOccupants[roomJid]
                            ?: allRoomOccupants.entries.firstOrNull {
                                it.key.substringAfter("|").equals(normRoom, ignoreCase = true)
                            }?.value
                    }
                }
                fromAll ?: if (activeRoom?.jid?.equals(roomJid, ignoreCase = true) == true &&
                    (normAcct.isBlank() || activeRoom?.accountJid?.equals(normAcct, ignoreCase = true) == true)
                ) {
                    activeOccupants
                } else {
                    emptyList()
                }
            }
            val adminAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
            val discoParticipants by viewModel.discoParticipants.collectAsStateWithLifecycle()
            val discoParticipantsCount by viewModel.discoParticipantsCount.collectAsStateWithLifecycle()
            val discoParticipantsError by viewModel.discoParticipantsError.collectAsStateWithLifecycle()
            val isLoadingDiscoParticipants by viewModel.isLoadingDiscoParticipants.collectAsStateWithLifecycle()
            com.ndregil.inchat.ui.components.RoomAdminPanel(
                roomJid = roomJid,
                roomName = adminRoom.name,
                occupants = occupants,
                initialInfo = roomAdminInfo,
                initialServerConfig = roomServerConfig,
                fallbackSubject = adminRoom.topic,
                fallbackPassword = adminRoom.password.orEmpty(),
                fallbackMyNickname = adminRoom.myNickname,
                isLoadingConfig = isRoomConfigLoading,
                ownersList = ownersList,
                adminsList = adminsList,
                membersList = membersList,
                outcastsList = outcastsList,
                isLoadingAffiliations = isLoadingAffiliations,
                discoParticipants = discoParticipants,
                discoParticipantsCount = discoParticipantsCount,
                discoParticipantsError = discoParticipantsError,
                isLoadingDiscoParticipants = isLoadingDiscoParticipants,
                onLoadDiscoParticipants = { viewModel.loadRoomDiscoParticipants(roomJid, adminAccountJid) },
                onDismiss = {
                    viewModel.isAdminPanelOpen.value = false
                    viewModel.clearTargetManagementRoom()
                },
                myRole = adminRoom.myRole,
                myAffiliation = adminRoom.myAffiliation,
                onLoadAffiliations = { viewModel.loadRoomAffiliations(roomJid, adminAccountJid) },
                onUpdateTopic = { newTopic -> viewModel.updateTopic(newTopic, roomJid, adminAccountJid) },
                onUpdateNickname = { newNick -> viewModel.updateRoomNickname(roomJid, newNick, adminAccountJid) },
                onUpdateNicknameWithResult = { newNick, callback ->
                    viewModel.updateRoomNickname(
                        roomJid = roomJid,
                        nickname = newNick,
                        accountJid = adminAccountJid,
                        onResultWithStatus = { result ->
                            result.fold(
                                onSuccess = { outcome ->
                                    callback(
                                        true,
                                        if (outcome.appliedLive) strings.nicknameUpdatedSuccess else strings.nicknameSavedOfflineNotice
                                    )
                                },
                                onFailure = { err ->
                                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                        ?: err.message?.takeIf { it.isNotBlank() }
                                        ?: strings.nicknameConflictError
                                    callback(false, msg)
                                }
                            )
                        }
                    )
                },
                onUpdateRoomAvatar = { uri -> viewModel.updateRoomAvatar(roomJid, adminRoom.name, uri, adminAccountJid) },
                roomAvatar = remember(roomJid, adminAvatarRev) { viewModel.getRoomAvatar(roomJid, adminAccountJid) },
                onSaveConfig = { name, desc, subj, persistent, public, membersOnly, moderated, allowSubjChange, pass, maxUsers, enableLogging, allowInvites, whois ->
                    viewModel.configureRoom(
                        roomJid = roomJid,
                        roomName = name,
                        description = desc,
                        subject = subj,
                        isPersistent = persistent,
                        isPublic = public,
                        isMembersOnly = membersOnly,
                        isModerated = moderated,
                        allowSubjectChange = allowSubjChange,
                        password = pass,
                        maxUsers = maxUsers,
                        enableLogging = enableLogging,
                        allowInvites = allowInvites,
                        whois = whois,
                        accountJid = adminAccountJid
                    )
                },
                onGrantModerator = { nick -> viewModel.grantModerator(roomJid, nick, adminAccountJid) },
                onRevokeModerator = { nick -> viewModel.revokeModerator(roomJid, nick, adminAccountJid) },
                onGrantMembership = { jid -> viewModel.grantMembership(roomJid, jid, adminAccountJid) },
                onRevokeMembership = { jid -> viewModel.revokeMembership(roomJid, jid, adminAccountJid) },
                onGrantAdmin = { jid -> viewModel.grantAdmin(roomJid, jid, adminAccountJid) },
                onRevokeAdmin = { jid -> viewModel.revokeAdmin(roomJid, jid, adminAccountJid) },
                onGrantOwnership = { jid -> viewModel.grantOwnership(roomJid, jid, adminAccountJid) },
                onRevokeOwnership = { jid -> viewModel.revokeOwnership(roomJid, jid, adminAccountJid) },
                onGrantNone = { jid -> viewModel.grantNone(roomJid, jid, adminAccountJid) },
                onGrantVoice = { nick -> viewModel.grantVoice(roomJid, nick, adminAccountJid) },
                onRevokeVoice = { nick -> viewModel.revokeVoice(roomJid, nick, adminAccountJid) },
                onBanUser = { jid, reason -> viewModel.banUser(roomJid, jid, reason, adminAccountJid) },
                onUnbanUser = { jid -> viewModel.unbanUser(roomJid, jid, adminAccountJid) },
                onKickUser = { nick, reason -> viewModel.kickParticipant(roomJid, nick, reason, adminAccountJid) },
                moderationMessages = moderationHistory
            )
        }
    }

    selectedCapsOccupant?.let { occ ->
        val roomSnapshot = activeRoom
        val resolvedTargetJid = occ.fullJid.ifBlank {
            if (roomSnapshot != null && occ.nickname.isNotBlank()) {
                "${roomSnapshot.jid}/${occ.nickname}"
            } else occ.jid
        }
        ClientCapsDialog(
            clientCaps = occ.clientCaps,
            userName = "${occ.nickname} (${occ.jid.ifBlank { strings.mucOccupantLabel }})",
            targetJid = resolvedTargetJid,
            onQuerySoftwareVersion = { jid, onResult -> viewModel.querySoftwareVersion(jid, onResult) },
            onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, onResult -> viewModel.querySoftwareVersion(jid, forceRefresh, onResult) },
            onDismiss = { selectedCapsOccupant = null }
        )
    }

    if (showTopicDetailDialog) {
        activeRoom?.let { topicRoom ->
            val currentTopic = topicRoom.topic
            ClayAlertDialog(
                onDismissRequest = { showTopicDetailDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.roomTopicHeaderPrefix} ${topicRoom.name}", style = MaterialTheme.typography.titleMedium)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .testTag("topic_detail_scroll_container"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                com.ndregil.inchat.ui.components.LinkifiedText(
                                    text = if (currentTopic.isNotBlank()) currentTopic else strings.noRoomTopicSetNotice,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    linkColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        if (currentTopic.isNotBlank()) {
                            com.ndregil.inchat.ui.components.InlineUrlImagePreviews(
                                text = currentTopic
                            )
                        }
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            Text(
                                text = "${strings.roomJidShortPrefix} ${topicRoom.jid}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    val isOwner = topicRoom.myRole == OccupantRole.OWNER || topicRoom.myAffiliation == OccupantAffiliation.OWNER
                    val isAdmin = topicRoom.myRole == OccupantRole.ADMIN || topicRoom.myAffiliation == OccupantAffiliation.ADMIN
                    val isModerator = topicRoom.myRole == OccupantRole.MODERATOR
                    val allowSubjectChange = roomAdminInfo?.isSubjectModifiable ?: false
                    val canChange = isOwner || isAdmin || isModerator || allowSubjectChange
                    if (canChange) {
                        Button(
                            onClick = {
                                showTopicDetailDialog = false
                                editTopicText = currentTopic
                                viewModel.isTopicModalOpen.value = true
                            },
                            modifier = Modifier.testTag("btn_topic_detail_edit")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.editTopicDesc)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showTopicDetailDialog = false },
                        modifier = Modifier.testTag("btn_topic_detail_close")
                    ) {
                        Text(strings.close)
                    }
                }
            )
        }
    }

    if (isTopicModalOpen) {
        activeRoom?.let { topicModalRoom ->
            ClayAlertDialog(
                onDismissRequest = { viewModel.isTopicModalOpen.value = false },
                title = { Text(strings.editRoomTopicTitle) },
                text = {
                    Column {
                        Text(
                            text = "${strings.topicBroadcastPrefix} (${topicModalRoom.name}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        OutlinedTextField(
                            value = editTopicText,
                            onValueChange = { editTopicText = it },
                            label = { Text(strings.newTopicLabel) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            maxLines = 3
                        )
                    }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTopic(editTopicText)
                        viewModel.isTopicModalOpen.value = false
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.isTopicModalOpen.value = false }) {
                    Text(strings.cancel)
                }
            }
            )
        }
    }

    val confirmActionEnum = pendingConfirmActionType?.let { typeName ->
        runCatching { RoomActionConfirmationType.valueOf(typeName) }.getOrNull()
    }
    val confirmTargetJid = pendingConfirmRoomJid
    val confirmTargetAccountJid = pendingConfirmRoomAccountJid?.ifBlank { null }
    if (confirmActionEnum != null && !confirmTargetJid.isNullOrBlank()) {
        val displayRoomName = pendingConfirmRoomName?.ifBlank { confirmTargetJid } ?: confirmTargetJid
        val clearPendingAction = {
            pendingConfirmActionType = null
            pendingConfirmRoomJid = null
            pendingConfirmRoomAccountJid = null
            pendingConfirmRoomName = null
            pendingConfirmRoomIsGroup = false
        }
        val dialogUiData = when (confirmActionEnum) {
            RoomActionConfirmationType.DELETE_ROOM_OR_BOOKMARK -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_delete_room_title),
                message = stringResource(R.string.confirm_delete_room_message, displayRoomName),
                confirmText = strings.delete,
                isDestructive = true
            )
            RoomActionConfirmationType.CLEAR_CHAT_HISTORY -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_clear_history_title),
                message = stringResource(R.string.confirm_clear_history_message, displayRoomName),
                confirmText = strings.delete,
                isDestructive = true
            )
            RoomActionConfirmationType.LEAVE_ROOM -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_leave_room_title),
                message = stringResource(R.string.confirm_leave_room_message, displayRoomName),
                confirmText = stringResource(R.string.action_leave),
                isDestructive = true
            )
            RoomActionConfirmationType.CLOSE_CONVERSATION -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_close_conversation_title),
                message = stringResource(R.string.confirm_close_conversation_message, displayRoomName),
                confirmText = strings.confirm,
                isDestructive = false
            )
            RoomActionConfirmationType.BLOCK_CONTACT -> RoomActionDialogUiData(
                title = strings.confirmBlockTitle,
                message = String.format(strings.confirmBlockMessage, displayRoomName),
                confirmText = strings.blockContact,
                isDestructive = true
            )
        }
        ClayAlertDialog(
            onDismissRequest = clearPendingAction,
            accentGlow = if (dialogUiData.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (dialogUiData.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = dialogUiData.title,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(text = dialogUiData.message)
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (confirmActionEnum) {
                            RoomActionConfirmationType.DELETE_ROOM_OR_BOOKMARK -> {
                                viewModel.deleteRoom(confirmTargetJid, confirmTargetAccountJid)
                            }
                            RoomActionConfirmationType.CLEAR_CHAT_HISTORY -> {
                                viewModel.clearRoomChatHistory(confirmTargetJid, confirmTargetAccountJid)
                                if (!pendingConfirmRoomIsGroup) {
                                    isDirectConversationOpen = false
                                }
                            }
                            RoomActionConfirmationType.LEAVE_ROOM -> {
                                viewModel.leaveRoom(confirmTargetJid, confirmTargetAccountJid)
                            }
                            RoomActionConfirmationType.CLOSE_CONVERSATION -> {
                                viewModel.closeConversation(confirmTargetJid, confirmTargetAccountJid)
                                isDirectConversationOpen = false
                            }
                            RoomActionConfirmationType.BLOCK_CONTACT -> {
                                viewModel.blockContact(confirmTargetJid, confirmTargetAccountJid)
                                Toast.makeText(context, strings.contactBlockedToast, Toast.LENGTH_SHORT).show()
                            }
                        }
                        clearPendingAction()
                    },
                    colors = if (dialogUiData.isDestructive) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.testTag("btn_confirm_room_action")
                ) {
                    Text(dialogUiData.confirmText)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = clearPendingAction,
                    modifier = Modifier.testTag("btn_cancel_room_action")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    changeNickTargetRoom?.let { targetRoom ->
        val targetAcctBare = targetRoom.accountJid.trim().substringBefore("/").lowercase()
        val targetAcct = remember(targetAcctBare, savedAccounts, currentAccount) {
            savedAccounts.find {
                it.jid.trim().substringBefore("/").lowercase().equals(targetAcctBare, ignoreCase = true)
            } ?: currentAccount
        }
        val initialNick = remember(targetRoom.jid, targetRoom.accountJid, targetRoom.myNickname, targetAcct.nickname, targetAcct.username) {
            targetRoom.myNickname.ifBlank {
                targetAcct.nickname.ifBlank { targetAcct.username }
            }
        }
        var nickInput by rememberSaveable(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(initialNick) }
        var nickErrorText by rememberSaveable(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingNick by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }
        val nickEmptyError = stringResource(R.string.room_change_nick_empty_error)
        val nickUpdatedToast = stringResource(R.string.room_change_nick_updated_toast)
        val nickFailedToast = stringResource(R.string.room_change_nick_failed_toast)
        ClayAlertDialog(
            onDismissRequest = { if (!isSavingNick) changeNickTargetRoom = null },
            title = {
                Text(
                    text = stringResource(R.string.room_change_nick_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = targetRoom.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = nickInput,
                        onValueChange = {
                            nickInput = it
                            if (nickErrorText != null && it.isNotBlank()) {
                                nickErrorText = null
                            }
                        },
                        enabled = !isSavingNick,
                        label = { Text(stringResource(R.string.room_change_nick_label)) },
                        placeholder = { Text(stringResource(R.string.room_change_nick_placeholder)) },
                        singleLine = true,
                        isError = nickErrorText != null,
                        supportingText = nickErrorText?.let { err ->
                            { Text(err) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_change_nick_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSavingNick,
                    onClick = {
                        val trimmed = nickInput.trim()
                        if (trimmed.isBlank()) {
                            nickErrorText = nickEmptyError
                            return@Button
                        }
                        if (trimmed.contains('/') || trimmed.any { it.isISOControl() }) {
                            nickErrorText = strings.nicknameInvalidError
                            return@Button
                        }
                        if (trimmed == targetRoom.myNickname.trim()) {
                            Toast.makeText(context, strings.nicknameUnchangedNotice, Toast.LENGTH_SHORT).show()
                            changeNickTargetRoom = null
                            return@Button
                        }
                        isSavingNick = true
                        nickErrorText = null
                        viewModel.updateRoomNickname(
                            roomJid = targetRoom.jid,
                            nickname = trimmed,
                            accountJid = targetRoom.accountJid.ifBlank { null },
                            onResultWithStatus = { result ->
                                isSavingNick = false
                                result.fold(
                                    onSuccess = { outcome ->
                                        val msg = if (outcome.appliedLive) nickUpdatedToast else strings.nicknameSavedOfflineNotice
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        changeNickTargetRoom = null
                                    },
                                    onFailure = { err ->
                                        val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                            ?: err.message?.takeIf { it.isNotBlank() }
                                            ?: nickFailedToast
                                        nickErrorText = errMsg
                                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        )
                    },
                    modifier = Modifier.testTag("btn_save_room_nick")
                ) {
                    if (isSavingNick) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(stringResource(R.string.room_change_nick_save))
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !isSavingNick,
                    onClick = { changeNickTargetRoom = null },
                    modifier = Modifier.testTag("btn_cancel_room_nick")
                ) {
                    Text(stringResource(R.string.room_change_nick_cancel))
                }
            }
        )
    }

    if (showOmemoSecurityDialog) {
        val rawTargetJid = omemoSecurityTargetJid ?: activeRoom?.jid ?: ""
        val targetJid = rawTargetJid.trim().substringBefore("/")
        val roomMatch = allRooms.find { it.jid.substringBefore("/").equals(targetJid, ignoreCase = true) }
        val targetName = roomMatch?.name ?: targetJid.substringBefore("@")
        val isGroup = roomMatch?.isGroupChat ?: isMucJid(targetJid)
        val targetAccountJid = omemoSecurityTargetAccountJid?.ifBlank { null }
            ?: activeRoom?.accountJid?.ifBlank { null }
            ?: roomMatch?.accountJid?.ifBlank { null }
        val isEnabled = if (targetJid.isNotBlank()) isOmemoActiveFor(targetJid, targetAccountJid) else false
        val autoTrust by viewModel.autoTrustOmemo.collectAsStateWithLifecycle()

        OmemoSecurityDialog(
            targetJid = targetJid,
            targetName = targetName,
            isGroupChat = isGroup,
            isOmemoEnabled = isEnabled,
            onToggleOmemo = { enabled ->
                if (targetJid.isNotBlank()) {
                    viewModel.setOmemoEnabledFor(targetJid, enabled, targetAccountJid)
                }
            },
            ownDeviceId = viewModel.getOwnOmemoDeviceId(targetAccountJid),
            ownFingerprint = viewModel.getOwnOmemoFingerprint(targetAccountJid),
            autoTrust = autoTrust,
            onToggleAutoTrust = { viewModel.setAutoTrustOmemo(it, targetAccountJid) },
            onGetFingerprints = { jid -> viewModel.getActiveFingerprints(jid, targetAccountJid) },
            onDismiss = {
                showOmemoSecurityDialog = false
                omemoSecurityTargetAccountJid = null
            }
        )
    }

    pendingOmemoBypass?.let {
        ClayAlertDialog(
            onDismissRequest = { viewModel.dismissOmemoBypassPrompt() },
            accentGlow = Color(0xFFF59E0B),
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = stringResource(R.string.omemo_warning_cd),
                    tint = Color(0xFFF59E0B)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.omemo_bypass_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(stringResource(R.string.omemo_err_unsupported))
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmSendWithoutEncryptionOnce() },
                    modifier = Modifier.testTag("btn_omemo_send_plaintext_once")
                ) {
                    Text(stringResource(R.string.omemo_bypass_send_plaintext))
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { viewModel.dismissOmemoBypassPrompt() },
                    modifier = Modifier.testTag("btn_omemo_cancel_send")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingOmemoTrust?.let { trustAction ->
        val cancelFocusRequester = remember { FocusRequester() }
        val skippedNullCount = remember(trustAction.devices) {
            trustAction.devices.count { it.fingerprint == null }
        }
        val hasAnyTrustable = remember(trustAction.devices) {
            trustAction.devices.any { it.fingerprint != null }
        }

        ClayAlertDialog(
            onDismissRequest = { viewModel.dismissOmemoTrustPrompt() },
            accentGlow = MaterialTheme.colorScheme.tertiary,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.omemo_trust_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = trustAction.targetJid,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.omemo_trust_verify_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    trustAction.devices.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.omemo_trust_device_id, item.device.deviceId),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val fpString = item.fingerprint?.toString()
                                if (fpString.isNullOrBlank()) {
                                    Text(
                                        text = stringResource(R.string.omemo_trust_fingerprint_unavailable),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Text(
                                        text = fpString.chunked(8).joinToString(" "),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (skippedNullCount > 0) {
                        Text(
                            text = stringResource(R.string.omemo_trust_skipped_null_fp, skippedNullCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                LaunchedEffect(trustAction.failedMessageId) {
                    androidx.compose.runtime.withFrameNanos { }
                    runCatching { cancelFocusRequester.requestFocus() }
                }
                Button(
                    onClick = { viewModel.dismissOmemoTrustPrompt() },
                    modifier = Modifier
                        .focusRequester(cancelFocusRequester)
                        .testTag("btn_omemo_trust_cancel")
                ) {
                    Text(stringResource(R.string.omemo_trust_cancel))
                }
            },
            dismissButton = {
                if (hasAnyTrustable) {
                    OutlinedButton(
                        onClick = { viewModel.confirmTrustOmemoDevicesAndRetry() },
                        modifier = Modifier.testTag("btn_omemo_trust_confirm_resend")
                    ) {
                        Text(stringResource(R.string.omemo_trust_confirm_and_resend))
                    }
                }
            }
        )
    }

    StoryComposerOverlay(viewModel = viewModel)
    PanggilanOverlay(viewModel = viewModel)
    }
}

@Composable
fun OmemoSecurityDialog(
    targetJid: String,
    targetName: String,
    isGroupChat: Boolean,
    isOmemoEnabled: Boolean,
    onToggleOmemo: (Boolean) -> Unit,
    ownDeviceId: Int?,
    ownFingerprint: String?,
    autoTrust: Boolean,
    onToggleAutoTrust: (Boolean) -> Unit,
    onGetFingerprints: suspend (String) -> Map<org.jivesoftware.smackx.omemo.internal.OmemoDevice, String>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var deviceFingerprints by remember { mutableStateOf<Map<org.jivesoftware.smackx.omemo.internal.OmemoDevice, String>?>(null) }
    var isLoadingDevices by remember { mutableStateOf(false) }
    var localOmemoEnabled by remember(isOmemoEnabled) { mutableStateOf(isOmemoEnabled) }

    LaunchedEffect(targetJid) {
        if (targetJid.isNotBlank()) {
            isLoadingDevices = true
            try {
                deviceFingerprints = onGetFingerprints(targetJid)
            } catch (_: Exception) {
                deviceFingerprints = emptyMap()
            } finally {
                isLoadingDevices = false
            }
        }
    }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (localOmemoEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = stringResource(R.string.omemo_title_xep),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isGroupChat) {
                            stringResource(R.string.omemo_dialog_room_prefix, targetName)
                        } else {
                            stringResource(R.string.omemo_dialog_contact_prefix, targetName)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Switch Status Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(
                            cornerRadius = 16.dp,
                            tintColor = if (localOmemoEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            elevation = 5.dp,
                            accentGlow = if (localOmemoEnabled) MaterialTheme.colorScheme.primary else null,
                            isSelected = localOmemoEnabled
                        ),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (localOmemoEnabled) {
                                    stringResource(R.string.omemo_switch_active)
                                } else {
                                    stringResource(R.string.omemo_switch_inactive)
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (localOmemoEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (localOmemoEnabled) {
                                    stringResource(R.string.omemo_switch_active_desc)
                                } else {
                                    stringResource(R.string.omemo_switch_inactive_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = localOmemoEnabled,
                            onCheckedChange = { newState ->
                                localOmemoEnabled = newState
                                onToggleOmemo(newState)
                            },
                            modifier = Modifier.testTag("switch_omemo_encryption")
                        )
                    }
                }

                // Own Identity Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.omemo_own_fingerprint_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.omemo_device_id_status,
                                ownDeviceId?.toString() ?: stringResource(R.string.omemo_active_ready)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val ownFpText = ownFingerprint?.chunked(8)?.joinToString(" ")
                            ?: stringResource(R.string.omemo_fp_installed_active_session)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = ownFpText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        if (!ownFingerprint.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText(
                                        context.getString(R.string.omemo_own_fingerprint_title),
                                        ownFingerprint
                                    )
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, context.getString(R.string.omemo_fp_copied_toast), Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.omemo_copy_own_fp), fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Contact/Room Devices Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.omemo_peer_devices_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (isLoadingDevices) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.omemo_checking_server_keys), style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            val devices = deviceFingerprints ?: emptyMap()
                            if (devices.isEmpty()) {
                                Text(
                                    text = if (localOmemoEnabled) {
                                        stringResource(R.string.omemo_peer_empty_enabled)
                                    } else {
                                        stringResource(R.string.omemo_peer_empty_disabled)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (localOmemoEnabled) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    devices.forEach { (device, fp) ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(8.dp)) {
                                                Text(
                                                    text = stringResource(R.string.omemo_trust_device_id, device.deviceId),
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(
                                                    text = fp.chunked(8).joinToString(" "),
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                                        fontSize = 10.sp
                                                    ),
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

                // OpenPGP & Info Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.omemo_compat_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.omemo_compat_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Auto-trust (BTBV) Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.omemo_btbv_title),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.omemo_btbv_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoTrust, onCheckedChange = onToggleAutoTrust)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(com.ndregil.inchat.ui.i18n.LocalAppStrings.current.close)
            }
        }
    )
}

@Composable
fun RoomOccupantsCapsBarHost(
    viewModel: XmppViewModel,
    onOccupantClick: (RoomOccupant) -> Unit,
    onOpenRosterClick: () -> Unit,
    onOpenRoomListClick: () -> Unit = {}
) {
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (!isImeVisible) {
        val occupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
        RoomOccupantsCapsBar(
            occupants = occupants,
            onOccupantClick = onOccupantClick,
            onOpenRosterClick = onOpenRosterClick,
            onOpenRoomListClick = onOpenRoomListClick
        )
    }
}

@Composable
fun RoomOccupantsCapsBar(
    occupants: List<RoomOccupant>,
    onOccupantClick: (RoomOccupant) -> Unit,
    onOpenRosterClick: () -> Unit,
    onOpenRoomListClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val uniqueOccupants = remember(occupants) {
        occupants.distinctBy { it.nickname.lowercase() }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(uniqueOccupants, key = { it.nickname.lowercase() }) { occupant ->
                    val presenceColor = when (occupant.presence) {
                        UserPresence.ONLINE -> OnlineGreen
                        UserPresence.CHAT -> androidx.compose.ui.graphics.Color(0xFF0D9488)
                        UserPresence.AWAY -> AwayAmber
                        UserPresence.XA -> androidx.compose.ui.graphics.Color(0xFFD97706)
                        UserPresence.DND -> DndRed
                        UserPresence.OFFLINE -> OfflineGray
                    }
                    val platformColor = getClientPlatformColor(occupant.clientCaps.platform)

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            0.8.dp,
                            platformColor.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOccupantClick(occupant) }
                            .testTag("quick_occupant_${occupant.nickname}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 1.dp, bottom = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Avatar with presence
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val avatarRequest = com.ndregil.inchat.ui.components.rememberAvatarImageRequest(occupant.avatarKey)
                                    if (avatarRequest != null) {
                                        coil.compose.AsyncImage(
                                            model = avatarRequest,
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Text(
                                            text = occupant.nickname.take(1).uppercase(Locale.getDefault()),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(presenceColor)
                                )
                            }

                            val chipFontSizeSp = (LocalThemePreferences.current.contactFontSizeSp - 2f).coerceAtLeast(10f)
                            Text(
                                text = occupant.nickname,
                                fontSize = chipFontSizeSp.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )

                            // Client icon (registered client logo or Computer/Mobile/Devices fallback)
                            ClientCapsIcon(
                                platform = occupant.clientCaps.platform,
                                clientCaps = occupant.clientCaps,
                                modifier = Modifier.size(13.dp),
                                tint = platformColor,
                                showFallbackForUnknown = true
                            )
                        }
                    }
                }
            }

            // Roster Button with Member Count Badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenRosterClick)
                    .testTag("btn_open_roster_caps_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = strings.openOccupantRosterDesc,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${occupants.size}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Room list icon button (keeps quick access to room list without the room name slider)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onOpenRoomListClick)
                    .testTag("btn_quick_add_room"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Forum,
                    contentDescription = strings.currentRoomListDesc,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun ChatInputBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onShareLocation: (Double, Double, String, String) -> Unit,
    onAttachPhoto: ((android.net.Uri, String, Long) -> Unit)? = null,
    onAttachMedia: ((android.net.Uri, String, Long, String?) -> Unit)? = null,
    onAttachClick: (() -> Unit)? = null,
    onCallClick: (String) -> Unit,
    whisperTarget: RoomOccupant?,
    senderNickname: String = "",
    replyingToMessage: XmppMessage? = null,
    inputFocusTrigger: Int = 0,
    focusResetKey: Any? = null,
    onCancelReply: () -> Unit = {},
    onSendVoice: ((java.io.File, Int) -> Unit)? = null,
    translationPreferences: com.ndregil.inchat.data.model.TranslationPreferences = com.ndregil.inchat.data.model.TranslationPreferences(),
    onUpdateTranslationPreferences: ((com.ndregil.inchat.data.model.TranslationPreferences) -> Unit)? = null,
    isUploadingFile: Boolean = false,
    isOmemoEnabled: Boolean = false,
    isOmemoSupportedByContact: Boolean? = null,
    onToggleOmemo: (() -> Unit)? = null,
    onOpenOmemoDetails: (() -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showEmojiKeyboard by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showTranslationMenu by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var currentAmpRatio by remember { mutableFloatStateOf(0f) }

    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var allowInputFocus by remember { mutableStateOf(false) }
    var pendingTapFocus by remember { mutableStateOf(false) }

    LaunchedEffect(focusResetKey) {
        allowInputFocus = false
        pendingTapFocus = false
        showEmojiKeyboard = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    LaunchedEffect(pendingTapFocus) {
        if (pendingTapFocus) {
            allowInputFocus = true
            androidx.compose.runtime.withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            runCatching { keyboardController?.show() }
            pendingTapFocus = false
        }
    }

    LaunchedEffect(replyingToMessage) {
        if (replyingToMessage != null) {
            showEmojiKeyboard = false
        }
    }

    LaunchedEffect(inputFocusTrigger) {
        if (inputFocusTrigger > 0) {
            showEmojiKeyboard = false
        }
    }

    var tfvState by remember {
        mutableStateOf(
            androidx.compose.ui.text.input.TextFieldValue(
                text = inputText,
                selection = androidx.compose.ui.text.TextRange(inputText.length)
            )
        )
    }

    LaunchedEffect(inputText) {
        if (inputText != tfvState.text) {
            tfvState = androidx.compose.ui.text.input.TextFieldValue(
                text = inputText,
                selection = androidx.compose.ui.text.TextRange(inputText.length)
            )
        }
    }

    val context = LocalContext.current
    var pendingCameraUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingVideoUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    var pendingVideoFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraMode by rememberSaveable { mutableStateOf("PHOTO") }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            val uri = pendingCameraUri
            if (uri != null) {
                val file = pendingCameraFilePath?.let { java.io.File(it) }
                val fileName = file?.name ?: "camera_photo_${System.currentTimeMillis()}.jpg"
                val fileSize = file?.length() ?: 0L
                if (onAttachMedia != null) {
                    onAttachMedia.invoke(uri, fileName, fileSize, "image/jpeg")
                } else {
                    onAttachPhoto?.invoke(uri, fileName, fileSize)
                }
                android.widget.Toast.makeText(context, strings.photoCapturedToast, android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingCameraFilePath?.let { path ->
                try {
                    java.io.File(path).delete()
                } catch (_: Exception) {
                }
            }
        }
        pendingCameraUri = null
        pendingCameraFilePath = null
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val file = pendingVideoFilePath?.let { java.io.File(it) }
        val uri = pendingVideoUri
        if (success && uri != null && file != null && file.exists() && file.length() > 0L) {
            val fileName = file.name
            val fileSize = file.length()
            if (onAttachMedia != null) {
                onAttachMedia.invoke(uri, fileName, fileSize, "video/mp4")
            } else {
                onAttachPhoto?.invoke(uri, fileName, fileSize)
            }
            android.widget.Toast.makeText(context, context.getString(R.string.video_recorded_toast), android.widget.Toast.LENGTH_SHORT).show()
        } else {
            pendingVideoFilePath?.let { path ->
                try {
                    java.io.File(path).delete()
                } catch (_: Exception) {
                }
            }
        }
        pendingVideoUri = null
        pendingVideoFilePath = null
    }

    val videoGalleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (onAttachMedia != null) {
                onAttachMedia.invoke(uri, "", 0L, null)
            } else {
                onAttachPhoto?.invoke(uri, "", 0L)
            }
        }
    }

    val sendPickedContact: (com.ndregil.inchat.ui.components.ContactAttachmentData?) -> Unit = { contact ->
        if (contact != null) {
            onSendMessage(com.ndregil.inchat.ui.components.ContactAttachmentHelper.formatContactMessage(contact))
        } else {
            android.widget.Toast.makeText(
                context,
                context.getString(R.string.contact_read_failed_toast),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { contactUri: Uri? ->
        contactUri?.let { uri ->
            val extracted = com.ndregil.inchat.ui.components.ContactAttachmentHelper.extractContactFromUri(context, uri)
            sendPickedContact(extracted)
        }
    }

    val fallbackPhonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val phoneUri = result.data?.data
            if (phoneUri != null) {
                val extracted = com.ndregil.inchat.ui.components.ContactAttachmentHelper.extractContactFromPhoneUri(context, phoneUri)
                sendPickedContact(extracted)
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            pickContactLauncher.launch(null)
        } else {
            try {
                fallbackPhonePickerLauncher.launch(
                    android.content.Intent(
                        android.content.Intent.ACTION_PICK,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                    )
                )
            } catch (_: Exception) {
                pickContactLauncher.launch(null)
            }
        }
    }

    val launchCameraCapture: () -> Unit = {
        try {
            val photoFile = java.io.File(context.cacheDir, "camera_photo_${System.currentTimeMillis()}.jpg")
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
            android.widget.Toast.makeText(context, "${strings.photoSaveFailedPrefix} ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val launchVideoCameraCapture: () -> Unit = {
        try {
            val videoFile = java.io.File(context.cacheDir, "camera_video_${System.currentTimeMillis()}.mp4")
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
            android.widget.Toast.makeText(context, "${context.getString(R.string.video_save_failed_prefix)} ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            if (pendingCameraMode == "VIDEO") {
                launchVideoCameraCapture()
            } else {
                launchCameraCapture()
            }
        } else {
            android.widget.Toast.makeText(context, strings.cameraPermissionRequiredToast, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    // Recording timer & amplitude polling
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                kotlinx.coroutines.delay(100)
                recordingSeconds = VoiceRecorderManager.getElapsedSeconds()
                currentAmpRatio = VoiceRecorderManager.getAmplitudeRatio()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                VoiceRecorderManager.cancelRecording()
            }
        }
    }

    // Permission launcher for Voice Recording
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val result = VoiceRecorderManager.startRecording(context)
            if (result.isSuccess) {
                isRecording = true
                showEmojiKeyboard = false
            } else {
                android.widget.Toast.makeText(context, "${strings.audioRecordFailedPrefix} ${result.exceptionOrNull()?.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            android.widget.Toast.makeText(context, strings.micPermissionRequiredToast, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column {
            if (isUploadingFile) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .testTag("file_upload_progress")
                )
            }
            // Reply Preview Header
            if (replyingToMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = strings.replyingDesc,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${strings.replyingTo} ${replyingToMessage.senderNickname.replace("@System", "").trim()}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (OmemoEncryptionManager.isOmemoDecryptFailedOrLegacyPlaceholder(
                                            replyingToMessage.messageType,
                                            replyingToMessage.body
                                        )
                                    ) {
                                        stringResource(R.string.omemo_decrypt_failed_placeholder)
                                    } else {
                                        replyingToMessage.body
                                            .replace(Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*"""), "")
                                            .replace(Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+"""), "")
                                            .trimStart()
                                            .ifBlank { replyingToMessage.body }
                                    },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = onCancelReply,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.cancelReply,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Outgoing Translation Active Badge Bar
            AnimatedVisibility(visible = translationPreferences.translateOutgoing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val activeLangName = com.ndregil.inchat.data.network.TranslationService.getLanguageName(translationPreferences.targetLanguageCode)
                    Surface(
                        onClick = { showTranslationMenu = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${strings.translateOutgoingLabel}: $activeLangName (${translationPreferences.targetLanguageCode.uppercase()})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            onUpdateTranslationPreferences?.invoke(translationPreferences.copy(translateOutgoing = false))
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.disableLabel,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // OMEMO Encryption Status Badge Bar (hanya tampil gembok tertutup jika kontak benar-benar punya perangkat OMEMO)
            AnimatedVisibility(visible = isOmemoEnabled) {
                val isSupported = isOmemoSupportedByContact == true
                val isUnsupported = isOmemoSupportedByContact == false
                val warningColor = Color(0xFFF59E0B)
                val badgeBg = when {
                    isUnsupported -> warningColor.copy(alpha = 0.16f)
                    isSupported -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                }
                val badgeBorder = when {
                    isUnsupported -> warningColor.copy(alpha = 0.75f)
                    isSupported -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                }
                val iconTint = when {
                    isUnsupported -> warningColor
                    isSupported -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        onClick = { onOpenOmemoDetails?.invoke() },
                        shape = RoundedCornerShape(12.dp),
                        color = badgeBg,
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, badgeBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSupported) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isUnsupported -> stringResource(R.string.omemo_badge_unsupported)
                                    isSupported -> stringResource(R.string.omemo_badge_active)
                                    else -> stringResource(R.string.omemo_badge_checking)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnsupported) Color(0xFFB45309) else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isUnsupported) Icons.Default.Warning else Icons.Default.Info,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onToggleOmemo?.invoke() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.disableLabel,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Main Input Row or Recording Active Row
            if (isRecording) {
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
                            onSendVoice?.invoke(file, duration)
                        } else {
                            android.widget.Toast.makeText(context, strings.voiceRecordingTooShort, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val capsuleInteractionSource = remember { MutableInteractionSource() }
                    val focusInputField = {
                        showEmojiKeyboard = false
                        allowInputFocus = true
                        pendingTapFocus = true
                    }
                    // Optimized Form Box Capsule (Semi-3D Frosted Glass Pill)
                    val isInputDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .animateContentSize()
                            .semi3dGlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                isDark = isInputDark,
                                tintColor = MaterialTheme.colorScheme.surfaceVariant,
                                elevation = 6.dp,
                                borderWidth = 1.dp,
                                surfaceAlpha = if (isInputDark) 0.68f else 0.84f,
                                accentGlow = if (whisperTarget != null) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary,
                                isSelected = whisperTarget != null
                            )
                            .clickable(
                                interactionSource = capsuleInteractionSource,
                                indication = null
                            ) {
                                focusInputField()
                            },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Emoji button
                            IconButton(
                                onClick = {
                                    if (!showEmojiKeyboard) {
                                        allowInputFocus = false
                                        focusManager.clearFocus(force = true)
                                        keyboardController?.hide()
                                    }
                                    showEmojiKeyboard = !showEmojiKeyboard
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("btn_toggle_emoji")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEmotions,
                                    contentDescription = stringResource(R.string.cd_emoji),
                                    tint = if (showEmojiKeyboard) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            // 2. Text Input
                            val inputFontSizeSp = LocalThemePreferences.current.messageFontSizeSp
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            awaitFirstDown(
                                                requireUnconsumed = false,
                                                pass = PointerEventPass.Initial
                                            )
                                            showEmojiKeyboard = false
                                            allowInputFocus = true
                                        }
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = when {
                                            whisperTarget != null -> "${strings.whisperTargetTo} @${whisperTarget.nickname}..."
                                            senderNickname.isNotBlank() -> String.format(strings.sendFromNicknameFormat, senderNickname)
                                            else -> strings.writeMessagePlaceholder
                                        },
                                        fontSize = inputFontSizeSp.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (whisperTarget != null) {
                                            if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                                                Color(0xFFC084FC)
                                            } else {
                                                Color(0xFF7C3AED)
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        }
                                    )
                                }

                                BasicTextField(
                                    value = tfvState,
                                    onValueChange = { newVal ->
                                        tfvState = newVal
                                        if (newVal.text != inputText) {
                                            onInputChange(newVal.text)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusProperties { canFocus = allowInputFocus }
                                        .focusRequester(focusRequester)
                                        .testTag("chat_input_field"),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = inputFontSizeSp.sp,
                                        lineHeight = (inputFontSizeSp * 1.35f).sp
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    minLines = 1,
                                    maxLines = 6
                                )
                            }

                            // 3. Compact Action Row
                            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    // Tombol Terjemahan Outgoing
                                    IconButton(
                                        onClick = { showTranslationMenu = true },
                                        modifier = Modifier
                                            .size(width = 30.dp, height = 44.dp)
                                            .testTag("btn_translate_input")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Translate,
                                            contentDescription = strings.translationLanguageOptionsDesc,
                                            tint = if (translationPreferences.translateOutgoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    if (inputText.isBlank()) {
                                        // Lampiran (ditampilkan saat input kosong; saat mengetik hanya tombol translate)
                                        Box {
                                            IconButton(
                                                onClick = { showAttachMenu = true },
                                                modifier = Modifier
                                                    .size(width = 30.dp, height = 44.dp)
                                                    .testTag("btn_attach")
                                            ) {
                                                Icon(
                                                    Icons.Default.AttachFile,
                                                    contentDescription = stringResource(R.string.cd_attach_file_or_photo),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = showAttachMenu,
                                                onDismissRequest = { showAttachMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.menu_pick_file_or_image)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_file"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        onAttachClick?.invoke()
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.choose_video_gallery)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_video_gallery"),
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
                                                    modifier = Modifier.testTag("menu_attach_camera"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        pendingCameraMode = "PHOTO"
                                                        val granted = ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.CAMERA
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                        if (granted) {
                                                            launchCameraCapture()
                                                        } else {
                                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                        }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.record_video_camera)) },
                                                    leadingIcon = {
                                                        Icon(Icons.Default.Videocam, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    },
                                                    modifier = Modifier.testTag("menu_attach_video_camera"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        pendingCameraMode = "VIDEO"
                                                        val granted = ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.CAMERA
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                        if (granted) {
                                                            launchVideoCameraCapture()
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
                                                    modifier = Modifier.testTag("menu_attach_contact"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        val granted = ContextCompat.checkSelfPermission(
                                                            context,
                                                            Manifest.permission.READ_CONTACTS
                                                        ) == PackageManager.PERMISSION_GRANTED
                                                        if (granted) {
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
                                                    modifier = Modifier.testTag("menu_attach_location"),
                                                    onClick = {
                                                        showAttachMenu = false
                                                        showEmojiKeyboard = false
                                                        showLocationDialog = true
                                                    }
                                                )
                                            }
                                        }

                                        // Tombol Suara (Mic)
                                        IconButton(
                                            onClick = {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            },
                                            modifier = Modifier
                                                .size(width = 30.dp, height = 44.dp)
                                                .testTag("btn_voice")
                                        ) {
                                            Icon(
                                                Icons.Default.Mic,
                                                contentDescription = stringResource(R.string.cd_record_voice),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dropdown Menu Pilihan Bahasa Terjemahan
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
                                            onUpdateTranslationPreferences?.invoke(
                                                translationPreferences.copy(
                                                    translateOutgoing = isChecked
                                                )
                                            )
                                        },
                                        modifier = Modifier.scale(0.85f)
                                    )
                                }
                            },
                            onClick = { }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        Text(
                            text = strings.chooseOutgoingTranslationLang,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )

                        com.ndregil.inchat.data.network.TranslationService.SUPPORTED_LANGUAGES.forEach { lang ->
                            val isSelected = lang.code.equals(translationPreferences.targetLanguageCode, ignoreCase = true)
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
                                    onUpdateTranslationPreferences?.invoke(
                                        translationPreferences.copy(
                                            translateOutgoing = true,
                                            targetLanguageCode = lang.code
                                        )
                                    )
                                    showTranslationMenu = false
                                }
                            )
                        }
                    }

                    if (inputText.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        // Floating Send Button
                        Box(
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    val textToSend = tfvState.text
                                    if (textToSend.isNotBlank()) {
                                        tfvState = androidx.compose.ui.text.input.TextFieldValue("")
                                        onInputChange("")
                                        onSendMessage(textToSend)
                                        showEmojiKeyboard = false
                                    }
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("btn_send_message"),
                                shape = CircleShape,
                                containerColor = if (whisperTarget != null) Color(0xFF7C3AED) else MaterialTheme.colorScheme.primary,
                                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.send,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showEmojiKeyboard) {
                com.ndregil.inchat.ui.components.EmojiKeyboard(
                    onEmojiSelected = { emoji ->
                        val text = tfvState.text
                        val selStart = tfvState.selection.min.coerceIn(0, text.length)
                        val selEnd = tfvState.selection.max.coerceIn(0, text.length)
                        val newText = text.substring(0, selStart) + emoji + text.substring(selEnd)
                        val newCursor = selStart + emoji.length
                        tfvState = TextFieldValue(
                            text = newText,
                            selection = TextRange(newCursor)
                        )
                        onInputChange(newText)
                    }
                )
            }

            if (showLocationDialog) {
                com.ndregil.inchat.ui.components.InteractiveMapPickerDialog(
                    onDismiss = { showLocationDialog = false },
                    onShareLocation = { lat, lng, label, desc ->
                        onShareLocation(lat, lng, label, desc)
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
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_rec")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cancel / Delete Trash Button (48.dp touch target, 38.dp visual circle)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onCancel)
                .testTag("btn_cancel_voice"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = strings.cancelRecordingDesc,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Recording Visualizer Capsule
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Pulsing Red Dot
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = alphaAnim))
                    )

                    // Timer Text
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", recordingSeconds / 60, recordingSeconds % 60),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Audio Equalizer Visualizer Bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    val baseBars = listOf(0.4f, 0.7f, 0.5f, 0.9f, 0.6f, 0.8f, 0.4f, 0.7f)
                    baseBars.forEach { base ->
                        val dynamicWeight = (base * 0.4f + amplitudeRatio * 0.6f).coerceIn(0.2f, 1f)
                        val barHeight = (18 * dynamicWeight).dp
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }

        // Send Voice Button (48.dp touch target, 38.dp visual circle)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onSend)
                .testTag("btn_send_voice"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = strings.sendVoiceMessageDesc,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

internal fun resolveProfileLookupTargets(
    occupantJid: String,
    occupantFullJid: String,
    roomJid: String,
    nickname: String,
    isMe: Boolean,
    ownAccountJid: String = ""
): List<String> {
    val roomBare = roomJid.trim().substringBefore("/").lowercase()
    val targets = LinkedHashSet<String>()

    fun addIfValid(candidate: String) {
        val clean = candidate.trim()
        if (clean.isNotBlank() && clean.contains("@")) {
            targets.add(clean)
        }
    }

    if (isMe) {
        val ownBare = ownAccountJid.trim().substringBefore("/")
        if (ownBare.contains("@")) {
            addIfValid(ownBare)
        }
    }

    val cleanOccJid = occupantJid.trim()
    val occBare = cleanOccJid.substringBefore("/").lowercase()
    if (cleanOccJid.contains("@") && occBare != roomBare) {
        addIfValid(cleanOccJid.substringBefore("/"))
        if (cleanOccJid.contains("/")) addIfValid(cleanOccJid)
    }

    addIfValid(occupantFullJid)
    if (roomBare.contains("@") && nickname.isNotBlank()) {
        addIfValid("$roomBare/${nickname.trim()}")
    }
    return targets.toList()
}

private fun isMucJid(jid: String): Boolean {
    val domain = jid.substringAfter("@", "")
    return domain.contains("conference", true) || 
           domain.contains("muc.", true) || 
           domain.contains("chat.", true) ||
           domain.contains("rooms.", true)
}

@Composable
fun OccupantActionDialog(
    occupant: RoomOccupant,
    roomJid: String,
    onDismiss: () -> Unit,
    onMention: () -> Unit,
    onWhisper: () -> Unit,
    onQueryVersion: () -> Unit,
    onViewProfile: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarRequest = com.ndregil.inchat.ui.components.rememberAvatarImageRequest(occupant.avatarKey)
                    if (avatarRequest != null) {
                        coil.compose.AsyncImage(
                            model = avatarRequest,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = occupant.nickname.take(1).uppercase(Locale.getDefault()),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = occupant.nickname, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(text = occupant.jid.ifBlank { strings.roomMemberFallback }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), modifier = Modifier.padding(bottom = 4.dp))
                
                DropdownMenuItem(
                    text = { Text("${strings.mentionPrefix} (@${occupant.nickname})") },
                    leadingIcon = { Icon(Icons.Default.AlternateEmail, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onMention(); onDismiss() }
                )
                DropdownMenuItem(
                    text = { Text(strings.sendPrivateWhisperMenu) },
                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onWhisper(); onDismiss() }
                )
                DropdownMenuItem(
                    text = { Text(strings.checkClientVersionMenu) },
                    leadingIcon = { Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onQueryVersion(); onDismiss() }
                )
                DropdownMenuItem(
                    text = { Text(strings.viewMemberProfileMenu) },
                    leadingIcon = { Icon(Icons.Default.Person, null, tint = MaterialTheme.colorScheme.primary) },
                    onClick = { onViewProfile(); onDismiss() }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close)
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
private fun ChatAutoScrollEffect(
    listState: androidx.compose.foundation.lazy.LazyListState,
    conversationKey: String,
    messages: List<XmppMessage>,
    bottomAnchorIndex: Int,
    isActivelyViewed: Boolean = false,
    unreadCount: Int = 0,
    onMarkRead: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    var hasPerformedInitialScroll by remember(conversationKey) { mutableStateOf(false) }
    var previousLastMsgId by remember(conversationKey) { mutableStateOf<String?>(null) }
    var wasPinnedToBottom by remember(conversationKey) { mutableStateOf(true) }

    val isCurrentlyAtOrNearBottom by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems == 0) true
            else if (!listState.canScrollForward) true
            else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                lastVisible != null && lastVisible.index >= (totalItems - 2)
            }
        }
    }

    // Track whether user stays pinned to the bottom only after scroll/drag gestures settle
    LaunchedEffect(listState, conversationKey) {
        androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (!scrolling && hasPerformedInitialScroll) {
                    wasPinnedToBottom = isCurrentlyAtOrNearBottom
                }
            }
    }

    val lastMsg = messages.lastOrNull()
    val lastMsgId = lastMsg?.id
    val isLastMsgMine = lastMsg?.isMine == true

    LaunchedEffect(isActivelyViewed, conversationKey, isCurrentlyAtOrNearBottom, lastMsgId, unreadCount) {
        if (isActivelyViewed && isCurrentlyAtOrNearBottom && (unreadCount > 0 || lastMsgId != null)) {
            onMarkRead?.invoke()
        }
    }

    // Scroll on initial conversation load and on genuinely new tail messages
    LaunchedEffect(conversationKey, lastMsgId, messages.size) {
        if (messages.isEmpty()) return@LaunchedEffect

        if (!hasPerformedInitialScroll) {
            androidx.compose.runtime.withFrameNanos { }
            try {
                val safeInitialIdx = bottomAnchorIndex.coerceAtMost(
                    (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                )
                listState.scrollToItem(safeInitialIdx)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                val safeIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                runCatching {
                    if (safeIdx > 0) listState.scrollToItem(safeIdx)
                }
            }
            previousLastMsgId = lastMsgId
            hasPerformedInitialScroll = true
            wasPinnedToBottom = true
            return@LaunchedEffect
        }

        val tailChanged = lastMsgId != null && lastMsgId != previousLastMsgId
        if (tailChanged) {
            val shouldAutoScroll = isLastMsgMine || wasPinnedToBottom || isCurrentlyAtOrNearBottom
            previousLastMsgId = lastMsgId
            if (shouldAutoScroll) {
                androidx.compose.runtime.withFrameNanos { }
                val targetIdx = bottomAnchorIndex.coerceAtMost(
                    (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                )
                try {
                    listState.animateScrollToItem(targetIdx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val fallbackIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    runCatching { listState.scrollToItem(fallbackIdx) }
                }
                wasPinnedToBottom = true
            }
        }
    }

    // Keep pinned to bottom when soft keyboard opens or bottom item height expands (e.g. image previews)
    val lastVisibleItemSize by remember(listState) {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.size ?: 0
        }
    }
    LaunchedEffect(imeBottomPx, lastVisibleItemSize) {
        if (hasPerformedInitialScroll && messages.isNotEmpty() && wasPinnedToBottom && !listState.isScrollInProgress) {
            if (listState.canScrollForward) {
                try {
                    val safeIdx = bottomAnchorIndex.coerceAtMost(
                        (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    )
                    listState.scrollToItem(safeIdx)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {}
            }
        }
    }
}

@Composable
fun ScrollNavigationButtons(
    listState: androidx.compose.foundation.lazy.LazyListState,
    totalMessagesCount: Int,
    modifier: Modifier = Modifier
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    var isDragging by remember(listState) { mutableStateOf(false) }
    var isManualScrollSession by remember(listState) { mutableStateOf(false) }
    var showScrollButtons by remember(listState) { mutableStateOf(false) }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.DragInteraction.Start -> {
                    isDragging = true
                    isManualScrollSession = true
                    showScrollButtons = true
                }
                is androidx.compose.foundation.interaction.DragInteraction.Stop,
                is androidx.compose.foundation.interaction.DragInteraction.Cancel -> {
                    isDragging = false
                }
            }
        }
    }

    LaunchedEffect(listState, isDragging, isManualScrollSession) {
        if (!isManualScrollSession) {
            showScrollButtons = false
            return@LaunchedEffect
        }
        if (isDragging) {
            showScrollButtons = true
            return@LaunchedEffect
        }
        // Keep visible while manual fling momentum finishes
        if (listState.isScrollInProgress) {
            androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }
                .collect { scrolling ->
                    if (!scrolling) {
                        kotlinx.coroutines.delay(1800L)
                        showScrollButtons = false
                        isManualScrollSession = false
                    }
                }
        } else {
            kotlinx.coroutines.delay(1800L)
            showScrollButtons = false
            isManualScrollSession = false
        }
    }

    val showScrollToBottom by remember(listState, totalMessagesCount, showScrollButtons) {
        derivedStateOf {
            showScrollButtons && totalMessagesCount > 0 && listState.canScrollForward
        }
    }
    val showScrollToTop by remember(listState, totalMessagesCount, showScrollButtons) {
        derivedStateOf {
            showScrollButtons && totalMessagesCount > 0 && listState.canScrollBackward
        }
    }

    AnimatedVisibility(
        visible = showScrollToTop || showScrollToBottom,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showScrollToTop) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            isManualScrollSession = false
                            showScrollButtons = false
                            coroutineScope.launch {
                                try {
                                    listState.animateScrollToItem(0)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    runCatching { listState.scrollToItem(0) }
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_scroll_top")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = strings.scrollToTopDesc,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (showScrollToBottom) {
                Box(
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingActionButton(
                        onClick = {
                            isManualScrollSession = false
                            showScrollButtons = false
                            coroutineScope.launch {
                                val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                try {
                                    listState.animateScrollToItem(lastIndex)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    val fallbackIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                    runCatching { listState.scrollToItem(fallbackIdx) }
                                }
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("btn_scroll_bottom")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = strings.scrollToBottomDesc,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

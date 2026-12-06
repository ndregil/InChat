package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.ThemePreferences
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.AttachmentSendDialog
import com.ndregil.inchat.ui.components.ClientCapsBadge
import com.ndregil.inchat.ui.components.ClientCapsDialog
import com.ndregil.inchat.ui.components.ClientCapsIcon
import com.ndregil.inchat.ui.components.PendingAttachment
import com.ndregil.inchat.ui.components.resolvePendingAttachment
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.LocalThemePreferences
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import java.util.Locale
import kotlinx.coroutines.launch

private data class ContactPresenceCounts(
    val online: Int = 0,
    val away: Int = 0,
    val dnd: Int = 0,
    val offline: Int = 0
)

private fun parseHexColorOrDefault(hex: String, fallback: Color): Color {
    return runCatching { Color(android.graphics.Color.parseColor(hex)) }
        .getOrDefault(fallback)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RosterContactsScreen(
    viewModel: XmppViewModel,
    onStartDirectChat: ((jid: String, name: String) -> Unit)? = null,
    onRoomClick: ((String) -> Unit)? = null,
    themePrefs: ThemePreferences = ThemePreferences(),
    onOpenDrawer: (() -> Unit)? = null,
    initialSubTab: Int = 1,
    subTabRequestToken: Int = 0,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val pagerState = rememberPagerState(initialPage = initialSubTab.coerceIn(0, 2)) { 3 }
    LaunchedEffect(subTabRequestToken) {
        if (subTabRequestToken > 0) pagerState.animateScrollToPage(initialSubTab.coerceIn(0, 2))
    }
    val selectedSubTab = pagerState.currentPage
    val contacts by viewModel.rosterContacts.collectAsStateWithLifecycle()
    val isRosterLoading by viewModel.isRosterLoading.collectAsStateWithLifecycle()
    val isAddingContact by viewModel.isAddingContact.collectAsStateWithLifecycle()
    val addContactError by viewModel.addContactError.collectAsStateWithLifecycle()
    val avatarRevision by viewModel.avatarRevision.collectAsStateWithLifecycle()
    val currentAccount by viewModel.currentAccount.collectAsStateWithLifecycle()
    val myPresence by viewModel.myPresence.collectAsStateWithLifecycle()
    val myStatusMessage by viewModel.myStatusMessage.collectAsStateWithLifecycle()
    val savedRooms by viewModel.savedRooms.collectAsStateWithLifecycle()
    val isSyncingBookmarks by viewModel.isSyncingBookmarks.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val isPublishingStory by viewModel.isPublishingStory.collectAsStateWithLifecycle()
    val storyPublishError by viewModel.storyPublishError.collectAsStateWithLifecycle()
    val myAvatar by viewModel.myAvatar.collectAsStateWithLifecycle()

    val context = LocalContext.current

    LaunchedEffect(storyPublishError) {
        val err = storyPublishError
        if (!err.isNullOrBlank()) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearStoryPublishError()
        }
    }
    var selectedFileTargetJid by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingContactAttachment by remember { mutableStateOf<PendingAttachment?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetJid = selectedFileTargetJid
        if (uri != null && !targetJid.isNullOrBlank()) {
            pendingContactAttachment = resolvePendingAttachment(
                context = context,
                uri = uri,
                targetJid = targetJid
            )
        } else {
            selectedFileTargetJid = null
        }
    }

    var isSearchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, ONLINE, OFFLINE
    var showAddDialog by remember { mutableStateOf(false) }
    var contactToRename by remember { mutableStateOf<RosterContact?>(null) }
    var contactToDelete by remember { mutableStateOf<RosterContact?>(null) }
    var selectedCapsContact by remember { mutableStateOf<RosterContact?>(null) }

    val presenceCounts = remember(contacts) {
        var online = 0
        var away = 0
        var dnd = 0
        var offline = 0
        contacts.forEach { contact ->
            when (contact.presence) {
                UserPresence.ONLINE, UserPresence.CHAT -> online++
                UserPresence.AWAY, UserPresence.XA -> away++
                UserPresence.DND -> dnd++
                UserPresence.OFFLINE -> offline++
            }
        }
        ContactPresenceCounts(online = online, away = away, dnd = dnd, offline = offline)
    }

    // Filter contacts based on search and granular presence status
    val filteredContacts = remember(contacts, searchQuery, selectedFilter) {
        contacts.filter { contact ->
            val matchesQuery = searchQuery.isBlank() ||
                contact.name.contains(searchQuery, ignoreCase = true) ||
                contact.jid.contains(searchQuery, ignoreCase = true) ||
                contact.groups.any { it.contains(searchQuery, ignoreCase = true) }

            val matchesFilter = when (selectedFilter) {
                "ONLINE" -> contact.presence == UserPresence.ONLINE || contact.presence == UserPresence.CHAT
                "AWAY" -> contact.presence == UserPresence.AWAY || contact.presence == UserPresence.XA
                "DND" -> contact.presence == UserPresence.DND
                "OFFLINE" -> contact.presence == UserPresence.OFFLINE
                else -> true
            }

            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                CompactTopBar(
                    navigationIcon = {
                        if (onOpenDrawer != null) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("btn_open_drawer_roster")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = strings.menuDesc,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    title = {
                        if (isSearchVisible && selectedSubTab == 1) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 14.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = strings.searchContacts,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            searchQuery = ""
                                            isSearchVisible = false
                                        },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = strings.close,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = when (selectedSubTab) {
                                    0 -> strings.storiesTab
                                    1 -> strings.contactsTab
                                    else -> strings.groupsTab
                                },
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        when (selectedSubTab) {
                            0 -> {
                                // Stories tab actions
                                if (isPublishingStory) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(end = 12.dp)
                                            .size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            1 -> {
                                IconButton(
                                    onClick = {
                                        viewModel.clearAddContactError()
                                        showAddDialog = true
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("top_add_contact_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = strings.addContact,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { isSearchVisible = !isSearchVisible },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = strings.searchContacts,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.refreshRoster() },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("refresh_roster_button")
                                ) {
                                    if (isRosterLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(19.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = strings.refreshRoster,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            2 -> {
                                IconButton(
                                    onClick = { viewModel.syncBookmarks() },
                                    enabled = !isSyncingBookmarks,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("btn_sync_bookmarks_roster")
                                ) {
                                    if (isSyncingBookmarks) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(19.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = strings.syncBookmarks,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
                TabRow(
                    selectedTabIndex = selectedSubTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                        modifier = Modifier.height(38.dp),
                        text = {
                            val unseenCount = remember(stories, currentAccount.jid) {
                                stories.filter { !it.isMine && !it.senderJid.equals(currentAccount.jid, ignoreCase = true) && !it.isViewed }
                                    .map { it.senderJid }
                                    .distinct()
                                    .size
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.storiesTab)
                                if (unseenCount > 0) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                        modifier = Modifier.height(38.dp),
                        text = { Text(strings.contactsTab) }
                    )
                    Tab(
                        selected = selectedSubTab == 2,
                        onClick = { scope.launch { pagerState.animateScrollToPage(2) } },
                        modifier = Modifier.height(38.dp),
                        text = { Text(strings.groupsTab) }
                    )
                }
            }
        },
        floatingActionButton = {
            when (selectedSubTab) {
                0 -> {
                    // Stories tab handles creation directly inside content card
                }
                1 -> {
                    FloatingActionButton(
                        onClick = {
                            viewModel.clearAddContactError()
                            showAddDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_contact_fab")
                    ) {
                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = strings.addContact)
                    }
                }
                2 -> {
                    FloatingActionButton(
                        onClick = { viewModel.isJoinCreateDialogOpen.value = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_room_fab_roster")
                    ) {
                        Icon(imageVector = Icons.Default.GroupAdd, contentDescription = strings.joinOrCreateRoom)
                    }
                }
            }
        }
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            when (page) {
                0 -> {
                    // Stories / Status Tab Content (WhatsApp-style)
                    StoriesTabContent(
                        stories = stories,
                        contacts = contacts,
                        myAvatar = myAvatar,
                        myNickname = currentAccount.nickname.ifBlank { currentAccount.jid.substringBefore("@") },
                        myJid = currentAccount.jid,
                        onPublishStory = { text, mediaUri, bgColor ->
                            viewModel.publishStory(text, mediaUri, bgColor)
                        },
                        onDeleteStory = { storyId ->
                            viewModel.deleteStory(storyId)
                        },
                        onMarkViewed = { storyId ->
                            viewModel.markStoryViewed(storyId)
                        },
                        onStartDirectChat = onStartDirectChat,
                        onOpenTextComposer = { viewModel.openTextStoryComposer() },
                        onOpenMediaComposer = { uri -> viewModel.openMediaStoryComposer(uri) },
                        isPublishing = isPublishingStory,
                        paddingValues = paddingValues
                    )
                }
                1 -> {
                    // Kontak Tab Content
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                            .padding(horizontal = 10.dp)
                    ) {
                        val avatarPickerLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.GetContent()
                        ) { uri: Uri? ->
                            uri?.let { viewModel.updateAvatar(it) }
                        }

                        // User Presence Status & Broadcast Card
                        UserPresenceControlCard(
                            currentPresence = myPresence,
                            statusMessage = myStatusMessage,
                            currentAccount = currentAccount,
                            myAvatar = myAvatar,
                            onUpdateAvatarClick = { avatarPickerLauncher.launch("image/*") },
                            onPresenceChange = { newPresence, newStatusMsg ->
                                viewModel.updateMyPresence(newPresence, newStatusMsg)
                            },
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Granular Presence Filter Chips
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedFilter == "ALL",
                                    onClick = { selectedFilter = "ALL" },
                                    label = { Text("${strings.allRooms} (${contacts.size})") },
                                    modifier = Modifier.testTag("filter_all_contacts")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedFilter == "ONLINE",
                                    onClick = { selectedFilter = "ONLINE" },
                                    label = { Text("${strings.presenceOnline} (${presenceCounts.online})") },
                                    modifier = Modifier.testTag("filter_online_contacts")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedFilter == "AWAY",
                                    onClick = { selectedFilter = "AWAY" },
                                    label = { Text("${strings.presenceAway} (${presenceCounts.away})") },
                                    modifier = Modifier.testTag("filter_away_contacts")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedFilter == "DND",
                                    onClick = { selectedFilter = "DND" },
                                    label = { Text("${strings.presenceDnd} (${presenceCounts.dnd})") },
                                    modifier = Modifier.testTag("filter_dnd_contacts")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedFilter == "OFFLINE",
                                    onClick = { selectedFilter = "OFFLINE" },
                                    label = { Text("${strings.presenceOffline} (${presenceCounts.offline})") },
                                    modifier = Modifier.testTag("filter_offline_contacts")
                                )
                            }
                        }

                        // Contact List or Empty State
                        if (filteredContacts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = if (searchQuery.isNotBlank()) strings.contactNotFound else strings.noContactsYet,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (searchQuery.isNotBlank()) strings.tryAnotherKeyword else strings.noContactsDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    if (searchQuery.isBlank()) {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(
                                            onClick = {
                                                viewModel.clearAddContactError()
                                                showAddDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(strings.addContact)
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f)
                                    .testTag("roster_contact_list")
                            ) {
                                items(filteredContacts, key = { it.jid }) { contact ->
                                    RosterContactListItem(
                                        contact = contact,
                                        onChatClick = {
                                            if (onStartDirectChat != null) {
                                                onStartDirectChat(contact.jid, contact.displayName)
                                            } else {
                                                viewModel.startDirectChat(contact.jid, contact.displayName)
                                            }
                                        },
                                        onRenameClick = { contactToRename = contact },
                                        onDeleteClick = { contactToDelete = contact },
                                        onCapsClick = { selectedCapsContact = contact },
                                        onCallClick = { viewModel.initiate1on1Call(contact.jid, contact.displayName, "Audio") },
                                        onVideoCallClick = { viewModel.initiate1on1Call(contact.jid, contact.displayName, "Video") },
                                        onSendFileClick = {
                                            selectedFileTargetJid = contact.jid
                                            filePickerLauncher.launch(arrayOf("*/*"))
                                        },
                                        onResendSubscribeClick = { viewModel.resendSubscriptionRequest(contact.jid) },
                                        themePrefs = themePrefs
                                    )
                                }
                            }
                        }
                    }
                }
                2 -> {
                    // Grup Chat (Room Favorit) Tab Content
                    SavedRoomsInternalContent(
                        savedRooms = savedRooms,
                        onSelectRoom = { jid -> onRoomClick?.invoke(jid) },
                        onRemoveBookmark = { jid -> viewModel.removeSavedRoom(jid) },
                        avatarRevision = avatarRevision,
                        getRoomAvatar = { jid -> viewModel.getRoomAvatar(jid) },
                        onUpdateRoomColor = { jid, color -> viewModel.updateRoomColor(jid, color) },
                        onToggleAutoJoin = { jid, autoJoin -> viewModel.updateRoomAutoJoin(jid, autoJoin) },
                        themePrefs = themePrefs,
                        paddingValues = paddingValues
                    )
                }
            }
        }
    }

    // Client Caps Inspector Dialog
    selectedCapsContact?.let { contact ->
        ClientCapsDialog(
            clientCaps = contact.clientCaps,
            userName = "${contact.displayName} (${contact.jid})",
            targetJid = contact.jid,
            onQuerySoftwareVersion = { jid, callback -> viewModel.querySoftwareVersion(jid, callback) },
            onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, callback -> viewModel.querySoftwareVersion(jid, forceRefresh, callback) },
            onDismiss = { selectedCapsContact = null }
        )
    }

    // Add Contact Dialog
    if (showAddDialog) {
        val myDomain = currentAccount.domain.ifBlank {
            currentAccount.jid.substringAfter("@", "")
        }
        AddContactDialog(
            myDomain = myDomain,
            isLoading = isAddingContact,
            externalError = addContactError,
            onClearExternalError = { viewModel.clearAddContactError() },
            onDismiss = {
                if (!isAddingContact) {
                    viewModel.clearAddContactError()
                    showAddDialog = false
                }
            },
            onConfirm = { jid, name, group ->
                viewModel.addRosterContact(jid, name, group) {
                    showAddDialog = false
                }
            }
        )
    }

    // Rename Contact Dialog
    contactToRename?.let { contact ->
        RenameContactDialog(
            currentContact = contact,
            onDismiss = { contactToRename = null },
            onConfirm = { newName ->
                viewModel.renameRosterContact(contact.jid, newName)
                contactToRename = null
            }
        )
    }

    // Delete Confirmation Dialog
    contactToDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = { contactToDelete = null },
            title = { Text(strings.deleteContactTitle) },
            text = { Text("${strings.deleteContactConfirmLead}\n\n${contact.displayName} (${contact.jid})") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeRosterContact(contact.jid)
                        contactToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_contact_button")
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { contactToDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingContactAttachment?.let { pending ->
        AttachmentSendDialog(
            attachment = pending,
            onDismiss = {
                pendingContactAttachment = null
                selectedFileTargetJid = null
            },
            onConfirm = { description ->
                val targetJid = pending.targetJid ?: selectedFileTargetJid
                if (!targetJid.isNullOrBlank()) {
                    viewModel.sendFileToContact(
                        targetJid = targetJid,
                        uri = pending.uri,
                        fileName = pending.fileName,
                        fileSize = pending.fileSize,
                        mimeType = pending.mimeType,
                        description = description
                    )
                }
                pendingContactAttachment = null
                selectedFileTargetJid = null
            }
        )
    }
}

@Composable
fun RosterContactListItem(
    contact: RosterContact,
    onChatClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCapsClick: () -> Unit = {},
    onCallClick: () -> Unit,
    onVideoCallClick: () -> Unit,
    onSendFileClick: () -> Unit,
    onResendSubscribeClick: (() -> Unit)? = null,
    themePrefs: ThemePreferences = LocalThemePreferences.current
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val strings = LocalAppStrings.current

    val presenceColor = remember(
        contact.presence,
        themePrefs.isCustomThemeEnabled,
        themePrefs.presenceOnlineColorHex,
        themePrefs.presenceChatColorHex,
        themePrefs.presenceAwayColorHex,
        themePrefs.presenceXaColorHex,
        themePrefs.presenceDndColorHex
    ) {
        val defaultPresenceColor = when (contact.presence) {
            UserPresence.ONLINE -> OnlineGreen
            UserPresence.CHAT -> Color(0xFF0D9488)
            UserPresence.AWAY -> AwayAmber
            UserPresence.XA -> Color(0xFFD97706)
            UserPresence.DND -> DndRed
            UserPresence.OFFLINE -> OfflineGray
        }
        if (themePrefs.isCustomThemeEnabled) {
            when (contact.presence) {
                UserPresence.ONLINE -> parseHexColorOrDefault(themePrefs.presenceOnlineColorHex, defaultPresenceColor)
                UserPresence.CHAT -> parseHexColorOrDefault(themePrefs.presenceChatColorHex, defaultPresenceColor)
                UserPresence.AWAY -> parseHexColorOrDefault(themePrefs.presenceAwayColorHex, defaultPresenceColor)
                UserPresence.XA -> parseHexColorOrDefault(themePrefs.presenceXaColorHex, defaultPresenceColor)
                UserPresence.DND -> parseHexColorOrDefault(themePrefs.presenceDndColorHex, defaultPresenceColor)
                UserPresence.OFFLINE -> OfflineGray
            }
        } else {
            defaultPresenceColor
        }
    }

    val contactNameColor = remember(themePrefs.isCustomThemeEnabled, themePrefs.contactColorHex) {
        if (themePrefs.isCustomThemeEnabled) {
            parseHexColorOrDefault(themePrefs.contactColorHex, Color.Unspecified)
        } else {
            Color.Unspecified
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChatClick() }
            .testTag("contact_item_${contact.jid}"),
        color = Color.Transparent
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // User Avatar with Presence Dot
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val contactBmp = com.ndregil.inchat.ui.components.rememberAvatarBitmap(contact.avatar)
                        if (contactBmp != null) {
                            Image(
                                bitmap = contactBmp,
                                contentDescription = "Avatar ${contact.displayName}",
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = contact.displayName.take(2).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 16.sp
                            )
                        }
                    }

                    // Presence Colored Dot
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(presenceColor)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Text Details Column
                Column(modifier = Modifier.weight(1f)) {
                    // Line 1: Display Name + Status Category Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = contact.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = themePrefs.contactFontSizeSp.sp,
                                lineHeight = (themePrefs.contactFontSizeSp * 1.3f).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = contactNameColor
                            )
                            if (!contact.nickname.isNullOrBlank() && contact.nickname != contact.name) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = "Nick",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = presenceColor.copy(alpha = 0.12f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(presenceColor)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val localizedPresenceLabel = when (contact.presence) {
                                    UserPresence.ONLINE -> strings.presenceOnline
                                    UserPresence.CHAT -> strings.presenceChat
                                    UserPresence.AWAY -> strings.presenceAway
                                    UserPresence.XA -> strings.presenceXa
                                    UserPresence.DND -> strings.presenceDnd
                                    UserPresence.OFFLINE -> strings.presenceOffline
                                }
                                Text(
                                    text = localizedPresenceLabel,
                                    color = presenceColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Line 2: Bare JID + Client Caps Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = contact.jid,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = (themePrefs.contactFontSizeSp - 2f).coerceAtLeast(10f).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        ClientCapsBadge(
                            clientCaps = contact.clientCaps,
                            onClick = onCapsClick
                        )
                    }

                    // Line 3: Status Message and PEP Chips (Tune, Activity, Mood)
                    if (contact.hasPepEvent || contact.statusMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (contact.statusMessage.isNotBlank()) {
                                Text(
                                    text = "\"${contact.statusMessage}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }

                            contact.pepTune?.let { tune ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "🎵 $tune",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            contact.pepActivity?.let { activity ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "💼 $activity",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }

                            contact.pepMood?.let { mood ->
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = "🎯 $mood",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Line End Actions: Chat & More Options Menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onChatClick,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("chat_contact_${contact.jid}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.sendMessage,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("contact_options_${contact.jid}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = strings.contactOptions,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(strings.sendMessage1on1) },
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onChatClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.voiceCallAction) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Call,
                                        contentDescription = null,
                                        tint = if (contact.presence != UserPresence.OFFLINE) OnlineGreen else MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCallClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.videoCallAction) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Videocam,
                                        contentDescription = null,
                                        tint = if (contact.presence != UserPresence.OFFLINE) OnlineGreen else MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onVideoCallClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.sendFileAction) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSendFileClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.viewClientCaps) },
                                leadingIcon = {
                                    ClientCapsIcon(
                                        platform = contact.clientCaps.platform,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCapsClick()
                                }
                            )
                            if (onResendSubscribeClick != null && (contact.subscriptionType == "none" || contact.subscriptionType == "from")) {
                                DropdownMenuItem(
                                    text = { Text(strings.resendSubscription) },
                                    leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onResendSubscribeClick()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(strings.renameContact) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onRenameClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.deleteContact) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(start = 58.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
fun AddContactDialog(
    myDomain: String = "",
    isLoading: Boolean = false,
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (jid: String, name: String, group: String?) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var jidInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var groupInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val displayError = localError ?: externalError

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text(strings.addContactDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.addContactDialogDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = jidInput,
                    onValueChange = {
                        jidInput = it
                        localError = null
                        if (externalError != null) onClearExternalError()
                    },
                    label = { Text(strings.bareJidLabel) },
                    placeholder = { Text(if (myDomain.isNotBlank()) "user@$myDomain" else "user@xmpp.org") },
                    singleLine = true,
                    enabled = !isLoading,
                    isError = displayError != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_jid_input")
                )

                val trimmedJid = jidInput.trim()
                if (myDomain.isNotBlank() && trimmedJid.isNotBlank() && !trimmedJid.contains("@")) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            jidInput = "$trimmedJid@$myDomain"
                            localError = null
                            if (externalError != null) onClearExternalError()
                        },
                        enabled = !isLoading,
                        label = { Text("${strings.completeJidChip}: $trimmedJid@$myDomain", fontSize = 12.sp) }
                    )
                }

                if (displayError != null) {
                    Text(
                        text = displayError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(strings.contactNameOptional) },
                    placeholder = { Text(strings.nicknamePlaceholder) },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_name_input")
                )

                OutlinedTextField(
                    value = groupInput,
                    onValueChange = { groupInput = it },
                    label = { Text(strings.groupOptional) },
                    placeholder = { Text(strings.groupPlaceholder) },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_group_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = jidInput.trim()
                        .removePrefix("xmpp:")
                        .substringBefore("?")
                        .substringBefore("/")
                        .trim()
                    if (normalized.isBlank()) {
                        localError = strings.jidEmptyError
                    } else if (!normalized.contains("@") || normalized.substringBefore("@").isBlank() || normalized.substringAfter("@").isBlank()) {
                        localError = strings.jidInvalidError
                    } else {
                        onConfirm(normalized, nameInput.trim(), groupInput.trim().ifBlank { null })
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("submit_add_contact_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.addingContact)
                } else {
                    Text(strings.addContact)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun RenameContactDialog(
    currentContact: RosterContact,
    onDismiss: () -> Unit,
    onConfirm: (newName: String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var newNameInput by remember { mutableStateOf(currentContact.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.renameContactTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "JID: ${currentContact.jid}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = newNameInput,
                    onValueChange = { newNameInput = it },
                    label = { Text(strings.newDisplayName) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_contact_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newNameInput.isNotBlank()) {
                        onConfirm(newNameInput.trim())
                    }
                },
                modifier = Modifier.testTag("confirm_rename_contact_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
fun UserPresenceControlCard(
    currentPresence: UserPresence,
    statusMessage: String,
    currentAccount: XmppAccount,
    myAvatar: ByteArray? = null,
    onUpdateAvatarClick: (() -> Unit)? = null,
    onPresenceChange: (UserPresence, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var customMessageInput by rememberSaveable { mutableStateOf(statusMessage) }
    var lastSyncedStatusMessage by rememberSaveable { mutableStateOf(statusMessage) }
    var updateFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage) {
        if (statusMessage != lastSyncedStatusMessage) {
            if (!isExpanded || customMessageInput == lastSyncedStatusMessage) {
                customMessageInput = statusMessage
            }
            lastSyncedStatusMessage = statusMessage
        }
    }

    val presenceColor = when (currentPresence) {
        UserPresence.ONLINE -> OnlineGreen
        UserPresence.CHAT -> Color(0xFF0D9488)
        UserPresence.AWAY -> AwayAmber
        UserPresence.XA -> Color(0xFFD97706)
        UserPresence.DND -> DndRed
        UserPresence.OFFLINE -> OfflineGray
    }

    val presenceTitle = when (currentPresence) {
        UserPresence.ONLINE -> strings.presenceOnline
        UserPresence.CHAT -> strings.presenceChat
        UserPresence.AWAY -> strings.presenceAway
        UserPresence.XA -> strings.presenceXa
        UserPresence.DND -> strings.presenceDnd
        UserPresence.OFFLINE -> strings.presenceOffline
    }

    val presenceOptions = remember(strings) {
        listOf(
            Triple(UserPresence.ONLINE, strings.presenceOnline, OnlineGreen),
            Triple(UserPresence.CHAT, strings.presenceChat, Color(0xFF0D9488)),
            Triple(UserPresence.AWAY, strings.presenceAway, AwayAmber),
            Triple(UserPresence.XA, strings.presenceXa, Color(0xFFD97706)),
            Triple(UserPresence.DND, strings.presenceDnd, DndRed),
            Triple(UserPresence.OFFLINE, strings.presenceOffline, OfflineGray)
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("user_presence_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(
            1.dp,
            presenceColor.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            // Header: Avatar, Name, Presence Badge, Expand Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // User Avatar with Presence dot & Photo Camera Edit Badge
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier.clickable { onUpdateAvatarClick?.invoke() }
                ) {
                    val avatarImageBitmap = remember(myAvatar) {
                        if (myAvatar != null && myAvatar.isNotEmpty()) {
                            runCatching {
                                BitmapFactory.decodeByteArray(myAvatar, 0, myAvatar.size)?.asImageBitmap()
                            }.getOrNull()
                        } else null
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarImageBitmap != null) {
                            Image(
                                bitmap = avatarImageBitmap,
                                contentDescription = strings.profilePhotoDesc,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            val initialsSource = currentAccount.nickname.ifBlank {
                                currentAccount.username.ifBlank {
                                    currentAccount.jid.substringBefore("@")
                                }
                            }
                            Text(
                                text = initialsSource.take(2).uppercase(Locale.getDefault()),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // Camera edit icon badge
                    Surface(
                        modifier = Modifier.size(14.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.surface)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = strings.changePhoto,
                                modifier = Modifier.size(8.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = currentAccount.nickname,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = presenceColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = presenceTitle,
                                color = presenceColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Text(
                        text = if (statusMessage.isNotBlank()) statusMessage else strings.noStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.testTag("toggle_presence_edit_btn")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = strings.openStatusSettings,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Presence Option Selector Chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("presence_selector_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(presenceOptions, key = { it.first.name }) { (presence, label, color) ->
                    val isSelected = currentPresence == presence
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            lastSyncedStatusMessage = customMessageInput
                            onPresenceChange(presence, customMessageInput)
                            updateFeedback = "${strings.statusBroadcasted}: $label"
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("presence_select_${presence.name.lowercase(Locale.getDefault())}")
                    )
                }
            }

            // Expandable Custom Status Message Input & Quick Presets
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onUpdateAvatarClick?.invoke() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.changeProfilePhotoXmpp,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = strings.personalStatusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = customMessageInput,
                        onValueChange = { customMessageInput = it },
                        placeholder = { Text(strings.writeStatusPlaceholder, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    lastSyncedStatusMessage = customMessageInput
                                    onPresenceChange(currentPresence, customMessageInput)
                                    updateFeedback = strings.statusUpdatedFeedback
                                },
                                modifier = Modifier.testTag("apply_presence_status_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.applyStatus,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_status_message_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Preset Chips
                    Text(
                        text = strings.chooseQuickPreset,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val presets = remember(strings) { strings.statusPresets.distinct() }

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(presets, key = { it }) { preset ->
                            FilterChip(
                                selected = customMessageInput == preset,
                                onClick = {
                                    customMessageInput = preset
                                    lastSyncedStatusMessage = preset
                                    onPresenceChange(currentPresence, preset)
                                    updateFeedback = "${strings.statusBroadcasted}: \"$preset\""
                                },
                                label = { Text(preset, fontSize = 10.sp) },
                                modifier = Modifier.testTag("preset_${preset.take(8).trim()}")
                            )
                        }
                    }
                }
            }

            // Brief Feedback Message
            updateFeedback?.let { feedback ->
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = OnlineGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = feedback,
                        fontSize = 11.sp,
                        color = OnlineGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}


@Composable
fun SavedRoomsInternalContent(
    savedRooms: List<XmppRoom>,
    onSelectRoom: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    avatarRevision: Int = 0,
    getRoomAvatar: ((String) -> ByteArray?)? = null,
    onUpdateRoomColor: ((String, String) -> Unit)? = null,
    onToggleAutoJoin: ((String, Boolean) -> Unit)? = null,
    themePrefs: ThemePreferences = ThemePreferences(),
    paddingValues: PaddingValues = PaddingValues(0.dp)
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var roomToColorPick by remember { mutableStateOf<XmppRoom?>(null) }
    var roomToDelete by remember { mutableStateOf<XmppRoom?>(null) }

    val filteredRooms = remember(savedRooms, searchQuery) {
        if (searchQuery.isBlank()) savedRooms
        else savedRooms.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
            it.topic.contains(searchQuery, ignoreCase = true) ||
            it.jid.contains(searchQuery, ignoreCase = true)
        }
    }

    // Color picker dialog
    if (roomToColorPick != null && onUpdateRoomColor != null) {
        val targetRoom = roomToColorPick!!
        var showHsvColorPicker by remember(targetRoom.jid) { mutableStateOf(false) }
        val isPresetRoomColor = ROOM_PRESET_COLORS.any { it.first.equals(targetRoom.colorHex, ignoreCase = true) }
        val currentRoomColor = remember(targetRoom.colorHex) {
            parseHexColorOrDefault(targetRoom.colorHex, Color(0xFF6366F1))
        }
        AlertDialog(
            onDismissRequest = { roomToColorPick = null },
            icon = {
                Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            },
            title = {
                Text(
                    text = strings.pickRoomColorTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "${targetRoom.name.substringBefore("@")}: ${strings.pickRoomColorDesc}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        items(ROOM_PRESET_COLORS, key = { it.first }) { (hex, name) ->
                            val isSelected = targetRoom.colorHex.equals(hex, ignoreCase = true)
                            val colorObj = remember(hex) { parseHexColorOrDefault(hex, Color.Gray) }
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colorObj)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateRoomColor(targetRoom.jid, hex)
                                        roomToColorPick = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = name,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    com.ndregil.inchat.ui.components.ColorPickerOptionCard(
                        isCustomSelected = !isPresetRoomColor,
                        selectedColor = currentRoomColor,
                        selectedHex = targetRoom.colorHex,
                        onClick = { showHsvColorPicker = true },
                        modifier = Modifier.testTag("room_color_picker_option")
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { roomToColorPick = null }) {
                    Text(strings.close)
                }
            }
        )

        if (showHsvColorPicker) {
            com.ndregil.inchat.ui.components.HsvColorPickerDialog(
                initialColor = currentRoomColor,
                onDismiss = { showHsvColorPicker = false },
                onColorSelected = { hexColor ->
                    showHsvColorPicker = false
                    onUpdateRoomColor(targetRoom.jid, hexColor)
                    roomToColorPick = null
                }
            )
        }
    }

    // Delete bookmark confirmation dialog
    if (roomToDelete != null) {
        val delRoom = roomToDelete!!
        AlertDialog(
            onDismissRequest = { roomToDelete = null },
            icon = {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text(strings.removeBookmarkTitle) },
            text = {
                Text("${delRoom.name} (${delRoom.jid})\n\n${strings.removeBookmarkConfirm}")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveBookmark(delRoom.jid)
                        roomToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { roomToDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("search_saved_rooms_roster"),
            placeholder = { Text(strings.searchFavorites) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = strings.clearSearch)
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        if (filteredRooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (searchQuery.isEmpty()) Icons.Default.Bookmark else Icons.Default.SearchOff,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (searchQuery.isEmpty()) strings.noBookmarksYet else strings.notFound,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (searchQuery.isEmpty())
                            strings.noBookmarksDesc
                        else strings.noMatchingRoomDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp, top = 8.dp)
            ) {
                items(filteredRooms, key = { it.jid }) { room ->
                    val avatarBytes = remember(room.jid, avatarRevision) {
                        getRoomAvatar?.invoke(room.jid)
                    }
                    SavedRoomItem(
                        room = room,
                        roomAvatar = avatarBytes,
                        onClick = { onSelectRoom(room.jid) },
                        onRemove = { roomToDelete = room },
                        onChangeColorClick = { roomToColorPick = room },
                        onToggleAutoJoin = onToggleAutoJoin?.let { fn -> { fn(room.jid, !room.isAutoJoin) } },
                        themePrefs = themePrefs
                    )
                }
            }
        }
    }
}

@Composable
fun SavedRoomItem(
    room: XmppRoom,
    roomAvatar: ByteArray? = null,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onChangeColorClick: () -> Unit,
    onToggleAutoJoin: (() -> Unit)? = null,
    themePrefs: ThemePreferences = LocalThemePreferences.current
) {
    val strings = LocalAppStrings.current
    val defaultPrimary = MaterialTheme.colorScheme.primary
    val defaultOnSurface = MaterialTheme.colorScheme.onSurface

    val roomColor = remember(room.colorHex, defaultPrimary) {
        parseHexColorOrDefault(room.colorHex, defaultPrimary)
    }
    val titleTextColor = remember(themePrefs.isCustomThemeEnabled, themePrefs.contactColorHex, defaultOnSurface) {
        if (themePrefs.isCustomThemeEnabled) {
            parseHexColorOrDefault(themePrefs.contactColorHex, defaultOnSurface)
        } else {
            defaultOnSurface
        }
    }

    val cleanTitle = remember(room.name, room.jid) {
        if (room.name.isNotBlank() && !room.name.contains("@")) {
            room.name
        } else {
            val local = room.jid.substringBefore("@")
            if (local.isNotBlank()) "# $local" else room.jid
        }
    }

    val avatarImageBitmap = remember(roomAvatar) {
        if (roomAvatar != null && roomAvatar.isNotEmpty()) {
            runCatching {
                BitmapFactory.decodeByteArray(roomAvatar, 0, roomAvatar.size)?.asImageBitmap()
            }.getOrNull()
        } else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_room_${room.jid}")
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = BorderStroke(1.5.dp, roomColor.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Room Avatar with accent glow / border
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(roomColor.copy(alpha = 0.16f))
                        .border(2.dp, roomColor, CircleShape)
                        .clickable { onChangeColorClick() },
                    contentAlignment = Alignment.Center
                ) {
                    if (avatarImageBitmap != null) {
                        Image(
                            bitmap = avatarImageBitmap,
                            contentDescription = "Avatar $cleanTitle",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = cleanTitle.trimStart('#', ' ').take(2).uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = roomColor
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = cleanTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontSize = themePrefs.contactFontSizeSp.sp,
                            lineHeight = (themePrefs.contactFontSizeSp * 1.3f).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                            color = titleTextColor
                        )
                        // Group chat badge
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = roomColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "MUC",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = roomColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = room.jid,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = (themePrefs.contactFontSizeSp - 2f).coerceAtLeast(10f).sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (room.topic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = room.topic,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontStyle = FontStyle.Italic
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.1f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = strings.removeBookmark,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Auto-Join Pill Button
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (room.isAutoJoin) roomColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (room.isAutoJoin) roomColor.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.clickable { onToggleAutoJoin?.invoke() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (room.isAutoJoin) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (room.isAutoJoin) roomColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (room.isAutoJoin) strings.autoJoinActive else strings.autoJoinInactive,
                            fontSize = 12.sp,
                            fontWeight = if (room.isAutoJoin) FontWeight.Bold else FontWeight.Medium,
                            color = if (room.isAutoJoin) roomColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Change Theme Color Button
                OutlinedButton(
                    onClick = onChangeColorClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, roomColor.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = roomColor
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.roomColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}


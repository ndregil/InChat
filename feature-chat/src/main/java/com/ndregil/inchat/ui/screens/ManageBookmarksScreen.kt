package com.ndregil.inchat.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.claySurface
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.components.RoomAvatarBadge
import com.ndregil.inchat.ui.components.groupItemsByAccountJid
import com.ndregil.inchat.ui.components.jidAccordionSections
import com.ndregil.inchat.ui.i18n.LocalAppStrings

val ROOM_PRESET_COLORS = listOf(
    "#6366F1" to "Violet",
    "#9333EA" to "Purple",
    "#10B981" to "Emerald",
    "#F97316" to "Orange",
    "#EC4899" to "Pink",
    "#0284C7" to "Ocean Blue",
    "#EF4444" to "Red",
    "#EAB308" to "Yellow"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ManageBookmarksScreen(
    savedRooms: List<XmppRoom>,
    onToggleAutoJoin: (String, Boolean) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onUpdateRoomColor: (String, String) -> Unit,
    onJoinRoom: (XmppRoom) -> Unit = {},
    onUpdateBookmarkDetails: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenRoomConfig: (String) -> Unit = {},
    onAddBookmark: (roomJid: String, roomName: String, nickname: String, password: String?, isAutoJoin: Boolean) -> Unit = { _, _, _, _, _ -> },
    onOpenJoinRoom: () -> Unit = {},
    defaultNickname: String = "",
    defaultMucDomain: String = "",
    onBack: () -> Unit,
    avatarRevision: Int = 0,
    getRoomAvatar: ((String) -> ByteArray?)? = null,
    modifier: Modifier = Modifier,
    showAccountBadge: Boolean = false,
    onToggleAutoJoinForRoom: ((XmppRoom, Boolean) -> Unit)? = null,
    onRemoveBookmarkForRoom: ((XmppRoom) -> Unit)? = null,
    onUpdateRoomColorForRoom: ((XmppRoom, String) -> Unit)? = null,
    onUpdateBookmarkDetailsForRoom: ((XmppRoom, String, String) -> Unit)? = null,
    onOpenRoomConfigForRoom: ((XmppRoom) -> Unit)? = null,
    getRoomAvatarForRoom: ((XmppRoom) -> ByteArray?)? = null,
    availableAccounts: List<com.ndregil.inchat.data.model.XmppAccount> = emptyList(),
    onAddBookmarkWithAccount: ((roomJid: String, roomName: String, nickname: String, password: String?, accountJid: String?, isAutoJoin: Boolean) -> Unit)? = null,
    currentAccountJid: String = "",
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    getAccountAvatar: ((String) -> ByteArray?)? = null,
    onOpenRoomAdminPanel: ((String) -> Unit)? = null,
    onOpenRoomAdminPanelForRoom: ((XmppRoom) -> Unit)? = null,
    onUpdateBookmarkDetailsWithResult: ((XmppRoom, String, String, (Result<Unit>) -> Unit) -> Unit)? = null,
    onAddBookmarkWithResult: ((roomJid: String, roomName: String, nickname: String, password: String?, accountJid: String?, isAutoJoin: Boolean, onResult: (Result<Unit>) -> Unit) -> Unit)? = null,
    onSyncBookmarks: (() -> Unit)? = null,
    isSyncingBookmarks: Boolean = false,
    onUpdateBookmarkPassword: ((XmppRoom, String?, (Result<Unit>) -> Unit) -> Unit)? = null,
    onRemoveBookmarkWithResult: ((XmppRoom, (Result<Unit>) -> Unit) -> Unit)? = null,
    onToggleAutoJoinWithResult: ((XmppRoom, Boolean, (Result<Unit>) -> Unit) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val roomKeyOf: (XmppRoom) -> String = {
        "${it.accountJid.trim().substringBefore("/").lowercase()}|${it.jid.trim().substringBefore("/").lowercase()}"
    }

    var menuExpandedRoomKey by remember { mutableStateOf<String?>(null) }
    var togglingAutoJoinKeys by remember { mutableStateOf(setOf<String>()) }
    var colorPickerRoomKey by rememberSaveable { mutableStateOf<String?>(null) }
    var renameRoomKey by rememberSaveable { mutableStateOf<String?>(null) }
    var editNickRoomKey by rememberSaveable { mutableStateOf<String?>(null) }
    var editPasswordRoomKey by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteConfirmRoomKey by rememberSaveable { mutableStateOf<String?>(null) }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var topMenuExpanded by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by rememberSaveable { mutableStateOf(false) }
    var expandedAccounts by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }

    val roomsByKey = remember(savedRooms) {
        savedRooms.associateBy { roomKeyOf(it) }
    }
    val renameBookmarkRoom = renameRoomKey?.let { roomsByKey[it] }
    val editNickBookmarkRoom = editNickRoomKey?.let { roomsByKey[it] }
    val editPasswordBookmarkRoom = editPasswordRoomKey?.let { roomsByKey[it] }
    val colorPickerRoom = colorPickerRoomKey?.let { roomsByKey[it] }
    val deleteConfirmRoom = deleteConfirmRoomKey?.let { roomsByKey[it] }

    // Clear stale menu/dialog targets if bookmarks change or search updates
    LaunchedEffect(searchQuery, savedRooms) {
        if (menuExpandedRoomKey != null && !roomsByKey.containsKey(menuExpandedRoomKey)) {
            menuExpandedRoomKey = null
        }
    }
    LaunchedEffect(searchQuery) {
        menuExpandedRoomKey = null
    }
    LaunchedEffect(roomsByKey) {
        if (renameRoomKey != null && !roomsByKey.containsKey(renameRoomKey)) renameRoomKey = null
        if (editNickRoomKey != null && !roomsByKey.containsKey(editNickRoomKey)) editNickRoomKey = null
        if (editPasswordRoomKey != null && !roomsByKey.containsKey(editPasswordRoomKey)) editPasswordRoomKey = null
        if (colorPickerRoomKey != null && !roomsByKey.containsKey(colorPickerRoomKey)) colorPickerRoomKey = null
        if (deleteConfirmRoomKey != null && !roomsByKey.containsKey(deleteConfirmRoomKey)) deleteConfirmRoomKey = null
    }

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        searchQuery = ""
    }

    val filteredRooms = remember(savedRooms, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) savedRooms
        else savedRooms.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.jid.contains(q, ignoreCase = true) ||
                it.myNickname.contains(q, ignoreCase = true) ||
                it.accountJid.contains(q, ignoreCase = true)
        }
    }

    val groupedBookmarks = remember(filteredRooms, availableAccounts, currentAccountJid, searchQuery) {
        groupItemsByAccountJid(
            items = filteredRooms,
            accountJidSelector = { it.accountJid },
            savedAccounts = availableAccounts,
            fallbackAccountJid = currentAccountJid,
            includeEmptySavedAccounts = searchQuery.isBlank() && availableAccounts.size > 1,
            defaultGroupLabel = strings.activeAccountBadge
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .clayBackdrop(
                isDark = isClayDark,
                primary = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.secondary,
                tertiary = MaterialTheme.colorScheme.tertiary,
                baseColor = MaterialTheme.colorScheme.background
            ),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CompactTopBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                navigationIcon = {
                    if (isSearchActive) {
                        IconButton(
                            onClick = {
                                isSearchActive = false
                                searchQuery = ""
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bookmark_search_close_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bookmark_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                title = {
                    if (isSearchActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = strings.searchBookmarksPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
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
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bookmark_search_input")
                            )
                        }
                    } else {
                        Text(
                            text = strings.bookmarkTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    if (isSearchActive) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bookmark_search_clear_button")
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = strings.clearSearchBtn,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        if (onSyncBookmarks != null) {
                            IconButton(
                                onClick = { if (!isSyncingBookmarks) onSyncBookmarks() },
                                enabled = !isSyncingBookmarks,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bookmark_sync_button")
                            ) {
                                if (isSyncingBookmarks) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Sync,
                                        contentDescription = strings.bookmarkSyncMenu,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { isSearchActive = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bookmark_search_button")
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = strings.searchAction,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { topMenuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("bookmark_topbar_menu_button")
                            ) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = strings.bookmarkMoreOptionsDesc,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = topMenuExpanded,
                                onDismissRequest = { topMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.addBookmarkMenu) },
                                    onClick = {
                                        topMenuExpanded = false
                                        showAddBookmarkDialog = true
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                                    },
                                    modifier = Modifier.testTag("bookmark_menu_add_bookmark")
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.joinRoomMenu) },
                                    onClick = {
                                        topMenuExpanded = false
                                        onOpenJoinRoom()
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.GroupAdd, contentDescription = null)
                                    },
                                    modifier = Modifier.testTag("bookmark_menu_join_room")
                                )
                                if (onSyncBookmarks != null) {
                                    DropdownMenuItem(
                                        text = { Text(strings.bookmarkSyncMenu) },
                                        enabled = !isSyncingBookmarks,
                                        onClick = {
                                            topMenuExpanded = false
                                            onSyncBookmarks()
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Sync, contentDescription = null)
                                        },
                                        modifier = Modifier.testTag("bookmark_menu_sync")
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        if (savedRooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.widthIn(max = 320.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = strings.noSavedBookmarks,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showAddBookmarkDialog = true },
                            modifier = Modifier.testTag("bookmark_empty_add_button")
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addBookmarkMenu, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (onSyncBookmarks != null) {
                            OutlinedButton(
                                onClick = { if (!isSyncingBookmarks) onSyncBookmarks() },
                                enabled = !isSyncingBookmarks,
                                modifier = Modifier.testTag("bookmark_empty_sync_button")
                            ) {
                                if (isSyncingBookmarks) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(strings.bookmarkSyncMenu, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    TextButton(
                        onClick = onOpenJoinRoom,
                        modifier = Modifier.testTag("bookmark_empty_join_button")
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.joinRoomMenu)
                    }
                }
            }
        } else if (filteredRooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = strings.noBookmarksMatchSearch,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
            ) {
                jidAccordionSections(
                    groups = groupedBookmarks,
                    expandedKeys = expandedAccounts,
                    onToggleGroup = { key, expanded ->
                        expandedAccounts = expandedAccounts + (key to expanded)
                    },
                    sectionTagPrefix = "bookmark",
                    accountConnectionStatuses = accountConnectionStatuses,
                    getAccountAvatar = getAccountAvatar,
                    avatarRevision = avatarRevision,
                    forceExpandMatching = searchQuery.isNotBlank(),
                    defaultExpanded = true,
                    emptySectionText = strings.emptyAccountSectionLabel,
                    itemKey = { _, room -> roomKeyOf(room) }
                ) { room ->
                    val roomKey = roomKeyOf(room)
                    val roomColor = try {
                        Color(android.graphics.Color.parseColor(room.colorHex))
                    } catch (e: Exception) {
                        MaterialTheme.colorScheme.primary
                    }

                    val avatarBytes = remember(roomKey, avatarRevision) {
                        getRoomAvatarForRoom?.invoke(room) ?: getRoomAvatar?.invoke(room.jid)
                    }

                    val displayNick = room.myNickname.ifBlank { strings.bookmarkDefaultNick }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .claySurface(
                                shape = RoundedCornerShape(20.dp),
                                isDark = isClayDark,
                                tintColor = MaterialTheme.colorScheme.surface,
                                elevation = 6.dp,
                                borderWidth = 1.3.dp,
                                cornerRadius = 20.dp,
                                accentGlow = roomColor
                            )
                            .combinedClickable(
                                onClick = { onJoinRoom(room) },
                                onLongClick = { menuExpandedRoomKey = roomKey }
                            )
                            .testTag("bookmark_card_$roomKey"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoomAvatarBadge(
                                roomJid = room.jid,
                                roomName = room.name,
                                avatarBytes = avatarBytes,
                                size = 42.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = room.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (room.isAutoJoin) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        ) {
                                            Text(
                                                text = strings.bookmarkAutoJoinBadge,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (!room.password.isNullOrBlank()) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = strings.roomPasswordOptionalLabel,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = room.jid,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(1.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = String.format(strings.bookmarkNickPrefix, displayNick),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(roomColor)
                                    )
                                }
                                if (showAccountBadge && room.accountJid.isNotBlank()) {
                                    Text(
                                        text = String.format(strings.viaAccountPrefix, room.accountJid),
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpandedRoomKey = roomKey },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("bookmark_menu_$roomKey")
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = strings.bookmarkMoreOptionsDesc,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpandedRoomKey == roomKey,
                                    onDismissRequest = { menuExpandedRoomKey = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.joinAndOpenRoom) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            onJoinRoom(room)
                                        },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editRoomNameMenu) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            renameRoomKey = roomKey
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editNickMenu) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            editNickRoomKey = roomKey
                                        },
                                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) }
                                    )
                                    if (onUpdateBookmarkPassword != null) {
                                        DropdownMenuItem(
                                            text = { Text(strings.bookmarkEditPasswordMenu) },
                                            onClick = {
                                                menuExpandedRoomKey = null
                                                editPasswordRoomKey = roomKey
                                            },
                                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.changeRoomColor) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            colorPickerRoomKey = roomKey
                                        },
                                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) }
                                    )
                                    val isTogglingAutoJoin = togglingAutoJoinKeys.contains(roomKey)
                                    DropdownMenuItem(
                                        text = { Text(if (room.isAutoJoin) strings.turnOffAutoJoin else strings.turnOnAutoJoin) },
                                        enabled = !isTogglingAutoJoin,
                                        modifier = Modifier.testTag("bookmark_toggle_autojoin_$roomKey"),
                                        onClick = {
                                            if (isTogglingAutoJoin) return@DropdownMenuItem
                                            menuExpandedRoomKey = null
                                            val nextAutoJoin = !room.isAutoJoin
                                            if (onToggleAutoJoinWithResult != null) {
                                                togglingAutoJoinKeys = togglingAutoJoinKeys + roomKey
                                                onToggleAutoJoinWithResult(room, nextAutoJoin) { result ->
                                                    togglingAutoJoinKeys = togglingAutoJoinKeys - roomKey
                                                    result.onSuccess {
                                                        val statusText = if (nextAutoJoin) {
                                                            strings.autoJoinActive
                                                        } else {
                                                            strings.autoJoinInactive
                                                        }
                                                        android.widget.Toast.makeText(context, statusText, android.widget.Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        val msg = err.localizedMessage ?: err.message ?: ""
                                                        val errText = if (msg.isNotBlank()) "${strings.bookmarkAutoJoinFailedPrefix} $msg" else strings.bookmarkAutoJoinFailedPrefix
                                                        android.widget.Toast.makeText(context, errText, android.widget.Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            } else if (onToggleAutoJoinForRoom != null) {
                                                onToggleAutoJoinForRoom(room, nextAutoJoin)
                                            } else {
                                                onToggleAutoJoin(room.jid, nextAutoJoin)
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.bookmarkRoomConfigMenu) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            if (onOpenRoomConfigForRoom != null) {
                                                onOpenRoomConfigForRoom(room)
                                            } else {
                                                onOpenRoomConfig(room.jid)
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.roomModerationMenu) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            if (onOpenRoomAdminPanelForRoom != null) {
                                                onOpenRoomAdminPanelForRoom(room)
                                            } else {
                                                onOpenRoomAdminPanel?.invoke(room.jid)
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            deleteConfirmRoomKey = roomKey
                                        },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    deleteConfirmRoom?.let { targetRoom ->
        var isDeleting by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }
        ClayAlertDialog(
            onDismissRequest = { if (!isDeleting) deleteConfirmRoomKey = null },
            accentGlow = MaterialTheme.colorScheme.error,
            icon = {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text(strings.bookmarkDeleteConfirmTitle, fontWeight = FontWeight.Bold) },
            text = { Text(String.format(strings.bookmarkDeleteConfirmMessage, targetRoom.name.ifBlank { targetRoom.jid })) },
            confirmButton = {
                Button(
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        if (onRemoveBookmarkWithResult != null) {
                            isDeleting = true
                            onRemoveBookmarkWithResult(targetRoom) { result ->
                                isDeleting = false
                                deleteConfirmRoomKey = null
                                result.fold(
                                    onSuccess = {
                                        android.widget.Toast.makeText(context, strings.bookmarkDeletedToast, android.widget.Toast.LENGTH_SHORT).show()
                                    },
                                    onFailure = { err ->
                                        val msg = err.localizedMessage ?: err.message ?: ""
                                        val errText = if (msg.isNotBlank()) "${strings.bookmarkDeleteFailedPrefix} $msg" else strings.bookmarkDeleteFailedPrefix
                                        android.widget.Toast.makeText(context, errText, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        } else {
                            if (onRemoveBookmarkForRoom != null) {
                                onRemoveBookmarkForRoom(targetRoom)
                            } else {
                                onRemoveBookmark(targetRoom.jid)
                            }
                            deleteConfirmRoomKey = null
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_delete_bookmark")
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onError
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { deleteConfirmRoomKey = null },
                    modifier = Modifier.testTag("btn_cancel_delete_bookmark")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Rename Room Dialog
    renameBookmarkRoom?.let { targetRoom ->
        var editName by rememberSaveable(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(targetRoom.name) }
        var nameError by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingName by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }

        ClayAlertDialog(
            onDismissRequest = { if (!isSavingName) renameRoomKey = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.editRoomNameDialogTitle, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = targetRoom.jid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = {
                            editName = it
                            nameError = null
                        },
                        label = { Text(strings.editRoomNameLabel) },
                        singleLine = true,
                        enabled = !isSavingName,
                        isError = nameError != null,
                        supportingText = nameError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_room_name"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSavingName,
                    onClick = {
                        val cleanName = editName.trim()
                        if (cleanName.isBlank()) {
                            nameError = strings.bookmarkNameEmptyError
                            return@Button
                        }
                        if (onUpdateBookmarkDetailsWithResult != null) {
                            isSavingName = true
                            onUpdateBookmarkDetailsWithResult(targetRoom, cleanName, "") { result ->
                                isSavingName = false
                                result.fold(
                                    onSuccess = { renameRoomKey = null },
                                    onFailure = { err ->
                                        val msg = err.localizedMessage ?: err.message ?: ""
                                        nameError = if (msg.isNotBlank()) "${strings.bookmarkSaveFailedPrefix} $msg" else strings.bookmarkSaveFailedPrefix
                                        android.widget.Toast.makeText(context, nameError, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        } else {
                            if (onUpdateBookmarkDetailsForRoom != null) {
                                onUpdateBookmarkDetailsForRoom(targetRoom, cleanName, "")
                            } else {
                                onUpdateBookmarkDetails(targetRoom.jid, cleanName, "")
                            }
                            renameRoomKey = null
                        }
                    },
                    modifier = Modifier.testTag("btn_save_edit_room_name")
                ) {
                    if (isSavingName) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(enabled = !isSavingName, onClick = { renameRoomKey = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Edit Nickname Dialog
    editNickBookmarkRoom?.let { targetRoom ->
        val fallbackAccountNick = remember(targetRoom.accountJid, availableAccounts, defaultNickname) {
            val cleanTargetAcct = targetRoom.accountJid.trim().substringBefore("/")
            val matchedAcct = availableAccounts.find {
                cleanTargetAcct.isNotBlank() && it.jid.trim().substringBefore("/").equals(cleanTargetAcct, ignoreCase = true)
            }
            matchedAcct?.nickname?.ifBlank { matchedAcct.username } ?: defaultNickname
        }
        var editNick by rememberSaveable(targetRoom.jid, targetRoom.accountJid) {
            mutableStateOf(targetRoom.myNickname.ifBlank { fallbackAccountNick })
        }
        var nickError by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingNick by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }

        ClayAlertDialog(
            onDismissRequest = { if (!isSavingNick) editNickRoomKey = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.editNicknameDialogTitle, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = targetRoom.jid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editNick,
                        onValueChange = {
                            editNick = it
                            nickError = null
                        },
                        label = { Text(strings.editNicknameLabel) },
                        placeholder = { Text(strings.bookmarkNickExamplePlaceholder) },
                        singleLine = true,
                        enabled = !isSavingNick,
                        isError = nickError != null,
                        supportingText = nickError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_room_nick"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSavingNick,
                    onClick = {
                        val cleanNick = editNick.trim()
                        if (cleanNick.isBlank()) {
                            nickError = strings.bookmarkNickEmptyError
                            return@Button
                        }
                        if (cleanNick.contains('/') || cleanNick.any { it.isISOControl() }) {
                            nickError = strings.nicknameInvalidError
                            return@Button
                        }
                        if (onUpdateBookmarkDetailsWithResult != null) {
                            isSavingNick = true
                            onUpdateBookmarkDetailsWithResult(targetRoom, "", cleanNick) { result ->
                                isSavingNick = false
                                result.fold(
                                    onSuccess = { editNickRoomKey = null },
                                    onFailure = { err ->
                                        val msg = err.localizedMessage ?: err.message ?: ""
                                        nickError = if (msg.isNotBlank()) "${strings.bookmarkSaveFailedPrefix} $msg" else strings.bookmarkSaveFailedPrefix
                                        android.widget.Toast.makeText(context, nickError, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        } else {
                            if (onUpdateBookmarkDetailsForRoom != null) {
                                onUpdateBookmarkDetailsForRoom(targetRoom, "", cleanNick)
                            } else {
                                onUpdateBookmarkDetails(targetRoom.jid, "", cleanNick)
                            }
                            editNickRoomKey = null
                        }
                    },
                    modifier = Modifier.testTag("btn_save_edit_room_nick")
                ) {
                    if (isSavingNick) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(enabled = !isSavingNick, onClick = { editNickRoomKey = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Edit Password Dialog
    editPasswordBookmarkRoom?.let { targetRoom ->
        var editPassword by rememberSaveable(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(targetRoom.password.orEmpty()) }
        var showPassword by remember { mutableStateOf(false) }
        var passwordError by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingPassword by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }

        ClayAlertDialog(
            onDismissRequest = { if (!isSavingPassword) editPasswordRoomKey = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.bookmarkEditPasswordDialogTitle, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = targetRoom.jid,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editPassword,
                        onValueChange = {
                            editPassword = it
                            passwordError = null
                        },
                        label = { Text(strings.roomPasswordOptionalLabel) },
                        supportingText = {
                            Text(passwordError ?: strings.bookmarkPasswordClearHint)
                        },
                        isError = passwordError != null,
                        singleLine = true,
                        enabled = !isSavingPassword,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = strings.togglePasswordDesc
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_bookmark_password"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSavingPassword,
                    onClick = {
                        val callback = onUpdateBookmarkPassword ?: run {
                            editPasswordRoomKey = null
                            return@Button
                        }
                        isSavingPassword = true
                        callback(targetRoom, editPassword.trim().ifBlank { null }) { result ->
                            isSavingPassword = false
                            result.fold(
                                onSuccess = { editPasswordRoomKey = null },
                                onFailure = { err ->
                                    val msg = err.localizedMessage ?: err.message ?: ""
                                    passwordError = if (msg.isNotBlank()) "${strings.bookmarkSaveFailedPrefix} $msg" else strings.bookmarkSaveFailedPrefix
                                    android.widget.Toast.makeText(context, passwordError, android.widget.Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    },
                    modifier = Modifier.testTag("btn_save_edit_bookmark_password")
                ) {
                    if (isSavingPassword) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(enabled = !isSavingPassword, onClick = { editPasswordRoomKey = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Color Picker Dialog
    colorPickerRoom?.let { targetRoom ->
        val initialRoomColor = com.ndregil.inchat.ui.components.parseHexColorOrNull(targetRoom.colorHex)
            ?: MaterialTheme.colorScheme.primary
        com.ndregil.inchat.ui.components.HsvColorPickerDialog(
            initialColor = initialRoomColor,
            onDismiss = { colorPickerRoomKey = null },
            onColorSelected = { hexColor ->
                if (onUpdateRoomColorForRoom != null) {
                    onUpdateRoomColorForRoom(targetRoom, hexColor)
                } else {
                    onUpdateRoomColor(targetRoom.jid, hexColor)
                }
                colorPickerRoomKey = null
            }
        )
    }

    // Add Bookmark Dialog
    if (showAddBookmarkDialog) {
        val initialAccountJid = remember(showAddBookmarkDialog) {
            val focusedBare = currentAccountJid.trim().substringBefore("/")
            availableAccounts.find {
                focusedBare.isNotBlank() && it.jid.trim().substringBefore("/").equals(focusedBare, ignoreCase = true)
            }?.jid
                ?: availableAccounts.firstOrNull { it.isActive }?.jid
                ?: availableAccounts.firstOrNull()?.jid.orEmpty()
        }
        var chosenAccountJid by rememberSaveable(showAddBookmarkDialog) { mutableStateOf(initialAccountJid) }
        val chosenAccount = remember(availableAccounts, chosenAccountJid) {
            availableAccounts.find { it.jid.equals(chosenAccountJid, ignoreCase = true) }
        }
        val effectiveNick = chosenAccount?.nickname?.ifBlank { chosenAccount.username } ?: defaultNickname
        val effectiveMucDomain = chosenAccount?.domain?.trim()?.takeIf { it.isNotBlank() }?.let { "conference.$it" }
            ?: defaultMucDomain
        var newRoomJid by rememberSaveable(showAddBookmarkDialog) { mutableStateOf("") }
        var newRoomName by rememberSaveable(showAddBookmarkDialog) { mutableStateOf("") }
        var lastAutoNick by rememberSaveable(showAddBookmarkDialog) { mutableStateOf(effectiveNick) }
        var newNickname by rememberSaveable(showAddBookmarkDialog) { mutableStateOf(effectiveNick) }
        LaunchedEffect(effectiveNick) {
            if (newNickname == lastAutoNick || newNickname.isBlank()) {
                newNickname = effectiveNick
            }
            lastAutoNick = effectiveNick
        }
        var newPassword by rememberSaveable(showAddBookmarkDialog) { mutableStateOf("") }
        var showPassword by remember { mutableStateOf(false) }
        var newIsAutoJoin by rememberSaveable(showAddBookmarkDialog) { mutableStateOf(true) }
        var jidError by remember { mutableStateOf<String?>(null) }
        var nickError by remember { mutableStateOf<String?>(null) }
        var addBookmarkError by remember { mutableStateOf<String?>(null) }
        var isSavingBookmark by remember { mutableStateOf(false) }

        val jidPlaceholder = if (effectiveMucDomain.isNotBlank()) {
            "room@$effectiveMucDomain"
        } else {
            strings.bookmarkRoomJidPlaceholder
        }

        ClayAlertDialog(
            onDismissRequest = { if (!isSavingBookmark) showAddBookmarkDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.addBookmarkDialogTitle, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (availableAccounts.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings.selectAccountLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(
                                    items = availableAccounts.distinctBy { it.jid.trim().lowercase() },
                                    key = { it.jid.trim().lowercase() }
                                ) { acc ->
                                    val accKey = acc.jid.trim().substringBefore("/").lowercase()
                                    val accStatus = accountConnectionStatuses[accKey]
                                    val dotColor = when (accStatus) {
                                        ConnectionStatus.CONNECTED -> Color(0xFF10B981)
                                        ConnectionStatus.CONNECTING -> Color(0xFFF59E0B)
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                    FilterChip(
                                        selected = acc.jid.equals(chosenAccountJid, ignoreCase = true),
                                        onClick = { if (!isSavingBookmark) chosenAccountJid = acc.jid },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = acc.jid,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newRoomJid,
                        onValueChange = {
                            newRoomJid = it
                            jidError = null
                            addBookmarkError = null
                        },
                        label = { Text(strings.bookmarkRoomJidLabel) },
                        placeholder = { Text(jidPlaceholder) },
                        singleLine = true,
                        enabled = !isSavingBookmark,
                        isError = jidError != null,
                        supportingText = jidError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth().testTag("input_add_bookmark_jid"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newRoomName,
                        onValueChange = {
                            newRoomName = it
                            addBookmarkError = null
                        },
                        label = { Text(strings.editRoomNameLabel) },
                        singleLine = true,
                        enabled = !isSavingBookmark,
                        modifier = Modifier.fillMaxWidth().testTag("input_add_bookmark_name"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newNickname,
                        onValueChange = {
                            newNickname = it
                            nickError = null
                            addBookmarkError = null
                        },
                        label = { Text(strings.editNicknameLabel) },
                        placeholder = { Text(strings.bookmarkNickExamplePlaceholder) },
                        singleLine = true,
                        enabled = !isSavingBookmark,
                        isError = nickError != null,
                        supportingText = nickError?.let { err -> { Text(err) } },
                        modifier = Modifier.fillMaxWidth().testTag("input_add_bookmark_nick"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text(strings.roomPasswordOptionalLabel) },
                        singleLine = true,
                        enabled = !isSavingBookmark,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showPassword = !showPassword },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = strings.togglePasswordDesc
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("input_add_bookmark_password"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    if (addBookmarkError != null) {
                        Text(
                            text = addBookmarkError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.autoJoinOnConnect,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = newIsAutoJoin,
                            enabled = !isSavingBookmark,
                            onCheckedChange = { newIsAutoJoin = it },
                            modifier = Modifier.testTag("switch_add_bookmark_autojoin")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rawJid = newRoomJid.trim()
                        if (rawJid.isBlank()) {
                            jidError = strings.jidEmptyError
                            return@Button
                        }
                        val hasBadChars = rawJid.contains(" ") || rawJid.contains("/")
                        val hasInvalidDomain = if (rawJid.contains("@")) {
                            val local = rawJid.substringBefore("@")
                            val domain = rawJid.substringAfter("@")
                            local.isBlank() ||
                                !domain.contains(".") ||
                                domain.startsWith(".") ||
                                domain.endsWith(".") ||
                                domain.contains("@")
                        } else {
                            effectiveMucDomain.isBlank()
                        }
                        if (hasBadChars || hasInvalidDomain) {
                            jidError = strings.jidInvalidError
                            return@Button
                        }
                        val cleanNick = newNickname.trim()
                        if (cleanNick.isBlank()) {
                            nickError = strings.bookmarkNickEmptyError
                            return@Button
                        }
                        if (cleanNick.contains('/') || cleanNick.any { it.isISOControl() }) {
                            nickError = strings.nicknameInvalidError
                            return@Button
                        }
                        val targetAcct = chosenAccountJid.ifBlank { null }
                        val cleanPass = newPassword.trim().ifBlank { null }
                        if (onAddBookmarkWithResult != null) {
                            isSavingBookmark = true
                            onAddBookmarkWithResult(
                                rawJid,
                                newRoomName.trim(),
                                cleanNick,
                                cleanPass,
                                targetAcct,
                                newIsAutoJoin
                            ) { result ->
                                isSavingBookmark = false
                                result.fold(
                                    onSuccess = { showAddBookmarkDialog = false },
                                    onFailure = { err ->
                                        val msg = err.localizedMessage ?: err.message ?: ""
                                        val errText = if (msg.isNotBlank()) "${strings.bookmarkSaveFailedPrefix} $msg" else strings.bookmarkSaveFailedPrefix
                                        addBookmarkError = errText
                                        android.widget.Toast.makeText(context, errText, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        } else {
                            if (onAddBookmarkWithAccount != null) {
                                onAddBookmarkWithAccount(
                                    rawJid,
                                    newRoomName.trim(),
                                    cleanNick,
                                    cleanPass,
                                    targetAcct,
                                    newIsAutoJoin
                                )
                            } else {
                                onAddBookmark(
                                    rawJid,
                                    newRoomName.trim(),
                                    cleanNick,
                                    cleanPass,
                                    newIsAutoJoin
                                )
                            }
                            showAddBookmarkDialog = false
                        }
                    },
                    enabled = !isSavingBookmark,
                    modifier = Modifier.testTag("btn_save_add_bookmark")
                ) {
                    if (isSavingBookmark) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(enabled = !isSavingBookmark, onClick = { showAddBookmarkDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

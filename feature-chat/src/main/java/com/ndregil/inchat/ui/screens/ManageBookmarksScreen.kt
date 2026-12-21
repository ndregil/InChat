package com.ndregil.inchat.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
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
    onAddBookmarkWithResult: ((roomJid: String, roomName: String, nickname: String, password: String?, accountJid: String?, isAutoJoin: Boolean, onResult: (Result<Unit>) -> Unit) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var colorPickerRoom by remember { mutableStateOf<XmppRoom?>(null) }
    var menuExpandedRoomKey by remember { mutableStateOf<String?>(null) }
    var renameBookmarkRoom by remember { mutableStateOf<XmppRoom?>(null) }
    var editNickBookmarkRoom by remember { mutableStateOf<XmppRoom?>(null) }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var topMenuExpanded by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var expandedAccounts by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    val roomKeyOf: (XmppRoom) -> String = { "${it.accountJid.lowercase()}|${it.jid.lowercase()}" }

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
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth().statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                        Box(
                            modifier = Modifier
                                .weight(1f)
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
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.bookmarkTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (savedRooms.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(strings.noSavedBookmarks, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (filteredRooms.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(24.dp),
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onJoinRoom(room) },
                                onLongClick = { menuExpandedRoomKey = roomKey }
                            )
                            .testTag("bookmark_card_${room.jid}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, roomColor.copy(alpha = 0.35f))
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
                                                text = "Auto-join",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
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
                                        text = "Nick: ${room.myNickname.ifBlank { "Default" }}",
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
                                        .testTag("bookmark_menu_${room.jid}")
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = "Menu",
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
                                            renameBookmarkRoom = room
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editNickMenu) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            editNickBookmarkRoom = room
                                        },
                                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.changeRoomColor) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            colorPickerRoom = room
                                        },
                                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (room.isAutoJoin) strings.turnOffAutoJoin else strings.turnOnAutoJoin) },
                                        onClick = {
                                            menuExpandedRoomKey = null
                                            if (onToggleAutoJoinForRoom != null) {
                                                onToggleAutoJoinForRoom(room, !room.isAutoJoin)
                                            } else {
                                                onToggleAutoJoin(room.jid, !room.isAutoJoin)
                                            }
                                        },
                                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) }
                                    )
                                    HorizontalDivider()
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
                                            if (onRemoveBookmarkForRoom != null) {
                                                onRemoveBookmarkForRoom(room)
                                            } else {
                                                onRemoveBookmark(room.jid)
                                            }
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

    // Rename Room Dialog
    renameBookmarkRoom?.let { targetRoom ->
        var editName by remember(targetRoom.jid, targetRoom.accountJid, targetRoom.name) { mutableStateOf(targetRoom.name) }
        var nameError by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingName by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isSavingName) renameBookmarkRoom = null },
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
                                    onSuccess = { renameBookmarkRoom = null },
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
                            renameBookmarkRoom = null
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
                TextButton(enabled = !isSavingName, onClick = { renameBookmarkRoom = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    // Edit Nickname Dialog
    editNickBookmarkRoom?.let { targetRoom ->
        var editNick by remember(targetRoom.jid, targetRoom.accountJid, targetRoom.myNickname) { mutableStateOf(targetRoom.myNickname) }
        var nickError by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingNick by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!isSavingNick) editNickBookmarkRoom = null },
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
                        placeholder = { Text("contoh: User") },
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
                        if (onUpdateBookmarkDetailsWithResult != null) {
                            isSavingNick = true
                            onUpdateBookmarkDetailsWithResult(targetRoom, "", cleanNick) { result ->
                                isSavingNick = false
                                result.fold(
                                    onSuccess = { editNickBookmarkRoom = null },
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
                            editNickBookmarkRoom = null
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
                TextButton(enabled = !isSavingNick, onClick = { editNickBookmarkRoom = null }) {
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
            onDismiss = { colorPickerRoom = null },
            onColorSelected = { hexColor ->
                if (onUpdateRoomColorForRoom != null) {
                    onUpdateRoomColorForRoom(targetRoom, hexColor)
                } else {
                    onUpdateRoomColor(targetRoom.jid, hexColor)
                }
                colorPickerRoom = null
            }
        )
    }

    // Add Bookmark Dialog
    if (showAddBookmarkDialog) {
        var chosenAccountJid by remember(availableAccounts) {
            mutableStateOf(
                availableAccounts.firstOrNull { it.isActive }?.jid
                    ?: availableAccounts.firstOrNull()?.jid.orEmpty()
            )
        }
        val chosenAccount = remember(availableAccounts, chosenAccountJid) {
            availableAccounts.find { it.jid.equals(chosenAccountJid, ignoreCase = true) }
        }
        val effectiveNick = chosenAccount?.nickname?.ifBlank { chosenAccount.username } ?: defaultNickname
        val effectiveMucDomain = chosenAccount?.domain?.trim()?.takeIf { it.isNotBlank() }?.let { "conference.$it" }
            ?: defaultMucDomain
        var newRoomJid by remember { mutableStateOf("") }
        var newRoomName by remember { mutableStateOf("") }
        var lastAutoNick by remember { mutableStateOf(effectiveNick) }
        var newNickname by remember { mutableStateOf(effectiveNick) }
        LaunchedEffect(effectiveNick) {
            if (newNickname == lastAutoNick || newNickname.isBlank()) {
                newNickname = effectiveNick
            }
            lastAutoNick = effectiveNick
        }
        var newPassword by remember { mutableStateOf("") }
        var showPassword by remember { mutableStateOf(false) }
        var newIsAutoJoin by remember { mutableStateOf(true) }
        var jidError by remember { mutableStateOf<String?>(null) }
        var addBookmarkError by remember { mutableStateOf<String?>(null) }
        var isSavingBookmark by remember { mutableStateOf(false) }

        val jidPlaceholder = if (effectiveMucDomain.isNotBlank()) {
            "room@$effectiveMucDomain"
        } else {
            strings.bookmarkRoomJidPlaceholder
        }

        AlertDialog(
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
                                    FilterChip(
                                        selected = acc.jid.equals(chosenAccountJid, ignoreCase = true),
                                        onClick = { if (!isSavingBookmark) chosenAccountJid = acc.jid },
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
                            addBookmarkError = null
                        },
                        label = { Text(strings.editNicknameLabel) },
                        singleLine = true,
                        enabled = !isSavingBookmark,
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
                            IconButton(onClick = { showPassword = !showPassword }) {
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
                        val cleanJid = newRoomJid.trim().substringBefore("/")
                        if (cleanJid.isBlank()) {
                            jidError = strings.jidEmptyError
                            return@Button
                        }
                        val hasBadChars = cleanJid.contains(" ") || cleanJid.contains("/")
                        val hasInvalidDomain = cleanJid.contains("@") && (
                            cleanJid.substringBefore("@").isBlank() ||
                                !cleanJid.substringAfter("@").contains(".") ||
                                cleanJid.substringAfter("@").startsWith(".") ||
                                cleanJid.substringAfter("@").endsWith(".")
                            )
                        if (hasBadChars || hasInvalidDomain) {
                            jidError = strings.jidInvalidError
                            return@Button
                        }
                        val targetAcct = chosenAccountJid.ifBlank { null }
                        val cleanPass = newPassword.trim().ifBlank { null }
                        if (onAddBookmarkWithResult != null) {
                            isSavingBookmark = true
                            onAddBookmarkWithResult(
                                cleanJid,
                                newRoomName.trim(),
                                newNickname.trim(),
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
                                    cleanJid,
                                    newRoomName.trim(),
                                    newNickname.trim(),
                                    cleanPass,
                                    targetAcct,
                                    newIsAutoJoin
                                )
                            } else {
                                onAddBookmark(
                                    cleanJid,
                                    newRoomName.trim(),
                                    newNickname.trim(),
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

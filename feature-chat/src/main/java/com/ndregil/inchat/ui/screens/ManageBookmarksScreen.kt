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
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.components.RoomAvatarBadge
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
    onOpenRoomModeration: (String) -> Unit = {},
    onBack: () -> Unit,
    avatarRevision: Int = 0,
    getRoomAvatar: ((String) -> ByteArray?)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val strings = LocalAppStrings.current
    var colorPickerRoom by remember { mutableStateOf<XmppRoom?>(null) }
    var menuExpandedRoomJid by remember { mutableStateOf<String?>(null) }
    var editingBookmarkRoom by remember { mutableStateOf<XmppRoom?>(null) }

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
                        .height(44.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(38.dp)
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
                        fontWeight = FontWeight.Bold
                    )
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
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 12.dp)
            ) {
                items(savedRooms, key = { it.jid }) { room ->
                    val roomColor = try {
                        Color(android.graphics.Color.parseColor(room.colorHex))
                    } catch (e: Exception) {
                        MaterialTheme.colorScheme.primary
                    }

                    val avatarBytes = remember(room.jid, avatarRevision) {
                        getRoomAvatar?.invoke(room.jid)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onJoinRoom(room) },
                                onLongClick = { menuExpandedRoomJid = room.jid }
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
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpandedRoomJid = room.jid },
                                    modifier = Modifier
                                        .size(36.dp)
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
                                    expanded = menuExpandedRoomJid == room.jid,
                                    onDismissRequest = { menuExpandedRoomJid = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.joinAndOpenRoom) },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            onJoinRoom(room)
                                        },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.editBookmarkTitle) },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            editingBookmarkRoom = room
                                        },
                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.changeRoomColor) },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            colorPickerRoom = room
                                        },
                                        leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (room.isAutoJoin) "Matikan Auto-Join" else "Aktifkan Auto-Join") },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            onToggleAutoJoin(room.jid, !room.isAutoJoin)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.roomConfigurationMenu) },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            onOpenRoomConfig(room.jid)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.roomModerationMenu) },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            onOpenRoomModeration(room.jid)
                                        },
                                        leadingIcon = { Icon(Icons.Default.Security, contentDescription = null) }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            menuExpandedRoomJid = null
                                            onRemoveBookmark(room.jid)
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

    // Edit Name & Nick Dialog
    editingBookmarkRoom?.let { targetRoom ->
        var editName by remember(targetRoom.jid) { mutableStateOf(targetRoom.name) }
        var editNick by remember(targetRoom.jid) { mutableStateOf(targetRoom.myNickname) }

        AlertDialog(
            onDismissRequest = { editingBookmarkRoom = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.editBookmarkTitle, fontWeight = FontWeight.Bold)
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
                        onValueChange = { editName = it },
                        label = { Text(strings.editRoomNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_room_name"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = editNick,
                        onValueChange = { editNick = it },
                        label = { Text(strings.editNicknameLabel) },
                        placeholder = { Text("contoh: User") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_edit_room_nick"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBookmarkDetails(targetRoom.jid, editName, editNick)
                        editingBookmarkRoom = null
                    },
                    modifier = Modifier.testTag("btn_save_edit_bookmark")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmarkRoom = null }) {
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
                onUpdateRoomColor(targetRoom.jid, hexColor)
                colorPickerRoom = null
            }
        )
    }
}

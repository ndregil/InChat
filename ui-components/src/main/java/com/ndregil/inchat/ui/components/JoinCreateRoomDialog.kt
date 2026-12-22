package com.ndregil.inchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface

private data class MucRoomPreset(
    val room: String,
    val server: String
) {
    val fullJid: String get() = "$room@$server"
}

private val RECOMMENDED_MUC_PRESETS = listOf(
    MucRoomPreset(room = "inchat", server = "conference.siacs.eu"),
    MucRoomPreset(room = "indonesia", server = "conference.conversations.im"),
    MucRoomPreset(room = "xmpp-bot", server = "conference.conversations.im")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JoinCreateRoomDialog(
    defaultNickname: String,
    isLoading: Boolean = false,
    status: String? = null,
    defaultMucDomain: String = "",
    onDismiss: () -> Unit,
    onJoinOrCreate: (roomJid: String, roomName: String, nickname: String, topic: String, password: String, saveToBookmarks: Boolean) -> Unit,
    availableAccounts: List<com.ndregil.inchat.data.model.XmppAccount> = emptyList(),
    selectedAccountJid: String = "",
    onJoinOrCreateWithAccount: ((roomJid: String, roomName: String, nickname: String, topic: String, password: String, saveToBookmarks: Boolean, accountJid: String?) -> Unit)? = null,
    accountConnectionStatuses: Map<String, com.ndregil.inchat.data.model.ConnectionStatus> = emptyMap()
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Buat Room, 1 = Gabung Room
    var chosenAccountJid by remember(selectedAccountJid, availableAccounts) {
        mutableStateOf(
            selectedAccountJid.ifBlank {
                availableAccounts.firstOrNull { it.isActive }?.jid
                    ?: availableAccounts.firstOrNull()?.jid.orEmpty()
            }
        )
    }
    val chosenAccount = remember(availableAccounts, chosenAccountJid) {
        availableAccounts.find { it.jid.equals(chosenAccountJid, ignoreCase = true) }
    }
    val effectiveDefaultNick = chosenAccount?.nickname?.ifBlank { chosenAccount.username } ?: defaultNickname
    val effectiveMucDomain = chosenAccount?.domain?.trim()?.takeIf { it.isNotBlank() }?.let { "conference.$it" }
        ?: defaultMucDomain
    var roomName by remember { mutableStateOf("") }
    var roomJid by remember { mutableStateOf("") }
    var lastAutoNick by remember { mutableStateOf(effectiveDefaultNick) }
    var nickname by remember { mutableStateOf(effectiveDefaultNick) }
    androidx.compose.runtime.LaunchedEffect(effectiveDefaultNick) {
        if (nickname == lastAutoNick || nickname.isBlank()) {
            nickname = effectiveDefaultNick
        }
        lastAutoNick = effectiveDefaultNick
    }
    var topic by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    var saveToBookmarks by remember { mutableStateOf(true) }

    val fieldTextStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp)
    val fieldShape = RoundedCornerShape(10.dp)

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 400.dp)
                .claySurface(
                    shape = RoundedCornerShape(22.dp),
                    isDark = isDark,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 12.dp,
                    borderWidth = 1.5.dp,
                    cornerRadius = 22.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                ),
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selectedTab == 0) Icons.Default.Add else Icons.Default.GroupAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedTab == 0) strings.createRoomDialogTitle else strings.joinMucDialogTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Segmented Tabs
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clayCard(
                            cornerRadius = 12.dp,
                            tintColor = MaterialTheme.colorScheme.surfaceVariant,
                            elevation = 2.dp
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tabs = listOf(strings.createRoomTab, strings.joinRoomTab)
                        tabs.forEachIndexed { index, label ->
                            val isSelected = selectedTab == index
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .then(
                                        if (isSelected) {
                                            Modifier.clayCard(
                                                cornerRadius = 9.dp,
                                                tintColor = MaterialTheme.colorScheme.surface,
                                                elevation = 4.dp,
                                                accentGlow = MaterialTheme.colorScheme.primary,
                                                isSelected = true
                                            )
                                        } else {
                                            Modifier.clip(RoundedCornerShape(9.dp))
                                        }
                                    )
                                    .clickable { selectedTab = index }
                                    .testTag(if (index == 0) "tab_create_room" else "tab_join_room")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Account Selector when multiple accounts exist
                if (availableAccounts.size > 1) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.selectAccountLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            availableAccounts.forEach { acc ->
                                val cleanJid = acc.jid.trim().substringBefore("/").lowercase()
                                val isChosen = acc.jid.equals(chosenAccountJid, ignoreCase = true) ||
                                    cleanJid.equals(chosenAccountJid.trim().substringBefore("/"), ignoreCase = true)
                                val connStatus = accountConnectionStatuses[cleanJid]
                                    ?: com.ndregil.inchat.data.model.ConnectionStatus.DISCONNECTED
                                val dotColor = when {
                                    !acc.isActive -> com.ndregil.inchat.ui.theme.OfflineGray
                                    connStatus == com.ndregil.inchat.data.model.ConnectionStatus.CONNECTED -> com.ndregil.inchat.ui.theme.OnlineGreen
                                    connStatus == com.ndregil.inchat.data.model.ConnectionStatus.CONNECTING ||
                                        connStatus == com.ndregil.inchat.data.model.ConnectionStatus.AUTHENTICATING -> com.ndregil.inchat.ui.theme.AwayAmber
                                    connStatus == com.ndregil.inchat.data.model.ConnectionStatus.ERROR -> com.ndregil.inchat.ui.theme.DndRed
                                    else -> com.ndregil.inchat.ui.theme.OfflineGray
                                }
                                FilterChip(
                                    selected = isChosen,
                                    onClick = { chosenAccountJid = acc.jid },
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
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("chip_join_account_${acc.jid}")
                                )
                            }
                        }
                    }
                }

                // Tab Content (Compact spacing)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedTab == 0) {
                        OutlinedTextField(
                            value = roomName,
                            onValueChange = {
                                roomName = it
                                if (effectiveMucDomain.isNotBlank() && (roomJid.isBlank() || roomJid.endsWith("@$effectiveMucDomain") || roomJid.endsWith("@$defaultMucDomain"))) {
                                    val clean = it.lowercase().replace(" ", "-").replace("[^a-z0-9-]".toRegex(), "")
                                    roomJid = if (clean.isNotBlank()) "$clean@$effectiveMucDomain" else ""
                                }
                            },
                            label = { Text(strings.roomNameFieldLabel, fontSize = 12.sp) },
                            textStyle = fieldTextStyle,
                            shape = fieldShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_room_name"),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = roomJid,
                            onValueChange = { roomJid = it },
                            label = { Text(strings.roomJidMucLabel, fontSize = 12.sp) },
                            placeholder = { Text("room-name@conference.domain.org", fontSize = 12.5.sp) },
                            textStyle = fieldTextStyle,
                            shape = fieldShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_room_jid"),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = topic,
                            onValueChange = { topic = it },
                            label = { Text(strings.roomTopicOptionalLabel, fontSize = 12.sp) },
                            textStyle = fieldTextStyle,
                            shape = fieldShape,
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = roomJid,
                            onValueChange = { roomJid = it },
                            label = { Text(strings.chatRoomJidLabel, fontSize = 12.sp) },
                            placeholder = { Text(strings.chatRoomJidPlaceholder, fontSize = 12.5.sp) },
                            textStyle = fieldTextStyle,
                            shape = fieldShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_room_jid"),
                            singleLine = true
                        )

                        Text(
                            text = strings.recommendedPublicMuc,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RECOMMENDED_MUC_PRESETS.forEach { preset ->
                                    val targetJid = preset.fullJid
                                    FilterChip(
                                        selected = roomJid.trim().equals(targetJid, ignoreCase = true),
                                        onClick = {
                                            roomJid = targetJid
                                            roomName = "# " + preset.room.replaceFirstChar { it.uppercase() }
                                        },
                                        label = {
                                            Text(
                                                text = preset.room,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier
                                            .height(28.dp)
                                            .testTag("chip_preset_${preset.room}")
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text(strings.yourRoomNicknameLabel, fontSize = 12.sp) },
                        textStyle = fieldTextStyle,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(strings.roomPasswordOptionalLabel, fontSize = 12.sp) },
                        textStyle = fieldTextStyle,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // Compact Bookmark Switch Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.saveToFavoritesSwitch,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = saveToBookmarks,
                        onCheckedChange = { saveToBookmarks = it },
                        modifier = Modifier.scale(0.85f)
                    )
                }

                if (status != null) {
                    val isErrorStatus = status.contains("Gagal", ignoreCase = true) ||
                        status.contains("Fail", ignoreCase = true) ||
                        status.contains("Error", ignoreCase = true)
                    Surface(
                        color = if (isErrorStatus) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isErrorStatus) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Compact Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("btn_cancel_room_dialog")
                    ) {
                        Text(strings.cancel, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            if (roomJid.isNotBlank()) {
                                val finalName = if (roomName.isNotBlank()) roomName else "# " + roomJid.substringBefore("@")
                                val targetAcct = chosenAccountJid.ifBlank { null }
                                if (onJoinOrCreateWithAccount != null) {
                                    onJoinOrCreateWithAccount(roomJid.trim(), finalName.trim(), nickname.trim(), topic.trim(), password.trim(), saveToBookmarks, targetAcct)
                                } else {
                                    onJoinOrCreate(roomJid.trim(), finalName.trim(), nickname.trim(), topic.trim(), password.trim(), saveToBookmarks)
                                }
                            }
                        },
                        enabled = roomJid.isNotBlank() && !isLoading,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_confirm_room_dialog")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = if (selectedTab == 0) strings.createAndJoinBtn else strings.joinRoomBtn,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

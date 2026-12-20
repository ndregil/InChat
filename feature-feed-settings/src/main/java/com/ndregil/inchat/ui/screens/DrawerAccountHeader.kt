package com.ndregil.inchat.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.scale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.xmppdata.R as XmppDataR
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.UserStory
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import java.util.Locale

@Composable
fun DrawerAccountHeader(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    myPresence: UserPresence,
    myStatusMessage: String,
    stories: List<UserStory>,
    onPresenceChange: (UserPresence) -> Unit,
    onOpenStories: () -> Unit,
    onAddStory: () -> Unit,
    onUpdateAvatar: (() -> Unit)? = null,
    savedAccounts: List<XmppAccount> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountConnectionErrors: Map<String, String?> = emptyMap(),
    onSetAccountEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onReconnectAccount: (String) -> Unit = {},
    onCreateStory: (String) -> Unit = {},
    onSetStatus: (String) -> Unit = {},
    onEditProfile: (String) -> Unit = {},
    getAccountAvatar: (String) -> ByteArray? = { null }
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val focusedStatus = remember(currentAccount.jid, accountConnectionStatuses, connectionStatus) {
        val key = currentAccount.jid.trim().substringBefore("/").lowercase()
        if (key.isNotBlank()) accountConnectionStatuses[key] ?: connectionStatus else connectionStatus
    }
    val onlineAccountsCount = remember(savedAccounts, accountConnectionStatuses, currentAccount.jid, focusedStatus) {
        savedAccounts.count { acc ->
            val key = acc.jid.trim().substringBefore("/").lowercase()
            val st = accountConnectionStatuses[key]
                ?: if (acc.jid.equals(currentAccount.jid, ignoreCase = true)) focusedStatus else ConnectionStatus.DISCONNECTED
            st == ConnectionStatus.CONNECTED
        }
    }

    val myStories = remember(stories, currentAccount.jid) {
        stories.filter { it.isMine || it.senderJid.equals(currentAccount.jid, ignoreCase = true) }
    }
    val hasMyStories = remember(myStories) { myStories.isNotEmpty() }

    val presenceColor = when (myPresence) {
        UserPresence.ONLINE -> OnlineGreen
        UserPresence.CHAT -> Color(0xFF0D9488)
        UserPresence.AWAY -> AwayAmber
        UserPresence.XA -> Color(0xFFD97706)
        UserPresence.DND -> DndRed
        UserPresence.OFFLINE -> OfflineGray
    }

    val isConnected = focusedStatus == ConnectionStatus.CONNECTED

    var showAccountSwitcher by remember { mutableStateOf(false) }
    var accountToRemove by remember { mutableStateOf<XmppAccount?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        // A. Baris Logo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = XmppDataR.drawable.ic_client_inchat),
                        contentDescription = strings.appLogoDesc,
                        modifier = Modifier.size(28.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = strings.appName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // B. Kartu Akun
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                .testTag("drawer_account_card"),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                // Baris 1 - Identitas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val decodedBitmap = remember(myAvatar) {
                        if (myAvatar != null && myAvatar.isNotEmpty()) {
                            try {
                                BitmapFactory.decodeByteArray(myAvatar, 0, myAvatar.size)
                            } catch (_: Exception) {
                                null
                            }
                        } else null
                    }

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .then(
                                if (onUpdateAvatar != null) {
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable { onUpdateAvatar() }
                                } else Modifier
                            ),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (hasMyStories) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(if (hasMyStories) 2.dp else 0.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (decodedBitmap != null) {
                                Image(
                                    bitmap = decodedBitmap.asImageBitmap(),
                                    contentDescription = strings.profilePhotoDesc,
                                    modifier = Modifier.fillMaxSize(),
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
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (isConnected) presenceColor else OfflineGray)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showAccountSwitcher = !showAccountSwitcher }
                    ) {
                        Text(
                            text = currentAccount.nickname.ifBlank { currentAccount.username },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentAccount.jid.ifBlank { strings.noActiveAccount },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (savedAccounts.size > 1) {
                            Text(
                                text = String.format(strings.accountsOnlineSummaryFormat, onlineAccountsCount, savedAccounts.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (onlineAccountsCount > 0) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { showAccountSwitcher = !showAccountSwitcher },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("drawer_switch_account_btn")
                    ) {
                        Icon(
                            imageVector = if (showAccountSwitcher) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = strings.manageAccountsLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAccountSwitcher) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .background(
                                MaterialTheme.colorScheme.surface,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.savedAccountsHeader,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (savedAccounts.isNotEmpty()) {
                                Text(
                                    text = if (savedAccounts.size > 1) {
                                        String.format(strings.accountsOnlineSummaryFormat, onlineAccountsCount, savedAccounts.size)
                                    } else {
                                        "${savedAccounts.size}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (onlineAccountsCount > 0) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        savedAccounts.forEach { acc ->
                            val isFocused = acc.jid.equals(currentAccount.jid, ignoreCase = true)
                            val accKey = acc.jid.trim().substringBefore("/").lowercase()
                            val accStatus = accountConnectionStatuses[accKey]
                                ?: if (isFocused) focusedStatus else ConnectionStatus.DISCONNECTED
                            val accError = accountConnectionErrors[accKey]
                            val accAvatarBytes = remember(acc.jid, myAvatar) {
                                getAccountAvatar(acc.jid) ?: if (isFocused) myAvatar else null
                            }
                            val accBitmap = remember(accAvatarBytes) {
                                if (accAvatarBytes != null && accAvatarBytes.isNotEmpty()) {
                                    runCatching { BitmapFactory.decodeByteArray(accAvatarBytes, 0, accAvatarBytes.size) }.getOrNull()
                                } else null
                            }
                            val statusDotColor = when {
                                !acc.isActive -> OfflineGray
                                accStatus == ConnectionStatus.CONNECTED -> OnlineGreen
                                accStatus == ConnectionStatus.CONNECTING || accStatus == ConnectionStatus.AUTHENTICATING -> AwayAmber
                                accStatus == ConnectionStatus.ERROR -> DndRed
                                else -> OfflineGray
                            }
                            val accStatusText = when {
                                !acc.isActive -> strings.accountDisabledDesc
                                accStatus == ConnectionStatus.CONNECTED -> strings.statusConnected
                                accStatus == ConnectionStatus.CONNECTING -> strings.statusConnecting
                                accStatus == ConnectionStatus.AUTHENTICATING -> strings.authenticating
                                accStatus == ConnectionStatus.ERROR -> accError?.takeIf { it.isNotBlank() } ?: strings.statusError
                                else -> strings.statusDisconnected
                            }

                            Surface(
                                onClick = {
                                    showAccountSwitcher = false
                                    onSwitchAccount(acc.jid)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .testTag("drawer_account_item_${acc.jid}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isFocused) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.secondaryContainer
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (accBitmap != null) {
                                                Image(
                                                    bitmap = accBitmap.asImageBitmap(),
                                                    contentDescription = acc.jid,
                                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                val init = acc.nickname.ifBlank {
                                                    acc.username.ifBlank { acc.jid.substringBefore("@") }
                                                }
                                                Text(
                                                    text = init.take(1).uppercase(Locale.getDefault()),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isFocused) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(statusDotColor)
                                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.nickname.ifBlank { acc.username.ifBlank { acc.jid } },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = acc.jid,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = accStatusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (accStatus == ConnectionStatus.ERROR && acc.isActive) DndRed else statusDotColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Switch(
                                        checked = acc.isActive,
                                        onCheckedChange = { enabled -> onSetAccountEnabled(acc.jid, enabled) },
                                        modifier = Modifier
                                            .scale(0.75f)
                                            .testTag("drawer_switch_account_${acc.jid}")
                                    )

                                    var showDrawerAccMenu by remember(acc.jid) { mutableStateOf(false) }
                                    Box {
                                        IconButton(
                                            onClick = { showDrawerAccMenu = true },
                                            modifier = Modifier.testTag("drawer_account_menu_${acc.jid}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = strings.accountActionsDesc,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showDrawerAccMenu,
                                            onDismissRequest = { showDrawerAccMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(strings.createStoryAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.AddCircleOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {
                                                    showDrawerAccMenu = false
                                                    showAccountSwitcher = false
                                                    onCreateStory(acc.jid)
                                                },
                                                modifier = Modifier.testTag("drawer_create_story_${acc.jid}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.setStatusAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.RadioButtonChecked,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {
                                                    showDrawerAccMenu = false
                                                    showAccountSwitcher = false
                                                    onSetStatus(acc.jid)
                                                },
                                                modifier = Modifier.testTag("drawer_set_status_${acc.jid}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.editProfileVCardAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Badge,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {
                                                    showDrawerAccMenu = false
                                                    showAccountSwitcher = false
                                                    onEditProfile(acc.jid)
                                                },
                                                modifier = Modifier.testTag("drawer_edit_profile_${acc.jid}")
                                            )
                                            if (acc.isActive && (accStatus == ConnectionStatus.ERROR || accStatus == ConnectionStatus.DISCONNECTED)) {
                                                DropdownMenuItem(
                                                    text = { Text(strings.reconnectAccountAction) },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Default.Refresh,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    onClick = {
                                                        showDrawerAccMenu = false
                                                        onReconnectAccount(acc.jid)
                                                    },
                                                    modifier = Modifier.testTag("drawer_reconnect_account_${acc.jid}")
                                                )
                                            }
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = strings.removeAccountAction,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    showDrawerAccMenu = false
                                                    accountToRemove = acc
                                                },
                                                modifier = Modifier.testTag("drawer_remove_account_${acc.jid}")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )

                        Surface(
                            onClick = {
                                showAccountSwitcher = false
                                onAddAccount()
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.addAccountBtn,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                accountToRemove?.let { targetAcc ->
                    AlertDialog(
                        onDismissRequest = { accountToRemove = null },
                        icon = {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        title = { Text(strings.removeAccountConfirmTitle) },
                        text = {
                            Text(java.lang.String.format(strings.removeAccountConfirmDesc, targetAcc.jid))
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val jid = targetAcc.jid
                                    accountToRemove = null
                                    onRemoveAccount(jid)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text(strings.removeAccountAction)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { accountToRemove = null }) {
                                Text(strings.cancel)
                            }
                        }
                    )
                }
            }
        }
    }
}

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.xmppdata.R as XmppDataR
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OfflineGray
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface
import java.util.Locale

@Composable
fun DrawerBrandHeader(modifier: Modifier = Modifier) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("drawer_brand_header"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            modifier = Modifier
                .size(44.dp)
                .clayCard(
                    cornerRadius = 14.dp,
                    elevation = 6.dp,
                    accentGlow = primaryColor
                )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = XmppDataR.drawable.ic_client_inchat),
                    contentDescription = strings.appLogoDesc,
                    modifier = Modifier.size(30.dp),
                    contentScale = ContentScale.Fit
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val base3dStyle = TextStyle(
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp
            )
            val depthFarColor = lerp(primaryColor, Color.Black, if (isDark) 0.65f else 0.50f)
                .copy(alpha = if (isDark) 0.85f else 0.42f)
            val depthNearColor = lerp(primaryColor, secondaryColor, 0.50f)
                .copy(alpha = if (isDark) 0.72f else 0.55f)
            val highlightBevelColor = Color.White.copy(alpha = if (isDark) 0.32f else 0.85f)
            val faceGradient = remember(primaryColor, secondaryColor, isDark) {
                if (isDark) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFE0F2FE),
                            Color(0xFF7DD3FC),
                            Color(0xFFC4B5FD)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            primaryColor,
                            lerp(primaryColor, secondaryColor, 0.55f),
                            Color(0xFF5B21B6)
                        )
                    )
                }
            }

            Box {
                // Deep 3D extrusion shadow layer
                Text(
                    text = strings.appName,
                    style = base3dStyle,
                    color = depthFarColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset(x = 2.dp, y = 2.2.dp)
                        .clearAndSetSemantics {}
                )
                // Mid 3D extrusion bevel layer
                Text(
                    text = strings.appName,
                    style = base3dStyle,
                    color = depthNearColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset(x = 1.dp, y = 1.1.dp)
                        .clearAndSetSemantics {}
                )
                // Top-left crisp highlight edge
                Text(
                    text = strings.appName,
                    style = base3dStyle,
                    color = highlightBevelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset(x = (-0.6).dp, y = (-0.6).dp)
                        .clearAndSetSemantics {}
                )
                // Glossy 3D foreground face
                Text(
                    text = strings.appName,
                    style = base3dStyle.copy(
                        brush = faceGradient,
                        shadow = Shadow(
                            color = primaryColor.copy(alpha = if (isDark) 0.55f else 0.28f),
                            offset = Offset(1.5f, 3f),
                            blurRadius = 6f
                        )
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = strings.drawerAppTagline,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DrawerAccountHeader(
    currentAccount: XmppAccount,
    connectionStatus: ConnectionStatus,
    myAvatar: ByteArray?,
    savedAccounts: List<XmppAccount> = emptyList(),
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    accountConnectionErrors: Map<String, String?> = emptyMap(),
    accountPresences: Map<String, UserPresence> = emptyMap(),
    accountStatusMessages: Map<String, String> = emptyMap(),
    onSetAccountEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onReconnectAccount: (String) -> Unit = {},
    onCreateStory: (String) -> Unit = {},
    onSetStatus: (String) -> Unit = {},
    onEditProfile: (String) -> Unit = {},
    onEditAccount: (String) -> Unit = {},
    getAccountAvatar: (String) -> ByteArray? = { null },
    avatarRevision: Int = 0,
    showLogo: Boolean = true,
    isAccountSwitcherExpanded: Boolean? = null,
    onAccountSwitcherExpandedChange: ((Boolean) -> Unit)? = null
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val currentKey = currentAccount.jid.trim().substringBefore("/").lowercase()
    val focusedStatus = remember(currentKey, currentAccount.isActive, accountConnectionStatuses, connectionStatus, savedAccounts.size) {
        when {
            !currentAccount.isActive -> ConnectionStatus.DISCONNECTED
            currentKey.isNotBlank() && accountConnectionStatuses.containsKey(currentKey) ->
                accountConnectionStatuses[currentKey] ?: ConnectionStatus.DISCONNECTED
            savedAccounts.size <= 1 -> connectionStatus
            else -> ConnectionStatus.DISCONNECTED
        }
    }
    val onlineAccountsCount = remember(savedAccounts, accountConnectionStatuses, currentKey, focusedStatus) {
        savedAccounts.count { acc ->
            if (!acc.isActive) return@count false
            val key = acc.jid.trim().substringBefore("/").lowercase()
            val st = accountConnectionStatuses[key]
                ?: if (key.isNotBlank() && key == currentKey) focusedStatus else ConnectionStatus.DISCONNECTED
            st == ConnectionStatus.CONNECTED
        }
    }

    var internalAccountSwitcherExpanded by remember { mutableStateOf(false) }
    val showAccountSwitcher = isAccountSwitcherExpanded ?: internalAccountSwitcherExpanded
    val setAccountSwitcherExpanded: (Boolean) -> Unit = { expanded ->
        internalAccountSwitcherExpanded = expanded
        onAccountSwitcherExpandedChange?.invoke(expanded)
    }
    var accountToRemove by remember { mutableStateOf<XmppAccount?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        // A. Baris Logo
        if (showLogo) {
            DrawerBrandHeader()
        }

        // B. Kartu Akun (3D Clay)
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)
                .claySurface(
                    shape = RoundedCornerShape(20.dp),
                    isDark = isDark,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 7.dp,
                    borderWidth = 1.3.dp,
                    cornerRadius = 20.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                )
                .testTag("drawer_account_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                TextButton(
                    onClick = { setAccountSwitcherExpanded(!showAccountSwitcher) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("drawer_switch_account_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.accountsButtonLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = if (showAccountSwitcher) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = strings.manageAccountsLabel,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAccountSwitcher) {
                        Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .background(
                                MaterialTheme.colorScheme.surface,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp)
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
                            val accKey = acc.jid.trim().substringBefore("/").lowercase()
                            key(accKey.ifBlank { acc.jid }) {
                            val isFocused = accKey.isNotBlank() && accKey == currentKey
                            val accStatus = if (!acc.isActive) {
                                ConnectionStatus.DISCONNECTED
                            } else {
                                accountConnectionStatuses[accKey]
                                    ?: if (isFocused) focusedStatus else ConnectionStatus.DISCONNECTED
                            }
                            val accError = accountConnectionErrors[accKey]
                            val accAvatarBytes = remember(acc.jid, myAvatar, avatarRevision, isFocused) {
                                getAccountAvatar(acc.jid) ?: if (isFocused) myAvatar else null
                            }
                            val accBitmap = remember(accAvatarBytes) {
                                if (accAvatarBytes != null && accAvatarBytes.isNotEmpty()) {
                                    runCatching { BitmapFactory.decodeByteArray(accAvatarBytes, 0, accAvatarBytes.size) }.getOrNull()
                                } else null
                            }
                            val accPresence = if (accountPresences.containsKey(accKey)) {
                                accountPresences[accKey]
                            } else {
                                null
                            }
                            val accRawStatusMsg = if (accountStatusMessages.containsKey(accKey)) {
                                accountStatusMessages[accKey]
                            } else {
                                acc.statusMessage
                            }
                            val statusDisplay = resolveAccountStatusDisplay(
                                account = acc,
                                connectionStatus = accStatus,
                                connectionError = accError,
                                presence = accPresence,
                                rawStatusMessage = accRawStatusMsg,
                                strings = strings,
                                offlineColor = OfflineGray
                            )
                            val statusDotColor = statusDisplay.dotColor
                            val accStatusText = statusDisplay.label
                            val accStatusTextColor = statusDisplay.textColor

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .testTag("drawer_account_item_${acc.jid}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                setAccountSwitcherExpanded(false)
                                                onSwitchAccount(acc.jid)
                                            }
                                            .padding(horizontal = 2.dp, vertical = 4.dp),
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

                                    Spacer(modifier = Modifier.width(6.dp))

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
                                            color = accStatusTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    }

                                    var lastToggleMs by remember(accKey) { mutableLongStateOf(0L) }
                                    Switch(
                                        checked = acc.isActive,
                                        onCheckedChange = { enabled ->
                                            val nowMs = android.os.SystemClock.elapsedRealtime()
                                            if (enabled != acc.isActive && nowMs - lastToggleMs > 350L) {
                                                lastToggleMs = nowMs
                                                onSetAccountEnabled(acc.jid, enabled)
                                            }
                                        },
                                        modifier = Modifier
                                            .padding(start = 4.dp)
                                            .testTag("drawer_switch_account_${acc.jid}")
                                    )

                                    var showDrawerAccMenu by remember(accKey) { mutableStateOf(false) }
                                    val runAfterMenuDismiss: (Boolean, () -> Unit) -> Unit = { collapseSwitcher, action ->
                                        if (showDrawerAccMenu) {
                                            showDrawerAccMenu = false
                                            if (collapseSwitcher) {
                                                setAccountSwitcherExpanded(false)
                                            }
                                            action()
                                        }
                                    }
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
                                                    runAfterMenuDismiss(false) { onCreateStory(acc.jid) }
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
                                                    runAfterMenuDismiss(false) { onSetStatus(acc.jid) }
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
                                                    runAfterMenuDismiss(false) { onEditProfile(acc.jid) }
                                                },
                                                modifier = Modifier.testTag("drawer_edit_profile_${acc.jid}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text(strings.editCredentialsAction) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Edit,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                },
                                                onClick = {
                                                    runAfterMenuDismiss(false) { onEditAccount(acc.jid) }
                                                },
                                                modifier = Modifier.testTag("drawer_edit_account_${acc.jid}")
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
                                                        runAfterMenuDismiss(false) { onReconnectAccount(acc.jid) }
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
                                                    runAfterMenuDismiss(false) { accountToRemove = acc }
                                                },
                                                modifier = Modifier.testTag("drawer_remove_account_${acc.jid}")
                                            )
                                        }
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
                    ClayAlertDialog(
                        onDismissRequest = { accountToRemove = null },
                        accentGlow = MaterialTheme.colorScheme.error,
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
                                    setAccountSwitcherExpanded(false)
                                    onRemoveAccount(jid)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("btn_confirm_remove_account")
                            ) {
                                Text(strings.removeAccountAction)
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { accountToRemove = null },
                                modifier = Modifier.testTag("btn_cancel_remove_account")
                            ) {
                                Text(strings.cancel)
                            }
                        }
                    )
                }
            }
        }
    }
}

internal data class AccountStatusDisplay(
    val dotColor: Color,
    val label: String,
    val textColor: Color
)

internal fun resolveAccountStatusDisplay(
    account: XmppAccount,
    connectionStatus: ConnectionStatus,
    connectionError: String?,
    presence: UserPresence?,
    rawStatusMessage: String?,
    strings: com.ndregil.inchat.ui.i18n.AppStrings,
    offlineColor: Color = OfflineGray
): AccountStatusDisplay {
    if (!account.isActive) {
        return AccountStatusDisplay(offlineColor, strings.accountDisabledDesc, offlineColor)
    }
    return when (connectionStatus) {
        ConnectionStatus.CONNECTED -> {
            val effectivePresence = presence ?: UserPresence.ONLINE
            val cleanMessage = rawStatusMessage
                ?.trim()
                ?.takeUnless {
                    it.equals("Active on InChat", ignoreCase = true) ||
                        it.equals("Aktif di InChat", ignoreCase = true)
                }
                .orEmpty()
            val dotColor = when (effectivePresence) {
                UserPresence.ONLINE -> OnlineGreen
                UserPresence.CHAT -> Color(0xFF0D9488)
                UserPresence.AWAY -> AwayAmber
                UserPresence.XA -> Color(0xFFD97706)
                UserPresence.DND -> DndRed
                UserPresence.OFFLINE -> offlineColor
            }
            val presenceLabel = when (effectivePresence) {
                UserPresence.ONLINE -> strings.presenceOnline
                UserPresence.CHAT -> strings.presenceChat
                UserPresence.AWAY -> strings.presenceAway
                UserPresence.XA -> strings.presenceXa
                UserPresence.DND -> strings.presenceDnd
                UserPresence.OFFLINE -> strings.presenceOffline
            }
            val statusText = when {
                effectivePresence != UserPresence.ONLINE && cleanMessage.isNotBlank() ->
                    "$presenceLabel • $cleanMessage"
                cleanMessage.isNotBlank() -> cleanMessage
                effectivePresence != UserPresence.ONLINE -> presenceLabel
                else -> strings.statusConnected
            }
            AccountStatusDisplay(dotColor, statusText, dotColor)
        }
        ConnectionStatus.CONNECTING ->
            AccountStatusDisplay(AwayAmber, strings.statusConnecting, AwayAmber)
        ConnectionStatus.AUTHENTICATING ->
            AccountStatusDisplay(AwayAmber, strings.authenticating, AwayAmber)
        ConnectionStatus.ERROR -> {
            val errLabel = connectionError?.takeIf { it.isNotBlank() } ?: strings.statusError
            AccountStatusDisplay(DndRed, errLabel, DndRed)
        }
        ConnectionStatus.DISCONNECTED ->
            AccountStatusDisplay(offlineColor, strings.statusDisconnected, offlineColor)
    }
}

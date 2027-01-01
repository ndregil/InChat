package com.ndregil.inchat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.unit.sp

@Composable
fun AccountDropdownSelector(
    label: String,
    accounts: List<XmppAccount>,
    selectedAccountJid: String?,
    onSelectAccountJid: (String) -> Unit,
    modifier: Modifier = Modifier,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    testTagPrefix: String = "account_dropdown",
    enabled: Boolean = true,
    labelColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showSingleAccount: Boolean = false,
    placeholder: String? = null,
    showDisplayName: Boolean = false,
    includeAllOption: Boolean = false,
    allOptionLabel: String = "",
    unreadCountByAccount: Map<String, Int> = emptyMap(),
    compact: Boolean = false
) {
    val distinctAccounts = remember(accounts) {
        accounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }
    }
    if (distinctAccounts.isEmpty() || (!showSingleAccount && distinctAccounts.size <= 1)) return

    var expanded by remember { mutableStateOf(false) }
    val showStatusDots = accountConnectionStatuses.isNotEmpty()
    val totalUnread = remember(unreadCountByAccount) { unreadCountByAccount.values.sum() }

    val selectedAccount = remember(selectedAccountJid, distinctAccounts, placeholder, includeAllOption) {
        val candidate = selectedAccountJid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
        if (candidate.isBlank() && (includeAllOption || placeholder != null)) {
            null
        } else {
            distinctAccounts.firstOrNull {
                it.jid.trim().substringBefore("/").equals(candidate, ignoreCase = true)
            } ?: if (!includeAllOption && placeholder == null) distinctAccounts.first() else null
        }
    }
    val selectedClean = remember(selectedAccount) {
        selectedAccount?.jid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
    }
    val selectedUnread = remember(selectedAccount, selectedClean, unreadCountByAccount, totalUnread, includeAllOption) {
        if (selectedAccount == null) {
            if (includeAllOption) totalUnread else 0
        } else {
            unreadCountByAccount[selectedClean] ?: 0
        }
    }
    val selectedStatus = if (selectedAccount != null) accountConnectionStatuses[selectedClean] else null
    val selectedDotColor = when {
        selectedAccount == null || !selectedAccount.isActive -> OfflineGray
        selectedStatus == ConnectionStatus.CONNECTED -> OnlineGreen
        selectedStatus == ConnectionStatus.CONNECTING || selectedStatus == ConnectionStatus.AUTHENTICATING -> AwayAmber
        selectedStatus == ConnectionStatus.ERROR -> DndRed
        else -> OfflineGray
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
                fontWeight = FontWeight.SemiBold
            )
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            val triggerShape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(triggerShape)
                    .clickable(enabled = enabled) { expanded = true }
                    .testTag("${testTagPrefix}_trigger"),
                contentAlignment = Alignment.CenterStart
            ) {
                Surface(
                    shape = triggerShape,
                    color = containerColor,
                    border = BorderStroke(
                        width = if (expanded) 1.5.dp else 1.dp,
                        color = if (expanded) labelColor else borderColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (compact) Modifier else Modifier.heightIn(min = 48.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (compact) 10.dp else 12.dp,
                                vertical = if (compact) 7.dp else 10.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                    ) {
                        if (showStatusDots && selectedAccount != null) {
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 8.dp else 9.dp)
                                    .clip(CircleShape)
                                    .background(selectedDotColor)
                            )
                        }
                        val triggerLabel = when {
                            selectedAccount == null && includeAllOption -> allOptionLabel.ifBlank { placeholder.orEmpty() }
                            selectedAccount == null -> placeholder.orEmpty()
                            showDisplayName -> selectedAccount.nickname.ifBlank {
                                selectedAccount.username.ifBlank { selectedClean }
                            }
                            else -> selectedClean
                        }
                        Text(
                            text = triggerLabel,
                            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            fontSize = if (compact) 12.5.sp else 14.sp,
                            fontWeight = if (selectedAccount != null || includeAllOption) FontWeight.Medium else FontWeight.Normal,
                            color = if (selectedAccount != null || includeAllOption) contentColor else contentColor.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedUnread > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text(
                                    text = if (selectedUnread > 99) "99+" else "$selectedUnread",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = label.ifBlank { triggerLabel },
                            tint = iconTint,
                            modifier = if (compact) Modifier.size(18.dp) else Modifier
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.testTag("${testTagPrefix}_menu")
            ) {
                if (includeAllOption) {
                    val isAllSelected = selectedAccount == null
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = allOptionLabel.ifBlank { placeholder.orEmpty() },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (totalUnread > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = if (totalUnread > 99) "99+" else "$totalUnread",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        },
                        trailingIcon = if (isAllSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            onSelectAccountJid("")
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_all")
                    )
                    HorizontalDivider()
                }

                distinctAccounts.forEach { acc ->
                    val cleanJid = acc.jid.trim().substringBefore("/").lowercase()
                    val isSelected = selectedAccount != null && cleanJid.equals(selectedClean, ignoreCase = true)
                    val accStatus = accountConnectionStatuses[cleanJid]
                    val accUnread = unreadCountByAccount[cleanJid] ?: 0
                    val accDotColor = when {
                        !acc.isActive -> OfflineGray
                        accStatus == ConnectionStatus.CONNECTED -> OnlineGreen
                        accStatus == ConnectionStatus.CONNECTING || accStatus == ConnectionStatus.AUTHENTICATING -> AwayAmber
                        accStatus == ConnectionStatus.ERROR -> DndRed
                        else -> OfflineGray
                    }
                    DropdownMenuItem(
                        leadingIcon = if (showStatusDots) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(accDotColor)
                                )
                            }
                        } else {
                            null
                        },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (showDisplayName) {
                                    val displayName = acc.nickname.ifBlank {
                                        acc.username.ifBlank { cleanJid }
                                    }
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = displayName,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (!displayName.equals(cleanJid, ignoreCase = true)) {
                                            Text(
                                                text = cleanJid,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = cleanJid,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                if (accUnread > 0) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = if (accUnread > 99) "99+" else "$accUnread",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            expanded = false
                            onSelectAccountJid(cleanJid)
                        },
                        modifier = Modifier.testTag("${testTagPrefix}_$cleanJid")
                    )
                }
            }
        }
    }
}

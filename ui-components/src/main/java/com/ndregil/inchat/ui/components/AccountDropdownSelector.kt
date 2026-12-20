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
    showDisplayName: Boolean = false
) {
    val distinctAccounts = remember(accounts) {
        accounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }
    }
    if (distinctAccounts.isEmpty() || (!showSingleAccount && distinctAccounts.size <= 1)) return

    var expanded by remember { mutableStateOf(false) }
    val showStatusDots = accountConnectionStatuses.isNotEmpty()

    val selectedAccount = remember(selectedAccountJid, distinctAccounts, placeholder) {
        val candidate = selectedAccountJid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
        if (candidate.isBlank() && placeholder != null) {
            null
        } else {
            distinctAccounts.firstOrNull {
                it.jid.trim().substringBefore("/").equals(candidate, ignoreCase = true)
            } ?: if (placeholder == null) distinctAccounts.first() else null
        }
    }
    val selectedClean = remember(selectedAccount) {
        selectedAccount?.jid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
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
        verticalArrangement = Arrangement.spacedBy(4.dp)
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
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                border = BorderStroke(
                    width = if (expanded) 1.5.dp else 1.dp,
                    color = if (expanded) {
                        labelColor
                    } else {
                        borderColor
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled) { expanded = true }
                    .testTag("${testTagPrefix}_trigger")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showStatusDots && selectedAccount != null) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(selectedDotColor)
                        )
                    }
                    val triggerLabel = when {
                        selectedAccount == null -> placeholder.orEmpty()
                        showDisplayName -> selectedAccount.nickname.ifBlank {
                            selectedAccount.username.ifBlank { selectedClean }
                        }
                        else -> selectedClean
                    }
                    Text(
                        text = triggerLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedAccount != null) FontWeight.Medium else FontWeight.Normal,
                        color = if (selectedAccount != null) contentColor else contentColor.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = label,
                        tint = iconTint
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.testTag("${testTagPrefix}_menu")
            ) {
                distinctAccounts.forEach { acc ->
                    val cleanJid = acc.jid.trim().substringBefore("/").lowercase()
                    val isSelected = selectedAccount != null && cleanJid.equals(selectedClean, ignoreCase = true)
                    val accStatus = accountConnectionStatuses[cleanJid]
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
                            if (showDisplayName) {
                                val displayName = acc.nickname.ifBlank {
                                    acc.username.ifBlank { cleanJid }
                                }
                                Column {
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
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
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

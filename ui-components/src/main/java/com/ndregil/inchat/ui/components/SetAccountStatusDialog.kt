package com.ndregil.inchat.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.data.model.AutoStatusConfig
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface

@Composable
fun SetAccountStatusDialog(
    accountJid: String,
    isConnected: Boolean,
    initialPresence: UserPresence,
    initialStatusMessage: String,
    initialAutoStatusConfig: AutoStatusConfig = AutoStatusConfig(),
    onSaveStatus: (UserPresence, String, AutoStatusConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var selectedPresence by remember(accountJid, initialPresence) { mutableStateOf(initialPresence) }
    var statusMessage by remember(accountJid, initialStatusMessage) { mutableStateOf(initialStatusMessage) }
    var autoStatusConfig by remember(accountJid, initialAutoStatusConfig) {
        mutableStateOf(initialAutoStatusConfig.normalized())
    }

    val xaColor = remember { Color(0xFFD97706) }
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

    val selectedColor = remember(selectedPresence, presenceOptions) {
        presenceOptions.firstOrNull { it.first == selectedPresence }?.third ?: OnlineGreen
    }

    val focusManager = LocalFocusManager.current
    val dismissSafely = {
        focusManager.clearFocus()
        onDismiss()
    }

    BackHandler(enabled = true) {
        dismissSafely()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismissSafely
            )
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .heightIn(max = 760.dp)
                .claySurface(
                    shape = RoundedCornerShape(24.dp),
                    isDark = isDark,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 12.dp,
                    borderWidth = 1.5.dp,
                    cornerRadius = 24.dp,
                    accentGlow = selectedColor
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("set_status_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.RadioButtonChecked,
                                contentDescription = null,
                                tint = selectedColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.setStatusDialogTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = accountJid,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = dismissSafely,
                        modifier = Modifier.testTag("set_status_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = strings.cancel
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!isConnected) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.setStatusOfflineNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = statusMessage,
                        onValueChange = { statusMessage = it },
                        label = { Text(strings.setStatusMessageLabel) },
                        placeholder = { Text(strings.setStatusMessagePlaceholder) },
                        minLines = 2,
                        maxLines = 3,
                        trailingIcon = {
                            if (statusMessage.isNotEmpty()) {
                                IconButton(
                                    onClick = { statusMessage = "" },
                                    modifier = Modifier.testTag("set_status_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.setStatusClearAction
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("set_status_message_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.setStatusModeLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        presenceOptions.forEach { (presence, label, color) ->
                            val isSelected = selectedPresence == presence
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clayCard(
                                        cornerRadius = 14.dp,
                                        tintColor = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        elevation = if (isSelected) 6.dp else 3.dp,
                                        accentGlow = if (isSelected) color else null,
                                        isSelected = isSelected
                                    )
                                    .clickable { selectedPresence = presence }
                                    .testTag("set_status_option_${presence.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                1.5.dp,
                                                MaterialTheme.colorScheme.surface,
                                                CircleShape
                                            )
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Per-JID Auto Status (Idle) Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clayCard(
                                cornerRadius = 16.dp,
                                tintColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                elevation = 4.dp,
                                accentGlow = if (autoStatusConfig.enabled) MaterialTheme.colorScheme.primary else null,
                                isSelected = autoStatusConfig.enabled
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = if (autoStatusConfig.enabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.autoStatusTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (autoStatusConfig.enabled) {
                                            java.lang.String.format(
                                                strings.autoStatusSummaryFormat,
                                                autoStatusConfig.awayMinutes,
                                                autoStatusConfig.xaMinutes,
                                                autoStatusConfig.dndMinutes
                                            )
                                        } else {
                                            strings.autoStatusOffSummary
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoStatusConfig.enabled,
                                    onCheckedChange = { enabled ->
                                        autoStatusConfig = autoStatusConfig.copy(enabled = enabled)
                                    },
                                    modifier = Modifier.testTag("auto_status_toggle")
                                )
                            }

                            AnimatedVisibility(visible = autoStatusConfig.enabled) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )

                                    AutoStatusStepRow(
                                        dotColor = AwayAmber,
                                        label = strings.presenceAway,
                                        minutes = autoStatusConfig.awayMinutes,
                                        minutesLabel = java.lang.String.format(
                                            strings.autoStatusMinutesFormat,
                                            autoStatusConfig.awayMinutes
                                        ),
                                        decreaseDesc = strings.autoStatusDecreaseDesc,
                                        increaseDesc = strings.autoStatusIncreaseDesc,
                                        canDecrease = autoStatusConfig.awayMinutes > 1,
                                        canIncrease = autoStatusConfig.awayMinutes < 238,
                                        testTagPrefix = "auto_status_away",
                                        onStep = { delta ->
                                            val nextAway = (autoStatusConfig.awayMinutes + delta).coerceIn(1, 238)
                                            autoStatusConfig = autoStatusConfig
                                                .copy(awayMinutes = nextAway)
                                                .normalized()
                                        }
                                    )

                                    AutoStatusStepRow(
                                        dotColor = xaColor,
                                        label = strings.presenceXa,
                                        minutes = autoStatusConfig.xaMinutes,
                                        minutesLabel = java.lang.String.format(
                                            strings.autoStatusMinutesFormat,
                                            autoStatusConfig.xaMinutes
                                        ),
                                        decreaseDesc = strings.autoStatusDecreaseDesc,
                                        increaseDesc = strings.autoStatusIncreaseDesc,
                                        canDecrease = autoStatusConfig.xaMinutes > autoStatusConfig.awayMinutes + 1,
                                        canIncrease = autoStatusConfig.xaMinutes < 239,
                                        testTagPrefix = "auto_status_xa",
                                        onStep = { delta ->
                                            val nextXa = (autoStatusConfig.xaMinutes + delta)
                                                .coerceIn(autoStatusConfig.awayMinutes + 1, 239)
                                            autoStatusConfig = autoStatusConfig
                                                .copy(xaMinutes = nextXa)
                                                .normalized()
                                        }
                                    )

                                    AutoStatusStepRow(
                                        dotColor = DndRed,
                                        label = strings.presenceDnd,
                                        minutes = autoStatusConfig.dndMinutes,
                                        minutesLabel = java.lang.String.format(
                                            strings.autoStatusMinutesFormat,
                                            autoStatusConfig.dndMinutes
                                        ),
                                        decreaseDesc = strings.autoStatusDecreaseDesc,
                                        increaseDesc = strings.autoStatusIncreaseDesc,
                                        canDecrease = autoStatusConfig.dndMinutes > autoStatusConfig.xaMinutes + 1,
                                        canIncrease = autoStatusConfig.dndMinutes < 240,
                                        testTagPrefix = "auto_status_dnd",
                                        onStep = { delta ->
                                            val nextDnd = (autoStatusConfig.dndMinutes + delta)
                                                .coerceIn(autoStatusConfig.xaMinutes + 1, 240)
                                            autoStatusConfig = autoStatusConfig
                                                .copy(dndMinutes = nextDnd)
                                                .normalized()
                                        }
                                    )

                                    Text(
                                        text = strings.autoStatusHelperDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = dismissSafely,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("set_status_cancel_button")
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSaveStatus(
                                selectedPresence,
                                statusMessage.trim(),
                                autoStatusConfig.normalized()
                            )
                            Toast.makeText(context, strings.setStatusSavedSuccess, Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("set_status_save_button")
                    ) {
                        Text(strings.save)
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoStatusStepRow(
    dotColor: Color,
    label: String,
    minutes: Int,
    minutesLabel: String,
    decreaseDesc: String,
    increaseDesc: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    testTagPrefix: String,
    onStep: (Int) -> Unit
) {
    val stepAmount = when {
        minutes >= 60 -> 15
        minutes >= 15 -> 5
        else -> 1
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = {
                val decStep = when {
                    minutes > 60 -> 15
                    minutes > 15 -> 5
                    else -> 1
                }
                onStep(-decStep)
            },
            enabled = canDecrease,
            modifier = Modifier.testTag("${testTagPrefix}_dec")
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = decreaseDesc,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = minutesLabel,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 56.dp)
        )
        IconButton(
            onClick = { onStep(stepAmount) },
            enabled = canIncrease,
            modifier = Modifier.testTag("${testTagPrefix}_inc")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = increaseDesc,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

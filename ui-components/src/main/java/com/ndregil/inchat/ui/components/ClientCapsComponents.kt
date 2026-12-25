package com.ndregil.inchat.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.ClientCaps
import com.ndregil.inchat.data.model.ClientCapsSource
import com.ndregil.inchat.data.model.ClientPlatform
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.clayCard

fun getClientPlatformIcon(platform: ClientPlatform): ImageVector {
    return when (platform) {
        ClientPlatform.ANDROID -> Icons.Default.PhoneAndroid
        ClientPlatform.IOS -> Icons.Default.PhoneIphone
        ClientPlatform.DESKTOP -> Icons.Default.Computer
        ClientPlatform.WEB -> Icons.Default.Language
        ClientPlatform.BOT -> Icons.Default.SmartToy
        ClientPlatform.UNKNOWN -> Icons.Default.Devices
    }
}

fun getClientPlatformColor(platform: ClientPlatform): Color {
    return when (platform) {
        ClientPlatform.ANDROID -> Color(0xFF16A34A) // Green
        ClientPlatform.IOS -> Color(0xFF64748B)     // Slate
        ClientPlatform.DESKTOP -> Color(0xFF4F46E5) // Indigo
        ClientPlatform.WEB -> Color(0xFF0D9488)     // Teal
        ClientPlatform.BOT -> Color(0xFF9333EA)     // Purple
        ClientPlatform.UNKNOWN -> Color(0xFF6B7280) // Gray
    }
}

private val drawableValidationCache = java.util.concurrent.ConcurrentHashMap<Int, Boolean>()

private fun isValidDrawableResource(context: android.content.Context, resId: Int?): Boolean {
    if (resId == null || resId == 0) return false
    return drawableValidationCache.getOrPut(resId) {
        try {
            context.resources.getResourceTypeName(resId) == "drawable"
        } catch (_: Exception) {
            false
        }
    }
}

private fun isValidClientDisplayName(raw: String?): Boolean {
    val clean = raw?.trim().orEmpty()
    return clean.isNotBlank() &&
        !clean.equals("Unknown", ignoreCase = true) &&
        !clean.equals("Tidak diketahui", ignoreCase = true)
}

@Composable
fun ClientCapsIcon(
    platform: ClientPlatform = ClientPlatform.UNKNOWN,
    clientCaps: ClientCaps? = null,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    contentDescription: String? = null,
    showFallbackForUnknown: Boolean = false
) {
    val iconRes = clientCaps?.iconResId
    val effectivePlatform = if (platform != ClientPlatform.UNKNOWN) platform else (clientCaps?.platform ?: ClientPlatform.UNKNOWN)
    val context = LocalContext.current

    val bridge = com.ndregil.inchat.core.ClientRegistryBridge.get()
    val resolvedDrawableRes = remember(iconRes, clientCaps?.clientName, bridge != null) {
        val capsName = clientCaps?.clientName
        when {
            isValidDrawableResource(context, iconRes) -> iconRes
            isValidClientDisplayName(capsName) -> {
                val fallback = bridge?.resolveExactIconRes(capsName!!.trim())
                if (isValidDrawableResource(context, fallback)) fallback else null
            }
            else -> null
        }
    }

    val hasValidName = isValidClientDisplayName(clientCaps?.clientName)
    if (resolvedDrawableRes != null) {
        Image(
            painter = painterResource(id = resolvedDrawableRes),
            contentDescription = contentDescription ?: clientCaps?.clientName?.takeIf { hasValidName } ?: "Client Caps Icon",
            modifier = modifier
        )
    } else if (effectivePlatform != ClientPlatform.UNKNOWN || (hasValidName && showFallbackForUnknown) || showFallbackForUnknown) {
        val icon = getClientPlatformIcon(effectivePlatform)
        val color = tint ?: getClientPlatformColor(effectivePlatform)
        Icon(
            imageVector = icon,
            contentDescription = contentDescription ?: clientCaps?.clientName?.takeIf { hasValidName } ?: "Client Caps Icon",
            tint = color,
            modifier = modifier
        )
    } else {
        return
    }
}

/**
 * Clickable Badge/Chip showing the client icon (registered logo or Computer/Mobile/Devices fallback)
 * and the client/software name when detected (from registry, disco#info, or XEP-0092).
 */
@Composable
fun ClientCapsBadge(
    clientCaps: ClientCaps,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    showFallbackForUnknown: Boolean = false
) {
    val context = LocalContext.current
    val bridge = com.ndregil.inchat.core.ClientRegistryBridge.get()
    val displayClientName = remember(clientCaps.clientName) {
        clientCaps.clientName.trim().takeIf { isValidClientDisplayName(it) }
    }
    val hasValidIcon = remember(clientCaps.iconResId, displayClientName, bridge != null) {
        isValidDrawableResource(context, clientCaps.iconResId) ||
            (displayClientName != null && isValidDrawableResource(context, bridge?.resolveExactIconRes(displayClientName)))
    }
    val hasKnownPlatform = clientCaps.platform != ClientPlatform.UNKNOWN
    val willShowIcon = hasValidIcon || hasKnownPlatform || showFallbackForUnknown
    val willShowLabel = showLabel && displayClientName != null

    // If neither a valid icon nor a valid label will render, hide the badge completely
    if (!willShowIcon && !willShowLabel) {
        return
    }

    val platformColor = getClientPlatformColor(clientCaps.platform)
    val clickableModifier = if (onClick != null) {
        Modifier.clickable { onClick() }
    } else Modifier

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = platformColor.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, platformColor.copy(alpha = 0.35f)),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .then(clickableModifier)
            .testTag("client_caps_badge_${displayClientName ?: clientCaps.platform.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (willShowIcon) {
                ClientCapsIcon(
                    platform = clientCaps.platform,
                    clientCaps = clientCaps,
                    modifier = Modifier.size(15.dp),
                    tint = platformColor,
                    showFallbackForUnknown = showFallbackForUnknown
                )
            }

            if (willShowLabel && displayClientName != null) {
                Text(
                    text = displayClientName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = platformColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Full XEP-0115 Entity Capabilities & Live XEP-0092 Software Version Dialog
 * Strictly decoupled: Client Capability Icon (XEP-0115) and Software Version (XEP-0092) operate independently.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientCapsDialog(
    clientCaps: ClientCaps,
    userName: String,
    targetJid: String = "",
    onQuerySoftwareVersion: ((targetJid: String, onResult: (Result<ClientCaps>) -> Unit) -> Unit)? = null,
    onQuerySoftwareVersionWithRefresh: ((targetJid: String, forceRefresh: Boolean, onResult: (Result<ClientCaps>) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var liveVersionResult by remember(targetJid) { mutableStateOf<ClientCaps?>(null) }
    var isQuerying by remember(targetJid) { mutableStateOf(false) }
    var queryStatusMessage by remember(targetJid) { mutableStateOf<String?>(null) }
    var isLiveVerified by remember(targetJid) { mutableStateOf(false) }
    var queryAttempt by remember(targetJid) { mutableStateOf(0) }
    var forceRefreshNext by remember(targetJid) { mutableStateOf(false) }

    val effectiveCaps = liveVersionResult ?: clientCaps
    val platformColor = getClientPlatformColor(effectiveCaps.platform)
    val canQuery = targetJid.trim().isNotBlank() &&
        (onQuerySoftwareVersionWithRefresh != null || onQuerySoftwareVersion != null)

    fun handleQueryResult(result: Result<ClientCaps>) {
        isQuerying = false
        result.onSuccess { liveInfo ->
            liveVersionResult = liveInfo
            val liveFromVersion = liveInfo.source == ClientCapsSource.VERSION
            isLiveVerified = liveFromVersion
            queryStatusMessage = if (liveFromVersion) {
                null
            } else {
                val reasonText = liveInfo.fallbackErrorMessage?.takeIf { it.isNotBlank() }
                    ?: strings.clientVersionFailed
                val sourceLabel = when (liveInfo.source) {
                    ClientCapsSource.DISCO -> "disco#info"
                    ClientCapsSource.REGISTRY -> "caps presence"
                    else -> "cache"
                }
                "$reasonText (menampilkan data dari $sourceLabel)"
            }
        }.onFailure { err ->
            liveVersionResult = null
            isLiveVerified = false
            val errorText = err.message?.takeIf { it.isNotBlank() } ?: strings.clientVersionFailed
            queryStatusMessage = errorText
        }
    }

    fun triggerQuery(forceRefresh: Boolean) {
        val queryJid = targetJid.trim()
        if (queryJid.isNotBlank() && onQuerySoftwareVersionWithRefresh != null) {
            isQuerying = true
            queryStatusMessage = strings.checkingClientVersion
            onQuerySoftwareVersionWithRefresh(queryJid, forceRefresh) { result ->
                handleQueryResult(result)
            }
        } else if (queryJid.isNotBlank() && onQuerySoftwareVersion != null) {
            isQuerying = true
            queryStatusMessage = strings.checkingClientVersion
            onQuerySoftwareVersion(queryJid) { result ->
                handleQueryResult(result)
            }
        } else {
            queryStatusMessage = strings.clientVersionFailed
        }
    }

    LaunchedEffect(targetJid, queryAttempt) {
        val useForceRefresh = forceRefreshNext
        forceRefreshNext = false
        triggerQuery(useForceRefresh)
    }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        accentGlow = platformColor,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(platformColor.copy(alpha = 0.15f))
                            .border(1.dp, platformColor.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        ClientCapsIcon(
                            platform = effectiveCaps.platform,
                            clientCaps = effectiveCaps,
                            modifier = Modifier.size(24.dp),
                            tint = platformColor,
                            showFallbackForUnknown = true
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = strings.clientInfoTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isLiveVerified) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = strings.verifiedXep0092Desc,
                                    tint = Color(0xFF16A34A),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = userName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = strings.close, modifier = Modifier.size(18.dp))
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isQuerying) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = strings.checkingClientVersion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (queryStatusMessage != null && !isLiveVerified) {
                    val isFallbackData = liveVersionResult != null
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isFallbackData) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = queryStatusMessage.orEmpty(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isFallbackData) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (canQuery) {
                                TextButton(
                                    onClick = {
                                        forceRefreshNext = true
                                        queryAttempt++
                                    },
                                    modifier = Modifier.testTag("btn_inline_retry_caps")
                                ) {
                                    Text(strings.retry, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Live Version or Verified Disco/Registry Fallback Card
                liveVersionResult?.let { ver ->
                    val showAsValidVersion = ver.source == ClientCapsSource.VERSION
                    val detectedFallbackName = ver.clientName.trim().takeIf { name ->
                        name.isNotBlank() &&
                            !name.equals("Unknown", ignoreCase = true) &&
                            !name.equals("Tidak diketahui", ignoreCase = true)
                    }
                    val softwareNameText = if (showAsValidVersion) {
                        ver.softwareName.ifBlank { detectedFallbackName.orEmpty() }.ifBlank { strings.unknownLabel }
                    } else {
                        detectedFallbackName ?: strings.unknownLabel
                    }
                    val versionValueText = if (showAsValidVersion) {
                        ver.version.ifBlank { strings.unknownLabel }
                    } else {
                        strings.unknownLabel
                    }
                    val osValueText = if (showAsValidVersion) {
                        ver.os.ifBlank { strings.unknownLabel }
                    } else {
                        strings.unknownLabel
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clayCard(
                                cornerRadius = 14.dp,
                                tintColor = MaterialTheme.colorScheme.surfaceVariant,
                                elevation = 4.dp,
                                accentGlow = platformColor
                            )
                    ) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${strings.softwareNameLabel}: $softwareNameText",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = platformColor,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                                Text(
                                    text = "${strings.softwareVersionLabel}: $versionValueText",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (showAsValidVersion) FontWeight.Bold else FontWeight.Normal,
                                    color = if (showAsValidVersion) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                                Text(
                                    text = "${strings.operatingSystemLabel}: $osValueText",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (showAsValidVersion) FontWeight.Medium else FontWeight.Normal,
                                    color = if (showAsValidVersion) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_caps_dialog")
            ) {
                Text(strings.close)
            }
        },
        dismissButton = {
            if (canQuery) {
                TextButton(
                    onClick = {
                        forceRefreshNext = true
                        queryAttempt++
                    },
                    enabled = !isQuerying,
                    modifier = Modifier.testTag("btn_retry_caps_query")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (liveVersionResult != null) strings.refreshAction else strings.retry)
                }
            }
        }
    )
}

package com.ndregil.inchat.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OfflineGray
import androidx.compose.ui.graphics.luminance
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.claySurface
import java.util.Locale

data class JidAccordionGroup<T>(
    val accountKey: String,
    val displayAccountJid: String,
    val account: XmppAccount? = null,
    val items: List<T>
)

fun normalizeJidAccordionKey(jid: String?): String =
    jid?.trim()?.substringBefore("/")?.lowercase().orEmpty()

fun <T> groupItemsByAccountJid(
    items: List<T>,
    accountJidSelector: (T) -> String,
    savedAccounts: List<XmppAccount>,
    fallbackAccountJid: String = "",
    includeEmptySavedAccounts: Boolean = false,
    defaultGroupLabel: String = "Default"
): List<JidAccordionGroup<T>> {
    val fallbackKey = normalizeJidAccordionKey(fallbackAccountJid).ifBlank {
        savedAccounts.firstOrNull { it.isActive }?.let { normalizeJidAccordionKey(it.jid) }
            ?: savedAccounts.firstOrNull()?.let { normalizeJidAccordionKey(it.jid) }
            ?: ""
    }
    val accountByKey = LinkedHashMap<String, XmppAccount>()
    savedAccounts.forEach { acc ->
        val k = normalizeJidAccordionKey(acc.jid)
        if (k.isNotBlank() && !accountByKey.containsKey(k)) {
            accountByKey[k] = acc
        }
    }

    val grouped = LinkedHashMap<String, MutableList<T>>()
    val rawDisplayByKey = HashMap<String, String>()
    items.forEach { item ->
        val rawAcct = accountJidSelector(item).trim()
        val key = normalizeJidAccordionKey(rawAcct).ifBlank { fallbackKey }
        if (rawAcct.isNotBlank() && !rawDisplayByKey.containsKey(key)) {
            rawDisplayByKey[key] = rawAcct.substringBefore("/")
        }
        grouped.getOrPut(key) { mutableListOf() }.add(item)
    }

    val orderedKeys = LinkedHashSet<String>()
    accountByKey.keys.forEach { key ->
        if (includeEmptySavedAccounts || grouped.containsKey(key)) {
            orderedKeys.add(key)
        }
    }
    grouped.keys.filter { !orderedKeys.contains(it) }.sorted().forEach { key ->
        orderedKeys.add(key)
    }

    return orderedKeys.map { key ->
        val acct = accountByKey[key]
        val displayJid = acct?.jid?.trim()?.substringBefore("/")?.takeIf { it.isNotBlank() }
            ?: rawDisplayByKey[key]
            ?: fallbackAccountJid.trim().substringBefore("/")
                .takeIf { normalizeJidAccordionKey(it) == key && it.isNotBlank() }
            ?: key.takeIf { it.isNotBlank() }
            ?: defaultGroupLabel
        JidAccordionGroup(
            accountKey = key.ifBlank { "__default__" },
            displayAccountJid = displayJid,
            account = acct,
            items = grouped[key]?.toList() ?: emptyList()
        )
    }
}

@Composable
fun JidAccordionHeader(
    displayAccountJid: String,
    itemCount: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    connectionStatus: ConnectionStatus? = null,
    accountAvatar: ByteArray? = null,
    unreadCount: Int = 0,
    subtitle: String? = null,
    isTopSpacingNeeded: Boolean = false,
    testTag: String = "jid_accordion_header",
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "jid_accordion_chevron"
    )
    val borderColor = if (isExpanded) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }
    val containerColor = if (isExpanded) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val headerShape = RoundedCornerShape(
        topStart = 14.dp,
        topEnd = 14.dp,
        bottomStart = if (isExpanded) 0.dp else 14.dp,
        bottomEnd = if (isExpanded) 0.dp else 14.dp
    )

    val statusDotColor = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> OnlineGreen
        ConnectionStatus.CONNECTING, ConnectionStatus.AUTHENTICATING -> AwayAmber
        ConnectionStatus.ERROR -> DndRed
        ConnectionStatus.DISCONNECTED, null -> OfflineGray
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (isTopSpacingNeeded) 8.dp else 2.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .claySurface(
                    shape = headerShape,
                    isDark = isDark,
                    tintColor = if (isExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    elevation = if (isExpanded) 6.dp else 4.dp,
                    borderWidth = 1.2.dp,
                    cornerRadius = 14.dp,
                    accentGlow = if (isExpanded) MaterialTheme.colorScheme.primary else null,
                    isSelected = isExpanded
                )
                .clickable(onClick = onToggle)
                .testTag(testTag),
            shape = headerShape,
            color = Color.Transparent
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(30.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    val avatarBitmap = rememberAvatarBitmap(accountAvatar)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap,
                                contentDescription = displayAccountJid,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            val initials = remember(displayAccountJid) {
                                displayAccountJid.substringBefore("@").take(2).uppercase(Locale.getDefault())
                                    .ifBlank { "J" }
                            }
                            Text(
                                text = initials,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (connectionStatus != null) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(1.5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayAccountJid,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (unreadCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Badge(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ) {
                        Text(
                            text = if (unreadCount > 99) "99+" else "$unreadCount",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isExpanded) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                    }
                ) {
                    Text(
                        text = "$itemCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isExpanded) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                Box(
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) strings.collapseSectionDesc else strings.expandSectionDesc,
                        tint = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(rotation)
                    )
                }
            }
        }
    }
}

@Composable
fun JidAccordionBodyFrame(
    borderColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .drawBehind {
                val strokePx = 1.dp.toPx()
                val half = strokePx / 2f
                drawLine(
                    color = borderColor,
                    start = Offset(half, 0f),
                    end = Offset(half, size.height),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Butt
                )
                drawLine(
                    color = borderColor,
                    start = Offset(size.width - half, 0f),
                    end = Offset(size.width - half, size.height),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Butt
                )
            }
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        content()
    }
}

@Composable
fun JidAccordionFooterCap(
    borderColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    val bottomShape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(bottomShape)
                .background(backgroundColor)
                .drawBehind {
                    val strokePx = 1.dp.toPx()
                    val half = strokePx / 2f
                    val radius = 14.dp.toPx().coerceAtMost(size.height)
                    val path = Path().apply {
                        moveTo(half, 0f)
                        lineTo(half, size.height - radius)
                        quadraticTo(half, size.height - half, radius, size.height - half)
                        lineTo(size.width - radius, size.height - half)
                        quadraticTo(size.width - half, size.height - half, size.width - half, size.height - radius)
                        lineTo(size.width - half, 0f)
                    }
                    drawPath(
                        path = path,
                        color = borderColor,
                        style = Stroke(width = strokePx)
                    )
                }
        )
    }
}

fun <T> LazyListScope.jidAccordionSections(
    groups: List<JidAccordionGroup<T>>,
    expandedKeys: Map<String, Boolean>,
    onToggleGroup: (String, Boolean) -> Unit,
    sectionTagPrefix: String,
    accountConnectionStatuses: Map<String, ConnectionStatus> = emptyMap(),
    getAccountAvatar: ((String) -> ByteArray?)? = null,
    avatarRevision: Int = 0,
    unreadCountForGroup: (JidAccordionGroup<T>) -> Int = { 0 },
    subtitleForGroup: (JidAccordionGroup<T>) -> String? = { null },
    forceExpandMatching: Boolean = false,
    defaultExpanded: Boolean = false,
    emptySectionText: String,
    itemKey: (JidAccordionGroup<T>, T) -> Any,
    groupHeaderExtraContent: (@Composable LazyItemScope.(JidAccordionGroup<T>) -> Unit)? = null,
    showGroupHeaderExtra: (JidAccordionGroup<T>) -> Boolean = { true },
    groupItemsSelector: ((JidAccordionGroup<T>) -> List<T>)? = null,
    groupEmptyTextSelector: ((JidAccordionGroup<T>) -> String)? = null,
    itemContent: @Composable LazyItemScope.(T) -> Unit
) {
    groups.forEachIndexed { groupIndex, group ->
        val isExpanded = expandedKeys[group.accountKey]
            ?: if (forceExpandMatching) true else defaultExpanded
        val borderColorKey = group.accountKey

        item(key = "${sectionTagPrefix}_acc_header_$borderColorKey") {
            val status = remember(group.accountKey, accountConnectionStatuses) {
                accountConnectionStatuses[group.accountKey]
            }
            val avatar = remember(group.displayAccountJid, avatarRevision) {
                getAccountAvatar?.invoke(group.displayAccountJid)
            }
            JidAccordionHeader(
                displayAccountJid = group.displayAccountJid,
                itemCount = group.items.size,
                isExpanded = isExpanded,
                onToggle = { onToggleGroup(group.accountKey, !isExpanded) },
                connectionStatus = status,
                accountAvatar = avatar,
                unreadCount = unreadCountForGroup(group),
                subtitle = subtitleForGroup(group),
                isTopSpacingNeeded = groupIndex > 0,
                testTag = "accordion_header_${sectionTagPrefix}_${group.accountKey}"
            )
        }

        if (isExpanded) {
            if (groupHeaderExtraContent != null && showGroupHeaderExtra(group)) {
                item(key = "${sectionTagPrefix}_acc_subheader_$borderColorKey") {
                    val borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                    val bodyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.14f)
                    JidAccordionBodyFrame(
                        borderColor = borderColor,
                        backgroundColor = bodyColor
                    ) {
                        groupHeaderExtraContent(group)
                    }
                }
            }

            val displayItems = groupItemsSelector?.invoke(group) ?: group.items
            if (displayItems.isEmpty()) {
                item(key = "${sectionTagPrefix}_acc_empty_$borderColorKey") {
                    val borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                    val bodyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.14f)
                    val emptyText = groupEmptyTextSelector?.invoke(group) ?: emptySectionText
                    JidAccordionBodyFrame(
                        borderColor = borderColor,
                        backgroundColor = bodyColor,
                        modifier = Modifier.animateItem()
                    ) {
                        Text(
                            text = emptyText,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = displayItems,
                    key = { _, item -> "${sectionTagPrefix}_acc_item_${group.accountKey}_${itemKey(group, item)}" }
                ) { _, item ->
                    val borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                    val bodyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.14f)
                    JidAccordionBodyFrame(
                        borderColor = borderColor,
                        backgroundColor = bodyColor,
                        modifier = Modifier.animateItem()
                    ) {
                        itemContent(item)
                    }
                }
            }

            item(key = "${sectionTagPrefix}_acc_footer_$borderColorKey") {
                val borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                val bodyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.14f)
                JidAccordionFooterCap(
                    borderColor = borderColor,
                    backgroundColor = bodyColor
                )
            }
        }
    }
}

package com.ndregil.inchat.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.ui.theme.AwayAmber
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.DndRed
import com.ndregil.inchat.ui.theme.OfflineGray
import com.ndregil.inchat.ui.theme.OnlineGreen
import com.ndregil.inchat.ui.theme.clayOrb
import com.ndregil.inchat.ui.theme.claySurface
import androidx.compose.ui.graphics.luminance
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OccupantRosterSheet(
    occupants: List<RoomOccupant>,
    roomName: String,
    sheetState: SheetState,
    roomJid: String = "",
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onWhisperClick: (RoomOccupant) -> Unit,
    onMentionClick: (RoomOccupant) -> Unit,
    onOpenAdminPanel: () -> Unit,
    onQuerySoftwareVersion: ((targetJid: String, onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit) -> Unit)? = null,
    onQuerySoftwareVersionWithRefresh: ((targetJid: String, forceRefresh: Boolean, onResult: (Result<com.ndregil.inchat.data.model.ClientCaps>) -> Unit) -> Unit)? = null,
    onViewProfile: ((RoomOccupant) -> Unit)? = null,
    onGrantOwnership: ((targetJid: String) -> Unit)? = null,
    onGrantAdmin: ((targetJid: String) -> Unit)? = null,
    onGrantModerator: ((targetNickname: String) -> Unit)? = null,
    onGrantMembership: ((targetJid: String) -> Unit)? = null,
    onGrantVoice: ((targetNickname: String) -> Unit)? = null,
    onRevokeVoice: ((targetNickname: String) -> Unit)? = null,
    onKickUser: ((targetNickname: String, reason: String?) -> Unit)? = null,
    onBanUser: ((targetJid: String, reason: String?) -> Unit)? = null,
    myFallbackRole: OccupantRole = OccupantRole.NONE,
    myFallbackAffiliation: OccupantAffiliation = OccupantAffiliation.NONE
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var selectedCapsOccupant by remember { mutableStateOf<RoomOccupant?>(null) }
    var selectedActionOccupant by remember { mutableStateOf<RoomOccupant?>(null) }
    var returnToActionOccupant by remember { mutableStateOf<RoomOccupant?>(null) }

    val myOccupant = remember(occupants) { occupants.find { it.isMe } }
    val effectiveMyRole = myOccupant?.role ?: myFallbackRole
    val effectiveMyAffiliation = myOccupant?.affiliation ?: myFallbackAffiliation
    val isMyUserOwner = effectiveMyRole == OccupantRole.OWNER || effectiveMyAffiliation == OccupantAffiliation.OWNER
    val isMyUserAdmin = !isMyUserOwner && (effectiveMyRole == OccupantRole.ADMIN || effectiveMyAffiliation == OccupantAffiliation.ADMIN)
    val isOwnerOrAdmin = isMyUserOwner || isMyUserAdmin

    var searchQuery by remember { mutableStateOf("") }
    var selectedRoleFilter by remember { mutableStateOf<String?>(null) } // null = All, "admin" = Owner/Admin/Moderator, "member" = Member/Participant, "visitor" = Visitor

    val (onlineCount, awayCount, dndCount) = remember(occupants) {
        var online = 0
        var away = 0
        var dnd = 0
        for (occ in occupants) {
            when (occ.presence) {
                UserPresence.ONLINE, UserPresence.CHAT -> online++
                UserPresence.AWAY, UserPresence.XA -> away++
                UserPresence.DND -> dnd++
                UserPresence.OFFLINE -> {}
            }
        }
        Triple(online, away, dnd)
    }

    val filteredOccupants = remember(occupants, searchQuery, selectedRoleFilter) {
        val trimmedQuery = searchQuery.trim()
        val seenNicknames = HashSet<String>(occupants.size * 2)
        val filtered = ArrayList<RoomOccupant>(occupants.size)
        for (occ in occupants) {
            val matchesSearch = trimmedQuery.isEmpty() ||
                occ.nickname.contains(trimmedQuery, ignoreCase = true) ||
                occ.statusText.contains(trimmedQuery, ignoreCase = true) ||
                occ.jid.contains(trimmedQuery, ignoreCase = true)
            if (!matchesSearch) continue

            val matchesRole = when (selectedRoleFilter) {
                "admin" -> occ.role == OccupantRole.OWNER || occ.role == OccupantRole.ADMIN || occ.role == OccupantRole.MODERATOR || occ.affiliation == OccupantAffiliation.OWNER || occ.affiliation == OccupantAffiliation.ADMIN
                "member" -> occ.role == OccupantRole.PARTICIPANT || occ.role == OccupantRole.MEMBER
                "visitor" -> occ.role == OccupantRole.VISITOR
                else -> true
            }
            if (matchesRole && seenNicknames.add(occ.nickname)) {
                filtered.add(occ)
            }
        }
        filtered.sortWith(
            compareBy<RoomOccupant> { occupant ->
                val isOwner = occupant.role == OccupantRole.OWNER || occupant.affiliation == OccupantAffiliation.OWNER
                val isAdmin = !isOwner && (occupant.role == OccupantRole.ADMIN || occupant.affiliation == OccupantAffiliation.ADMIN)
                val isModerator = !isOwner && !isAdmin && (occupant.role == OccupantRole.MODERATOR)
                when {
                    isOwner -> 0
                    isAdmin -> 1
                    isModerator -> 2
                    else -> 3
                }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nickname }
        )
        filtered
    }

    val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .claySurface(
                    shape = RoundedCornerShape(24.dp),
                    isDark = isClayDark,
                    tintColor = MaterialTheme.colorScheme.surface,
                    elevation = 12.dp,
                    borderWidth = 1.4.dp,
                    cornerRadius = 24.dp,
                    accentGlow = MaterialTheme.colorScheme.primary
                ),
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${strings.roomOccupantsPrefix} ($roomName)",
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (isOwnerOrAdmin) {
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onOpenAdminPanel()
                                },
                                modifier = Modifier.size(width = 32.dp, height = 36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = strings.adminPanelDesc,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.size(width = 32.dp, height = 36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = strings.refreshAction,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(width = 32.dp, height = 36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.close,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Presence counters summary bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresenceCounterBadge(color = OnlineGreen, count = onlineCount, label = strings.presenceOnlineBadge)
                PresenceCounterBadge(color = AwayAmber, count = awayCount, label = strings.presenceAwayBadge)
                PresenceCounterBadge(color = DndRed, count = dndCount, label = strings.presenceDndBadge)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${strings.totalLabel}: ${occupants.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Compact Search input field
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .height(36.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = strings.searchNickOrStatusPlaceholder,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_occupants_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = strings.close,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Compact Role filter chips
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedRoleFilter == null,
                            onClick = { selectedRoleFilter = null },
                            label = { Text("${strings.filterAllCountPrefix} (${occupants.size})", fontSize = 11.5.sp, maxLines = 1) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedRoleFilter == "admin",
                            onClick = { selectedRoleFilter = "admin" },
                            label = { Text(strings.filterAdminOwner, fontSize = 11.5.sp, maxLines = 1) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedRoleFilter == "member",
                            onClick = { selectedRoleFilter = "member" },
                            label = { Text(strings.filterParticipant, fontSize = 11.5.sp, maxLines = 1) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedRoleFilter == "visitor",
                            onClick = { selectedRoleFilter = "visitor" },
                            label = { Text(strings.filterVisitor, fontSize = 11.5.sp, maxLines = 1) },
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                items(filteredOccupants, key = { it.nickname }) { occupant ->
                    OccupantItemRow(
                        occupant = occupant,
                        isOwnerOrAdmin = isOwnerOrAdmin,
                        onWhisper = { onWhisperClick(occupant) },
                        onMention = { onMentionClick(occupant) },
                        onViewCaps = { selectedCapsOccupant = occupant },
                        onOccupantClick = { selectedActionOccupant = occupant }
                    )
                }
            }
            }
        }
    }

    selectedCapsOccupant?.let { occupant ->
        val resolvedTargetJid = occupant.fullJid.ifBlank {
            if (roomJid.isNotBlank() && occupant.nickname.isNotBlank()) {
                "$roomJid/${occupant.nickname}"
            } else occupant.jid
        }
        ClientCapsDialog(
            clientCaps = occupant.clientCaps,
            userName = "${occupant.nickname} (${occupant.jid.ifBlank { strings.mucOccupantLabel }})",
            targetJid = resolvedTargetJid,
            onQuerySoftwareVersion = onQuerySoftwareVersion,
            onQuerySoftwareVersionWithRefresh = onQuerySoftwareVersionWithRefresh,
            onDismiss = {
                selectedCapsOccupant = null
                returnToActionOccupant?.let { prev ->
                    selectedActionOccupant = prev
                    returnToActionOccupant = null
                }
            }
        )
    }

    selectedActionOccupant?.let { occupant ->
        OccupantActionDialog(
            occupant = occupant,
            myOccupant = myOccupant,
            myFallbackRole = myFallbackRole,
            myFallbackAffiliation = myFallbackAffiliation,
            onDismiss = { selectedActionOccupant = null },
            onWhisper = {
                onWhisperClick(occupant)
                selectedActionOccupant = null
                onDismiss()
            },
            onMention = {
                onMentionClick(occupant)
                selectedActionOccupant = null
            },
            onViewCaps = {
                returnToActionOccupant = occupant
                selectedCapsOccupant = occupant
                selectedActionOccupant = null
            },
            onViewProfile = onViewProfile?.let { callback ->
                {
                    callback(occupant)
                    selectedActionOccupant = null
                }
            },
            onGrantOwnership = { jid ->
                onGrantOwnership?.invoke(jid)
                selectedActionOccupant = null
            },
            onGrantAdmin = { jid ->
                onGrantAdmin?.invoke(jid)
                selectedActionOccupant = null
            },
            onGrantModerator = { nick ->
                onGrantModerator?.invoke(nick)
                selectedActionOccupant = null
            },
            onGrantMembership = { jid ->
                onGrantMembership?.invoke(jid)
                selectedActionOccupant = null
            },
            onGrantVoice = { nick ->
                onGrantVoice?.invoke(nick)
                selectedActionOccupant = null
            },
            onRevokeVoice = { nick ->
                onRevokeVoice?.invoke(nick)
                selectedActionOccupant = null
            },
            onKickUser = { nick, reason ->
                onKickUser?.invoke(nick, reason)
                selectedActionOccupant = null
            },
            onBanUser = { jid, reason ->
                onBanUser?.invoke(jid, reason)
                selectedActionOccupant = null
            }
        )
    }
}

@Composable
fun OccupantItemRow(
    occupant: RoomOccupant,
    isOwnerOrAdmin: Boolean = false,
    onWhisper: () -> Unit,
    onMention: () -> Unit,
    onViewCaps: () -> Unit = {},
    onOccupantClick: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val presenceColor = when (occupant.presence) {
        UserPresence.ONLINE -> OnlineGreen
        UserPresence.CHAT -> Color(0xFF0D9488)
        UserPresence.AWAY -> AwayAmber
        UserPresence.XA -> Color(0xFFD97706)
        UserPresence.DND -> DndRed
        UserPresence.OFFLINE -> OfflineGray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onOccupantClick() }
            .padding(vertical = 4.dp, horizontal = 4.dp)
            .testTag("occupant_${occupant.nickname}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isItemDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        // Avatar + presence status dot with clay orb highlight
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clayOrb(
                        shape = CircleShape,
                        ringColor = presenceColor,
                        isDark = isItemDark,
                        elevation = 4.dp
                    )
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                val avatarRequest = rememberAvatarImageRequest(occupant.avatarKey)
                if (avatarRequest != null) {
                    coil.compose.AsyncImage(
                        model = avatarRequest,
                        contentDescription = String.format(strings.avatarOfUserFormat, occupant.nickname),
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Text(
                        text = occupant.nickname.take(2).uppercase(Locale.getDefault()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(presenceColor)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            val contactFontSizeSp = com.ndregil.inchat.ui.theme.LocalThemePreferences.current.contactFontSizeSp
            val compactNickSizeSp = (contactFontSizeSp - 1.5f).coerceAtLeast(12.5f)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = occupant.nickname,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = compactNickSizeSp.sp,
                    lineHeight = (compactNickSizeSp * 1.15f).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (occupant.isMe) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.youBadgeParens,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // Role / affiliation badge (kept visible by truncating long nicknames above)
                val isOwnerBadge = occupant.role == OccupantRole.OWNER || occupant.affiliation == OccupantAffiliation.OWNER
                val isAdminBadge = !isOwnerBadge && (occupant.role == OccupantRole.ADMIN || occupant.affiliation == OccupantAffiliation.ADMIN)
                val isModeratorBadge = !isOwnerBadge && !isAdminBadge && occupant.role == OccupantRole.MODERATOR
                if (isOwnerBadge) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFFEF3C7))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(9.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = strings.roleOwner,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            color = Color(0xFF92400E),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else if (isAdminBadge) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFE0E7FF))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(9.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = strings.roleAdmin,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            color = Color(0xFF3730A3),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else if (isModeratorBadge) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFCCFBF1))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.AdminPanelSettings, contentDescription = null, tint = Color(0xFF0D9488), modifier = Modifier.size(9.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = strings.roleModerator,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            color = Color(0xFF0F766E),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Real JID display
            if (isOwnerOrAdmin && occupant.jid.isNotBlank()) {
                Text(
                    text = occupant.jid,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(1.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Client Caps Badge (Clickable to view XEP-0115 info; falls back to Computer/Mobile icon if unregistered/rejected)
                ClientCapsBadge(
                    clientCaps = occupant.clientCaps,
                    onClick = onViewCaps,
                    showLabel = true,
                    showFallbackForUnknown = true
                )

                val displayStatus = remember(occupant.statusText, occupant.nickname, occupant.presence, strings) {
                    val raw = occupant.statusText.ifBlank {
                        when (occupant.presence) {
                            UserPresence.ONLINE -> strings.presenceOnlineBadge
                            UserPresence.CHAT -> strings.presenceChat
                            UserPresence.AWAY -> strings.presenceAwayBadge
                            UserPresence.XA -> strings.presenceXa
                            UserPresence.DND -> strings.presenceDndBadge
                            UserPresence.OFFLINE -> strings.presenceOffline
                        }
                    }
                    // Remove prepended nickname if present (common in MUC statuses)
                    if (raw.startsWith(occupant.nickname, ignoreCase = true)) {
                        raw.substring(occupant.nickname.length).trim().removePrefix("is ").removePrefix(": ").ifBlank { 
                            when (occupant.presence) {
                                UserPresence.ONLINE -> strings.presenceOnlineBadge
                                UserPresence.CHAT -> strings.presenceChat
                                UserPresence.AWAY -> strings.presenceAwayBadge
                                UserPresence.XA -> strings.presenceXa
                                UserPresence.DND -> strings.presenceDndBadge
                                UserPresence.OFFLINE -> strings.presenceOffline
                            }
                        }
                    } else {
                        raw
                    }
                }

                Text(
                    text = displayStatus,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            IconButton(
                onClick = onOccupantClick,
                modifier = Modifier
                    .size(width = 26.dp, height = 34.dp)
                    .testTag("occupant_menu_${occupant.nickname}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = strings.moderationOptionsDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OccupantActionDialog(
    occupant: RoomOccupant,
    myOccupant: RoomOccupant?,
    onDismiss: () -> Unit,
    onWhisper: () -> Unit,
    onMention: () -> Unit,
    onViewCaps: () -> Unit = {},
    onViewProfile: (() -> Unit)? = null,
    onGrantOwnership: (String) -> Unit,
    onGrantAdmin: (String) -> Unit,
    onGrantModerator: (String) -> Unit,
    onGrantMembership: (String) -> Unit,
    onGrantVoice: (String) -> Unit,
    onRevokeVoice: (String) -> Unit,
    onKickUser: (String, String?) -> Unit,
    onBanUser: (String, String?) -> Unit,
    myFallbackRole: OccupantRole = OccupantRole.NONE,
    myFallbackAffiliation: OccupantAffiliation = OccupantAffiliation.NONE
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    var showKickReasonDialog by remember { mutableStateOf(false) }
    var showBanReasonDialog by remember { mutableStateOf(false) }
    var reasonInput by remember { mutableStateOf("") }

    val effectiveRole = myOccupant?.role ?: myFallbackRole
    val effectiveAffiliation = myOccupant?.affiliation ?: myFallbackAffiliation
    val isMyOwner = effectiveRole == OccupantRole.OWNER || effectiveAffiliation == OccupantAffiliation.OWNER
    val isMyAdmin = !isMyOwner && (effectiveRole == OccupantRole.ADMIN || effectiveAffiliation == OccupantAffiliation.ADMIN)
    val isMyModerator = !isMyOwner && !isMyAdmin && effectiveRole == OccupantRole.MODERATOR
    val isMyOwnerOrAdmin = isMyOwner || isMyAdmin
    val canModerate = isMyOwnerOrAdmin || isMyModerator

    val isTargetOwner = occupant.role == OccupantRole.OWNER || occupant.affiliation == OccupantAffiliation.OWNER
    val isTargetAdmin = !isTargetOwner && (occupant.role == OccupantRole.ADMIN || occupant.affiliation == OccupantAffiliation.ADMIN)
    val isTargetModerator = !isTargetOwner && !isTargetAdmin && occupant.role == OccupantRole.MODERATOR
    val canActOnTarget = when {
        occupant.isMe -> false
        isMyOwner -> true
        isMyAdmin -> !isTargetOwner && !isTargetAdmin
        isMyModerator -> !isTargetOwner && !isTargetAdmin && !isTargetModerator
        else -> false
    }

    if (showKickReasonDialog) {
        ClayAlertDialog(
            onDismissRequest = { showKickReasonDialog = false },
            title = { Text("${strings.kickUserTitlePrefix} ${occupant.nickname}") },
            text = {
                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it },
                    label = { Text(strings.kickReasonLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onKickUser(occupant.nickname, reasonInput.ifBlank { strings.kickDefaultReason })
                        showKickReasonDialog = false
                    }
                ) {
                    Text(strings.kickAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showKickReasonDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showBanReasonDialog) {
        ClayAlertDialog(
            onDismissRequest = { showBanReasonDialog = false },
            accentGlow = MaterialTheme.colorScheme.error,
            title = { Text("${strings.banOutcastTitlePrefix} ${occupant.nickname}") },
            text = {
                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it },
                    label = { Text(strings.banReasonLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBanUser(occupant.jid.ifBlank { occupant.nickname }, reasonInput.ifBlank { strings.banDefaultReason })
                        showBanReasonDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.banUserBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBanReasonDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    ClayAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarRequest = rememberAvatarImageRequest(occupant.avatarKey)
                    if (avatarRequest != null) {
                        coil.compose.AsyncImage(
                            model = avatarRequest,
                            contentDescription = String.format(strings.avatarOfUserFormat, occupant.nickname),
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = occupant.nickname.take(2).uppercase(Locale.getDefault()),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(occupant.nickname, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("${strings.roleLabel}: ${occupant.role} | ${strings.affiliationLabel}: ${occupant.affiliation}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (canModerate) {
                    // Real JID section
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.realJidLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = occupant.jid.ifBlank { strings.anonymousResourceJid },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (occupant.jid.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(occupant.jid))
                                        Toast.makeText(context, strings.realJidCopiedToast, Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = strings.copyJidDesc, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Quick Interactivity
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!occupant.isMe) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onWhisper,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_occupant_whisper"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChatBubbleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.whisper,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onMention,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_occupant_mention"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AlternateEmail,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.mentionPrefix,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onViewCaps,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_occupant_view_caps"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.checkClientVersionMenu,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (onViewProfile != null) {
                        OutlinedButton(
                            onClick = onViewProfile,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_occupant_view_profile"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.memberProfileInfoMenu,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Moderation Section for Owners / Admins / Moderators (XEP-0045)
                if (canModerate && canActOnTarget) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isMyOwnerOrAdmin) strings.moderationActionsHeader else strings.moderationOptionsDesc,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Owner & Admin affiliations (Owner only)
                        if (isMyOwner) {
                            AssistChip(
                                onClick = { onGrantOwnership(occupant.jid.ifBlank { occupant.nickname }) },
                                label = { Text(strings.roleOwner) },
                                leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("occupant_mod_owner_chip")
                            )
                            AssistChip(
                                onClick = { onGrantAdmin(occupant.jid.ifBlank { occupant.nickname }) },
                                label = { Text(strings.roleAdmin) },
                                leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("occupant_mod_admin_chip")
                            )
                        }
                        // Moderator role (Owner & Admin only)
                        if (isMyOwnerOrAdmin) {
                            AssistChip(
                                onClick = { onGrantModerator(occupant.nickname) },
                                label = { Text(strings.roleModerator) },
                                leadingIcon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("occupant_mod_moderator_chip")
                            )
                        }
                        // Member affiliation (Owner, Admin, Moderator)
                        AssistChip(
                            onClick = { onGrantMembership(occupant.jid.ifBlank { occupant.nickname }) },
                            label = { Text(strings.roleMember) },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.testTag("occupant_mod_member_chip")
                        )
                        // Voice control (Owner, Admin, Moderator)
                        if (occupant.role == OccupantRole.VISITOR) {
                            AssistChip(
                                onClick = { onGrantVoice(occupant.nickname) },
                                label = { Text(strings.grantVoiceChip) },
                                leadingIcon = { Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("occupant_mod_voice_chip")
                            )
                        } else {
                            AssistChip(
                                onClick = { onRevokeVoice(occupant.nickname) },
                                label = { Text(strings.revokeVoiceChip) },
                                leadingIcon = { Icon(Icons.Default.MicOff, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.testTag("occupant_mod_voice_chip")
                            )
                        }

                        // Kick (Owner, Admin, Moderator)
                        AssistChip(
                            onClick = { showKickReasonDialog = true },
                            label = { Text(strings.kickAction) },
                            leadingIcon = { Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.testTag("occupant_mod_kick_chip")
                        )
                        // Ban / Outcast (Owner & Admin only — Moderator cannot Ban)
                        if (isMyOwnerOrAdmin) {
                            AssistChip(
                                onClick = { showBanReasonDialog = true },
                                label = { Text(strings.banOutcastChip) },
                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("occupant_mod_ban_chip")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
private fun PresenceCounterBadge(color: Color, count: Int, label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(0.6.dp, color.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = "$count $label",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}


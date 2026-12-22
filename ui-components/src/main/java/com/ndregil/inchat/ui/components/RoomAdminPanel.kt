package com.ndregil.inchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ndregil.inchat.data.model.DiscoveredItem
import com.ndregil.inchat.data.model.MucAffiliate
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.RoomServerConfig
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import com.ndregil.inchat.ui.theme.clayBackdrop
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.clayOrb
import com.ndregil.inchat.ui.theme.claySurface
import androidx.compose.ui.graphics.luminance
import org.jivesoftware.smackx.muc.RoomInfo
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomAdminPanel(
    roomJid: String,
    roomName: String,
    occupants: List<RoomOccupant>,
    initialInfo: RoomInfo?,
    isLoadingConfig: Boolean = false,
    ownersList: List<MucAffiliate> = emptyList(),
    adminsList: List<MucAffiliate> = emptyList(),
    membersList: List<MucAffiliate> = emptyList(),
    outcastsList: List<MucAffiliate> = emptyList(),
    isLoadingAffiliations: Boolean = false,
    onDismiss: () -> Unit,
    onLoadAffiliations: () -> Unit = {},
    onSaveConfig: (
        roomName: String?,
        description: String?,
        subject: String?,
        isPersistent: Boolean,
        isPublic: Boolean,
        isMembersOnly: Boolean,
        isModerated: Boolean,
        allowSubjectChange: Boolean,
        password: String?,
        maxUsers: Int?,
        enableLogging: Boolean,
        allowInvites: Boolean,
        whois: String?
    ) -> Unit,
    onUpdateTopic: (String) -> Unit = {},
    onGrantModerator: (String) -> Unit,
    onRevokeModerator: (String) -> Unit,
    onGrantMembership: (String) -> Unit,
    onRevokeMembership: (String) -> Unit,
    onGrantAdmin: (String) -> Unit,
    onRevokeAdmin: (String) -> Unit,
    onGrantOwnership: (String) -> Unit = {},
    onRevokeOwnership: (String) -> Unit = {},
    onGrantNone: (String) -> Unit = {},
    onGrantVoice: (String) -> Unit = {},
    onRevokeVoice: (String) -> Unit = {},
    onBanUser: (String, String?) -> Unit,
    onUnbanUser: (String) -> Unit = {},
    onKickUser: (String, String?) -> Unit,
    moderationMessages: List<com.ndregil.inchat.data.model.XmppMessage> = emptyList(),
    onUpdateNickname: (String) -> Unit = {},
    onUpdateNicknameWithResult: ((String, (Boolean, String) -> Unit) -> Unit)? = null,
    onUpdateRoomAvatar: (android.net.Uri) -> Unit = {},
    roomAvatar: ByteArray? = null,
    myRole: OccupantRole = OccupantRole.NONE,
    myAffiliation: OccupantAffiliation = OccupantAffiliation.NONE,
    initialTab: Int = 0,
    initialServerConfig: RoomServerConfig? = null,
    fallbackSubject: String = "",
    fallbackPassword: String = "",
    fallbackMyNickname: String = "",
    discoParticipants: List<DiscoveredItem> = emptyList(),
    discoParticipantsCount: Int? = null,
    discoParticipantsError: String? = null,
    isLoadingDiscoParticipants: Boolean = false,
    onLoadDiscoParticipants: () -> Unit = {}
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) } // 0 = Config, 1 = Partisipan, 2 = Daftar Afiliasi, 3 = Moderasi

    LaunchedEffect(roomJid) {
        onLoadAffiliations()
    }

    LaunchedEffect(roomJid, selectedTab) {
        if (selectedTab == 1) {
            onLoadDiscoParticipants()
        }
    }

    val myOccupant = occupants.find { it.isMe }
    val (effectiveRole, effectiveAffiliation) = resolveAdminPrivilege(
        myOccupant = myOccupant,
        fallbackRole = myRole,
        fallbackAffiliation = myAffiliation
    )
    val isOwner = effectiveRole == OccupantRole.OWNER || effectiveAffiliation == OccupantAffiliation.OWNER
    val isAdmin = !isOwner && (effectiveRole == OccupantRole.ADMIN || effectiveAffiliation == OccupantAffiliation.ADMIN)
    val isModerator = !isOwner && !isAdmin && effectiveRole == OccupantRole.MODERATOR
    val isOwnerOrAdmin = isOwner || isAdmin ||
            (occupants.isEmpty() && myRole == OccupantRole.NONE && myAffiliation == OccupantAffiliation.NONE && (ownersList.isNotEmpty() || adminsList.isNotEmpty()))

    val isClayDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clayBackdrop(
                    isDark = isClayDark,
                    primary = MaterialTheme.colorScheme.primary,
                    secondary = MaterialTheme.colorScheme.secondary,
                    tertiary = MaterialTheme.colorScheme.tertiary,
                    baseColor = MaterialTheme.colorScheme.background
                ),
            color = Color.Transparent
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = strings.close)
                                }
                            },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${strings.adminPanelTitlePrefix} $roomName",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        )
                        ScrollableTabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = MaterialTheme.colorScheme.surface,
                            edgePadding = 12.dp
                        ) {
                            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }) {
                                Text(
                                    if (isOwner) strings.tabConfig else strings.roomSubjectHeader,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                    fontSize = 13.sp
                                )
                            }
                            Tab(selected = selectedTab == 1, onClick = {
                                selectedTab = 1
                                onLoadDiscoParticipants()
                            }) {
                                Text(strings.tabParticipants, modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp), fontSize = 13.sp)
                            }
                            Tab(selected = selectedTab == 2, onClick = {
                                selectedTab = 2
                                onLoadAffiliations()
                            }) {
                                Text(strings.tabAffiliationsList, modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp), fontSize = 13.sp)
                            }
                            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }) {
                                Text(strings.tabModeration, modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp), fontSize = 13.sp)
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp)
                ) {
                    when (selectedTab) {
                        0 -> RoomConfigurationContent(
                            initialInfo = initialInfo,
                            initialServerConfig = initialServerConfig,
                            fallbackRoomName = roomName,
                            fallbackSubject = fallbackSubject,
                            fallbackPassword = fallbackPassword,
                            fallbackMyNickname = fallbackMyNickname,
                            isLoading = isLoadingConfig,
                            isPersonalOnly = false,
                            myRole = effectiveRole,
                            myAffiliation = effectiveAffiliation,
                            roomAvatar = roomAvatar,
                            onUpdateRoomAvatar = onUpdateRoomAvatar,
                            onUpdateNickname = onUpdateNickname,
                            onUpdateNicknameWithResult = onUpdateNicknameWithResult,
                            roomJid = roomJid,
                            onUpdateTopic = onUpdateTopic,
                            onSaveConfig = { name, desc, subj, persistent, public, membersOnly, moderated, allowSubjChange, pwd, notifMode, maxUsers, enableLogging, allowInvites, whois ->
                                onSaveConfig(name, desc, subj, persistent, public, membersOnly, moderated, allowSubjChange, pwd, maxUsers, enableLogging, allowInvites, whois)
                            }
                        )
                        1 -> ParticipantsTab(
                            occupants = occupants,
                            roomJid = roomJid,
                            isOwner = isOwner,
                            isAdmin = isAdmin,
                            isModerator = isModerator,
                            isOwnerOrAdmin = isOwnerOrAdmin,
                            discoParticipants = discoParticipants,
                            discoParticipantsCount = discoParticipantsCount,
                            discoParticipantsError = discoParticipantsError,
                            isLoadingDiscoParticipants = isLoadingDiscoParticipants,
                            onRefreshDiscoParticipants = onLoadDiscoParticipants,
                            onGrantModerator = onGrantModerator,
                            onRevokeModerator = onRevokeModerator,
                            onGrantMembership = onGrantMembership,
                            onRevokeMembership = onRevokeMembership,
                            onGrantAdmin = onGrantAdmin,
                            onRevokeAdmin = onRevokeAdmin,
                            onGrantOwnership = onGrantOwnership,
                            onRevokeOwnership = onRevokeOwnership,
                            onGrantVoice = onGrantVoice,
                            onRevokeVoice = onRevokeVoice,
                            onBanUser = onBanUser,
                            onKickUser = onKickUser
                        )
                        2 -> AffiliationsManagementTab(
                            roomJid = roomJid,
                            ownersList = ownersList,
                            adminsList = adminsList,
                            membersList = membersList,
                            outcastsList = outcastsList,
                            isLoading = isLoadingAffiliations,
                            isOwner = isOwner,
                            isOwnerOrAdmin = isOwnerOrAdmin,
                            onRefresh = onLoadAffiliations,
                            onGrantOwnership = onGrantOwnership,
                            onRevokeOwnership = onRevokeOwnership,
                            onGrantAdmin = onGrantAdmin,
                            onRevokeAdmin = onRevokeAdmin,
                            onGrantMembership = onGrantMembership,
                            onRevokeMembership = onRevokeMembership,
                            onGrantNone = onGrantNone,
                            onBanUser = onBanUser,
                            onUnbanUser = onUnbanUser
                        )
                        3 -> if (isOwnerOrAdmin) {
                            ModerationHistoryContent(messages = moderationMessages)
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.ownerOnlyFeatureNotice, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParticipantsTab(
    occupants: List<RoomOccupant>,
    roomJid: String = "",
    isOwner: Boolean = true,
    isAdmin: Boolean = false,
    isModerator: Boolean = false,
    isOwnerOrAdmin: Boolean = true,
    discoParticipants: List<DiscoveredItem> = emptyList(),
    discoParticipantsCount: Int? = null,
    discoParticipantsError: String? = null,
    isLoadingDiscoParticipants: Boolean = false,
    onRefreshDiscoParticipants: () -> Unit = {},
    onGrantModerator: (String) -> Unit,
    onRevokeModerator: (String) -> Unit,
    onGrantMembership: (String) -> Unit,
    onRevokeMembership: (String) -> Unit,
    onGrantAdmin: (String) -> Unit,
    onRevokeAdmin: (String) -> Unit,
    onGrantOwnership: (String) -> Unit,
    onRevokeOwnership: (String) -> Unit,
    onGrantVoice: (String) -> Unit,
    onRevokeVoice: (String) -> Unit,
    onBanUser: (String, String?) -> Unit,
    onKickUser: (String, String?) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var showReasonDialog by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // targetNickname/jid to isBan
    var reasonInput by remember { mutableStateOf("") }

    val activeNicksLower = remember(occupants) {
        occupants.map { it.nickname.trim().lowercase(Locale.ROOT) }.toSet()
    }
    val extraDiscoParticipants = remember(discoParticipants, activeNicksLower) {
        discoParticipants.filter { item ->
            val derivedNick = item.name.ifBlank { item.jid.substringAfter("/", item.jid) }
                .trim()
                .lowercase(Locale.ROOT)
            derivedNick.isNotBlank() && derivedNick !in activeNicksLower
        }
    }

    showReasonDialog?.let { (target, isBan) ->
        ClayAlertDialog(
            onDismissRequest = { showReasonDialog = null },
            accentGlow = if (isBan) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            title = { Text(if (isBan) "${strings.banAction} $target" else "${strings.kickAction} $target") },
            text = {
                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it },
                    label = { Text(strings.reasonOptionalLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = reasonInput.ifBlank { strings.adminActionDefaultReason }
                        if (isBan) {
                            onBanUser(target, reason)
                        } else {
                            onKickUser(target, reason)
                        }
                        showReasonDialog = null
                        reasonInput = ""
                    },
                    colors = if (isBan) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()
                ) {
                    Text(if (isBan) strings.banAction else strings.kickAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReasonDialog = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val countSummary = buildList {
                        if (discoParticipantsCount != null) add("Total: $discoParticipantsCount")
                        if (discoParticipants.isNotEmpty()) add("disco#items: ${discoParticipants.size}")
                        if (occupants.isNotEmpty()) add("Aktif: ${occupants.size}")
                    }.joinToString(" • ")
                    Text(
                        text = if (countSummary.isNotBlank()) "Peserta Room ($countSummary)" else "Peserta Room (disco#info)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isLoadingDiscoParticipants) {
                            "Memuat disco#info & disco#items..."
                        } else {
                            "Sumber: disco#info & disco#items"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefreshDiscoParticipants,
                    enabled = !isLoadingDiscoParticipants,
                    modifier = Modifier.testTag("btn_refresh_disco_participants")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Muat ulang peserta disco",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (isLoadingDiscoParticipants) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (!discoParticipantsError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = discoParticipantsError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            occupants.isEmpty() && isLoadingDiscoParticipants && discoParticipants.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Mengambil daftar peserta dari disco#info...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            occupants.isEmpty() && discoParticipants.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.GroupOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (!discoParticipantsError.isNullOrBlank()) {
                                "Daftar peserta disco#items tidak tersedia. Masuk ke room untuk melihat partisipan online."
                            } else if ((discoParticipantsCount ?: 0) > 0) {
                                "Room memiliki $discoParticipantsCount peserta (disco#info), namun server tidak mengembalikan daftar nama lewat disco#items."
                            } else {
                                "Tidak ada partisipan aktif yang dikembalikan server (masuk ke room untuk melihat partisipan online)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onRefreshDiscoParticipants,
                            modifier = Modifier.testTag("btn_retry_disco_participants")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Muat Ulang")
                        }
                    }
                }
            }

            occupants.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(discoParticipants, key = { it.jid }) { item ->
                        DiscoParticipantItem(item = item)
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(occupants) { occupant ->
                        val hasRealJid = hasValidRealOccupantJid(roomJid, occupant)
                        AdminOccupantItem(
                            occupant = occupant,
                            hasRealJid = hasRealJid,
                            isOwner = isOwner,
                            isAdmin = isAdmin,
                            isModerator = isModerator,
                            isOwnerOrAdmin = isOwnerOrAdmin,
                            onGrantModerator = { onGrantModerator(occupant.nickname) },
                            onRevokeModerator = { onRevokeModerator(occupant.nickname) },
                            onGrantMembership = { onGrantMembership(occupant.jid) },
                            onRevokeMembership = { onRevokeMembership(occupant.jid) },
                            onGrantAdmin = { onGrantAdmin(occupant.jid) },
                            onRevokeAdmin = { onRevokeAdmin(occupant.jid) },
                            onGrantOwnership = { onGrantOwnership(occupant.jid) },
                            onRevokeOwnership = { onRevokeOwnership(occupant.jid) },
                            onGrantVoice = { onGrantVoice(occupant.nickname) },
                            onRevokeVoice = { onRevokeVoice(occupant.nickname) },
                            onBanUser = { showReasonDialog = Pair(if (hasRealJid) occupant.jid else occupant.nickname, true) },
                            onKickUser = { showReasonDialog = Pair(occupant.nickname, false) }
                        )
                    }
                    if (extraDiscoParticipants.isNotEmpty()) {
                        item(key = "disco_extra_header") {
                            Text(
                                text = "Terdeteksi dari disco#items (${extraDiscoParticipants.size})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }
                        items(extraDiscoParticipants, key = { "disco_${it.jid}" }) { item ->
                            DiscoParticipantItem(item = item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoParticipantItem(item: DiscoveredItem) {
    val displayNick = item.name.ifBlank {
        item.jid.substringAfter("/", item.jid)
    }.ifBlank { item.jid }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(cornerRadius = 16.dp, elevation = 4.dp)
            .testTag("disco_participant_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayNick.take(1).uppercase(Locale.ROOT),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayNick,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.jid,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "disco#items",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOccupantItem(
    occupant: RoomOccupant,
    hasRealJid: Boolean = occupant.jid.isNotBlank() && !occupant.jid.equals(occupant.fullJid, ignoreCase = true),
    isOwner: Boolean = true,
    isAdmin: Boolean = false,
    isModerator: Boolean = false,
    isOwnerOrAdmin: Boolean = true,
    onGrantModerator: () -> Unit,
    onRevokeModerator: () -> Unit,
    onGrantMembership: () -> Unit,
    onRevokeMembership: () -> Unit,
    onGrantAdmin: () -> Unit,
    onRevokeAdmin: () -> Unit,
    onGrantOwnership: () -> Unit,
    onRevokeOwnership: () -> Unit,
    onGrantVoice: () -> Unit,
    onRevokeVoice: () -> Unit,
    onBanUser: () -> Unit,
    onKickUser: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(cornerRadius = 16.dp, elevation = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(occupant.nickname.take(1).uppercase(), fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(occupant.nickname, fontWeight = FontWeight.Bold)
                    if (isOwnerOrAdmin) {
                        val realJidDisplay = if (hasRealJid) occupant.jid else strings.anonymousResourceJid
                        Text(
                            text = "${strings.realJidLabel}: $realJidDisplay",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasRealJid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                    Text("${strings.roleLabel}: ${occupant.role} | ${strings.affiliationLabel}: ${occupant.affiliation}", style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))
                val canModerate = isOwnerOrAdmin || isModerator
                val isTargetOwner = occupant.role == OccupantRole.OWNER || occupant.affiliation == OccupantAffiliation.OWNER
                val isTargetAdmin = !isTargetOwner && (occupant.role == OccupantRole.ADMIN || occupant.affiliation == OccupantAffiliation.ADMIN)
                val isTargetModerator = !isTargetOwner && !isTargetAdmin && occupant.role == OccupantRole.MODERATOR
                val canActOnTarget = when {
                    occupant.isMe -> false
                    isOwner -> true
                    isOwnerOrAdmin -> !isTargetOwner && !isTargetAdmin
                    isModerator -> !isTargetOwner && !isTargetAdmin && !isTargetModerator
                    else -> false
                }
                if (canModerate) {
                    if (canActOnTarget) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Kick (Owner, Admin, Moderator)
                            AssistChip(
                                onClick = onKickUser,
                                label = { Text(strings.kickAction) },
                                leadingIcon = { Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            )
                            // Ban / Outcast (Owner & Admin only)
                            if (isOwnerOrAdmin && hasRealJid) {
                                AssistChip(
                                    onClick = onBanUser,
                                    label = { Text(strings.banAction) },
                                    leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
                                )
                            }

                            // Voice control (Owner, Admin, Moderator)
                            if (occupant.role == OccupantRole.VISITOR) {
                                AssistChip(onClick = onGrantVoice, label = { Text("+Voice") })
                            } else if (occupant.role == OccupantRole.PARTICIPANT) {
                                AssistChip(onClick = onRevokeVoice, label = { Text("-Voice (${strings.filterVisitor})") })
                            }

                            // Moderator control (Owner & Admin only)
                            if (isOwnerOrAdmin) {
                                if (occupant.role != OccupantRole.MODERATOR && occupant.role != OccupantRole.ADMIN && occupant.role != OccupantRole.OWNER) {
                                    AssistChip(
                                        onClick = onGrantModerator,
                                        label = { Text("+${strings.roleModerator}") }
                                    )
                                } else if (occupant.role == OccupantRole.MODERATOR) {
                                    AssistChip(
                                        onClick = onRevokeModerator,
                                        label = { Text("-${strings.roleModerator}") }
                                    )
                                }
                            }

                            // Member, Admin & Owner affiliations require a known real JID
                            if (hasRealJid) {
                                AssistChip(onClick = onGrantMembership, label = { Text("+${strings.roleMember}") })
                                if (isOwner) {
                                    AssistChip(onClick = onGrantAdmin, label = { Text("+${strings.roleAdmin}") })
                                    AssistChip(onClick = onGrantOwnership, label = { Text("+${strings.roleOwner}") })
                                }
                            }
                        }
                    }
                } else {
                    Text(strings.ownerOnlyFeatureNotice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AffiliationsManagementTab(
    roomJid: String,
    ownersList: List<MucAffiliate>,
    adminsList: List<MucAffiliate>,
    membersList: List<MucAffiliate>,
    outcastsList: List<MucAffiliate>,
    isLoading: Boolean,
    isOwner: Boolean = true,
    isOwnerOrAdmin: Boolean = true,
    onRefresh: () -> Unit,
    onGrantOwnership: (String) -> Unit,
    onRevokeOwnership: (String) -> Unit,
    onGrantAdmin: (String) -> Unit,
    onRevokeAdmin: (String) -> Unit,
    onGrantMembership: (String) -> Unit,
    onRevokeMembership: (String) -> Unit,
    onGrantNone: (String) -> Unit,
    onBanUser: (String, String?) -> Unit,
    onUnbanUser: (String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var affiliationSubTab by remember { mutableIntStateOf(0) } // 0 = Owner, 1 = Admin, 2 = Member, 3 = Outcast
    var showAddDialog by remember { mutableStateOf(false) }
    var inputJid by remember { mutableStateOf("") }
    var banReasonInput by remember { mutableStateOf("") }
    var selectedAffiliation by remember { mutableStateOf("member") }
    var outcastTargetIsServer by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val currentList = when (affiliationSubTab) {
        0 -> ownersList
        1 -> adminsList
        2 -> membersList
        3 -> outcastsList
        else -> emptyList()
    }

    val tabTitle = when (affiliationSubTab) {
        0 -> strings.ownerListTitle
        1 -> strings.adminListTitle
        2 -> strings.memberListTitle
        3 -> strings.outcastListTitle
        else -> ""
    }

    if (showAddDialog) {
        val isOutcastMode = selectedAffiliation == "outcast"
        ClayAlertDialog(
            onDismissRequest = {
                showAddDialog = false
                validationError = null
            },
            title = {
                Text(if (isOutcastMode) strings.banOutcastDialogTitle else strings.addManualRealJidTitle)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isOutcastMode) strings.banOutcastDialogDesc else strings.addManualRealJidDesc,
                        fontSize = 13.sp
                    )

                    if (isOutcastMode) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = !outcastTargetIsServer,
                                onClick = {
                                    outcastTargetIsServer = false
                                    validationError = null
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(strings.banTargetTypeUser, fontSize = 12.sp) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("outcast_target_user_chip")
                            )
                            FilterChip(
                                selected = outcastTargetIsServer,
                                onClick = {
                                    outcastTargetIsServer = true
                                    validationError = null
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(strings.banTargetTypeServer, fontSize = 12.sp) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("outcast_target_server_chip")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = inputJid,
                        onValueChange = {
                            inputJid = it
                            if (validationError != null) validationError = null
                        },
                        label = {
                            Text(
                                if (isOutcastMode && outcastTargetIsServer) strings.banServerDomainLabel
                                else strings.userBareJidLabel
                            )
                        },
                        placeholder = {
                            Text(
                                if (isOutcastMode && outcastTargetIsServer) strings.serverDomainPlaceholder
                                else "user@server.org"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isOutcastMode && outcastTargetIsServer) Icons.Default.Dns else Icons.Default.AlternateEmail,
                                contentDescription = null
                            )
                        },
                        isError = validationError != null,
                        supportingText = validationError?.let { err ->
                            { Text(err, fontSize = 12.sp) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("affiliation_target_input"),
                        singleLine = true
                    )

                    if (isOutcastMode) {
                        OutlinedTextField(
                            value = banReasonInput,
                            onValueChange = { banReasonInput = it },
                            label = { Text(strings.banReasonOptionalLabel) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("outcast_ban_reason_input"),
                            singleLine = true
                        )
                    }

                    Text(strings.chooseServerAffiliation, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isOwner) {
                            FilterChip(
                                selected = selectedAffiliation == "owner",
                                onClick = {
                                    selectedAffiliation = "owner"
                                    validationError = null
                                },
                                label = { Text(strings.roleOwner, fontSize = 12.sp) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("affiliation_chip_owner")
                            )
                            FilterChip(
                                selected = selectedAffiliation == "admin",
                                onClick = {
                                    selectedAffiliation = "admin"
                                    validationError = null
                                },
                                label = { Text(strings.roleAdmin, fontSize = 12.sp) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("affiliation_chip_admin")
                            )
                        }
                        FilterChip(
                            selected = selectedAffiliation == "member",
                            onClick = {
                                selectedAffiliation = "member"
                                validationError = null
                            },
                            label = { Text(strings.roleMember, fontSize = 12.sp) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("affiliation_chip_member")
                        )
                        FilterChip(
                            selected = selectedAffiliation == "outcast",
                            onClick = {
                                selectedAffiliation = "outcast"
                                validationError = null
                            },
                            label = { Text(strings.banAction, fontSize = 12.sp) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("affiliation_chip_outcast")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rawTrim = inputJid.trim()
                        if (selectedAffiliation == "outcast") {
                            if (outcastTargetIsServer) {
                                if (!isValidMucServerDomain(rawTrim)) {
                                    validationError = strings.invalidServerDomainError
                                    return@Button
                                }
                                val targetDomain = normalizeMucServerDomain(rawTrim)
                                val reason = banReasonInput.trim().ifBlank { strings.addedByAdminReason }
                                onBanUser(targetDomain, reason)
                            } else {
                                if (!isValidMucUserBareJid(rawTrim)) {
                                    validationError = strings.invalidUserJidError
                                    return@Button
                                }
                                val targetUser = rawTrim.substringBefore("/")
                                val reason = banReasonInput.trim().ifBlank { strings.addedByAdminReason }
                                onBanUser(targetUser, reason)
                            }
                        } else {
                            if (!isValidMucUserBareJid(rawTrim)) {
                                validationError = strings.invalidUserJidError
                                return@Button
                            }
                            val targetUser = rawTrim.substringBefore("/")
                            when (selectedAffiliation) {
                                "owner" -> onGrantOwnership(targetUser)
                                "admin" -> onGrantAdmin(targetUser)
                                "member" -> onGrantMembership(targetUser)
                            }
                        }
                        showAddDialog = false
                        inputJid = ""
                        banReasonInput = ""
                        validationError = null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("affiliation_submit_button")
                ) {
                    Text(strings.sendToServerBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        validationError = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!isOwnerOrAdmin) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.ownerOnlyFeatureNotice, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        TabRow(selectedTabIndex = affiliationSubTab, containerColor = Color.Transparent) {
            Tab(selected = affiliationSubTab == 0, onClick = { affiliationSubTab = 0 }) {
                Text(
                    text = "${strings.roleOwner} (${ownersList.size})",
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Tab(selected = affiliationSubTab == 1, onClick = { affiliationSubTab = 1 }) {
                Text(
                    text = "${strings.roleAdmin} (${adminsList.size})",
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Tab(selected = affiliationSubTab == 2, onClick = { affiliationSubTab = 2 }) {
                Text(
                    text = "${strings.roleMember} (${membersList.size})",
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Tab(selected = affiliationSubTab == 3, onClick = { affiliationSubTab = 3 }) {
                Text(
                    text = "Outcast (${outcastsList.size})",
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$tabTitle (${currentList.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = strings.refreshAffiliationsDesc, modifier = Modifier.size(20.dp))
                }
                if (isOwnerOrAdmin) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = {
                            selectedAffiliation = when (affiliationSubTab) {
                                0 -> if (isOwner) "owner" else "member"
                                1 -> if (isOwner) "admin" else "member"
                                2 -> "member"
                                3 -> "outcast"
                                else -> "member"
                            }
                            outcastTargetIsServer = false
                            validationError = null
                            showAddDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_affiliation_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addManualBtn, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        } else if (currentList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("${strings.noAffiliationListYetPrefix} $tabTitle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(currentList) { item ->
                    AffiliateListItem(
                        item = item,
                        affiliationType = affiliationSubTab,
                        isOwner = isOwner,
                        isOwnerOrAdmin = isOwnerOrAdmin,
                        onGrantOwner = { onGrantOwnership(item.jid) },
                        onGrantAdmin = { onGrantAdmin(item.jid) },
                        onGrantMember = { onGrantMembership(item.jid) },
                        onSetNone = { onGrantNone(item.jid) },
                        onBan = { onBanUser(item.jid, strings.banDefaultReason) },
                        onRemove = {
                            when (affiliationSubTab) {
                                0 -> onRevokeOwnership(item.jid)
                                1 -> onRevokeAdmin(item.jid)
                                2 -> onRevokeMembership(item.jid)
                                3 -> onUnbanUser(item.jid)
                            }
                        }
                    )
                }
            }
        }
    }
}

fun hasValidRealOccupantJid(roomJid: String, occupant: RoomOccupant): Boolean {
    val roomBare = roomJid.trim().substringBefore("/").lowercase()
    val occBare = occupant.jid.trim().substringBefore("/").lowercase()
    return occBare.isNotBlank() &&
        occBare.contains("@") &&
        (roomBare.isBlank() || occBare != roomBare) &&
        !occupant.jid.equals(occupant.fullJid, ignoreCase = true)
}

fun resolveAdminPrivilege(
    myOccupant: RoomOccupant?,
    fallbackRole: OccupantRole,
    fallbackAffiliation: OccupantAffiliation
): Pair<OccupantRole, OccupantAffiliation> {
    val effectiveAffiliation = when {
        myOccupant?.affiliation == OccupantAffiliation.OWNER || fallbackAffiliation == OccupantAffiliation.OWNER -> OccupantAffiliation.OWNER
        myOccupant?.affiliation == OccupantAffiliation.ADMIN || fallbackAffiliation == OccupantAffiliation.ADMIN -> OccupantAffiliation.ADMIN
        myOccupant?.affiliation != null && myOccupant.affiliation != OccupantAffiliation.NONE -> myOccupant.affiliation
        else -> fallbackAffiliation
    }
    val effectiveRole = when {
        effectiveAffiliation == OccupantAffiliation.OWNER || myOccupant?.role == OccupantRole.OWNER || fallbackRole == OccupantRole.OWNER -> OccupantRole.OWNER
        effectiveAffiliation == OccupantAffiliation.ADMIN || myOccupant?.role == OccupantRole.ADMIN || fallbackRole == OccupantRole.ADMIN -> OccupantRole.ADMIN
        myOccupant?.role != null && myOccupant.role != OccupantRole.NONE -> myOccupant.role
        else -> fallbackRole
    }
    return effectiveRole to effectiveAffiliation
}

fun isValidMucUserBareJid(raw: String): Boolean {
    val clean = raw.trim().substringBefore("/")
    if (clean.isBlank() || clean.any { it.isWhitespace() }) return false
    val atIdx = clean.indexOf('@')
    if (atIdx <= 0 || atIdx >= clean.length - 1) return false
    val domain = clean.substring(atIdx + 1)
    return !domain.contains('@') && domain.isNotBlank() && !domain.startsWith('.') && !domain.endsWith('.')
}

fun normalizeMucServerDomain(raw: String): String {
    val trimmed = raw.trim()
    val withoutLeadingAt = if (trimmed.startsWith("@") && !trimmed.drop(1).contains("@")) {
        trimmed.drop(1).trim()
    } else {
        trimmed
    }
    return withoutLeadingAt.substringBefore("/")
}

fun isValidMucServerDomain(raw: String): Boolean {
    val clean = normalizeMucServerDomain(raw)
    return clean.isNotBlank() &&
        !clean.contains('@') &&
        !clean.any { it.isWhitespace() } &&
        clean.contains('.') &&
        !clean.startsWith('.') &&
        !clean.endsWith('.') &&
        !clean.contains("..")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AffiliateListItem(
    item: MucAffiliate,
    affiliationType: Int, // 0 = Owner, 1 = Admin, 2 = Member, 3 = Outcast
    isOwner: Boolean = true,
    isOwnerOrAdmin: Boolean = true,
    onGrantOwner: () -> Unit,
    onGrantAdmin: () -> Unit,
    onGrantMember: () -> Unit,
    onSetNone: () -> Unit,
    onBan: () -> Unit,
    onRemove: () -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    val isServerDomain = item.jid.isNotBlank() && !item.jid.contains("@")
    val canEditEntry = isOwnerOrAdmin && ((affiliationType != 0 && affiliationType != 1) || isOwner)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clayCard(
                cornerRadius = 14.dp,
                elevation = 4.dp,
                accentGlow = if (isServerDomain) MaterialTheme.colorScheme.error else null
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isServerDomain) {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = strings.serverBadgeLabel,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = item.jid.ifBlank { item.nickname ?: strings.unknownLabel },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isServerDomain) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = strings.serverBadgeLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (!item.nickname.isNullOrBlank() && item.jid.isNotBlank()) {
                        Text("${strings.nickPrefix} ${item.nickname} | ${strings.roleLabel}: ${item.role}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("${strings.affiliationLabel}: ${item.affiliation}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (canEditEntry) {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (expanded && canEditEntry) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isOwner && affiliationType != 0 && !isServerDomain) {
                        AssistChip(onClick = onGrantOwner, label = { Text(strings.makeOwnerBtn, fontSize = 12.sp) })
                    }
                    if (isOwner && affiliationType != 1 && !isServerDomain) {
                        AssistChip(onClick = onGrantAdmin, label = { Text(strings.makeAdminBtn, fontSize = 12.sp) })
                    }
                    if (affiliationType != 2 && !isServerDomain) {
                        AssistChip(onClick = onGrantMember, label = { Text(strings.makeMemberBtn, fontSize = 12.sp) })
                    }
                    if (affiliationType != 3) {
                        AssistChip(
                            onClick = onBan,
                            label = { Text(strings.banAction, fontSize = 12.sp) },
                            colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
                        )
                    }
                    AssistChip(onClick = onSetNone, label = { Text(strings.resetNoneBtn, fontSize = 12.sp) })
                    AssistChip(
                        onClick = onRemove,
                        label = { Text(if (affiliationType == 3) strings.unbanBtn else strings.delete, fontSize = 12.sp) },
                        colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
                    )
                }
            }
        }
    }
}

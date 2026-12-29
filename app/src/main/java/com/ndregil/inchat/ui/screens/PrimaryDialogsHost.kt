package com.ndregil.inchat.ui.screens

import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.data.model.AutoStatusConfig
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.ContactStoryGroup
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.UserPresence
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.AccountDropdownSelector
import com.ndregil.inchat.ui.components.EditVCardProfileDialog
import com.ndregil.inchat.ui.components.OccupantActionDialog as SharedOccupantActionDialog
import com.ndregil.inchat.ui.components.SetAccountStatusDialog
import com.ndregil.inchat.ui.components.rememberAvatarBitmap
import com.ndregil.inchat.ui.components.rememberAvatarBytesByKey
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.ClayAlertDialog
import kotlinx.coroutines.launch
import org.jivesoftware.smackx.vcardtemp.packet.VCard
import java.util.Locale

@Composable
internal fun PrimaryDialogsHost(
    viewModel: XmppViewModel,
    activeRoom: XmppRoom?,
    currentAccount: XmppAccount,
    savedAccounts: List<XmppAccount>,
    rosterContactsList: List<RosterContact>,
    accountConnectionStatuses: Map<String, ConnectionStatus>,
    focusedConnectionStatus: ConnectionStatus,
    selectedOccupantForMenu: RoomOccupant?,
    onClearSelectedOccupantForMenu: () -> Unit,
    onSaveReturnToOccupantMenu: (RoomOccupant) -> Unit = {},
    onRestoreOccupantMenuIfPending: () -> Unit = {},
    onSetCapsOccupant: (RoomOccupant) -> Unit,
    isLoadingProfile: Boolean,
    onSetLoadingProfile: (Boolean) -> Unit,
    isLoadingProfileActive: () -> Boolean = { true },
    selectedProfileOccupant: Pair<RoomOccupant, VCard?>?,
    onSetSelectedProfileOccupant: (Pair<RoomOccupant, VCard?>?) -> Unit,
    drawerViewingStoryTarget: Triple<String, Boolean, String>?,
    onClearDrawerViewingStoryTarget: () -> Unit,
    onNavigateToDirectChat: () -> Unit,
    createStoryAccountJid: String?,
    onSetCreateStoryAccountJid: (String?) -> Unit,
    onLaunchStoryMediaPicker: (String, PickVisualMediaRequest) -> Unit,
    onRequestStoryCamera: (String, String) -> Unit,
    setStatusAccountJid: String?,
    onClearSetStatusAccountJid: () -> Unit,
    editVCardAccountJid: String?,
    onClearEditVCardAccountJid: () -> Unit,
    onClosingForStoryAction: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    selectedOccupantForMenu?.let { occ ->
        val roomSnapshot = activeRoom
        val roomAcct = roomSnapshot?.accountJid?.ifBlank { null }
        val activeOccupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
        val myOccupant = activeOccupants.find { it.isMe }
        val liveOccupant = activeOccupants.find {
            it.nickname.equals(occ.nickname, ignoreCase = true)
        } ?: occ
        SharedOccupantActionDialog(
            occupant = liveOccupant,
            myOccupant = myOccupant,
            myFallbackRole = roomSnapshot?.myRole ?: OccupantRole.NONE,
            myFallbackAffiliation = roomSnapshot?.myAffiliation ?: OccupantAffiliation.NONE,
            onDismiss = onClearSelectedOccupantForMenu,
            onWhisper = {
                viewModel.setWhisperTarget(
                    liveOccupant,
                    roomJid = roomSnapshot?.jid,
                    accountJid = roomSnapshot?.accountJid
                )
                onClearSelectedOccupantForMenu()
            },
            onMention = {
                viewModel.insertMention(liveOccupant.nickname)
                onClearSelectedOccupantForMenu()
            },
            onViewCaps = {
                val populatedOcc = if (liveOccupant.fullJid.isBlank() && roomSnapshot != null && liveOccupant.nickname.isNotBlank()) {
                    liveOccupant.copy(fullJid = "${roomSnapshot.jid}/${liveOccupant.nickname}")
                } else liveOccupant
                onSaveReturnToOccupantMenu(liveOccupant)
                onSetCapsOccupant(populatedOcc)
                onClearSelectedOccupantForMenu()
            },
            onViewProfile = {
                val targets = resolveProfileLookupTargets(
                    occupantJid = liveOccupant.jid,
                    occupantFullJid = liveOccupant.fullJid,
                    roomJid = roomSnapshot?.takeIf { it.isGroupChat }?.jid ?: "",
                    nickname = liveOccupant.nickname,
                    isMe = liveOccupant.isMe,
                    ownAccountJid = roomSnapshot?.accountJid?.ifBlank { currentAccount.jid } ?: currentAccount.jid
                )
                onSaveReturnToOccupantMenu(liveOccupant)
                onClearSelectedOccupantForMenu()
                if (targets.isNotEmpty()) {
                    onSetLoadingProfile(true)
                    coroutineScope.launch {
                        val profile = loadOccupantProfileForDialog(
                            viewModel = viewModel,
                            occupant = liveOccupant,
                            room = roomSnapshot,
                            ownAccountJid = currentAccount.jid
                        )
                        if (isLoadingProfileActive()) {
                            onSetLoadingProfile(false)
                            onSetSelectedProfileOccupant(Pair(liveOccupant, profile))
                        }
                    }
                } else {
                    onSetSelectedProfileOccupant(Pair(liveOccupant, null))
                }
            },
            onGrantOwnership = { jid ->
                roomSnapshot?.let { viewModel.grantOwnership(it.jid, jid, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onGrantAdmin = { jid ->
                roomSnapshot?.let { viewModel.grantAdmin(it.jid, jid, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onGrantModerator = { nick ->
                roomSnapshot?.let { viewModel.grantModerator(it.jid, nick, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onGrantMembership = { jid ->
                roomSnapshot?.let { viewModel.grantMembership(it.jid, jid, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onGrantVoice = { nick ->
                roomSnapshot?.let { viewModel.grantVoice(it.jid, nick, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onRevokeVoice = { nick ->
                roomSnapshot?.let { viewModel.revokeVoice(it.jid, nick, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onKickUser = { nick, reason ->
                roomSnapshot?.let { viewModel.kickParticipant(it.jid, nick, reason, roomAcct) }
                onClearSelectedOccupantForMenu()
            },
            onBanUser = { jid, reason ->
                roomSnapshot?.let { viewModel.banUser(it.jid, jid, reason, roomAcct) }
                onClearSelectedOccupantForMenu()
            }
        )
    }

    if (isLoadingProfile) {
        ClayAlertDialog(
            onDismissRequest = {
                onSetLoadingProfile(false)
                onRestoreOccupantMenuIfPending()
            },
            title = { Text(strings.loadingProfileTitle) },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(strings.fetchingVcardDesc)
                }
            },
            confirmButton = {}
        )
    }

    if (drawerViewingStoryTarget != null) {
        val drawerViewerStories by viewModel.stories.collectAsStateWithLifecycle()
        val drawerViewerAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
        val drawerViewerMyAvatar by viewModel.myAvatar.collectAsStateWithLifecycle()
        val liveDrawerViewingGroup = remember(
            drawerViewingStoryTarget,
            drawerViewerStories,
            rosterContactsList,
            savedAccounts,
            currentAccount.jid,
            drawerViewerMyAvatar,
            drawerViewerAvatarRev,
            strings.myStatus
        ) {
            val (targetJidRaw, isMineTarget, targetAccountRaw) = drawerViewingStoryTarget
            val targetJid = targetJidRaw.trim().substringBefore("/").lowercase()
            val targetAccount = targetAccountRaw.trim().substringBefore("/").lowercase()
            val ownJids = buildSet {
                currentAccount.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }?.let(::add)
                savedAccounts.forEach { acc ->
                    acc.jid.trim().substringBefore("/").lowercase().takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            if (isMineTarget) {
                val ownList = drawerViewerStories.filter {
                    val senderClean = it.senderJid.trim().substringBefore("/").lowercase()
                    val acctClean = it.accountJid.trim().substringBefore("/").lowercase()
                    (it.isMine || ownJids.contains(senderClean)) &&
                        (targetAccount.isBlank() || acctClean == targetAccount || senderClean == targetAccount)
                }
                    .sortedByDescending { it.isMine }
                    .distinctBy { it.id }
                    .sortedBy { it.timestamp }
                if (ownList.isEmpty()) null
                else {
                    val resolvedAvatar = viewModel.getAccountAvatar(targetAccount.ifBlank { currentAccount.jid })
                        ?: drawerViewerMyAvatar
                        ?: ownList.lastOrNull()?.senderAvatar
                    val label = if (targetAccount.isNotBlank() && savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }.size > 1) {
                        targetAccount.substringBefore("@")
                    } else {
                        strings.myStatus
                    }
                    ContactStoryGroup(
                        jid = targetAccount.ifBlank { currentAccount.jid.trim().substringBefore("/").lowercase() },
                        name = label,
                        avatar = resolvedAvatar,
                        stories = ownList
                    )
                }
            } else {
                val contactList = drawerViewerStories.filter {
                    val senderClean = it.senderJid.trim().substringBefore("/").lowercase()
                    !it.isMine && !ownJids.contains(senderClean) && senderClean == targetJid
                }
                    .sortedBy { it.timestamp }
                if (contactList.isEmpty()) null
                else {
                    val contact = rosterContactsList.find {
                        it.jid.trim().substringBefore("/").equals(targetJid, ignoreCase = true)
                    }
                    val name = contact?.displayName?.takeIf { it.isNotBlank() }
                        ?: contactList.lastOrNull()?.senderName?.ifBlank { targetJid.substringBefore("@") }
                        ?: targetJid.substringBefore("@")
                    ContactStoryGroup(
                        jid = targetJid,
                        name = name,
                        avatar = contact?.avatar ?: contactList.lastOrNull()?.senderAvatar,
                        stories = contactList
                    )
                }
            }
        }
        LaunchedEffect(liveDrawerViewingGroup) {
            if (liveDrawerViewingGroup == null) {
                onClearDrawerViewingStoryTarget()
            }
        }
        liveDrawerViewingGroup?.let { group ->
            val replyAccountJid = drawerViewingStoryTarget.third.takeIf { it.isNotBlank() }
                ?: group.stories.lastOrNull()?.accountJid?.takeIf { it.isNotBlank() }
            StoryViewerDialog(
                storyGroup = group,
                onDismiss = onClearDrawerViewingStoryTarget,
                onMarkViewed = { storyId -> viewModel.markStoryViewed(storyId) },
                onDeleteStory = { storyId -> viewModel.deleteStory(storyId) },
                onReplyClick = { jid, name ->
                    onClearDrawerViewingStoryTarget()
                    viewModel.startDirectChat(jid, name, replyAccountJid)
                    onNavigateToDirectChat()
                }
            )
        }
    }

    createStoryAccountJid?.let { targetJid ->
        ClayAlertDialog(
            onDismissRequest = { onSetCreateStoryAccountJid(null) },
            title = {
                Column {
                    Text(
                        text = strings.createStoryDialogTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (savedAccounts.distinctBy { it.jid.trim().substringBefore("/").lowercase() }.size <= 1) {
                        Text(
                            text = targetJid,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountDropdownSelector(
                        label = strings.postAsAccountPrefix,
                        accounts = savedAccounts,
                        selectedAccountJid = targetJid,
                        onSelectAccountJid = { selectedJid -> onSetCreateStoryAccountJid(selectedJid) },
                        accountConnectionStatuses = accountConnectionStatuses,
                        testTagPrefix = "create_story_dialog_account"
                    )
                    StoryOptionRow(
                        icon = Icons.Default.TextFields,
                        title = strings.createTextStoryOption,
                        subtitle = strings.createTextStoryDesc,
                        testTag = "create_story_text_option",
                        onClick = {
                            onSetCreateStoryAccountJid(null)
                            onClosingForStoryAction()
                            viewModel.openTextStoryComposer(targetJid)
                        }
                    )
                    StoryOptionRow(
                        icon = Icons.Default.PhotoLibrary,
                        title = strings.createPhotoStoryOption,
                        subtitle = strings.createPhotoStoryDesc,
                        testTag = "create_story_photo_option",
                        onClick = {
                            onSetCreateStoryAccountJid(null)
                            onClosingForStoryAction()
                            onLaunchStoryMediaPicker(
                                targetJid,
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    StoryOptionRow(
                        icon = Icons.Default.VideoLibrary,
                        title = strings.createVideoStoryOption,
                        subtitle = strings.createVideoStoryDesc,
                        testTag = "create_story_video_option",
                        onClick = {
                            onSetCreateStoryAccountJid(null)
                            onClosingForStoryAction()
                            onLaunchStoryMediaPicker(
                                targetJid,
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                    )
                    StoryOptionRow(
                        icon = Icons.Default.CameraAlt,
                        title = strings.createCameraPhotoOption,
                        subtitle = strings.createCameraPhotoDesc,
                        testTag = "create_story_camera_photo_option",
                        onClick = {
                            onSetCreateStoryAccountJid(null)
                            onClosingForStoryAction()
                            onRequestStoryCamera("PHOTO", targetJid)
                        }
                    )
                    StoryOptionRow(
                        icon = Icons.Default.Videocam,
                        title = strings.createCameraVideoOption,
                        subtitle = strings.createCameraVideoDesc,
                        testTag = "create_story_camera_video_option",
                        onClick = {
                            onSetCreateStoryAccountJid(null)
                            onClosingForStoryAction()
                            onRequestStoryCamera("VIDEO", targetJid)
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { onSetCreateStoryAccountJid(null) }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    setStatusAccountJid?.let { targetJid ->
        val cleanKey = targetJid.trim().substringBefore("/").lowercase()
        val currentKey = currentAccount.jid.trim().substringBefore("/").lowercase()
        val isTargetCurrent = cleanKey.isNotBlank() && cleanKey == currentKey
        val accountPresences by viewModel.accountPresences.collectAsStateWithLifecycle()
        val accountStatusMessages by viewModel.accountStatusMessages.collectAsStateWithLifecycle()
        val myPresence by viewModel.myPresence.collectAsStateWithLifecycle()
        val myStatusMessage by viewModel.myStatusMessage.collectAsStateWithLifecycle()
        val targetAccObj = savedAccounts.firstOrNull {
            it.jid.trim().substringBefore("/").equals(cleanKey, ignoreCase = true)
        }
        val targetStatus = when {
            targetAccObj != null && !targetAccObj.isActive -> ConnectionStatus.DISCONNECTED
            accountConnectionStatuses.containsKey(cleanKey) -> accountConnectionStatuses[cleanKey] ?: ConnectionStatus.DISCONNECTED
            isTargetCurrent -> focusedConnectionStatus
            else -> ConnectionStatus.DISCONNECTED
        }
        val initialPresence = accountPresences[cleanKey]
            ?: if (isTargetCurrent) myPresence else UserPresence.ONLINE
        val savedStatusFallback = targetAccObj?.statusMessage.orEmpty()
        val rawInitialMessage = accountStatusMessages[cleanKey]
            ?: if (isTargetCurrent) myStatusMessage else savedStatusFallback
        val initialMessage = rawInitialMessage
            .trim()
            .takeUnless {
                it.equals("Active on InChat", ignoreCase = true) ||
                    it.equals("Aktif di InChat", ignoreCase = true)
            }
            .orEmpty()
        val autoStatusConfigs by viewModel.autoStatusConfigs.collectAsStateWithLifecycle()
        val initialAutoStatusConfig = autoStatusConfigs[cleanKey] ?: AutoStatusConfig()
        SetAccountStatusDialog(
            accountJid = targetJid,
            isConnected = targetStatus == ConnectionStatus.CONNECTED,
            initialPresence = initialPresence,
            initialStatusMessage = initialMessage,
            initialAutoStatusConfig = initialAutoStatusConfig,
            onSaveStatus = { presence, message, autoConfig ->
                viewModel.setAutoStatusConfig(targetJid, autoConfig)
                viewModel.updateMyPresence(
                    presence = presence,
                    statusMessage = message,
                    accountJid = targetJid
                )
            },
            onDismiss = onClearSetStatusAccountJid
        )
    }

    editVCardAccountJid?.let { targetJid ->
        val cleanKey = targetJid.trim().substringBefore("/").lowercase()
        val currentKey = currentAccount.jid.trim().substringBefore("/").lowercase()
        val isTargetCurrent = cleanKey.isNotBlank() && cleanKey == currentKey
        val targetAccObj = savedAccounts.firstOrNull {
            it.jid.trim().substringBefore("/").equals(cleanKey, ignoreCase = true)
        }
        val targetStatus = when {
            targetAccObj != null && !targetAccObj.isActive -> ConnectionStatus.DISCONNECTED
            accountConnectionStatuses.containsKey(cleanKey) -> accountConnectionStatuses[cleanKey] ?: ConnectionStatus.DISCONNECTED
            isTargetCurrent -> focusedConnectionStatus
            else -> ConnectionStatus.DISCONNECTED
        }
        val vCardAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
        EditVCardProfileDialog(
            accountJid = targetJid,
            isConnected = targetStatus == ConnectionStatus.CONNECTED,
            initialAvatarBytes = remember(targetJid, vCardAvatarRev) { viewModel.getAccountAvatar(targetJid) },
            onLoadVCard = { viewModel.loadOwnVCardProfile(targetJid) },
            onSaveVCard = { profile, newAvatarUri, removeAvatar ->
                viewModel.saveOwnVCardProfile(
                    accountJid = targetJid,
                    profile = profile,
                    newAvatarUri = newAvatarUri,
                    removeAvatar = removeAvatar
                )
            },
            onDismiss = onClearEditVCardAccountJid
        )
    }

    selectedProfileOccupant?.let { (occupant, vCard) ->
        val roomSnapshot = activeRoom
        val resolvedRoomJid = roomSnapshot?.takeIf { it.isGroupChat }?.jid ?: ""
        val resolvedOwnAccountJid = roomSnapshot?.accountJid?.ifBlank { currentAccount.jid } ?: currentAccount.jid
        val effectiveJid = resolveProfileLookupTargets(
            occupantJid = occupant.jid,
            occupantFullJid = occupant.fullJid,
            roomJid = resolvedRoomJid,
            nickname = occupant.nickname,
            isMe = occupant.isMe,
            ownAccountJid = resolvedOwnAccountJid
        ).firstOrNull() ?: ""
        val displayName = if (vCard != null) {
            val nick = vCard.nickName ?: occupant.nickname
            val first = vCard.firstName ?: ""
            val last = vCard.lastName ?: ""
            "$first $last".trim().ifBlank { nick }
        } else {
            occupant.nickname
        }
        val vCardFullName = vCard?.getField("FN")?.trim().orEmpty()
        val vCardBio = vCard?.getField("DESC")?.trim().orEmpty()
        val vCardOrg = vCard?.organization?.trim().orEmpty()
        val vCardOrgUnit = vCard?.organizationUnit?.trim().orEmpty()
        val vCardTitle = vCard?.getField("TITLE")?.trim().orEmpty()
        val vCardRole = vCard?.getField("ROLE")?.trim().orEmpty()
        val vCardEmailHome = vCard?.emailHome?.trim().orEmpty()
        val vCardEmailWork = vCard?.emailWork?.trim().orEmpty()
        val vCardPhoneHome = (vCard?.getPhoneHome("VOICE")?.takeIf { it.isNotBlank() }
            ?: vCard?.getPhoneHome("CELL")).orEmpty().trim()
        val vCardPhoneWork = (vCard?.getPhoneWork("VOICE")?.takeIf { it.isNotBlank() }
            ?: vCard?.getPhoneWork("CELL")).orEmpty().trim()
        val vCardWebsite = vCard?.getField("URL")?.trim().orEmpty()
        val vCardBirthday = vCard?.getField("BDAY")?.trim().orEmpty()
        val vCardCity = vCard?.getAddressFieldHome("LOCALITY")?.trim().orEmpty()
        val vCardCountry = vCard?.getAddressFieldHome("CTRY")?.trim().orEmpty()
        val orgDisplay = vCardOrg.ifBlank { "-" }
        val primaryEmailDisplay = vCardEmailHome.ifBlank { vCardEmailWork }.ifBlank { "-" }
        val fallbackAvatarKey = if (occupant.isMe && resolvedOwnAccountJid.contains("@")) {
            resolvedOwnAccountJid.trim().substringBefore("/").lowercase()
        } else {
            occupant.avatarKey
        }
        val reactiveAvatar = rememberAvatarBytesByKey(fallbackAvatarKey)
        val avatarBytes = vCard?.avatar ?: reactiveAvatar
        var showFullPhoto by remember { mutableStateOf(false) }

        ClayAlertDialog(
            onDismissRequest = {
                onSetSelectedProfileOccupant(null)
                onRestoreOccupantMenuIfPending()
            },
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .testTag("profile_info_scroll_column"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                                .clickable { if (avatarBytes != null) showFullPhoto = true },
                            contentAlignment = Alignment.Center
                        ) {
                            val occupantBmp = rememberAvatarBitmap(avatarBytes)
                            if (occupantBmp != null) {
                                Image(
                                    bitmap = occupantBmp,
                                    contentDescription = "${strings.profilePhotoOfPrefix} ${occupant.nickname}",
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = occupant.nickname.take(1).uppercase(Locale.getDefault()),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = displayName,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "@${occupant.nickname}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ProfileInfoField(
                        label = strings.presenceStatusLabel,
                        value = occupant.statusText.ifBlank { occupant.presence.name },
                        emphasize = true
                    )
                    ProfileInfoField(
                        label = strings.roomRoleLabel,
                        value = "${occupant.role.name} (${occupant.affiliation.name})"
                    )
                    if (vCardFullName.isNotBlank() && !vCardFullName.equals(displayName, ignoreCase = true)) {
                        ProfileInfoField(
                            label = strings.vcardFullNameLabel,
                            value = vCardFullName
                        )
                    }
                    if (vCardBio.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardBioLabel,
                            value = vCardBio
                        )
                    }
                    ProfileInfoField(
                        label = strings.organizationLabel,
                        value = orgDisplay
                    )
                    if (vCardOrgUnit.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardOrgUnitLabel,
                            value = vCardOrgUnit
                        )
                    }
                    if (vCardTitle.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardTitleLabel,
                            value = vCardTitle
                        )
                    }
                    if (vCardRole.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardRoleLabel,
                            value = vCardRole
                        )
                    }
                    if (vCardEmailHome.isNotBlank() && vCardEmailWork.isNotBlank() && !vCardEmailHome.equals(vCardEmailWork, ignoreCase = true)) {
                        ProfileInfoField(
                            label = strings.vcardEmailHomeLabel,
                            value = vCardEmailHome
                        )
                        ProfileInfoField(
                            label = strings.vcardEmailWorkLabel,
                            value = vCardEmailWork
                        )
                    } else {
                        ProfileInfoField(
                            label = strings.emailLabel,
                            value = primaryEmailDisplay
                        )
                    }
                    if (vCardPhoneHome.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardPhoneHomeLabel,
                            value = vCardPhoneHome
                        )
                    }
                    if (vCardPhoneWork.isNotBlank() && !vCardPhoneWork.equals(vCardPhoneHome, ignoreCase = true)) {
                        ProfileInfoField(
                            label = strings.vcardPhoneWorkLabel,
                            value = vCardPhoneWork
                        )
                    }
                    if (vCardWebsite.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardWebsiteLabel,
                            value = vCardWebsite
                        )
                    }
                    if (vCardBirthday.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardBirthdayLabel,
                            value = vCardBirthday
                        )
                    }
                    if (vCardCity.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardCityLabel,
                            value = vCardCity
                        )
                    }
                    if (vCardCountry.isNotBlank()) {
                        ProfileInfoField(
                            label = strings.vcardCountryLabel,
                            value = vCardCountry
                        )
                    }
                    ProfileInfoField(
                        label = strings.jidXmppAddressLabel,
                        value = effectiveJid.ifBlank { "-" }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetSelectedProfileOccupant(null)
                        onRestoreOccupantMenuIfPending()
                    },
                    modifier = Modifier.testTag("profile_info_close_button")
                ) {
                    Text(strings.close)
                }
            },
            shape = RoundedCornerShape(20.dp)
        )

        if (showFullPhoto && avatarBytes != null) {
            ClayAlertDialog(
                onDismissRequest = { showFullPhoto = false },
                title = { Text("${strings.vcardPhotoDesc} ${occupant.nickname}") },
                text = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val fullBmp = rememberAvatarBitmap(avatarBytes)
                        if (fullBmp != null) {
                            Image(
                                bitmap = fullBmp,
                                contentDescription = strings.profilePhotoDesc,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFullPhoto = false }) {
                        Text(strings.closePhotoBtn)
                    }
                }
            )
        }
    }
}

@Composable
private fun ProfileInfoField(
    label: String,
    value: String,
    emphasize: Boolean = false
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun StoryOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

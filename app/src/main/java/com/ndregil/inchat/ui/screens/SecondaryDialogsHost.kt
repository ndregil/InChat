package com.ndregil.inchat.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.R
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.RegistrationState
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.AttachmentSendDialog
import com.ndregil.inchat.ui.components.ChatThemeSettingsDialog
import com.ndregil.inchat.ui.components.ClientCapsDialog
import com.ndregil.inchat.ui.components.InlineUrlImagePreviews
import com.ndregil.inchat.ui.components.JoinCreateRoomDialog
import com.ndregil.inchat.ui.components.LinkifiedText
import com.ndregil.inchat.ui.components.OccupantRosterSheet
import com.ndregil.inchat.ui.components.PendingAttachment
import com.ndregil.inchat.ui.components.StanzaConsoleSheet
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import com.ndregil.inchat.ui.theme.ClayAlertDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SecondaryDialogsHost(
    viewModel: XmppViewModel,
    activeRoom: XmppRoom?,
    allRooms: List<XmppRoom>,
    currentAccount: XmppAccount,
    savedAccounts: List<XmppAccount>,
    accountConnectionStatuses: Map<String, ConnectionStatus>,
    registrationState: RegistrationState,
    activeNavIndex: Int,
    discoverAccountJid: String,
    joinCreatePreferredAccountJid: String,
    onClearJoinCreatePreferredAccountJid: () -> Unit,
    joinCreatePreferredMucDomain: String = "",
    onClearJoinCreatePreferredMucDomain: () -> Unit = {},
    showAddAccountDialog: Boolean,
    onDismissAddAccountDialog: () -> Unit,
    pendingAttachment: PendingAttachment?,
    currentInput: String,
    onClearPendingAttachment: () -> Unit,
    selectedCapsOccupant: RoomOccupant?,
    onClearCapsOccupant: () -> Unit,
    showTopicDetailDialog: Boolean,
    onDismissTopicDetailDialog: () -> Unit,
    editTopicText: String,
    onEditTopicTextChange: (String) -> Unit,
    pendingConfirmActionType: String?,
    pendingConfirmRoomJid: String?,
    pendingConfirmRoomAccountJid: String?,
    pendingConfirmRoomName: String?,
    pendingConfirmRoomIsGroup: Boolean,
    onClearPendingConfirmAction: () -> Unit,
    onCloseDirectConversation: () -> Unit,
    changeNickTargetRoom: XmppRoom?,
    onClearChangeNickTargetRoom: () -> Unit,
    showOmemoSecurityDialog: Boolean,
    omemoSecurityTargetJid: String?,
    omemoSecurityTargetAccountJid: String?,
    isOmemoActiveFor: (String, String?) -> Boolean,
    onDismissOmemoSecurityDialog: () -> Unit,
    onViewOccupantProfile: ((RoomOccupant) -> Unit)? = null,
    onMarkReturnToRosterAfterAdmin: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val isRosterOpen by viewModel.isRosterSheetOpen.collectAsStateWithLifecycle()
    val isStanzaConsoleOpen by viewModel.isStanzaConsoleOpen.collectAsStateWithLifecycle()
    val isJoinCreateOpen by viewModel.isJoinCreateDialogOpen.collectAsStateWithLifecycle()
    val isThemeWallpaperOpen by viewModel.isThemeWallpaperDialogOpen.collectAsStateWithLifecycle()
    val isTopicModalOpen by viewModel.isTopicModalOpen.collectAsStateWithLifecycle()
    val pendingOmemoBypass by viewModel.pendingOmemoBypass.collectAsStateWithLifecycle()
    val pendingOmemoTrust by viewModel.pendingOmemoTrust.collectAsStateWithLifecycle()

    if (isRosterOpen) {
        val rosterSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val occupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            viewModel.refreshRoomOccupants()
        }
        OccupantRosterSheet(
            occupants = occupants,
            roomName = activeRoom?.name ?: strings.roomTitle,
            sheetState = rosterSheetState,
            roomJid = activeRoom?.jid ?: "",
            onDismiss = { viewModel.isRosterSheetOpen.value = false },
            onRefresh = { viewModel.refreshRoomOccupants() },
            onWhisperClick = { occ ->
                viewModel.setWhisperTarget(
                    occ,
                    roomJid = activeRoom?.jid,
                    accountJid = activeRoom?.accountJid
                )
            },
            onMentionClick = { occ ->
                viewModel.insertMention(occ.nickname)
                viewModel.isRosterSheetOpen.value = false
            },
            onOpenAdminPanel = {
                onMarkReturnToRosterAfterAdmin()
                activeRoom?.let { viewModel.openAdminPanel(it.jid, it.accountJid.ifBlank { null }) }
            },
            onQuerySoftwareVersion = { jid, callback -> viewModel.querySoftwareVersion(jid, callback) },
            onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, callback -> viewModel.querySoftwareVersion(jid, forceRefresh, callback) },
            onViewProfile = onViewOccupantProfile,
            onGrantOwnership = { jid -> activeRoom?.let { room -> viewModel.grantOwnership(room.jid, jid) } },
            onGrantAdmin = { jid -> activeRoom?.let { room -> viewModel.grantAdmin(room.jid, jid) } },
            onGrantModerator = { nick -> activeRoom?.let { room -> viewModel.grantModerator(room.jid, nick) } },
            onGrantMembership = { jid -> activeRoom?.let { room -> viewModel.grantMembership(room.jid, jid) } },
            onGrantVoice = { nick -> activeRoom?.let { room -> viewModel.grantVoice(room.jid, nick) } },
            onRevokeVoice = { nick -> activeRoom?.let { room -> viewModel.revokeVoice(room.jid, nick) } },
            onKickUser = { nick, reason -> activeRoom?.let { room -> viewModel.kickParticipant(room.jid, nick, reason) } },
            onBanUser = { jid, reason -> activeRoom?.let { room -> viewModel.banUser(room.jid, jid, reason) } },
            myFallbackRole = activeRoom?.myRole ?: OccupantRole.NONE,
            myFallbackAffiliation = activeRoom?.myAffiliation ?: OccupantAffiliation.NONE
        )
    }

    if (isStanzaConsoleOpen) {
        val stanzaSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val stanzaLogs by viewModel.stanzaLogs.collectAsStateWithLifecycle()
        StanzaConsoleSheet(
            logs = stanzaLogs,
            sheetState = stanzaSheetState,
            onDismiss = { viewModel.isStanzaConsoleOpen.value = false },
            onSendRawStanza = { xml -> viewModel.sendRawXmlStanza(xml) }
        )
    }

    if (isJoinCreateOpen) {
        val joinStatus by viewModel.joinStatus.collectAsStateWithLifecycle()
        val isJoinLoading by viewModel.isJoinLoading.collectAsStateWithLifecycle()
        val initialJoinAcct = joinCreatePreferredAccountJid.ifBlank {
            if (activeNavIndex == 3) discoverAccountJid else currentAccount.jid
        }

        JoinCreateRoomDialog(
            defaultNickname = currentAccount.nickname,
            isLoading = isJoinLoading,
            status = joinStatus,
            defaultMucDomain = joinCreatePreferredMucDomain.ifBlank {
                currentAccount.domain.trim().takeIf { it.isNotBlank() }?.let { "conference.$it" } ?: ""
            },
            onDismiss = {
                onClearJoinCreatePreferredAccountJid()
                onClearJoinCreatePreferredMucDomain()
                viewModel.isJoinCreateDialogOpen.value = false
                viewModel.clearJoinStatus()
            },
            onJoinOrCreate = { jid, name, nick, topic, pwd, save ->
                viewModel.joinOrCreateRoom(jid, name, nick, topic, pwd, save)
            },
            availableAccounts = savedAccounts,
            selectedAccountJid = initialJoinAcct,
            onJoinOrCreateWithAccount = { jid, name, nick, topic, pwd, save, acct ->
                viewModel.joinOrCreateRoom(jid, name, nick, topic, pwd, save, accountJid = acct)
            },
            accountConnectionStatuses = accountConnectionStatuses
        )
    }

    if (isThemeWallpaperOpen) {
        ChatThemeSettingsDialog(
            currentTheme = activeRoom?.bubbleTheme ?: "dregil-theme",
            currentWallpaper = activeRoom?.wallpaperStyle ?: "default",
            onSave = { theme: String, wallpaper: String ->
                activeRoom?.let { room ->
                    viewModel.updateRoomThemeAndWallpaper(room.jid, theme, wallpaper)
                }
            },
            onDismiss = { viewModel.isThemeWallpaperDialogOpen.value = false }
        )
    }

    if (showAddAccountDialog) {
        AddOrRegisterAccountDialog(
            registrationState = registrationState,
            onDismiss = {
                viewModel.resetRegistrationState()
                onDismissAddAccountDialog()
            },
            onAddAccount = { jid, pwd, host, port, useTls ->
                viewModel.addAndConnectAccount(jid, pwd, host, port, useTls)
                onDismissAddAccountDialog()
            },
            onRegisterAccount = { user, pass, dom, host, port, nick, email, tls ->
                viewModel.registerAccount(
                    username = user,
                    password = pass,
                    domain = dom,
                    host = host,
                    port = port,
                    nickname = nick,
                    email = email,
                    useTls = tls,
                    autoLogin = true
                )
            },
            onResetRegistrationState = { viewModel.resetRegistrationState() },
            onSolveCaptcha = { challenge, answer, extraFields ->
                viewModel.submitCaptchaAnswer(challenge, answer, extraFields, autoLogin = true)
            }
        )
    }

    pendingAttachment?.let { pending ->
        val peerJid = pending.targetJid?.takeIf { it.isNotBlank() }
            ?: activeRoom?.takeIf { !it.isGroupChat }?.jid.orEmpty()
        val canUseJingleP2p = peerJid.isNotBlank() && activeRoom?.isGroupChat != true
        AttachmentSendDialog(
            attachment = pending,
            initialDescription = currentInput,
            allowJingleP2p = canUseJingleP2p,
            onConfirmJingleP2p = if (canUseJingleP2p) {
                {
                    viewModel.sendFileViaJingleP2p(
                        peerJid = peerJid,
                        uri = pending.uri,
                        fileName = pending.fileName,
                        mimeType = pending.mimeType,
                        accountJid = activeRoom?.accountJid?.ifBlank { null }
                    )
                    if (currentInput.isNotBlank()) {
                        viewModel.currentInputText.value = ""
                        viewModel.resetInputCursor()
                    }
                    onClearPendingAttachment()
                }
            } else null,
            onDismiss = onClearPendingAttachment,
            onConfirm = { description ->
                viewModel.sendFile(
                    uri = pending.uri,
                    fileName = pending.fileName,
                    fileSize = pending.fileSize,
                    mimeType = pending.mimeType,
                    description = description
                )
                if (currentInput.isNotBlank()) {
                    viewModel.currentInputText.value = ""
                    viewModel.resetInputCursor()
                }
                onClearPendingAttachment()
            }
        )
    }

    selectedCapsOccupant?.let { occ ->
        val roomSnapshot = activeRoom
        val resolvedTargetJid = occ.fullJid.ifBlank {
            if (roomSnapshot != null && occ.nickname.isNotBlank()) {
                "${roomSnapshot.jid}/${occ.nickname}"
            } else occ.jid
        }
        ClientCapsDialog(
            clientCaps = occ.clientCaps,
            userName = "${occ.nickname} (${occ.jid.ifBlank { strings.mucOccupantLabel }})",
            targetJid = resolvedTargetJid,
            onQuerySoftwareVersion = { jid, onResult -> viewModel.querySoftwareVersion(jid, onResult) },
            onQuerySoftwareVersionWithRefresh = { jid, forceRefresh, onResult -> viewModel.querySoftwareVersion(jid, forceRefresh, onResult) },
            onDismiss = onClearCapsOccupant
        )
    }

    if (showTopicDetailDialog) {
        activeRoom?.let { topicRoom ->
            val currentTopic = topicRoom.topic
            ClayAlertDialog(
                onDismissRequest = onDismissTopicDetailDialog,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.roomTopicHeaderPrefix} ${topicRoom.name}", style = MaterialTheme.typography.titleMedium)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .testTag("topic_detail_scroll_container"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            SelectionContainer {
                                LinkifiedText(
                                    text = if (currentTopic.isNotBlank()) currentTopic else strings.noRoomTopicSetNotice,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    linkColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        if (currentTopic.isNotBlank()) {
                            InlineUrlImagePreviews(text = currentTopic)
                        }
                        SelectionContainer {
                            Text(
                                text = "${strings.roomJidShortPrefix} ${topicRoom.jid}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    val isOwner = topicRoom.myRole == OccupantRole.OWNER || topicRoom.myAffiliation == OccupantAffiliation.OWNER
                    val isAdmin = topicRoom.myRole == OccupantRole.ADMIN || topicRoom.myAffiliation == OccupantAffiliation.ADMIN
                    val isModerator = topicRoom.myRole == OccupantRole.MODERATOR
                    val allowSubjectChange = viewModel.roomAdminInfo.value?.isSubjectModifiable ?: false
                    val canChange = isOwner || isAdmin || isModerator || allowSubjectChange
                    if (canChange) {
                        Button(
                            onClick = {
                                onDismissTopicDetailDialog()
                                onEditTopicTextChange(currentTopic)
                                viewModel.isTopicModalOpen.value = true
                            },
                            modifier = Modifier.testTag("btn_topic_detail_edit")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.editTopicDesc)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismissTopicDetailDialog,
                        modifier = Modifier.testTag("btn_topic_detail_close")
                    ) {
                        Text(strings.close)
                    }
                }
            )
        }
    }

    if (isTopicModalOpen) {
        activeRoom?.let { topicModalRoom ->
            ClayAlertDialog(
                onDismissRequest = { viewModel.isTopicModalOpen.value = false },
                title = { Text(strings.editRoomTopicTitle) },
                text = {
                    Column {
                        Text(
                            text = "${strings.topicBroadcastPrefix} (${topicModalRoom.name}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        OutlinedTextField(
                            value = editTopicText,
                            onValueChange = onEditTopicTextChange,
                            label = { Text(strings.newTopicLabel) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            maxLines = 3
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.updateTopic(editTopicText)
                            viewModel.isTopicModalOpen.value = false
                        }
                    ) {
                        Text(strings.save)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.isTopicModalOpen.value = false }) {
                        Text(strings.cancel)
                    }
                }
            )
        }
    }

    val confirmActionEnum = pendingConfirmActionType?.let { typeName ->
        runCatching { RoomActionConfirmationType.valueOf(typeName) }.getOrNull()
    }
    val confirmTargetJid = pendingConfirmRoomJid
    val confirmTargetAccountJid = pendingConfirmRoomAccountJid?.ifBlank { null }
    if (confirmActionEnum != null && !confirmTargetJid.isNullOrBlank()) {
        val displayRoomName = pendingConfirmRoomName?.ifBlank { confirmTargetJid } ?: confirmTargetJid
        val dialogUiData = when (confirmActionEnum) {
            RoomActionConfirmationType.DELETE_ROOM_OR_BOOKMARK -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_delete_room_title),
                message = stringResource(R.string.confirm_delete_room_message, displayRoomName),
                confirmText = strings.delete,
                isDestructive = true
            )
            RoomActionConfirmationType.CLEAR_CHAT_HISTORY -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_clear_history_title),
                message = stringResource(R.string.confirm_clear_history_message, displayRoomName),
                confirmText = strings.delete,
                isDestructive = true
            )
            RoomActionConfirmationType.LEAVE_ROOM -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_leave_room_title),
                message = stringResource(R.string.confirm_leave_room_message, displayRoomName),
                confirmText = stringResource(R.string.action_leave),
                isDestructive = true
            )
            RoomActionConfirmationType.CLOSE_CONVERSATION -> RoomActionDialogUiData(
                title = stringResource(R.string.confirm_close_conversation_title),
                message = stringResource(R.string.confirm_close_conversation_message, displayRoomName),
                confirmText = strings.confirm,
                isDestructive = false
            )
            RoomActionConfirmationType.BLOCK_CONTACT -> RoomActionDialogUiData(
                title = strings.confirmBlockTitle,
                message = String.format(strings.confirmBlockMessage, displayRoomName),
                confirmText = strings.blockContact,
                isDestructive = true
            )
        }
        ClayAlertDialog(
            onDismissRequest = onClearPendingConfirmAction,
            accentGlow = if (dialogUiData.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (dialogUiData.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(text = dialogUiData.title, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(text = dialogUiData.message)
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (confirmActionEnum) {
                            RoomActionConfirmationType.DELETE_ROOM_OR_BOOKMARK -> {
                                viewModel.deleteRoom(confirmTargetJid, confirmTargetAccountJid)
                            }
                            RoomActionConfirmationType.CLEAR_CHAT_HISTORY -> {
                                viewModel.clearRoomChatHistory(confirmTargetJid, confirmTargetAccountJid)
                                if (!pendingConfirmRoomIsGroup) {
                                    onCloseDirectConversation()
                                }
                            }
                            RoomActionConfirmationType.LEAVE_ROOM -> {
                                viewModel.leaveRoom(confirmTargetJid, confirmTargetAccountJid)
                            }
                            RoomActionConfirmationType.CLOSE_CONVERSATION -> {
                                viewModel.closeConversation(confirmTargetJid, confirmTargetAccountJid)
                                onCloseDirectConversation()
                            }
                            RoomActionConfirmationType.BLOCK_CONTACT -> {
                                viewModel.blockContact(confirmTargetJid, confirmTargetAccountJid)
                                Toast.makeText(context, strings.contactBlockedToast, Toast.LENGTH_SHORT).show()
                            }
                        }
                        onClearPendingConfirmAction()
                    },
                    colors = if (dialogUiData.isDestructive) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.testTag("btn_confirm_room_action")
                ) {
                    Text(dialogUiData.confirmText)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = onClearPendingConfirmAction,
                    modifier = Modifier.testTag("btn_cancel_room_action")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    changeNickTargetRoom?.let { targetRoom ->
        val targetAcctBare = targetRoom.accountJid.trim().substringBefore("/").lowercase()
        val targetAcct = remember(targetAcctBare, savedAccounts, currentAccount) {
            savedAccounts.find {
                it.jid.trim().substringBefore("/").lowercase().equals(targetAcctBare, ignoreCase = true)
            } ?: currentAccount
        }
        val initialNick = remember(targetRoom.jid, targetRoom.accountJid, targetRoom.myNickname, targetAcct.nickname, targetAcct.username) {
            targetRoom.myNickname.ifBlank {
                targetAcct.nickname.ifBlank { targetAcct.username }
            }
        }
        var nickInput by rememberSaveable(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(initialNick) }
        var nickErrorText by rememberSaveable(targetRoom.jid, targetRoom.accountJid) { mutableStateOf<String?>(null) }
        var isSavingNick by remember(targetRoom.jid, targetRoom.accountJid) { mutableStateOf(false) }
        val nickEmptyError = stringResource(R.string.room_change_nick_empty_error)
        val nickUpdatedToast = stringResource(R.string.room_change_nick_updated_toast)
        val nickFailedToast = stringResource(R.string.room_change_nick_failed_toast)
        ClayAlertDialog(
            onDismissRequest = { if (!isSavingNick) onClearChangeNickTargetRoom() },
            title = {
                Text(
                    text = stringResource(R.string.room_change_nick_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = targetRoom.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = nickInput,
                        onValueChange = {
                            nickInput = it
                            if (nickErrorText != null && it.isNotBlank()) {
                                nickErrorText = null
                            }
                        },
                        enabled = !isSavingNick,
                        label = { Text(stringResource(R.string.room_change_nick_label)) },
                        placeholder = { Text(stringResource(R.string.room_change_nick_placeholder)) },
                        singleLine = true,
                        isError = nickErrorText != null,
                        supportingText = nickErrorText?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_change_nick_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSavingNick,
                    onClick = {
                        val trimmed = nickInput.trim()
                        if (trimmed.isBlank()) {
                            nickErrorText = nickEmptyError
                            return@Button
                        }
                        if (trimmed.contains('/') || trimmed.any { it.isISOControl() }) {
                            nickErrorText = strings.nicknameInvalidError
                            return@Button
                        }
                        if (trimmed == targetRoom.myNickname.trim()) {
                            Toast.makeText(context, strings.nicknameUnchangedNotice, Toast.LENGTH_SHORT).show()
                            onClearChangeNickTargetRoom()
                            return@Button
                        }
                        isSavingNick = true
                        nickErrorText = null
                        viewModel.updateRoomNickname(
                            roomJid = targetRoom.jid,
                            nickname = trimmed,
                            accountJid = targetRoom.accountJid.ifBlank { null },
                            onResultWithStatus = { result ->
                                isSavingNick = false
                                result.fold(
                                    onSuccess = { outcome ->
                                        val msg = if (outcome.appliedLive) nickUpdatedToast else strings.nicknameSavedOfflineNotice
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        onClearChangeNickTargetRoom()
                                    },
                                    onFailure = { err ->
                                        val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                            ?: err.message?.takeIf { it.isNotBlank() }
                                            ?: nickFailedToast
                                        nickErrorText = errMsg
                                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        )
                    },
                    modifier = Modifier.testTag("btn_save_room_nick")
                ) {
                    if (isSavingNick) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(stringResource(R.string.room_change_nick_save))
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !isSavingNick,
                    onClick = onClearChangeNickTargetRoom,
                    modifier = Modifier.testTag("btn_cancel_room_nick")
                ) {
                    Text(stringResource(R.string.room_change_nick_cancel))
                }
            }
        )
    }

    if (showOmemoSecurityDialog) {
        val rawTargetJid = omemoSecurityTargetJid ?: activeRoom?.jid ?: ""
        val targetJid = rawTargetJid.trim().substringBefore("/")
        val roomMatch = allRooms.find { it.jid.substringBefore("/").equals(targetJid, ignoreCase = true) }
        val targetName = roomMatch?.name ?: targetJid.substringBefore("@")
        val isGroup = roomMatch?.isGroupChat ?: isMucJidHelper(targetJid)
        val targetAccountJid = omemoSecurityTargetAccountJid?.ifBlank { null }
            ?: activeRoom?.accountJid?.ifBlank { null }
            ?: roomMatch?.accountJid?.ifBlank { null }
        val isEnabled = if (targetJid.isNotBlank()) isOmemoActiveFor(targetJid, targetAccountJid) else false
        val autoTrust by viewModel.autoTrustOmemo.collectAsStateWithLifecycle()

        OmemoSecurityDialog(
            targetJid = targetJid,
            targetName = targetName,
            isGroupChat = isGroup,
            isOmemoEnabled = isEnabled,
            onToggleOmemo = { enabled ->
                if (targetJid.isNotBlank()) {
                    viewModel.setOmemoEnabledFor(targetJid, enabled, targetAccountJid)
                }
            },
            ownDeviceId = viewModel.getOwnOmemoDeviceId(targetAccountJid),
            ownFingerprint = viewModel.getOwnOmemoFingerprint(targetAccountJid),
            autoTrust = autoTrust,
            onToggleAutoTrust = { viewModel.setAutoTrustOmemo(it, targetAccountJid) },
            onGetFingerprints = { jid -> viewModel.getActiveFingerprints(jid, targetAccountJid) },
            onDismiss = onDismissOmemoSecurityDialog
        )
    }

    pendingOmemoBypass?.let {
        ClayAlertDialog(
            onDismissRequest = { viewModel.dismissOmemoBypassPrompt() },
            accentGlow = Color(0xFFF59E0B),
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = stringResource(R.string.omemo_warning_cd),
                    tint = Color(0xFFF59E0B)
                )
            },
            title = {
                Text(text = stringResource(R.string.omemo_bypass_title), fontWeight = FontWeight.Bold)
            },
            text = {
                Text(stringResource(R.string.omemo_err_unsupported))
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmSendWithoutEncryptionOnce() },
                    modifier = Modifier.testTag("btn_omemo_send_plaintext_once")
                ) {
                    Text(stringResource(R.string.omemo_bypass_send_plaintext))
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { viewModel.dismissOmemoBypassPrompt() },
                    modifier = Modifier.testTag("btn_omemo_cancel_send")
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingOmemoTrust?.let { trustAction ->
        val cancelFocusRequester = remember { FocusRequester() }
        val skippedNullCount = remember(trustAction.devices) {
            trustAction.devices.count { it.fingerprint == null }
        }
        val hasAnyTrustable = remember(trustAction.devices) {
            trustAction.devices.any { it.fingerprint != null }
        }

        ClayAlertDialog(
            onDismissRequest = { viewModel.dismissOmemoTrustPrompt() },
            accentGlow = MaterialTheme.colorScheme.tertiary,
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            title = {
                Text(text = stringResource(R.string.omemo_trust_dialog_title), fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = trustAction.targetJid,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.omemo_trust_verify_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    trustAction.devices.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.omemo_trust_device_id, item.device.deviceId),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val fpString = item.fingerprint?.toString()
                                if (fpString.isNullOrBlank()) {
                                    Text(
                                        text = stringResource(R.string.omemo_trust_fingerprint_unavailable),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Text(
                                        text = fpString.chunked(8).joinToString(" "),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (skippedNullCount > 0) {
                        Text(
                            text = stringResource(R.string.omemo_trust_skipped_null_fp, skippedNullCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                LaunchedEffect(trustAction.failedMessageId) {
                    androidx.compose.runtime.withFrameNanos { }
                    runCatching { cancelFocusRequester.requestFocus() }
                }
                Button(
                    onClick = { viewModel.dismissOmemoTrustPrompt() },
                    modifier = Modifier
                        .focusRequester(cancelFocusRequester)
                        .testTag("btn_omemo_trust_cancel")
                ) {
                    Text(stringResource(R.string.omemo_trust_cancel))
                }
            },
            dismissButton = {
                if (hasAnyTrustable) {
                    OutlinedButton(
                        onClick = { viewModel.confirmTrustOmemoDevicesAndRetry() },
                        modifier = Modifier.testTag("btn_omemo_trust_confirm_resend")
                    ) {
                        Text(stringResource(R.string.omemo_trust_confirm_and_resend))
                    }
                }
            }
        )
    }
}

private fun isMucJidHelper(jid: String): Boolean {
    val domain = jid.substringAfter("@", "")
    return domain.contains("conference", true) ||
        domain.contains("muc.", true) ||
        domain.contains("chat.", true) ||
        domain.contains("rooms.", true)
}

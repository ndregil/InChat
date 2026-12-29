package com.ndregil.inchat.ui.screens

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.data.local.entity.RoomConfigEntity
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.RoomAdminPanel
import com.ndregil.inchat.ui.components.RoomConfigurationDialog
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import org.jivesoftware.smackx.muc.RoomInfo

@Composable
internal fun RoomManagementDialogsHost(
    viewModel: XmppViewModel,
    activeRoom: XmppRoom?,
    roomConfigs: List<RoomConfigEntity>,
    isConfigNicknameOnly: Boolean,
    roomConfigInfo: RoomInfo?,
    onClearConfigNicknameOnly: () -> Unit,
    onClearRoomConfigInfo: () -> Unit,
    onAdminPanelDismissed: () -> Unit = {}
) {
    val isRoomConfigOpen by viewModel.isRoomConfigOpen.collectAsStateWithLifecycle()
    val isAdminPanelOpen by viewModel.isAdminPanelOpen.collectAsStateWithLifecycle()
    if (!isRoomConfigOpen && !isAdminPanelOpen) return

    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val targetManagementRoom by viewModel.targetManagementRoom.collectAsStateWithLifecycle()
    val roomAdminInfo by viewModel.roomAdminInfo.collectAsStateWithLifecycle()
    val roomServerConfig by viewModel.roomServerConfig.collectAsStateWithLifecycle()
    val moderationHistory by viewModel.managementRoomModerationHistory.collectAsStateWithLifecycle()
    val isRoomConfigLoading by viewModel.isRoomConfigLoading.collectAsStateWithLifecycle()
    val ownersList by viewModel.ownersList.collectAsStateWithLifecycle()
    val adminsList by viewModel.adminsList.collectAsStateWithLifecycle()
    val membersList by viewModel.membersList.collectAsStateWithLifecycle()
    val outcastsList by viewModel.outcastsList.collectAsStateWithLifecycle()
    val isLoadingAffiliations by viewModel.isLoadingAffiliations.collectAsStateWithLifecycle()

    if (isRoomConfigOpen) {
        (targetManagementRoom ?: activeRoom)?.let { room ->
            val config = roomConfigs.find {
                it.roomJid.equals(room.jid, ignoreCase = true) &&
                    (room.accountJid.isBlank() || it.accountJid.isBlank() || it.accountJid.equals(room.accountJid, ignoreCase = true))
            }
            val dialogAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
            val roomAccountJid = room.accountJid.ifBlank { null }
            RoomConfigurationDialog(
                roomJid = room.jid,
                initialInfo = roomConfigInfo ?: roomAdminInfo,
                initialServerConfig = roomServerConfig,
                fallbackRoomName = room.name,
                fallbackSubject = room.topic,
                fallbackPassword = room.password.orEmpty(),
                fallbackMyNickname = room.myNickname,
                moderationMessages = moderationHistory,
                isLoading = isRoomConfigLoading,
                isPersonalOnly = false,
                isNicknameOnly = isConfigNicknameOnly,
                ownersList = ownersList,
                adminsList = adminsList,
                membersList = membersList,
                outcastsList = outcastsList,
                isLoadingAffiliations = isLoadingAffiliations,
                onLoadAffiliations = { viewModel.loadRoomAffiliations(room.jid, roomAccountJid) },
                onGrantOwnership = { jid -> viewModel.grantOwnership(room.jid, jid, roomAccountJid) },
                onGrantAdmin = { jid -> viewModel.grantAdmin(room.jid, jid, roomAccountJid) },
                onGrantMembership = { jid -> viewModel.grantMembership(room.jid, jid, roomAccountJid) },
                onBanUser = { jid, reason -> viewModel.banUser(room.jid, jid, reason, roomAccountJid) },
                onRevokeAffiliation = { jid -> viewModel.grantNone(room.jid, jid, roomAccountJid) },
                myRole = room.myRole,
                myAffiliation = room.myAffiliation,
                initialNotificationMode = config?.notificationMode ?: 0,
                onDismiss = {
                    viewModel.isRoomConfigOpen.value = false
                    onClearConfigNicknameOnly()
                    onClearRoomConfigInfo()
                    viewModel.clearTargetManagementRoom()
                },
                onUpdateNickname = { newNick -> viewModel.updateRoomNickname(room.jid, newNick, roomAccountJid) },
                onUpdateNicknameWithResult = { newNick, callback ->
                    viewModel.updateRoomNickname(
                        roomJid = room.jid,
                        nickname = newNick,
                        accountJid = roomAccountJid,
                        onResultWithStatus = { result ->
                            result.fold(
                                onSuccess = { outcome ->
                                    val msg = if (outcome.appliedLive) strings.nicknameUpdatedSuccess else strings.nicknameSavedOfflineNotice
                                    if (isConfigNicknameOnly) {
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                    callback(true, msg)
                                },
                                onFailure = { err ->
                                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                        ?: err.message?.takeIf { it.isNotBlank() }
                                        ?: strings.nicknameConflictError
                                    callback(false, msg)
                                }
                            )
                        }
                    )
                },
                onUpdateTopic = { newTopic -> viewModel.updateTopic(newTopic, room.jid, roomAccountJid) },
                onUpdateRoomAvatar = { uri -> viewModel.updateRoomAvatar(room.jid, room.name, uri, roomAccountJid) },
                roomAvatar = remember(room.jid, dialogAvatarRev) { viewModel.getRoomAvatar(room.jid, roomAccountJid) },
                onSaveConfig = { name, desc, subj, persistent, public, membersOnly, moderated, allowSubjChange, pass, notifMode, maxUsers, enableLogging, allowInvites, whois ->
                    viewModel.configureRoom(
                        roomJid = room.jid,
                        roomName = name,
                        description = desc,
                        subject = subj,
                        isPersistent = persistent,
                        isPublic = public,
                        isMembersOnly = membersOnly,
                        isModerated = moderated,
                        allowSubjectChange = allowSubjChange,
                        password = pass,
                        notificationMode = notifMode,
                        maxUsers = maxUsers,
                        enableLogging = enableLogging,
                        allowInvites = allowInvites,
                        whois = whois,
                        accountJid = roomAccountJid
                    )
                }
            )
        }
    }

    if (isAdminPanelOpen) {
        (targetManagementRoom ?: activeRoom)?.let { adminRoom ->
            val roomJid = adminRoom.jid
            val allRoomOccupants by viewModel.allRoomOccupants.collectAsStateWithLifecycle()
            val activeOccupants by viewModel.activeRoomOccupants.collectAsStateWithLifecycle()
            val adminAccountJid = adminRoom.accountJid.ifBlank { null }
            val occupants = remember(allRoomOccupants, activeOccupants, activeRoom, roomJid, adminAccountJid) {
                val normRoom = roomJid.trim().substringBefore("/").lowercase()
                val normAcct = adminAccountJid?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                val compositeKey = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else ""
                val fromAll = when {
                    compositeKey.isNotBlank() -> {
                        allRoomOccupants[compositeKey]
                            ?: allRoomOccupants.entries.firstOrNull {
                                it.key.equals(compositeKey, ignoreCase = true)
                            }?.value
                    }
                    else -> {
                        allRoomOccupants[normRoom]
                            ?: allRoomOccupants[roomJid]
                            ?: allRoomOccupants.entries.firstOrNull {
                                it.key.substringAfter("|").equals(normRoom, ignoreCase = true)
                            }?.value
                    }
                }
                fromAll ?: if (activeRoom?.jid?.equals(roomJid, ignoreCase = true) == true &&
                    (normAcct.isBlank() || activeRoom.accountJid.equals(normAcct, ignoreCase = true))
                ) {
                    activeOccupants
                } else {
                    emptyList()
                }
            }
            val adminAvatarRev by viewModel.avatarRevision.collectAsStateWithLifecycle()
            val discoParticipants by viewModel.discoParticipants.collectAsStateWithLifecycle()
            val discoParticipantsCount by viewModel.discoParticipantsCount.collectAsStateWithLifecycle()
            val discoParticipantsError by viewModel.discoParticipantsError.collectAsStateWithLifecycle()
            val isLoadingDiscoParticipants by viewModel.isLoadingDiscoParticipants.collectAsStateWithLifecycle()
            RoomAdminPanel(
                roomJid = roomJid,
                roomName = adminRoom.name,
                occupants = occupants,
                initialInfo = roomAdminInfo,
                initialServerConfig = roomServerConfig,
                fallbackSubject = adminRoom.topic,
                fallbackPassword = adminRoom.password.orEmpty(),
                fallbackMyNickname = adminRoom.myNickname,
                isLoadingConfig = isRoomConfigLoading,
                ownersList = ownersList,
                adminsList = adminsList,
                membersList = membersList,
                outcastsList = outcastsList,
                isLoadingAffiliations = isLoadingAffiliations,
                discoParticipants = discoParticipants,
                discoParticipantsCount = discoParticipantsCount,
                discoParticipantsError = discoParticipantsError,
                isLoadingDiscoParticipants = isLoadingDiscoParticipants,
                onLoadDiscoParticipants = { viewModel.loadRoomDiscoParticipants(roomJid, adminAccountJid) },
                onDismiss = {
                    viewModel.isAdminPanelOpen.value = false
                    viewModel.clearTargetManagementRoom()
                    onAdminPanelDismissed()
                },
                myRole = adminRoom.myRole,
                myAffiliation = adminRoom.myAffiliation,
                onLoadAffiliations = { viewModel.loadRoomAffiliations(roomJid, adminAccountJid) },
                onUpdateTopic = { newTopic -> viewModel.updateTopic(newTopic, roomJid, adminAccountJid) },
                onUpdateNickname = { newNick -> viewModel.updateRoomNickname(roomJid, newNick, adminAccountJid) },
                onUpdateNicknameWithResult = { newNick, callback ->
                    viewModel.updateRoomNickname(
                        roomJid = roomJid,
                        nickname = newNick,
                        accountJid = adminAccountJid,
                        onResultWithStatus = { result ->
                            result.fold(
                                onSuccess = { outcome ->
                                    callback(
                                        true,
                                        if (outcome.appliedLive) strings.nicknameUpdatedSuccess else strings.nicknameSavedOfflineNotice
                                    )
                                },
                                onFailure = { err ->
                                    val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                                        ?: err.message?.takeIf { it.isNotBlank() }
                                        ?: strings.nicknameConflictError
                                    callback(false, msg)
                                }
                            )
                        }
                    )
                },
                onUpdateRoomAvatar = { uri -> viewModel.updateRoomAvatar(roomJid, adminRoom.name, uri, adminAccountJid) },
                roomAvatar = remember(roomJid, adminAvatarRev) { viewModel.getRoomAvatar(roomJid, adminAccountJid) },
                onSaveConfig = { name, desc, subj, persistent, public, membersOnly, moderated, allowSubjChange, pass, maxUsers, enableLogging, allowInvites, whois ->
                    viewModel.configureRoom(
                        roomJid = roomJid,
                        roomName = name,
                        description = desc,
                        subject = subj,
                        isPersistent = persistent,
                        isPublic = public,
                        isMembersOnly = membersOnly,
                        isModerated = moderated,
                        allowSubjectChange = allowSubjChange,
                        password = pass,
                        maxUsers = maxUsers,
                        enableLogging = enableLogging,
                        allowInvites = allowInvites,
                        whois = whois,
                        accountJid = adminAccountJid
                    )
                },
                onGrantModerator = { nick -> viewModel.grantModerator(roomJid, nick, adminAccountJid) },
                onRevokeModerator = { nick -> viewModel.revokeModerator(roomJid, nick, adminAccountJid) },
                onGrantMembership = { jid -> viewModel.grantMembership(roomJid, jid, adminAccountJid) },
                onRevokeMembership = { jid -> viewModel.revokeMembership(roomJid, jid, adminAccountJid) },
                onGrantAdmin = { jid -> viewModel.grantAdmin(roomJid, jid, adminAccountJid) },
                onRevokeAdmin = { jid -> viewModel.revokeAdmin(roomJid, jid, adminAccountJid) },
                onGrantOwnership = { jid -> viewModel.grantOwnership(roomJid, jid, adminAccountJid) },
                onRevokeOwnership = { jid -> viewModel.revokeOwnership(roomJid, jid, adminAccountJid) },
                onGrantNone = { jid -> viewModel.grantNone(roomJid, jid, adminAccountJid) },
                onGrantVoice = { nick -> viewModel.grantVoice(roomJid, nick, adminAccountJid) },
                onRevokeVoice = { nick -> viewModel.revokeVoice(roomJid, nick, adminAccountJid) },
                onBanUser = { jid, reason -> viewModel.banUser(roomJid, jid, reason, adminAccountJid) },
                onUnbanUser = { jid -> viewModel.unbanUser(roomJid, jid, adminAccountJid) },
                onKickUser = { nick, reason -> viewModel.kickParticipant(roomJid, nick, reason, adminAccountJid) },
                moderationMessages = moderationHistory
            )
        }
    }
}

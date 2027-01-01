package com.ndregil.inchat.ui.screens

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.data.model.XmppRoom
import com.ndregil.inchat.ui.XmppViewModel
import com.ndregil.inchat.ui.components.WhisperBubbleSource
import com.ndregil.inchat.ui.components.WhisperFloatingBubbleOverlay
import com.ndregil.inchat.ui.i18n.LocalAppStrings
import java.util.Locale

@Composable
internal fun GlobalWhisperFloatingBubblesHost(
    viewModel: XmppViewModel,
    activeRoom: XmppRoom?,
    activeRoomMessages: List<XmppMessage>,
    currentOccupantsList: List<RoomOccupant>,
    needsTopInset: Boolean,
    isDarkMode: Boolean
) {
    val strings = LocalAppStrings.current
    val whisperFloatingSessions by viewModel.whisperFloatingSessions.collectAsStateWithLifecycle()
    val activeWhisperSessionKey by viewModel.activeWhisperSessionKey.collectAsStateWithLifecycle()
    val isWhisperBubbleExpanded by viewModel.isWhisperBubbleExpanded.collectAsStateWithLifecycle()
    val whisperMessagesByRoom by viewModel.whisperMessagesByRoom.collectAsStateWithLifecycle()
    val translatingMessageIds by viewModel.translatingMessageIds.collectAsStateWithLifecycle()
    val allRoomOccupantsMap by viewModel.allRoomOccupants.collectAsStateWithLifecycle()
    val allRooms by viewModel.allRooms.collectAsStateWithLifecycle()

    var lastReadWhisperIdBySession by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    // Prune closed sessions from read tracking map to avoid unbounded growth
    LaunchedEffect(whisperFloatingSessions) {
        val activeKeys = whisperFloatingSessions.map { it.sessionKey }.toSet()
        if (lastReadWhisperIdBySession.keys.any { it !in activeKeys }) {
            lastReadWhisperIdBySession = lastReadWhisperIdBySession.filterKeys { it in activeKeys }
        }
    }

    // Mark active source messages as read whenever the unified bubble is expanded on that source
    LaunchedEffect(isWhisperBubbleExpanded, activeWhisperSessionKey, whisperMessagesByRoom, whisperFloatingSessions) {
        if (!isWhisperBubbleExpanded) return@LaunchedEffect
        val activeKey = activeWhisperSessionKey ?: whisperFloatingSessions.lastOrNull()?.sessionKey ?: return@LaunchedEffect
        val activeSess = whisperFloatingSessions.firstOrNull { it.sessionKey == activeKey } ?: return@LaunchedEffect
        val normAcct = activeSess.accountJid.trim().substringBefore("/").lowercase()
        val normRoom = activeSess.roomJid.trim().lowercase()
        val roomCompKey = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else normRoom
        val sessMessages = whisperMessagesByRoom[roomCompKey] ?: whisperMessagesByRoom[normRoom].orEmpty()
        val partnerNick = activeSess.occupant.nickname.trim().lowercase()
        if (partnerNick.isNotBlank()) {
            val latestIncomingId = sessMessages.lastOrNull {
                it.messageType == MessageType.WHISPER &&
                    !it.isMine &&
                    it.senderNickname.equals(partnerNick, ignoreCase = true)
            }?.id
            if (latestIncomingId != null && lastReadWhisperIdBySession[activeKey] != latestIncomingId) {
                lastReadWhisperIdBySession = lastReadWhisperIdBySession + (activeKey to latestIncomingId)
            }
        }
    }

    // Update each whisper session occupant with full JID and avatarKey once room occupants load
    LaunchedEffect(allRoomOccupantsMap, whisperFloatingSessions.size) {
        whisperFloatingSessions.forEach { sess ->
            val target = sess.occupant
            if (target.jid.isBlank() || target.jid.endsWith("/${target.nickname}") || target.avatarKey.isBlank()) {
                val normAcct = sess.accountJid.trim().substringBefore("/").lowercase()
                val normRoom = sess.roomJid.trim().lowercase()
                val composite = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else ""
                val occList = (if (composite.isNotBlank()) allRoomOccupantsMap[composite] else null)
                    ?: allRoomOccupantsMap[sess.roomJid]
                    ?: allRoomOccupantsMap[normRoom]
                    ?: emptyList()
                val matched = occList.find { it.nickname.equals(target.nickname, ignoreCase = true) }
                if (matched != null && (
                        (matched.jid.isNotBlank() && matched.jid != target.jid) ||
                            (matched.avatarKey.isNotBlank() && matched.avatarKey != target.avatarKey)
                        )
                ) {
                    viewModel.enrichWhisperOccupant(sess.sessionKey, matched)
                }
            }
        }
    }

    if (whisperFloatingSessions.isEmpty()) return

    val effectiveActiveKey = remember(whisperFloatingSessions, activeWhisperSessionKey) {
        activeWhisperSessionKey?.takeIf { key ->
            whisperFloatingSessions.any { it.sessionKey == key }
        } ?: whisperFloatingSessions.last().sessionKey
    }

    val bubbleSources = remember(
        whisperFloatingSessions,
        whisperMessagesByRoom,
        allRoomOccupantsMap,
        allRooms,
        lastReadWhisperIdBySession,
        isWhisperBubbleExpanded,
        effectiveActiveKey
    ) {
        whisperFloatingSessions.map { sess ->
            val normAcct = sess.accountJid.trim().substringBefore("/").lowercase()
            val normRoom = sess.roomJid.trim().lowercase()
            val compositeKey = if (normAcct.isNotBlank()) "$normAcct|$normRoom" else normRoom
            val sessMessages = whisperMessagesByRoom[compositeKey] ?: whisperMessagesByRoom[normRoom].orEmpty()
            val partnerNick = sess.occupant.nickname.trim().lowercase()
            val partnerIncoming = sessMessages.filter {
                it.messageType == MessageType.WHISPER &&
                    !it.isMine &&
                    it.senderNickname.equals(partnerNick, ignoreCase = true)
            }
            val latestPartnerMsgTime = sessMessages.lastOrNull {
                it.messageType == MessageType.WHISPER && (
                    (!it.isMine && it.senderNickname.equals(partnerNick, ignoreCase = true)) ||
                        (it.isMine && it.recipientNickname.equals(partnerNick, ignoreCase = true))
                    )
            }?.timestamp ?: sess.lastActivityMs

            val isActiveAndOpen = isWhisperBubbleExpanded && effectiveActiveKey == sess.sessionKey
            val unreadCount = if (isActiveAndOpen) {
                0
            } else {
                val lastReadId = lastReadWhisperIdBySession[sess.sessionKey]
                if (lastReadId != null) {
                    val idx = partnerIncoming.indexOfLast { it.id == lastReadId }
                    if (idx == -1) {
                        partnerIncoming.count { it.timestamp >= sess.baselineUnreadSinceMs }
                    } else {
                        (partnerIncoming.size - 1 - idx).coerceAtLeast(0)
                    }
                } else {
                    partnerIncoming.count { it.timestamp >= sess.baselineUnreadSinceMs }
                }
            }

            val resolvedRoomName = sess.roomName.takeIf { it.isNotBlank() }
                ?: allRooms.firstOrNull { room ->
                    room.jid.equals(sess.roomJid, ignoreCase = true) &&
                        (normAcct.isBlank() || room.accountJid.isBlank() || room.accountJid.equals(normAcct, ignoreCase = true))
                }?.name
                ?: sess.roomJid.substringBefore("@")

            val occList = (if (normAcct.isNotBlank()) allRoomOccupantsMap[compositeKey] else null)
                ?: allRoomOccupantsMap[sess.roomJid]
                ?: allRoomOccupantsMap[normRoom]
                ?: emptyList()
            val matchedOcc = occList.find { it.nickname.equals(sess.occupant.nickname, ignoreCase = true) }
            val resolvedAvatarKey = sess.occupant.avatarKey
                .ifBlank { matchedOcc?.avatarKey.orEmpty() }
                .ifBlank { partnerIncoming.lastOrNull { it.avatarKey.isNotBlank() }?.avatarKey.orEmpty() }
                .ifBlank {
                    sess.occupant.jid.ifBlank {
                        if (sess.roomJid.isNotBlank()) "${sess.roomJid}/${sess.occupant.nickname}" else ""
                    }
                }
            val effectiveOccupant = if (resolvedAvatarKey != sess.occupant.avatarKey) {
                sess.occupant.copy(avatarKey = resolvedAvatarKey)
            } else {
                sess.occupant
            }

            WhisperBubbleSource(
                sessionKey = sess.sessionKey,
                occupant = effectiveOccupant,
                roomJid = sess.roomJid,
                roomName = resolvedRoomName,
                accountJid = sess.accountJid,
                unreadCount = unreadCount,
                lastMessageTime = latestPartnerMsgTime
            )
        }
    }

    // Strictly ONE floating bubble overlay hosting all separated private whisper sources
    WhisperFloatingBubbleOverlay(
        sources = bubbleSources,
        activeSessionKey = effectiveActiveKey,
        messagesByRoom = whisperMessagesByRoom,
        isExpanded = isWhisperBubbleExpanded,
        onExpand = { viewModel.expandWhisperSession(effectiveActiveKey) },
        onMinimize = { viewModel.minimizeWhisperSessions() },
        onSelectSource = { sessionKey -> viewModel.selectWhisperSession(sessionKey) },
        onCloseSource = { sessionKey -> viewModel.closeWhisperSession(sessionKey) },
        onCloseAll = { viewModel.closeAllWhisperSessions() },
        onSendWhisper = { source, text ->
            viewModel.sendWhisper(
                targetNickname = source.occupant.nickname,
                text = text,
                roomJid = source.roomJid,
                accountJid = source.accountJid
            )
        },
        onTranslateClick = { translateMsg ->
            val resolvedAccount = translateMsg.accountJid.ifBlank {
                bubbleSources.firstOrNull { it.sessionKey == effectiveActiveKey }?.accountJid.orEmpty()
            }
            viewModel.translateMessage(translateMsg.id, resolvedAccount)
        },
        translatingMessageIds = translatingMessageIds,
        onAttachFile = { source, uri, fileName, fileSize, mimeType, desc ->
            viewModel.sendWhisperFile(
                targetNickname = source.occupant.nickname,
                uri = uri,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = mimeType,
                description = desc,
                roomJid = source.roomJid,
                accountJid = source.accountJid
            )
        },
        onAttachPhoto = { source, uri, fileName, fileSize ->
            viewModel.sendWhisperFile(
                targetNickname = source.occupant.nickname,
                uri = uri,
                fileName = fileName,
                fileSize = fileSize,
                mimeType = "image/jpeg",
                roomJid = source.roomJid,
                accountJid = source.accountJid
            )
        },
        onShareLocation = { source, lat, lng, label, desc ->
            val cleanLabel = label.trim().ifBlank { strings.currentLocationTitle }
            val cleanDesc = desc.trim()
            val header = if (cleanDesc.isNotBlank()) "📍 $cleanLabel\n$cleanDesc" else "📍 $cleanLabel"
            val coordsFormatted = String.format(Locale.US, "%.6f,%.6f", lat, lng)
            val locationText = "$header\nhttps://maps.google.com/?q=$coordsFormatted\ngeo:$coordsFormatted?z=16"
            viewModel.sendWhisper(
                targetNickname = source.occupant.nickname,
                text = locationText,
                roomJid = source.roomJid,
                accountJid = source.accountJid
            )
        },
        onSendVoice = { source, audioFile, durationSeconds ->
            viewModel.sendWhisperVoice(
                targetNickname = source.occupant.nickname,
                audioFile = audioFile,
                durationSeconds = durationSeconds,
                roomJid = source.roomJid,
                accountJid = source.accountJid
            )
        },
        defaultOffsetYDp = 84f,
        isDark = isDarkMode,
        modifier = if (needsTopInset) Modifier.statusBarsPadding() else Modifier
    )
}

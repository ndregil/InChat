package com.ndregil.inchat.data.network.fcm

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.local.ThemePreferencesManager
import com.ndregil.inchat.data.local.entity.AccountEntity
import com.ndregil.inchat.data.local.entity.MessageEntity
import com.ndregil.inchat.data.local.entity.RoomEntity
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.network.BlockedContactsManager
import com.ndregil.inchat.data.repository.XmppRepository
import com.ndregil.inchat.ui.i18n.getAppStrings
import com.ndregil.inchat.util.MentionDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

class XmppFirebaseMessagingService : FirebaseMessagingService() {

    private data class ProcessedPushResult(
        val payload: PushMessagePayload,
        val shouldShowNotification: Boolean
    )

    // Note: App server XEP-0357 harus mengirim FCM data message dengan key:
    // room_jid, sender_nick, body, message_id / server_id, is_whisper.
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmPushManager.ensureInitialized(applicationContext)
        Log.d(TAG, "New FCM token received and persisted")
        FcmPushManager.updateToken(applicationContext, token)
        try {
            XmppRepository.getInstance(applicationContext).onFcmTokenUpdated()
        } catch (e: Exception) {
            Log.w(TAG, "Failed scheduling XEP-0357 push re-registration on new token: ${e.message}")
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        FcmPushManager.ensureInitialized(applicationContext)
        val data = remoteMessage.data
        Log.d(TAG, "FCM data message received (${data.size} keys)")

        val pushType = (data["type"] ?: data["event"] ?: data["push_type"])?.trim()?.lowercase(Locale.ROOT)
        val explicitCallId = (data["call_id"] ?: data["callId"] ?: data["jingle_sid"])?.trim()?.takeIf { it.isNotBlank() }
        val isIncomingCallPush = pushType in setOf("call", "incoming_call", "jingle", "jingle_propose", "jingle-message") ||
            explicitCallId != null
        val hintAccountJidPre = (data["account_jid"] ?: data["accountJid"] ?: data["to"] ?: data["recipient"])
            ?.trim()
            ?.substringBefore("/")
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }

        if (isIncomingCallPush) {
            val callerJid = (data["caller_jid"] ?: data["callerJid"] ?: data["sender_jid"] ?: data["senderJid"] ?: data["room_jid"] ?: data["jid"])
                ?.trim()?.substringBefore("/").orEmpty()
            val callerNick = (data["caller_name"] ?: data["sender_nick"] ?: data["sender"] ?: data["nickname"])
                ?.trim()?.takeIf { it.isNotBlank() }
                ?: callerJid.substringBefore("@").ifBlank { AppRes.str(this, "notif_default_sender") }
            val callMedia = (data["call_type"] ?: data["callType"] ?: data["media"])?.trim().orEmpty()
            val isVideoCall = callMedia.contains("video", ignoreCase = true)
            val resolvedCallId = explicitCallId ?: (data["sid"] ?: remoteMessage.messageId)?.trim()?.takeIf { it.isNotBlank() }
                ?: java.util.UUID.randomUUID().toString()

            val resolvedCallAccountJid = runBlocking(Dispatchers.IO) {
                runCatching {
                    withTimeoutOrNull(1_500L) {
                        val db = AppDatabase.getDatabase(applicationContext)
                        val allAccounts = db.accountDao().getAllAccountsList()
                        FcmPushManager.hasMultipleAccounts = allAccounts.size > 1
                        val enabledAccounts = allAccounts.filter { it.isActive }
                        when {
                            hintAccountJidPre != null -> hintAccountJidPre
                            enabledAccounts.size == 1 -> enabledAccounts.first().jid.trim().substringBefore("/").lowercase(Locale.ROOT)
                            else -> ""
                        }
                    }
                }.getOrNull() ?: hintAccountJidPre.orEmpty()
            }

            if (resolvedCallAccountJid.isNotBlank() && callerJid.isNotBlank() &&
                BlockedContactsManager.isJidBlocked(applicationContext, resolvedCallAccountJid, callerJid)
            ) {
                Log.i(TAG, "[$resolvedCallAccountJid] Ignoring call FCM push from blocked contact: $callerJid")
                return
            }

            if (!FcmPushManager.isAppInForeground) {
                FcmPushManager.showIncomingCallNotification(
                    applicationContext,
                    com.ndregil.inchat.data.model.CallInfo(
                        callId = resolvedCallId,
                        remoteJid = callerJid,
                        remoteNickname = callerNick,
                        callType = if (isVideoCall) "Video" else "Audio",
                        state = com.ndregil.inchat.data.model.CallState.INCOMING_RINGING,
                        isVideoEnabled = isVideoCall,
                        isSpeakerOn = isVideoCall,
                        accountJid = resolvedCallAccountJid
                    )
                )
            }
            if (!FcmPushManager.isUserClosedApp(applicationContext)) {
                runCatching { XmppForegroundService.startServiceIfAccountsEnabled(applicationContext) }
                runBlocking(Dispatchers.IO) {
                    runCatching {
                        val job = XmppRepository.getInstance(applicationContext).performReconnectCheckAsync(
                            ignoreCooldown = true,
                            targetAccountJid = resolvedCallAccountJid.ifBlank { null },
                            trigger = "fcm_incoming_call"
                        )
                        withTimeoutOrNull(8_500L) { job.join() }
                    }
                }
            }
            return
        }

        val rawRoomJid = (data["room_jid"] ?: data["roomJid"] ?: data["jid"])?.trim()
        if (rawRoomJid.isNullOrBlank()) {
            Log.i(TAG, "Received wake-up FCM message without room_jid; triggering background XMPP reconnect check")
            if (FcmPushManager.isPushEnabled.value && !FcmPushManager.isUserClosedApp(applicationContext)) {
                runCatching { XmppForegroundService.startServiceIfAccountsEnabled(applicationContext) }
                runBlocking(Dispatchers.IO) {
                    runCatching {
                        val job = XmppRepository.getInstance(applicationContext).performReconnectCheckAsync(
                            ignoreCooldown = true,
                            targetAccountJid = hintAccountJidPre,
                            trigger = "fcm_wakeup"
                        )
                        withTimeoutOrNull(8_500L) { job.join() }
                    }
                }
            }
            return
        }
        val roomJid: String = rawRoomJid

        val senderJidExtra = (data["sender_jid"] ?: data["senderJid"])?.trim()?.takeIf { it.isNotBlank() }
        val senderLocalpartFromJid = senderJidExtra
            ?.substringBefore("@")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        val defaultSender = AppRes.str(this, "notif_default_sender")
        val senderNick = data["sender_nick"]?.trim()?.takeIf { it.isNotBlank() }
            ?: data["sender"]?.trim()?.takeIf { it.isNotBlank() }
            ?: data["nickname"]?.trim()?.takeIf { it.isNotBlank() }
            ?: senderLocalpartFromJid
            ?: defaultSender

        val rawBody = (data["body"]
            ?: data["message"]
            ?: remoteMessage.notification?.body)
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val hintAccountJid = (data["account_jid"] ?: data["accountJid"] ?: data["to"] ?: data["recipient"])
            ?.trim()
            ?.substringBefore("/")
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }

        val blockedTarget = senderJidExtra ?: roomJid
        if (hintAccountJid != null) {
            if (BlockedContactsManager.isJidBlocked(applicationContext, hintAccountJid, blockedTarget) ||
                BlockedContactsManager.isJidBlocked(applicationContext, hintAccountJid, roomJid)
            ) {
                Log.i(TAG, "[$hintAccountJid] Ignoring FCM push from blocked contact: $blockedTarget")
                return
            }
        }

        val isOmemoPush = detectOmemoPush(data, rawBody)
        val subjectExtra = (data["subject"] ?: data["stanza_subject"])?.trim()
        val trimmedRawBody = rawBody?.trim()
        if (!isOmemoPush && XmppRepository.isInternalControlPayload(subjectExtra, trimmedRawBody)) {
            val pushTimestamp = remoteMessage.sentTime.takeIf { it > 0 } ?: System.currentTimeMillis()
            val fallbackId = data["message_id"]?.trim()?.takeIf { it.isNotBlank() }
                ?: (data["server_id"] ?: data["stanza_id"] ?: data["serverId"] ?: data["stanzaId"])?.trim()?.takeIf { it.isNotBlank() }
                ?: remoteMessage.messageId?.trim()?.takeIf { it.isNotBlank() }
            handleInternalControlPush(
                subject = subjectExtra,
                rawBody = trimmedRawBody.orEmpty(),
                senderJid = senderJidExtra ?: roomJid,
                senderNick = senderNick,
                fallbackMessageId = fallbackId,
                fallbackTimestamp = pushTimestamp,
                hintAccountJid = hintAccountJid
            )
            return
        }

        val body = if (isOmemoPush) {
            AppRes.str(this, "notif_omemo_generic_body")
        } else {
            rawBody ?: AppRes.str(this, "notif_default_body")
        }

        val isWhisper = parseBooleanFlag(data["is_whisper"] ?: data["whisper"]) ?: false
        val explicitIsDirect = parseBooleanFlag(data["is_direct"] ?: data["isDirect"] ?: data["direct"])
        val explicitMention = parseBooleanFlag(data["is_mention"] ?: data["isMention"] ?: data["mention"])
        val roomTitleExtra = (data["room_title"] ?: data["roomTitle"])?.trim()?.takeIf { it.isNotBlank() }

        val explicitMessageId = data["message_id"]?.trim()?.takeIf { it.isNotBlank() }
        val serverMsgId = (data["server_id"] ?: data["stanza_id"] ?: data["serverId"] ?: data["stanzaId"])
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        val timestamp = remoteMessage.sentTime.takeIf { it > 0 } ?: System.currentTimeMillis()

        // Use data["message_id"] if provided; avoid random UUIDs for messages that can also arrive over XMPP
        val resolvedMessageId = explicitMessageId
            ?: serverMsgId
            ?: remoteMessage.messageId?.trim()?.takeIf { it.isNotBlank() }
            ?: buildDeterministicPushId(roomJid, senderNick, rawBody ?: body, timestamp)

        val result = runBlocking(Dispatchers.IO) {
            var resolvedRoomTitle = roomTitleExtra
            var resolvedMention = explicitMention ?: false
            var resolvedRoomJid = roomJid
            var resolvedIsDirect: Boolean? = explicitIsDirect
            var resolvedNotificationMode = 0
            var resolvedAccountJid = hintAccountJid.orEmpty()

            try {
                withTimeout(PROCESSING_TIMEOUT_MS) {
                    val db = AppDatabase.getDatabase(applicationContext)
                    val allAccounts = db.accountDao().getAllAccountsList()
                    FcmPushManager.hasMultipleAccounts = allAccounts.size > 1
                    val enabledAccounts = allAccounts.filter { it.isActive }
                    val targetAccount: AccountEntity? = when {
                        hintAccountJid != null -> {
                            allAccounts.firstOrNull {
                                it.jid.trim().substringBefore("/").equals(hintAccountJid, ignoreCase = true)
                            } ?: db.accountDao().getActiveAccountSync()
                        }
                        enabledAccounts.size == 1 -> enabledAccounts.first()
                        else -> {
                            val matchingRoom = db.roomDao().getRoomByJid(roomJid)
                            val matchedByRoom = matchingRoom?.accountJid?.takeIf { it.isNotBlank() }?.let { acctKey ->
                                allAccounts.firstOrNull {
                                    it.jid.trim().substringBefore("/").equals(acctKey, ignoreCase = true)
                                }
                            }
                            matchedByRoom ?: run {
                                val matchingContact = db.contactDao().getContactByJidIgnoreCase(roomJid)
                                matchingContact?.accountJid?.takeIf { it.isNotBlank() }?.let { acctKey ->
                                    allAccounts.firstOrNull {
                                        it.jid.trim().substringBefore("/").equals(acctKey, ignoreCase = true)
                                    }
                                }
                            } ?: db.accountDao().getActiveAccountSync()
                        }
                    }
                    if (targetAccount == null) {
                        Log.w(TAG, "Ignoring FCM push for $roomJid: no matching account found in database")
                        return@withTimeout null
                    }
                    val acctKey = targetAccount.jid.trim().substringBefore("/").lowercase(Locale.ROOT)
                    resolvedAccountJid = acctKey

                    if (BlockedContactsManager.isJidBlocked(applicationContext, acctKey, blockedTarget) ||
                        BlockedContactsManager.isJidBlocked(applicationContext, acctKey, roomJid)
                    ) {
                        Log.i(TAG, "[$acctKey] Ignoring FCM push from blocked contact: $blockedTarget")
                        return@withTimeout null
                    }

                    val existingRoom = db.roomDao().getRoomByJidForAccount(acctKey, roomJid)
                    val roomConfig = db.roomConfigDao().getRoomConfigSyncForAccount(acctKey, roomJid)
                    resolvedNotificationMode = roomConfig?.notificationMode ?: 0

                    if (existingRoom != null) {
                        resolvedRoomJid = existingRoom.jid
                        if (resolvedRoomTitle.isNullOrBlank() && existingRoom.name.isNotBlank()) {
                            resolvedRoomTitle = existingRoom.name
                        }
                    }

                    val isDirect = explicitIsDirect
                        ?: existingRoom?.let { !it.isGroupChat }
                        ?: roomConfig?.let { !it.isGroupChat }
                        ?: if (isWhisper) {
                            false
                        } else {
                            !XmppRepository.getInstance(applicationContext).isMucJid(resolvedRoomJid, acctKey)
                        }
                    resolvedIsDirect = isDirect

                    if (explicitMention == null && !isOmemoPush) {
                        val roomNickname = existingRoom?.myNickname?.takeIf { it.isNotBlank() }
                            ?: roomConfig?.nickname?.takeIf { it.isNotBlank() }
                        resolvedMention = MentionDetector.detect(
                            body = body,
                            roomNickname = roomNickname,
                            account = targetAccount
                        )
                    }

                    val isNewOrHint = if (isOmemoPush) {
                        true
                    } else {
                        val duplicateById = explicitMessageId != null &&
                            db.messageDao().getMessageByIdSyncForAccount(acctKey, explicitMessageId) != null
                        val duplicateByServerId = !duplicateById && serverMsgId != null && (
                            db.messageDao().getMessageByServerIdSyncForAccount(acctKey, resolvedRoomJid, serverMsgId) != null ||
                                db.messageDao().getMessageByIdSyncForAccount(acctKey, serverMsgId) != null
                            )
                        val recentSameBody = if (!duplicateById && !duplicateByServerId) {
                            db.messageDao().findRecentMessageForAccount(acctKey, resolvedRoomJid, body, isMine = false)
                        } else {
                            null
                        }
                        val duplicateByContent = recentSameBody != null &&
                            abs(recentSameBody.timestamp - timestamp) < CONTENT_DEDUP_WINDOW_MS

                        if (duplicateById || duplicateByServerId || duplicateByContent) {
                            Log.d(
                                TAG,
                                "[$acctKey] Deduplicated FCM push message for $resolvedRoomJid " +
                                    "(byId=$duplicateById, byServerId=$duplicateByServerId, byContent=$duplicateByContent)"
                            )
                            false
                        } else {
                            val isGroupChat = !isDirect
                            if (existingRoom == null) {
                                val localpart = resolvedRoomJid.substringBefore("@").ifBlank { resolvedRoomJid }
                                val newRoomName = resolvedRoomTitle
                                    ?: if (!isGroupChat && senderNick != defaultSender) senderNick else localpart
                                if (resolvedRoomTitle.isNullOrBlank()) {
                                    resolvedRoomTitle = newRoomName
                                }
                                val myNickname = roomConfig?.nickname?.takeIf { it.isNotBlank() }
                                    ?: targetAccount.nickname.takeIf { it.isNotBlank() }
                                    ?: targetAccount.username.takeIf { it.isNotBlank() }
                                    ?: localpart
                                val newRoom = RoomEntity(
                                    accountJid = acctKey,
                                    jid = resolvedRoomJid,
                                    name = newRoomName,
                                    topic = roomConfig?.subject?.takeIf { it.isNotBlank() }
                                        ?: if (isGroupChat) AppRes.str(this@XmppFirebaseMessagingService, "default_room_topic_muc") else AppRes.str(this@XmppFirebaseMessagingService, "default_room_topic_direct"),
                                    myNickname = myNickname,
                                    occupantCount = if (isGroupChat) 1 else 2,
                                    unreadCount = 0,
                                    lastMessageText = "",
                                    lastMessageTime = timestamp,
                                    isJoined = false,
                                    isBookmarked = roomConfig?.isBookmarked ?: false,
                                    myRole = if (isGroupChat) OccupantRole.PARTICIPANT else OccupantRole.NONE,
                                    myAffiliation = if (isGroupChat) OccupantAffiliation.MEMBER else OccupantAffiliation.NONE,
                                    colorHex = roomConfig?.colorHex?.takeIf { it.isNotBlank() }
                                        ?: defaultColorForRoom(resolvedRoomJid),
                                    password = roomConfig?.password,
                                    isAutoJoin = roomConfig?.isAutoJoin ?: isGroupChat,
                                    bubbleTheme = roomConfig?.bubbleTheme ?: "dregil-theme",
                                    wallpaperStyle = roomConfig?.wallpaperStyle ?: "default",
                                    isGroupChat = isGroupChat
                                )
                                db.roomDao().insertOrUpdateRoom(newRoom)
                            }

                            val messageType = when {
                                isWhisper -> MessageType.WHISPER
                                isDirect -> MessageType.CHAT
                                else -> MessageType.GROUPCHAT
                            }
                            val senderJid = senderJidExtra ?: if (isDirect) {
                                resolvedRoomJid
                            } else {
                                "$resolvedRoomJid/$senderNick"
                            }

                            val entity = MessageEntity(
                                accountJid = acctKey,
                                id = resolvedMessageId,
                                roomJid = resolvedRoomJid,
                                senderJid = senderJid,
                                senderNickname = senderNick,
                                body = body,
                                timestamp = timestamp,
                                isMine = false,
                                messageType = messageType,
                                status = DeliveryStatus.DELIVERED,
                                serverMsgId = serverMsgId
                            )
                            val insertedRowId = db.messageDao().insertMessageIfAbsent(entity)

                            // Only increment unread when message is truly new and user is not actively viewing this room for this account
                            if (insertedRowId != -1L) {
                                val matchesViewedAccount = FcmPushManager.activeAccountJid.isNullOrBlank() ||
                                    FcmPushManager.activeAccountJid.equals(acctKey, ignoreCase = true)
                                val isViewingActiveRoom = FcmPushManager.isAppInForeground &&
                                    !FcmPushManager.activeRoomJid.isNullOrBlank() &&
                                    FcmPushManager.activeRoomJid.equals(resolvedRoomJid, ignoreCase = true) &&
                                    matchesViewedAccount
                                val unreadIncrement = if (isViewingActiveRoom) 0 else 1
                                val lastMessageText = if (isWhisper) {
                                    AppRes.str(this@XmppFirebaseMessagingService, "notif_whisper_preview", body)
                                } else {
                                    body
                                }

                                val updatedRows = db.roomDao().updateLastMessageForAccount(
                                    accountJid = acctKey,
                                    roomJid = resolvedRoomJid,
                                    text = lastMessageText,
                                    time = timestamp,
                                    unreadIncrement = unreadIncrement
                                )
                                if (updatedRows == 0 && unreadIncrement > 0) {
                                    db.roomDao().incrementUnreadCountForAccount(acctKey, resolvedRoomJid, unreadIncrement)
                                }
                                true
                            } else {
                                Log.d(TAG, "[$acctKey] FCM push message insert ignored by primary key conflict ($resolvedMessageId)")
                                false
                            }
                        }
                    }

                    val shouldNotify = isNewOrHint && FcmPushManager.shouldNotify(
                        roomJid = resolvedRoomJid,
                        notificationMode = resolvedNotificationMode,
                        isMention = resolvedMention,
                        isWhisper = isWhisper,
                        isDirect = isDirect,
                        isOmemo = isOmemoPush,
                        accountJid = acctKey
                    )

                    ProcessedPushResult(
                        payload = PushMessagePayload(
                            messageId = resolvedMessageId,
                            roomJid = resolvedRoomJid,
                            senderNickname = senderNick,
                            body = body,
                            isWhisper = isWhisper,
                            isDirect = isDirect,
                            roomTitle = resolvedRoomTitle,
                            timestamp = timestamp,
                            isMention = resolvedMention,
                            serverMsgId = serverMsgId,
                            stanzaId = explicitMessageId,
                            accountJid = acctKey
                        ),
                        shouldShowNotification = shouldNotify
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.w(
                    TAG,
                    "FCM processing timed out after ${PROCESSING_TIMEOUT_MS}ms for $resolvedRoomJid; displaying notification with available data"
                )
                val fallbackIsDirect = resolvedIsDirect ?: !isWhisper
                val shouldNotify = FcmPushManager.shouldNotify(
                    roomJid = resolvedRoomJid,
                    notificationMode = resolvedNotificationMode,
                    isMention = resolvedMention,
                    isWhisper = isWhisper,
                    isDirect = fallbackIsDirect,
                    isOmemo = isOmemoPush,
                    accountJid = resolvedAccountJid
                )
                ProcessedPushResult(
                    payload = PushMessagePayload(
                        messageId = resolvedMessageId,
                        roomJid = resolvedRoomJid,
                        senderNickname = senderNick,
                        body = body,
                        isWhisper = isWhisper,
                        isDirect = fallbackIsDirect,
                        roomTitle = resolvedRoomTitle,
                        timestamp = timestamp,
                        isMention = resolvedMention,
                        serverMsgId = serverMsgId,
                        stanzaId = explicitMessageId,
                        accountJid = resolvedAccountJid
                    ),
                    shouldShowNotification = shouldNotify
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error handling FCM background message", e)
                null
            }
        }

        if (result != null && result.shouldShowNotification) {
            FcmPushManager.showSystemNotification(applicationContext, result.payload)
        }
    }

    private fun handleInternalControlPush(
        subject: String?,
        rawBody: String,
        senderJid: String,
        senderNick: String,
        fallbackMessageId: String?,
        fallbackTimestamp: Long,
        hintAccountJid: String? = null
    ) {
        val trimmed = rawBody.trim()
        val isStoryControl = subject.equals("INCHAT_STORY", ignoreCase = true) ||
            subject.equals("INCHAT_STORY_VIEW", ignoreCase = true) ||
            trimmed.startsWith("[STORY_UPDATE]") ||
            trimmed.startsWith("[STORY_VIEWED]")
        if (isStoryControl) {
            Log.d(TAG, "Silently ignored internal story control FCM push from $senderJid")
            return
        }

        val isFeedComment = subject.equals("INCHAT_FEED_COMMENT", ignoreCase = true) ||
            trimmed.startsWith("[FEED_COMMENT]")
        val isFeedCommentLike = subject.equals("INCHAT_FEED_COMMENT_LIKE", ignoreCase = true) ||
            trimmed.startsWith("[FEED_COMMENT_LIKE]")
        val isFeedLike = subject.equals("INCHAT_FEED_LIKE", ignoreCase = true) ||
            trimmed.startsWith("[FEED_LIKE]")
        if (!isFeedComment && !isFeedCommentLike && !isFeedLike) {
            return
        }

        val senderBare = senderJid.trim().substringBefore("/").lowercase(Locale.ROOT)
        runBlocking(Dispatchers.IO) {
            try {
                withTimeout(PROCESSING_TIMEOUT_MS) {
                    val db = AppDatabase.getDatabase(applicationContext)
                    val allAccounts = db.accountDao().getAllAccountsList()
                    val isOwnSender = allAccounts.any {
                        it.jid.trim().substringBefore("/").lowercase(Locale.ROOT) == senderBare
                    }
                    if (isOwnSender) {
                        return@withTimeout
                    }
                    val targetAccount = hintAccountJid?.let { hint ->
                        allAccounts.firstOrNull { it.jid.trim().substringBefore("/").equals(hint, ignoreCase = true) }
                    } ?: db.accountDao().getActiveAccountSync() ?: return@withTimeout
                    val acctKey = targetAccount.jid.trim().substringBefore("/").lowercase(Locale.ROOT)

                    val contact = if (senderBare.isNotBlank()) {
                        db.contactDao().getContactByJidIgnoreCaseForAccount(acctKey, senderBare)
                            ?: db.contactDao().getContactByJidIgnoreCase(senderBare)
                    } else null
                    val savedContactName = contact?.nickname?.takeIf { it.isNotBlank() }
                        ?: contact?.name?.takeIf { it.isNotBlank() }

                    val appLanguage = runCatching {
                        ThemePreferencesManager(applicationContext).themePreferences.first().appLanguage
                    }.getOrDefault("system")
                    val resolvedLang = if (appLanguage.equals("system", ignoreCase = true) || appLanguage.isBlank()) {
                        Locale.getDefault().language
                    } else {
                        appLanguage
                    }
                    val strings = getAppStrings(resolvedLang)

                    when {
                        isFeedComment -> {
                            val jsonStr = trimmed.removePrefix("[FEED_COMMENT]").trim()
                            val json = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return@withTimeout
                            val postId = json.optString("postId", "").trim()
                            val commentId = json.optString("commentId", "").trim()
                                .ifBlank { fallbackMessageId ?: buildDeterministicPushId(senderBare, senderNick, trimmed, fallbackTimestamp) }
                            val text = json.optString("text", "").trim()
                            val mediaType = json.optString("mediaType", "TEXT").trim()
                            val fileName = json.optString("fileName", "").trim()
                            val timestamp = json.optLong("timestamp", fallbackTimestamp).takeIf { it > 0L } ?: fallbackTimestamp
                            val authorName = savedContactName
                                ?: json.optString("authorName", "").trim().takeIf { it.isNotBlank() }
                                ?: senderNick.takeIf { it.isNotBlank() }
                                ?: senderBare.substringBefore("@")
                            val commentPreview = text.ifBlank {
                                when (mediaType.uppercase(Locale.ROOT)) {
                                    "IMAGE" -> "📷"
                                    "VIDEO" -> "🎥"
                                    "FILE" -> fileName.ifBlank { "📎" }
                                    else -> ""
                                }
                            }
                            val notifBody = if (commentPreview.isNotBlank()) {
                                String.format(strings.feedCommentNotifBody, commentPreview)
                            } else {
                                String.format(strings.feedCommentNotifBody, "").trimEnd(':', ' ')
                            }
                            FcmPushManager.showFeedNotification(
                                context = applicationContext,
                                eventKey = "feed_comment:$postId:$senderBare",
                                messageId = commentId,
                                senderJid = senderBare,
                                senderName = authorName,
                                bodyText = notifBody,
                                timestamp = timestamp,
                                postId = postId.takeIf { it.isNotBlank() },
                                commentId = commentId.takeIf { it.isNotBlank() },
                                openComments = true,
                                feedType = FeedNotificationType.COMMENT
                            )
                        }

                        isFeedCommentLike -> {
                            val jsonStr = trimmed.removePrefix("[FEED_COMMENT_LIKE]").trim()
                            val json = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return@withTimeout
                            if (!json.optBoolean("liked", true)) return@withTimeout
                            val postId = json.optString("postId", "").trim()
                            val commentId = json.optString("commentId", "").trim()
                            val timestamp = json.optLong("timestamp", fallbackTimestamp).takeIf { it > 0L } ?: fallbackTimestamp
                            val authorName = savedContactName
                                ?: senderNick.takeIf { it.isNotBlank() }
                                ?: senderBare.substringBefore("@")
                            val messageId = fallbackMessageId
                                ?: "feed_clike_${postId}_${commentId}_${senderBare}_${timestamp / 5_000L}"
                            FcmPushManager.showFeedNotification(
                                context = applicationContext,
                                eventKey = "feed_comment_like:$postId:$senderBare",
                                messageId = messageId,
                                senderJid = senderBare,
                                senderName = authorName,
                                bodyText = strings.feedCommentLikeNotif,
                                timestamp = timestamp,
                                postId = postId.takeIf { it.isNotBlank() },
                                commentId = commentId.takeIf { it.isNotBlank() },
                                openComments = true,
                                feedType = FeedNotificationType.COMMENT_LIKE
                            )
                        }

                        isFeedLike -> {
                            val jsonStr = trimmed.removePrefix("[FEED_LIKE]").trim()
                            val json = runCatching { JSONObject(jsonStr) }.getOrNull() ?: return@withTimeout
                            if (!json.optBoolean("liked", true)) return@withTimeout
                            val postId = json.optString("postId", "").trim()
                            val timestamp = json.optLong("timestamp", fallbackTimestamp).takeIf { it > 0L } ?: fallbackTimestamp
                            val authorName = savedContactName
                                ?: senderNick.takeIf { it.isNotBlank() }
                                ?: senderBare.substringBefore("@")
                            val messageId = fallbackMessageId
                                ?: "feed_like_${postId}_${senderBare}_${timestamp / 5_000L}"
                            FcmPushManager.showFeedNotification(
                                context = applicationContext,
                                eventKey = "feed_like:$postId:$senderBare",
                                messageId = messageId,
                                senderJid = senderBare,
                                senderName = authorName,
                                bodyText = strings.feedPostLikeNotif,
                                timestamp = timestamp,
                                postId = postId.takeIf { it.isNotBlank() },
                                openComments = false,
                                feedType = FeedNotificationType.POST_LIKE
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed handling internal Feed FCM push from $senderJid: ${e.message}")
            }
        }
    }

    private fun buildDeterministicPushId(
        roomJid: String,
        senderNick: String,
        body: String,
        timestamp: Long
    ): String {
        val raw = "${roomJid.trim().lowercase()}|${senderNick.trim()}|$body|$timestamp"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
        return "fcm_$hex"
    }

    private fun defaultColorForRoom(roomJid: String): String {
        val colors = listOf("#0284C7", "#0D9488", "#7C3AED", "#D97706", "#DC2626", "#2563EB", "#059669")
        val index = abs(roomJid.hashCode()) % colors.size
        return colors[index]
    }

    private fun detectOmemoPush(data: Map<String, String>, rawBody: String?): Boolean {
        val flagKeys = listOf("is_omemo", "encrypted", "omemo")
        for (key in flagKeys) {
            val parsed = parseBooleanFlag(data[key])
            if (parsed != null) return parsed
        }
        val scheme = (data["encryption"] ?: data["cipher"] ?: data["type"])?.trim()
        if (scheme.equals("omemo", ignoreCase = true)) {
            return true
        }
        return isLikelyOmemoHintBody(rawBody)
    }

    private fun isLikelyOmemoHintBody(rawBody: String?): Boolean {
        val body = rawBody?.trim()?.lowercase() ?: return false
        if (body.isEmpty()) return false
        if (body.contains("urn:xmpp:omemo")) {
            return true
        }
        if (!body.contains("omemo")) return false
        return OMEMO_HINT_CUES.any { cue -> body.contains(cue) }
    }

    private fun parseBooleanFlag(raw: String?): Boolean? {
        return when (raw?.trim()?.lowercase()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> null
        }
    }

    companion object {
        private const val TAG = "XmppFcmService"
        private const val PROCESSING_TIMEOUT_MS = 8_000L
        private const val CONTENT_DEDUP_WINDOW_MS = 5_000L
        private val OMEMO_HINT_CUES = listOf(
            "encrypt",
            "enkrip",
            "chiffr",
            "verschlüssel",
            "cifrad",
            "crittograf",
            "зашифр",
            "xep-0380",
            "axolotl"
        )
    }
}

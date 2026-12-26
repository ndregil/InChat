package com.ndregil.inchat.data.network.fcm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.repository.SendMessageOutcome
import com.ndregil.inchat.data.repository.XmppRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class NotificationActionReceiver : BroadcastReceiver() {

    private enum class ReplyStage {
        CONNECT,
        JOIN,
        SEND
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val appContext = context.applicationContext
        Log.d(TAG, "Notification action received: $action")

        when (action) {
            FcmPushManager.ACTION_MARK_AS_READ -> handleMarkAsRead(appContext, intent)
            FcmPushManager.ACTION_REPLY -> handleInlineReply(appContext, intent)
            FcmPushManager.ACTION_REJECT_CALL -> handleRejectCall(appContext, intent)
        }
    }

    private fun handleRejectCall(appContext: Context, intent: Intent) {
        val callId = intent.getStringExtra(FcmPushManager.EXTRA_CALL_ID)
        val accountJid = intent.getStringExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
        FcmPushManager.cancelIncomingCallNotification(appContext, callId)
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                withTimeout(RECEIVER_TIMEOUT_MS) {
                    val repo = XmppRepository.getInstance(appContext)
                    if (!repo.rejectCallById(callId, accountJid)) {
                        val acctArg = accountJid?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
                        repo.checkAndReconnectIfNeeded(ignoreCooldown = true, targetAccountJid = acctArg)
                        withTimeout(CALL_REJECT_WAIT_TIMEOUT_MS) {
                            repo.currentCall.first { call ->
                                call != null && (callId.isNullOrBlank() || call.callId == callId)
                            }
                        }
                        repo.rejectCallById(callId, accountJid)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed handling reject call action: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun handleMarkAsRead(appContext: Context, intent: Intent) {
        val roomJid = intent.getStringExtra(FcmPushManager.EXTRA_ROOM_JID)
        val extraAccountJid = intent.getStringExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
            ?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        val notificationId = intent.getIntExtra(FcmPushManager.EXTRA_NOTIFICATION_ID, -1)

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(appContext).cancel(notificationId)
            } catch (e: Exception) {
                Log.e(TAG, "Error dismissing notification $notificationId", e)
            }
        }

        if (!roomJid.isNullOrBlank()) {
            FcmPushManager.clearRoomNotificationHistory(appContext, roomJid, extraAccountJid.orEmpty())

            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    withTimeout(RECEIVER_TIMEOUT_MS) {
                        val db = AppDatabase.getDatabase(appContext)
                        val resolvedAcct = extraAccountJid
                            ?: db.roomDao().getRoomByJid(roomJid)?.accountJid?.takeIf { it.isNotBlank() }
                            ?: db.accountDao().getActiveAccountSync()?.jid?.trim()?.substringBefore("/")?.lowercase()
                            ?: ""

                        if (resolvedAcct.isNotBlank()) {
                            db.roomDao().markRoomAsReadForAccount(resolvedAcct, roomJid)
                        } else {
                            db.roomDao().markRoomAsRead(roomJid)
                        }

                        val repo = XmppRepository.getInstance(appContext)
                        val isAccountConnected: () -> Boolean = {
                            if (resolvedAcct.isNotBlank()) {
                                repo.accountConnectionStatuses.value[resolvedAcct] == ConnectionStatus.CONNECTED
                            } else {
                                repo.connectionStatus.value == ConnectionStatus.CONNECTED
                            }
                        }
                        val isConnected = if (isAccountConnected()) {
                            true
                        } else {
                            repo.checkAndReconnectIfNeeded(
                                ignoreCooldown = true,
                                targetAccountJid = resolvedAcct.ifBlank { null }
                            )
                            try {
                                withTimeout(MARK_READ_CONNECTION_WAIT_TIMEOUT_MS) {
                                    if (resolvedAcct.isNotBlank()) {
                                        repo.accountConnectionStatuses.first {
                                            it[resolvedAcct] == ConnectionStatus.CONNECTED
                                        }
                                    } else {
                                        repo.connectionStatus.first { it == ConnectionStatus.CONNECTED }
                                    }
                                }
                                true
                            } catch (e: TimeoutCancellationException) {
                                currentCoroutineContext().ensureActive()
                                false
                            }
                        }

                        if (isConnected) {
                            repo.sendDisplayedMarker(roomJid, resolvedAcct.ifBlank { null })
                            Log.d(TAG, "[$resolvedAcct] Read status updated and XEP-0333 displayed marker processed for: $roomJid")
                        } else {
                            Log.w(
                                TAG,
                                "[$resolvedAcct] Skipping XEP-0333 displayed marker for $roomJid: connection not CONNECTED within ${MARK_READ_CONNECTION_WAIT_TIMEOUT_MS}ms"
                            )
                        }
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.w(TAG, "handleMarkAsRead timed out for $roomJid after ${RECEIVER_TIMEOUT_MS}ms", e)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to update read status / send displayed marker for $roomJid", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun handleInlineReply(appContext: Context, intent: Intent) {
        val roomJid = intent.getStringExtra(FcmPushManager.EXTRA_ROOM_JID) ?: return
        val extraAccountJid = intent.getStringExtra(FcmPushManager.EXTRA_ACCOUNT_JID)
            ?.trim()?.substringBefore("/")?.lowercase()?.takeIf { it.isNotBlank() }
        val notificationId = intent.getIntExtra(FcmPushManager.EXTRA_NOTIFICATION_ID, -1)
        val isDirectExtra = intent.getBooleanExtra(FcmPushManager.EXTRA_IS_DIRECT, false)
        val isWhisper = intent.getBooleanExtra(FcmPushManager.EXTRA_IS_WHISPER, false)
        val senderNickname = intent.getStringExtra(FcmPushManager.EXTRA_SENDER_NICKNAME).orEmpty()
        val replyText = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(FcmPushManager.EXTRA_REPLY_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()

        if (replyText.isBlank()) {
            Log.w(TAG, "Empty inline reply ignored for $roomJid; refreshing notification indicator")
            if (notificationId != -1) {
                FcmPushManager.refreshNotificationReplyIndicator(
                    context = appContext,
                    roomJid = roomJid,
                    notificationId = notificationId,
                    isDirect = isDirectExtra,
                    isWhisper = isWhisper,
                    senderNickname = senderNickname,
                    accountJid = extraAccountJid.orEmpty()
                )
            }
            return
        }

        val pendingResult = goAsync()
        receiverScope.launch {
            var stage = ReplyStage.CONNECT
            var failureNotified = false
            var resolvedAcct = extraAccountJid.orEmpty()

            fun notifyFailureOnce(errorMessage: String) {
                if (!failureNotified && notificationId != -1) {
                    failureNotified = true
                    FcmPushManager.updateNotificationReplyFailure(
                        context = appContext,
                        roomJid = roomJid,
                        notificationId = notificationId,
                        errorMessage = errorMessage,
                        isDirect = isDirectExtra,
                        isWhisper = isWhisper,
                        senderNickname = senderNickname,
                        accountJid = resolvedAcct
                    )
                }
            }

            try {
                withTimeout(RECEIVER_TIMEOUT_MS) {
                    val db = AppDatabase.getDatabase(appContext)
                    val initialRoom = if (extraAccountJid != null) {
                        db.roomDao().getRoomByJidForAccount(extraAccountJid, roomJid)
                    } else {
                        db.roomDao().getRoomByJid(roomJid)
                    }
                    resolvedAcct = extraAccountJid
                        ?: initialRoom?.accountJid?.takeIf { it.isNotBlank() }
                        ?: db.accountDao().getActiveAccountSync()?.jid?.trim()?.substringBefore("/")?.lowercase()
                        ?: ""
                    val account = if (resolvedAcct.isNotBlank()) {
                        db.accountDao().getAccountByJidSync(resolvedAcct) ?: db.accountDao().getActiveAccountSync()
                    } else {
                        db.accountDao().getActiveAccountSync()
                    }
                    val room = if (resolvedAcct.isNotBlank()) {
                        initialRoom ?: db.roomDao().getRoomByJidForAccount(resolvedAcct, roomJid)
                    } else {
                        initialRoom
                    }
                    val myNickname = room?.myNickname?.takeIf { it.isNotBlank() }
                        ?: account?.nickname?.takeIf { it.isNotBlank() }
                        ?: account?.username?.takeIf { it.isNotBlank() }
                        ?: DEFAULT_NICKNAME

                    val repo = XmppRepository.getInstance(appContext)
                    val acctArg = resolvedAcct.ifBlank { null }

                    // Pastikan koneksi XMPP akun terkait sudah CONNECTED sebelum mengirim balasan
                    stage = ReplyStage.CONNECT
                    val isAccountConnected: () -> Boolean = {
                        if (acctArg != null) {
                            repo.accountConnectionStatuses.value[acctArg] == ConnectionStatus.CONNECTED
                        } else {
                            repo.connectionStatus.value == ConnectionStatus.CONNECTED
                        }
                    }
                    val isConnected = if (isAccountConnected()) {
                        true
                    } else {
                        repo.checkAndReconnectIfNeeded(ignoreCooldown = true, targetAccountJid = acctArg)
                        try {
                            withTimeout(CONNECTION_WAIT_TIMEOUT_MS) {
                                if (acctArg != null) {
                                    repo.accountConnectionStatuses.first {
                                        it[acctArg] == ConnectionStatus.CONNECTED
                                    }
                                } else {
                                    repo.connectionStatus.first { it == ConnectionStatus.CONNECTED }
                                }
                            }
                            true
                        } catch (e: TimeoutCancellationException) {
                            currentCoroutineContext().ensureActive()
                            false
                        }
                    }

                    if (!isConnected) {
                        Log.w(TAG, "[$resolvedAcct] Connection timeout (${CONNECTION_WAIT_TIMEOUT_MS}ms) before inline reply to $roomJid")
                        notifyFailureOnce(AppRes.str(appContext, "notif_err_connection_timeout"))
                        return@withTimeout
                    }

                    // Untuk room grup, pastikan sudah join ke MUC sebelum mengirim pesan/whisper
                    val isJoinedNow = repo.isRoomJoined(roomJid, acctArg)
                    val isGroupRoom = room?.isGroupChat ?: if (intent.hasExtra(FcmPushManager.EXTRA_IS_DIRECT)) {
                        !isDirectExtra
                    } else {
                        isJoinedNow || repo.isMucJid(roomJid, acctArg)
                    }
                    if (isGroupRoom && !isJoinedNow) {
                        stage = ReplyStage.JOIN
                        val joinRes = repo.joinRoom(
                            roomJid = roomJid,
                            name = room?.name ?: roomJid.substringBefore("@"),
                            nickname = myNickname,
                            topic = room?.topic.orEmpty(),
                            password = room?.password.orEmpty(),
                            isAutoRejoin = true,
                            accountJid = acctArg
                        )
                        if (joinRes.isFailure) {
                            val joinErr = joinRes.exceptionOrNull()?.message ?: AppRes.str(appContext, "notif_err_join_room")
                            Log.w(TAG, "[$resolvedAcct] Failed joining MUC room $roomJid before inline reply: $joinErr")
                            notifyFailureOnce(AppRes.str(appContext, "notif_err_enter_room"))
                            return@withTimeout
                        }
                    }

                    stage = ReplyStage.SEND
                    val outcome: SendMessageOutcome = if (isWhisper && senderNickname.isNotBlank()) {
                        repo.sendWhisperWithOutcome(
                            roomJid = roomJid,
                            targetNickname = senderNickname,
                            text = replyText,
                            myNickname = myNickname,
                            accountJid = acctArg
                        )
                    } else {
                        repo.sendMessage(
                            roomJid = roomJid,
                            text = replyText,
                            myNickname = myNickname,
                            accountJid = acctArg
                        )
                    }

                    if (outcome is SendMessageOutcome.Sent) {
                        if (resolvedAcct.isNotBlank()) {
                            db.roomDao().markRoomAsReadForAccount(resolvedAcct, roomJid)
                        } else {
                            db.roomDao().markRoomAsRead(roomJid)
                        }
                        if (notificationId != -1) {
                            FcmPushManager.appendReplyAndUpdateNotification(
                                context = appContext,
                                roomJid = roomJid,
                                replyText = replyText,
                                notificationId = notificationId,
                                accountJid = resolvedAcct
                            )
                        }
                        Log.d(TAG, "[$resolvedAcct] Inline reply sent and processed for $roomJid")
                    } else {
                        val shortFailure = when (outcome) {
                            is SendMessageOutcome.OmemoUnsupported -> AppRes.str(appContext, "notif_err_omemo_unsupported")
                            is SendMessageOutcome.OmemoUndecidedDevices -> AppRes.str(appContext, "notif_err_omemo_undecided")
                            is SendMessageOutcome.Failed -> outcome.reason.ifBlank { AppRes.str(appContext, "notif_err_send_failed") }
                            SendMessageOutcome.Sent -> ""
                        }
                        Log.w(TAG, "[$resolvedAcct] Inline reply failed for $roomJid: $shortFailure")
                        notifyFailureOnce(shortFailure)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                val errorMessage = when (stage) {
                    ReplyStage.CONNECT -> AppRes.str(appContext, "notif_err_connection_timeout")
                    ReplyStage.JOIN -> AppRes.str(appContext, "notif_err_enter_room")
                    ReplyStage.SEND -> AppRes.str(appContext, "notif_err_send_timeout")
                }
                Log.w(TAG, "[$resolvedAcct] Inline reply timed out at stage=$stage for $roomJid after ${RECEIVER_TIMEOUT_MS}ms", e)
                notifyFailureOnce(errorMessage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "[$resolvedAcct] Failed to process inline reply for $roomJid at stage=$stage", e)
                notifyFailureOnce(AppRes.str(appContext, "notif_reply_failed_default"))
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "NotificationAction"
        private const val DEFAULT_NICKNAME = "InChatUser"
        private const val MARK_READ_CONNECTION_WAIT_TIMEOUT_MS = 3_000L
        private const val CALL_REJECT_WAIT_TIMEOUT_MS = 6_000L
        private const val CONNECTION_WAIT_TIMEOUT_MS = 4_000L
        private const val RECEIVER_TIMEOUT_MS = 9_000L
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

package com.ndregil.inchat.data.network.fcm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.ndregil.inchat.R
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
        }
    }

    private fun handleMarkAsRead(appContext: Context, intent: Intent) {
        val roomJid = intent.getStringExtra(FcmPushManager.EXTRA_ROOM_JID)
        val notificationId = intent.getIntExtra(FcmPushManager.EXTRA_NOTIFICATION_ID, -1)

        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(appContext).cancel(notificationId)
            } catch (e: Exception) {
                Log.e(TAG, "Error dismissing notification $notificationId", e)
            }
        }

        if (!roomJid.isNullOrBlank()) {
            FcmPushManager.clearRoomNotificationHistory(appContext, roomJid)

            val pendingResult = goAsync()
            receiverScope.launch {
                try {
                    withTimeout(RECEIVER_TIMEOUT_MS) {
                        val db = AppDatabase.getDatabase(appContext)
                        db.roomDao().markRoomAsRead(roomJid)

                        val repo = XmppRepository.getInstance(appContext)
                        val isConnected = if (repo.connectionStatus.value == ConnectionStatus.CONNECTED) {
                            true
                        } else {
                            repo.checkAndReconnectIfNeeded(ignoreCooldown = true)
                            try {
                                withTimeout(MARK_READ_CONNECTION_WAIT_TIMEOUT_MS) {
                                    repo.connectionStatus.first { it == ConnectionStatus.CONNECTED }
                                }
                                true
                            } catch (e: TimeoutCancellationException) {
                                currentCoroutineContext().ensureActive()
                                false
                            }
                        }

                        if (isConnected) {
                            repo.sendDisplayedMarker(roomJid)
                            Log.d(TAG, "Read status updated and XEP-0333 displayed marker processed for: $roomJid")
                        } else {
                            Log.w(
                                TAG,
                                "Skipping XEP-0333 displayed marker for $roomJid: connection not CONNECTED within ${MARK_READ_CONNECTION_WAIT_TIMEOUT_MS}ms (status=${repo.connectionStatus.value})"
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
                    senderNickname = senderNickname
                )
            }
            return
        }

        val pendingResult = goAsync()
        receiverScope.launch {
            var stage = ReplyStage.CONNECT
            var failureNotified = false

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
                        senderNickname = senderNickname
                    )
                }
            }

            try {
                withTimeout(RECEIVER_TIMEOUT_MS) {
                    val db = AppDatabase.getDatabase(appContext)
                    val room = db.roomDao().getRoomByJid(roomJid)
                    val account = db.accountDao().getActiveAccountSync()
                    val myNickname = room?.myNickname?.takeIf { it.isNotBlank() }
                        ?: account?.nickname?.takeIf { it.isNotBlank() }
                        ?: account?.username?.takeIf { it.isNotBlank() }
                        ?: DEFAULT_NICKNAME

                    val repo = XmppRepository.getInstance(appContext)

                    // Pastikan koneksi XMPP sudah CONNECTED sebelum mengirim balasan
                    stage = ReplyStage.CONNECT
                    val isConnected = if (repo.connectionStatus.value == ConnectionStatus.CONNECTED) {
                        true
                    } else {
                        repo.checkAndReconnectIfNeeded(ignoreCooldown = true)
                        try {
                            withTimeout(CONNECTION_WAIT_TIMEOUT_MS) {
                                repo.connectionStatus.first { it == ConnectionStatus.CONNECTED }
                            }
                            true
                        } catch (e: TimeoutCancellationException) {
                            currentCoroutineContext().ensureActive()
                            false
                        }
                    }

                    if (!isConnected) {
                        Log.w(TAG, "Connection timeout (${CONNECTION_WAIT_TIMEOUT_MS}ms) before inline reply to $roomJid")
                        notifyFailureOnce(appContext.getString(R.string.notif_err_connection_timeout))
                        return@withTimeout
                    }

                    // Untuk room grup, pastikan sudah join ke MUC sebelum mengirim pesan/whisper
                    val isGroupRoom = room?.isGroupChat ?: if (intent.hasExtra(FcmPushManager.EXTRA_IS_DIRECT)) {
                        !isDirectExtra
                    } else {
                        repo.smackMucManager.isRoomJoined(roomJid) || repo.isMucJid(roomJid)
                    }
                    if (isGroupRoom && !repo.smackMucManager.isRoomJoined(roomJid)) {
                        stage = ReplyStage.JOIN
                        val joinRes = repo.joinRoom(
                            roomJid = roomJid,
                            name = room?.name ?: roomJid.substringBefore("@"),
                            nickname = myNickname,
                            topic = room?.topic.orEmpty(),
                            password = room?.password.orEmpty(),
                            isAutoRejoin = true
                        )
                        if (joinRes.isFailure) {
                            val joinErr = joinRes.exceptionOrNull()?.message ?: appContext.getString(R.string.notif_err_join_room)
                            Log.w(TAG, "Failed joining MUC room $roomJid before inline reply: $joinErr")
                            notifyFailureOnce(appContext.getString(R.string.notif_err_enter_room))
                            return@withTimeout
                        }
                    }

                    stage = ReplyStage.SEND
                    val outcome: SendMessageOutcome = if (isWhisper && senderNickname.isNotBlank()) {
                        repo.sendWhisperWithOutcome(
                            roomJid = roomJid,
                            targetNickname = senderNickname,
                            text = replyText,
                            myNickname = myNickname
                        )
                    } else {
                        repo.sendMessage(
                            roomJid = roomJid,
                            text = replyText,
                            myNickname = myNickname
                        )
                    }

                    if (outcome is SendMessageOutcome.Sent) {
                        db.roomDao().markRoomAsRead(roomJid)
                        if (notificationId != -1) {
                            FcmPushManager.appendReplyAndUpdateNotification(
                                context = appContext,
                                roomJid = roomJid,
                                replyText = replyText,
                                notificationId = notificationId
                            )
                        }
                        Log.d(TAG, "Inline reply sent and processed for $roomJid")
                    } else {
                        val shortFailure = when (outcome) {
                            is SendMessageOutcome.OmemoUnsupported -> appContext.getString(R.string.notif_err_omemo_unsupported)
                            is SendMessageOutcome.OmemoUndecidedDevices -> appContext.getString(R.string.notif_err_omemo_undecided)
                            is SendMessageOutcome.Failed -> outcome.reason.ifBlank { appContext.getString(R.string.notif_err_send_failed) }
                            SendMessageOutcome.Sent -> ""
                        }
                        Log.w(TAG, "Inline reply failed for $roomJid: $shortFailure")
                        notifyFailureOnce(shortFailure)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                val errorMessage = when (stage) {
                    ReplyStage.CONNECT -> appContext.getString(R.string.notif_err_connection_timeout)
                    ReplyStage.JOIN -> appContext.getString(R.string.notif_err_enter_room)
                    ReplyStage.SEND -> appContext.getString(R.string.notif_err_send_timeout)
                }
                Log.w(TAG, "Inline reply timed out at stage=$stage for $roomJid after ${RECEIVER_TIMEOUT_MS}ms", e)
                notifyFailureOnce(errorMessage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process inline reply for $roomJid at stage=$stage", e)
                notifyFailureOnce(appContext.getString(R.string.notif_reply_failed_default))
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "NotificationAction"
        private const val DEFAULT_NICKNAME = "InChatUser"
        private const val MARK_READ_CONNECTION_WAIT_TIMEOUT_MS = 3_000L
        private const val CONNECTION_WAIT_TIMEOUT_MS = 4_000L
        private const val RECEIVER_TIMEOUT_MS = 9_000L
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}

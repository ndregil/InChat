package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.XmppChatState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jivesoftware.smack.StanzaListener
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.filter.StanzaTypeFilter
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.MessageBuilder
import org.jivesoftware.smack.packet.StandardExtensionElement
import org.jivesoftware.smackx.delay.DelayInformationManager
import org.jxmpp.jid.impl.JidCreate
import java.util.concurrent.ConcurrentHashMap

/**
 * XEP-0085: Chat State Notifications (`http://jabber.org/protocol/chatstates`).
 * Sends & listens to `<active/>`, `<composing/>`, `<paused/>`, `<inactive/>`, and `<gone/>`
 * for both 1-on-1 direct chats and MUC rooms, while automatically expiring stale typing states.
 */
class Xep0085ChatStateManager(
    private val connectionManager: XmppConnectionManager,
    private val mucManager: MultiUserChatManager,
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "Xep0085ChatStates"
        const val NS_CHATSTATES = "http://jabber.org/protocol/chatstates"
        private const val COMPOSING_THROTTLE_MS = 4_000L
        private const val AUTO_PAUSE_DELAY_MS = 4_500L
        private const val REMOTE_TYPING_EXPIRY_MS = 15_000L

        private fun XmppChatState.elementName(): String = name.lowercase()
    }

    var isBlockedChecker: ((String) -> Boolean)? = null
    var isMucRoomChecker: ((String) -> Boolean)? = null

    private val _typingUsersByRoom = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val typingUsersByRoom: StateFlow<Map<String, List<String>>> = _typingUsersByRoom.asStateFlow()

    // roomBareLower -> (senderKey -> displayLabel)
    private val activeRemoteTypers = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()
    // "roomBareLower|senderKey" -> timeout Job
    private val remoteExpiryJobs = ConcurrentHashMap<String, Job>()

    // Outgoing state tracking per target bare JID
    private val lastSentStateByTarget = ConcurrentHashMap<String, Pair<XmppChatState, Long>>()
    private val autoPauseJobs = ConcurrentHashMap<String, Job>()

    @Volatile
    private var attachedConnection: XMPPConnection? = null
    private var stanzaListener: StanzaListener? = null

    fun attachToConnection(conn: XMPPConnection) {
        if (attachedConnection === conn && stanzaListener != null) return
        detachCurrentListener()

        val listener = StanzaListener { stanza ->
            val msg = stanza as? Message ?: return@StanzaListener
            processIncomingMessage(msg)
        }
        conn.addAsyncStanzaListener(listener, StanzaTypeFilter(Message::class.java))
        attachedConnection = conn
        stanzaListener = listener
        Log.d(TAG, "Attached XEP-0085 ChatState listener to XMPP connection")
    }

    fun attachActiveStateToOutgoingMessage(message: Message) {
        val alreadyHasState = XmppChatState.entries.any {
            message.hasExtension(it.elementName(), NS_CHATSTATES)
        }
        if (!alreadyHasState) {
            message.addExtension(
                StandardExtensionElement.builder(XmppChatState.ACTIVE.elementName(), NS_CHATSTATES).build()
            )
        }
    }

    fun notifyMessageSent(targetJid: String) {
        val norm = targetJid.trim().substringBefore("/").lowercase()
        if (norm.isBlank()) return
        autoPauseJobs.remove(norm)?.cancel()
        lastSentStateByTarget[norm] = XmppChatState.ACTIVE to System.currentTimeMillis()
    }

    fun onUserTypingChanged(targetJid: String, isComposing: Boolean, isMuc: Boolean) {
        val norm = targetJid.trim().substringBefore("/").lowercase()
        if (norm.isBlank() || !norm.contains("@")) return

        if (isComposing) {
            autoPauseJobs.remove(norm)?.cancel()
            autoPauseJobs[norm] = scope.launch(Dispatchers.IO) {
                delay(AUTO_PAUSE_DELAY_MS)
                sendChatState(norm, XmppChatState.PAUSED, isMuc)
            }

            val prev = lastSentStateByTarget[norm]
            val now = System.currentTimeMillis()
            if (prev == null || prev.first != XmppChatState.COMPOSING || (now - prev.second) >= COMPOSING_THROTTLE_MS) {
                scope.launch(Dispatchers.IO) {
                    sendChatState(norm, XmppChatState.COMPOSING, isMuc)
                }
            }
        } else {
            autoPauseJobs.remove(norm)?.cancel()
            val prev = lastSentStateByTarget[norm]?.first
            if (prev == XmppChatState.COMPOSING) {
                scope.launch(Dispatchers.IO) {
                    sendChatState(norm, XmppChatState.PAUSED, isMuc)
                }
            }
        }
    }

    fun sendChatState(targetJid: String, state: XmppChatState, isMuc: Boolean) {
        val conn = connectionManager.getRawConnection() ?: return
        if (!conn.isAuthenticated) return
        val cleanBare = targetJid.trim().substringBefore("/").lowercase()
        if (cleanBare.isBlank() || !cleanBare.contains("@")) return

        if (isMuc && !mucManager.isRoomJoined(cleanBare)) {
            return
        }

        try {
            val bareJid = JidCreate.entityBareFrom(cleanBare)
            val msgType = if (isMuc) Message.Type.groupchat else Message.Type.chat
            val msg = MessageBuilder.buildMessage()
                .ofType(msgType)
                .to(bareJid)
                .addExtension(StandardExtensionElement.builder(state.elementName(), NS_CHATSTATES).build())
                .build()
            conn.sendStanza(msg)
            lastSentStateByTarget[cleanBare] = state to System.currentTimeMillis()
        } catch (e: Exception) {
            Log.d(TAG, "Failed sending XEP-0085 $state to $cleanBare: ${e.message}")
        }
    }

    private fun processIncomingMessage(msg: Message) {
        try {
            // Delay stanzas (MAM / offline / MUC history) must never drive live typing indicators
            val hasDelay = DelayInformationManager.getDelayInformation(msg) != null ||
                msg.hasExtension("delay", "urn:xmpp:delay") ||
                msg.hasExtension("x", "jabber:x:delay")
            if (hasDelay) return

            val fromJid = msg.from ?: return
            val fromStr = fromJid.toString()
            val fromBare = fromJid.asBareJid().toString().lowercase()
            val conn = attachedConnection ?: connectionManager.getRawConnection()
            val myBare = conn?.user?.asBareJid()?.toString()?.lowercase()
            if (myBare != null && fromBare == myBare) return

            val isGroupChat = msg.type == Message.Type.groupchat ||
                (isMucRoomChecker?.invoke(fromBare) == true && fromJid.hasResource())

            if (isBlockedChecker?.invoke(fromBare) == true) return

            val roomKey = fromBare
            val senderKey: String
            val displayLabel: String
            if (isGroupChat) {
                val nick = (fromJid as? org.jxmpp.jid.FullJid)?.resourcepart?.toString()
                    ?.takeIf { it.isNotBlank() } ?: return
                val myNick = mucManager.getRoomNickname(roomKey)
                if (!myNick.isNullOrBlank() && nick.equals(myNick, ignoreCase = true)) {
                    return
                }
                senderKey = nick.lowercase()
                displayLabel = nick
            } else {
                if (msg.type != Message.Type.chat && msg.type != Message.Type.normal) return
                senderKey = fromBare
                displayLabel = fromBare.substringBefore("@").ifBlank { fromBare }
            }

            val detectedState = XmppChatState.entries.firstOrNull { state ->
                msg.hasExtension(state.elementName(), NS_CHATSTATES)
            }

            when {
                detectedState == XmppChatState.COMPOSING && msg.body.isNullOrBlank() -> {
                    markRemoteComposing(roomKey, senderKey, displayLabel)
                }
                detectedState != null || !msg.body.isNullOrBlank() -> {
                    clearRemoteComposing(roomKey, senderKey)
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Error processing XEP-0085 chat state: ${e.message}")
        }
    }

    private fun markRemoteComposing(roomKey: String, senderKey: String, displayLabel: String) {
        val roomMap = activeRemoteTypers.getOrPut(roomKey) { ConcurrentHashMap() }
        roomMap[senderKey] = displayLabel
        publishTypingSnapshot()

        val jobKey = "$roomKey|$senderKey"
        remoteExpiryJobs.remove(jobKey)?.cancel()
        remoteExpiryJobs[jobKey] = scope.launch {
            delay(REMOTE_TYPING_EXPIRY_MS)
            clearRemoteComposing(roomKey, senderKey)
        }
    }

    private fun clearRemoteComposing(roomKey: String, senderKey: String) {
        val jobKey = "$roomKey|$senderKey"
        remoteExpiryJobs.remove(jobKey)?.cancel()
        val roomMap = activeRemoteTypers[roomKey] ?: return
        if (roomMap.remove(senderKey) != null) {
            if (roomMap.isEmpty()) {
                activeRemoteTypers.remove(roomKey)
            }
            publishTypingSnapshot()
        }
    }

    private fun publishTypingSnapshot() {
        val snapshot = activeRemoteTypers.mapNotNull { (room, typers) ->
            val list = typers.values.distinct().sorted()
            if (list.isEmpty()) null else room to list
        }.toMap()
        _typingUsersByRoom.value = snapshot
    }

    fun release() {
        detachCurrentListener()
        remoteExpiryJobs.values.forEach { runCatching { it.cancel() } }
        remoteExpiryJobs.clear()
        autoPauseJobs.values.forEach { runCatching { it.cancel() } }
        autoPauseJobs.clear()
        activeRemoteTypers.clear()
        lastSentStateByTarget.clear()
        _typingUsersByRoom.value = emptyMap()
    }

    private fun detachCurrentListener() {
        val conn = attachedConnection
        val listener = stanzaListener
        if (conn != null && listener != null) {
            runCatching { conn.removeAsyncStanzaListener(listener) }
        }
        attachedConnection = null
        stanzaListener = null
    }
}

package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.DirectMucInvite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.jivesoftware.smack.StanzaListener
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.filter.StanzaTypeFilter
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.MessageBuilder
import org.jivesoftware.smack.packet.StandardExtensionElement
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smackx.delay.DelayInformationManager
import org.jivesoftware.smackx.muc.packet.GroupChatInvitation
import org.jxmpp.jid.impl.JidCreate
import java.util.UUID

/**
 * XEP-0249: Direct MUC Invitations (`jabber:x:conference`).
 * Sends & receives direct room invitations bypassing room mediation when desired.
 */
class Xep0249DirectInviteManager(
    private val connectionManager: XmppConnectionManager,
    private val accountJid: String
) {
    companion object {
        private const val TAG = "Xep0249DirectInvite"
        const val NS_DIRECT_INVITE = "jabber:x:conference"

        private val JID_ATTR_REGEX = Regex("""\bjid=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
        private val PASSWORD_ATTR_REGEX = Regex("""\bpassword=['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
        private val REASON_ATTR_REGEX = Regex("""\breason=['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)
        private val CONTINUE_ATTR_REGEX = Regex("""\bcontinue=['"]([^'"]*)['"]""", RegexOption.IGNORE_CASE)

        private fun unescapeXml(raw: String): String = raw
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")

        fun parseExtensionXml(
            rawXml: String,
            inviterJid: String,
            accountJid: String,
            inviteId: String = UUID.randomUUID().toString(),
            receivedAt: Long = System.currentTimeMillis()
        ): DirectMucInvite? {
            val roomJid = JID_ATTR_REGEX.find(rawXml)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it).trim().substringBefore("/") }
                ?.takeIf { it.contains("@") }
                ?: return null
            val password = PASSWORD_ATTR_REGEX.find(rawXml)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it) }
                ?.takeIf { it.isNotBlank() }
            val reason = REASON_ATTR_REGEX.find(rawXml)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it).trim() }
                ?.takeIf { it.isNotBlank() }
            val cont = CONTINUE_ATTR_REGEX.find(rawXml)?.groupValues?.getOrNull(1)
                ?.trim()?.lowercase()
            val isContinue = cont == "true" || cont == "1"

            return DirectMucInvite(
                id = inviteId,
                fromJid = inviterJid,
                roomJid = roomJid,
                password = password,
                reason = reason,
                isContinue = isContinue,
                accountJid = accountJid,
                timestamp = receivedAt
            )
        }
    }

    var isBlockedChecker: ((String) -> Boolean)? = null

    private val _pendingInvites = MutableStateFlow<List<DirectMucInvite>>(emptyList())
    val pendingInvites: StateFlow<List<DirectMucInvite>> = _pendingInvites.asStateFlow()

    @Volatile
    private var attachedConnection: XMPPConnection? = null
    private var stanzaListener: StanzaListener? = null

    fun attachToConnection(conn: XMPPConnection) {
        if (attachedConnection === conn && stanzaListener != null) return
        detachCurrentListener()

        val listener = StanzaListener { stanza ->
            val msg = stanza as? Message ?: return@StanzaListener
            processIncomingInviteMessage(msg)
        }
        conn.addAsyncStanzaListener(listener, StanzaTypeFilter(Message::class.java))
        attachedConnection = conn
        stanzaListener = listener
        Log.d(TAG, "Attached XEP-0249 Direct Invite listener")
    }

    private fun processIncomingInviteMessage(msg: Message) {
        try {
            // Skip delayed history invites older than 10 minutes
            val delay = DelayInformationManager.getDelayInformation(msg)
            if (delay != null && System.currentTimeMillis() - delay.stamp.time > 10 * 60_000L) {
                return
            }
            val ext = msg.getExtensionElement("x", NS_DIRECT_INVITE) ?: return
            val fromJid = msg.from?.asBareJid()?.toString() ?: return
            val conn = attachedConnection ?: connectionManager.getRawConnection()
            val myBare = conn?.user?.asBareJid()?.toString()
            if (myBare != null && fromJid.equals(myBare, ignoreCase = true)) {
                return
            }
            if (isBlockedChecker?.invoke(fromJid) == true) {
                Log.i(TAG, "Ignored XEP-0249 invite from blocked contact $fromJid")
                return
            }

            val parsedInvite: DirectMucInvite? = if (ext is GroupChatInvitation) {
                val rJid = ext.roomAddress?.toString()?.trim()?.substringBefore("/")
                    ?.takeIf { it.contains("@") }
                if (rJid != null) {
                    DirectMucInvite(
                        id = msg.stanzaId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                        fromJid = fromJid,
                        roomJid = rJid,
                        password = null,
                        reason = msg.body?.trim()?.takeIf { it.isNotBlank() },
                        isContinue = false,
                        accountJid = accountJid
                    )
                } else {
                    val xml = runCatching { ext.toXML(XmlEnvironment.EMPTY).toString() }.getOrDefault("")
                    parseExtensionXml(xml, fromJid, accountJid)
                }
            } else {
                val xml = runCatching { ext.toXML(XmlEnvironment.EMPTY).toString() }.getOrDefault("")
                parseExtensionXml(
                    rawXml = xml,
                    inviterJid = fromJid,
                    accountJid = accountJid,
                    inviteId = msg.stanzaId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                )
            }

            val invite = parsedInvite ?: return
            val finalInvite = if (invite.reason.isNullOrBlank() && !msg.body.isNullOrBlank()) {
                invite.copy(reason = msg.body.trim())
            } else {
                invite
            }

            _pendingInvites.update { current ->
                val deduped = current.filterNot {
                    it.roomJid.equals(finalInvite.roomJid, ignoreCase = true) &&
                        it.fromJid.equals(finalInvite.fromJid, ignoreCase = true)
                }
                deduped + finalInvite
            }
            Log.i(TAG, "Received XEP-0249 direct MUC invite to ${finalInvite.roomJid} from $fromJid")
        } catch (e: Exception) {
            Log.w(TAG, "Error handling XEP-0249 direct invite: ${e.message}")
        }
    }

    suspend fun sendDirectInvite(
        targetJid: String,
        roomJid: String,
        password: String? = null,
        reason: String? = null,
        isContinue: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection unavailable."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("XMPP session is not authenticated."))
        }
        val cleanTarget = targetJid.trim().substringBefore("/")
        val cleanRoom = roomJid.trim().substringBefore("/")
        if (!cleanTarget.contains("@") || !cleanRoom.contains("@")) {
            return@withContext Result.failure(IllegalArgumentException("JID target atau JID room tidak valid."))
        }

        return@withContext try {
            val builder = StandardExtensionElement.builder("x", NS_DIRECT_INVITE)
                .addAttribute("jid", cleanRoom)
            if (!password.isNullOrBlank()) {
                builder.addAttribute("password", password)
            }
            if (!reason.isNullOrBlank()) {
                builder.addAttribute("reason", reason.trim())
            }
            if (isContinue) {
                builder.addAttribute("continue", "true")
            }

            val msg = MessageBuilder.buildMessage()
                .to(JidCreate.entityBareFrom(cleanTarget))
                .ofType(Message.Type.normal)
                .addExtension(builder.build())
                .apply {
                    if (!reason.isNullOrBlank()) {
                        setBody(reason.trim())
                    }
                }
                .build()

            conn.sendStanza(msg)
            Log.i(TAG, "Sent XEP-0249 direct MUC invite for $cleanRoom to $cleanTarget")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending XEP-0249 direct invite: ${e.message}")
            Result.failure(e)
        }
    }

    fun dismissInvite(inviteId: String) {
        _pendingInvites.update { list -> list.filterNot { it.id == inviteId } }
    }

    fun release() {
        detachCurrentListener()
        _pendingInvites.value = emptyList()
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

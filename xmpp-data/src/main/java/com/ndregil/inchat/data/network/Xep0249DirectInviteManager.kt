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
import org.jivesoftware.smackx.muc.MultiUserChatManager as SmackMultiUserChatManager
import org.jivesoftware.smackx.muc.packet.GroupChatInvitation
import org.jivesoftware.smackx.muc.packet.MUCUser
import org.jxmpp.jid.impl.JidCreate
import java.util.UUID

/**
 * Handles both XEP-0249 Direct MUC Invitations (`jabber:x:conference`) and
 * incoming XEP-0045 Mediated MUC Invitations (`http://jabber.org/protocol/muc#user`).
 */
class Xep0249DirectInviteManager(
    private val connectionManager: XmppConnectionManager,
    private val accountJid: String
) {
    companion object {
        private const val TAG = "Xep0249DirectInvite"
        const val NS_DIRECT_INVITE = "jabber:x:conference"
        const val MAX_INVITE_AGE_MS = 24L * 60L * 60_000L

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

        /**
         * Validates that [raw] represents a valid bare XMPP JID (`local@domain`).
         */
        fun isValidBareJid(raw: String): Boolean {
            val cleaned = raw.trim().substringBefore("/")
            if (cleaned.isBlank() || cleaned.any { it.isWhitespace() }) return false
            val atIndex = cleaned.indexOf('@')
            if (atIndex <= 0 || atIndex != cleaned.lastIndexOf('@')) return false
            val domain = cleaned.substring(atIndex + 1)
            if (domain.isBlank() || domain.startsWith(".") || domain.endsWith(".")) return false
            if (!domain.contains(".") && !domain.equals("localhost", ignoreCase = true)) return false
            return runCatching {
                val bare = JidCreate.entityBareFrom(cleaned)
                bare.localpart.toString().isNotBlank() && bare.domain.toString().isNotBlank()
            }.getOrDefault(false)
        }

        fun isStaleInviteTimestamp(delayStampMs: Long?, nowMs: Long, maxAgeMs: Long = MAX_INVITE_AGE_MS): Boolean {
            return delayStampMs != null && (nowMs - delayStampMs) > maxAgeMs
        }

        fun parseExtensionXml(
            rawXml: String,
            inviterJid: String,
            accountJid: String,
            inviteId: String = UUID.randomUUID().toString(),
            receivedAt: Long = System.currentTimeMillis()
        ): DirectMucInvite? {
            val roomJid = JID_ATTR_REGEX.find(rawXml)?.groupValues?.getOrNull(1)
                ?.let { unescapeXml(it).trim().substringBefore("/") }
                ?.takeIf { isValidBareJid(it) }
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
                timestamp = receivedAt,
                isMediated = false
            )
        }

        /**
         * Parses an incoming XEP-0045 mediated MUC invitation (`<x xmlns='http://jabber.org/protocol/muc#user'><invite from='...'/></x>`).
         */
        fun parseMediatedInvite(
            msg: Message,
            accountJid: String,
            receivedAt: Long = System.currentTimeMillis()
        ): DirectMucInvite? {
            val mucUser = MUCUser.from(msg) ?: return null
            val inviteExt = mucUser.invite ?: return null
            val roomJid = msg.from?.asBareJid()?.toString()?.trim()
                ?.takeIf { isValidBareJid(it) }
                ?: return null
            val inviterJid = inviteExt.from?.asBareJid()?.toString()?.trim()
                ?.takeIf { isValidBareJid(it) }
                ?: return null
            val reason = inviteExt.reason?.trim()?.takeIf { it.isNotBlank() }
                ?: msg.body?.trim()?.takeIf { it.isNotBlank() }
            val password = mucUser.password?.takeIf { it.isNotBlank() }

            return DirectMucInvite(
                id = msg.stanzaId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                fromJid = inviterJid,
                roomJid = roomJid,
                password = password,
                reason = reason,
                isContinue = false,
                accountJid = accountJid,
                timestamp = receivedAt,
                isMediated = true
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
        Log.d(TAG, "Attached XEP-0249 & XEP-0045 MUC Invite listener")
    }

    private fun processIncomingInviteMessage(msg: Message) {
        try {
            val delay = DelayInformationManager.getDelayInformation(msg)
            if (isStaleInviteTimestamp(delay?.stamp?.time, System.currentTimeMillis())) {
                return
            }
            val conn = attachedConnection ?: connectionManager.getRawConnection()
            val myBare = conn?.user?.asBareJid()?.toString()

            // 1. Check XEP-0249 Direct Invite (jabber:x:conference)
            val directExt = msg.getExtensionElement("x", NS_DIRECT_INVITE)
            var candidateInvite: DirectMucInvite? = null
            if (directExt != null) {
                val fromJid = msg.from?.asBareJid()?.toString() ?: return
                if (myBare != null && fromJid.equals(myBare, ignoreCase = true)) {
                    return
                }
                if (isBlockedChecker?.invoke(fromJid) == true) {
                    Log.i(TAG, "Ignored XEP-0249 invite from blocked contact $fromJid")
                    return
                }

                candidateInvite = if (directExt is GroupChatInvitation) {
                    val rJid = directExt.roomAddress?.toString()?.trim()?.substringBefore("/")
                        ?.takeIf { isValidBareJid(it) }
                    if (rJid != null) {
                        DirectMucInvite(
                            id = msg.stanzaId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                            fromJid = fromJid,
                            roomJid = rJid,
                            password = null,
                            reason = msg.body?.trim()?.takeIf { it.isNotBlank() },
                            isContinue = false,
                            accountJid = accountJid,
                            isMediated = false
                        )
                    } else {
                        val xml = runCatching { directExt.toXML(XmlEnvironment.EMPTY).toString() }.getOrDefault("")
                        parseExtensionXml(
                            rawXml = xml,
                            inviterJid = fromJid,
                            accountJid = accountJid,
                            inviteId = msg.stanzaId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                        )
                    }
                } else {
                    val xml = runCatching { directExt.toXML(XmlEnvironment.EMPTY).toString() }.getOrDefault("")
                    parseExtensionXml(
                        rawXml = xml,
                        inviterJid = fromJid,
                        accountJid = accountJid,
                        inviteId = msg.stanzaId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                    )
                }
            }

            // 2. Check XEP-0045 Mediated Invite (http://jabber.org/protocol/muc#user)
            if (candidateInvite == null) {
                val mediated = parseMediatedInvite(msg, accountJid) ?: return
                if (myBare != null && mediated.fromJid.equals(myBare, ignoreCase = true)) {
                    return
                }
                if (isBlockedChecker?.invoke(mediated.fromJid) == true) {
                    Log.i(TAG, "Ignored XEP-0045 mediated invite from blocked contact ${mediated.fromJid}")
                    return
                }
                candidateInvite = mediated
            }

            val finalInvite = if (candidateInvite.reason.isNullOrBlank() && !msg.body.isNullOrBlank()) {
                candidateInvite.copy(reason = msg.body.trim())
            } else {
                candidateInvite
            }

            _pendingInvites.update { current ->
                val deduped = current.filterNot {
                    it.roomJid.equals(finalInvite.roomJid, ignoreCase = true) &&
                        it.fromJid.equals(finalInvite.fromJid, ignoreCase = true)
                }
                deduped + finalInvite
            }
            val kind = if (finalInvite.isMediated) "XEP-0045 mediated" else "XEP-0249 direct"
            Log.i(TAG, "Received $kind MUC invite to ${finalInvite.roomJid} from ${finalInvite.fromJid}")
        } catch (e: Exception) {
            Log.w(TAG, "Error handling incoming MUC invite: ${e.message}")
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
        if (!isValidBareJid(cleanTarget) || !isValidBareJid(cleanRoom)) {
            return@withContext Result.failure(IllegalArgumentException("JID target atau JID room tidak valid."))
        }
        val myBare = conn.user?.asBareJid()?.toString()
        if (myBare != null && cleanTarget.equals(myBare, ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Tidak dapat mengundang akun sendiri."))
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

    suspend fun sendMediatedDecline(
        roomJid: String,
        inviterJid: String,
        reason: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP connection unavailable."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("XMPP session is not authenticated."))
        }
        val cleanRoom = roomJid.trim().substringBefore("/")
        val cleanInviter = inviterJid.trim().substringBefore("/")
        if (!isValidBareJid(cleanRoom) || !isValidBareJid(cleanInviter)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid room or inviter JID."))
        }
        return@withContext try {
            val mucManager = SmackMultiUserChatManager.getInstanceFor(conn)
            mucManager.decline(
                JidCreate.entityBareFrom(cleanRoom),
                JidCreate.entityBareFrom(cleanInviter),
                reason?.trim()?.takeIf { it.isNotBlank() }
            )
            Log.i(TAG, "Sent XEP-0045 mediated decline for $cleanRoom to $cleanInviter")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Failed sending XEP-0045 mediated decline: ${e.message}")
            Result.failure(e)
        }
    }

    fun getPendingInviteById(inviteId: String): DirectMucInvite? {
        return _pendingInvites.value.firstOrNull { it.id == inviteId }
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

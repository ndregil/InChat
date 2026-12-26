package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.StanzaDirection
import com.ndregil.inchat.data.model.XmppMessage
import org.jivesoftware.smack.MessageListener
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smackx.delay.DelayInformationManager

/**
 * High-level callback interface for listening to chat messages and MUC room events.
 */
interface XmppChatMessageCallback {
    fun onMessageReceived(message: XmppMessage)
    fun onTopicChanged(roomJid: String, newTopic: String) {}
    fun onRawStanza(direction: StanzaDirection, rawXml: String) {}
}

class MucMessageListener(
    val roomJid: String,
    private val myNicknameProvider: () -> String,
    private val onMessageProcessed: (XmppMessage) -> Unit,
    private val onTopicUpdated: ((roomJid: String, newTopic: String) -> Unit)? = null,
    private val onRawStanzaReceived: ((direction: StanzaDirection, rawXml: String) -> Unit)? = null,
    private val onMessageCorrection: ((roomJid: String, senderNickname: String, senderJid: String, originalId: String, newBody: String, correctionTimestamp: Long) -> Unit)? = null
) : MessageListener {

    constructor(
        roomJid: String,
        myNickname: String,
        onMessageProcessed: (XmppMessage) -> Unit
    ) : this(
        roomJid = roomJid,
        myNicknameProvider = { myNickname },
        onMessageProcessed = onMessageProcessed,
        onTopicUpdated = null,
        onRawStanzaReceived = null
    )

    constructor(
        roomJid: String,
        myNicknameProvider: () -> String,
        callback: XmppChatMessageCallback
    ) : this(
        roomJid = roomJid,
        myNicknameProvider = myNicknameProvider,
        onMessageProcessed = { callback.onMessageReceived(it) },
        onTopicUpdated = { jid, topic -> callback.onTopicChanged(jid, topic) },
        onRawStanzaReceived = { dir, xml -> callback.onRawStanza(dir, xml) }
    )

    override fun processMessage(message: Message) {
        try {
            if (onRawStanzaReceived != null) {
                try {
                    val rawXml = message.toXML().toString()
                    onRawStanzaReceived.invoke(StanzaDirection.INCOMING, rawXml)
                } catch (_: Throwable) {}
            }

            val subject = message.subject
            if (!subject.isNullOrBlank() && message.body.isNullOrBlank()) {
                onTopicUpdated?.invoke(roomJid, subject)
                return
            }

            val hasOmemo = message.hasExtension("encrypted", "urn:xmpp:omemo:2") ||
                    message.hasExtension("encrypted", "eu.siacs.conversations.axolotl")
            val hasOpenPgp = message.hasExtension("openpgp", "urn:xmpp:openpgp:0")

            val xml = if (onRawStanzaReceived != null || message.hasExtension("x", "jabber:x:oob")) {
                try { message.toXML().toString() } catch (_: Throwable) { "" }
            } else ""
            val oobUrl = if (xml.isNotEmpty()) OOB_REGEX.find(xml)?.groupValues?.get(1)?.trim() else null

            var isOmemoDecryptPlaceholder = false
            val rawBody = message.body
            var body = if (rawBody.isNullOrBlank()) {
                if (!oobUrl.isNullOrBlank()) {
                    oobUrl
                } else if (hasOmemo) {
                    isOmemoDecryptPlaceholder = true
                    ""
                } else if (hasOpenPgp) {
                    "🔒 [Pesan Terenkripsi OpenPGP]"
                } else {
                    return
                }
            } else {
                rawBody
            }

            val parsedReply = if (!isOmemoDecryptPlaceholder && !hasOpenPgp) {
                Xep0461ReplyHelper.parseReplyFromMessage(message, body)
            } else {
                Xep0461ReplyHelper.ParsedReply(null, null, null, null, body)
            }
            if (parsedReply.replyToMessageId != null) {
                body = parsedReply.cleanBody.ifBlank { oobUrl ?: body }
            }

            val fromJid = message.from?.toString() ?: roomJid
            val mucUserRealJid = try {
                org.jivesoftware.smackx.muc.packet.MUCUser.from(message)?.item?.jid?.toString()?.trim()?.takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            }
            val resolvedSenderJid = mucUserRealJid ?: fromJid
            val senderNickname = message.from?.resourceOrNull?.toString()
                ?: fromJid.substringAfterLast("/").ifBlank { fromJid.substringBefore("@") }

            val myNickname = myNicknameProvider()
            val isMine = senderNickname.equals(myNickname, ignoreCase = true)
            val isWhisper = message.type == Message.Type.chat

            val bodyUrls = com.ndregil.inchat.util.MediaUrlUtils.extractUrls(body)
            val bodyImageUrl = bodyUrls.firstOrNull { com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(it) }

            val isOobImage = oobUrl != null && com.ndregil.inchat.util.MediaUrlUtils.isKnownImageUrl(oobUrl)

            val isImage = !isOmemoDecryptPlaceholder && (isOobImage || bodyImageUrl != null)
            val isVoice = !isOmemoDecryptPlaceholder && (
                body.startsWith("🎤 Pesan Suara") ||
                    bodyUrls.any { com.ndregil.inchat.util.MediaUrlUtils.isVoiceOrAudioUrl(it) }
                )
            val isFile = !isOmemoDecryptPlaceholder && (isImage || oobUrl != null)

            val messageType = when {
                isOmemoDecryptPlaceholder -> MessageType.OMEMO_DECRYPT_FAILED
                isVoice -> MessageType.VOICE
                isFile -> MessageType.FILE
                isWhisper -> MessageType.WHISPER
                else -> MessageType.GROUPCHAT
            }

            val fileUrl = oobUrl ?: bodyImageUrl ?: if (isVoice) {
                bodyUrls.firstOrNull()
                    ?: body.lines().firstOrNull { it.startsWith("http") || it.startsWith("file://") }
                    ?: body.trim().takeIf { it.startsWith("http") }
            } else null

            val inferredFileName = if (isFile && !fileUrl.isNullOrBlank()) {
                fileUrl.substringAfterLast('/').substringBefore('?').substringBefore('#')
                    .takeIf { it.isNotBlank() } ?: "Lampiran"
            } else null

            val voiceDuration = if (isVoice) {
                val durationMatch = VOICE_DURATION_REGEX.find(body)
                durationMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 5
            } else null

            val delayInfo = DelayInformationManager.getDelayInformation(message)
                ?: org.jivesoftware.smackx.delay.packet.DelayInformation.from(message)
            val timestamp = delayInfo?.stamp?.time ?: System.currentTimeMillis()

            val rawStanzaId = message.stanzaId?.trim()?.ifBlank { null }
            val stanzaId = rawStanzaId ?: "${roomJid}_${timestamp}_${senderNickname.hashCode()}_${body.hashCode()}"
            val serverMsgId = try {
                org.jivesoftware.smackx.sid.element.StanzaIdElement.getStanzaId(message)?.id?.trim()?.ifBlank { null }
            } catch (_: Throwable) {
                null
            }

            // XEP-0308: Last Message Correction (<replace xmlns='urn:xmpp:message-correct:0' id='...'/>)
            val replaceTargetId = extractReplaceId(message)
            if (!replaceTargetId.isNullOrBlank() && !isOmemoDecryptPlaceholder && !hasOpenPgp && onMessageCorrection != null) {
                onMessageCorrection.invoke(
                    roomJid,
                    senderNickname,
                    resolvedSenderJid,
                    replaceTargetId,
                    body,
                    timestamp
                )
                return
            }

            val xmppMessage = XmppMessage(
                id = stanzaId,
                roomJid = roomJid,
                senderJid = resolvedSenderJid,
                senderNickname = senderNickname,
                body = body,
                timestamp = timestamp,
                isMine = isMine,
                messageType = messageType,
                status = DeliveryStatus.DELIVERED,
                recipientNickname = if (isWhisper) myNickname else null,
                replyToMessageId = parsedReply.replyToMessageId,
                replyToSender = parsedReply.replyToSender,
                replyToText = parsedReply.replyToText,
                fileUrl = fileUrl,
                fileMimeType = when {
                    isImage -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferImageMimeType(it) } ?: "image/*"
                    isVoice -> "audio/mp4"
                    isFile -> fileUrl?.let { com.ndregil.inchat.util.MediaUrlUtils.inferFileMimeType(it) } ?: "application/octet-stream"
                    else -> null
                },
                fileName = inferredFileName,
                voiceDurationSeconds = voiceDuration,
                isHistory = delayInfo != null,
                serverMsgId = serverMsgId,
                stanzaId = rawStanzaId
            )

            onMessageProcessed(xmppMessage)

        } catch (e: Exception) {
            Log.e(TAG, "Error processing incoming MUC message stanza in room $roomJid: ${e.message}", e)
        }
    }

    companion object {
        private const val TAG = "MucMessageListener"
        const val NS_MESSAGE_CORRECT = "urn:xmpp:message-correct:0"
        private val OOB_REGEX = Regex("""<x[^>]*xmlns=['"]jabber:x:oob['"][^>]*>\s*<url>([^<]+)</url>""", RegexOption.IGNORE_CASE)
        private val REPLACE_ID_REGEX = Regex("""\bid=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
        private val VOICE_DURATION_REGEX = Regex("\\((\\d+)d\\)")

        fun extractReplaceId(message: Message): String? {
            val ext = message.getExtensionElement("replace", NS_MESSAGE_CORRECT) ?: return null
            val xml = try {
                ext.toXML(org.jivesoftware.smack.packet.XmlEnvironment.EMPTY).toString()
            } catch (_: Throwable) {
                ""
            }
            return REPLACE_ID_REGEX.find(xml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        }
    }
}

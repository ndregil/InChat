package com.ndregil.inchat.core

/**
 * XEP-0245: The /me Command helper.
 * Detects and formats IRC-style "/me <action>" third-person action messages
 * while preserving the raw "/me ..." body on the wire.
 */
object Xep0245SlashMeHelper {
    private const val PREFIX = "/me "

    fun isSlashMeCommand(body: String?): Boolean {
        if (body.isNullOrEmpty()) return false
        val trimmedStart = body.trimStart()
        return trimmedStart.startsWith(PREFIX) && trimmedStart.length > PREFIX.length
    }

    fun extractActionText(body: String?): String {
        if (!isSlashMeCommand(body)) return body.orEmpty()
        return body!!.trimStart().removePrefix(PREFIX).trimStart()
    }

    fun formatDisplayAction(senderNickname: String, body: String?): String {
        if (!isSlashMeCommand(body)) return body.orEmpty()
        val cleanNick = senderNickname.trim().ifBlank { "User" }
        val action = extractActionText(body)
        return "* $cleanNick $action"
    }

    fun formatPreviewText(senderNickname: String, body: String?): String {
        return formatDisplayAction(senderNickname, body)
    }
}

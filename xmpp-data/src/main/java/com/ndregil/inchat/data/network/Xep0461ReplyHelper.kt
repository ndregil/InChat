package com.ndregil.inchat.data.network

import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.StandardExtensionElement
import org.jivesoftware.smack.packet.XmlEnvironment

/**
 * Helper for XEP-0461 (Message Replies) and XEP-0428 (Fallback Indication).
 */
object Xep0461ReplyHelper {
    const val NS_REPLY = "urn:xmpp:reply:0"
    const val NS_FALLBACK = "urn:xmpp:fallback:0"

    private val ATTR_ID_REGEX = Regex("""\bid=['"]([^'"]+)['"]""")
    private val ATTR_TO_REGEX = Regex("""\bto=['"]([^'"]+)['"]""")
    private val ATTR_FOR_REGEX = Regex("""\bfor=['"]([^'"]+)['"]""")
    private val BODY_RANGE_REGEX = Regex("""<body\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val ATTR_START_REGEX = Regex("""\bstart=['"](\d+)['"]""")
    private val ATTR_END_REGEX = Regex("""\bend=['"](\d+)['"]""")

    data class BuiltReplyWire(
        val wireBody: String,
        val fallbackEndCodePoints: Int?
    )

    data class ParsedReply(
        val replyToMessageId: String?,
        val replyToTargetJid: String?,
        val replyToSender: String?,
        val replyToText: String?,
        val cleanBody: String
    )

    fun buildReplyWireBody(
        cleanBody: String,
        replyToMessageId: String?,
        replyToSender: String?,
        replyToText: String?,
        useMentionFallback: Boolean = false
    ): BuiltReplyWire {
        if (replyToMessageId.isNullOrBlank()) {
            return BuiltReplyWire(wireBody = cleanBody, fallbackEndCodePoints = null)
        }
        val cleanSender = replyToSender?.replace('\n', ' ')?.replace('\r', ' ')?.trim().orEmpty()
        val cleanSnippet = replyToText?.replace('\n', ' ')?.replace('\r', ' ')?.trim()?.take(120).orEmpty()
        val quotePrefix = if (useMentionFallback) {
            val mentionNick = cleanSender.removePrefix("@").trim()
            when {
                mentionNick.isNotBlank() && cleanSnippet.isNotBlank() -> "@$mentionNick $cleanSnippet\n"
                mentionNick.isNotBlank() -> "@$mentionNick\n"
                cleanSnippet.isNotBlank() -> "> $cleanSnippet\n"
                else -> ""
            }
        } else {
            when {
                cleanSender.isNotBlank() && cleanSnippet.isNotBlank() -> "> $cleanSender: $cleanSnippet\n"
                cleanSnippet.isNotBlank() -> "> $cleanSnippet\n"
                cleanSender.isNotBlank() -> "> $cleanSender\n"
                else -> ""
            }
        }
        if (quotePrefix.isEmpty()) {
            return BuiltReplyWire(wireBody = cleanBody, fallbackEndCodePoints = null)
        }
        val endCp = quotePrefix.codePointCount(0, quotePrefix.length)
        return BuiltReplyWire(
            wireBody = quotePrefix + cleanBody,
            fallbackEndCodePoints = endCp.takeIf { it > 0 }
        )
    }

    fun attachReplyExtensions(
        message: Message,
        replyToMessageId: String?,
        replyToTargetJid: String?,
        fallbackEndCodePoints: Int?
    ) {
        val cleanReplyId = replyToMessageId?.trim()?.takeIf { it.isNotBlank() } ?: return
        val replyBuilder = StandardExtensionElement.builder("reply", NS_REPLY)
            .addAttribute("id", cleanReplyId)
        val cleanTo = replyToTargetJid?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTo != null) {
            replyBuilder.addAttribute("to", cleanTo)
        }
        message.addExtension(replyBuilder.build())

        if (fallbackEndCodePoints != null && fallbackEndCodePoints > 0) {
            val bodyRange = StandardExtensionElement.builder("body", NS_FALLBACK)
                .addAttribute("start", "0")
                .addAttribute("end", fallbackEndCodePoints.toString())
                .build()
            val fallbackEl = StandardExtensionElement.builder("fallback", NS_FALLBACK)
                .addAttribute("for", NS_REPLY)
                .addElement(bodyRange)
                .build()
            message.addExtension(fallbackEl)
        }
    }

    fun parseReplyFromMessage(message: Message, rawBody: String): ParsedReply {
        var replyId: String? = null
        var replyTo: String? = null
        var fallbackStart: Int? = null
        var fallbackEnd: Int? = null

        try {
            message.extensions.forEach { ext ->
                if (ext.elementName == "reply" && ext.namespace == NS_REPLY) {
                    if (ext is StandardExtensionElement) {
                        replyId = ext.getAttributeValue("id")?.trim()?.takeIf { it.isNotBlank() } ?: replyId
                        replyTo = ext.getAttributeValue("to")?.trim()?.takeIf { it.isNotBlank() } ?: replyTo
                    } else {
                        val xml = ext.toXML(null as XmlEnvironment?).toString()
                        replyId = ATTR_ID_REGEX.find(xml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() } ?: replyId
                        replyTo = ATTR_TO_REGEX.find(xml)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() } ?: replyTo
                    }
                } else if (ext.elementName == "fallback" && ext.namespace == NS_FALLBACK) {
                    if (ext is StandardExtensionElement) {
                        val forNs = ext.getAttributeValue("for")?.trim()
                        if (forNs.isNullOrBlank() || forNs == NS_REPLY) {
                            val bodyEl = ext.getFirstElement("body", NS_FALLBACK) ?: ext.getFirstElement("body")
                            if (bodyEl != null) {
                                fallbackStart = bodyEl.getAttributeValue("start")?.toIntOrNull() ?: 0
                                fallbackEnd = bodyEl.getAttributeValue("end")?.toIntOrNull()
                            }
                        }
                    } else {
                        val xml = ext.toXML(null as XmlEnvironment?).toString()
                        val forNs = ATTR_FOR_REGEX.find(xml)?.groupValues?.getOrNull(1)?.trim()
                        if (forNs.isNullOrBlank() || forNs == NS_REPLY) {
                            val bodyTag = BODY_RANGE_REGEX.find(xml)?.value
                            if (bodyTag != null) {
                                fallbackStart = ATTR_START_REGEX.find(bodyTag)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                                fallbackEnd = ATTR_END_REGEX.find(bodyTag)?.groupValues?.getOrNull(1)?.toIntOrNull()
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        if (replyId.isNullOrBlank()) {
            val legacyMatch = Regex("""^@([^\s(]+)\s*\([^)]+\)\s*"([^"]*)"\s*\n*([\s\S]*)""").find(rawBody)
            if (legacyMatch != null) {
                val qSender = legacyMatch.groupValues[1].trim()
                val qText = legacyMatch.groupValues[2].trim()
                val rem = legacyMatch.groupValues[3].trimStart('\r', '\n')
                if (rem.isNotBlank()) {
                    return ParsedReply(
                        replyToMessageId = "legacy_quote",
                        replyToTargetJid = null,
                        replyToSender = qSender,
                        replyToText = qText,
                        cleanBody = rem
                    )
                }
            }
            return ParsedReply(
                replyToMessageId = null,
                replyToTargetJid = null,
                replyToSender = null,
                replyToText = null,
                cleanBody = rawBody
            )
        }

        var cleanBody = rawBody
        var quotedSender: String? = null
        var quotedText: String? = null

        val startCp = fallbackStart ?: 0
        val endCp = fallbackEnd
        if (endCp != null && endCp > startCp && rawBody.isNotEmpty()) {
            val totalCp = rawBody.codePointCount(0, rawBody.length)
            val safeStart = startCp.coerceIn(0, totalCp)
            val safeEnd = endCp.coerceIn(safeStart, totalCp)
            if (safeEnd > safeStart) {
                val startIdx = rawBody.offsetByCodePoints(0, safeStart)
                val endIdx = rawBody.offsetByCodePoints(0, safeEnd)
                val removed = rawBody.substring(startIdx, endIdx)
                val remaining = rawBody.removeRange(startIdx, endIdx)
                // Only trim leading newlines introduced right after the stripped fallback quote
                cleanBody = remaining.trimStart('\r', '\n')

                val isGreaterThanQuote = removed.trimStart().startsWith(">")
                val quoteLines = removed.lines()
                    .map { it.trimStart().removePrefix(">").trim() }
                    .filter { it.isNotBlank() }
                if (quoteLines.isNotEmpty()) {
                    val firstLine = quoteLines.first()
                    if (!isGreaterThanQuote && firstLine.startsWith("@")) {
                        val afterAt = firstLine.substring(1)
                        val spaceIdx = afterAt.indexOfFirst { it.isWhitespace() }
                        if (spaceIdx > 0) {
                            quotedSender = afterAt.substring(0, spaceIdx).trim().takeIf { it.isNotBlank() }
                            val restFirst = afterAt.substring(spaceIdx + 1).trim()
                            val extraLines = quoteLines.drop(1).joinToString(" ").trim()
                            quotedText = listOf(restFirst, extraLines)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                                .takeIf { it.isNotBlank() }
                        } else {
                            quotedSender = afterAt.trim().takeIf { it.isNotBlank() }
                            quotedText = quoteLines.drop(1).joinToString(" ").trim().takeIf { it.isNotBlank() }
                        }
                    } else {
                        val colonIdx = firstLine.indexOf(':')
                        if (colonIdx in 1..64) {
                            quotedSender = firstLine.substring(0, colonIdx).trim().takeIf { it.isNotBlank() }
                            val restFirst = firstLine.substring(colonIdx + 1).trim()
                            val extraLines = quoteLines.drop(1).joinToString(" ").trim()
                            quotedText = listOf(restFirst, extraLines)
                                .filter { it.isNotBlank() }
                                .joinToString(" ")
                                .takeIf { it.isNotBlank() }
                        } else {
                            quotedText = quoteLines.joinToString(" ").trim().takeIf { it.isNotBlank() }
                        }
                    }
                }
            }
        } else if (rawBody.isNotEmpty()) {
            val legacyMatch = Regex("""^@([^\s(]+)\s*\([^)]+\)\s*"([^"]*)"\s*\n*([\s\S]*)""").find(rawBody)
            if (legacyMatch != null) {
                quotedSender = legacyMatch.groupValues[1].trim().takeIf { it.isNotBlank() }
                quotedText = legacyMatch.groupValues[2].trim().takeIf { it.isNotBlank() }
                val rem = legacyMatch.groupValues[3].trimStart('\r', '\n')
                if (rem.isNotBlank()) {
                    cleanBody = rem
                }
            } else if (rawBody.trimStart().startsWith(">")) {
                val quoteLinesRegex = Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+""")
                val match = quoteLinesRegex.find(rawBody)
                if (match != null) {
                    val removed = match.value
                    val rem = rawBody.removeRange(match.range).trimStart('\r', '\n')
                    if (rem.isNotBlank()) {
                        cleanBody = rem
                        val firstLine = removed.lines().firstOrNull { it.trimStart().startsWith(">") }
                            ?.removePrefix(">")?.trim().orEmpty()
                        val colonIdx = firstLine.indexOf(':')
                        if (colonIdx in 1..64) {
                            quotedSender = firstLine.substring(0, colonIdx).trim().takeIf { it.isNotBlank() }
                            quotedText = firstLine.substring(colonIdx + 1).trim().takeIf { it.isNotBlank() }
                        } else {
                            quotedText = firstLine.takeIf { it.isNotBlank() }
                        }
                    }
                }
            }
        }

        // Secondary cleanup: strip any residual legacy quote or markdown quote prefix from cleanBody
        val residualLegacy = Regex("""^@[^\s(]+\s*\([^)]+\)\s*"[^"]*"\s*\n*""").find(cleanBody)
        if (residualLegacy != null) {
            val rem = cleanBody.removeRange(residualLegacy.range).trimStart('\r', '\n')
            if (rem.isNotBlank()) {
                cleanBody = rem
            }
        }
        val residualQuoteLines = Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+""").find(cleanBody)
        if (residualQuoteLines != null) {
            val rem = cleanBody.removeRange(residualQuoteLines.range).trimStart('\r', '\n')
            if (rem.isNotBlank()) {
                cleanBody = rem
            }
        }

        return ParsedReply(
            replyToMessageId = replyId,
            replyToTargetJid = replyTo,
            replyToSender = quotedSender,
            replyToText = quotedText,
            cleanBody = cleanBody
        )
    }
}

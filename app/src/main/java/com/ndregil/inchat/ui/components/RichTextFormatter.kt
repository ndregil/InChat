package com.ndregil.inchat.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.ndregil.inchat.util.MediaUrlUtils

private val RICH_MENTION_REGEX = Regex("""(?<!\S)@([A-Za-z0-9._-]+)""")

private val HTML_OPEN_TAG_REGEX = Regex(
    """^<(b|strong|i|em|u|ins|s|strike|del|blockquote|p|h[1-6]|ul|ol|li|font|span)(\s+[^>]*)?>""",
    RegexOption.IGNORE_CASE
)

private val HTML_BR_REGEX = Regex("""^<br\s*/?>""", RegexOption.IGNORE_CASE)

private val HTML_CODE_OR_PRE_OPEN_REGEX = Regex(
    """^<(pre|code)(\s+[^>]*)?>""",
    RegexOption.IGNORE_CASE
)

private val HTML_ANCHOR_OPEN_REGEX = Regex(
    """^<a\s+[^>]*href\s*=\s*(?:"([^"]*)"|'([^']*)')[^>]*>""",
    RegexOption.IGNORE_CASE
)

private val HTML_COLOR_ATTR_REGEX = Regex(
    """color\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
    RegexOption.IGNORE_CASE
)

private val HTML_STYLE_ATTR_REGEX = Regex(
    """style\s*=\s*(?:"([^"]*)"|'([^']*)')""",
    RegexOption.IGNORE_CASE
)

private val FENCE_LANGUAGE_REGEX = Regex("""^[a-zA-Z0-9_+-]{1,20}$""")

private data class ParsedStyleSpan(
    val start: Int,
    val endExclusive: Int,
    val style: SpanStyle
)

private data class ParsedLinkSpan(
    val start: Int,
    val endExclusive: Int,
    val url: String
)

private data class RichParseResult(
    val displayText: String,
    val styleSpans: List<ParsedStyleSpan>,
    val linkSpans: List<ParsedLinkSpan>,
    val protectedRanges: List<IntRange>,
    val blockRanges: List<IntRange>,
    val underlineRanges: List<IntRange>,
    val lineThroughRanges: List<IntRange>
)

private fun parseWhatsAppAndHtmlToRichResult(
    text: String,
    textColor: Color
): RichParseResult {
    val out = StringBuilder(text.length)
    val styleSpans = mutableListOf<ParsedStyleSpan>()
    val linkSpans = mutableListOf<ParsedLinkSpan>()
    val protectedRanges = mutableListOf<IntRange>()
    val blockRanges = mutableListOf<IntRange>()
    val underlineRanges = mutableListOf<IntRange>()
    val lineThroughRanges = mutableListOf<IntRange>()

    val codeBgColor = textColor.copy(alpha = 0.12f)
    val rawUrlRanges = MediaUrlUtils.extractUrlMatches(text).map { it.range }

    fun findUrlStartingAt(pos: Int): IntRange? =
        rawUrlRanges.firstOrNull { it.first == pos }

    fun isInsideRawUrl(pos: Int): Boolean =
        rawUrlRanges.any { pos in it }

    fun decodeBasicHtmlEntities(raw: String): String {
        if (!raw.contains('&')) return raw
        return raw
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
    }

    fun findClosingTag(tagName: String, fromIndex: Int, endLimit: Int): Pair<Int, Int>? {
        val openPattern = Regex("""<$tagName(?:\s+[^>]*)?>""", RegexOption.IGNORE_CASE)
        val closePattern = Regex("""</$tagName\s*>""", RegexOption.IGNORE_CASE)
        var depth = 1
        var cursor = fromIndex
        while (cursor < endLimit) {
            val nextOpen = openPattern.find(text, cursor)?.takeIf { it.range.last < endLimit }
            val nextClose = closePattern.find(text, cursor)?.takeIf { it.range.last < endLimit }
                ?: return null
            if (nextOpen != null && nextOpen.range.first < nextClose.range.first) {
                depth++
                cursor = nextOpen.range.last + 1
            } else {
                depth--
                if (depth == 0) {
                    return nextClose.range.first to (nextClose.range.last + 1)
                }
                cursor = nextClose.range.last + 1
            }
        }
        return null
    }

    fun parseHtmlColor(rawColor: String?): Color? {
        val cleaned = rawColor?.trim()?.lowercase() ?: return null
        return when (cleaned) {
            "red" -> Color(0xFFEF4444)
            "blue" -> Color(0xFF3B82F6)
            "green" -> Color(0xFF22C55E)
            "orange" -> Color(0xFFF97316)
            "purple" -> Color(0xFFA855F7)
            "pink" -> Color(0xFFEC4899)
            "yellow" -> Color(0xFFEAB308)
            "cyan" -> Color(0xFF06B6D4)
            "teal" -> Color(0xFF14B8A6)
            "gray", "grey" -> Color(0xFF9CA3AF)
            "black" -> Color.Black
            "white" -> Color.White
            else -> {
                if (cleaned.startsWith("#")) {
                    try {
                        Color(android.graphics.Color.parseColor(cleaned))
                    } catch (_: Exception) {
                        null
                    }
                } else null
            }
        }
    }

    fun parseSpanInlineCss(attrs: String): SpanStyle? {
        val styleMatch = HTML_STYLE_ATTR_REGEX.find(attrs) ?: return null
        val css = styleMatch.groupValues[1].ifEmpty { styleMatch.groupValues[2] }
        var color: Color = Color.Unspecified
        var fontWeight: FontWeight? = null
        var fontStyle: FontStyle? = null
        var underline = false
        var lineThrough = false

        css.split(";").forEach { decl ->
            val parts = decl.split(":", limit = 2)
            if (parts.size == 2) {
                val prop = parts[0].trim().lowercase()
                val value = parts[1].trim().lowercase()
                when (prop) {
                    "color" -> parseHtmlColor(value)?.let { color = it }
                    "font-weight" -> if (value == "bold" || (value.toIntOrNull() ?: 0) >= 600) {
                        fontWeight = FontWeight.Bold
                    }
                    "font-style" -> if (value == "italic" || value == "oblique") {
                        fontStyle = FontStyle.Italic
                    }
                    "text-decoration", "text-decoration-line" -> {
                        if (value.contains("underline")) underline = true
                        if (value.contains("line-through")) lineThrough = true
                    }
                }
            }
        }
        val decoration = when {
            underline && lineThrough -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
            underline -> TextDecoration.Underline
            lineThrough -> TextDecoration.LineThrough
            else -> null
        }
        if (color == Color.Unspecified && fontWeight == null && fontStyle == null && decoration == null) {
            return null
        }
        return SpanStyle(
            color = color,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            textDecoration = decoration
        )
    }

    fun findClosingWhatsAppMarker(marker: Char, fromIdx: Int, endLimit: Int): Int? {
        var j = fromIdx
        while (j < endLimit) {
            val ch = text[j]
            if (ch == '\n') return null
            val urlAtJ = findUrlStartingAt(j)
            if (urlAtJ != null) {
                j = urlAtJ.last + 1
                continue
            }
            if (ch == marker) {
                val prevNotSpace = !text[j - 1].isWhitespace()
                val afterOk = (j + 1 >= text.length) || !text[j + 1].isLetterOrDigit()
                if (prevNotSpace && afterOk && !isInsideRawUrl(j)) {
                    return j
                }
            }
            j++
        }
        return null
    }

    fun parseRange(startIdx: Int, endIdx: Int, allowUrlSkipping: Boolean) {
        var i = startIdx
        while (i < endIdx) {
            // 1. Triple-backtick fenced code block (``` ... ```)
            if (text.startsWith("```", i) && i + 3 < endIdx) {
                val closeIdx = text.indexOf("```", i + 3)
                if (closeIdx in (i + 3) until endIdx) {
                    var codeBody = text.substring(i + 3, closeIdx)
                    val firstNewline = codeBody.indexOf('\n')
                    if (firstNewline >= 0) {
                        val header = codeBody.substring(0, firstNewline).trim()
                        if (header.isEmpty() || FENCE_LANGUAGE_REGEX.matches(header)) {
                            codeBody = codeBody.substring(firstNewline + 1)
                        }
                    }
                    codeBody = codeBody.trimEnd('\n', '\r')
                    if (codeBody.isNotEmpty()) {
                        val spanStart = out.length
                        out.append(codeBody)
                        val spanEnd = out.length
                        styleSpans.add(
                            ParsedStyleSpan(
                                spanStart,
                                spanEnd,
                                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBgColor)
                            )
                        )
                        protectedRanges.add(spanStart until spanEnd)
                        blockRanges.add(spanStart until spanEnd)
                        i = closeIdx + 3
                        continue
                    }
                }
            }

            // 2. Safe HTML tags
            if (text[i] == '<') {
                // <br> / <br/>
                val brMatch = HTML_BR_REGEX.find(text.substring(i, endIdx))
                if (brMatch != null) {
                    out.append('\n')
                    i += brMatch.value.length
                    continue
                }

                // <pre>...</pre> or <code>...</code>
                val codeOpenMatch = HTML_CODE_OR_PRE_OPEN_REGEX.find(text.substring(i, endIdx))
                if (codeOpenMatch != null) {
                    val tagName = codeOpenMatch.groupValues[1].lowercase()
                    val contentStart = i + codeOpenMatch.value.length
                    val closing = findClosingTag(tagName, contentStart, endIdx)
                    if (closing != null) {
                        val (closeStart, closeEnd) = closing
                        var codeContent = decodeBasicHtmlEntities(text.substring(contentStart, closeStart))
                        if (tagName == "pre") {
                            codeContent = codeContent.trim('\r', '\n')
                            if (out.isNotEmpty() && !out.endsWith('\n')) out.append('\n')
                        }
                        if (codeContent.isNotEmpty()) {
                            val spanStart = out.length
                            out.append(codeContent)
                            val spanEnd = out.length
                            styleSpans.add(
                                ParsedStyleSpan(
                                    spanStart,
                                    spanEnd,
                                    SpanStyle(fontFamily = FontFamily.Monospace, background = codeBgColor)
                                )
                            )
                            protectedRanges.add(spanStart until spanEnd)
                            if (tagName == "pre") {
                                blockRanges.add(spanStart until spanEnd)
                            }
                        }
                        if (tagName == "pre" && closeEnd < endIdx && out.isNotEmpty() && !out.endsWith('\n')) {
                            out.append('\n')
                        }
                        i = closeEnd
                        continue
                    }
                }

                // <a href="...">...</a>
                val anchorMatch = HTML_ANCHOR_OPEN_REGEX.find(text.substring(i, endIdx))
                if (anchorMatch != null) {
                    val rawHref = anchorMatch.groupValues[1].ifEmpty { anchorMatch.groupValues[2] }.trim()
                    val contentStart = i + anchorMatch.value.length
                    val closing = findClosingTag("a", contentStart, endIdx)
                    if (closing != null && rawHref.isNotBlank()) {
                        val (closeStart, closeEnd) = closing
                        val lowerHref = rawHref.lowercase()
                        val safeHref = when {
                            lowerHref.startsWith("http://") ||
                                lowerHref.startsWith("https://") ||
                                lowerHref.startsWith("mailto:") ||
                                lowerHref.startsWith("xmpp:") -> rawHref
                            !lowerHref.contains(":") && rawHref.contains(".") -> MediaUrlUtils.normalizeUrl(rawHref)
                            else -> null
                        }
                        if (safeHref != null) {
                            val spanStart = out.length
                            parseRange(contentStart, closeStart, allowUrlSkipping = false)
                            val spanEnd = out.length
                            if (spanEnd > spanStart) {
                                linkSpans.add(ParsedLinkSpan(spanStart, spanEnd, safeHref))
                            }
                            i = closeEnd
                            continue
                        }
                    }
                }

                // Other safe HTML formatting tags
                val openTagMatch = HTML_OPEN_TAG_REGEX.find(text.substring(i, endIdx))
                if (openTagMatch != null) {
                    val tagName = openTagMatch.groupValues[1].lowercase()
                    val attrs = openTagMatch.groupValues[2]
                    val contentStart = i + openTagMatch.value.length
                    val closing = findClosingTag(tagName, contentStart, endIdx)
                    if (closing != null) {
                        val (closeStart, closeEnd) = closing
                        val isBlockTag = tagName in setOf("p", "blockquote", "ul", "ol", "li") ||
                            (tagName.length == 2 && tagName[0] == 'h' && tagName[1] in '1'..'6')
                        if (isBlockTag && out.isNotEmpty() && !out.endsWith('\n')) {
                            out.append('\n')
                        }
                        if (tagName == "li") {
                            out.append("• ")
                        }
                        val spanStart = out.length
                        parseRange(contentStart, closeStart, allowUrlSkipping = true)
                        val spanEnd = out.length
                        if (spanEnd > spanStart) {
                            when (tagName) {
                                "b", "strong" -> styleSpans.add(
                                    ParsedStyleSpan(spanStart, spanEnd, SpanStyle(fontWeight = FontWeight.Bold))
                                )
                                "i", "em" -> styleSpans.add(
                                    ParsedStyleSpan(spanStart, spanEnd, SpanStyle(fontStyle = FontStyle.Italic))
                                )
                                "u", "ins" -> underlineRanges.add(spanStart until spanEnd)
                                "s", "strike", "del" -> lineThroughRanges.add(spanStart until spanEnd)
                                "blockquote" -> styleSpans.add(
                                    ParsedStyleSpan(
                                        spanStart,
                                        spanEnd,
                                        SpanStyle(fontStyle = FontStyle.Italic, color = textColor.copy(alpha = 0.8f))
                                    )
                                )
                                "h1", "h2", "h3", "h4", "h5", "h6" -> styleSpans.add(
                                    ParsedStyleSpan(spanStart, spanEnd, SpanStyle(fontWeight = FontWeight.Bold))
                                )
                                "font" -> {
                                    val cMatch = HTML_COLOR_ATTR_REGEX.find(attrs)
                                    val cVal = cMatch?.let {
                                        it.groupValues[1].ifEmpty { it.groupValues[2].ifEmpty { it.groupValues[3] } }
                                    }
                                    parseHtmlColor(cVal)?.let { parsed ->
                                        styleSpans.add(ParsedStyleSpan(spanStart, spanEnd, SpanStyle(color = parsed)))
                                    }
                                }
                                "span" -> {
                                    parseSpanInlineCss(attrs)?.let { spanStyle ->
                                        if (spanStyle.textDecoration == TextDecoration.Underline) {
                                            underlineRanges.add(spanStart until spanEnd)
                                        } else if (spanStyle.textDecoration == TextDecoration.LineThrough) {
                                            lineThroughRanges.add(spanStart until spanEnd)
                                        } else if (spanStyle.textDecoration != null) {
                                            underlineRanges.add(spanStart until spanEnd)
                                            lineThroughRanges.add(spanStart until spanEnd)
                                        }
                                        val withoutDeco = spanStyle.copy(textDecoration = null)
                                        if (withoutDeco != SpanStyle()) {
                                            styleSpans.add(ParsedStyleSpan(spanStart, spanEnd, withoutDeco))
                                        }
                                    }
                                }
                            }
                        }
                        if (isBlockTag && closeEnd < endIdx && out.isNotEmpty() && !out.endsWith('\n')) {
                            out.append('\n')
                        }
                        i = closeEnd
                        continue
                    }
                }
            }

            // 3. Skip raw URLs intact so underscores/asterisks/tildes in URLs never trigger formatting
            if (allowUrlSkipping) {
                val urlAtI = findUrlStartingAt(i)
                if (urlAtI != null && urlAtI.last < endIdx) {
                    out.append(text, urlAtI.first, urlAtI.last + 1)
                    i = urlAtI.last + 1
                    continue
                }
            }

            // 4. Inline code (`...`)
            if (text[i] == '`' && !text.startsWith("```", i)) {
                val nextTick = text.indexOf('`', i + 1)
                if (nextTick in (i + 1) until endIdx) {
                    val newlineBetween = text.indexOf('\n', i + 1)
                    if (newlineBetween == -1 || newlineBetween > nextTick) {
                        val codeInner = text.substring(i + 1, nextTick)
                        if (codeInner.isNotBlank()) {
                            val spanStart = out.length
                            out.append(codeInner)
                            val spanEnd = out.length
                            styleSpans.add(
                                ParsedStyleSpan(
                                    spanStart,
                                    spanEnd,
                                    SpanStyle(fontFamily = FontFamily.Monospace, background = codeBgColor)
                                )
                            )
                            protectedRanges.add(spanStart until spanEnd)
                            i = nextTick + 1
                            continue
                        }
                    }
                }
            }

            // 5. WhatsApp-style markers: *bold*, _italic_, ~strikethrough~
            val ch = text[i]
            if (ch == '*' || ch == '_' || ch == '~') {
                val prevOk = (i == 0) || !text[i - 1].isLetterOrDigit()
                val nextChar = if (i + 1 < endIdx) text[i + 1] else null
                val nextOk = nextChar != null && !nextChar.isWhitespace() && nextChar != ch
                if (prevOk && nextOk) {
                    val closeIdx = findClosingWhatsAppMarker(ch, i + 1, endIdx)
                    if (closeIdx != null && closeIdx > i + 1) {
                        val spanStart = out.length
                        parseRange(i + 1, closeIdx, allowUrlSkipping = allowUrlSkipping)
                        val spanEnd = out.length
                        if (spanEnd > spanStart) {
                            when (ch) {
                                '*' -> styleSpans.add(
                                    ParsedStyleSpan(spanStart, spanEnd, SpanStyle(fontWeight = FontWeight.Bold))
                                )
                                '_' -> styleSpans.add(
                                    ParsedStyleSpan(spanStart, spanEnd, SpanStyle(fontStyle = FontStyle.Italic))
                                )
                                '~' -> lineThroughRanges.add(spanStart until spanEnd)
                            }
                        }
                        i = closeIdx + 1
                        continue
                    }
                }
            }

            out.append(ch)
            i++
        }
    }

    parseRange(0, text.length, allowUrlSkipping = true)

    return RichParseResult(
        displayText = out.toString(),
        styleSpans = styleSpans,
        linkSpans = linkSpans,
        protectedRanges = protectedRanges,
        blockRanges = blockRanges,
        underlineRanges = underlineRanges,
        lineThroughRanges = lineThroughRanges
    )
}

fun buildFormattedRichAnnotatedText(
    text: String,
    linkColor: Color,
    textColor: Color,
    accentColor: Color = linkColor,
    myNickname: String = "",
    enableMentions: Boolean = false,
    enableQuotes: Boolean = false,
    onUrlClick: (String) -> Unit,
    onMentionClick: ((String) -> Unit)? = null
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")

    val parsed = parseWhatsAppAndHtmlToRichResult(text = text, textColor = textColor)
    val display = parsed.displayText

    fun overlaps(range: IntRange, others: List<IntRange>): Boolean =
        others.any { range.first <= it.last && it.first <= range.last }

    val htmlLinkRanges = parsed.linkSpans.mapNotNull {
        if (it.start < it.endExclusive) it.start until it.endExclusive else null
    }

    val urlMatches = MediaUrlUtils.extractUrlMatches(display).filter { match ->
        !overlaps(match.range, parsed.protectedRanges) && !overlaps(match.range, htmlLinkRanges)
    }

    val urlRanges = urlMatches.map { it.range } + htmlLinkRanges
    val mentionMatches = if (enableMentions) {
        RICH_MENTION_REGEX.findAll(display).mapNotNull { m ->
            val cleaned = MediaUrlUtils.trimTrailingUrlPunctuation(m.value)
            val nick = cleaned.removePrefix("@")
            if (nick.isBlank()) return@mapNotNull null
            val range = m.range.first until (m.range.first + cleaned.length)
            if (overlaps(range, parsed.protectedRanges) || overlaps(range, urlRanges)) return@mapNotNull null
            Triple(nick, cleaned, range)
        }.toList()
    } else {
        emptyList()
    }

    return buildAnnotatedString {
        append(display)

        // Apply line-level > quote styling outside code blocks
        if (enableQuotes && display.contains(">")) {
            var lineStart = 0
            while (lineStart <= display.length) {
                val nlIdx = display.indexOf('\n', lineStart)
                val lineEnd = if (nlIdx == -1) display.length else nlIdx
                if (lineEnd > lineStart) {
                    val line = display.substring(lineStart, lineEnd)
                    val lineRange = lineStart until lineEnd
                    if (line.trimStart().startsWith(">") && !overlaps(lineRange, parsed.blockRanges)) {
                        addStyle(
                            SpanStyle(
                                fontStyle = FontStyle.Italic,
                                color = textColor.copy(alpha = 0.8f)
                            ),
                            lineStart,
                            lineEnd
                        )
                    }
                }
                if (nlIdx == -1) break
                lineStart = nlIdx + 1
            }
        }

        // Apply base rich spans (bold, italic, monospace, color)
        parsed.styleSpans.forEach { span ->
            if (span.start < span.endExclusive && span.endExclusive <= display.length) {
                addStyle(span.style, span.start, span.endExclusive)
            }
        }

        // Combine underline & line-through decorations cleanly (including links)
        val allUnderlineRanges = parsed.underlineRanges + urlRanges
        val allLineThroughRanges = parsed.lineThroughRanges
        if (allUnderlineRanges.isNotEmpty() || allLineThroughRanges.isNotEmpty()) {
            val boundaries = buildSet {
                allUnderlineRanges.forEach { add(it.first); add(it.last + 1) }
                allLineThroughRanges.forEach { add(it.first); add(it.last + 1) }
            }.sorted()
            for (idx in 0 until boundaries.lastIndex) {
                val segStart = boundaries[idx]
                val segEnd = boundaries[idx + 1]
                if (segStart >= segEnd) continue
                val hasUnderline = allUnderlineRanges.any { segStart >= it.first && segEnd <= it.last + 1 }
                val hasStrike = allLineThroughRanges.any { segStart >= it.first && segEnd <= it.last + 1 }
                val deco = when {
                    hasUnderline && hasStrike -> TextDecoration.combine(
                        listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                    )
                    hasUnderline -> TextDecoration.Underline
                    hasStrike -> TextDecoration.LineThrough
                    else -> null
                }
                if (deco != null && segEnd <= display.length) {
                    addStyle(SpanStyle(textDecoration = deco), segStart, segEnd)
                }
            }
        }

        // HTML <a href="..."> links
        parsed.linkSpans.forEach { link ->
            if (link.start < link.endExclusive && link.endExclusive <= display.length) {
                addLink(
                    url = LinkAnnotation.Url(
                        url = link.url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium
                            )
                        ),
                        linkInteractionListener = LinkInteractionListener { clicked ->
                            val target = (clicked as? LinkAnnotation.Url)?.url ?: link.url
                            onUrlClick(target)
                        }
                    ),
                    start = link.start,
                    end = link.endExclusive
                )
            }
        }

        // Auto-detected URLs
        urlMatches.forEach { match ->
            addLink(
                url = LinkAnnotation.Url(
                    url = match.normalizedUrl,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium
                        )
                    ),
                    linkInteractionListener = LinkInteractionListener { clicked ->
                        val target = (clicked as? LinkAnnotation.Url)?.url ?: match.normalizedUrl
                        onUrlClick(target)
                    }
                ),
                start = match.range.first,
                end = match.range.last + 1
            )
        }

        // Clickable @mentions
        mentionMatches.forEach { (nick, _, range) ->
            val isMe = myNickname.isNotBlank() && nick.equals(myNickname, ignoreCase = true)
            val mentionColor = if (isMe) {
                if (textColor.luminance() > 0.5f) Color(0xFFFACC15) else Color(0xFFCA8A04)
            } else {
                accentColor
            }
            addLink(
                clickable = LinkAnnotation.Clickable(
                    tag = "MENTION:$nick",
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            fontWeight = FontWeight.Bold,
                            color = mentionColor,
                            background = if (isMe) mentionColor.copy(alpha = 0.15f) else Color.Unspecified
                        )
                    ),
                    linkInteractionListener = LinkInteractionListener {
                        onMentionClick?.invoke(nick)
                    }
                ),
                start = range.first,
                end = range.last + 1
            )
        }
    }
}

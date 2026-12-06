package com.ndregil.inchat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.ndregil.inchat.ui.components.buildFormattedRichAnnotatedText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextFormatterTest {

    @Test
    fun testWhatsAppFormattingBoldItalicStrikethroughCode() {
        val result = buildFormattedRichAnnotatedText(
            text = "*tebal* _miring_ ~coret~ `kode`",
            linkColor = Color.Blue,
            textColor = Color.Black,
            onUrlClick = {}
        )
        assertEquals("tebal miring coret kode", result.text)
        assertTrue(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold && result.text.substring(it.start, it.end) == "tebal" })
        assertTrue(result.spanStyles.any { it.item.fontStyle == FontStyle.Italic && result.text.substring(it.start, it.end) == "miring" })
        assertTrue(result.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough && result.text.substring(it.start, it.end) == "coret" })
        assertTrue(result.spanStyles.any { it.item.fontFamily == FontFamily.Monospace && result.text.substring(it.start, it.end) == "kode" })
    }

    @Test
    fun testCombinedWhatsAppFormatting() {
        val result = buildFormattedRichAnnotatedText(
            text = "*_tebal miring_*",
            linkColor = Color.Blue,
            textColor = Color.Black,
            onUrlClick = {}
        )
        assertEquals("tebal miring", result.text)
        assertTrue(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 12 })
        assertTrue(result.spanStyles.any { it.item.fontStyle == FontStyle.Italic && it.start == 0 && it.end == 12 })
    }

    @Test
    fun testHtmlFormattingAndHtmlCodeDisplay() {
        val result = buildFormattedRichAnnotatedText(
            text = "<b>tebal</b> <i>miring</i> <u>garis</u> <s>coret</s><br><a href=\"https://example.com\">Klik</a> <code>&lt;div&gt;Halo&lt;/div&gt;</code>",
            linkColor = Color.Blue,
            textColor = Color.Black,
            onUrlClick = {}
        )
        assertEquals("tebal miring garis coret\nKlik <div>Halo</div>", result.text)
        assertTrue(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold && result.text.substring(it.start, it.end) == "tebal" })
        assertTrue(result.spanStyles.any { it.item.fontStyle == FontStyle.Italic && result.text.substring(it.start, it.end) == "miring" })
        assertTrue(result.spanStyles.any { it.item.textDecoration == TextDecoration.Underline && result.text.substring(it.start, it.end) == "garis" })
        assertTrue(result.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough && result.text.substring(it.start, it.end) == "coret" })
        assertTrue(result.spanStyles.any { it.item.fontFamily == FontFamily.Monospace && result.text.substring(it.start, it.end) == "<div>Halo</div>" })

        val links = result.getLinkAnnotations(0, result.length)
        assertTrue(links.any { (it.item as? LinkAnnotation.Url)?.url == "https://example.com" && result.text.substring(it.start, it.end) == "Klik" })
    }

    @Test
    fun testFencedHtmlCodeBlockPreservesLiteralHtmlTags() {
        val result = buildFormattedRichAnnotatedText(
            text = "```html\n<div class=\"card\">*bukan tebal*</div>\n```",
            linkColor = Color.Blue,
            textColor = Color.Black,
            onUrlClick = {}
        )
        assertEquals("<div class=\"card\">*bukan tebal*</div>", result.text)
        assertTrue(result.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
        assertFalse(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }

    @Test
    fun testUrlsMentionsSnakeCaseAndMathAreNotCorrupted() {
        val result = buildFormattedRichAnnotatedText(
            text = "Halo @john_doe dan @jane_smith cek https://example.com/a_b_c*1~2 lalu hitung 2*3*4 <3",
            linkColor = Color.Blue,
            textColor = Color.Black,
            enableMentions = true,
            onUrlClick = {}
        )
        assertEquals(
            "Halo @john_doe dan @jane_smith cek https://example.com/a_b_c*1~2 lalu hitung 2*3*4 <3",
            result.text
        )
        assertFalse(result.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
        assertFalse(result.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        val links = result.getLinkAnnotations(0, result.length)
        assertTrue(links.any { (it.item as? LinkAnnotation.Url)?.url == "https://example.com/a_b_c*1~2" })
        assertTrue(links.any { (it.item as? LinkAnnotation.Clickable)?.tag == "MENTION:john_doe" })
        assertTrue(links.any { (it.item as? LinkAnnotation.Clickable)?.tag == "MENTION:jane_smith" })
    }
}

package com.ndregil.inchat.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FileMessageBubbleDisplayTest {

    @Test
    fun `hides standalone image url completely`() {
        val url = "https://jabber.ru/upload/16da1ff7e9b3f9ddf3514ae240e068ad589c6fdf/zb2rhfk5Zwuq8ckvdyMEWsok3B2UE41hScYq4XYWQSrg3Q9J4.jpg"
        val result = stripHiddenMediaUrlsForDisplay(
            body = url,
            primaryUrl = url,
            isImage = true,
            isVideo = false
        )
        assertEquals("", result)
    }

    @Test
    fun `keeps caption and hides image url on second line`() {
        val url = "https://jabber.ru/upload/16da1ff7e9b3f9ddf3514ae240e068ad589c6fdf/zb2rhfk5Zwuq8ckvdyMEWsok3B2UE41hScYq4XYWQSrg3Q9J4.jpg"
        val result = stripHiddenMediaUrlsForDisplay(
            body = "SmartNG.1: 😎🤣👍\n$url",
            primaryUrl = url,
            isImage = true,
            isVideo = false
        )
        assertEquals("SmartNG.1: 😎🤣👍", result)
    }

    @Test
    fun `hides standalone video url completely`() {
        val url = "https://example.org/media/clip.mp4"
        val result = stripHiddenMediaUrlsForDisplay(
            body = url,
            primaryUrl = url,
            isImage = false,
            isVideo = true
        )
        assertEquals("", result)
    }

    @Test
    fun `keeps caption and hides video url including extensionless primaryUrl`() {
        val url = "https://cdn.example.org/files/abc123"
        val result = stripHiddenMediaUrlsForDisplay(
            body = "Tonton video ini\n$url",
            primaryUrl = url,
            isImage = false,
            isVideo = true
        )
        assertEquals("Tonton video ini", result)
    }

    @Test
    fun `preserves non-media link while hiding image url`() {
        val imageUrl = "https://cdn.example.org/photo.png"
        val articleUrl = "https://example.org/news"
        val result = stripHiddenMediaUrlsForDisplay(
            body = "Baca $articleUrl\n$imageUrl",
            primaryUrl = imageUrl,
            isImage = true,
            isVideo = false
        )
        assertEquals("Baca $articleUrl", result)
    }

    @Test
    fun `does not hide url for non-image non-video file attachments`() {
        val docUrl = "https://example.org/files/report.pdf"
        val result = stripHiddenMediaUrlsForDisplay(
            body = docUrl,
            primaryUrl = docUrl,
            isImage = false,
            isVideo = false
        )
        assertEquals(docUrl, result)
    }
}

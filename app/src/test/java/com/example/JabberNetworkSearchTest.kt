package com.ndregil.inchat

import com.ndregil.inchat.data.model.DiscoveredRoom
import com.ndregil.inchat.data.network.JabberNetworkSearchManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JabberNetworkSearchTest {

    @Test
    fun testSearchResultsOrderedByMostParticipantsNotAlphabetical() {
        val manager = JabberNetworkSearchManager()
        val rooms = listOf(
            DiscoveredRoom(
                jid = "alpha-linux@conference.conversations.im",
                name = "Alpha Linux",
                serviceJid = "conference.conversations.im",
                description = "Diskusi Linux Indonesia",
                occupantsCount = 35
            ),
            DiscoveredRoom(
                jid = "linux@conference.jabber.ru",
                name = "Linux",
                serviceJid = "conference.jabber.ru",
                description = "GNU/Linux community discussion",
                occupantsCount = 120
            ),
            DiscoveredRoom(
                jid = "z-general@conference.example.org",
                name = "Z General Lobby",
                serviceJid = "conference.example.org",
                description = "Talk about Windows, macOS, Linux, and everything else",
                occupantsCount = 950
            )
        )

        val paged = manager.paginateRooms(rooms, query = "linux", page = 1)
        assertEquals(3, paged.rooms.size)
        assertEquals("z-general@conference.example.org", paged.rooms[0].jid)
        assertEquals("linux@conference.jabber.ru", paged.rooms[1].jid)
        assertEquals("alpha-linux@conference.conversations.im", paged.rooms[2].jid)
    }

    @Test
    fun testShortTokenDoesNotPolluteWithDescriptionSubstring() {
        val manager = JabberNetworkSearchManager()
        val rooms = listOf(
            DiscoveredRoom(
                jid = "daily-chat@conference.example.org",
                name = "Daily Chat",
                serviceJid = "conference.example.org",
                description = "Daily email and main updates",
                occupantsCount = 600
            ),
            DiscoveredRoom(
                jid = "ai@conference.example.org",
                name = "AI Research",
                serviceJid = "conference.example.org",
                description = "Artificial intelligence and LLM discussions",
                occupantsCount = 45
            )
        )

        val paged = manager.paginateRooms(rooms, query = "ai", page = 1)
        assertEquals(1, paged.rooms.size)
        assertEquals("ai@conference.example.org", paged.rooms.first().jid)
    }

    @Test
    fun testLanguageFilterAndPaginationOrdering() {
        val manager = JabberNetworkSearchManager()
        val rooms = listOf(
            DiscoveredRoom(
                jid = "indonesia@conference.conversations.im",
                name = "Indonesia",
                serviceJid = "conference.conversations.im",
                description = "Komunitas XMPP",
                occupantsCount = 40
            ),
            DiscoveredRoom(
                jid = "linux@conference.jabber.ru",
                name = "Linux",
                serviceJid = "conference.jabber.ru",
                description = "Linux chat",
                occupantsCount = 120
            )
        )
        val langs = mapOf(
            "indonesia@conference.conversations.im" to "id",
            "linux@conference.jabber.ru" to "en"
        )

        val langFiltered = manager.paginateRooms(rooms, langs, query = "lang:id", page = 1)
        assertEquals(1, langFiltered.rooms.size)
        assertEquals("indonesia@conference.conversations.im", langFiltered.rooms.first().jid)
        assertFalse(langFiltered.hasNextPage)

        val multiToken = manager.paginateRooms(rooms, langs, query = "lang:id komunitas", page = 1)
        assertEquals(1, multiToken.rooms.size)
        assertEquals("indonesia@conference.conversations.im", multiToken.rooms.first().jid)
    }

    @Test
    fun testResilientHtmlParsingWithCardAndFallbackLinkBlocks() {
        val manager = JabberNetworkSearchManager()
        val legacyHtml = """
            <ul>
              <li class="roomcard">
                <h3 class="title">Indonesia XMPP</h3>
                <a href="xmpp:indonesia@conference.conversations.im?join">Join</a>
                <span data-content="28">28</span>
                <p class="descr">Grup publik Indonesia</p>
              </li>
            </ul>
        """.trimIndent()
        val legacyRooms = manager.parseHtmlRoomCards(legacyHtml)
        assertEquals(1, legacyRooms.size)
        assertEquals("indonesia@conference.conversations.im", legacyRooms[0].jid)
        assertEquals("Indonesia XMPP", legacyRooms[0].name)
        assertEquals(28, legacyRooms[0].occupantsCount)

        val modernHtml = """
            <div class="channel-grid">
              <div class="channel-entry">
                <h4>Debian Users</h4>
                <a href="xmpp:debian@conference.debian.org?join">debian@conference.debian.org</a>
                <span>64 users</span>
                <p>Official Debian support channel</p>
              </div>
            </div>
        """.trimIndent()
        val modernRooms = manager.parseHtmlRoomCards(modernHtml)
        assertEquals(1, modernRooms.size)
        assertEquals("debian@conference.debian.org", modernRooms[0].jid)
        assertEquals("Debian Users", modernRooms[0].name)
        assertEquals(64, modernRooms[0].occupantsCount)
        assertTrue(modernRooms[0].description.contains("Debian support"))
    }
}

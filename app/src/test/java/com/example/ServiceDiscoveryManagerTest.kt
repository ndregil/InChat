package com.ndregil.inchat

import com.ndregil.inchat.data.model.DiscoveredRoom
import com.ndregil.inchat.data.network.ServiceDiscoveryManager
import com.ndregil.inchat.data.network.XmppConnectionManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ServiceDiscoveryManagerTest {

    @Test
    fun testInitialState() {
        val connectionManager = XmppConnectionManager()
        val discoManager = ServiceDiscoveryManager(connectionManager)

        assertTrue(discoManager.discoveredRooms.value.isEmpty())
        assertTrue(discoManager.mucServiceDomains.value.isEmpty())
        assertFalse(discoManager.isDiscovering.value)
    }

    @Test
    fun testFindMucServicesFallback() = runBlocking {
        val connectionManager = XmppConnectionManager()
        val discoManager = ServiceDiscoveryManager(connectionManager)

        val result = discoManager.findMucServices()
        assertTrue(result.isSuccess)
        val services = result.getOrNull()
        assertNotNull(services)
        assertTrue(services!!.isNotEmpty())
        assertTrue(services.any { it.contains("conference") })
        assertEquals(services, discoManager.mucServiceDomains.value)
    }

    @Test
    fun testDiscoverRoomsReturnsRoomsAndUpdatesFlow() = runBlocking {
        val connectionManager = XmppConnectionManager()
        val discoManager = ServiceDiscoveryManager(connectionManager)

        val result = discoManager.discoverRooms()
        assertTrue(result.isSuccess)
        val rooms = result.getOrNull()
        assertNotNull(rooms)
        assertEquals(rooms!!.size, discoManager.discoveredRooms.value.size)
    }

    @Test
    fun testDiscoverItemsWhenNotConnectedFailsSafely() = runBlocking {
        val connectionManager = XmppConnectionManager()
        val discoManager = ServiceDiscoveryManager(connectionManager)

        val result = discoManager.discoverItems("conference.xmpp.today")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun testSupportsFeatureWhenNotConnectedReturnsFalse() = runBlocking {
        val connectionManager = XmppConnectionManager()
        val discoManager = ServiceDiscoveryManager(connectionManager)

        val supported = discoManager.supportsFeature("conference.xmpp.today", ServiceDiscoveryManager.MUC_FEATURE_NAMESPACE)
        assertFalse(supported)
    }

    @Test
    fun testDiscoveredRoomMappingToPublicDirectoryRoom() {
        val discoveredRoom = DiscoveredRoom(
            jid = "android-chat@conference.xmpp.org",
            name = "Android Developers",
            serviceJid = "conference.xmpp.org",
            description = "Kotlin and Compose discussions",
            occupantsCount = 18,
            subject = "Jetpack Compose discussion",
            isPasswordProtected = false,
            isMembersOnly = false,
            isPersistent = true
        )

        val dirRoom = discoveredRoom.toPublicDirectoryRoom()
        assertEquals("android-chat@conference.xmpp.org", dirRoom.jid)
        assertEquals("Android Developers", dirRoom.name)
        assertEquals("Kotlin and Compose discussions", dirRoom.description)
        assertEquals(18, dirRoom.occupantsCount)
        assertEquals("General", dirRoom.category)
    }

    @Test
    fun testJabberNetworkJsonParsingAndDistinctPagination() {
        val manager = com.ndregil.inchat.data.network.JabberNetworkSearchManager()
        val jsonItems = (1..60).joinToString(",") { idx ->
            """{"address":"room$idx@conference.example.org","name":"Room $idx","description":"Topic $idx","nusers":${1000 - idx},"language":"en","is_open":true}"""
        }
        val (parsed, langs) = manager.parseJsonDirectoryResponse("""{"items":[$jsonItems]}""")
        assertEquals(60, parsed.size)
        assertEquals("en", langs["room1@conference.example.org"])

        val page1 = manager.paginateRooms(parsed, langs, query = "", page = 1, pageSize = 25)
        val page2 = manager.paginateRooms(parsed, langs, query = "", page = 2, pageSize = 25)
        val page3 = manager.paginateRooms(parsed, langs, query = "", page = 3, pageSize = 25)

        assertEquals(1, page1.currentPage)
        assertEquals(25, page1.rooms.size)
        assertTrue(page1.hasNextPage)
        assertEquals("room1@conference.example.org", page1.rooms.first().jid)

        assertEquals(2, page2.currentPage)
        assertEquals(25, page2.rooms.size)
        assertTrue(page2.hasNextPage)
        assertEquals("room26@conference.example.org", page2.rooms.first().jid)
        assertTrue(page1.rooms.map { it.jid }.intersect(page2.rooms.map { it.jid }.toSet()).isEmpty())

        assertEquals(3, page3.currentPage)
        assertEquals(10, page3.rooms.size)
        assertFalse(page3.hasNextPage)
        assertEquals("room51@conference.example.org", page3.rooms.first().jid)

        val filtered = manager.paginateRooms(parsed, langs, query = "room55", page = 1, pageSize = 25)
        assertEquals(1, filtered.rooms.size)
        assertEquals("room55@conference.example.org", filtered.rooms.first().jid)
        assertFalse(filtered.hasNextPage)
    }
}

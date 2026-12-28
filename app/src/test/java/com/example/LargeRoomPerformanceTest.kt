package com.example

import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.network.MultiUserChatManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeRoomPerformanceTest {

    @Test
    fun shouldAutoProbePeerCaps_blocksDuringInitialJoinAndLargeRooms() {
        assertFalse(MultiUserChatManager.shouldAutoProbePeerCaps(isInitialJoinWindow = true, occupantCount = 5))
        assertTrue(MultiUserChatManager.shouldAutoProbePeerCaps(isInitialJoinWindow = false, occupantCount = 1))
        assertTrue(MultiUserChatManager.shouldAutoProbePeerCaps(isInitialJoinWindow = false, occupantCount = 50))
        assertFalse(MultiUserChatManager.shouldAutoProbePeerCaps(isInitialJoinWindow = false, occupantCount = 51))
        assertFalse(MultiUserChatManager.shouldAutoProbePeerCaps(isInitialJoinWindow = false, occupantCount = 500))
    }

    @Test
    fun computeOccupantUpdateDelayMs_scalesForLargeRooms() {
        assertEquals(
            MultiUserChatManager.OCCUPANT_DEBOUNCE_NORMAL_MS,
            MultiUserChatManager.computeOccupantUpdateDelayMs(10)
        )
        assertEquals(
            MultiUserChatManager.OCCUPANT_DEBOUNCE_NORMAL_MS,
            MultiUserChatManager.computeOccupantUpdateDelayMs(99)
        )
        assertEquals(
            MultiUserChatManager.OCCUPANT_DEBOUNCE_LARGE_MS,
            MultiUserChatManager.computeOccupantUpdateDelayMs(100)
        )
        assertEquals(
            MultiUserChatManager.OCCUPANT_DEBOUNCE_LARGE_MS,
            MultiUserChatManager.computeOccupantUpdateDelayMs(600)
        )
    }

    @Test
    fun isInInitialJoinWindow_coversFlagAndGracePeriod() {
        assertTrue(MultiUserChatManager.isInInitialJoinWindow(isFlaggedJoining = true, joinedAtMs = null, nowMs = 10_000L))
        assertFalse(MultiUserChatManager.isInInitialJoinWindow(isFlaggedJoining = false, joinedAtMs = null, nowMs = 10_000L))
        assertTrue(MultiUserChatManager.isInInitialJoinWindow(isFlaggedJoining = false, joinedAtMs = 10_000L, nowMs = 11_500L))
        assertFalse(MultiUserChatManager.isInInitialJoinWindow(isFlaggedJoining = false, joinedAtMs = 10_000L, nowMs = 12_500L))
    }

    @Test
    fun shouldSuppressSystemJoin_blocksInitialAndDuplicateJoins() {
        assertTrue(MultiUserChatManager.shouldSuppressSystemJoin(isInitialJoinWindow = true, isAlreadyPresent = false))
        assertTrue(MultiUserChatManager.shouldSuppressSystemJoin(isInitialJoinWindow = false, isAlreadyPresent = true))
        assertTrue(MultiUserChatManager.shouldSuppressSystemJoin(isInitialJoinWindow = true, isAlreadyPresent = true))
        assertFalse(MultiUserChatManager.shouldSuppressSystemJoin(isInitialJoinWindow = false, isAlreadyPresent = false))
    }

    @Test
    fun findRoomsMatchingBareJid_matchesRoomOrOccupantWithoutDuplicates() {
        val occAlice = RoomOccupant(
            nickname = "Alice",
            jid = "alice@example.org/mobile",
            fullJid = "lobby@conference.example.org/Alice",
            avatarKey = "alice@example.org/mobile"
        )
        val occBob = RoomOccupant(
            nickname = "Bob",
            jid = "bob@example.org/desktop",
            fullJid = "dev@conference.example.org/Bob",
            avatarKey = "bob@example.org"
        )
        val roomOccupants = mapOf(
            "Lobby@conference.example.org" to listOf(occAlice),
            "lobby@conference.example.org" to listOf(occAlice),
            "dev@conference.example.org" to listOf(occBob)
        )

        val aliceRooms = MultiUserChatManager.findRoomsMatchingBareJid(roomOccupants, "ALICE@example.org/resource")
        assertEquals(setOf("lobby@conference.example.org"), aliceRooms)

        val bobRooms = MultiUserChatManager.findRoomsMatchingBareJid(roomOccupants, "bob@example.org")
        assertEquals(setOf("dev@conference.example.org"), bobRooms)

        val roomAvatarRooms = MultiUserChatManager.findRoomsMatchingBareJid(roomOccupants, "lobby@conference.example.org")
        assertEquals(setOf("lobby@conference.example.org"), roomAvatarRooms)

        assertTrue(MultiUserChatManager.findRoomsMatchingBareJid(roomOccupants, "nobody@example.org").isEmpty())
    }
}

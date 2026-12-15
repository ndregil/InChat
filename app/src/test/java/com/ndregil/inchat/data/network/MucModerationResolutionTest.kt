package com.ndregil.inchat.data.network

import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.ui.components.hasValidRealOccupantJid
import com.ndregil.inchat.ui.components.resolveAdminPrivilege
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MucModerationResolutionTest {

    @Test
    fun enrichMucAffiliateEntry_resolvesMissingJidAndRoleFromOnlineOccupant() {
        val roomJid = "diskusi@conference.example.com"
        val occupants = listOf(
            RoomOccupant(
                jid = "budi@example.com/phone",
                fullJid = "diskusi@conference.example.com/Budi",
                nickname = "Budi",
                role = OccupantRole.OWNER,
                affiliation = OccupantAffiliation.OWNER,
                isMe = false
            )
        )

        val result = MultiUserChatManager.enrichMucAffiliateEntry(
            roomJid = roomJid,
            affiliationName = "owner",
            rawJid = null,
            rawNick = "Budi",
            rawRole = null,
            liveOccupants = occupants
        )

        assertEquals("budi@example.com", result.jid)
        assertEquals("Budi", result.nickname)
        assertEquals("owner", result.affiliation)
        assertEquals("owner", result.role)
    }

    @Test
    fun enrichMucAffiliateEntry_matchesOnlineOwnerByBareJidAndPreservesOfflineOwners() {
        val roomJid = "diskusi@conference.example.com"
        val occupants = listOf(
            RoomOccupant(
                jid = "andi@example.com/desktop",
                fullJid = "diskusi@conference.example.com/Andi",
                nickname = "Andi",
                role = OccupantRole.OWNER,
                affiliation = OccupantAffiliation.OWNER,
                isMe = true
            )
        )

        val onlineOwner = MultiUserChatManager.enrichMucAffiliateEntry(
            roomJid = roomJid,
            affiliationName = "owner",
            rawJid = "andi@example.com",
            rawNick = null,
            rawRole = null,
            liveOccupants = occupants
        )
        assertEquals("andi@example.com", onlineOwner.jid)
        assertEquals("Andi", onlineOwner.nickname)
        assertEquals("owner", onlineOwner.role)

        val offlineOwner = MultiUserChatManager.enrichMucAffiliateEntry(
            roomJid = roomJid,
            affiliationName = "owner",
            rawJid = "otherowner@example.com",
            rawNick = null,
            rawRole = null,
            liveOccupants = occupants
        )
        assertEquals("otherowner@example.com", offlineOwner.jid)
        assertEquals(null, offlineOwner.nickname)
        assertEquals("none", offlineOwner.role)
    }

    @Test
    fun enrichMucAffiliateEntry_neverTreatsRoomMucJidAsRealJid() {
        val roomJid = "diskusi@conference.example.com"
        val occupants = listOf(
            RoomOccupant(
                jid = "diskusi@conference.example.com/AnonOwner",
                fullJid = "diskusi@conference.example.com/AnonOwner",
                nickname = "AnonOwner",
                role = OccupantRole.OWNER,
                affiliation = OccupantAffiliation.OWNER,
                isMe = false
            )
        )

        val result = MultiUserChatManager.enrichMucAffiliateEntry(
            roomJid = roomJid,
            affiliationName = "owner",
            rawJid = null,
            rawNick = "AnonOwner",
            rawRole = null,
            liveOccupants = occupants
        )

        assertEquals("", result.jid)
        assertEquals("AnonOwner", result.nickname)
        assertEquals("owner", result.role)
    }

    @Test
    fun hasValidRealOccupantJid_rejectsRoomFallbackAndAcceptsRealJid() {
        val roomJid = "diskusi@conference.example.com"
        val realOccupant = RoomOccupant(
            jid = "owner1@example.com/mobile",
            fullJid = "diskusi@conference.example.com/Owner1",
            nickname = "Owner1",
            role = OccupantRole.OWNER,
            affiliation = OccupantAffiliation.OWNER
        )
        val fallbackOccupant = RoomOccupant(
            jid = "diskusi@conference.example.com/Guest",
            fullJid = "diskusi@conference.example.com/Guest",
            nickname = "Guest",
            role = OccupantRole.PARTICIPANT,
            affiliation = OccupantAffiliation.NONE
        )

        assertTrue(hasValidRealOccupantJid(roomJid, realOccupant))
        assertFalse(hasValidRealOccupantJid(roomJid, fallbackOccupant))
    }

    @Test
    fun resolveAdminPrivilege_preservesBookmarkOwnerPrivilegeWhenOccupantIsStaleOrNone() {
        val staleMe = RoomOccupant(
            jid = "me@example.com/phone",
            fullJid = "diskusi@conference.example.com/Me",
            nickname = "Me",
            role = OccupantRole.PARTICIPANT,
            affiliation = OccupantAffiliation.NONE,
            isMe = true
        )

        val (role, affiliation) = resolveAdminPrivilege(
            myOccupant = staleMe,
            fallbackRole = OccupantRole.OWNER,
            fallbackAffiliation = OccupantAffiliation.OWNER
        )

        assertEquals(OccupantRole.OWNER, role)
        assertEquals(OccupantAffiliation.OWNER, affiliation)
    }
}

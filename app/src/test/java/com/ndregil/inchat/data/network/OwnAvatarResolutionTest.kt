package com.ndregil.inchat.data.network

import com.ndregil.inchat.ui.screens.resolveProfileLookupTargets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnAvatarResolutionTest {

    @Test
    fun `parsePepAvatarInfos preserves raw id case and parses multiple info elements`() {
        val xml = """
            <metadata xmlns='urn:xmpp:avatar:metadata'>
                <info bytes='2048' height='64' width='64' id='AbCdEf123456' type='image/png'/>
                <info bytes='4096' id='AbCdEf123456' type='image/png' url='https://cdn.example.org/av.png'/>
            </metadata>
        """.trimIndent()

        val parsed = XmppAvatarManager.parsePepAvatarInfos(xml, itemId = "AbCdEf123456")
        assertEquals(2, parsed.size)
        assertEquals("AbCdEf123456", parsed[0].rawId)
        assertEquals("abcdef123456", parsed[0].normalizedHash)
        assertEquals("https://cdn.example.org/av.png", parsed[1].url)
    }

    @Test
    fun `selectOrderedPepItemCandidates prioritizes matching advertised hash across server item order`() {
        val older = XmppAvatarManager.PepMetaEntry(
            itemId = "oldhash",
            infos = listOf(XmppAvatarManager.PepAvatarInfo("oldhash", "oldhash", null))
        )
        val newer = XmppAvatarManager.PepMetaEntry(
            itemId = "NewHashUpper",
            infos = listOf(XmppAvatarManager.PepAvatarInfo("NewHashUpper", "newhashupper", null))
        )

        val matched = XmppAvatarManager.selectOrderedPepItemCandidates(
            entries = listOf(newer, older),
            advertisedHash = "newhashupper"
        )
        assertEquals(listOf(newer), matched)

        val noHashOrder = XmppAvatarManager.selectOrderedPepItemCandidates(
            entries = listOf(older, newer),
            advertisedHash = null
        )
        assertEquals(listOf(newer, older), noHashOrder)
    }

    @Test
    fun `own bare jid on chat subdomain is never treated as MUC domain`() {
        assertFalse(
            XmppAvatarManager.isMucDomainName(
                bareJid = "Andika@chat.example.org",
                ownBareJid = "andika@chat.example.org",
                resolverResult = true
            )
        )
        assertTrue(
            XmppAvatarManager.isMucDomainName(
                bareJid = "lounge@chat.example.org",
                ownBareJid = "andika@chat.example.org",
                resolverResult = false
            )
        )
    }

    @Test
    fun `resolveProfileLookupTargets prioritizes own bare jid before muc occupant jid`() {
        val targets = resolveProfileLookupTargets(
            occupantJid = "",
            occupantFullJid = "room@conference.example.org/Andika",
            roomJid = "room@conference.example.org",
            nickname = "Andika",
            isMe = true,
            ownAccountJid = "andika@example.org/Android"
        )
        assertEquals(
            listOf("andika@example.org", "room@conference.example.org/Andika"),
            targets
        )
    }

    @Test
    fun `own avatar is not cleared on empty PEP metadata or transient refresh failures`() {
        assertFalse(XmppAvatarManager.shouldClearAvatarOnEmptyMetadata(isOwnEvent = true))
        assertTrue(XmppAvatarManager.shouldClearAvatarOnEmptyMetadata(isOwnEvent = false))

        assertFalse(
            XmppAvatarManager.shouldClearOwnAvatarAfterRefresh(
                hasCachedAvatar = true,
                outcomeConfirmedMissing = true,
                isAuthenticated = true
            )
        )
        assertFalse(
            XmppAvatarManager.shouldClearOwnAvatarAfterRefresh(
                hasCachedAvatar = false,
                outcomeConfirmedMissing = false,
                isAuthenticated = true
            )
        )
        assertTrue(
            XmppAvatarManager.shouldClearOwnAvatarAfterRefresh(
                hasCachedAvatar = false,
                outcomeConfirmedMissing = true,
                isAuthenticated = true
            )
        )
    }

    @Test
    fun `computeConfirmedMissing rejects transient errors and advertised hashes`() {
        assertFalse(XmppAvatarManager.computeConfirmedMissing(sawTimeoutOrTransientError = true, advertisedHash = null))
        assertFalse(XmppAvatarManager.computeConfirmedMissing(sawTimeoutOrTransientError = false, advertisedHash = "abc123"))
        assertTrue(XmppAvatarManager.computeConfirmedMissing(sawTimeoutOrTransientError = false, advertisedHash = null))
    }

    @Test
    fun `isDefinitiveNotFoundError only matches item_not_found and feature_not_implemented`() {
        val itemNotFound = org.jivesoftware.smack.XMPPException.XMPPErrorException(
            null,
            org.jivesoftware.smack.packet.StanzaError.getBuilder(
                org.jivesoftware.smack.packet.StanzaError.Condition.item_not_found
            ).build()
        )
        val notImplemented = org.jivesoftware.smack.XMPPException.XMPPErrorException(
            null,
            org.jivesoftware.smack.packet.StanzaError.getBuilder(
                org.jivesoftware.smack.packet.StanzaError.Condition.feature_not_implemented
            ).build()
        )
        val timeoutError = org.jivesoftware.smack.XMPPException.XMPPErrorException(
            null,
            org.jivesoftware.smack.packet.StanzaError.getBuilder(
                org.jivesoftware.smack.packet.StanzaError.Condition.remote_server_timeout
            ).build()
        )
        val serviceUnavailable = org.jivesoftware.smack.XMPPException.XMPPErrorException(
            null,
            org.jivesoftware.smack.packet.StanzaError.getBuilder(
                org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable
            ).build()
        )

        assertTrue(XmppAvatarManager.isDefinitiveNotFoundError(itemNotFound))
        assertTrue(XmppAvatarManager.isDefinitiveNotFoundError(notImplemented))
        assertFalse(XmppAvatarManager.isDefinitiveNotFoundError(timeoutError))
        assertFalse(XmppAvatarManager.isDefinitiveNotFoundError(serviceUnavailable))
        assertFalse(XmppAvatarManager.isDefinitiveNotFoundError(IllegalStateException("parse error")))
    }
}

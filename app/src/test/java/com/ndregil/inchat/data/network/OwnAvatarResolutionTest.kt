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
}

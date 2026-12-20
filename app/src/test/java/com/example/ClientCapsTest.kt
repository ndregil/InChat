package com.ndregil.inchat

import com.ndregil.inchat.data.model.ClientCaps
import com.ndregil.inchat.data.model.ClientPlatform
import com.ndregil.inchat.data.model.RoomOccupant
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.XmppMessage
import com.ndregil.inchat.ui.components.getClientPlatformColor
import com.ndregil.inchat.ui.components.getClientPlatformIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientCapsTest {

    @Test
    fun testBotCapsResolution() {
        val botCaps = ClientCaps.resolveFor("BudiBot", "budibot@xmpp.today", node = "http://jabbrik.ru/caps")
        assertEquals(ClientPlatform.BOT, botCaps.platform)
        assertEquals("Jabber Bot", botCaps.clientName)
        assertTrue(botCaps.features.any { it.contains("caps") })
    }

    @Test
    fun testSensitiveBotNodeResolution() {
        // User specific scenario: http://xmpp.bot.com resolves to Jabber Bot and its client icon
        val botNodeCaps = ClientCaps.resolveFor("SmartBot", "smartbot@conference.org/bot", node = "http://xmpp.bot.com")
        assertEquals(ClientPlatform.BOT, botNodeCaps.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, botNodeCaps.iconResId)
        assertEquals("Jabber Bot", botNodeCaps.clientName)
        assertEquals("http://xmpp.bot.com", botNodeCaps.nodeUri)

        // Subdomain / path variations
        val botSubdomainCaps = ClientCaps.resolveFor("Helper", "helper@xmpp.org", node = "http://bot.xmpp.today/caps")
        assertEquals(ClientPlatform.BOT, botSubdomainCaps.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, botSubdomainCaps.iconResId)
        assertEquals("Jabber Bot", botSubdomainCaps.clientName)
    }

    @Test
    fun testGajimCapsResolution() {
        val gajimCaps = ClientCaps.resolveFor("SecurityGajim", "gajim@xmpp.today", node = "http://gajim.org")
        assertEquals(ClientPlatform.DESKTOP, gajimCaps.platform)
        assertEquals("Gajim", gajimCaps.clientName)
        assertEquals("http://gajim.org", gajimCaps.nodeUri)
    }

    @Test
    fun testPidginCapsResolution() {
        val pidginCaps = ClientCaps.resolveFor("PidginUser", "pidgin@xmpp.today", node = "http://pidgin.im/caps")
        assertEquals(ClientPlatform.DESKTOP, pidginCaps.platform)
        assertEquals("Pidgin", pidginCaps.clientName)
        assertEquals("http://pidgin.im/caps", pidginCaps.nodeUri)
    }

    @Test
    fun testIosMonalCapsResolution() {
        val iosCaps = ClientCaps.resolveFor("SitiMonal", "monal@xmpp.today", node = "http://monal.im")
        assertEquals(ClientPlatform.IOS, iosCaps.platform)
        assertEquals("Monal IM", iosCaps.clientName)
        assertEquals("http://monal.im", iosCaps.nodeUri)
    }

    @Test
    fun testWebMovimCapsResolution() {
        val webCaps = ClientCaps.resolveFor("KopiMovim", "movim@xmpp.today", node = "http://movim.eu")
        assertEquals(ClientPlatform.WEB, webCaps.platform)
        assertEquals("Movim", webCaps.clientName)
        assertEquals("http://movim.eu", webCaps.nodeUri)
    }

    @Test
    fun testAndroidInChatCapsResolution() {
        val androidCaps = ClientCaps.resolveFor("KotlinInChat", "inchat@xmpp.today", node = "http://ndregil.inchat")
        assertEquals(ClientPlatform.ANDROID, androidCaps.platform)
        assertEquals("InChat", androidCaps.clientName)
        assertEquals("http://ndregil.inchat", androidCaps.nodeUri)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, androidCaps.iconResId)
    }

    @Test
    fun testBotNeverResolvesAsInChat() {
        // Even if in room called inchat or sender jid contains inchat/ndregil, bot must NOT resolve as InChat
        val botInInchatRoom = ClientCaps.resolveFor(
            name = "BudiBot",
            jid = "inchat@conference.xmpp.today/BudiBot",
            node = "http://jabbrik.ru/caps"
        )
        assertEquals(ClientPlatform.BOT, botInInchatRoom.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, botInInchatRoom.iconResId)
        assertTrue(botInInchatRoom.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat)

        // Random client without exact node must NOT get InChat icon
        val randomUser = ClientCaps.resolveFor(
            name = "UserX",
            jid = "userx@conference.xmpp.today/UserX",
            node = "http://unknown-node.org"
        )
        assertTrue(randomUser.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat)
    }

    @Test
    fun testTkabberResolutionFromName() {
        // B2: User nickname must NEVER trigger client resolution
        val fromNickname = ClientCaps.resolveFor("Tkabber", "tkabber@xmpp.today")
        assertEquals("", fromNickname.clientName)
        assertEquals(null, fromNickname.iconResId)

        // Disco#info identity or XEP-0092 software name DOES resolve Tkabber
        val fromIdentity = ClientCaps.resolveFor(
            name = "Budi",
            jid = "tkabber@xmpp.today/home",
            identityName = "Tkabber"
        )
        assertEquals(ClientPlatform.DESKTOP, fromIdentity.platform)
        assertEquals("Tkabber", fromIdentity.clientName)
        assertEquals("http://tkabber.jabber.ru/", fromIdentity.nodeUri)
    }

    @Test
    fun testTkabberResolutionFromRawNode() {
        // Reproduce exact case from user screenshot where node was plain "http://tkabber.jabber.ru/"
        val caps = ClientCaps.resolveFor(name = "user", jid = "indonesia@conference.siacs.eu/.env", node = "http://tkabber.jabber.ru/")
        assertEquals("Tkabber", caps.clientName)
        assertEquals("http://tkabber.jabber.ru/", caps.nodeUri)
        assertEquals("http://tkabber.jabber.ru/", caps.rawNode)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_tkabber, caps.iconResId)
    }

    @Test
    fun testClientRegistryCompleteness() {
        assertTrue(ClientCaps.CLIENT_REGISTRY.size >= 32)
        ClientCaps.CLIENT_REGISTRY.forEach { def ->
            assertTrue(def.patterns.isNotEmpty())
            assertTrue(def.canonicalNodeUri.isNotBlank())
            assertTrue(def.iconResId == null || def.iconResId != 0)
        }
    }

    @Test
    fun testRoomOccupantAutoAssignsCaps() {
        val occupant = RoomOccupant(
            nickname = "GajimLinuxUser",
            jid = "gajim@xmpp.today/desktop",
            clientCaps = ClientCaps.resolveFor("GajimLinuxUser", "gajim@xmpp.today/desktop", node = "http://gajim.org")
        )
        assertEquals(ClientPlatform.DESKTOP, occupant.clientCaps.platform)
        assertEquals("GajimLinuxUser", occupant.nickname)
        assertEquals("Gajim", occupant.clientCaps.clientName)
    }

    @Test
    fun testRosterContactAutoAssignsCaps() {
        val contact = RosterContact(
            jid = "support_bot@xmpp.today",
            name = "Support Bot",
            clientCaps = ClientCaps.resolveFor("Support Bot", "support_bot@xmpp.today", node = "http://jabbrik.ru/caps")
        )
        assertEquals(ClientPlatform.BOT, contact.clientCaps.platform)
        assertEquals("Support Bot", contact.displayName)
        assertEquals("Jabber Bot", contact.clientCaps.clientName)
    }

    @Test
    fun testXmppMessageAutoAssignsSenderCaps() {
        val msg = XmppMessage(
            roomJid = "general@conference.xmpp.today",
            senderJid = "general@conference.xmpp.today/BudiBot",
            senderNickname = "BudiBot",
            body = "Halo dari bot!",
            senderClientCaps = ClientCaps.resolveFor("BudiBot", "general@conference.xmpp.today/BudiBot", node = "http://jabbrik.ru/caps")
        )
        assertEquals(ClientPlatform.BOT, msg.senderClientCaps.platform)
    }

    @Test
    fun testReadableFeaturesDescriptions() {
        val caps = ClientCaps(
            features = listOf(
                "http://jabber.org/protocol/caps",
                "http://jabber.org/protocol/muc",
                "urn:xmpp:mam:2",
                "urn:xmpp:receipts",
                "urn:xmpp:ping"
            )
        )
        val readable = caps.readableFeatures
        assertEquals(5, readable.size)
        assertTrue(readable.any { it.first.contains("XEP-0115") })
        assertTrue(readable.any { it.first.contains("XEP-0045") })
        assertTrue(readable.any { it.first.contains("XEP-0313") })
        assertTrue(readable.any { it.first.contains("XEP-0184") })
        assertTrue(readable.any { it.first.contains("XEP-0199") })
    }

    @Test
    fun testPeerInChatResolutionFromCapsAndVersion() {
        // 1. Peer InChat identified from raw presence node http://ndregil.inchat with empty name
        val peerCaps1 = ClientCaps.resolveFor(name = "", jid = "room@conference.domain.org/PeerUser", node = "http://ndregil.inchat")
        assertEquals("InChat", peerCaps1.clientName)
        assertEquals(ClientPlatform.ANDROID, peerCaps1.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, peerCaps1.iconResId)
        assertTrue(peerCaps1.isIdentified())

        // 2. Peer InChat identified from version query (name = InChat, node = http://ndregil.inchat)
        val peerCaps2 = ClientCaps.resolveFor(name = "InChat", jid = "room@conference.domain.org/PeerUser", node = "http://ndregil.inchat")
        assertEquals("InChat", peerCaps2.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, peerCaps2.iconResId)

        // 3. Exact pattern variations allowed: ndregil.inchat and inchat
        val peerCaps3 = ClientCaps.resolveFor(name = "", jid = "peer@domain.org/InChat", node = "ndregil.inchat")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, peerCaps3.iconResId)

        val peerCaps4 = ClientCaps.resolveFor(name = "", jid = "peer@domain.org/InChat", node = "inchat")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, peerCaps4.iconResId)

        // 4. Anything that is NOT exact must NOT resolve to InChat
        val nonExact1 = ClientCaps.resolveFor(name = "inchat-fake", jid = "fake@domain.org", node = "http://fake.inchat.org")
        assertTrue(nonExact1.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat)

        val nonExact2 = ClientCaps.resolveFor(name = "bot", jid = "inchat-bot@domain.org/bot", node = "http://ndregil.inchat.bot.com")
        assertTrue(nonExact2.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat)
    }

    @Test
    fun testClientPlatformIconsAndColors() {
        for (platform in ClientPlatform.values()) {
            val icon = getClientPlatformIcon(platform)
            assertNotNull(icon)
            val color = getClientPlatformColor(platform)
            assertNotNull(color)
        }
    }

    @Test
    fun testInChatVariantsAndBotSubstringSafety() {
        // 1. /caps and #ver variants of http://ndregil.inchat must resolve to InChat
        val capsVariant = ClientCaps.resolveFor("", "room@conference.domain.org/UserA", node = "http://ndregil.inchat/caps")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, capsVariant.iconResId)
        assertEquals(ClientPlatform.ANDROID, capsVariant.platform)

        val verVariant = ClientCaps.resolveFor("", "room@conference.domain.org/UserA", node = "http://ndregil.inchat#Qv2xAbCdEfGhIjKlMnOpQrStUvW=")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, verVariant.iconResId)
        assertEquals(ClientPlatform.ANDROID, verVariant.platform)

        // 2. Room JID or user nickname containing "bot" ("ndregil-bot@conference...", "robot", "abbott") must NOT block InChat node
        val inBotRoom = ClientCaps.resolveFor("", "ndregil-bot@conference.jabber.org/abbott", node = "http://ndregil.inchat")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, inBotRoom.iconResId)
        assertEquals(ClientPlatform.ANDROID, inBotRoom.platform)

        val robotNick = ClientCaps.resolveFor("robot", "ndregil-bot@conference.jabber.org/robot", node = "http://ndregil.inchat")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, robotNick.iconResId)

        // Non-bot user or "abbott" in a room with "bot" in room JID must NOT turn into Jabber Bot
        val nonBotUser = ClientCaps.resolveFor("", "ndregil-bot@conference.jabber.org/alice", node = "")
        assertTrue(nonBotUser.iconResId == null)

        val abbottUser = ClientCaps.resolveFor("Abbot", "ndregil-bot@conference.jabber.org/abbott", node = "")
        assertEquals(null, abbottUser.iconResId)

        val abbottDirect = ClientCaps.resolveFor("Abbot", "abbott@jabber.org/desktop", node = "")
        assertEquals(null, abbottDirect.iconResId)

        // 3. Other ndregil packages must NEVER resolve as InChat
        val smartNg = ClientCaps.resolveFor("", "ndregil-bot@conference.jabber.org/SmartNG.2", node = "ndregil.smart-ng")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_smartng, smartNg.iconResId)
        assertTrue(smartNg.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat)

        // 4. MUC resource is a nickname, so resource="InChat" without InChat node must NOT fake InChat in MUC,
        //    whereas 1:1 chat resource="InChat" or "InChat-Android" DOES identify InChat.
        val mucNickInChat = ClientCaps.resolveFor("", "room@conference.domain.org/InChat", node = "")
        assertTrue(mucNickInChat.iconResId == null)

        val directResourceInChat = ClientCaps.resolveFor("", "peer@domain.org/InChat-Android", node = "")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, directResourceInChat.iconResId)

        val directGeneratedResourceInChat = ClientCaps.resolveFor("", "peer@domain.org/InChat.a1b2c3", node = "")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_inchat, directGeneratedResourceInChat.iconResId)

        val mucNickGeneratedInChat = ClientCaps.resolveFor("", "room@conference.domain.org/InChat.a1b2c3", node = "")
        assertTrue(mucNickGeneratedInChat.iconResId == null)

        val generated1 = com.ndregil.inchat.data.network.XmppCredentials.generateUniqueResource()
        val generated2 = com.ndregil.inchat.data.network.XmppCredentials.generateUniqueResource()
        assertTrue(generated1.matches(Regex("^InChat\\.[0-9a-z]{6}$")))
        assertTrue(generated2.matches(Regex("^InChat\\.[0-9a-z]{6}$")))
        assertTrue(generated1 != generated2)
    }

    @Test
    fun testAnotherImResolution() {
        // 1. Full URL node
        val nodeCaps1 = ClientCaps.resolveFor(
            name = "",
            jid = "room@conference.org/User1",
            node = "https://dev.narayana.im/narayana/Conversations-Classic"
        )
        assertEquals("Another IM", nodeCaps1.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_anotherim, nodeCaps1.iconResId)
        assertEquals(ClientPlatform.ANDROID, nodeCaps1.platform)

        // 2. Full URL with hash
        val nodeCaps2 = ClientCaps.resolveFor(
            name = "",
            jid = "room@conference.org/User2",
            node = "https://dev.narayana.im/narayana/Conversations-Classic#12345"
        )
        assertEquals("Another IM", nodeCaps2.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_anotherim, nodeCaps2.iconResId)

        // 3. Domain node narayana.im
        val nodeCaps3 = ClientCaps.resolveFor(
            name = "",
            jid = "user@narayana.im",
            node = "http://narayana.im"
        )
        assertEquals("Another IM", nodeCaps3.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_anotherim, nodeCaps3.iconResId)

        // 4. Nickname "Another IM" must NOT resolve, whereas identityName / versionName DOES resolve
        val nickCaps = ClientCaps.resolveFor(
            name = "Another IM",
            jid = "user@example.org/mobile",
            node = ""
        )
        assertEquals(null, nickCaps.iconResId)

        val identityCaps = ClientCaps.resolveFor(
            name = "",
            jid = "user@example.org/mobile",
            node = "",
            identityName = "Another IM"
        )
        assertEquals("Another IM", identityCaps.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_anotherim, identityCaps.iconResId)

        // 5. Must NOT resolve to Conversations despite "Conversations-Classic" in node
        assertTrue(nodeCaps1.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_conversations)

        // 6. When occupant has personal nickname (e.g. "Budi"), clientName MUST stay "Another IM" and NOT become "Budi"
        val userWithNickCaps = ClientCaps.resolveFor(
            name = "Budi",
            jid = "room@conference.org/Budi",
            node = "https://dev.narayana.im/narayana/Conversations-Classic"
        )
        assertEquals("Another IM", userWithNickCaps.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_anotherim, userWithNickCaps.iconResId)
        val occupant = RoomOccupant(
            nickname = "Budi",
            jid = "budi@example.org",
            clientCaps = userWithNickCaps
        )
        assertEquals("Budi", occupant.nickname)
        assertEquals("Another IM", occupant.clientCaps.clientName)
    }

    @Test
    fun testJabberBotKeywordResolution() {
        // B2: Nickname in MUC must NEVER resolve as Jabber Bot, nor substrings like "robot"/"abbott"/"MyBot"
        val bot1 = ClientCaps.resolveFor("robot", "room@conference.org/robot", node = "")
        assertEquals(null, bot1.iconResId)

        val bot2 = ClientCaps.resolveFor("abbott", "room@conference.org/abbott", node = "")
        assertEquals(null, bot2.iconResId)

        val bot3 = ClientCaps.resolveFor("MyBot", "room@conference.org/MyBot", node = "")
        assertEquals(null, bot3.iconResId)

        // MUC occupant resource is nickname, so only 1-on-1 standalone "bot" token in resource resolves
        // Localpart (e.g. my-bot@server.org) must NOT be misidentified as a Jabber Bot client
        val mucFreqBot = ClientCaps.resolveFor("", "room@conference.org/freq_bot", node = "")
        assertEquals(null, mucFreqBot.iconResId)

        val directResBot = ClientCaps.resolveFor("", "helper@server.org/freq_bot", node = "")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, directResBot.iconResId)

        val directLocalBot = ClientCaps.resolveFor("", "my-bot@server.org/main", node = "")
        assertEquals(null, directLocalBot.iconResId)

        val directSubstringNonBot = ClientCaps.resolveFor("", "mybot@server.org/main", node = "")
        assertEquals(null, directSubstringNonBot.iconResId)

        // Arbitrary node URLs/domains containing "bot" (e.g., blaba-bot.xxx) MUST resolve to Jabber Bot
        val blabaBot1 = ClientCaps.resolveFor("HelperUser", "room@conference.org/HelperUser", node = "blaba-bot.xxx")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, blabaBot1.iconResId)
        assertEquals("Jabber Bot", blabaBot1.clientName)
        assertEquals(ClientPlatform.BOT, blabaBot1.platform)

        val blabaBot2 = ClientCaps.resolveFor("HelperUser", "room@conference.org/HelperUser", node = "https://blaba-bot.xxx/caps#ver123")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, blabaBot2.iconResId)
        assertEquals("Jabber Bot", blabaBot2.clientName)

        val blabaBot3 = ClientCaps.resolveFor("User", "room@conference.org/User", node = "http://blababot.example.com")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot, blabaBot3.iconResId)
        assertEquals("Jabber Bot", blabaBot3.clientName)

        // Real client node (e.g. Gajim) should NOT be overridden just because user nickname contains "bot"
        val humanWithBotNick = ClientCaps.resolveFor("Botak", "room@conference.org/Botak", node = "http://gajim.org")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_gajim, humanWithBotNick.iconResId)
        assertEquals("Gajim", humanWithBotNick.clientName)

        // Exceptions: SmartNG and Isida bot must NOT resolve to Jabber Bot
        val smartNg = ClientCaps.resolveFor("Smart Next-Gen XMPP Bot", "room@conference.org/SmartNG", node = "ndregil.smart-ng")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_smartng, smartNg.iconResId)
        assertEquals("SmartNG", smartNg.clientName)
        assertTrue(smartNg.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot)

        val isida = ClientCaps.resolveFor("Isida bot", "room@conference.org/Isida", node = "http://isida-bot.com")
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_isida_bot, isida.iconResId)
        assertEquals("Isida bot", isida.clientName)
        assertTrue(isida.iconResId != com.ndregil.inchat.xmppdata.R.drawable.ic_client_jabber_bot)
    }

    @Test
    fun testExtractCapsFromPresencePrefersInChatOverGenericSmack() {
        val presence = org.jivesoftware.smack.packet.PresenceBuilder.buildPresence()
            .ofType(org.jivesoftware.smack.packet.Presence.Type.available)
            .addExtension(org.jivesoftware.smackx.caps.packet.CapsExtension("https://igniterealtime.org/projects/smack", "smackVer123", "sha-1"))
            .addExtension(org.jivesoftware.smackx.caps.packet.CapsExtension("http://ndregil.inchat", "inchatRealVer456", "sha-1"))
            .build()

        val extracted = com.ndregil.inchat.data.network.ClientRegistryManager.extractCapsFromPresence(presence)
        assertNotNull(extracted)
        assertEquals("http://ndregil.inchat", extracted?.first)
        assertEquals("inchatRealVer456", extracted?.second)
    }

    @Test
    fun testResolveOccupantTargetJid() {
        val roomJid = "tech@conference.xmpp.today"
        val occupantWithBlankFullJid = RoomOccupant(
            nickname = "Alice",
            jid = "",
            fullJid = ""
        )
        val resolved = occupantWithBlankFullJid.fullJid.ifBlank {
            if (roomJid.isNotBlank() && occupantWithBlankFullJid.nickname.isNotBlank()) {
                "$roomJid/${occupantWithBlankFullJid.nickname}"
            } else occupantWithBlankFullJid.jid
        }
        assertEquals("tech@conference.xmpp.today/Alice", resolved)

        val occupantWithFullJid = RoomOccupant(
            nickname = "Bob",
            jid = "bob@xmpp.today",
            fullJid = "tech@conference.xmpp.today/Bob"
        )
        val resolvedBob = occupantWithFullJid.fullJid.ifBlank {
            if (roomJid.isNotBlank()) "$roomJid/${occupantWithFullJid.nickname}" else occupantWithFullJid.jid
        }
        assertEquals("tech@conference.xmpp.today/Bob", resolvedBob)
    }

    @Test
    fun testClientCapsDirectVersionQueryResolution() {
        val def = com.ndregil.inchat.data.network.ClientRegistryManager.findDefByName("Gajim")
        assertNotNull(def)
        assertEquals(ClientPlatform.DESKTOP, def?.platform)

        val inchatDef = com.ndregil.inchat.data.network.ClientRegistryManager.findDefByName("InChat")
        assertNotNull(inchatDef)
        assertEquals(ClientPlatform.ANDROID, inchatDef?.platform)
    }

    @Test
    fun testUriAwareLongestMatchAndExactIconLookup() {
        // B3: Short keyword "qip" must NOT match "http://equip.example.com"
        val equip = ClientCaps.resolveFor("", "user@example.com/desktop", node = "http://equip.example.com")
        assertTrue(equip.clientName != "Qip")

        // Longest pattern wins: "psi-plus.com" matches Psi+ before "psi"
        val psiPlus = ClientCaps.resolveFor("", "user@example.com/desktop", node = "http://psi-plus.com/caps")
        assertEquals("Psi+", psiPlus.clientName)

        // B1: Different nodes sharing same ver hash must NOT collide in verCapsCache
        val sharedVer = "AbCdEfGhIjKlMnOpQrStUvWxYz="
        val capsA = ClientCaps(clientName = "Gajim", platform = ClientPlatform.DESKTOP, rawNode = "http://gajim.org", ver = sharedVer, hash = "sha-1")
        val capsB = ClientCaps(clientName = "Dino", platform = ClientPlatform.DESKTOP, rawNode = "https://dino.im", ver = sharedVer, hash = "sha-1")
        com.ndregil.inchat.data.network.ClientRegistryManager.putCachedCaps("a@example.org/1", capsA)
        com.ndregil.inchat.data.network.ClientRegistryManager.putCachedCaps("b@example.org/1", capsB)
        assertEquals("Gajim", com.ndregil.inchat.data.network.ClientRegistryManager.getCachedCaps("c@example.org/1", sharedVer, "http://gajim.org", "sha-1")?.clientName)
        assertEquals("Dino", com.ndregil.inchat.data.network.ClientRegistryManager.getCachedCaps("c@example.org/1", sharedVer, "https://dino.im", "sha-1")?.clientName)

        // B4: Exact icon lookup returns null for unknown client names
        assertEquals(null, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("SomeUnknownClient"))
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_psi_plus, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("Psi+"))
    }

    private fun buildXmppError(condition: org.jivesoftware.smack.packet.StanzaError.Condition): org.jivesoftware.smack.XMPPException.XMPPErrorException {
        val stanza = org.jivesoftware.smack.packet.PresenceBuilder.buildPresence().build()
        val error = org.jivesoftware.smack.packet.StanzaError.getBuilder(condition).build()
        return org.jivesoftware.smack.XMPPException.XMPPErrorException(stanza, error)
    }

    @Test
    fun testVersionQueryErrorMappingC1() {
        val unsupported1 = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.UNSUPPORTED, unsupported1.reason)
        assertTrue(unsupported1.message.contains("tidak mendukung", ignoreCase = true))

        val unsupported2 = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.feature_not_implemented)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.UNSUPPORTED, unsupported2.reason)

        val forbidden1 = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.forbidden)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.FORBIDDEN, forbidden1.reason)
        assertTrue(forbidden1.message.contains("privasi", ignoreCase = true) || forbidden1.message.contains("diblokir", ignoreCase = true))

        val forbidden2 = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.not_authorized)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.FORBIDDEN, forbidden2.reason)

        val offline1 = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.item_not_found)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.OFFLINE, offline1.reason)

        val offline2 = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.recipient_unavailable)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.OFFLINE, offline2.reason)

        val remoteTimeout = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.remote_server_timeout)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.REMOTE_TIMEOUT, remoteTimeout.reason)

        val noResp = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            org.jivesoftware.smack.SmackException.NoResponseException.newWith(10_000L, null as org.jivesoftware.smack.filter.StanzaFilter?, false)
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.TIMEOUT, noResp.reason)
        assertTrue(noResp.message.contains("habis", ignoreCase = true))

        val disconnected = com.ndregil.inchat.data.network.XmppConnectionManager.mapVersionQueryError(
            org.jivesoftware.smack.SmackException.NotConnectedException()
        )
        assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.DISCONNECTED, disconnected.reason)
        assertTrue(disconnected.message.contains("terputus", ignoreCase = true))
    }

    @Test
    fun testSelectBestAvailableResourcePriorityAndOfflineC2() {
        // Higher priority available resource wins; unavailable resource with even higher priority is ignored
        val candidates = listOf(
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "alice@xmpp.today/phone",
                priority = 5,
                receivedOrder = 10L,
                isAvailable = true
            ),
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "alice@xmpp.today/desktop",
                priority = 20,
                receivedOrder = 5L,
                isAvailable = true
            ),
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "alice@xmpp.today/tablet-offline",
                priority = 50,
                receivedOrder = 30L,
                isAvailable = false
            )
        )
        assertEquals(
            "alice@xmpp.today/desktop",
            com.ndregil.inchat.data.network.XmppConnectionManager.selectBestAvailableResource(candidates)
        )

        // Tie-break same priority by latest receivedOrder
        val tied = listOf(
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "bob@xmpp.today/old",
                priority = 10,
                receivedOrder = 1L,
                isAvailable = true
            ),
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "bob@xmpp.today/new",
                priority = 10,
                receivedOrder = 99L,
                isAvailable = true
            )
        )
        assertEquals(
            "bob@xmpp.today/new",
            com.ndregil.inchat.data.network.XmppConnectionManager.selectBestAvailableResource(tied)
        )

        // No available resource -> null (caller returns OFFLINE without sending IQ)
        val offlineOnly = listOf(
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "carol@xmpp.today/phone",
                priority = 10,
                receivedOrder = 5L,
                isAvailable = false
            ),
            com.ndregil.inchat.data.network.XmppConnectionManager.Companion.PresenceCandidate(
                fullJid = "carol@xmpp.today",
                priority = 10,
                receivedOrder = 6L,
                isAvailable = true
            )
        )
        assertEquals(
            null,
            com.ndregil.inchat.data.network.XmppConnectionManager.selectBestAvailableResource(offlineOnly)
        )
    }

    @Test
    fun testSanitizeClientFieldC4() {
        val dirty = "  Gajim\u0000\n\tDesktop\u0007   Edition  "
        assertEquals("Gajim Desktop Edition", com.ndregil.inchat.data.network.ClientRegistryManager.sanitizeClientField(dirty))

        val tooLong = "A".repeat(120)
        val sanitized = com.ndregil.inchat.data.network.ClientRegistryManager.sanitizeClientField(tooLong, 64)
        assertEquals(64, sanitized.length)
    }

    @Test
    fun testVersionFallbackChainCacheRetryDiscoRegistryAndConsistencyC3C4() {
        kotlinx.coroutines.runBlocking {
            // 1. Cache hit when forceRefresh = false vs bypass when forceRefresh = true
            val cached = ClientCaps(
                clientName = "Conversations",
                version = "2.12.0",
                os = "Android 14",
                platform = ClientPlatform.ANDROID,
                source = com.ndregil.inchat.data.model.ClientCapsSource.VERSION
            )
            var iqCalls = 0
            val resFromCache = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "user@xmpp.today/Conversations.1",
                forceRefresh = false,
                existingPresenceCaps = null,
                fetchCached = { cached },
                queryVersionIq = {
                    iqCalls++
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("Conversations", "2.13.0", "Android 15")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            )
            assertTrue(resFromCache.isSuccess)
            assertEquals("2.12.0", resFromCache.getOrNull()?.version)
            assertEquals(0, iqCalls)

            var savedFresh: ClientCaps? = null
            val resForceRefresh = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "user@xmpp.today/Conversations.1",
                forceRefresh = true,
                existingPresenceCaps = null,
                fetchCached = { cached },
                queryVersionIq = {
                    iqCalls++
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("Conversations", "2.13.0", "Android 15")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, c -> savedFresh = c }
            )
            assertTrue(resForceRefresh.isSuccess)
            assertEquals("2.13.0", resForceRefresh.getOrNull()?.version)
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.VERSION, savedFresh?.source)
            assertEquals(1, iqCalls)

            // 2. Retry 1x ONLY on timeout (succeeds on 2nd attempt)
            var timeoutAttempts = 0
            val timeoutRecovered = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "gajim@xmpp.today/laptop",
                forceRefresh = true,
                existingPresenceCaps = null,
                fetchCached = { null },
                queryVersionIq = {
                    timeoutAttempts++
                    if (timeoutAttempts == 1) {
                        throw org.jivesoftware.smack.SmackException.NoResponseException.newWith(10_000L, null as org.jivesoftware.smack.filter.StanzaFilter?, false)
                    }
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("Gajim", "1.9.1", "Linux")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            )
            assertTrue(timeoutRecovered.isSuccess)
            assertEquals(2, timeoutAttempts)
            assertEquals("Gajim", timeoutRecovered.getOrNull()?.clientName)

            // 3. Definitive FORBIDDEN must NOT retry, and falls back to DISCO with "Tidak diketahui"
            var forbiddenAttempts = 0
            var savedDisco: ClientCaps? = null
            val discoFallback = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "dino@xmpp.today/pc",
                forceRefresh = true,
                existingPresenceCaps = ClientCaps(rawNode = "https://dino.im", ver = "DinoVer123", hash = "sha-1"),
                fetchCached = { null },
                queryVersionIq = {
                    forbiddenAttempts++
                    throw buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.forbidden)
                },
                queryDiscoCaps = { _, _, _, _ ->
                    ClientCaps(
                        clientName = "Dino",
                        platform = ClientPlatform.DESKTOP,
                        iconResId = com.ndregil.inchat.xmppdata.R.drawable.ic_client_dino,
                        source = com.ndregil.inchat.data.model.ClientCapsSource.DISCO
                    )
                },
                saveCached = { _, c -> savedDisco = c }
            )
            assertEquals(1, forbiddenAttempts)
            assertTrue(discoFallback.isSuccess)
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.DISCO, discoFallback.getOrNull()?.source)
            assertEquals("", discoFallback.getOrNull()?.softwareName)
            assertEquals("", discoFallback.getOrNull()?.version)
            assertEquals("", discoFallback.getOrNull()?.os)
            assertEquals(com.ndregil.inchat.data.model.VersionQueryErrorReason.FORBIDDEN, discoFallback.getOrNull()?.fallbackErrorReason)
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.DISCO, savedDisco?.source)

            // 4. DISCO failure falls back to presence node REGISTRY; failure without disco/registry is NOT cached
            val registryFallback = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "user@xmpp.today/home",
                forceRefresh = true,
                existingPresenceCaps = ClientCaps.resolveFor("", "user@xmpp.today/home", node = "http://psi-plus.com/caps", ver = "PsiVer12345"),
                fetchCached = { null },
                queryVersionIq = { throw buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable) },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            )
            assertTrue(registryFallback.isSuccess)
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.REGISTRY, registryFallback.getOrNull()?.source)
            assertEquals("Psi+", registryFallback.getOrNull()?.clientName)
            assertEquals("", registryFallback.getOrNull()?.softwareName)
            assertEquals("", registryFallback.getOrNull()?.version)
            assertEquals("", registryFallback.getOrNull()?.os)

            var cachedFailure = false
            val failedResult = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "unknown@xmpp.today/res",
                forceRefresh = true,
                existingPresenceCaps = null,
                fetchCached = { null },
                queryVersionIq = { throw buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable) },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> cachedFailure = true }
            )
            assertTrue(failedResult.isFailure)
            assertEquals(false, cachedFailure)
            assertEquals(
                com.ndregil.inchat.data.model.VersionQueryErrorReason.UNSUPPORTED,
                (failedResult.exceptionOrNull() as? com.ndregil.inchat.data.model.VersionQueryException)?.reason
            )

            // 5. C4: Verified node#ver platform/icon preserved when XEP-0092 returns a different client name
            val spoofedNameRes = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "peer@xmpp.today/gajim",
                forceRefresh = true,
                existingPresenceCaps = ClientCaps.resolveFor("", "peer@xmpp.today/gajim", node = "http://gajim.org", ver = "GajimVer1234"),
                fetchCached = { null },
                queryVersionIq = {
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("CustomFork\u0000\n", "1.0", "Linux")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            )
            assertTrue(spoofedNameRes.isSuccess)
            val spoofed = spoofedNameRes.getOrNull()!!
            assertEquals("Gajim", spoofed.clientName)
            assertEquals("CustomFork", spoofed.softwareName)
            assertEquals(ClientPlatform.DESKTOP, spoofed.platform)
            assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_gajim, spoofed.iconResId)

            // 6. C4: Business rule & standalone bot token check for XEP-0092 names
            val nonBotBySubstring = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "user@xmpp.today/res1",
                forceRefresh = true,
                existingPresenceCaps = null,
                fetchCached = { null },
                queryVersionIq = {
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("MyBotClient", "1.0", "Linux")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            ).getOrNull()!!
            assertTrue(nonBotBySubstring.platform != ClientPlatform.BOT)

            val standaloneBot = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "user@xmpp.today/res2",
                forceRefresh = true,
                existingPresenceCaps = null,
                fetchCached = { null },
                queryVersionIq = {
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("Weather Bot", "2.0", "Server")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            ).getOrNull()!!
            assertEquals(ClientPlatform.BOT, standaloneBot.platform)
            assertEquals("Jabber Bot", standaloneBot.clientName)

            val isidaVersion = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "isida@xmpp.today/bot",
                forceRefresh = true,
                existingPresenceCaps = null,
                fetchCached = { null },
                queryVersionIq = {
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply("Isida bot", "3.0", "Linux")
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            ).getOrNull()!!
            assertEquals("Isida bot", isidaVersion.clientName)
            assertEquals("Isida bot", isidaVersion.softwareName)
            assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_isida_bot, isidaVersion.iconResId)
        }
    }

    @Test
    fun testXep0092SoftwareNameSeparationAndInvariants() {
        kotlinx.coroutines.runBlocking {
            // 1. IQ returns "Conversations Fork X" with registry node "Conversations" -> clientName stays "Conversations", softwareName is "Conversations Fork X"
            val presenceConv = ClientCaps.resolveFor(
                jid = "conv@xmpp.today/phone",
                node = "https://conversations.im",
                ver = "ConvVer12345"
            )
            val iqResult = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "conv@xmpp.today/phone",
                forceRefresh = true,
                existingPresenceCaps = presenceConv,
                fetchCached = { null },
                queryVersionIq = {
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply(
                        name = "Conversations Fork X",
                        version = "9.1.3",
                        os = "Android 14"
                    )
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            )
            assertTrue(iqResult.isSuccess)
            val convCaps = iqResult.getOrNull()!!
            assertEquals("Conversations", convCaps.clientName)
            assertEquals("Conversations Fork X", convCaps.softwareName)
            assertEquals("9.1.3", convCaps.version)
            assertEquals("Android 14", convCaps.os)
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.VERSION, convCaps.source)

            // 2. IQ fails UNSUPPORTED + disco succeeds -> source == DISCO, softwareName == "", version == "", os == ""
            val discoFallback = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "dino2@xmpp.today/pc",
                forceRefresh = true,
                existingPresenceCaps = ClientCaps(rawNode = "https://dino.im", ver = "DinoVer999", hash = "sha-1"),
                fetchCached = { null },
                queryVersionIq = { throw buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable) },
                queryDiscoCaps = { _, _, _, _ ->
                    ClientCaps(
                        clientName = "Dino",
                        platform = ClientPlatform.DESKTOP,
                        source = com.ndregil.inchat.data.model.ClientCapsSource.DISCO
                    )
                },
                saveCached = { _, _ -> }
            )
            assertTrue(discoFallback.isSuccess)
            val discoCaps = discoFallback.getOrNull()!!
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.DISCO, discoCaps.source)
            assertEquals("", discoCaps.softwareName)
            assertEquals("", discoCaps.version)
            assertEquals("", discoCaps.os)

            // 3. IQ fails UNSUPPORTED + only registry -> source == REGISTRY, softwareName == "", version == "", os == ""
            val registryFallback = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = "gajim2@xmpp.today/home",
                forceRefresh = true,
                existingPresenceCaps = ClientCaps.resolveFor(
                    jid = "gajim2@xmpp.today/home",
                    node = "http://gajim.org",
                    ver = "GajimVer9999"
                ),
                fetchCached = { null },
                queryVersionIq = { throw buildXmppError(org.jivesoftware.smack.packet.StanzaError.Condition.service_unavailable) },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { _, _ -> }
            )
            assertTrue(registryFallback.isSuccess)
            val regCaps = registryFallback.getOrNull()!!
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.REGISTRY, regCaps.source)
            assertEquals("", regCaps.softwareName)
            assertEquals("", regCaps.version)
            assertEquals("", regCaps.os)

            // 4. ClientRegistryManager.putCachedCaps with PRESENCE caps must NOT overwrite fresh VERSION caps for the same JID
            val testJid = "xep92cachetest@xmpp.today/mobile"
            com.ndregil.inchat.data.network.ClientRegistryManager.clearAll(clearDatabase = false)
            com.ndregil.inchat.data.network.ClientRegistryManager.putCachedCaps(
                testJid,
                ClientCaps(
                    clientName = "Conversations",
                    softwareName = "Conversations Fork X",
                    version = "9.1.3",
                    os = "Android 14",
                    platform = ClientPlatform.ANDROID,
                    rawNode = "https://conversations.im",
                    ver = "ConvVer12345",
                    source = com.ndregil.inchat.data.model.ClientCapsSource.VERSION
                )
            )
            com.ndregil.inchat.data.network.ClientRegistryManager.putCachedCaps(
                testJid,
                ClientCaps(
                    clientName = "Conversations",
                    softwareName = "ShouldBeIgnored",
                    version = "99.0",
                    os = "FakeOS",
                    platform = ClientPlatform.ANDROID,
                    rawNode = "https://conversations.im",
                    ver = "ConvVer12345",
                    source = com.ndregil.inchat.data.model.ClientCapsSource.PRESENCE
                )
            )
            val fresh = com.ndregil.inchat.data.network.ClientRegistryManager.getFreshVersionCachedCaps(testJid)
            assertNotNull(fresh)
            assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.VERSION, fresh?.source)
            assertEquals("Conversations", fresh?.clientName)
            assertEquals("Conversations Fork X", fresh?.softwareName)
            assertEquals("9.1.3", fresh?.version)
            assertEquals("Android 14", fresh?.os)

            // 5. Long softwareName, version, and OS (> 64 chars) must NOT be truncated
            val longName = "Conversations Custom Extended Build Fork Edition With Long Identifier Name"
            val longVersion = "2.14.3+free-playstore-fcm-android15-arm64-v8a-build-20261201-release-signed-abcdef123456"
            val longOs = "Android 15 (API 35) - Custom Kernel Linux 6.6.30-android15-8-g1234567890abcdef aarch64"
            val longJid = "longver@xmpp.today/phone"
            var savedLongCaps: ClientCaps? = null
            val longResult = com.ndregil.inchat.data.network.XmppConnectionManager.executeVersionFallbackChain(
                targetFullJid = longJid,
                forceRefresh = true,
                existingPresenceCaps = presenceConv,
                fetchCached = { null },
                queryVersionIq = {
                    com.ndregil.inchat.data.network.XmppConnectionManager.Companion.VersionQueryReply(
                        name = longName,
                        version = longVersion,
                        os = longOs
                    )
                },
                queryDiscoCaps = { _, _, _, _ -> null },
                saveCached = { jid, caps ->
                    com.ndregil.inchat.data.network.ClientRegistryManager.putCachedCaps(jid, caps)
                    savedLongCaps = com.ndregil.inchat.data.network.ClientRegistryManager.getFreshVersionCachedCaps(jid)
                }
            )
            assertTrue(longResult.isSuccess)
            assertEquals(longName, longResult.getOrNull()?.softwareName)
            assertEquals(longVersion, longResult.getOrNull()?.version)
            assertEquals(longOs, longResult.getOrNull()?.os)
            assertEquals(longName, savedLongCaps?.softwareName)
            assertEquals(longVersion, savedLongCaps?.version)
            assertEquals(longOs, savedLongCaps?.os)
        }
    }

    @Test
    fun testSimpleNodeWithoutDotOrProtocolResolvesImmediately() {
        val capsGajim = ClientCaps.resolveFor(name = "", jid = "gajim@xmpp.today/1", node = "gajim")
        assertEquals("Gajim", capsGajim.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_gajim, capsGajim.iconResId)

        val capsConv = ClientCaps.resolveFor(name = "", jid = "conv@xmpp.today/1", node = "conversations")
        assertEquals("Conversations", capsConv.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_conversations, capsConv.iconResId)

        val capsPsi = ClientCaps.resolveFor(name = "", jid = "psi@xmpp.today/1", node = "psi-plus")
        assertEquals("Psi+", capsPsi.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_psi_plus, capsPsi.iconResId)
    }

    @Test
    fun testCheogramAndBlabberSuffixResolution() {
        val capsCheogram = ClientCaps.resolveFor(name = "", jid = "cheogram@xmpp.today/Cheogram Android")
        assertEquals("Cheogram", capsCheogram.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, capsCheogram.iconResId)

        val capsBlabber = ClientCaps.resolveFor(name = "", jid = "blabber@xmpp.today/blabber.im 1.0")
        assertEquals("Blabber", capsBlabber.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, capsBlabber.iconResId)
    }

    @Test
    fun testCheogramAndBlabberNodeResolution() {
        val mucJid = "inchat@conference.siacs.eu/Alice"

        // Cheogram presence node variations
        val cheo1 = ClientCaps.resolveFor(name = "", jid = mucJid, node = "https://cheogram.com/caps")
        assertEquals("Cheogram", cheo1.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, cheo1.iconResId)

        val cheo2 = ClientCaps.resolveFor(name = "", jid = mucJid, node = "http://cheogram.com")
        assertEquals("Cheogram", cheo2.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, cheo2.iconResId)

        val cheo3 = ClientCaps.resolveFor(name = "", jid = mucJid, node = "com.cheogram.android")
        assertEquals("Cheogram", cheo3.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, cheo3.iconResId)

        // Blabber presence node variations
        val blab1 = ClientCaps.resolveFor(name = "", jid = mucJid, node = "http://blabber.im")
        assertEquals("Blabber", blab1.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, blab1.iconResId)

        val blab2 = ClientCaps.resolveFor(name = "", jid = mucJid, node = "https://blabber.im/caps")
        assertEquals("Blabber", blab2.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, blab2.iconResId)

        val blab3 = ClientCaps.resolveFor(name = "", jid = mucJid, node = "im.blabber.blabber")
        assertEquals("Blabber", blab3.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, blab3.iconResId)
    }

    @Test
    fun testExactIconResTokenFallback() {
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("blabber.im"))
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("blabber.im 1.0"))
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("Cheogram Android"))
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("cheogram.com"))
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_conversations, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("Conversations 2.12.0"))
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_gajim, com.ndregil.inchat.data.network.ClientRegistryManager.resolveExactIconRes("Gajim Nightly"))
    }

    @Test
    fun testEnrichedPackageAndDomainNodePatterns() {
        val mucJid = "room@conference.example.org/user"

        val blabber = ClientCaps.resolveFor(name = "", jid = mucJid, node = "de.pixart.messenger")
        assertEquals("Blabber", blabber.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_blabber, blabber.iconResId)

        val monocles = ClientCaps.resolveFor(name = "", jid = mucJid, node = "de.monocles.chat")
        assertEquals("Monocles", monocles.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_monocles, monocles.iconResId)

        val conversations = ClientCaps.resolveFor(name = "", jid = mucJid, node = "eu.siacs.conversations")
        assertEquals("Conversations", conversations.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_conversations, conversations.iconResId)

        val gajim = ClientCaps.resolveFor(name = "", jid = mucJid, node = "org.gajim.Gajim")
        assertEquals("Gajim", gajim.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_gajim, gajim.iconResId)

        val cheogram = ClientCaps.resolveFor(name = "", jid = mucJid, node = "https://cheogram.com")
        assertEquals("Cheogram", cheogram.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, cheogram.iconResId)
    }

    @Test
    fun testCapsRevisionDeduplication() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager
        mgr.clearAll(clearDatabase = false)
        val testJid = "dedup@xmpp.today/phone"
        val caps = ClientCaps(
            clientName = "Monocles",
            platform = ClientPlatform.ANDROID,
            rawNode = "https://monocles.chat",
            ver = "MonoclesVer1=",
            iconResId = com.ndregil.inchat.xmppdata.R.drawable.ic_client_monocles
        )

        val revBefore = mgr.capsRevision.value
        mgr.putCachedCaps(testJid, caps)
        val revAfterFirst = mgr.capsRevision.value
        assertTrue(revAfterFirst > revBefore)

        // Writing the exact same caps again must not bump capsRevision
        mgr.putCachedCaps(testJid, caps)
        val revAfterDuplicate = mgr.capsRevision.value
        assertEquals(revAfterFirst, revAfterDuplicate)
    }

    @Test
    fun testCanonicalVerCacheSharingFromVersionResolution() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager
        mgr.clearAll(clearDatabase = false)
        val node = "https://cheogram.com/caps"
        val ver = "SharedCheogramVer=="

        mgr.putCachedCaps(
            "alice@xmpp.today/cheo",
            ClientCaps(
                clientName = "Cheogram",
                softwareName = "Cheogram Android Fork",
                version = "2.15.0",
                os = "Android 15",
                platform = ClientPlatform.ANDROID,
                rawNode = node,
                ver = ver,
                hash = "sha-1",
                features = listOf("jabber:iq:version"),
                source = com.ndregil.inchat.data.model.ClientCapsSource.VERSION
            )
        )

        val peerShared = mgr.getCachedCaps(jid = "bob@xmpp.today/other", ver = ver, node = node, hash = "sha-1")
        assertNotNull(peerShared)
        assertEquals("Cheogram", peerShared?.clientName)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, peerShared?.iconResId)
        assertEquals("", peerShared?.version)
        assertEquals("", peerShared?.os)
        assertEquals("", peerShared?.softwareName)
    }

    @Test
    fun testResolveForPreservesCachedMetadataWhenDefinitionMatched() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager
        mgr.clearAll(clearDatabase = false)
        val jid = "cachedmeta@xmpp.today/mobile"
        val node = "https://conversations.im"
        val ver = "MetaVer99="

        mgr.putCachedCaps(
            jid,
            ClientCaps(
                clientName = "Conversations",
                softwareName = "Conversations",
                version = "2.16.1",
                os = "Android 14",
                platform = ClientPlatform.ANDROID,
                rawNode = node,
                ver = ver,
                features = listOf("eu.siacs.conversations.axolotl", "urn:xmpp:jingle:1"),
                source = com.ndregil.inchat.data.model.ClientCapsSource.VERSION
            )
        )

        val resolved = ClientCaps.resolveFor(name = "", jid = jid, node = node, ver = ver)
        assertEquals("Conversations", resolved.clientName)
        assertEquals("2.16.1", resolved.version)
        assertEquals("Android 14", resolved.os)
        assertEquals(com.ndregil.inchat.data.model.ClientCapsSource.VERSION, resolved.source)
        assertTrue(resolved.features.contains("eu.siacs.conversations.axolotl"))
    }

    @Test
    fun testIsKnownNodeOrNameFastPath() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager
        assertTrue(mgr.isKnownNodeOrName("https://cheogram.com/caps"))
        assertTrue(mgr.isKnownNodeOrName("blabber.im"))
        assertTrue(mgr.isKnownNodeOrName("de.monocles.chat"))
        assertTrue(!mgr.isKnownNodeOrName("completely.unknown.custom.node/xyz"))
    }

    @Test
    fun testInferPlatformFromOsAndIdentityTypes() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager
        assertEquals(ClientPlatform.DESKTOP, mgr.inferPlatformFromIdentity(softwareName = "CustomClient", os = "Windows 11"))
        assertEquals(ClientPlatform.DESKTOP, mgr.inferPlatformFromIdentity(softwareName = "CustomClient", os = "Linux x86_64"))
        assertEquals(ClientPlatform.DESKTOP, mgr.inferPlatformFromIdentity(softwareName = "CustomClient", os = "macOS 15.1"))
        assertEquals(ClientPlatform.ANDROID, mgr.inferPlatformFromIdentity(softwareName = "CustomClient", os = "Android 14"))
        assertEquals(ClientPlatform.IOS, mgr.inferPlatformFromIdentity(softwareName = "CustomClient", os = "iOS 17.4"))
    }

    @Test
    fun testFromDiscoverInfoPlatformAndMultiIdentityResolution() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager

        // 1. Unknown client with category="client", type="pc" -> DESKTOP even without recognizable client name
        val pcInfo = org.jivesoftware.smackx.disco.packet.DiscoverInfo().apply {
            addIdentity(org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("client", "MyCustomPcFork", "pc"))
            addFeature("http://jabber.org/protocol/disco#info")
        }
        val pcCaps = mgr.fromDiscoverInfo(pcInfo, jid = "user@xmpp.today/desktop")
        assertNotNull(pcCaps)
        assertEquals(ClientPlatform.DESKTOP, pcCaps?.platform)
        assertEquals("MyCustomPcFork", pcCaps?.clientName)

        // 2. Unknown client with category="client", type="phone" and blank identity name -> ANDROID platform still resolved
        val phoneInfo = org.jivesoftware.smackx.disco.packet.DiscoverInfo().apply {
            addIdentity(org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("client", "", "phone"))
            addFeature("http://jabber.org/protocol/disco#info")
        }
        val phoneCaps = mgr.fromDiscoverInfo(phoneInfo, jid = "user@xmpp.today/phone")
        assertNotNull(phoneCaps)
        assertEquals(ClientPlatform.ANDROID, phoneCaps?.platform)

        // 3. Multi-identity response where first identity is generic pubsub/account and second is "Cheogram Android"
        val cheogramMultiInfo = org.jivesoftware.smackx.disco.packet.DiscoverInfo().apply {
            addIdentity(org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("account", "Registered User", "registered"))
            addIdentity(org.jivesoftware.smackx.disco.packet.DiscoverInfo.Identity("client", "Cheogram Android", "phone"))
        }
        val cheogramCaps = mgr.fromDiscoverInfo(cheogramMultiInfo, jid = "room@conference.xmpp.today/User")
        assertNotNull(cheogramCaps)
        assertEquals("Cheogram", cheogramCaps?.clientName)
        assertEquals(ClientPlatform.ANDROID, cheogramCaps?.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, cheogramCaps?.iconResId)
    }

    @Test
    fun testContactEntityRestoresCheogramFromClientCapsNameWithoutNode() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager
        mgr.clearAll(clearDatabase = false)

        val entity = com.ndregil.inchat.data.local.entity.ContactEntity(
            jid = "cheouser@xmpp.today",
            name = "Cheo User",
            clientCapsNode = "",
            clientCapsVer = "",
            clientCapsName = "Cheogram"
        )
        val restored = entity.toModel()
        assertEquals("Cheogram", restored.clientCaps.clientName)
        assertEquals(ClientPlatform.ANDROID, restored.clientCaps.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, restored.clientCaps.iconResId)
    }

    @Test
    fun testAdditionalCheogramNodeVariants() {
        val mucJid = "room@conference.xmpp.today/Cheo"

        val httpCaps = ClientCaps.resolveFor(name = "", jid = mucJid, node = "http://cheogram.com/caps")
        assertEquals("Cheogram", httpCaps.clientName)
        assertEquals(ClientPlatform.ANDROID, httpCaps.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, httpCaps.iconResId)

        val cheogramAndroidNode = ClientCaps.resolveFor(name = "", jid = mucJid, node = "cheogram-android")
        assertEquals("Cheogram", cheogramAndroidNode.clientName)
        assertEquals(ClientPlatform.ANDROID, cheogramAndroidNode.platform)
        assertEquals(com.ndregil.inchat.xmppdata.R.drawable.ic_client_cheogram, cheogramAndroidNode.iconResId)
    }

    @Test
    fun testUnregisteredGenericResourcesDoNotFakeClientIcons() {
        val mgr = com.ndregil.inchat.data.network.ClientRegistryManager

        val desktopGeneric = ClientCaps.resolveFor(name = "", jid = "user@xmpp.today/desktop", node = "")
        assertEquals(null, desktopGeneric.iconResId)
        assertEquals("", desktopGeneric.clientName)
        assertEquals(ClientPlatform.DESKTOP, mgr.inferPlatformFromResource("user@xmpp.today/desktop"))

        val androidGeneric = ClientCaps.resolveFor(name = "", jid = "user@xmpp.today/android", node = "")
        assertEquals(null, androidGeneric.iconResId)
        assertEquals("", androidGeneric.clientName)
        assertEquals(ClientPlatform.ANDROID, mgr.inferPlatformFromResource("user@xmpp.today/android"))

        val iosGeneric = ClientCaps.resolveFor(name = "", jid = "user@xmpp.today/iPhone", node = "")
        assertEquals(null, iosGeneric.iconResId)
        assertEquals("", iosGeneric.clientName)
        assertEquals(ClientPlatform.IOS, mgr.inferPlatformFromResource("user@xmpp.today/iPhone"))

        // MUC nickname must never be treated as a device resource
        assertEquals(ClientPlatform.UNKNOWN, mgr.inferPlatformFromResource("room@conference.xmpp.today/desktop"))
        assertEquals(ClientPlatform.UNKNOWN, mgr.inferPlatformFromResource("room@conference.xmpp.today/android"))
    }
}

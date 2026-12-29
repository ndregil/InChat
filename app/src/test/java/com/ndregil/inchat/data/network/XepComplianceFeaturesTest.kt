package com.ndregil.inchat.data.network

import com.ndregil.inchat.core.Xep0245SlashMeHelper
import com.ndregil.inchat.data.model.XmppMessage
import org.jivesoftware.smack.packet.MessageBuilder
import org.jivesoftware.smack.packet.StanzaError
import org.jivesoftware.smack.packet.StandardExtensionElement
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smackx.pubsub.AccessModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.jxmpp.jid.impl.JidCreate

class XepComplianceFeaturesTest {

    @Test
    fun xep0245_slashMeHelperDetectsAndFormatsActionCommands() {
        assertTrue(Xep0245SlashMeHelper.isSlashMeCommand("/me waves hello"))
        assertTrue(Xep0245SlashMeHelper.isSlashMeCommand("  /me stretches"))
        assertFalse(Xep0245SlashMeHelper.isSlashMeCommand("/me"))
        assertFalse(Xep0245SlashMeHelper.isSlashMeCommand("/me "))
        assertFalse(Xep0245SlashMeHelper.isSlashMeCommand("/meeting starts soon"))
        assertFalse(Xep0245SlashMeHelper.isSlashMeCommand("Hello everyone"))

        assertEquals("waves hello", Xep0245SlashMeHelper.extractActionText("/me waves hello"))
        assertEquals("* Budi waves hello", Xep0245SlashMeHelper.formatDisplayAction("Budi", "/me waves hello"))
        assertEquals("* User stretches", Xep0245SlashMeHelper.formatPreviewText("", "  /me stretches"))
    }

    @Test
    fun xep0249_directInviteParserExtractsAttributesSafely() {
        val rawXml = "<x xmlns='jabber:x:conference' jid='dev@conference.example.com' password='secret&amp;1' reason='Join &quot;sprint&quot;!' continue='true'/>"
        val invite = Xep0249DirectInviteManager.parseExtensionXml(
            rawXml = rawXml,
            inviterJid = "alice@example.com",
            accountJid = "bob@example.com",
            inviteId = "inv-1",
            receivedAt = 123456L
        )

        assertNotNull(invite)
        assertEquals("dev@conference.example.com", invite!!.roomJid)
        assertEquals("alice@example.com", invite.fromJid)
        assertEquals("secret&1", invite.password)
        assertEquals("Join \"sprint\"!", invite.reason)
        assertTrue(invite.isContinue)
        assertEquals("inv-1", invite.id)

        assertNull(
            Xep0249DirectInviteManager.parseExtensionXml(
                rawXml = "<x xmlns='jabber:x:conference' reason='No jid'/>",
                inviterJid = "alice@example.com",
                accountJid = "bob@example.com"
            )
        )
    }

    @Test
    fun xep0249_isValidBareJidRejectsMalformedInputs() {
        assertTrue(Xep0249DirectInviteManager.isValidBareJid("alice@example.com"))
        assertTrue(Xep0249DirectInviteManager.isValidBareJid("alice@example.com/phone"))
        assertTrue(Xep0249DirectInviteManager.isValidBareJid("user@localhost"))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid(""))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid("@"))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid("alice@"))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid("@example.com"))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid("a b@example.com"))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid("alice@domain"))
        assertFalse(Xep0249DirectInviteManager.isValidBareJid("a@b@example.com"))
    }

    @Test
    fun xep0045_parseMediatedInviteExtractsRoomInviterPasswordAndReason() {
        val mucUser = org.jivesoftware.smackx.muc.packet.MUCUser().apply {
            password = "secret"
            invite = org.jivesoftware.smackx.muc.packet.MUCUser.Invite(
                "Please join",
                JidCreate.entityFrom("alice@example.com/desktop"),
                JidCreate.entityBareFrom("bob@example.com")
            )
        }
        val msg = MessageBuilder.buildMessage("inv-med-1")
            .from(JidCreate.entityBareFrom("team@conference.example.com"))
            .to(JidCreate.entityBareFrom("bob@example.com"))
            .addExtension(mucUser)
            .build()

        val invite = Xep0249DirectInviteManager.parseMediatedInvite(msg, "bob@example.com", receivedAt = 999L)
        assertNotNull(invite)
        assertEquals("team@conference.example.com", invite!!.roomJid)
        assertEquals("alice@example.com", invite.fromJid)
        assertEquals("secret", invite.password)
        assertEquals("Please join", invite.reason)
        assertTrue(invite.isMediated)
        assertEquals("inv-med-1", invite.id)
    }

    @Test
    fun xep0249_staleInviteCutoffAllowsOfflineInvitesWithin24Hours() {
        val now = 100_000_000L
        assertFalse(Xep0249DirectInviteManager.isStaleInviteTimestamp(null, now))
        assertFalse(Xep0249DirectInviteManager.isStaleInviteTimestamp(now - 3_600_000L, now))
        assertFalse(Xep0249DirectInviteManager.isStaleInviteTimestamp(now - 23 * 3_600_000L, now))
        assertTrue(Xep0249DirectInviteManager.isStaleInviteTimestamp(now - 25 * 3_600_000L, now))
    }

    @Test
    fun xep0410_classifyMucSelfPingConditionFollowsSpec() {
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.JOINED,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.service_unavailable)
        )
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.JOINED,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.feature_not_implemented)
        )
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.NOT_IN_ROOM,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.item_not_found)
        )
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.NOT_IN_ROOM,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.not_acceptable)
        )
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.NOT_IN_ROOM,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.registration_required)
        )
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.NOT_IN_ROOM,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.forbidden)
        )
        assertEquals(
            MultiUserChatManager.Companion.SelfPingOutcome.INDETERMINATE,
            MultiUserChatManager.classifyMucSelfPingCondition(StanzaError.Condition.remote_server_timeout)
        )
    }

    @Test
    fun xep0308_mucListenerExtractsReplaceIdAndTriggersCorrection() {
        var correctedOriginalId: String? = null
        var correctedNewBody: String? = null
        val listener = MucMessageListener(
            roomJid = "room@conference.example.com",
            myNicknameProvider = { "andi" },
            onMessageProcessed = {},
            onMessageCorrection = { _, _, _, originalId, newBody, _ ->
                correctedOriginalId = originalId
                correctedNewBody = newBody
            }
        )

        val stanza = MessageBuilder.buildMessage("edit_stanza_2")
            .from(JidCreate.entityFullFrom("room@conference.example.com/andi"))
            .ofType(org.jivesoftware.smack.packet.Message.Type.groupchat)
            .setBody("Teks yang sudah diperbaiki")
            .addExtension(
                StandardExtensionElement.builder("replace", "urn:xmpp:message-correct:0")
                    .addAttribute("id", "orig_stanza_1")
                    .build()
            )
            .build()

        assertEquals("orig_stanza_1", MucMessageListener.extractReplaceId(stanza))
        listener.processMessage(stanza)

        assertEquals("orig_stanza_1", correctedOriginalId)
        assertEquals("Teks yang sudah diperbaiki", correctedNewBody)

        val editedMsg = XmppMessage(
            id = "orig_stanza_1",
            roomJid = "room@conference.example.com",
            senderJid = "andi@example.com",
            senderNickname = "andi",
            body = "Teks yang sudah diperbaiki",
            timestamp = 1000L,
            isMine = true,
            isEdited = true,
            editedAt = 2000L
        )
        assertTrue(editedMsg.isEdited)
        assertEquals(2000L, editedMsg.editedAt)
    }

    @Test
    fun xep0234AndXep0261_detectsJingleFileTransferXml() {
        val jingleFtIqXml = """
            <jingle xmlns='urn:xmpp:jingle:1' action='session-initiate' sid='ft-sid-1'>
              <content creator='initiator' name='a-file'>
                <description xmlns='urn:xmpp:jingle:apps:file-transfer:5'>
                  <file><name>dokumen.pdf</name><size>1024</size></file>
                </description>
                <transport xmlns='urn:xmpp:jingle:transports:ibb:1' block-size='4096' sid='ibb-1'/>
              </content>
            </jingle>
        """.trimIndent()

        assertTrue(JingleFileTransferManager.isFileTransferJingleXml(jingleFtIqXml))
        assertFalse(JingleFileTransferManager.isFileTransferJingleXml("<jingle xmlns='urn:xmpp:jingle:1'><content><description xmlns='urn:xmpp:jingle:apps:rtp:1'/></content></jingle>"))
    }

    @Test
    fun xep0049AndXep0223_serializePrivatePrefsAndPublishOptions() {
        val prefs = Xep0049PrivateStorageManager.InChatPrivatePrefsData(
            customNote = "Catatan & <penting>",
            pinnedRooms = listOf("lounge@conference.example.com", "lounge@conference.example.com"),
            updatedAt = 9999L
        )
        val xml = prefs.toXML().toString()
        assertTrue(xml.contains("xmlns='storage:inchat:prefs'"))
        assertTrue(xml.contains("Catatan &amp; &lt;penting&gt;"))
        assertTrue(xml.contains("lounge@conference.example.com"))

        val iq = Xep0223PubSubHelper.buildPublishWithOptionsIq(
            nodeName = Xep0049PrivateStorageManager.PEP_NODE_INCHAT_PREFS,
            itemId = "current",
            innerPayloadXml = xml,
            accessModel = AccessModel.whitelist,
            persistItems = true
        )
        val iqXml = iq.toXML(XmlEnvironment.EMPTY).toString()
        assertTrue(iqXml.contains("pubsub#publish-options"))
        assertTrue(iqXml.contains("<value>whitelist</value>"))
        assertTrue(iqXml.contains("<value>true</value>"))
        assertTrue(iqXml.contains("urn:xmpp:inchat:prefs:0"))
    }

    @Test
    fun xep0402_compatFeatureAndAutoJoinRoundTripAreSpecCompliant() {
        assertEquals("urn:xmpp:bookmarks:1#compat", Xep0402BookmarksManager.FEATURE_BOOKMARKS_COMPAT)

        val disabledXml = Xep0402BookmarksManager.buildConferenceXml(
            name = "Dev & Ops",
            autoJoin = false,
            nick = org.jxmpp.jid.parts.Resourcepart.from("tester"),
            password = null
        )
        assertTrue(disabledXml.contains("autojoin='false'"))
        val parsedDisabled = Xep0402BookmarksManager.parseConferenceItem("dev@conference.example.com", disabledXml)
        assertNotNull(parsedDisabled)
        assertFalse(parsedDisabled!!.isAutoJoin)
        assertEquals("Dev & Ops", parsedDisabled.name)
        assertEquals("tester", parsedDisabled.nickname?.toString())

        val enabledSelfClosing = "<b:conference xmlns:b='urn:xmpp:bookmarks:1' name=\"Lobby\" autojoin = \"true\" />"
        val parsedEnabled = Xep0402BookmarksManager.parseConferenceItem("lobby@conference.example.com", enabledSelfClosing)
        assertNotNull(parsedEnabled)
        assertTrue(parsedEnabled!!.isAutoJoin)

        val missingAttr = "<conference xmlns='urn:xmpp:bookmarks:1' name='Quiet'/>"
        val parsedMissing = Xep0402BookmarksManager.parseConferenceItem("quiet@conference.example.com", missingAttr)
        assertNotNull(parsedMissing)
        assertFalse(parsedMissing!!.isAutoJoin)
    }

    @Test
    fun xep0402_directPubSubIqBuildersAndXmlParserWorkWithoutLeafNodeDisco() {
        val roomJid = JidCreate.entityBareFrom("ops@conference.example.com")
        val nick = org.jxmpp.jid.parts.Resourcepart.from("admin")
        val confXmlOff = Xep0402BookmarksManager.buildConferenceXml(
            name = "Ops & Alert",
            autoJoin = false,
            nick = nick,
            password = "p&w"
        )

        val withOpts = Xep0402BookmarksManager.buildPublishBookmarkIq(roomJid, confXmlOff)
        val withOptsXml = withOpts.toXML(XmlEnvironment.EMPTY).toString()
        assertTrue(withOptsXml.contains("<publish node='urn:xmpp:bookmarks:1'>"))
        assertTrue(withOptsXml.contains("<item id='ops@conference.example.com'>"))
        assertTrue(withOptsXml.contains("autojoin='false'"))
        assertTrue(withOptsXml.contains("<publish-options>"))
        assertTrue(withOptsXml.contains("<value>whitelist</value>"))

        val plainPublish = Xep0402BookmarksManager.buildPlainPublishBookmarkIq(roomJid, confXmlOff)
        val plainXml = plainPublish.toXML(XmlEnvironment.EMPTY).toString()
        assertTrue(plainXml.contains("<publish node='urn:xmpp:bookmarks:1'>"))
        assertTrue(plainXml.contains("autojoin='false'"))
        assertFalse(plainXml.contains("publish-options"))

        val retract = Xep0402BookmarksManager.buildRetractBookmarkIq(roomJid)
        val retractXml = retract.toXML(XmlEnvironment.EMPTY).toString()
        assertTrue(retractXml.contains("<retract node='urn:xmpp:bookmarks:1' notify='true'>"))
        assertTrue(retractXml.contains("<item id='ops@conference.example.com'/>"))

        val pubSubResponseXml = """
            <pubsub xmlns='http://jabber.org/protocol/pubsub'>
              <items node='urn:xmpp:bookmarks:1'>
                <item id='ops@conference.example.com'>
                  <conference xmlns='urn:xmpp:bookmarks:1' name='Ops &amp; Alert' autojoin='false'>
                    <nick>admin</nick>
                    <password>p&amp;w</password>
                  </conference>
                </item>
                <item id='lobby@conference.example.com'>
                  <b:conference xmlns:b='urn:xmpp:bookmarks:1' name='Lobby' autojoin='1'/>
                </item>
              </items>
            </pubsub>
        """.trimIndent()
        val parsed = Xep0402BookmarksManager.parseBookmarksFromPubSubXml(pubSubResponseXml)
        assertEquals(2, parsed.size)
        assertEquals("ops@conference.example.com", parsed[0].jid.toString())
        assertFalse(parsed[0].isAutoJoin)
        assertEquals("Ops & Alert", parsed[0].name)
        assertEquals("admin", parsed[0].nickname?.toString())
        assertEquals("p&w", parsed[0].password)
        assertEquals("lobby@conference.example.com", parsed[1].jid.toString())
        assertTrue(parsed[1].isAutoJoin)
    }

    @Test
    fun xep0402_unsupportedConditionsExcludeNodeNotFoundAndTransientErrors() {
        assertTrue(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(StanzaError.Condition.service_unavailable))
        assertTrue(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(StanzaError.Condition.feature_not_implemented))
        assertFalse(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(StanzaError.Condition.item_not_found))
        assertFalse(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(StanzaError.Condition.not_acceptable))
        assertFalse(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(StanzaError.Condition.conflict))
        assertFalse(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(StanzaError.Condition.bad_request))
        assertFalse(Xep0402BookmarksManager.isPepNodeUnsupportedCondition(null))
    }

    @Test
    fun xep0352_resolveDesiredActiveKeepsStreamActiveInForegroundOrDuringCall() {
        assertEquals("urn:xmpp:csi:0", Xep0352CsiManager.NS_CSI)
        assertTrue(Xep0352CsiManager.resolveDesiredActive(isAppInForeground = true, hasActiveCall = false))
        assertTrue(Xep0352CsiManager.resolveDesiredActive(isAppInForeground = true, hasActiveCall = true))
        assertTrue(Xep0352CsiManager.resolveDesiredActive(isAppInForeground = false, hasActiveCall = true))
        assertFalse(Xep0352CsiManager.resolveDesiredActive(isAppInForeground = false, hasActiveCall = false))
    }

    @Test
    fun xep0352_shouldSendStateEnforcesSupportAuthDeduplicationAndForceSync() {
        assertFalse(
            Xep0352CsiManager.shouldSendState(
                isServerSupported = false,
                isAuthenticated = true,
                lastSentActive = null,
                desiredActive = false
            )
        )
        assertFalse(
            Xep0352CsiManager.shouldSendState(
                isServerSupported = true,
                isAuthenticated = false,
                lastSentActive = null,
                desiredActive = false
            )
        )
        assertTrue(
            Xep0352CsiManager.shouldSendState(
                isServerSupported = true,
                isAuthenticated = true,
                lastSentActive = null,
                desiredActive = false
            )
        )
        assertFalse(
            Xep0352CsiManager.shouldSendState(
                isServerSupported = true,
                isAuthenticated = true,
                lastSentActive = false,
                desiredActive = false
            )
        )
        assertTrue(
            Xep0352CsiManager.shouldSendState(
                isServerSupported = true,
                isAuthenticated = true,
                lastSentActive = false,
                desiredActive = true
            )
        )
        assertTrue(
            Xep0352CsiManager.shouldSendState(
                isServerSupported = true,
                isAuthenticated = true,
                lastSentActive = true,
                desiredActive = true,
                forceSync = true
            )
        )
    }

    @Test
    fun xep0352_csiManagersRemainIsolatedPerAccount() {
        val managerA = Xep0352CsiManager(XmppConnectionManager(), "alice@example.com")
        val managerB = Xep0352CsiManager(XmppConnectionManager(), "bob@example.org")

        assertFalse(managerA.isSupported.value)
        assertFalse(managerB.isSupported.value)
        assertNull(managerA.currentStateActive.value)
        assertNull(managerB.currentStateActive.value)

        // Release one account manager; the other remains independently usable/resettable.
        managerA.release()
        managerB.reset()
        assertFalse(managerA.syncState(desiredActive = true))
        assertFalse(managerB.checkServerSupport())
        assertNull(managerB.currentStateActive.value)
    }

    @Test
    fun mucPresence_realJidShownOnlyForModeratorsAndExcludesRoomJid() {
        val room = "lounge@conference.example.com"

        assertNull(MultiUserChatManager.extractDistinctRealJid(null, room))
        assertNull(MultiUserChatManager.extractDistinctRealJid("", room))
        assertNull(MultiUserChatManager.extractDistinctRealJid("not-a-jid", room))
        assertNull(MultiUserChatManager.extractDistinctRealJid("$room/andi", room))
        assertEquals("andi@example.com/phone", MultiUserChatManager.extractDistinctRealJid("andi@example.com/phone", room))
        assertEquals("andi@example.com", MultiUserChatManager.extractDistinctRealJid("andi@example.com", room))

        assertEquals(
            "andi (andi@example.com/phone)",
            MultiUserChatManager.formatPresenceDisplayNick(
                nick = "andi",
                realJid = "andi@example.com/phone",
                isSelfModerator = true,
                roomBareJid = room
            )
        )
        assertEquals(
            "andi",
            MultiUserChatManager.formatPresenceDisplayNick(
                nick = "andi",
                realJid = "andi@example.com/phone",
                isSelfModerator = false,
                roomBareJid = room
            )
        )
        assertEquals(
            "andi",
            MultiUserChatManager.formatPresenceDisplayNick(
                nick = "andi",
                realJid = "$room/andi",
                isSelfModerator = true,
                roomBareJid = room
            )
        )
    }
}

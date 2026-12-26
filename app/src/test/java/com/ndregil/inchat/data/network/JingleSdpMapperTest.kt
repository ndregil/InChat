package com.ndregil.inchat.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class JingleSdpMapperTest {

    private val sampleAudioVideoOfferSdp = """
        v=0
        o=- 729182371923 2 IN IP4 127.0.0.1
        s=-
        t=0 0
        a=group:BUNDLE audio video
        a=extmap-allow-mixed
        a=msid-semantic: WMS inchat-stream
        m=audio 9 UDP/TLS/RTP/SAVPF 111 0
        c=IN IP4 0.0.0.0
        a=rtcp:9 IN IP4 0.0.0.0
        a=ice-ufrag:ufragAudio1
        a=ice-pwd:pwdAudioSecret1234567890
        a=ice-options:trickle
        a=fingerprint:sha-256 AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99
        a=setup:actpass
        a=mid:audio
        a=extmap:1 urn:ietf:params:rtp-hdrext:ssrc-audio-level
        a=sendrecv
        a=rtcp-mux
        a=rtpmap:111 opus/48000/2
        a=fmtp:111 minptime=10;useinbandfec=1
        a=rtpmap:0 PCMU/8000
        a=ssrc:12345678 cname:inchat-cname-1
        m=video 9 UDP/TLS/RTP/SAVPF 96
        c=IN IP4 0.0.0.0
        a=rtcp:9 IN IP4 0.0.0.0
        a=ice-ufrag:ufragVideo1
        a=ice-pwd:pwdVideoSecret1234567890
        a=ice-options:trickle
        a=fingerprint:sha-256 AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99
        a=setup:actpass
        a=mid:video
        a=extmap:2 urn:ietf:params:rtp-hdrext:tof-offset
        a=sendrecv
        a=rtcp-mux
        a=rtpmap:96 VP8/90000
        a=rtcp-fb:96 goog-remb
        a=rtcp-fb:96 nack pli
        a=ssrc:87654321 cname:inchat-cname-1
    """.trimIndent().replace("\n", "\r\n")

    @Test
    fun sdpToJingleAndBackPreservesAudioVideoDtlsAndIce() {
        val jingleContents = JingleSdpMapper.sdpToJingleContentsXml(sampleAudioVideoOfferSdp, isOffer = true)
        assertTrue(jingleContents.contains("<content creator='initiator' name='audio' senders='both'>"))
        assertTrue(jingleContents.contains("<content creator='initiator' name='video' senders='both'>"))
        assertTrue(jingleContents.contains("ufrag='ufragAudio1'"))
        assertTrue(jingleContents.contains("pwd='pwdVideoSecret1234567890'"))
        assertTrue(jingleContents.contains("<fingerprint xmlns='urn:xmpp:jingle:apps:dtls:0' hash='sha-256' setup='actpass'>"))
        assertTrue(jingleContents.contains("<group xmlns='urn:xmpp:jingle:apps:grouping:0' semantics='BUNDLE'>"))
        assertTrue(jingleContents.contains("<rtcp-mux/>"))

        val wrappedJingle = "<jingle xmlns='urn:xmpp:jingle:1' action='session-initiate' sid='call-1'>$jingleContents</jingle>"
        val parsed = JingleSdpMapper.jingleToSdpAndCandidates(wrappedJingle, isRemoteOffer = true)

        assertTrue(parsed.hasWebRtcTransport)
        assertEquals(listOf("audio", "video"), parsed.mediaTypes)
        assertTrue(parsed.sdp.contains("a=group:BUNDLE audio video"))
        assertTrue(parsed.sdp.contains("m=audio 9 UDP/TLS/RTP/SAVPF 111 0"))
        assertTrue(parsed.sdp.contains("m=video 9 UDP/TLS/RTP/SAVPF 96"))
        assertTrue(parsed.sdp.contains("a=ice-ufrag:ufragAudio1"))
        assertTrue(parsed.sdp.contains("a=ice-pwd:pwdVideoSecret1234567890"))
        assertTrue(parsed.sdp.contains("a=fingerprint:sha-256 AA:BB:CC:DD"))
        assertTrue(parsed.sdp.contains("a=rtpmap:111 opus/48000/2"))
        assertTrue(parsed.sdp.contains("a=fmtp:111 minptime=10;useinbandfec=1"))
        assertTrue(parsed.sdp.contains("a=rtcp-fb:96 nack pli"))
        assertTrue(parsed.sdp.contains("a=ssrc:12345678 cname:inchat-cname-1"))
    }

    @Test
    fun extractIceCredentialsFromSdpReadsPerMidCredentials() {
        val creds = JingleSdpMapper.extractIceCredentialsFromSdp(sampleAudioVideoOfferSdp)
        assertEquals("ufragAudio1", creds["audio"]?.ufrag)
        assertEquals("pwdAudioSecret1234567890", creds["audio"]?.pwd)
        assertEquals("ufragVideo1", creds["video"]?.ufrag)
        assertEquals("pwdVideoSecret1234567890", creds["video"]?.pwd)
    }

    @Test
    fun transportInfoCandidateRoundTripPreservesSrflxAttributes() {
        val rawCand = "candidate:842163049 1 udp 1677729535 203.0.113.10 54321 typ srflx raddr 192.168.1.5 rport 54321 generation 0"
        val xml = JingleSdpMapper.candidateToTransportInfoXml(
            sdpMid = "video",
            candidateSdp = rawCand,
            ufrag = "ufragVideo1",
            pwd = "pwdVideoSecret1234567890"
        )
        assertNotNull(xml)
        val iqXml = "<jingle xmlns='urn:xmpp:jingle:1' action='transport-info' sid='call-1'>$xml</jingle>"
        val parsed = JingleSdpMapper.parseTransportInfoCandidates(iqXml, mapOf("audio" to 0, "video" to 1))

        assertEquals(1, parsed.size)
        assertEquals("video", parsed[0].sdpMid)
        assertEquals(1, parsed[0].sdpMLineIndex)
        assertTrue(parsed[0].candidateLine.contains("203.0.113.10 54321 typ srflx raddr 192.168.1.5 rport 54321"))
    }

    @Test
    fun legacyJingleWithoutTransportIsMarkedNonWebRtc() {
        val legacy = """
            <jingle xmlns='urn:xmpp:jingle:1' action='session-initiate' sid='legacy-1'>
                <content creator='initiator' name='audio'>
                    <description xmlns='urn:xmpp:jingle:apps:rtp:1' media='audio'>
                        <payload-type id='96' name='OPUS' clockrate='48000'/>
                    </description>
                </content>
            </jingle>
        """.trimIndent()
        val parsed = JingleSdpMapper.jingleToSdpAndCandidates(legacy, isRemoteOffer = true)
        assertFalse(parsed.hasWebRtcTransport)
        assertEquals(listOf("audio"), parsed.mediaTypes)
    }

    @Test
    fun xep0215ParsesStunAndTurnServicesWithFallback() {
        val xml = """
            <services xmlns='urn:xmpp:extdisco:2'>
                <service host='turn.inchat.id' port='3478' transport='udp' type='stun'/>
                <service host='turn.inchat.id' port='3478' transport='udp' type='turn' username='u1' password='p1'/>
                <service host='turn.inchat.id' port='5349' transport='tcp' type='turns' username='u1' password='p1'/>
            </services>
        """.trimIndent()

        val services = Xep0215ExternalServiceManager.parseServicesXml(xml)
        assertEquals(3, services.size)
        assertEquals("stun:turn.inchat.id:3478", services[0].toIceServerUri())
        assertEquals("turn:turn.inchat.id:3478?transport=udp", services[1].toIceServerUri())
        assertEquals("turns:turn.inchat.id:5349?transport=tcp", services[2].toIceServerUri())

        val servers = Xep0215ExternalServiceManager.toWebRtcIceServers(services)
        assertEquals(3, servers.size)
        assertEquals("u1", servers[1].username)
        assertEquals("p1", servers[1].password)

        val fallbackOnly = Xep0215ExternalServiceManager.toWebRtcIceServers(emptyList())
        assertTrue(fallbackOnly.any { it.urls.any { u -> u.contains("stun.l.google.com") } })
    }

    @Test
    fun numericUnifiedPlanMidFallbackAndContentIndices() {
        val offerWithNumericMids = """
            <jingle xmlns='urn:xmpp:jingle:1' action='session-initiate' sid='num-1'>
                <content creator='initiator' name='0' senders='both'>
                    <description xmlns='urn:xmpp:jingle:apps:rtp:1' media='audio'>
                        <payload-type id='111' name='opus' clockrate='48000' channels='2'/>
                    </description>
                    <transport xmlns='urn:xmpp:jingle:transports:ice-udp:1' ufrag='u0' pwd='p0'>
                        <fingerprint xmlns='urn:xmpp:jingle:apps:dtls:0' hash='sha-256' setup='actpass'>AA:BB</fingerprint>
                    </transport>
                </content>
                <content creator='initiator' name='1' senders='both'>
                    <description xmlns='urn:xmpp:jingle:apps:rtp:1' media='video'>
                        <payload-type id='96' name='VP8' clockrate='90000'/>
                    </description>
                    <transport xmlns='urn:xmpp:jingle:transports:ice-udp:1' ufrag='u1' pwd='p1'>
                        <fingerprint xmlns='urn:xmpp:jingle:apps:dtls:0' hash='sha-256' setup='actpass'>CC:DD</fingerprint>
                    </transport>
                </content>
            </jingle>
        """.trimIndent()
        val parsedOffer = JingleSdpMapper.jingleToSdpAndCandidates(offerWithNumericMids, isRemoteOffer = true)
        assertEquals(mapOf("0" to 0, "1" to 1), parsedOffer.contentMidIndices)

        val transportXml = JingleSdpMapper.candidateToTransportInfoXml(
            sdpMid = "1",
            candidateSdp = "candidate:1 1 udp 2122260223 192.0.2.1 50000 typ host generation 0",
            ufrag = "u1",
            pwd = "p1"
        )
        assertNotNull(transportXml)
        val iqXml = "<jingle xmlns='urn:xmpp:jingle:1' action='transport-info' sid='num-1'>$transportXml</jingle>"
        val parsedCands = JingleSdpMapper.parseTransportInfoCandidates(iqXml, emptyMap())
        assertEquals(1, parsedCands.size)
        assertEquals("1", parsedCands[0].sdpMid)
        assertEquals(1, parsedCands[0].sdpMLineIndex)
    }

    @Test
    fun bundleSecondaryContentInheritsTransportAndPreservesSsrcGroupAndMsid() {
        val offerSdpWithRtxAndMsid = """
            v=0
            o=- 1 2 IN IP4 127.0.0.1
            s=-
            t=0 0
            a=group:BUNDLE audio video
            m=audio 9 UDP/TLS/RTP/SAVPF 111
            c=IN IP4 0.0.0.0
            a=ice-ufrag:uBundle
            a=ice-pwd:pBundleSecret1234567890
            a=fingerprint:sha-256 11:22:33:44
            a=setup:actpass
            a=mid:audio
            a=msid:stream-1 audio-track-1
            a=sendrecv
            a=rtcp-mux
            a=rtpmap:111 opus/48000/2
            a=ssrc:1001 cname:cname-1
            a=ssrc:1001 msid:stream-1 audio-track-1
            m=video 9 UDP/TLS/RTP/SAVPF 96 97
            c=IN IP4 0.0.0.0
            a=ice-ufrag:uBundle
            a=ice-pwd:pBundleSecret1234567890
            a=fingerprint:sha-256 11:22:33:44
            a=setup:actpass
            a=mid:video
            a=msid:stream-1 video-track-1
            a=sendrecv
            a=rtcp-mux
            a=rtpmap:96 VP8/90000
            a=rtpmap:97 rtx/90000
            a=fmtp:97 apt=96
            a=ssrc-group:FID 2001 2002
            a=ssrc:2001 cname:cname-1
            a=ssrc:2001 msid:stream-1 video-track-1
            a=ssrc:2002 cname:cname-1
            a=ssrc:2002 msid:stream-1 video-track-1
        """.trimIndent().replace("\n", "\r\n")

        val jingleXml = JingleSdpMapper.sdpToJingleContentsXml(offerSdpWithRtxAndMsid, isOffer = true)
        assertTrue(jingleXml.contains("semantics='FID'"))
        assertTrue(jingleXml.contains("ssrc='2002'"))
        assertTrue(jingleXml.contains("name='msid' value='stream-1 video-track-1'"))

        val wrappedBundleOmittingVideoTransport = """
            <jingle xmlns='urn:xmpp:jingle:1' action='session-initiate' sid='bundle-1'>
                <content creator='initiator' name='audio' senders='both'>
                    <description xmlns='urn:xmpp:jingle:apps:rtp:1' media='audio'>
                        <payload-type id='111' name='opus' clockrate='48000' channels='2'/>
                        <source xmlns='urn:xmpp:jingle:apps:rtp:ssma:0' ssrc='1001'>
                            <parameter name='cname' value='cname-1'/>
                            <parameter name='msid' value='stream-1 audio-track-1'/>
                        </source>
                    </description>
                    <transport xmlns='urn:xmpp:jingle:transports:ice-udp:1' ufrag='uPrimary' pwd='pPrimaryPassword12345'>
                        <fingerprint xmlns='urn:xmpp:jingle:apps:dtls:0' hash='sha-256' setup='actpass'>AA:BB:CC</fingerprint>
                    </transport>
                </content>
                <content creator='initiator' name='video' senders='both'>
                    <description xmlns='urn:xmpp:jingle:apps:rtp:1' media='video'>
                        <payload-type id='96' name='VP8' clockrate='90000'/>
                        <source xmlns='urn:xmpp:jingle:apps:rtp:ssma:0' ssrc='2001'>
                            <parameter name='cname' value='cname-1'/>
                            <parameter name='msid' value='stream-1 video-track-1'/>
                        </source>
                        <source xmlns='urn:xmpp:jingle:apps:rtp:ssma:0' ssrc='2002'>
                            <parameter name='cname' value='cname-1'/>
                            <parameter name='msid' value='stream-1 video-track-1'/>
                        </source>
                        <ssrc-group xmlns='urn:xmpp:jingle:apps:rtp:ssma:0' semantics='FID'>
                            <source ssrc='2001'/>
                            <source ssrc='2002'/>
                        </ssrc-group>
                    </description>
                    <transport xmlns='urn:xmpp:jingle:transports:ice-udp:1'/>
                </content>
                <group xmlns='urn:xmpp:jingle:apps:grouping:0' semantics='BUNDLE'>
                    <content name='audio'/>
                    <content name='video'/>
                </group>
            </jingle>
        """.trimIndent()

        val parsed = JingleSdpMapper.jingleToSdpAndCandidates(wrappedBundleOmittingVideoTransport, isRemoteOffer = true)
        assertTrue(parsed.hasWebRtcTransport)
        val videoSection = parsed.sdp.substringAfter("m=video")
        assertTrue(videoSection.contains("a=ice-ufrag:uPrimary"))
        assertTrue(videoSection.contains("a=ice-pwd:pPrimaryPassword12345"))
        assertTrue(videoSection.contains("a=fingerprint:sha-256 AA:BB:CC"))
        assertTrue(videoSection.contains("a=ssrc-group:FID 2001 2002"))
        assertTrue(videoSection.contains("a=ssrc:2002 cname:cname-1"))
        assertTrue(videoSection.contains("a=msid:stream-1 video-track-1"))
    }

    @Test
    fun xep0215RegistersExtDiscoProvider() {
        Xep0215ExternalServiceManager.ensureProviderRegistered()
        val provider = org.jivesoftware.smack.provider.ProviderManager.getIQProvider(
            "services",
            Xep0215ExternalServiceManager.NS_EXTDISCO_2
        )
        assertNotNull(provider)
    }

    @Test
    fun fallbackErrorKeepsProposeRingingOnlyWhenAppropriate() {
        assertTrue(
            JingleCallManager.shouldKeepRingingOnFallbackError(
                hasSentPropose = true,
                proceedReceived = false,
                condition = "feature-not-implemented"
            )
        )
        assertTrue(
            JingleCallManager.shouldKeepRingingOnFallbackError(
                hasSentPropose = true,
                proceedReceived = false,
                condition = "service-unavailable"
            )
        )
        assertFalse(
            JingleCallManager.shouldKeepRingingOnFallbackError(
                hasSentPropose = true,
                proceedReceived = true,
                condition = "feature-not-implemented"
            )
        )
        assertFalse(
            JingleCallManager.shouldKeepRingingOnFallbackError(
                hasSentPropose = false,
                proceedReceived = false,
                condition = "feature-not-implemented"
            )
        )
        assertFalse(
            JingleCallManager.shouldKeepRingingOnFallbackError(
                hasSentPropose = true,
                proceedReceived = false,
                condition = "decline"
            )
        )
    }

    @Test
    fun formatJingleErrorMessageSurfacesXmppCondition() {
        assertEquals(
            "Lawan sedang offline / tidak terjangkau (recipient-unavailable)",
            JingleCallManager.formatJingleErrorMessage("recipient-unavailable")
        )
        assertEquals(
            "Lawan belum mendukung panggilan (feature-not-implemented)",
            JingleCallManager.formatJingleErrorMessage("feature-not-implemented")
        )
        assertEquals(
            "Panggilan diblokir/ditolak server (forbidden)",
            JingleCallManager.formatJingleErrorMessage("forbidden")
        )
        assertEquals(
            "Lawan tidak mendukung/menolak panggilan (remote-server-timeout)",
            JingleCallManager.formatJingleErrorMessage("remote-server-timeout")
        )
        assertEquals(
            "Lawan tidak mendukung/menolak panggilan",
            JingleCallManager.formatJingleErrorMessage(null, "")
        )
    }

    @Test
    fun buildProposeMessageIncludesStoreHintAndMediaDescription() {
        val bare = org.jxmpp.jid.impl.JidCreate.bareFrom("alice@example.com")
        val msg = JingleCallManager.buildProposeMessage(bare, "call-xyz-1", "video")
        val xml = msg.toXML().toString()
        assertTrue(xml.contains("type='chat'") || xml.contains("type=\"chat\""))
        assertTrue(xml.contains("to='alice@example.com'") || xml.contains("to=\"alice@example.com\""))
        assertTrue(xml.contains("xmlns='urn:xmpp:jingle-message:0'") || xml.contains("xmlns=\"urn:xmpp:jingle-message:0\""))
        assertTrue(xml.contains("id='call-xyz-1'") || xml.contains("id=\"call-xyz-1\""))
        assertTrue(xml.contains("media='video'") || xml.contains("media=\"video\""))
        assertTrue(xml.contains("<store xmlns='urn:xmpp:hints'/>") || xml.contains("<store xmlns=\"urn:xmpp:hints\"/>") || (xml.contains("store") && xml.contains("urn:xmpp:hints")))
    }
}


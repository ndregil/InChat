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
}

package com.ndregil.inchat.data.network

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.UUID

data class JingleIceCredentials(
    val ufrag: String,
    val pwd: String
)

data class ParsedJingleCandidate(
    val sdpMid: String,
    val sdpMLineIndex: Int,
    val candidateLine: String
)

data class ParsedJingleSdpResult(
    val sdp: String,
    val inlineCandidates: List<ParsedJingleCandidate>,
    val hasWebRtcTransport: Boolean,
    val mediaTypes: List<String>,
    val contentMidIndices: Map<String, Int> = emptyMap()
)

private data class JinglePayloadType(
    val id: String,
    val name: String,
    val clockrate: String,
    val channels: String? = null,
    val params: MutableList<Pair<String, String>> = mutableListOf(),
    val rtcpFb: MutableList<Pair<String, String?>> = mutableListOf()
)

private data class JingleHeaderExt(
    val id: String,
    val uri: String,
    val senders: String? = null
)

private data class JingleSsrcSource(
    val ssrc: String,
    var cname: String? = null,
    var msid: String? = null
)

private data class JingleSsrcGroup(
    val semantics: String,
    val ssrcs: List<String>
)

private data class JingleContentModel(
    val name: String,
    val creator: String,
    val senders: String,
    val media: String,
    val ssrc: String?,
    val ssrcCname: String?,
    val sources: List<JingleSsrcSource> = emptyList(),
    val ssrcGroups: List<JingleSsrcGroup> = emptyList(),
    val msid: String? = null,
    val payloadTypes: List<JinglePayloadType>,
    val hasRtcpMux: Boolean,
    val headerExts: List<JingleHeaderExt>,
    val ufrag: String,
    val pwd: String,
    val fingerprintHash: String,
    val fingerprintValue: String,
    val fingerprintSetup: String,
    val candidates: List<String>
)

/**
 * Bidirectional mapper between WebRTC SDP / ICE candidates and XMPP Jingle XML
 * (XEP-0166, XEP-0167, XEP-0176 ICE-UDP, XEP-0320 DTLS-SRTP, XEP-0338 Grouping).
 */
object JingleSdpMapper {

    const val NS_JINGLE_RTP = "urn:xmpp:jingle:apps:rtp:1"
    const val NS_JINGLE_ICE_UDP = "urn:xmpp:jingle:transports:ice-udp:1"
    const val NS_JINGLE_DTLS = "urn:xmpp:jingle:apps:dtls:0"
    const val NS_JINGLE_RTCP_FB = "urn:xmpp:jingle:apps:rtp:rtcp-fb:0"
    const val NS_JINGLE_RTP_HDREXT = "urn:xmpp:jingle:apps:rtp:rtp-hdrext:0"
    const val NS_JINGLE_GROUPING = "urn:xmpp:jingle:apps:grouping:0"
    const val NS_JINGLE_SSMA = "urn:xmpp:jingle:apps:rtp:ssma:0"

    fun extractIceCredentialsFromSdp(sdp: String): Map<String, JingleIceCredentials> {
        val lines = sdp.replace("\r\n", "\n").split("\n")
        var sessionUfrag = ""
        var sessionPwd = ""
        var currentMid: String? = null
        var inMedia = false
        var mediaUfrag = ""
        var mediaPwd = ""
        var mediaIndex = -1
        val result = linkedMapOf<String, JingleIceCredentials>()

        fun flushMedia() {
            if (inMedia) {
                val mid = currentMid ?: mediaIndex.toString()
                val u = mediaUfrag.ifBlank { sessionUfrag }
                val p = mediaPwd.ifBlank { sessionPwd }
                if (u.isNotBlank() && p.isNotBlank()) {
                    result[mid] = JingleIceCredentials(u, p)
                }
            }
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.startsWith("m=")) {
                flushMedia()
                inMedia = true
                mediaIndex += 1
                currentMid = null
                mediaUfrag = ""
                mediaPwd = ""
            } else if (line.startsWith("a=ice-ufrag:")) {
                val v = line.removePrefix("a=ice-ufrag:").trim()
                if (inMedia) mediaUfrag = v else sessionUfrag = v
            } else if (line.startsWith("a=ice-pwd:")) {
                val v = line.removePrefix("a=ice-pwd:").trim()
                if (inMedia) mediaPwd = v else sessionPwd = v
            } else if (line.startsWith("a=mid:") && inMedia) {
                currentMid = line.removePrefix("a=mid:").trim()
            }
        }
        flushMedia()
        return result
    }

    fun sdpToJingleContentsXml(sdp: String, isOffer: Boolean): String {
        val lines = sdp.replace("\r\n", "\n").split("\n")

        var sessionUfrag = ""
        var sessionPwd = ""
        var sessionFpHash = ""
        var sessionFpVal = ""
        var sessionSetup = ""
        val bundleMids = mutableListOf<String>()

        data class MutableMediaSection(
            val media: String,
            val payloadOrder: MutableList<String> = mutableListOf(),
            val payloads: LinkedHashMap<String, JinglePayloadType> = linkedMapOf(),
            val headerExts: MutableList<JingleHeaderExt> = mutableListOf(),
            var mid: String? = null,
            var direction: String = "sendrecv",
            var hasRtcpMux: Boolean = false,
            var ufrag: String = "",
            var pwd: String = "",
            var fpHash: String = "",
            var fpVal: String = "",
            var setup: String = "",
            var ssrc: String? = null,
            var ssrcCname: String? = null,
            var msid: String? = null,
            val sources: LinkedHashMap<String, JingleSsrcSource> = linkedMapOf(),
            val ssrcGroups: MutableList<JingleSsrcGroup> = mutableListOf(),
            val candidates: MutableList<String> = mutableListOf(),
            var rejected: Boolean = false
        )

        val sections = mutableListOf<MutableMediaSection>()
        var current: MutableMediaSection? = null

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("m=")) {
                val parts = line.removePrefix("m=").split(Regex("\\s+"))
                val media = parts.getOrNull(0).orEmpty().lowercase()
                val port = parts.getOrNull(1)?.toIntOrNull() ?: 9
                val ptIds = if (parts.size > 3) parts.subList(3, parts.size) else emptyList()
                val sec = MutableMediaSection(media = media, rejected = (port == 0))
                ptIds.forEach { sec.payloadOrder.add(it) }
                sections.add(sec)
                current = sec
                continue
            }

            if (current == null) {
                when {
                    line.startsWith("a=ice-ufrag:") -> sessionUfrag = line.removePrefix("a=ice-ufrag:").trim()
                    line.startsWith("a=ice-pwd:") -> sessionPwd = line.removePrefix("a=ice-pwd:").trim()
                    line.startsWith("a=fingerprint:") -> {
                        val fp = line.removePrefix("a=fingerprint:").trim().split(Regex("\\s+"), limit = 2)
                        if (fp.size == 2) {
                            sessionFpHash = fp[0]
                            sessionFpVal = fp[1]
                        }
                    }
                    line.startsWith("a=setup:") -> sessionSetup = line.removePrefix("a=setup:").trim()
                    line.startsWith("a=group:BUNDLE ") -> {
                        bundleMids.clear()
                        bundleMids.addAll(line.removePrefix("a=group:BUNDLE ").trim().split(Regex("\\s+")))
                    }
                }
            } else {
                when {
                    line.startsWith("a=mid:") -> current.mid = line.removePrefix("a=mid:").trim()
                    line == "a=sendrecv" || line == "a=sendonly" || line == "a=recvonly" || line == "a=inactive" -> {
                        current.direction = line.removePrefix("a=")
                    }
                    line == "a=rtcp-mux" -> current.hasRtcpMux = true
                    line.startsWith("a=ice-ufrag:") -> current.ufrag = line.removePrefix("a=ice-ufrag:").trim()
                    line.startsWith("a=ice-pwd:") -> current.pwd = line.removePrefix("a=ice-pwd:").trim()
                    line.startsWith("a=fingerprint:") -> {
                        val fp = line.removePrefix("a=fingerprint:").trim().split(Regex("\\s+"), limit = 2)
                        if (fp.size == 2) {
                            current.fpHash = fp[0]
                            current.fpVal = fp[1]
                        }
                    }
                    line.startsWith("a=setup:") -> current.setup = line.removePrefix("a=setup:").trim()
                    line.startsWith("a=rtpmap:") -> {
                        val rest = line.removePrefix("a=rtpmap:").trim()
                        val spaceIdx = rest.indexOf(' ')
                        if (spaceIdx > 0) {
                            val ptId = rest.substring(0, spaceIdx).trim()
                            val codecParts = rest.substring(spaceIdx + 1).trim().split("/")
                            val codecName = codecParts.getOrNull(0).orEmpty()
                            val clockrate = codecParts.getOrNull(1).orEmpty()
                            val channels = codecParts.getOrNull(2)
                            current.payloads[ptId] = JinglePayloadType(
                                id = ptId,
                                name = codecName,
                                clockrate = clockrate,
                                channels = channels
                            )
                        }
                    }
                    line.startsWith("a=fmtp:") -> {
                        val rest = line.removePrefix("a=fmtp:").trim()
                        val spaceIdx = rest.indexOf(' ')
                        if (spaceIdx > 0) {
                            val ptId = rest.substring(0, spaceIdx).trim()
                            val paramStr = rest.substring(spaceIdx + 1).trim()
                            val pt = current.payloads[ptId]
                            if (pt != null && paramStr.isNotEmpty()) {
                                paramStr.split(";").forEach { item ->
                                    val trimmed = item.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val eq = trimmed.indexOf('=')
                                        if (eq > 0) {
                                            pt.params.add(
                                                trimmed.substring(0, eq).trim() to trimmed.substring(eq + 1).trim()
                                            )
                                        } else {
                                            pt.params.add("" to trimmed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    line.startsWith("a=rtcp-fb:") -> {
                        val rest = line.removePrefix("a=rtcp-fb:").trim()
                        val parts = rest.split(Regex("\\s+"))
                        if (parts.size >= 2) {
                            val ptId = parts[0]
                            val type = parts[1]
                            val sub = parts.getOrNull(2)
                            if (ptId == "*") {
                                current.payloads.values.forEach { it.rtcpFb.add(type to sub) }
                            } else {
                                current.payloads[ptId]?.rtcpFb?.add(type to sub)
                            }
                        }
                    }
                    line.startsWith("a=extmap:") -> {
                        val rest = line.removePrefix("a=extmap:").trim()
                        val parts = rest.split(Regex("\\s+"))
                        if (parts.size >= 2) {
                            val idPart = parts[0].substringBefore("/")
                            val uri = parts[1]
                            current.headerExts.add(JingleHeaderExt(id = idPart, uri = uri))
                        }
                    }
                    line.startsWith("a=msid:") -> {
                        val valStr = line.removePrefix("a=msid:").trim()
                        if (valStr.isNotBlank()) current.msid = valStr
                    }
                    line.startsWith("a=ssrc-group:") -> {
                        val rest = line.removePrefix("a=ssrc-group:").trim()
                        val parts = rest.split(Regex("\\s+")).filter { it.isNotBlank() }
                        if (parts.size >= 2) {
                            current.ssrcGroups.add(
                                JingleSsrcGroup(
                                    semantics = parts[0],
                                    ssrcs = parts.subList(1, parts.size)
                                )
                            )
                        }
                    }
                    line.startsWith("a=ssrc:") -> {
                        val rest = line.removePrefix("a=ssrc:").trim()
                        val parts = rest.split(Regex("\\s+"), limit = 2)
                        val ssrcVal = parts.getOrNull(0).orEmpty()
                        if (ssrcVal.isNotBlank()) {
                            if (current.ssrc == null) current.ssrc = ssrcVal
                            val src = current.sources.getOrPut(ssrcVal) { JingleSsrcSource(ssrc = ssrcVal) }
                            val attrPart = parts.getOrNull(1).orEmpty()
                            when {
                                attrPart.startsWith("cname:") -> {
                                    val cname = attrPart.removePrefix("cname:").trim()
                                    if (cname.isNotBlank()) {
                                        src.cname = cname
                                        if (current.ssrcCname == null) current.ssrcCname = cname
                                    }
                                }
                                attrPart.startsWith("msid:") -> {
                                    val srcMsid = attrPart.removePrefix("msid:").trim()
                                    if (srcMsid.isNotBlank()) {
                                        src.msid = srcMsid
                                        if (current.msid == null) current.msid = srcMsid
                                    }
                                }
                            }
                        }
                    }
                    line.startsWith("a=candidate:") -> {
                        current.candidates.add(line.removePrefix("a="))
                    }
                }
            }
        }

        val sb = StringBuilder()
        val activeMids = mutableListOf<String>()

        sections.filter { !it.rejected && (it.media == "audio" || it.media == "video") }
            .forEachIndexed { idx, sec ->
                val contentName = sec.mid?.takeIf { it.isNotBlank() } ?: sec.media.ifBlank { idx.toString() }
                activeMids.add(contentName)
                val senders = mapSdpDirectionToSenders(sec.direction, isOffer)
                val ufrag = sec.ufrag.ifBlank { sessionUfrag }
                val pwd = sec.pwd.ifBlank { sessionPwd }
                val fpHash = sec.fpHash.ifBlank { sessionFpHash }
                val fpVal = sec.fpVal.ifBlank { sessionFpVal }
                val setup = sec.setup.ifBlank { sessionSetup }.ifBlank {
                    if (isOffer) "actpass" else "active"
                }

                val ssrcVal = sec.ssrc?.takeIf { it.isNotBlank() }
                val cnameVal = sec.ssrcCname?.takeIf { it.isNotBlank() }

                sb.append("<content creator='initiator' name='${escapeXml(contentName)}' senders='$senders'>")
                sb.append("<description xmlns='$NS_JINGLE_RTP' media='${escapeXml(sec.media)}'")
                if (ssrcVal != null) {
                    sb.append(" ssrc='${escapeXml(ssrcVal)}'")
                }
                sb.append(">")

                val orderedPts = sec.payloadOrder.mapNotNull { sec.payloads[it] } +
                    sec.payloads.values.filter { it.id !in sec.payloadOrder }
                orderedPts.forEach { pt ->
                    sb.append("<payload-type id='${escapeXml(pt.id)}' name='${escapeXml(pt.name)}'")
                    if (pt.clockrate.isNotBlank()) {
                        sb.append(" clockrate='${escapeXml(pt.clockrate)}'")
                    }
                    if (!pt.channels.isNullOrBlank()) {
                        sb.append(" channels='${escapeXml(pt.channels)}'")
                    }
                    if (pt.params.isEmpty() && pt.rtcpFb.isEmpty()) {
                        sb.append("/>")
                    } else {
                        sb.append(">")
                        pt.params.forEach { (k, v) ->
                            if (k.isNotEmpty()) {
                                sb.append("<parameter name='${escapeXml(k)}' value='${escapeXml(v)}'/>")
                            } else {
                                sb.append("<parameter value='${escapeXml(v)}'/>")
                            }
                        }
                        pt.rtcpFb.forEach { (t, sub) ->
                            sb.append("<rtcp-fb xmlns='$NS_JINGLE_RTCP_FB' type='${escapeXml(t)}'")
                            if (!sub.isNullOrBlank()) {
                                sb.append(" subtype='${escapeXml(sub)}'")
                            }
                            sb.append("/>")
                        }
                        sb.append("</payload-type>")
                    }
                }

                if (sec.hasRtcpMux) {
                    sb.append("<rtcp-mux/>")
                }

                sec.headerExts.forEach { ext ->
                    sb.append("<rtp-hdrext xmlns='$NS_JINGLE_RTP_HDREXT' id='${escapeXml(ext.id)}' uri='${escapeXml(ext.uri)}'/>")
                }

                if (sec.sources.isNotEmpty()) {
                    sec.sources.values.forEach { src ->
                        sb.append("<source xmlns='$NS_JINGLE_SSMA' ssrc='${escapeXml(src.ssrc)}'>")
                        val effectiveCname = src.cname?.takeIf { it.isNotBlank() } ?: cnameVal
                        if (effectiveCname != null) {
                            sb.append("<parameter name='cname' value='${escapeXml(effectiveCname)}'/>")
                        }
                        val effectiveMsid = src.msid?.takeIf { it.isNotBlank() } ?: sec.msid?.takeIf { it.isNotBlank() }
                        if (effectiveMsid != null) {
                            sb.append("<parameter name='msid' value='${escapeXml(effectiveMsid)}'/>")
                        }
                        sb.append("</source>")
                    }
                } else if (ssrcVal != null) {
                    sb.append("<source xmlns='$NS_JINGLE_SSMA' ssrc='${escapeXml(ssrcVal)}'>")
                    if (cnameVal != null) {
                        sb.append("<parameter name='cname' value='${escapeXml(cnameVal)}'/>")
                    }
                    sec.msid?.takeIf { it.isNotBlank() }?.let { msidVal ->
                        sb.append("<parameter name='msid' value='${escapeXml(msidVal)}'/>")
                    }
                    sb.append("</source>")
                }

                sec.ssrcGroups.forEach { grp ->
                    if (grp.semantics.isNotBlank() && grp.ssrcs.isNotEmpty()) {
                        sb.append("<ssrc-group xmlns='$NS_JINGLE_SSMA' semantics='${escapeXml(grp.semantics)}'>")
                        grp.ssrcs.forEach { s ->
                            sb.append("<source ssrc='${escapeXml(s)}'/>")
                        }
                        sb.append("</ssrc-group>")
                    }
                }

                sb.append("</description>")

                sb.append("<transport xmlns='$NS_JINGLE_ICE_UDP'")
                if (ufrag.isNotBlank()) sb.append(" ufrag='${escapeXml(ufrag)}'")
                if (pwd.isNotBlank()) sb.append(" pwd='${escapeXml(pwd)}'")
                sb.append(">")

                sec.candidates.forEach { candLine ->
                    candidateLineToXml(candLine)?.let { sb.append(it) }
                }

                if (fpHash.isNotBlank() && fpVal.isNotBlank()) {
                    sb.append("<fingerprint xmlns='$NS_JINGLE_DTLS' hash='${escapeXml(fpHash)}' setup='${escapeXml(setup)}'>")
                    sb.append(escapeXml(fpVal))
                    sb.append("</fingerprint>")
                }

                sb.append("</transport>")
                sb.append("</content>")
            }

        val effectiveBundle = if (bundleMids.isNotEmpty()) {
            bundleMids.filter { it in activeMids }
        } else {
            activeMids
        }
        if (effectiveBundle.size > 1) {
            sb.append("<group xmlns='$NS_JINGLE_GROUPING' semantics='BUNDLE'>")
            effectiveBundle.forEach { mid ->
                sb.append("<content name='${escapeXml(mid)}'/>")
            }
            sb.append("</group>")
        }

        return sb.toString()
    }

    fun candidateToTransportInfoXml(
        sdpMid: String,
        candidateSdp: String,
        ufrag: String,
        pwd: String
    ): String? {
        val candidateXml = candidateLineToXml(candidateSdp) ?: return null
        val contentName = sdpMid.ifBlank { "audio" }
        val sb = StringBuilder()
        sb.append("<content creator='initiator' name='${escapeXml(contentName)}'>")
        sb.append("<transport xmlns='$NS_JINGLE_ICE_UDP'")
        if (ufrag.isNotBlank()) sb.append(" ufrag='${escapeXml(ufrag)}'")
        if (pwd.isNotBlank()) sb.append(" pwd='${escapeXml(pwd)}'")
        sb.append(">")
        sb.append(candidateXml)
        sb.append("</transport>")
        sb.append("</content>")
        return sb.toString()
    }

    fun candidateLineToXml(rawCandidate: String): String? {
        val cleaned = rawCandidate.trim().removePrefix("a=").removePrefix("candidate:").trim()
        val tokens = cleaned.split(Regex("\\s+"))
        if (tokens.size < 8) return null

        val foundation = tokens[0]
        val component = tokens[1]
        val protocol = tokens[2].lowercase()
        val priority = tokens[3]
        val ip = tokens[4]
        val port = tokens[5]
        if (tokens[6] != "typ") return null
        val type = tokens[7].lowercase()

        var relAddr: String? = null
        var relPort: String? = null
        var tcptype: String? = null
        var generation = "0"
        var network = "1"
        var i = 8
        while (i + 1 < tokens.size) {
            when (tokens[i]) {
                "raddr" -> {
                    relAddr = tokens[i + 1]
                    i += 2
                }
                "rport" -> {
                    relPort = tokens[i + 1]
                    i += 2
                }
                "tcptype" -> {
                    tcptype = tokens[i + 1]
                    i += 2
                }
                "generation" -> {
                    generation = tokens[i + 1]
                    i += 2
                }
                "network-id" -> {
                    network = tokens[i + 1]
                    i += 2
                }
                else -> i += 2
            }
        }

        val id = UUID.randomUUID().toString().replace("-", "").take(10)
        val sb = StringBuilder()
        sb.append("<candidate")
        sb.append(" component='${escapeXml(component)}'")
        sb.append(" foundation='${escapeXml(foundation)}'")
        sb.append(" generation='${escapeXml(generation)}'")
        sb.append(" id='$id'")
        sb.append(" ip='${escapeXml(ip)}'")
        sb.append(" network='${escapeXml(network)}'")
        sb.append(" port='${escapeXml(port)}'")
        sb.append(" priority='${escapeXml(priority)}'")
        sb.append(" protocol='${escapeXml(protocol)}'")
        sb.append(" type='${escapeXml(type)}'")
        if (!relAddr.isNullOrBlank()) sb.append(" rel-addr='${escapeXml(relAddr)}'")
        if (!relPort.isNullOrBlank()) sb.append(" rel-port='${escapeXml(relPort)}'")
        if (!tcptype.isNullOrBlank()) sb.append(" tcptype='${escapeXml(tcptype)}'")
        sb.append("/>")
        return sb.toString()
    }

    fun jingleToSdpAndCandidates(jingleXml: String, isRemoteOffer: Boolean): ParsedJingleSdpResult {
        val contents = mutableListOf<JingleContentModel>()
        val bundleNames = mutableListOf<String>()

        runCatching {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(jingleXml))

            var inContent = false
            var contentName = ""
            var contentCreator = "initiator"
            var contentSenders = "both"

            var media = ""
            var ssrc: String? = null
            var ssrcCname: String? = null
            var hasRtcpMux = false
            val payloadTypes = mutableListOf<JinglePayloadType>()
            var currentPt: JinglePayloadType? = null
            val headerExts = mutableListOf<JingleHeaderExt>()

            var inTransport = false
            var ufrag = ""
            var pwd = ""
            var fpHash = ""
            var fpVal = ""
            var fpSetup = ""
            var readingFingerprint = false
            val fpBuf = StringBuilder()
            val candidates = mutableListOf<String>()

            var inGroup = false
            var inSource = false
            var currentSourceObj: JingleSsrcSource? = null
            var inSsrcGroup = false
            var currentSsrcGroupSemantics = ""
            val currentSsrcGroupMembers = mutableListOf<String>()
            val sourcesList = mutableListOf<JingleSsrcSource>()
            val ssrcGroupsList = mutableListOf<JingleSsrcGroup>()
            var contentMsid: String? = null

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase().orEmpty()
                        when {
                            tag == "group" && !inContent -> {
                                val sem = parser.getAttributeValue(null, "semantics").orEmpty()
                                if (sem.equals("BUNDLE", ignoreCase = true)) {
                                    inGroup = true
                                }
                            }
                            tag == "content" && inGroup -> {
                                val n = parser.getAttributeValue(null, "name").orEmpty().trim()
                                if (n.isNotBlank()) bundleNames.add(n)
                            }
                            tag == "content" && !inGroup -> {
                                inContent = true
                                contentName = parser.getAttributeValue(null, "name").orEmpty().trim()
                                contentCreator = parser.getAttributeValue(null, "creator")?.trim().orEmpty().ifBlank { "initiator" }
                                contentSenders = parser.getAttributeValue(null, "senders")?.trim().orEmpty().ifBlank { "both" }
                                media = ""
                                ssrc = null
                                ssrcCname = null
                                contentMsid = null
                                sourcesList.clear()
                                ssrcGroupsList.clear()
                                inSource = false
                                currentSourceObj = null
                                inSsrcGroup = false
                                currentSsrcGroupSemantics = ""
                                currentSsrcGroupMembers.clear()
                                hasRtcpMux = false
                                payloadTypes.clear()
                                currentPt = null
                                headerExts.clear()
                                inTransport = false
                                ufrag = ""
                                pwd = ""
                                fpHash = ""
                                fpVal = ""
                                fpSetup = ""
                                candidates.clear()
                            }
                            inContent && tag == "description" -> {
                                media = parser.getAttributeValue(null, "media").orEmpty().lowercase()
                                ssrc = parser.getAttributeValue(null, "ssrc")?.takeIf { it.isNotBlank() }
                            }
                            inContent && tag == "payload-type" -> {
                                val id = parser.getAttributeValue(null, "id").orEmpty()
                                val name = parser.getAttributeValue(null, "name").orEmpty()
                                val clock = parser.getAttributeValue(null, "clockrate").orEmpty()
                                val channels = parser.getAttributeValue(null, "channels")?.takeIf { it.isNotBlank() }
                                if (id.isNotBlank() && name.isNotBlank()) {
                                    val pt = JinglePayloadType(
                                        id = id,
                                        name = name,
                                        clockrate = clock,
                                        channels = channels
                                    )
                                    payloadTypes.add(pt)
                                    currentPt = pt
                                }
                            }
                            inContent && tag == "parameter" && currentPt != null -> {
                                val pName = parser.getAttributeValue(null, "name").orEmpty()
                                val pVal = parser.getAttributeValue(null, "value").orEmpty()
                                if (pVal.isNotEmpty() || pName.isNotEmpty()) {
                                    currentPt?.params?.add(pName to pVal)
                                }
                            }
                            inContent && tag == "rtcp-fb" && currentPt != null -> {
                                val type = parser.getAttributeValue(null, "type").orEmpty()
                                val sub = parser.getAttributeValue(null, "subtype")?.takeIf { it.isNotBlank() }
                                if (type.isNotBlank()) {
                                    currentPt?.rtcpFb?.add(type to sub)
                                }
                            }
                            inContent && tag == "rtcp-mux" -> {
                                hasRtcpMux = true
                            }
                            inContent && tag == "rtp-hdrext" -> {
                                val id = parser.getAttributeValue(null, "id").orEmpty()
                                val uri = parser.getAttributeValue(null, "uri").orEmpty()
                                if (id.isNotBlank() && uri.isNotBlank()) {
                                    headerExts.add(JingleHeaderExt(id = id, uri = uri))
                                }
                            }
                            inContent && tag == "ssrc-group" -> {
                                inSsrcGroup = true
                                currentSsrcGroupSemantics = parser.getAttributeValue(null, "semantics").orEmpty().trim()
                                currentSsrcGroupMembers.clear()
                            }
                            inContent && inSsrcGroup && tag == "source" -> {
                                val s = parser.getAttributeValue(null, "ssrc")?.trim()?.takeIf { it.isNotBlank() }
                                if (s != null) currentSsrcGroupMembers.add(s)
                            }
                            inContent && !inSsrcGroup && tag == "source" -> {
                                inSource = true
                                val s = parser.getAttributeValue(null, "ssrc")?.trim()?.takeIf { it.isNotBlank() }
                                if (s != null) {
                                    if (ssrc == null) ssrc = s
                                    val src = sourcesList.firstOrNull { it.ssrc == s }
                                        ?: JingleSsrcSource(ssrc = s).also { sourcesList.add(it) }
                                    currentSourceObj = src
                                }
                            }
                            inContent && inSource && tag == "parameter" -> {
                                val pName = parser.getAttributeValue(null, "name").orEmpty()
                                val pVal = parser.getAttributeValue(null, "value").orEmpty()
                                if (pVal.isNotBlank()) {
                                    if (pName.equals("cname", ignoreCase = true)) {
                                        currentSourceObj?.cname = pVal
                                        if (ssrcCname == null) ssrcCname = pVal
                                    } else if (pName.equals("msid", ignoreCase = true)) {
                                        currentSourceObj?.msid = pVal
                                        if (contentMsid == null) contentMsid = pVal
                                    }
                                }
                            }
                            inContent && tag == "transport" -> {
                                inTransport = true
                                ufrag = parser.getAttributeValue(null, "ufrag").orEmpty()
                                pwd = parser.getAttributeValue(null, "pwd").orEmpty()
                            }
                            inContent && inTransport && tag == "fingerprint" -> {
                                fpHash = parser.getAttributeValue(null, "hash").orEmpty()
                                fpSetup = parser.getAttributeValue(null, "setup").orEmpty()
                                readingFingerprint = true
                                fpBuf.clear()
                            }
                            inContent && inTransport && tag == "candidate" -> {
                                candidateXmlAttrsToLine(parser)?.let { candidates.add(it) }
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (readingFingerprint) {
                            fpBuf.append(parser.text.orEmpty())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name?.lowercase().orEmpty()
                        when {
                            tag == "group" -> inGroup = false
                            tag == "payload-type" -> currentPt = null
                            tag == "ssrc-group" -> {
                                if (inSsrcGroup && currentSsrcGroupSemantics.isNotBlank() && currentSsrcGroupMembers.isNotEmpty()) {
                                    ssrcGroupsList.add(
                                        JingleSsrcGroup(
                                            semantics = currentSsrcGroupSemantics,
                                            ssrcs = currentSsrcGroupMembers.toList()
                                        )
                                    )
                                }
                                inSsrcGroup = false
                                currentSsrcGroupSemantics = ""
                                currentSsrcGroupMembers.clear()
                            }
                            tag == "source" && !inSsrcGroup -> {
                                inSource = false
                                currentSourceObj = null
                            }
                            tag == "fingerprint" && readingFingerprint -> {
                                readingFingerprint = false
                                fpVal = fpBuf.toString().trim()
                            }
                            tag == "transport" -> inTransport = false
                            tag == "content" && inContent -> {
                                inContent = false
                                val effectiveName = contentName.ifBlank { media.ifBlank { contents.size.toString() } }
                                val effectiveMedia = media.ifBlank {
                                    if (effectiveName.contains("video", ignoreCase = true)) "video" else "audio"
                                }
                                contents.add(
                                    JingleContentModel(
                                        name = effectiveName,
                                        creator = contentCreator,
                                        senders = contentSenders,
                                        media = effectiveMedia,
                                        ssrc = ssrc,
                                        ssrcCname = ssrcCname,
                                        sources = sourcesList.toList(),
                                        ssrcGroups = ssrcGroupsList.toList(),
                                        msid = contentMsid,
                                        payloadTypes = payloadTypes.toList(),
                                        hasRtcpMux = hasRtcpMux,
                                        headerExts = headerExts.toList(),
                                        ufrag = ufrag,
                                        pwd = pwd,
                                        fingerprintHash = fpHash,
                                        fingerprintValue = fpVal,
                                        fingerprintSetup = fpSetup,
                                        candidates = candidates.toList()
                                    )
                                )
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }

        val allInlineCandidates = mutableListOf<ParsedJingleCandidate>()
        contents.forEachIndexed { idx, content ->
            content.candidates.forEach { candLine ->
                allInlineCandidates.add(
                    ParsedJingleCandidate(
                        sdpMid = content.name,
                        sdpMLineIndex = idx,
                        candidateLine = candLine
                    )
                )
            }
        }

        val primaryTransportContent = contents.firstOrNull {
            it.ufrag.isNotBlank() && it.pwd.isNotBlank() &&
                it.fingerprintHash.isNotBlank() && it.fingerprintValue.isNotBlank()
        }
        val hasWebRtcTransport = primaryTransportContent != null

        val sdpBuilder = StringBuilder()
        if (contents.isNotEmpty() && primaryTransportContent != null) {
            sdpBuilder.append("v=0\r\n")
            sdpBuilder.append("o=- 4611731400430051336 2 IN IP4 127.0.0.1\r\n")
            sdpBuilder.append("s=-\r\n")
            sdpBuilder.append("t=0 0\r\n")
            val bundleList = if (bundleNames.isNotEmpty()) {
                bundleNames.filter { name -> contents.any { it.name == name } }
            } else {
                contents.map { it.name }
            }
            if (bundleList.isNotEmpty()) {
                sdpBuilder.append("a=group:BUNDLE ${bundleList.joinToString(" ")}\r\n")
            }
            sdpBuilder.append("a=extmap-allow-mixed\r\n")
            sdpBuilder.append("a=msid-semantic: WMS *\r\n")

            contents.forEach { c ->
                val isBundledMember = c.name in bundleList
                val effectiveUfrag = c.ufrag.ifBlank { if (isBundledMember) primaryTransportContent.ufrag else "" }
                val effectivePwd = c.pwd.ifBlank { if (isBundledMember) primaryTransportContent.pwd else "" }
                val effectiveFpHash = c.fingerprintHash.ifBlank { if (isBundledMember) primaryTransportContent.fingerprintHash else "" }
                val effectiveFpVal = c.fingerprintValue.ifBlank { if (isBundledMember) primaryTransportContent.fingerprintValue else "" }
                val effectiveFpSetup = c.fingerprintSetup
                    .ifBlank { if (isBundledMember) primaryTransportContent.fingerprintSetup else "" }
                    .ifBlank { if (isRemoteOffer) "actpass" else "active" }

                val pts = c.payloadTypes.ifEmpty {
                    if (c.media == "video") {
                        listOf(JinglePayloadType("96", "VP8", "90000"))
                    } else {
                        listOf(JinglePayloadType("111", "opus", "48000", "2"))
                    }
                }
                val ptIds = pts.joinToString(" ") { it.id }
                sdpBuilder.append("m=${c.media} 9 UDP/TLS/RTP/SAVPF $ptIds\r\n")
                sdpBuilder.append("c=IN IP4 0.0.0.0\r\n")
                sdpBuilder.append("a=rtcp:9 IN IP4 0.0.0.0\r\n")
                if (effectiveUfrag.isNotBlank()) {
                    sdpBuilder.append("a=ice-ufrag:$effectiveUfrag\r\n")
                }
                if (effectivePwd.isNotBlank()) {
                    sdpBuilder.append("a=ice-pwd:$effectivePwd\r\n")
                }
                sdpBuilder.append("a=ice-options:trickle\r\n")
                if (effectiveFpHash.isNotBlank() && effectiveFpVal.isNotBlank()) {
                    sdpBuilder.append("a=fingerprint:$effectiveFpHash $effectiveFpVal\r\n")
                }
                sdpBuilder.append("a=setup:$effectiveFpSetup\r\n")
                sdpBuilder.append("a=mid:${c.name}\r\n")
                sdpBuilder.append("a=${mapSendersToSdpDirection(c.senders, isRemoteOffer)}\r\n")
                if (c.hasRtcpMux || hasWebRtcTransport) {
                    sdpBuilder.append("a=rtcp-mux\r\n")
                }
                if (!c.msid.isNullOrBlank()) {
                    sdpBuilder.append("a=msid:${c.msid}\r\n")
                }

                c.headerExts.forEach { ext ->
                    sdpBuilder.append("a=extmap:${ext.id} ${ext.uri}\r\n")
                }

                pts.forEach { pt ->
                    val rateAndCh = buildString {
                        append(pt.name)
                        if (pt.clockrate.isNotBlank()) {
                            append("/").append(pt.clockrate)
                            if (!pt.channels.isNullOrBlank()) {
                                append("/").append(pt.channels)
                            }
                        }
                    }
                    sdpBuilder.append("a=rtpmap:${pt.id} $rateAndCh\r\n")
                    if (pt.params.isNotEmpty()) {
                        val fmtpStr = pt.params.joinToString(";") { (k, v) ->
                            if (k.isNotEmpty()) "$k=$v" else v
                        }
                        sdpBuilder.append("a=fmtp:${pt.id} $fmtpStr\r\n")
                    }
                    pt.rtcpFb.forEach { (t, sub) ->
                        if (!sub.isNullOrBlank()) {
                            sdpBuilder.append("a=rtcp-fb:${pt.id} $t $sub\r\n")
                        } else {
                            sdpBuilder.append("a=rtcp-fb:${pt.id} $t\r\n")
                        }
                    }
                }

                c.ssrcGroups.forEach { grp ->
                    if (grp.semantics.isNotBlank() && grp.ssrcs.isNotEmpty()) {
                        sdpBuilder.append("a=ssrc-group:${grp.semantics} ${grp.ssrcs.joinToString(" ")}\r\n")
                    }
                }

                if (c.sources.isNotEmpty()) {
                    c.sources.forEach { src ->
                        val cname = src.cname?.takeIf { it.isNotBlank() }
                            ?: c.ssrcCname?.takeIf { it.isNotBlank() }
                            ?: "inchat-${c.media}"
                        sdpBuilder.append("a=ssrc:${src.ssrc} cname:$cname\r\n")
                        val msidVal = src.msid?.takeIf { it.isNotBlank() } ?: c.msid?.takeIf { it.isNotBlank() }
                        if (msidVal != null) {
                            sdpBuilder.append("a=ssrc:${src.ssrc} msid:$msidVal\r\n")
                        }
                    }
                } else if (!c.ssrc.isNullOrBlank()) {
                    val cname = c.ssrcCname?.takeIf { it.isNotBlank() } ?: "inchat-${c.media}"
                    sdpBuilder.append("a=ssrc:${c.ssrc} cname:$cname\r\n")
                    if (!c.msid.isNullOrBlank()) {
                        sdpBuilder.append("a=ssrc:${c.ssrc} msid:${c.msid}\r\n")
                    }
                }
            }
        }

        val midIndices = contents.mapIndexed { idx, content -> content.name to idx }.toMap()

        return ParsedJingleSdpResult(
            sdp = sdpBuilder.toString(),
            inlineCandidates = allInlineCandidates,
            hasWebRtcTransport = hasWebRtcTransport,
            mediaTypes = contents.map { it.media },
            contentMidIndices = midIndices
        )
    }

    fun parseTransportInfoCandidates(
        jingleXml: String,
        mediaIndexMap: Map<String, Int> = emptyMap()
    ): List<ParsedJingleCandidate> {
        val out = mutableListOf<ParsedJingleCandidate>()
        runCatching {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(StringReader(jingleXml))
            var contentName = ""
            var contentIdx = -1
            var inContent = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase().orEmpty()
                        if (tag == "content") {
                            inContent = true
                            contentIdx += 1
                            contentName = parser.getAttributeValue(null, "name").orEmpty().trim()
                        } else if (inContent && tag == "candidate") {
                            candidateXmlAttrsToLine(parser)?.let { line ->
                                val mid = contentName.ifBlank { "audio" }
                                val mLineIndex = mediaIndexMap[mid]
                                    ?: mid.toIntOrNull()?.takeIf { it in 0..10 }
                                    ?: if (mid.contains("video", ignoreCase = true)) 1 else 0
                                out.add(
                                    ParsedJingleCandidate(
                                        sdpMid = mid,
                                        sdpMLineIndex = mLineIndex,
                                        candidateLine = line
                                    )
                                )
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("content", ignoreCase = true)) {
                            inContent = false
                        }
                    }
                }
                event = parser.next()
            }
        }
        return out
    }

    private fun candidateXmlAttrsToLine(parser: XmlPullParser): String? {
        val foundation = parser.getAttributeValue(null, "foundation").orEmpty()
        val component = parser.getAttributeValue(null, "component").orEmpty()
        val protocol = parser.getAttributeValue(null, "protocol").orEmpty()
        val priority = parser.getAttributeValue(null, "priority").orEmpty()
        val ip = parser.getAttributeValue(null, "ip").orEmpty()
        val port = parser.getAttributeValue(null, "port").orEmpty()
        val type = parser.getAttributeValue(null, "type").orEmpty()
        if (foundation.isBlank() || component.isBlank() || protocol.isBlank() ||
            priority.isBlank() || ip.isBlank() || port.isBlank() || type.isBlank()
        ) {
            return null
        }

        val relAddr = parser.getAttributeValue(null, "rel-addr")
        val relPort = parser.getAttributeValue(null, "rel-port")
        val tcptype = parser.getAttributeValue(null, "tcptype")
        val generation = parser.getAttributeValue(null, "generation") ?: "0"

        return buildString {
            append("candidate:").append(foundation)
            append(' ').append(component)
            append(' ').append(protocol)
            append(' ').append(priority)
            append(' ').append(ip)
            append(' ').append(port)
            append(" typ ").append(type)
            if (!relAddr.isNullOrBlank() && !relPort.isNullOrBlank()) {
                append(" raddr ").append(relAddr)
                append(" rport ").append(relPort)
            }
            if (!tcptype.isNullOrBlank()) {
                append(" tcptype ").append(tcptype)
            }
            append(" generation ").append(generation)
        }
    }

    private fun mapSdpDirectionToSenders(direction: String, isOffer: Boolean): String {
        return when (direction.lowercase()) {
            "sendrecv" -> "both"
            "inactive" -> "none"
            "sendonly" -> if (isOffer) "initiator" else "responder"
            "recvonly" -> if (isOffer) "responder" else "initiator"
            else -> "both"
        }
    }

    private fun mapSendersToSdpDirection(senders: String, isRemoteOffer: Boolean): String {
        return when (senders.lowercase()) {
            "both" -> "sendrecv"
            "none" -> "inactive"
            "initiator" -> if (isRemoteOffer) "sendonly" else "recvonly"
            "responder" -> if (isRemoteOffer) "recvonly" else "sendonly"
            else -> "sendrecv"
        }
    }

    private fun escapeXml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("'", "&apos;")
            .replace("\"", "&quot;")
    }
}

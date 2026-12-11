package com.ndregil.inchat.data.network

import android.content.Context
import android.util.Log
import com.ndregil.inchat.data.model.CallInfo
import com.ndregil.inchat.data.model.CallState
import com.ndregil.inchat.data.model.ConnectionStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jivesoftware.smack.StanzaListener
import org.jivesoftware.smack.filter.StanzaTypeFilter
import org.jivesoftware.smack.iqrequest.AbstractIqRequestHandler
import org.jivesoftware.smack.iqrequest.IQRequestHandler
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.packet.Message
import org.jivesoftware.smack.packet.MessageBuilder
import org.jivesoftware.smack.packet.StandardExtensionElement
import org.jivesoftware.smack.packet.XmlEnvironment
import org.jivesoftware.smack.provider.IQProvider
import org.jivesoftware.smack.provider.ProviderManager
import org.jivesoftware.smack.roster.Roster
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smack.xml.XmlPullParser
import org.jxmpp.jid.BareJid
import org.jxmpp.jid.Jid
import org.jxmpp.jid.impl.JidCreate
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.VideoTrack
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Full WebRTC + Jingle Call Manager for Voice ("Audio") and Video calls.
 * Supports:
 * - XEP-0166 (Jingle), XEP-0167 (Jingle RTP), XEP-0176 (ICE-UDP), XEP-0320 (DTLS-SRTP)
 * - XEP-0353 (Jingle Message Initiation) propose/proceed/reject/retract/accept
 * - XEP-0215 (External Service Discovery) for STUN/TURN + STUN fallbacks
 * - Bidirectional WebRTC audio & video streaming via [WebRtcCallEngine]
 */
class JingleCallManager(
    context: Context,
    private val connectionManager: XmppConnectionManager,
    private val scope: CoroutineScope
) {
    @Volatile
    var accountJid: String = ""
    var isBlockedChecker: ((String) -> Boolean)? = null

    companion object {
        private const val TAG = "JingleCallManager"
        @Volatile
        private var iqProviderRegistered = false
        private const val NS_JINGLE = "urn:xmpp:jingle:1"
        private const val NS_JINGLE_RTP = "urn:xmpp:jingle:apps:rtp:1"
        private const val NS_JINGLE_MESSAGE = "urn:xmpp:jingle-message:0"
        private const val RING_TIMEOUT_MS = 45_000L

        private val ATTR_ACTION_REGEX = Regex("action=['\"]([^'\"]+)['\"]")
        private val ATTR_SID_REGEX = Regex("sid=['\"]([^'\"]+)['\"]")
        private val ATTR_MEDIA_REGEX = Regex("media=['\"]([^'\"]+)['\"]")

        private fun escapeXml(value: String): String {
            return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("'", "&apos;")
                .replace("\"", "&quot;")
        }
    }

    private class RawJingleIQ(
        val action: String,
        val sid: String,
        val rawXml: String
    ) : IQ("jingle", NS_JINGLE) {
        override fun getIQChildElementBuilder(
            xml: IQChildElementXmlStringBuilder
        ): IQChildElementXmlStringBuilder {
            if (action.isNotBlank()) xml.attribute("action", action)
            if (sid.isNotBlank()) xml.attribute("sid", sid)
            xml.setEmptyElement()
            return xml
        }
    }

    private object RawJingleIQProvider : IQProvider<RawJingleIQ>() {
        override fun parse(
            parser: XmlPullParser,
            initialDepth: Int,
            xmlEnvironment: XmlEnvironment?
        ): RawJingleIQ {
            val action = parser.getAttributeValue(null, "action").orEmpty()
            val sid = parser.getAttributeValue(null, "sid").orEmpty()
            val sb = StringBuilder()
            val nsStack = ArrayDeque<String>()

            fun appendStartTag() {
                val tagName = parser.name ?: "element"
                val elemNs = parser.namespace.orEmpty()
                val parentNs = nsStack.lastOrNull().orEmpty()
                sb.append('<').append(tagName)
                if (elemNs.isNotBlank() && elemNs != parentNs) {
                    sb.append(" xmlns='").append(escapeXml(elemNs)).append('\'')
                }
                for (i in 0 until parser.attributeCount) {
                    val attrName = parser.getAttributeName(i)
                    val attrVal = parser.getAttributeValue(i) ?: ""
                    if (attrName != "xmlns") {
                        sb.append(' ').append(attrName).append("='")
                            .append(escapeXml(attrVal)).append('\'')
                    }
                }
                sb.append('>')
                nsStack.addLast(elemNs.ifBlank { parentNs })
            }

            appendStartTag()

            while (true) {
                val event = parser.next()
                when (event) {
                    XmlPullParser.Event.START_ELEMENT -> appendStartTag()
                    XmlPullParser.Event.TEXT_CHARACTERS -> {
                        val txt = parser.text
                        if (!txt.isNullOrEmpty()) {
                            sb.append(escapeXml(txt))
                        }
                    }
                    XmlPullParser.Event.END_ELEMENT -> {
                        val tagName = parser.name ?: "element"
                        sb.append("</").append(tagName).append('>')
                        if (nsStack.isNotEmpty()) nsStack.removeLast()
                        if (parser.depth == initialDepth) break
                    }
                    XmlPullParser.Event.END_DOCUMENT -> break
                    else -> {}
                }
            }

            return RawJingleIQ(action = action, sid = sid, rawXml = sb.toString())
        }
    }

    val webrtcEngine = WebRtcCallEngine(context)
    private val xep0215Manager = Xep0215ExternalServiceManager()

    private val _currentCall = MutableStateFlow<CallInfo?>(null)
    val currentCall: StateFlow<CallInfo?> = _currentCall.asStateFlow()

    val eglBaseContext: EglBase.Context
        get() = webrtcEngine.eglBaseContext
    val localVideoTrack: StateFlow<VideoTrack?> = webrtcEngine.localVideoTrack
    val remoteVideoTrack: StateFlow<VideoTrack?> = webrtcEngine.remoteVideoTrack

    private var durationJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var sessionJob: Job? = null

    @Volatile
    private var registeredConnection: XMPPTCPConnection? = null
    private var jingleIqHandler: AbstractIqRequestHandler? = null
    private var jingleMessageListener: StanzaListener? = null

    // Active session signaling state
    @Volatile
    private var activeFullPeerJid: Jid? = null
    @Volatile
    private var activeBarePeerJid: BareJid? = null
    @Volatile
    private var jingleSessionInitiated: Boolean = false
    @Volatile
    private var jingleSessionAccepted: Boolean = false
    @Volatile
    private var acceptedByUser: Boolean = false
    @Volatile
    private var pendingRemoteOfferXml: String? = null
    @Volatile
    private var localIceCredentials: Map<String, JingleIceCredentials> = emptyMap()
    @Volatile
    private var mediaIndexMap: Map<String, Int> = emptyMap()
    @Volatile
    private var webrtcReadyDeferred: CompletableDeferred<Boolean>? = null

    private val pendingLocalCandidates = CopyOnWriteArrayList<IceCandidate>()
    private val pendingRemoteCandidates = CopyOnWriteArrayList<ParsedJingleCandidate>()

    init {
        registerProviderOnce()

        scope.launch {
            connectionManager.connectionStatus.collect { status ->
                when (status) {
                    ConnectionStatus.CONNECTED -> setupListeners()
                    ConnectionStatus.DISCONNECTED, ConnectionStatus.ERROR -> {
                        val call = _currentCall.value
                        if (call != null && call.state != CallState.ENDED) {
                            finishCallWithStatus(call.callId, "Koneksi XMPP terputus")
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    private fun registerProviderOnce() {
        if (iqProviderRegistered) return
        synchronized(Companion) {
            if (!iqProviderRegistered) {
                try {
                    ProviderManager.addIQProvider("jingle", NS_JINGLE, RawJingleIQProvider)
                    iqProviderRegistered = true
                } catch (e: Exception) {
                    Log.w(TAG, "Register RawJingleIQProvider note: ${e.message}")
                }
            }
        }
    }

    @Synchronized
    private fun setupListeners() {
        registerProviderOnce()

        val connection = connectionManager.getRawConnection() ?: return
        if (registeredConnection === connection && jingleIqHandler != null && jingleMessageListener != null) {
            return
        }

        registeredConnection?.let { oldConn ->
            jingleIqHandler?.let { try { oldConn.unregisterIQRequestHandler(it) } catch (_: Exception) {} }
            jingleMessageListener?.let { try { oldConn.removeAsyncStanzaListener(it) } catch (_: Exception) {} }
        }

        val iqHandler = object : AbstractIqRequestHandler(
            "jingle",
            NS_JINGLE,
            IQ.Type.set,
            IQRequestHandler.Mode.async
        ) {
            override fun handleIQRequest(iqRequest: IQ): IQ {
                handleJingleStanza(iqRequest)
                return IQ.createResultIQ(iqRequest)
            }
        }

        val msgListener = StanzaListener { stanza ->
            val msg = stanza as? Message ?: return@StanzaListener
            handleJingleMessageStanza(msg)
        }

        connection.registerIQRequestHandler(iqHandler)
        connection.addAsyncStanzaListener(msgListener, StanzaTypeFilter(Message::class.java))

        registeredConnection = connection
        jingleIqHandler = iqHandler
        jingleMessageListener = msgListener
        Log.i(TAG, "Registered WebRTC Jingle IQRequestHandler and XEP-0353 Message listener")
    }

    private fun handleJingleMessageStanza(msg: Message) {
        val ext = msg.extensions.firstOrNull { it.namespace == NS_JINGLE_MESSAGE } ?: return
        val xml = try {
            ext.toXML(XmlEnvironment.EMPTY).toString()
        } catch (_: Throwable) {
            ""
        }
        if (xml.isBlank()) return
        val elemName = ext.elementName
        val sid = Regex("id=['\"]([^'\"]+)['\"]").find(xml)?.groupValues?.get(1) ?: return
        val fromJid = msg.from ?: return
        val fromBare = fromJid.asBareJid()

        if (isBlockedChecker?.invoke(fromBare.toString()) == true) {
            Log.i(TAG, "Rejecting incoming Jingle message proposal from blocked contact $fromBare")
            if (elemName == "propose") {
                sendJingleMessageAction(fromBare, "reject", sid)
            }
            return
        }

        Log.d(TAG, "Received XEP-0353 <$elemName id='$sid'> from $fromJid")

        when (elemName) {
            "propose" -> {
                val connection = connectionManager.getRawConnection()
                val myBare = connection?.user?.asBareJid()
                if (myBare != null && fromBare == myBare) {
                    return
                }
                if (_currentCall.value != null) {
                    sendJingleMessageAction(fromBare, "reject", sid)
                    return
                }
                val isVideo = ATTR_MEDIA_REGEX.find(xml)?.groupValues?.get(1)?.equals("video", ignoreCase = true) == true ||
                    xml.contains("video", ignoreCase = true)
                val callType = if (isVideo) "Video" else "Audio"
                resetSessionStateForNewCall()
                activeFullPeerJid = if (fromJid.hasResource()) fromJid else null
                activeBarePeerJid = fromBare
                jingleSessionInitiated = false
                _currentCall.value = CallInfo(
                    callId = sid,
                    remoteJid = fromBare.toString(),
                    remoteNickname = fromBare.localpartOrNull?.asUnescapedString() ?: fromBare.toString(),
                    callType = callType,
                    state = CallState.INCOMING_RINGING,
                    isVideoEnabled = isVideo,
                    isSpeakerOn = isVideo,
                    statusDetail = "Panggilan masuk...",
                    accountJid = accountJid
                )
                startRingTimeout(sid)
            }
            "proceed" -> {
                val call = _currentCall.value
                if (call != null && call.callId == sid && call.state == CallState.OUTGOING_RINGING) {
                    activeFullPeerJid = fromJid
                    ringTimeoutJob?.cancel()
                    _currentCall.update { current ->
                        current?.takeIf { it.callId == sid }?.copy(
                            state = CallState.CONNECTED,
                            startTime = System.currentTimeMillis(),
                            statusDetail = "Menyambung media (ICE)..."
                        )
                    }
                    startDurationCounter()

                    if (!jingleSessionInitiated) {
                        val connection = connectionManager.getRawConnection()
                        if (connection != null && connection.isAuthenticated) {
                            scope.launch(Dispatchers.IO) {
                                val ready = webrtcReadyDeferred?.await() ?: false
                                if (ready && _currentCall.value?.callId == sid && !jingleSessionInitiated) {
                                    sendOutgoingOfferInitiate(
                                        connection = connection,
                                        targetFullJid = fromJid,
                                        callId = sid
                                    )
                                }
                            }
                        }
                    }
                }
            }
            "accept" -> {
                val call = _currentCall.value
                if (call != null && call.callId == sid && call.state == CallState.INCOMING_RINGING) {
                    finishCallWithStatus(sid, "Dijawab di perangkat lain")
                }
            }
            "reject", "retract" -> {
                val call = _currentCall.value
                if (call != null && call.callId == sid) {
                    val reasonText = if (elemName == "reject") "Panggilan ditolak" else "Panggilan dibatalkan"
                    finishCallWithStatus(sid, reasonText)
                }
            }
        }
    }

    private fun handleJingleStanza(iq: IQ) {
        val jingleXml = when (iq) {
            is RawJingleIQ -> iq.rawXml
            else -> try {
                val childXml = iq.childElementXML?.toString()
                if (!childXml.isNullOrBlank()) childXml else iq.toXML(XmlEnvironment.EMPTY).toString()
            } catch (_: Throwable) {
                try {
                    iq.toXML(XmlEnvironment.EMPTY).toString()
                } catch (_: Throwable) {
                    ""
                }
            }
        }
        if (jingleXml.isBlank()) return

        val action = (iq as? RawJingleIQ)?.action?.takeIf { it.isNotBlank() }
            ?: ATTR_ACTION_REGEX.find(jingleXml)?.groupValues?.get(1)
            ?: return
        val sid = (iq as? RawJingleIQ)?.sid?.takeIf { it.isNotBlank() }
            ?: ATTR_SID_REGEX.find(jingleXml)?.groupValues?.get(1)
            ?: return
        val fromJid = iq.from ?: return
        val fromBare = fromJid.asBareJid()

        if (isBlockedChecker?.invoke(fromBare.toString()) == true) {
            Log.i(TAG, "Rejecting incoming Jingle session from blocked contact $fromBare")
            if (action == "session-initiate") {
                sendTerminateToJid(fromJid, sid, "decline")
            }
            return
        }

        Log.d(TAG, "Received Jingle IQ: action=$action, sid=$sid, from=$fromJid")

        when (action) {
            "session-initiate" -> {
                val existing = _currentCall.value
                if (existing != null && existing.callId != sid) {
                    sendTerminateToJid(fromJid, sid, "busy")
                    return
                }

                val parsedOffer = JingleSdpMapper.jingleToSdpAndCandidates(jingleXml, isRemoteOffer = true)
                val isVideo = parsedOffer.mediaTypes.any { it == "video" } ||
                    ATTR_MEDIA_REGEX.find(jingleXml)?.groupValues?.get(1)?.equals("video", ignoreCase = true) == true ||
                    jingleXml.contains("media='video'", ignoreCase = true) ||
                    jingleXml.contains("media=\"video\"", ignoreCase = true)
                val callType = if (isVideo) "Video" else "Audio"

                if (existing != null && existing.callId == sid) {
                    // Already created via XEP-0353 propose
                    activeFullPeerJid = fromJid
                    jingleSessionInitiated = true
                    pendingRemoteOfferXml = jingleXml
                    parsedOffer.inlineCandidates.forEach { pendingRemoteCandidates.add(it) }

                    // If user already tapped accept after sending XEP-0353 <proceed/>, answer immediately
                    if (acceptedByUser && !jingleSessionAccepted) {
                        val connection = connectionManager.getRawConnection()
                        if (connection != null && connection.isAuthenticated) {
                            scope.launch(Dispatchers.IO) {
                                val ready = webrtcReadyDeferred?.await() ?: false
                                if (ready && _currentCall.value?.callId == sid && !jingleSessionAccepted) {
                                    completeIncomingSessionAccept(connection, fromJid, sid, jingleXml)
                                }
                            }
                        }
                    }
                    return
                }

                // Fresh direct Jingle session-initiate
                resetSessionStateForNewCall()
                activeFullPeerJid = fromJid
                activeBarePeerJid = fromBare
                jingleSessionInitiated = true
                pendingRemoteOfferXml = jingleXml
                parsedOffer.inlineCandidates.forEach { pendingRemoteCandidates.add(it) }

                _currentCall.value = CallInfo(
                    callId = sid,
                    remoteJid = fromBare.toString(),
                    remoteNickname = fromBare.localpartOrNull?.asUnescapedString() ?: fromBare.toString(),
                    callType = callType,
                    state = CallState.INCOMING_RINGING,
                    isVideoEnabled = isVideo,
                    isSpeakerOn = isVideo,
                    statusDetail = "Panggilan masuk...",
                    accountJid = accountJid
                )
                startRingTimeout(sid)
            }
            "session-accept" -> {
                val call = _currentCall.value
                if (call != null && call.callId == sid) {
                    activeFullPeerJid = fromJid
                    ringTimeoutJob?.cancel()
                    _currentCall.update { current ->
                        current?.takeIf { it.callId == sid }?.copy(
                            state = CallState.CONNECTED,
                            startTime = if (current.startTime > 0) current.startTime else System.currentTimeMillis(),
                            statusDetail = "Menyambung media (ICE)..."
                        )
                    }
                    startDurationCounter()

                    val parsedAnswer = JingleSdpMapper.jingleToSdpAndCandidates(jingleXml, isRemoteOffer = false)
                    scope.launch(Dispatchers.IO) {
                        val ready = webrtcReadyDeferred?.await() ?: false
                        if (!ready || _currentCall.value?.callId != sid) return@launch
                        if (parsedAnswer.hasWebRtcTransport && parsedAnswer.sdp.isNotBlank()) {
                            webrtcEngine.applyRemoteAnswer(sid, parsedAnswer.sdp)
                                .onSuccess {
                                    parsedAnswer.inlineCandidates.forEach { cand ->
                                        webrtcEngine.addRemoteIceCandidate(
                                            sid,
                                            IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.candidateLine)
                                        )
                                    }
                                    pendingRemoteCandidates.toList().forEach { cand ->
                                        webrtcEngine.addRemoteIceCandidate(
                                            sid,
                                            IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.candidateLine)
                                        )
                                    }
                                    pendingRemoteCandidates.clear()
                                }
                                .onFailure { err ->
                                    Log.w(TAG, "applyRemoteAnswer failed: ${err.message}")
                                    finishCallWithStatus(sid, "Gagal negosiasi media")
                                }
                        } else {
                            Log.w(TAG, "Peer session-accept lacked WebRTC ICE/DTLS transport")
                            _currentCall.update { current ->
                                current?.takeIf { it.callId == sid }?.copy(
                                    statusDetail = "Lawan tidak mengirim transport WebRTC"
                                )
                            }
                        }
                    }
                }
            }
            "transport-info" -> {
                val call = _currentCall.value
                if (call != null && call.callId == sid) {
                    val cands = JingleSdpMapper.parseTransportInfoCandidates(jingleXml, mediaIndexMap)
                    if (cands.isNotEmpty()) {
                        val deferred = webrtcReadyDeferred
                        if (deferred != null && deferred.isCompleted && deferred.getCompleted()) {
                            cands.forEach { cand ->
                                webrtcEngine.addRemoteIceCandidate(
                                    sid,
                                    IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.candidateLine)
                                )
                            }
                        } else {
                            pendingRemoteCandidates.addAll(cands)
                        }
                    }
                }
            }
            "session-terminate" -> {
                val call = _currentCall.value
                if (call != null && call.callId == sid) {
                    val detail = when {
                        jingleXml.contains("<decline") -> "Panggilan ditolak"
                        jingleXml.contains("<busy") -> "Sedang sibuk"
                        jingleXml.contains("<timeout") -> "Tidak ada jawaban"
                        else -> "Panggilan berakhir"
                    }
                    finishCallWithStatus(sid, detail)
                }
            }
        }
    }

    fun initiateCall(remoteJid: String, remoteNickname: String, callType: String): Result<Unit> {
        if (_currentCall.value != null) {
            return Result.failure(IllegalStateException("Sedang ada panggilan aktif."))
        }

        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isAuthenticated) {
            return Result.failure(IllegalStateException("Belum terhubung ke server XMPP."))
        }

        setupListeners()

        val parsedJid = try {
            JidCreate.from(remoteJid.trim())
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Format JID tujuan tidak valid."))
        }

        val bareJid = parsedJid.asBareJid()
        val isVideo = callType.equals("Video", ignoreCase = true)
        val normalizedType = if (isVideo) "Video" else "Audio"
        val mediaTag = if (isVideo) "video" else "audio"

        val fullTargetJid: Jid? = if (parsedJid.hasResource()) {
            parsedJid
        } else {
            resolveBestFullJid(connection, bareJid)
        }

        val callId = UUID.randomUUID().toString()
        resetSessionStateForNewCall()
        activeBarePeerJid = bareJid
        activeFullPeerJid = fullTargetJid
        val readySignal = CompletableDeferred<Boolean>()
        webrtcReadyDeferred = readySignal

        val cleanNick = remoteNickname.trim().ifBlank {
            bareJid.localpartOrNull?.asUnescapedString() ?: bareJid.toString()
        }

        _currentCall.value = CallInfo(
            callId = callId,
            remoteJid = bareJid.toString(),
            remoteNickname = cleanNick,
            callType = normalizedType,
            state = CallState.OUTGOING_RINGING,
            isVideoEnabled = isVideo,
            isSpeakerOn = isVideo,
            statusDetail = if (fullTargetJid != null) "Menyiapkan media & menghubungi..." else "Memanggil perangkat kontak...",
            accountJid = accountJid
        )

        startRingTimeout(callId)

        // 1. Send XEP-0353 <propose/> immediately so all online devices ring
        sendJingleMessagePropose(bareJid, callId, mediaTag)

        // 2. Discover XEP-0215 ICE servers, start WebRTC, and send session-initiate if full JID known
        sessionJob = scope.launch(Dispatchers.IO) {
            try {
                val iceServers = xep0215Manager.discoverIceServers(connection)
                if (_currentCall.value?.callId != callId) {
                    readySignal.complete(false)
                    return@launch
                }

                val startResult = webrtcEngine.startSession(
                    callId = callId,
                    isVideo = isVideo,
                    iceServers = iceServers,
                    callbacks = buildEngineCallbacks(callId)
                )

                if (startResult.isFailure || _currentCall.value?.callId != callId) {
                    readySignal.complete(false)
                    if (_currentCall.value?.callId == callId) {
                        finishCallWithStatus(callId, "Gagal menginisialisasi WebRTC")
                    }
                    return@launch
                }

                readySignal.complete(true)

                val target = activeFullPeerJid
                if (target != null && target.hasResource() && !jingleSessionInitiated) {
                    sendOutgoingOfferInitiate(connection, target, callId)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Outgoing WebRTC setup error: ${e.message}", e)
                if (!readySignal.isCompleted) readySignal.complete(false)
                if (_currentCall.value?.callId == callId) {
                    finishCallWithStatus(callId, "Gagal menyiapkan panggilan")
                }
            }
        }

        return Result.success(Unit)
    }

    private suspend fun sendOutgoingOfferInitiate(
        connection: XMPPTCPConnection,
        targetFullJid: Jid,
        callId: String
    ) {
        if (jingleSessionInitiated) return
        val offerResult = webrtcEngine.createOfferAndSetLocal(callId)
        val offer = offerResult.getOrElse { err ->
            Log.e(TAG, "createOffer failed: ${err.message}")
            finishCallWithStatus(callId, "Gagal membuat Offer SDP")
            return
        }

        if (_currentCall.value?.callId != callId) return

        val creds = JingleSdpMapper.extractIceCredentialsFromSdp(offer.description)
        localIceCredentials = creds
        mediaIndexMap = creds.keys.mapIndexed { index, mid -> mid to index }.toMap()

        val contentsXml = JingleSdpMapper.sdpToJingleContentsXml(offer.description, isOffer = true)
        if (contentsXml.isBlank()) {
            finishCallWithStatus(callId, "Gagal mengonversi SDP ke Jingle")
            return
        }

        jingleSessionInitiated = true
        sendJingleIq(
            toJid = targetFullJid,
            action = "session-initiate",
            sid = callId,
            initiator = connection.user?.toString(),
            innerXml = contentsXml,
            onError = { errMsg ->
                Log.w(TAG, "Jingle IQ session-initiate error from $targetFullJid: $errMsg")
            }
        )
        flushPendingLocalCandidates(targetFullJid, callId)
    }

    private fun resolveBestFullJid(connection: XMPPTCPConnection, bareJid: BareJid): Jid? {
        return try {
            val roster = Roster.getInstanceFor(connection)
            val presences = roster.getPresences(bareJid).filter { it.isAvailable && it.from?.hasResource() == true }
            if (presences.isEmpty()) return null

            val jingleCapable = presences.firstOrNull { presence ->
                try {
                    val info = org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoverInfoByUser(presence.from)
                    info?.containsFeature(NS_JINGLE) == true || info?.containsFeature(NS_JINGLE_MESSAGE) == true
                } catch (_: Exception) {
                    false
                }
            }
            (jingleCapable ?: presences.maxByOrNull { it.priority })?.from
        } catch (e: Exception) {
            Log.w(TAG, "Failed resolving full JID for $bareJid: ${e.message}")
            null
        }
    }

    private fun sendJingleMessagePropose(bareJid: BareJid, callId: String, mediaTag: String) {
        val connection = connectionManager.getRawConnection() ?: return
        scope.launch(Dispatchers.IO) {
            try {
                val desc = StandardExtensionElement.builder("description", NS_JINGLE_RTP)
                    .addAttribute("media", mediaTag)
                    .build()
                val propose = StandardExtensionElement.builder("propose", NS_JINGLE_MESSAGE)
                    .addAttribute("id", callId)
                    .addElement(desc)
                    .build()
                val msg = MessageBuilder.buildMessage()
                    .ofType(Message.Type.chat)
                    .to(bareJid)
                    .addExtension(propose)
                    .build()
                connection.sendStanza(msg)
            } catch (e: Exception) {
                Log.w(TAG, "Failed sending XEP-0353 propose: ${e.message}")
            }
        }
    }

    private fun sendJingleMessageAction(targetJid: Jid, actionElement: String, callId: String) {
        val connection = connectionManager.getRawConnection() ?: return
        scope.launch(Dispatchers.IO) {
            try {
                val ext = StandardExtensionElement.builder(actionElement, NS_JINGLE_MESSAGE)
                    .addAttribute("id", callId)
                    .build()
                val msg = MessageBuilder.buildMessage()
                    .ofType(Message.Type.chat)
                    .to(targetJid)
                    .addExtension(ext)
                    .build()
                connection.sendStanza(msg)
            } catch (e: Exception) {
                Log.w(TAG, "Failed sending XEP-0353 $actionElement: ${e.message}")
            }
        }
    }

    fun acceptCall() {
        val call = _currentCall.value ?: return
        if (call.state != CallState.INCOMING_RINGING) return
        val connection = connectionManager.getRawConnection()
        val isVideo = call.callType.equals("Video", ignoreCase = true)

        ringTimeoutJob?.cancel()
        acceptedByUser = true

        _currentCall.update { current ->
            current?.takeIf { it.callId == call.callId }?.copy(
                state = CallState.CONNECTED,
                startTime = System.currentTimeMillis(),
                statusDetail = "Menyambung media (ICE)..."
            )
        }
        startDurationCounter()

        if (connection == null || !connection.isAuthenticated) {
            finishCallWithStatus(call.callId, "Koneksi XMPP terputus")
            return
        }

        val readySignal = CompletableDeferred<Boolean>()
        webrtcReadyDeferred = readySignal

        sessionJob = scope.launch(Dispatchers.IO) {
            try {
                val iceServers = xep0215Manager.discoverIceServers(connection)
                if (_currentCall.value?.callId != call.callId) {
                    readySignal.complete(false)
                    return@launch
                }

                val startResult = webrtcEngine.startSession(
                    callId = call.callId,
                    isVideo = isVideo,
                    iceServers = iceServers,
                    callbacks = buildEngineCallbacks(call.callId)
                )

                if (startResult.isFailure || _currentCall.value?.callId != call.callId) {
                    readySignal.complete(false)
                    if (_currentCall.value?.callId == call.callId) {
                        finishCallWithStatus(call.callId, "Gagal memulai WebRTC")
                    }
                    return@launch
                }

                readySignal.complete(true)

                val offerXml = pendingRemoteOfferXml
                val targetFull = activeFullPeerJid
                if (offerXml != null && targetFull != null && targetFull.hasResource()) {
                    completeIncomingSessionAccept(connection, targetFull, call.callId, offerXml)
                } else {
                    // Caller used XEP-0353 <propose/> without full JID yet -> send <proceed/>
                    (activeFullPeerJid ?: activeBarePeerJid)?.let { target ->
                        sendJingleMessageAction(target, "proceed", call.callId)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "acceptCall WebRTC setup failed: ${e.message}", e)
                if (!readySignal.isCompleted) readySignal.complete(false)
                if (_currentCall.value?.callId == call.callId) {
                    finishCallWithStatus(call.callId, "Gagal menyambungkan panggilan")
                }
            }
        }
    }

    private suspend fun completeIncomingSessionAccept(
        connection: XMPPTCPConnection,
        targetFullJid: Jid,
        callId: String,
        offerXml: String
    ) {
        if (jingleSessionAccepted) return
        val parsedOffer = JingleSdpMapper.jingleToSdpAndCandidates(offerXml, isRemoteOffer = true)
        if (!parsedOffer.hasWebRtcTransport || parsedOffer.sdp.isBlank()) {
            Log.w(TAG, "Incoming session-initiate lacked WebRTC ICE/DTLS transport")
            _currentCall.update { current ->
                current?.takeIf { it.callId == callId }?.copy(
                    statusDetail = "Lawan tidak mendukung WebRTC"
                )
            }
            return
        }

        val answerResult = webrtcEngine.applyRemoteOfferAndCreateAnswer(callId, parsedOffer.sdp)
        val answer = answerResult.getOrElse { err ->
            Log.e(TAG, "applyRemoteOfferAndCreateAnswer failed: ${err.message}")
            finishCallWithStatus(callId, "Gagal negosiasi SDP")
            return
        }

        if (_currentCall.value?.callId != callId) return

        // Feed inline & buffered remote ICE candidates now that remote description is applied
        (parsedOffer.inlineCandidates + pendingRemoteCandidates.toList()).forEach { cand ->
            webrtcEngine.addRemoteIceCandidate(
                callId,
                IceCandidate(cand.sdpMid, cand.sdpMLineIndex, cand.candidateLine)
            )
        }
        pendingRemoteCandidates.clear()

        val creds = JingleSdpMapper.extractIceCredentialsFromSdp(answer.description)
        localIceCredentials = creds
        mediaIndexMap = creds.keys.mapIndexed { index, mid -> mid to index }.toMap()

        val contentsXml = JingleSdpMapper.sdpToJingleContentsXml(answer.description, isOffer = false)
        if (contentsXml.isBlank()) {
            finishCallWithStatus(callId, "Gagal menyusun jawaban Jingle")
            return
        }

        jingleSessionAccepted = true
        sendJingleIq(
            toJid = targetFullJid,
            action = "session-accept",
            sid = callId,
            responder = connection.user?.toString(),
            innerXml = contentsXml
        )

        // Notify own other devices (if any) per XEP-0353
        connection.user?.asBareJid()?.let { ownBare ->
            sendJingleMessageAction(ownBare, "accept", callId)
        }

        flushPendingLocalCandidates(targetFullJid, callId)
    }

    private fun buildEngineCallbacks(callId: String): WebRtcCallEngine.Callbacks {
        return object : WebRtcCallEngine.Callbacks {
            override fun onLocalIceCandidate(candidate: IceCandidate) {
                if (_currentCall.value?.callId != callId) return
                val target = activeFullPeerJid
                val canSendNow = target != null && target.hasResource() &&
                    (jingleSessionAccepted || (jingleSessionInitiated && !acceptedByUser && pendingRemoteOfferXml == null))
                if (canSendNow && target != null) {
                    sendLocalIceCandidateIq(target, callId, candidate)
                } else {
                    pendingLocalCandidates.add(candidate)
                }
            }

            override fun onIceConnectionStateChanged(state: PeerConnection.IceConnectionState) {
                if (_currentCall.value?.callId != callId) return
                when (state) {
                    PeerConnection.IceConnectionState.CHECKING -> {
                        _currentCall.update { current ->
                            current?.takeIf { it.callId == callId && it.state != CallState.ENDED }
                                ?.copy(statusDetail = "Menyambung media (ICE)...")
                        }
                    }
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _currentCall.update { current ->
                            current?.takeIf { it.callId == callId && it.state != CallState.ENDED }
                                ?.copy(
                                    state = CallState.CONNECTED,
                                    startTime = if (current.startTime > 0) current.startTime else System.currentTimeMillis(),
                                    statusDetail = "Terhubung"
                                )
                        }
                        startDurationCounter()
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _currentCall.update { current ->
                            current?.takeIf { it.callId == callId && it.state != CallState.ENDED }
                                ?.copy(statusDetail = "Koneksi media terganggu...")
                        }
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        finishCallWithStatus(callId, "Koneksi media gagal (NAT/Firewall)")
                    }
                    else -> {}
                }
            }

            override fun onEngineError(message: String) {
                if (_currentCall.value?.callId != callId) return
                _currentCall.update { current ->
                    current?.takeIf { it.callId == callId && it.state != CallState.ENDED }
                        ?.copy(statusDetail = message)
                }
            }
        }
    }

    private fun flushPendingLocalCandidates(targetJid: Jid, callId: String) {
        if (pendingLocalCandidates.isEmpty()) return
        val list = pendingLocalCandidates.toList()
        pendingLocalCandidates.clear()
        list.forEach { cand ->
            sendLocalIceCandidateIq(targetJid, callId, cand)
        }
    }

    private fun sendLocalIceCandidateIq(targetJid: Jid, callId: String, candidate: IceCandidate) {
        val mid = candidate.sdpMid?.takeIf { it.isNotBlank() } ?: "audio"
        val creds = localIceCredentials[mid] ?: localIceCredentials.values.firstOrNull()
        val ufrag = creds?.ufrag.orEmpty()
        val pwd = creds?.pwd.orEmpty()
        if (ufrag.isBlank() || pwd.isBlank()) {
            pendingLocalCandidates.add(candidate)
            return
        }
        val innerXml = JingleSdpMapper.candidateToTransportInfoXml(
            sdpMid = mid,
            candidateSdp = candidate.sdp,
            ufrag = ufrag,
            pwd = pwd
        ) ?: return

        sendJingleIq(
            toJid = targetJid,
            action = "transport-info",
            sid = callId,
            innerXml = innerXml
        )
    }

    fun refreshCallPermissions() {
        val callId = _currentCall.value?.callId ?: return
        webrtcEngine.refreshPermissionsAfterGrant(callId)
    }

    fun rejectCall() {
        val call = _currentCall.value ?: return
        ringTimeoutJob?.cancel()
        durationJob?.cancel()
        sessionJob?.cancel()
        activeBarePeerJid?.let { bare ->
            sendJingleMessageAction(bare, "reject", call.callId)
        }
        sendTerminate(call, "decline")
        webrtcEngine.endSession(call.callId)
        resetSessionStateForNewCall()
        _currentCall.value = null
    }

    fun endCall() {
        val call = _currentCall.value ?: return
        ringTimeoutJob?.cancel()
        durationJob?.cancel()
        if (call.state == CallState.OUTGOING_RINGING) {
            activeBarePeerJid?.let { bare ->
                sendJingleMessageAction(bare, "retract", call.callId)
            }
            sendTerminate(call, "cancel")
        } else {
            sendTerminate(call, "success")
        }
        finishCallWithStatus(call.callId, "Panggilan berakhir")
    }

    fun dismissEndedCall() {
        val call = _currentCall.value ?: return
        if (call.state == CallState.ENDED) {
            ringTimeoutJob?.cancel()
            durationJob?.cancel()
            sessionJob?.cancel()
            webrtcEngine.endSession(call.callId)
            resetSessionStateForNewCall()
            _currentCall.value = null
        }
    }

    private fun finishCallWithStatus(callId: String, detail: String) {
        ringTimeoutJob?.cancel()
        durationJob?.cancel()
        sessionJob?.cancel()
        webrtcEngine.endSession(callId)
        val call = _currentCall.value ?: return
        if (call.callId != callId) return
        _currentCall.value = call.copy(
            state = CallState.ENDED,
            statusDetail = detail
        )
        resetSessionStateForNewCall()
        scope.launch {
            delay(1800)
            if (_currentCall.value?.callId == callId && _currentCall.value?.state == CallState.ENDED) {
                _currentCall.value = null
            }
        }
    }

    private fun resetSessionStateForNewCall() {
        sessionJob?.cancel()
        sessionJob = null
        activeFullPeerJid = null
        activeBarePeerJid = null
        jingleSessionInitiated = false
        jingleSessionAccepted = false
        acceptedByUser = false
        pendingRemoteOfferXml = null
        localIceCredentials = emptyMap()
        mediaIndexMap = emptyMap()
        webrtcReadyDeferred?.let { if (!it.isCompleted) it.complete(false) }
        webrtcReadyDeferred = null
        pendingLocalCandidates.clear()
        pendingRemoteCandidates.clear()
    }

    private fun startRingTimeout(callId: String) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = scope.launch {
            delay(RING_TIMEOUT_MS)
            val call = _currentCall.value
            if (call != null && call.callId == callId &&
                (call.state == CallState.OUTGOING_RINGING || call.state == CallState.INCOMING_RINGING)
            ) {
                if (call.state == CallState.OUTGOING_RINGING) {
                    activeBarePeerJid?.let { sendJingleMessageAction(it, "retract", callId) }
                    sendTerminate(call, "timeout")
                } else {
                    activeBarePeerJid?.let { sendJingleMessageAction(it, "reject", callId) }
                    sendTerminate(call, "timeout")
                }
                finishCallWithStatus(callId, "Tidak ada jawaban")
            }
        }
    }

    private fun sendTerminate(call: CallInfo, reason: String) {
        val targetJid = activeFullPeerJid ?: try {
            JidCreate.from(call.remoteJid)
        } catch (_: Exception) {
            null
        } ?: return
        if (jingleSessionInitiated && targetJid.hasResource()) {
            sendTerminateToJid(targetJid, call.callId, reason)
        }
    }

    private fun sendTerminateToJid(targetJid: Jid, sid: String, reason: String) {
        val innerXml = "<reason><$reason/></reason>"
        sendJingleIq(
            toJid = targetJid,
            action = "session-terminate",
            sid = sid,
            innerXml = innerXml
        )
    }

    private fun sendJingleIq(
        toJid: Jid,
        action: String,
        sid: String,
        initiator: String? = null,
        responder: String? = null,
        innerXml: String,
        onError: ((String) -> Unit)? = null
    ) {
        val connection = connectionManager.getRawConnection() ?: return
        val iq = object : IQ("jingle", NS_JINGLE) {
            override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
                xml.attribute("action", action)
                xml.attribute("sid", sid)
                initiator?.let { xml.attribute("initiator", it) }
                responder?.let { xml.attribute("responder", it) }
                xml.rightAngleBracket()
                xml.append(innerXml)
                return xml
            }
        }
        iq.to = toJid
        iq.type = IQ.Type.set

        scope.launch(Dispatchers.IO) {
            try {
                if (onError != null) {
                    connection.sendIqRequestAndWaitForResponse<IQ>(iq)
                } else {
                    connection.sendStanza(iq)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Jingle IQ ($action) send failed to $toJid: ${e.message}")
                onError?.invoke(e.localizedMessage ?: "Error IQ")
            }
        }
    }

    private fun startDurationCounter() {
        durationJob?.cancel()
        durationJob = scope.launch(Dispatchers.Default) {
            while (true) {
                delay(1000)
                var keepGoing = false
                _currentCall.update { current ->
                    if (current != null && current.state == CallState.CONNECTED) {
                        keepGoing = true
                        val duration = ((System.currentTimeMillis() - current.startTime) / 1000).toInt()
                        current.copy(durationSeconds = duration)
                    } else {
                        keepGoing = false
                        current
                    }
                }
                if (!keepGoing) break
            }
        }
    }

    fun toggleMute() {
        var newMuted = false
        _currentCall.update { current ->
            if (current != null) {
                newMuted = !current.isAudioMuted
                current.copy(isAudioMuted = newMuted)
            } else {
                null
            }
        }
        webrtcEngine.setAudioMuted(newMuted)
    }

    fun toggleVideo() {
        var newEnabled: Boolean? = null
        _currentCall.update { current ->
            if (current != null && current.callType.equals("Video", ignoreCase = true)) {
                val toggled = !current.isVideoEnabled
                newEnabled = toggled
                current.copy(isVideoEnabled = toggled)
            } else {
                current
            }
        }
        newEnabled?.let { webrtcEngine.setVideoEnabled(it) }
    }

    fun toggleSpeaker() {
        _currentCall.update { current ->
            current?.copy(isSpeakerOn = !current.isSpeakerOn)
        }
    }

    fun switchCamera() {
        val current = _currentCall.value ?: return
        if (!current.callType.equals("Video", ignoreCase = true)) return
        webrtcEngine.switchCamera { isFront ->
            _currentCall.update { latest ->
                if (latest != null && latest.callId == current.callId) {
                    latest.copy(isFrontCamera = isFront)
                } else {
                    latest
                }
            }
        }
    }
}

package com.ndregil.inchat.data.network

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import com.ndregil.inchat.data.model.JingleFileTransferItem
import com.ndregil.inchat.data.model.JingleTransferDirection
import com.ndregil.inchat.data.model.JingleTransferState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.roster.Roster
import org.jivesoftware.smackx.bytestreams.BytestreamListener
import org.jivesoftware.smackx.bytestreams.BytestreamRequest
import org.jivesoftware.smackx.bytestreams.ibb.InBandBytestreamManager
import org.jivesoftware.smackx.disco.ServiceDiscoveryManager
import org.jxmpp.jid.Jid
import org.jxmpp.jid.impl.JidCreate
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * XEP-0234 (Jingle File Transfer `urn:xmpp:jingle:apps:file-transfer:5`) +
 * XEP-0261 (Jingle In-Band Bytestreams Transport `urn:xmpp:jingle:transports:ibb:1` / `http://jabber.org/protocol/ibb`).
 * Routes Jingle IQs via [JingleCallManager.onNonCallJingleIq] so calls and file transfers never conflict.
 */
class JingleFileTransferManager(
    context: Context,
    private val connectionManager: XmppConnectionManager,
    private val scope: CoroutineScope,
    private val accountJid: String
) {
    companion object {
        private const val TAG = "JingleFileTransfer"
        const val NS_JINGLE = "urn:xmpp:jingle:1"
        const val NS_JINGLE_FT_5 = "urn:xmpp:jingle:apps:file-transfer:5"
        const val NS_JINGLE_FT_4 = "urn:xmpp:jingle:apps:file-transfer:4"
        const val NS_JINGLE_HASHES_2 = "urn:xmpp:hashes:2"
        const val NS_JINGLE_IBB = "urn:xmpp:jingle:transports:ibb:1"
        const val NS_IBB = "http://jabber.org/protocol/ibb"
        private const val DEFAULT_BLOCK_SIZE = 4096
        private const val MAX_IBB_FILE_SIZE_BYTES = 25L * 1024L * 1024L
        private const val ACCEPT_TIMEOUT_MS = 90_000L

        private val ATTR_NAME_REGEX = Regex("""<name[^>]*>([^<]+)</name>""", RegexOption.IGNORE_CASE)
        private val ATTR_SIZE_REGEX = Regex("""<size[^>]*>(\d+)</size>""", RegexOption.IGNORE_CASE)
        private val ATTR_MEDIA_TYPE_REGEX = Regex("""<media-type[^>]*>([^<]+)</media-type>""", RegexOption.IGNORE_CASE)
        private val ATTR_HASH_REGEX = Regex("""<hash[^>]*algo=['"]sha-256['"][^>]*>([^<]+)</hash>""", RegexOption.IGNORE_CASE)
        private val TRANSPORT_SID_REGEX = Regex("""<transport[^>]*\bsid=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
        private val TRANSPORT_BLOCK_REGEX = Regex("""<transport[^>]*\bblock-size=['"](\d+)['"]""", RegexOption.IGNORE_CASE)
        private val CONTENT_CREATOR_REGEX = Regex("""<content[^>]*\bcreator=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
        private val CONTENT_NAME_REGEX = Regex("""<content[^>]*\bname=['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)

        fun isFileTransferJingleXml(rawXml: String): Boolean {
            return rawXml.contains("urn:xmpp:jingle:apps:file-transfer:", ignoreCase = true)
        }

        private fun escapeXml(raw: String): String = buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(ch)
                }
            }
        }
    }

    private data class InternalTransferSession(
        val item: JingleFileTransferItem,
        val peerFullJid: Jid,
        val ibbSid: String,
        val blockSize: Int,
        val contentCreator: String,
        val contentName: String,
        val expectedSha256Base64: String? = null,
        val sourceUri: Uri? = null,
        val rawDescXml: String = "",
        val timeoutJob: Job? = null
    )

    private val appContext = context.applicationContext
    var isBlockedChecker: ((String) -> Boolean)? = null
    var onIncomingFileCompleted: ((JingleFileTransferItem) -> Unit)? = null

    private val sessionsBySid = ConcurrentHashMap<String, InternalTransferSession>()
    private val jingleSidByIbbSid = ConcurrentHashMap<String, String>()
    private val _transfers = MutableStateFlow<List<JingleFileTransferItem>>(emptyList())
    val transfers: StateFlow<List<JingleFileTransferItem>> = _transfers.asStateFlow()

    @Volatile
    private var attachedConnection: XMPPConnection? = null
    private var ibbListener: BytestreamListener? = null

    fun attachToConnection(conn: XMPPConnection) {
        if (attachedConnection === conn && ibbListener != null) return
        detachIbbListener()

        val ibbManager = InBandBytestreamManager.getByteStreamManager(conn)
        ibbManager.defaultBlockSize = DEFAULT_BLOCK_SIZE
        val listener = BytestreamListener { request ->
            handleIncomingIbbRequest(request)
        }
        ibbManager.addIncomingBytestreamListener(listener)
        attachedConnection = conn
        ibbListener = listener
        Log.d(TAG, "Registered XEP-0261 In-Band Bytestream listener")
    }

    fun handleIncomingJingleIq(iq: IQ, action: String, sid: String, rawXml: String): IQ? {
        if (sid.isBlank()) return null
        val isKnownSession = sessionsBySid.containsKey(sid)
        val isFtInitiate = action == "session-initiate" && isFileTransferJingleXml(rawXml)
        if (!isKnownSession && !isFtInitiate) {
            return null
        }

        val fromJid = iq.from ?: return IQ.createResultIQ(iq)
        val fromBare = fromJid.asBareJid().toString()
        if (isBlockedChecker?.invoke(fromBare) == true) {
            if (action == "session-initiate") {
                sendTerminateIq(fromJid, sid, "decline")
            }
            return IQ.createResultIQ(iq)
        }

        when (action) {
            "session-initiate" -> handleSessionInitiate(fromJid, sid, rawXml)
            "session-accept" -> handleSessionAccept(sid, rawXml)
            "session-terminate" -> handleSessionTerminate(sid, rawXml)
        }
        return IQ.createResultIQ(iq)
    }

    private fun handleSessionInitiate(fromJid: Jid, sid: String, rawXml: String) {
        val fileName = ATTR_NAME_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.trim()
            ?.ifBlank { "file_${sid.take(6)}" } ?: "file_${sid.take(6)}"
        val fileSize = ATTR_SIZE_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val mimeType = ATTR_MEDIA_TYPE_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.trim()
            ?: "application/octet-stream"
        val expectedHash = ATTR_HASH_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.trim()
        val ibbSid = TRANSPORT_SID_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.trim() ?: sid
        val blockSize = TRANSPORT_BLOCK_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(1024, 65535) ?: DEFAULT_BLOCK_SIZE
        val creator = CONTENT_CREATOR_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.trim() ?: "initiator"
        val contentName = CONTENT_NAME_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.trim() ?: "file"

        if (!rawXml.contains("urn:xmpp:jingle:transports:ibb:", ignoreCase = true) || fileSize > MAX_IBB_FILE_SIZE_BYTES) {
            sendTerminateIq(fromJid, sid, "unsupported-transports")
            return
        }

        val item = JingleFileTransferItem(
            sid = sid,
            peerJid = fromJid.asBareJid().toString(),
            fileName = sanitizeFileName(fileName),
            fileSize = fileSize,
            mimeType = mimeType,
            direction = JingleTransferDirection.INCOMING,
            state = JingleTransferState.PENDING_APPROVAL,
            accountJid = accountJid
        )

        val timeoutJob = scope.launch {
            delay(ACCEPT_TIMEOUT_MS)
            val current = sessionsBySid[sid]
            if (current != null && current.item.state == JingleTransferState.PENDING_APPROVAL) {
                sendTerminateIq(current.peerFullJid, sid, "timeout")
                updateTransferState(sid) { it.copy(state = JingleTransferState.FAILED, errorMessage = "Timeout") }
            }
        }

        val descStart = rawXml.indexOf("<description")
        val descEnd = rawXml.indexOf("</description>")
        val rawDesc = if (descStart in 0 until descEnd) {
            rawXml.substring(descStart, descEnd + "</description>".length)
        } else {
            "<description xmlns='$NS_JINGLE_FT_5'><file><name>${escapeXml(item.fileName)}</name><size>${item.fileSize}</size></file></description>"
        }

        sessionsBySid[sid] = InternalTransferSession(
            item = item,
            peerFullJid = fromJid,
            ibbSid = ibbSid,
            blockSize = blockSize,
            contentCreator = creator,
            contentName = contentName,
            expectedSha256Base64 = expectedHash,
            rawDescXml = rawDesc,
            timeoutJob = timeoutJob
        )
        jingleSidByIbbSid[ibbSid] = sid
        publishTransfersSnapshot()
        Log.i(TAG, "Incoming XEP-0234/0261 Jingle file transfer '$fileName' (${fileSize}B) from $fromJid")
    }

    private fun handleSessionAccept(sid: String, rawXml: String) {
        val session = sessionsBySid[sid] ?: return
        session.timeoutJob?.cancel()
        val peerBlockSize = TRANSPORT_BLOCK_REGEX.find(rawXml)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(512, session.blockSize) ?: session.blockSize

        updateTransferState(sid) { it.copy(state = JingleTransferState.TRANSFERRING) }
        scope.launch(Dispatchers.IO) {
            streamOutgoingFileViaIbb(session.copy(blockSize = peerBlockSize))
        }
    }

    private fun handleSessionTerminate(sid: String, rawXml: String) {
        val session = sessionsBySid[sid] ?: return
        session.timeoutJob?.cancel()
        jingleSidByIbbSid.remove(session.ibbSid)
        val isSuccess = rawXml.contains("<success", ignoreCase = true)
        val isDecline = rawXml.contains("<decline", ignoreCase = true)
        val isCancel = rawXml.contains("<cancel", ignoreCase = true)
        val nextState = when {
            isSuccess -> JingleTransferState.COMPLETED
            isDecline -> JingleTransferState.DECLINED
            isCancel -> JingleTransferState.CANCELLED
            else -> JingleTransferState.FAILED
        }
        updateTransferState(sid) {
            if (it.state == JingleTransferState.COMPLETED) it else it.copy(state = nextState)
        }
    }

    suspend fun sendFileViaJingle(
        peerJid: String,
        fileUri: Uri,
        explicitFileName: String? = null,
        explicitMimeType: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val conn = connectionManager.getRawConnection()
            ?: return@withContext Result.failure(IllegalStateException("XMPP tidak terhubung."))
        if (!conn.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Akun XMPP belum terautentikasi."))
        }
        attachToConnection(conn)

        val peerBare = peerJid.trim().substringBefore("/")
        if (!peerBare.contains("@")) {
            return@withContext Result.failure(IllegalArgumentException("JID tujuan tidak valid."))
        }

        val resolvedFullPeer = resolveCapablePeerFullJid(conn, peerJid)
            ?: return@withContext Result.failure(
                IllegalStateException("Kontak sedang offline atau tidak memiliki resource aktif untuk transfer P2P.")
            )

        val meta = readUriMetadataAndSha256(fileUri, explicitFileName, explicitMimeType)
            ?: return@withContext Result.failure(IllegalStateException("Gagal membaca file sumber."))
        if (meta.size <= 0L) {
            return@withContext Result.failure(IllegalStateException("File kosong tidak dapat dikirim."))
        }
        if (meta.size > MAX_IBB_FILE_SIZE_BYTES) {
            return@withContext Result.failure(IllegalStateException("Batas ukuran transfer P2P IBB adalah 25 MB."))
        }

        val sid = "ft_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val ibbSid = "ibb_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val myFullJid = conn.user?.toString() ?: accountJid

        val descXml = buildString {
            append("<description xmlns='").append(NS_JINGLE_FT_5).append("'>")
            append("<file>")
            append("<name>").append(escapeXml(meta.name)).append("</name>")
            append("<size>").append(meta.size).append("</size>")
            append("<media-type>").append(escapeXml(meta.mimeType)).append("</media-type>")
            append("<hash xmlns='").append(NS_JINGLE_HASHES_2).append("' algo='sha-256'>")
            append(meta.sha256Base64)
            append("</hash>")
            append("</file>")
            append("</description>")
        }
        val innerXml = buildString {
            append("<content creator='initiator' name='file'>")
            append(descXml)
            append("<transport xmlns='").append(NS_JINGLE_IBB)
                .append("' block-size='").append(DEFAULT_BLOCK_SIZE)
                .append("' sid='").append(ibbSid)
                .append("' stanza='iq'/>")
            append("</content>")
        }

        val item = JingleFileTransferItem(
            sid = sid,
            peerJid = peerBare,
            fileName = meta.name,
            fileSize = meta.size,
            mimeType = meta.mimeType,
            direction = JingleTransferDirection.OUTGOING,
            state = JingleTransferState.PENDING_APPROVAL,
            localFileUri = fileUri.toString(),
            accountJid = accountJid
        )

        val timeoutJob = scope.launch {
            delay(ACCEPT_TIMEOUT_MS)
            val current = sessionsBySid[sid]
            if (current != null && current.item.state == JingleTransferState.PENDING_APPROVAL) {
                sendTerminateIq(resolvedFullPeer, sid, "timeout")
                updateTransferState(sid) {
                    it.copy(state = JingleTransferState.FAILED, errorMessage = "Tidak direspon oleh penerima")
                }
            }
        }

        sessionsBySid[sid] = InternalTransferSession(
            item = item,
            peerFullJid = resolvedFullPeer,
            ibbSid = ibbSid,
            blockSize = DEFAULT_BLOCK_SIZE,
            contentCreator = "initiator",
            contentName = "file",
            expectedSha256Base64 = meta.sha256Base64,
            sourceUri = fileUri,
            rawDescXml = descXml,
            timeoutJob = timeoutJob
        )
        jingleSidByIbbSid[ibbSid] = sid
        publishTransfersSnapshot()

        return@withContext try {
            val iq = buildJingleIq(
                toJid = resolvedFullPeer,
                action = "session-initiate",
                sid = sid,
                initiator = myFullJid,
                innerXml = innerXml
            )
            conn.sendIqRequestAndWaitForResponse<IQ>(iq)
            Log.i(TAG, "Sent Jingle FT session-initiate ($sid) to $resolvedFullPeer")
            Result.success(sid)
        } catch (e: Exception) {
            timeoutJob.cancel()
            jingleSidByIbbSid.remove(ibbSid)
            updateTransferState(sid) {
                it.copy(state = JingleTransferState.FAILED, errorMessage = e.message ?: "Gagal mengirim sesi Jingle")
            }
            Result.failure(e)
        }
    }

    fun acceptTransfer(sid: String) {
        val session = sessionsBySid[sid] ?: return
        if (session.item.direction != JingleTransferDirection.INCOMING ||
            session.item.state != JingleTransferState.PENDING_APPROVAL
        ) {
            return
        }
        session.timeoutJob?.cancel()
        val conn = connectionManager.getRawConnection() ?: return
        attachToConnection(conn)

        updateTransferState(sid) { it.copy(state = JingleTransferState.TRANSFERRING) }
        val innerXml = buildString {
            append("<content creator='").append(escapeXml(session.contentCreator))
                .append("' name='").append(escapeXml(session.contentName)).append("'>")
            append(session.rawDescXml)
            append("<transport xmlns='").append(NS_JINGLE_IBB)
                .append("' block-size='").append(session.blockSize)
                .append("' sid='").append(escapeXml(session.ibbSid))
                .append("' stanza='iq'/>")
            append("</content>")
        }
        scope.launch(Dispatchers.IO) {
            try {
                val iq = buildJingleIq(
                    toJid = session.peerFullJid,
                    action = "session-accept",
                    sid = sid,
                    responder = conn.user?.toString(),
                    innerXml = innerXml
                )
                conn.sendIqRequestAndWaitForResponse<IQ>(iq)
                Log.i(TAG, "Accepted Jingle FT $sid, waiting for XEP-0261 IBB stream ${session.ibbSid}")
            } catch (e: Exception) {
                updateTransferState(sid) {
                    it.copy(state = JingleTransferState.FAILED, errorMessage = e.message ?: "Gagal menerima sesi")
                }
            }
        }
    }

    fun declineTransfer(sid: String) {
        val session = sessionsBySid[sid] ?: return
        session.timeoutJob?.cancel()
        jingleSidByIbbSid.remove(session.ibbSid)
        sendTerminateIq(session.peerFullJid, sid, "decline")
        updateTransferState(sid) { it.copy(state = JingleTransferState.DECLINED) }
    }

    fun dismissTransfer(sid: String) {
        val session = sessionsBySid.remove(sid)
        session?.timeoutJob?.cancel()
        if (session != null) {
            jingleSidByIbbSid.remove(session.ibbSid)
        }
        publishTransfersSnapshot()
    }

    private suspend fun streamOutgoingFileViaIbb(session: InternalTransferSession) {
        val sid = session.item.sid
        val conn = connectionManager.getRawConnection() ?: run {
            updateTransferState(sid) { it.copy(state = JingleTransferState.FAILED, errorMessage = "Koneksi terputus") }
            return
        }
        val uri = session.sourceUri ?: run {
            updateTransferState(sid) { it.copy(state = JingleTransferState.FAILED, errorMessage = "Sumber file hilang") }
            return
        }
        try {
            val ibbManager = InBandBytestreamManager.getByteStreamManager(conn)
            ibbManager.defaultBlockSize = session.blockSize
            val ibbSession = ibbManager.establishSession(session.peerFullJid, session.ibbSid)
            var wasAborted = false
            try {
                val out = ibbSession.outputStream
                var sentBytes = 0L
                val buf = ByteArray(session.blockSize)
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    while (true) {
                        val currentState = sessionsBySid[sid]?.item?.state
                        if (currentState == JingleTransferState.CANCELLED || currentState == JingleTransferState.DECLINED) {
                            wasAborted = true
                            break
                        }
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        sentBytes += read
                        updateTransferState(sid) {
                            it.copy(bytesTransferred = sentBytes, state = JingleTransferState.TRANSFERRING)
                        }
                    }
                    if (!wasAborted) {
                        out.flush()
                    }
                } ?: throw IllegalStateException("Tidak dapat membuka file")
            } finally {
                runCatching { ibbSession.close() }
            }
            if (wasAborted) return

            sendTerminateIq(session.peerFullJid, sid, "success")
            jingleSidByIbbSid.remove(session.ibbSid)
            updateTransferState(sid) {
                it.copy(bytesTransferred = it.fileSize, state = JingleTransferState.COMPLETED)
            }
            Log.i(TAG, "Completed outgoing XEP-0234/0261 file transfer $sid (${session.item.fileSize}B)")
        } catch (e: Exception) {
            Log.w(TAG, "Outgoing IBB transfer $sid failed: ${e.message}", e)
            jingleSidByIbbSid.remove(session.ibbSid)
            sendTerminateIq(session.peerFullJid, sid, "failed-transport")
            updateTransferState(sid) {
                it.copy(state = JingleTransferState.FAILED, errorMessage = e.message ?: "Gagal mengirim data")
            }
        }
    }

    private fun handleIncomingIbbRequest(request: BytestreamRequest) {
        val ibbSid = request.sessionID
        val jingleSid = jingleSidByIbbSid[ibbSid]
        val session = jingleSid?.let { sessionsBySid[it] }
        if (session == null ||
            (session.item.state != JingleTransferState.TRANSFERRING &&
                session.item.state != JingleTransferState.PENDING_APPROVAL)
        ) {
            runCatching { request.reject() }
            return
        }

        scope.launch(Dispatchers.IO) {
            val sid = session.item.sid
            try {
                val receiveDir = File(appContext.filesDir, "jingle_received").apply { mkdirs() }
                val outFile = File(receiveDir, "${sid}_${sanitizeFileName(session.item.fileName)}")
                val digest = MessageDigest.getInstance("SHA-256")
                var receivedBytes = 0L

                val ibbSession = request.accept()
                try {
                    val input = ibbSession.inputStream
                    val buf = ByteArray(DEFAULT_BLOCK_SIZE)
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            fos.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            receivedBytes += read
                            updateTransferState(sid) {
                                it.copy(bytesTransferred = receivedBytes, state = JingleTransferState.TRANSFERRING)
                            }
                        }
                        fos.flush()
                    }
                } finally {
                    runCatching { ibbSession.close() }
                }

                val actualSha256 = Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
                if (!session.expectedSha256Base64.isNullOrBlank() &&
                    !actualSha256.equals(session.expectedSha256Base64, ignoreCase = false)
                ) {
                    runCatching { outFile.delete() }
                    sendTerminateIq(session.peerFullJid, sid, "failed-application")
                    updateTransferState(sid) {
                        it.copy(state = JingleTransferState.FAILED, errorMessage = "Verifikasi SHA-256 tidak cocok")
                    }
                    return@launch
                }

                val contentUri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    outFile
                ).toString()

                jingleSidByIbbSid.remove(ibbSid)
                sendTerminateIq(session.peerFullJid, sid, "success")
                updateTransferState(sid) {
                    it.copy(
                        bytesTransferred = receivedBytes,
                        state = JingleTransferState.COMPLETED,
                        localFileUri = contentUri
                    )
                }
                sessionsBySid[sid]?.item?.let { completed ->
                    onIncomingFileCompleted?.invoke(completed)
                }
                Log.i(TAG, "Received XEP-0234/0261 file '${outFile.name}' ($receivedBytes B)")
            } catch (e: Exception) {
                Log.w(TAG, "Incoming IBB transfer $sid failed: ${e.message}", e)
                jingleSidByIbbSid.remove(ibbSid)
                updateTransferState(sid) {
                    it.copy(state = JingleTransferState.FAILED, errorMessage = e.message ?: "Gagal menerima file")
                }
            }
        }
    }

    private fun resolveCapablePeerFullJid(conn: XMPPConnection, peerJid: String): Jid? {
        val direct = runCatching { JidCreate.from(peerJid.trim()) }.getOrNull()
        if (direct != null && direct.hasResource()) return direct
        val bare = runCatching { JidCreate.bareFrom(peerJid.trim().substringBefore("/")) }.getOrNull()
            ?: return null
        val roster = Roster.getInstanceFor(conn)
        val presences = roster.getPresences(bare).filter { it.isAvailable && it.from?.hasResource() == true }
        if (presences.isEmpty()) return null

        val sdm = ServiceDiscoveryManager.getInstanceFor(conn)
        for (pres in presences) {
            val candidate = pres.from ?: continue
            val supportsFt = runCatching {
                val info = sdm.discoverInfo(candidate)
                info.containsFeature(NS_JINGLE_FT_5) || info.containsFeature(NS_JINGLE_FT_4)
            }.getOrDefault(false)
            if (supportsFt) return candidate
        }
        return presences.firstOrNull()?.from
    }

    private data class FileMeta(
        val name: String,
        val size: Long,
        val mimeType: String,
        val sha256Base64: String
    )

    private fun readUriMetadataAndSha256(
        uri: Uri,
        explicitName: String?,
        explicitMimeType: String?
    ): FileMeta? {
        val cr = appContext.contentResolver
        var resolvedName = explicitName?.takeIf { it.isNotBlank() }
        var resolvedSize = -1L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    if (resolvedName.isNullOrBlank()) {
                        val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) resolvedName = c.getString(nameIdx)
                    }
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) resolvedSize = c.getLong(sizeIdx)
                }
            }
        }
        val mime = explicitMimeType?.takeIf { it.isNotBlank() }
            ?: cr.getType(uri)
            ?: "application/octet-stream"

        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        val buf = ByteArray(8192)
        cr.openInputStream(uri)?.use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
                total += read
            }
        } ?: return null

        val finalSize = if (resolvedSize > 0L) resolvedSize else total
        val finalName = sanitizeFileName(resolvedName ?: uri.lastPathSegment ?: "file.bin")
        val sha256 = Base64.encodeToString(digest.digest(), Base64.NO_WRAP)
        return FileMeta(finalName, finalSize, mime, sha256)
    }

    private fun sanitizeFileName(raw: String): String {
        val clean = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
        return clean.ifBlank { "file.bin" }.take(96)
    }

    private fun sendTerminateIq(toJid: Jid, sid: String, reason: String) {
        val conn = connectionManager.getRawConnection() ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val iq = buildJingleIq(
                    toJid = toJid,
                    action = "session-terminate",
                    sid = sid,
                    innerXml = "<reason><$reason/></reason>"
                )
                conn.sendStanza(iq)
            }
        }
    }

    private fun buildJingleIq(
        toJid: Jid,
        action: String,
        sid: String,
        initiator: String? = null,
        responder: String? = null,
        innerXml: String
    ): IQ = object : IQ("jingle", NS_JINGLE) {
        override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
            xml.attribute("action", action)
            xml.attribute("sid", sid)
            initiator?.let { xml.attribute("initiator", it) }
            responder?.let { xml.attribute("responder", it) }
            xml.rightAngleBracket()
            xml.append(innerXml)
            return xml
        }
    }.apply {
        to = toJid
        type = IQ.Type.set
    }

    private fun updateTransferState(
        sid: String,
        transform: (JingleFileTransferItem) -> JingleFileTransferItem
    ) {
        sessionsBySid.computeIfPresent(sid) { _, old ->
            old.copy(item = transform(old.item))
        }
        publishTransfersSnapshot()
    }

    private fun publishTransfersSnapshot() {
        _transfers.value = sessionsBySid.values
            .map { it.item }
            .sortedByDescending { it.createdAt }
    }

    fun release() {
        detachIbbListener()
        sessionsBySid.values.forEach { it.timeoutJob?.cancel() }
        sessionsBySid.clear()
        jingleSidByIbbSid.clear()
        _transfers.value = emptyList()
    }

    private fun detachIbbListener() {
        val conn = attachedConnection
        val listener = ibbListener
        if (conn != null && listener != null) {
            runCatching {
                InBandBytestreamManager.getByteStreamManager(conn).removeIncomingBytestreamListener(listener)
            }
        }
        attachedConnection = null
        ibbListener = null
    }
}

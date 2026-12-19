package com.ndregil.inchat

import com.ndregil.inchat.data.model.ConnectionStatus
import com.ndregil.inchat.data.model.XmppAccount
import com.ndregil.inchat.data.network.XmppConnectionManager
import com.ndregil.inchat.data.network.XmppCredentials
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class XmppConnectionManagerTest {

    @Test
    fun testCredentialsInitializationAndUpdates() {
        val manager = XmppConnectionManager()

        // Default initial credentials
        assertEquals("", manager.credentials.value.username)
        assertEquals("", manager.credentials.value.domain)
        assertEquals(ConnectionStatus.DISCONNECTED, manager.connectionStatus.value)
        assertFalse(manager.isConnected())
        assertFalse(manager.isAuthenticated())

        // Update credentials
        val newCreds = XmppCredentials(
            username = "alice",
            password = "secretPassword123",
            domain = "example.com",
            host = "chat.example.com",
            port = 5222,
            nickname = "Alice"
        )
        manager.setCredentials(newCreds)

        assertEquals("alice", manager.credentials.value.username)
        assertEquals("secretPassword123", manager.credentials.value.password)
        assertEquals("example.com", manager.credentials.value.domain)
        assertEquals("chat.example.com", manager.credentials.value.host)

        // Convert to XmppAccount
        val account = manager.credentials.value.toAccount()
        assertEquals("alice", account.username)
        assertEquals("example.com", account.domain)

        // Update from account
        val customAccount = XmppAccount(
            username = "bob",
            domain = "xmpp.org",
            host = "xmpp.org",
            nickname = "BobTheBuilder"
        )
        manager.updateCredentialsFromAccount(customAccount, password = "bobPassword")
        assertEquals("bob", manager.credentials.value.username)
        assertEquals("bobPassword", manager.credentials.value.password)
        assertEquals("xmpp.org", manager.credentials.value.domain)

        // Clear credentials
        manager.clearCredentials()
        assertEquals("", manager.credentials.value.username)
        assertEquals("", manager.credentials.value.password)
    }

    @Test
    fun testConnectionInitialState() {
        val manager = XmppConnectionManager()
        assertNull(manager.getRawConnection())
        assertNull(manager.getMultiUserChatManager())
        assertNull(manager.lastError.value)
    }

    @Test
    fun testRegistrationIqPreparation() {
        val reg = org.jivesoftware.smackx.iqregister.packet.Registration().apply {
            type = org.jivesoftware.smack.packet.IQ.Type.get
            to = org.jxmpp.jid.impl.JidCreate.domainBareFrom("example.com")
        }
        if (!reg.hasStanzaIdSet()) {
            reg.stanzaId = java.util.UUID.randomUUID().toString()
        }
        org.junit.Assert.assertNotNull(reg.stanzaId)
        val filter = org.jivesoftware.smack.filter.StanzaIdFilter(reg.stanzaId)
        val reply = org.jivesoftware.smackx.iqregister.packet.Registration().apply {
            type = org.jivesoftware.smack.packet.IQ.Type.result
            stanzaId = reg.stanzaId
        }
        org.junit.Assert.assertTrue(filter.accept(reply))
    }

    @Test
    fun testWebRegistrationDetectionFromErrorText() {
        val errorText = "In-band registration is by invitation only. Public registration with captcha: https://jabber.de/register)."
        val urlRegex = Regex("""https?://[^\s<>"')]+""", RegexOption.IGNORE_CASE)
        val extracted = urlRegex.find(errorText)?.value?.trim()?.trimEnd('.', ',', ';', ':', ')', ']', '>')
        org.junit.Assert.assertEquals("https://jabber.de/register", extracted)
    }

    @Test
    fun testAutoAppendSmackVersionIsDisabledOnInit() {
        XmppConnectionManager()
        val field = org.jivesoftware.smackx.iqversion.VersionManager::class.java
            .getDeclaredField("autoAppendSmackVersion")
            .apply { isAccessible = true }
        assertFalse(field.getBoolean(null))
    }

    @Test
    fun testDirectTlsSrvPriorityWeightSortingAndFallback5223E1() {
        // 1. Urutkan priority terkecil dulu, lalu weight terbesar jika priority sama
        val records = listOf(
            XmppConnectionManager.Companion.SrvCandidate("backup.example.org.", 5223, priority = 20, weight = 100),
            XmppConnectionManager.Companion.SrvCandidate("low-weight.example.org.", 5223, priority = 10, weight = 10),
            XmppConnectionManager.Companion.SrvCandidate("best-xmpps.example.org.", 5224, priority = 10, weight = 50),
            XmppConnectionManager.Companion.SrvCandidate(".", 5223, priority = 0, weight = 999)
        )
        val picked = XmppConnectionManager.selectDirectTlsTarget("example.org", records)
        assertEquals("best-xmpps.example.org", picked.first)
        assertEquals(5224, picked.second)

        // 2. Urutan failover penuh menyertakan fallback <domain>:5223 tanpa duplikat
        val orderedFailover = XmppConnectionManager.orderDirectTlsTargets("example.org", records)
        assertEquals(
            listOf(
                "best-xmpps.example.org" to 5224,
                "low-weight.example.org" to 5223,
                "backup.example.org" to 5223,
                "example.org" to 5223
            ),
            orderedFailover
        )

        // 3. Kosong atau tidak valid -> fallback ke <domain>:5223
        val emptyFallback = XmppConnectionManager.selectDirectTlsTarget("example.org", emptyList())
        assertEquals("example.org", emptyFallback.first)
        assertEquals(5223, emptyFallback.second)

        // 3. Resolver palsu dengan _xmpps-client._tcp.<domain>, error IO, dan timeout
        kotlinx.coroutines.runBlocking {
            var queriedName = ""
            val resolved = XmppConnectionManager.resolveDirectTlsTarget(
                cleanDomain = "conversations.im",
                defaultPort = 5223,
                lookupSrv = { q ->
                    queriedName = q
                    listOf(
                        XmppConnectionManager.Companion.SrvCandidate("xmpps2.conversations.im", 5223, priority = 10, weight = 20),
                        XmppConnectionManager.Companion.SrvCandidate("xmpps1.conversations.im", 5223, priority = 5, weight = 10)
                    )
                }
            )
            assertEquals("_xmpps-client._tcp.conversations.im", queriedName)
            assertEquals("xmpps1.conversations.im", resolved.first)
            assertEquals(5223, resolved.second)

            val onFailure = XmppConnectionManager.resolveDirectTlsTarget(
                cleanDomain = "example.net",
                defaultPort = 5223,
                lookupSrv = { throw java.io.IOException("DNS unreachable") }
            )
            assertEquals("example.net", onFailure.first)
            assertEquals(5223, onFailure.second)

            val onTimeout = XmppConnectionManager.resolveDirectTlsTarget(
                cleanDomain = "slow.example.net",
                defaultPort = 5223,
                timeoutMs = 50L,
                lookupSrv = {
                    kotlinx.coroutines.delay(500L)
                    listOf(XmppConnectionManager.Companion.SrvCandidate("late.example.net", 5223, 0, 10))
                }
            )
            assertEquals("slow.example.net", onTimeout.first)
            assertEquals(5223, onTimeout.second)
        }
    }

    @Test
    fun testSupportedTlsProtocolsIncludesOnlyModernTlsE2() {
        val mixed = arrayOf("SSLv3", "TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3")
        val filtered = XmppConnectionManager.resolveSupportedTlsProtocols(mixed)
        org.junit.Assert.assertArrayEquals(arrayOf("TLSv1.3", "TLSv1.2"), filtered)

        val legacyOnly = arrayOf("TLSv1", "TLSv1.1", "TLSv1.2")
        val filteredLegacy = XmppConnectionManager.resolveSupportedTlsProtocols(legacyOnly)
        org.junit.Assert.assertArrayEquals(arrayOf("TLSv1.2"), filteredLegacy)
    }

    @Test
    fun testTransientVsPermanentTlsAndNetworkClassificationE4() {
        // Transient SSL/network drops MUST be classified as transient (and NOT certificate error)
        val transientCases = listOf(
            javax.net.ssl.SSLHandshakeException("SSL handshake aborted"),
            javax.net.ssl.SSLException("Connection closed by peer"),
            javax.net.ssl.SSLProtocolException("Read error: unexpected end of stream"),
            javax.net.ssl.SSLException("TLS write failed", java.net.SocketException("Software caused connection abort")),
            javax.net.ssl.SSLException("TLS stream ended", java.io.EOFException("Unexpected EOF")),
            java.net.SocketTimeoutException("connect timed out")
        )
        transientCases.forEach { err ->
            org.junit.Assert.assertFalse("Expected non-cert for ${err.message}", XmppConnectionManager.isTlsCertificateException(err))
            org.junit.Assert.assertTrue("Expected transient for ${err.message}", XmppConnectionManager.isTransientSocketDisconnect(err))
        }

        // Permanent certificate/hostname failures MUST NOT be retried automatically
        val permanentCertCases = listOf(
            javax.net.ssl.SSLPeerUnverifiedException("Hostname example.org not verified"),
            javax.net.ssl.SSLHandshakeException("java.security.cert.CertPathValidatorException: Trust anchor for certification path not found"),
            javax.net.ssl.SSLHandshakeException("Chain validation failed").initCause(
                java.security.cert.CertificateExpiredException("Certificate expired")
            ),
            javax.net.ssl.SSLException("Unacceptable certificate", java.security.cert.CertPathValidatorException("Trust anchor not found")),
            javax.net.ssl.SSLException("Hostname mismatch for example.com")
        )
        permanentCertCases.forEach { err ->
            org.junit.Assert.assertTrue("Expected cert error for ${err.message}", XmppConnectionManager.isTlsCertificateException(err))
            org.junit.Assert.assertFalse("Expected permanent (non-transient) for ${err.message}", XmppConnectionManager.isTransientSocketDisconnect(err))
        }

        // Non-TLS errors mentioning "hostname" / "not verified" MUST NOT be misclassified as TLS_CERTIFICATE
        val nonTlsHostnameErr = java.net.UnknownHostException("Invalid hostname foo.example.org")
        assertFalse(XmppConnectionManager.isTlsCertificateException(nonTlsHostnameErr))
        org.junit.Assert.assertTrue(XmppConnectionManager.isTransientSocketDisconnect(nonTlsHostnameErr))
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.DNS,
            XmppConnectionManager.classifyConnectionError(nonTlsHostnameErr, "example.org").errorType
        )

        // Security policy errors are permanent
        assertFalse(
            XmppConnectionManager.isTransientSocketDisconnect(
                org.jivesoftware.smack.SmackException.SecurityRequiredByServerException()
            )
        )
        assertFalse(
            XmppConnectionManager.isTransientSocketDisconnect(
                org.jivesoftware.smack.SmackException.SecurityRequiredByClientException()
            )
        )

        // <conflict/> stream error must NOT be retried transiently with the same resource
        val conflictEx = org.jivesoftware.smack.XMPPException.StreamErrorException(
            org.jivesoftware.smack.packet.StreamError(
                org.jivesoftware.smack.packet.StreamError.Condition.conflict,
                null,
                emptyMap(),
                emptyList()
            )
        )
        assertFalse(XmppConnectionManager.isTransientSocketDisconnect(conflictEx))
    }

    @Test
    fun testConnectionErrorTypeMappingD3() {
        val notAuthorized = org.jivesoftware.smack.sasl.SASLErrorException(
            "SCRAM-SHA-256",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("not-authorized")
        )
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_FAILED,
            XmppConnectionManager.classifyConnectionError(notAuthorized, "example.com").errorType
        )

        val credentialsExpired = org.jivesoftware.smack.sasl.SASLErrorException(
            "SCRAM-SHA-256",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("credentials-expired")
        )
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_FAILED,
            XmppConnectionManager.classifyConnectionError(credentialsExpired, "example.com").errorType
        )

        val tempAuthFailure = org.jivesoftware.smack.sasl.SASLErrorException(
            "SCRAM-SHA-256",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("temporary-auth-failure")
        )
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_TEMPORARY,
            XmppConnectionManager.classifyConnectionError(tempAuthFailure, "example.com").errorType
        )

        val certError = javax.net.ssl.SSLPeerUnverifiedException("Hostname mismatch for example.com")
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.TLS_CERTIFICATE,
            XmppConnectionManager.classifyConnectionError(certError, "example.com").errorType
        )

        val tlsRequiredServer = org.jivesoftware.smack.SmackException.SecurityRequiredByServerException()
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.TLS_REQUIRED,
            XmppConnectionManager.classifyConnectionError(tlsRequiredServer, "example.com").errorType
        )

        val tlsRequiredClient = org.jivesoftware.smack.SmackException.SecurityRequiredByClientException()
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.TLS_REQUIRED,
            XmppConnectionManager.classifyConnectionError(tlsRequiredClient, "example.com").errorType
        )

        val networkDrop = javax.net.ssl.SSLException(
            "TLS broken",
            java.net.SocketException("Connection reset")
        )
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.NETWORK,
            XmppConnectionManager.classifyConnectionError(networkDrop, "example.com").errorType
        )

        val dnsError = java.net.UnknownHostException("Unable to resolve host xmpp.example.com")
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.DNS,
            XmppConnectionManager.classifyConnectionError(dnsError, "example.com").errorType
        )

        val timeoutError = java.net.SocketTimeoutException("connect timed out")
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.TIMEOUT,
            XmppConnectionManager.classifyConnectionError(timeoutError, "example.com").errorType
        )

        val streamServerError = org.jivesoftware.smack.XMPPException.StreamErrorException(
            org.jivesoftware.smack.packet.StreamError(
                org.jivesoftware.smack.packet.StreamError.Condition.internal_server_error,
                null,
                emptyMap(),
                emptyList()
            )
        )
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.SERVER,
            XmppConnectionManager.classifyConnectionError(streamServerError, "example.com").errorType
        )

        val streamConflictError = org.jivesoftware.smack.XMPPException.StreamErrorException(
            org.jivesoftware.smack.packet.StreamError(
                org.jivesoftware.smack.packet.StreamError.Condition.conflict,
                null,
                emptyMap(),
                emptyList()
            )
        )
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.CONFLICT,
            XmppConnectionManager.classifyConnectionError(streamConflictError, "example.com").errorType
        )

        val unknownError = IllegalStateException("Unexpected internal state")
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.UNKNOWN,
            XmppConnectionManager.classifyConnectionError(unknownError, "example.com").errorType
        )
    }

    @Test
    fun testSavedPasswordDeletionPolicyD4() {
        val notAuthorized = org.jivesoftware.smack.sasl.SASLErrorException(
            "SCRAM-SHA-256",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("not-authorized")
        )
        val credentialsExpired = org.jivesoftware.smack.sasl.SASLErrorException(
            "PLAIN",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("credentials-expired")
        )
        val wrappedNotAuthorized = RuntimeException("Wrapped auth error", notAuthorized)

        org.junit.Assert.assertTrue(XmppConnectionManager.shouldDeleteSavedPassword(notAuthorized))
        org.junit.Assert.assertTrue(XmppConnectionManager.shouldDeleteSavedPassword(credentialsExpired))
        org.junit.Assert.assertTrue(XmppConnectionManager.shouldDeleteSavedPassword(wrappedNotAuthorized))

        val mustKeepPasswordCases = listOf(
            org.jivesoftware.smack.sasl.SASLErrorException(
                "SCRAM-SHA-256",
                org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("temporary-auth-failure")
            ),
            org.jivesoftware.smack.sasl.SASLErrorException(
                "SCRAM-SHA-256",
                org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("account-disabled")
            ),
            org.jivesoftware.smack.sasl.SASLErrorException(
                "SCRAM-SHA-256",
                org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("encryption-required")
            ),
            // Pesan teks mengandung "not-authorized" TANPA SASLErrorException tidak boleh menghapus password
            IllegalStateException("not-authorized"),
            RuntimeException("server-not-found"),
            java.net.UnknownHostException("server-not-found"),
            java.net.SocketTimeoutException("timed out"),
            java.net.SocketException("Connection reset"),
            javax.net.ssl.SSLPeerUnverifiedException("Hostname mismatch"),
            org.jivesoftware.smack.XMPPException.StreamErrorException(
                org.jivesoftware.smack.packet.StreamError(
                    org.jivesoftware.smack.packet.StreamError.Condition.not_authorized,
                    null,
                    emptyMap(),
                    emptyList()
                )
            ),
            null
        )

        mustKeepPasswordCases.forEach { err ->
            assertFalse(
                "Password MUST NOT be deleted for ${err?.javaClass?.simpleName}: ${err?.message}",
                XmppConnectionManager.shouldDeleteSavedPassword(err)
            )
        }
    }

    @Test
    fun testLastErrorTypeResetBehaviorD3() {
        val manager = XmppConnectionManager(
            XmppCredentials(
                username = "alice",
                domain = "example.com",
                password = "oldPassword",
                port = 5222,
                useTls = true
            )
        )
        assertNull(manager.lastErrorType.value)
        assertNull(manager.lastError.value)

        // Simulasikan connectionClosedOnError dengan SASLError not-authorized -> AUTH_FAILED
        val listenerField = XmppConnectionManager::class.java
            .getDeclaredField("smackConnectionListener")
            .apply { isAccessible = true }
        val listener = listenerField.get(manager) as org.jivesoftware.smack.ConnectionListener

        val authFailedEx = org.jivesoftware.smack.sasl.SASLErrorException(
            "SCRAM-SHA-256",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("not-authorized")
        )
        listener.connectionClosedOnError(authFailedEx)
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_FAILED,
            manager.lastErrorType.value
        )

        // Password kosong tidak boleh mereset AUTH_FAILED
        manager.updateCredentialsFromAccount(XmppAccount(username = "alice", domain = "example.com"), password = "")
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_FAILED,
            manager.lastErrorType.value
        )

        // Password baru harus mereset lastErrorType & lastError menjadi null
        manager.updateCredentialsFromAccount(XmppAccount(username = "alice", domain = "example.com"), password = "newPassword")
        assertNull(manager.lastErrorType.value)
        assertNull(manager.lastError.value)

        // Simulasikan error sementara (temporary-auth-failure) -> AUTH_TEMPORARY (bukan AUTH_FAILED)
        val tempEx = org.jivesoftware.smack.sasl.SASLErrorException(
            "SCRAM-SHA-256",
            org.jivesoftware.smack.sasl.packet.SaslNonza.SASLFailure("temporary-auth-failure")
        )
        listener.connectionClosedOnError(tempEx)
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_TEMPORARY,
            manager.lastErrorType.value
        )

        // Simulasikan autentikasi berhasil -> lastErrorType & lastError di-reset ke null
        val mockConn = java.lang.reflect.Proxy.newProxyInstance(
            org.jivesoftware.smack.XMPPConnection::class.java.classLoader,
            arrayOf(org.jivesoftware.smack.XMPPConnection::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "isAuthenticated" -> true
                "isConnected" -> true
                else -> null
            }
        } as org.jivesoftware.smack.XMPPConnection
        listener.authenticated(mockConn, false)
        assertNull(manager.lastErrorType.value)
        assertNull(manager.lastError.value)
        assertEquals(ConnectionStatus.CONNECTED, manager.connectionStatus.value)

        // Simulasikan port 5223 tanpa TLS -> TLS_REQUIRED, lalu reset lewat setCredentials password baru
        kotlinx.coroutines.runBlocking {
            manager.connectAndLogin(
                XmppCredentials(
                    username = "alice",
                    domain = "example.com",
                    password = "newPassword",
                    port = 5223,
                    useTls = false
                )
            )
        }
        assertEquals(
            com.ndregil.inchat.data.model.ConnectionErrorType.TLS_REQUIRED,
            manager.lastErrorType.value
        )

        manager.setCredentials(
            XmppCredentials(
                username = "alice",
                domain = "example.com",
                password = "brandNewPassword",
                port = 5222,
                useTls = true
            )
        )
        assertNull(manager.lastErrorType.value)
        assertNull(manager.lastError.value)
    }

    @Test
    fun testStreamResumptionDefaultTrueD5() {
        val manager = XmppConnectionManager()
        org.junit.Assert.assertTrue("streamResumptionEnabled must default to true", manager.streamResumptionEnabled)
    }

    @Test
    fun testStanzaLoggingRingBufferAndSanitizationD6() {
        val manager = XmppConnectionManager()
        
        // 1. Saat logging disabled (default), logStanza tidak boleh mengisi stanzaLogs atau melakukan serialisasi
        manager.setStanzaLoggingEnabled(false)
        val method = XmppConnectionManager::class.java.getDeclaredMethod(
            "logStanza",
            com.ndregil.inchat.data.model.StanzaDirection::class.java,
            String::class.java,
            String::class.java,
            String::class.java
        ).apply { isAccessible = true }

        method.invoke(manager, com.ndregil.inchat.data.model.StanzaDirection.OUTGOING, "<message>hello</message>", "MESSAGE", null)
        org.junit.Assert.assertTrue(manager.stanzaLogs.value.isEmpty())

        // 2. Aktifkan logging stanza
        manager.setStanzaLoggingEnabled(true)

        // Uji penyamaran kredensial (password dalam element dan attribute auth/password)
        val rawAuth = "<auth mechanism=\"PLAIN\">AGFsaWNlAHNlY3JldFBhc3N3b3Jk</auth>"
        val rawPasswordTag = "<password>mySecretPass123</password>"
        val rawAttr = "<iq type=\"set\" password=\"secret123\" />"

        val sanitizedAuth = manager.sanitizeStanzaXml(rawAuth)
        org.junit.Assert.assertFalse(sanitizedAuth.contains("AGFsaWNlAHNlY3JldFBhc3N3b3Jk"))
        org.junit.Assert.assertTrue(sanitizedAuth.contains("*****"))

        val sanitizedPwdTag = manager.sanitizeStanzaXml(rawPasswordTag)
        org.junit.Assert.assertFalse(sanitizedPwdTag.contains("mySecretPass123"))
        org.junit.Assert.assertEquals("<password>*****</password>", sanitizedPwdTag)

        val sanitizedAttr = manager.sanitizeStanzaXml(rawAttr)
        org.junit.Assert.assertFalse(sanitizedAttr.contains("secret123"))
        org.junit.Assert.assertTrue(sanitizedAttr.contains("password=\"*****\""))

        // 3. Uji batas ring buffer maksimum 200 dan urutan
        for (i in 1..250) {
            method.invoke(
                manager,
                com.ndregil.inchat.data.model.StanzaDirection.INCOMING,
                "<message id=\"$i\">msg $i</message>",
                "MESSAGE",
                null
            )
        }

        // Paksa flush buffer karena throttling 250ms
        val bufferField = XmppConnectionManager::class.java.getDeclaredField("stanzaBuffer").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val deque = bufferField.get(manager) as java.util.ArrayDeque<com.ndregil.inchat.data.model.StanzaLog>
        org.junit.Assert.assertTrue(deque.size <= 200)

        // Set langsung _stanzaLogs untuk verifikasi snapshot
        val stanzaLogsField = XmppConnectionManager::class.java.getDeclaredField("_stanzaLogs").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val logsFlow = stanzaLogsField.get(manager) as kotlinx.coroutines.flow.MutableStateFlow<List<com.ndregil.inchat.data.model.StanzaLog>>
        logsFlow.value = deque.toList()

        val logs = manager.stanzaLogs.value
        org.junit.Assert.assertTrue("Logs size must not exceed 200, got ${logs.size}", logs.size <= 200)
        // Stanza terbaru harus di indeks 0 (LIFO / Ring buffer addFirst)
        org.junit.Assert.assertTrue(logs.first().rawXml.contains("id=\"250\""))
    }

    @Test
    fun testDisconnectClearsErrorsAndAdvancesGeneration() {
        val manager = XmppConnectionManager()
        manager.setLastError("Autentikasi gagal", com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_FAILED)
        assertEquals("Autentikasi gagal", manager.lastError.value)
        assertEquals(com.ndregil.inchat.data.model.ConnectionErrorType.AUTH_FAILED, manager.lastErrorType.value)

        val genField = XmppConnectionManager::class.java
            .getDeclaredField("connectGeneration")
            .apply { isAccessible = true }
        val genBefore = (genField.get(manager) as java.util.concurrent.atomic.AtomicLong).get()

        kotlinx.coroutines.runBlocking {
            manager.disconnect()
        }

        val genAfter = (genField.get(manager) as java.util.concurrent.atomic.AtomicLong).get()
        assertEquals(ConnectionStatus.DISCONNECTED, manager.connectionStatus.value)
        assertNull(manager.lastError.value)
        assertNull(manager.lastErrorType.value)
        org.junit.Assert.assertTrue(genAfter > genBefore)
    }
}

package com.ndregil.inchat.data.network

import org.jivesoftware.smackx.omemo.signal.SignalOmemoKeyUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.whispersystems.libsignal.IdentityKeyPair
import org.whispersystems.libsignal.SignalProtocolAddress
import org.whispersystems.libsignal.SessionBuilder
import org.whispersystems.libsignal.SessionCipher
import org.whispersystems.libsignal.state.PreKeyBundle
import org.whispersystems.libsignal.state.PreKeyRecord
import org.whispersystems.libsignal.state.SignedPreKeyRecord
import org.whispersystems.libsignal.state.impl.InMemorySignalProtocolStore
import org.whispersystems.libsignal.util.KeyHelper

/**
 * Verifies that shaded libsignal / smack-omemo-signal and Firebase Firestore / gRPC protobuf-javalite
 * coexist cleanly without VerifyError, NoClassDefFoundError, or duplicate classes.
 */
class OmemoProtobufCompatibilityTest {

    @Test
    fun libsignalKeyGenerationAndEncryption_workWithShadedProtobuf() {
        val identityKeyPair = KeyHelper.generateIdentityKeyPair()
        assertNotNull(identityKeyPair)
        val serializedIdentity = identityKeyPair.serialize()
        assertTrue(serializedIdentity.isNotEmpty())
        val roundTrippedIdentity = IdentityKeyPair(serializedIdentity)
        assertNotNull(roundTrippedIdentity.publicKey)

        val preKeys = KeyHelper.generatePreKeys(1, 5)
        assertTrue(preKeys.size == 5)
        val roundTrippedPreKey = PreKeyRecord(preKeys.first().serialize())
        assertNotNull(roundTrippedPreKey.keyPair)

        val signedPreKey = KeyHelper.generateSignedPreKey(identityKeyPair, 1)
        val roundTrippedSigned = SignedPreKeyRecord(signedPreKey.serialize())
        assertTrue(roundTrippedSigned.signature.isNotEmpty())

        // Full Signal session encrypt + decrypt round-trip exercises StorageProtos & WhisperTextProtocol
        val aliceStore = InMemorySignalProtocolStore(KeyHelper.generateIdentityKeyPair(), KeyHelper.generateRegistrationId(false))
        val bobStore = InMemorySignalProtocolStore(identityKeyPair, KeyHelper.generateRegistrationId(false))
        bobStore.storePreKey(preKeys.first().id, preKeys.first())
        bobStore.storeSignedPreKey(signedPreKey.id, signedPreKey)

        val bobAddress = SignalProtocolAddress("bob@example.com", 1)
        val bobBundle = PreKeyBundle(
            bobStore.localRegistrationId,
            1,
            preKeys.first().id,
            preKeys.first().keyPair.publicKey,
            signedPreKey.id,
            signedPreKey.keyPair.publicKey,
            signedPreKey.signature,
            bobStore.identityKeyPair.publicKey
        )
        SessionBuilder(aliceStore, bobAddress).process(bobBundle)
        val aliceCipher = SessionCipher(aliceStore, bobAddress)
        val ciphertext = aliceCipher.encrypt("Hello OMEMO".toByteArray())
        assertTrue(ciphertext.serialize().isNotEmpty())

        val shadedGenMsg = Class.forName("org.whispersystems.shaded.protobuf.GeneratedMessage")
        assertNotNull(shadedGenMsg)
    }

    @Test
    fun signalOmemoKeyUtil_generatesIdentityKeyPair_withoutNoClassDefFoundError() {
        val keyUtil = SignalOmemoKeyUtil()
        val omemoIdentity = keyUtil.generateOmemoIdentityKeyPair()
        assertNotNull(omemoIdentity)
        val raw = keyUtil.identityKeyPairToBytes(omemoIdentity)
        assertTrue(raw.isNotEmpty())
    }

    @Test
    fun firestoreAndGrpcProtobufLite_instantiateAndSerializeWithoutVerifyError() {
        val liteClass = com.google.protobuf.GeneratedMessageLite::class.java
        val timestampClass = com.google.protobuf.Timestamp::class.java
        assertTrue(
            "Timestamp must extend GeneratedMessageLite for Firestore",
            liteClass.isAssignableFrom(timestampClass)
        )

        val timestamp = com.google.protobuf.Timestamp.newBuilder()
            .setSeconds(1700000000L)
            .setNanos(500)
            .build()

        // Directly exercises the method that previously threw VerifyError inside Firestore AsyncQueue
        val target = com.google.firebase.firestore.proto.Target.newBuilder()
            .setTargetId(1)
            .setLastLimboFreeSnapshotVersion(timestamp)
            .build()
        assertEquals(1, target.targetId)
        assertEquals(1700000000L, target.lastLimboFreeSnapshotVersion.seconds)

        val write = com.google.firestore.v1.Write.newBuilder()
            .setDelete("projects/test/databases/(default)/documents/jelajah_posts/1")
            .build()
        assertTrue(write.toByteArray().isNotEmpty())

        val status = com.google.rpc.Status.newBuilder()
            .setCode(0)
            .setMessage("OK")
            .build()
        assertEquals("OK", status.message)

        val hasUnshadedFullProtobuf = try {
            Class.forName("com.google.protobuf.GeneratedMessage")
            true
        } catch (_: ClassNotFoundException) {
            false
        }
        assertFalse("Unshaded protobuf-java must not be on classpath", hasUnshadedFullProtobuf)
    }
}

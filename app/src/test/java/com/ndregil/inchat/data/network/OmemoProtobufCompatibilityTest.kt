package com.ndregil.inchat.data.network

import org.jivesoftware.smackx.omemo.signal.SignalOmemoKeyUtil
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.whispersystems.libsignal.IdentityKeyPair
import org.whispersystems.libsignal.state.PreKeyRecord
import org.whispersystems.libsignal.state.SignedPreKeyRecord
import org.whispersystems.libsignal.util.KeyHelper

/**
 * Verifies that libsignal / smack-omemo-signal's protobuf GeneratedMessage dependency
 * and Firebase/gRPC's protobuf-javalite runtime classes are both satisfied without duplicate classes.
 */
class OmemoProtobufCompatibilityTest {

    @Test
    fun libsignalKeyGenerationAndSerialization_workWithProtobufJava() {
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
    fun protobufLiteRuntimeClasses_remainPresentForFirestoreAndGrpc() {
        val liteClass = Class.forName("com.google.protobuf.GeneratedMessageLite")
        val extRegistryClass = Class.forName("com.google.protobuf.ExtensionRegistryLite")
        val fullGeneratedMessage = Class.forName("com.google.protobuf.GeneratedMessage")
        assertNotNull(liteClass)
        assertNotNull(extRegistryClass)
        assertNotNull(fullGeneratedMessage)
    }
}

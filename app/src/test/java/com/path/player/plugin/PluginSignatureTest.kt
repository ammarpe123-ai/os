package com.path.player.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec

internal fun testKeyPair(): KeyPair =
    KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

class PluginSignatureTest {

    private val manifest = "{\"id\":\"com.path.demo\"}".toByteArray()

    @Test
    fun `valid signature verifies`() {
        val keyPair = testKeyPair()
        val publicKey = PluginSignature.encode(keyPair.public)
        val signature = PluginSignature.sign(manifest, keyPair.private)
        assertTrue(PluginSignature.verify(manifest, signature, publicKey))
    }

    @Test
    fun `tampered manifest fails verification`() {
        val keyPair = testKeyPair()
        val publicKey = PluginSignature.encode(keyPair.public)
        val signature = PluginSignature.sign(manifest, keyPair.private)
        assertFalse(PluginSignature.verify("{\"id\":\"evil\"}".toByteArray(), signature, publicKey))
    }

    @Test
    fun `wrong key fails verification`() {
        val signer = testKeyPair()
        val other = testKeyPair()
        val signature = PluginSignature.sign(manifest, signer.private)
        assertFalse(PluginSignature.verify(manifest, signature, PluginSignature.encode(other.public)))
    }

    @Test
    fun `fingerprint is a stable sha-256 hex string`() {
        val publicKey = PluginSignature.encode(testKeyPair().public)
        val fingerprint = PluginSignature.fingerprint(publicKey)
        assertEquals(64, fingerprint.length)
        assertEquals(fingerprint, PluginSignature.fingerprint(publicKey))
    }
}

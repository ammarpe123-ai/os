package com.path.player.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class PluginRegistryTest {

    private fun manifestBytes(id: String = "com.path.demo.plugin"): ByteArray = """
        {
          "id": "$id",
          "name": "نمونه",
          "version": "1.0.0",
          "apiVersion": 1,
          "entryPoint": "demo",
          "permissions": ["READ_TRANSCRIPT"],
          "capabilities": ["subtitle.transform"],
          "rules": [{"find":"a","replace":"b"}]
        }
    """.trimIndent().toByteArray()

    @Test
    fun `install persists and enable survives reload`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))

            val installed = registry.install(manifestBytes(), PluginSignature.sign(manifestBytes(), keyPair.private), publicKey)
            assertEquals(PluginState.DISABLED, installed.state)
            assertTrue(registry.enabled().isEmpty())

            assertTrue(registry.setEnabled(installed.manifest.id, true))
            val reloaded = PluginRegistry(file, setOf(publicKey)).installed()
            assertEquals(1, reloaded.size)
            assertEquals(PluginState.ENABLED, reloaded.first().state)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `untrusted key is rejected`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val registry = PluginRegistry(file, trustedPublicKeys = emptySet())
            assertSecurity { registry.install(manifestBytes(), "sig", PluginSignature.encode(keyPair.public)) }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `tampered signature is rejected`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))
            val signatureForOtherBytes = PluginSignature.sign("other".toByteArray(), keyPair.private)
            assertSecurity { registry.install(manifestBytes(), signatureForOtherBytes, publicKey) }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `a different key cannot take over an existing id`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val first = testKeyPair()
            val second = testKeyPair()
            val firstKey = PluginSignature.encode(first.public)
            val secondKey = PluginSignature.encode(second.public)
            val registry = PluginRegistry(file, setOf(firstKey, secondKey))
            registry.install(manifestBytes(), PluginSignature.sign(manifestBytes(), first.private), firstKey)
            assertSecurity {
                registry.install(manifestBytes(), PluginSignature.sign(manifestBytes(), second.private), secondKey)
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun `remove deletes the plugin`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))
            val installed = registry.install(manifestBytes(), PluginSignature.sign(manifestBytes(), keyPair.private), publicKey)
            assertTrue(registry.remove(installed.manifest.id))
            assertTrue(registry.installed().isEmpty())
        } finally {
            file.delete()
        }
    }

    @Test
    fun `corrupt registry file loads as empty`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            file.writeText("{not valid json")
            val registry = PluginRegistry(file, emptySet())
            assertTrue(registry.installed().isEmpty())
            assertNotNull(registry.loadError())
        } finally {
            file.delete()
        }
    }

    @Test
    fun `corrupt registry is never overwritten by install`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            file.writeText("{not valid json")
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))
            assertThrows(IOException::class.java) {
                registry.install(
                    manifestBytes(),
                    PluginSignature.sign(manifestBytes(), keyPair.private),
                    publicKey
                )
            }
            assertEquals("{not valid json", file.readText())
        } finally {
            file.delete()
        }
    }

    private fun assertSecurity(block: () -> Unit) {
        var failed = false
        try {
            block()
        } catch (expected: SecurityException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `a stored invalid signature is quarantined but can be removed`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))
            val installed = registry.install(
                manifestBytes(),
                PluginSignature.sign(manifestBytes(), keyPair.private),
                publicKey
            )
            val original = file.readText()
            val tamperedText = original.replace(installed.signatureBase64, "AAAA")
            file.writeText(tamperedText)
            val tampered = PluginRegistry(file, setOf(publicKey))
            assertTrue(tampered.installed().isEmpty())
            assertNotNull(tampered.loadError())

            assertTrue(tampered.remove(installed.manifest.id))
            assertTrue(tampered.installed().isEmpty())
            assertEquals("[]", file.readText())
        } finally {
            file.delete()
        }
    }

    @Test
    fun `one invalid record does not hide valid plugins and is preserved on mutation`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))
            val valid = registry.install(
                manifestBytes("com.path.valid"),
                PluginSignature.sign(manifestBytes("com.path.valid"), keyPair.private),
                publicKey
            )
            val invalid = registry.install(
                manifestBytes("com.path.invalid"),
                PluginSignature.sign(manifestBytes("com.path.invalid"), keyPair.private),
                publicKey
            )
            val original = file.readText()
            file.writeText(original.replace(invalid.signatureBase64, "AAAA"))

            val reopened = PluginRegistry(file, setOf(publicKey))
            assertEquals(listOf(valid.manifest.id), reopened.installed().map { it.manifest.id })
            assertNotNull(reopened.loadError())
            assertTrue(reopened.setEnabled(valid.manifest.id, true))
            assertTrue(File(file.path).readText().contains("com.path.invalid"))
            assertTrue(reopened.enabled().map { it.manifest.id }.contains(valid.manifest.id))
        } finally {
            file.delete()
        }
    }
    @Test
    fun `an unreadable registry can be backed up explicitly and then reused`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            file.writeText("{not valid json")
            val registry = PluginRegistry(file, emptySet())
            assertTrue(registry.isRegistryUnreadable())

            val backup = registry.recoverCorruptRegistry()

            assertNotNull(backup)
            assertEquals("{not valid json", backup!!.readText())
            assertFalse(file.exists())
            assertTrue(registry.installed().isEmpty())
            assertFalse(registry.isRegistryUnreadable())
        } finally {
            file.delete()
        }
    }

    @Test
    fun `a per-record invalid registry is not treated as an unreadable file`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            val keyPair = testKeyPair()
            val publicKey = PluginSignature.encode(keyPair.public)
            val registry = PluginRegistry(file, setOf(publicKey))
            val installed = registry.install(
                manifestBytes(),
                PluginSignature.sign(manifestBytes(), keyPair.private),
                publicKey
            )
            file.writeText(file.readText().replace(installed.signatureBase64, "AAAA"))

            assertFalse(registry.isRegistryUnreadable())
            assertNull(registry.recoverCorruptRegistry())
            assertTrue(file.readText().contains("AAAA"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `an oversized but valid registry is recoverable instead of a dead end`() {
        val file = File.createTempFile("plugins", ".json")
        try {
            // A well-formed JSON array that is larger than the registry size limit. It used to
            // parse "successfully" in isRegistryUnreadable(), so recoverCorruptRegistry() did
            // nothing and the user was stuck with an unreadable file.
            file.writeText("[" + " ".repeat((4L * 1024L * 1024L).toInt() + 8) + "]")
            val registry = PluginRegistry(file, emptySet())

            assertTrue(registry.installed().isEmpty())
            assertNotNull(registry.loadError())
            assertTrue(
                "an oversized registry must be reported as unreadable",
                registry.isRegistryUnreadable()
            )

            val backup = registry.recoverCorruptRegistry()

            assertNotNull(backup)
            assertFalse(file.exists())
            assertFalse(registry.isRegistryUnreadable())
        } finally {
            file.delete()
        }
    }

}

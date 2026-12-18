package com.path.player.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginManifestTest {

    private fun manifestJson(
        id: String = "com.path.samples.demo",
        apiVersion: Int = 1,
        permissions: String = "[\"READ_TRANSCRIPT\"]",
        capabilities: String = "[\"subtitle.transform\"]",
        rules: String = "[{\"find\":\"0\",\"replace\":\"۰\"}]",
        entryPoint: String = "demo_entry"
    ): ByteArray = """
        {
          "id": "$id",
          "name": "نمونه",
          "version": "1.0.0",
          "apiVersion": $apiVersion,
          "entryPoint": "$entryPoint",
          "permissions": $permissions,
          "capabilities": $capabilities,
          "rules": $rules
        }
    """.trimIndent().toByteArray()

    @Test
    fun `parses a valid manifest`() {
        val manifest = PluginManifest.parse(manifestJson())
        assertEquals("com.path.samples.demo", manifest.id)
        assertEquals(1, manifest.apiVersion)
        assertEquals(setOf(PluginPermission.READ_TRANSCRIPT), manifest.permissions)
        assertEquals(setOf(PluginCapability.SUBTITLE_TRANSFORM), manifest.capabilities)
        assertEquals(1, manifest.rules.size)
    }

    @Test
    fun `rejects an invalid id`() {
        assertRejected(manifestJson(id = "Bad Id!"))
    }

    @Test
    fun `rejects an unknown permission`() {
        assertRejected(manifestJson(permissions = "[\"READ_EVERYTHING\"]"))
    }

    @Test
    fun `rejects an unsupported api version`() {
        assertRejected(manifestJson(apiVersion = 99))
    }

    @Test
    fun `rejects a path-like entry point`() {
        assertRejected(manifestJson(entryPoint = "../evil"))
    }

    @Test
    fun `rejects an unknown capability`() {
        assertRejected(manifestJson(capabilities = "[\"network.upload\"]"))
    }

    @Test
    fun `rejects a transform plugin without rules`() {
        assertRejected(manifestJson(rules = "[]"))
    }

    @Test
    fun `rejects malformed json`() {
        assertRejected("{ not json".toByteArray())
    }

    private fun assertRejected(bytes: ByteArray) {
        var failed = false
        try {
            PluginManifest.parse(bytes)
        } catch (expected: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `rejects a malformed rule entry instead of silently skipping it`() {
        assertRejected(manifestJson(rules = "[{\"find\":\"a\",\"replace\":\"b\"},\"not-an-object\"]"))
    }
}

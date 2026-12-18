package com.path.player.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class PluginBundleReaderTest {

    @Test
    fun `reads a bundle at the exact limit`() {
        val payload = "x".repeat(PluginBundleReader.MAX_BUNDLE_BYTES)
        assertEquals(payload, PluginBundleReader.read(ByteArrayInputStream(payload.toByteArray())))
    }

    @Test
    fun `rejects a bundle larger than the limit`() {
        val payload = "x".repeat(PluginBundleReader.MAX_BUNDLE_BYTES + 1)
        assertThrows(IOException::class.java) {
            PluginBundleReader.read(ByteArrayInputStream(payload.toByteArray()))
        }
    }
}

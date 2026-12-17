package com.path.player.studio.vision

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class BoundedHttpBodyTest {

    @Test
    fun `reads a body within the limit`() {
        val bytes = ByteArray(64) { it.toByte() }
        assertArrayEquals(bytes, BoundedHttpBody.read(ByteArrayInputStream(bytes), maxBytes = 64))
    }

    @Test
    fun `rejects a body larger than the limit instead of returning it`() {
        val bytes = ByteArray(65) { 1 }
        assertThrows(IOException::class.java) {
            BoundedHttpBody.read(ByteArrayInputStream(bytes), maxBytes = 64)
        }
    }

    @Test
    fun `empty body is allowed`() {
        assertEquals(0, BoundedHttpBody.read(ByteArrayInputStream(ByteArray(0))).size)
    }

    @Test
    fun `non-positive limit is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            BoundedHttpBody.read(ByteArrayInputStream(ByteArray(1)), maxBytes = 0)
        }
    }
}

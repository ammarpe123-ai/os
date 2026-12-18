package com.path.player.studio.embedding

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class VectorMathTest {

    @Test
    fun `mean pool ignores masked positions`() {
        val pooled = VectorMath.meanPool(
            arrayOf(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f), floatArrayOf(9f, 9f)),
            longArrayOf(1L, 1L, 0L)
        )
        assertArrayEquals(floatArrayOf(0.5f, 0.5f), pooled, 1e-6f)
    }

    @Test
    fun `l2 normalize produces unit length`() {
        val normalized = VectorMath.l2Normalize(floatArrayOf(3f, 4f))
        assertArrayEquals(floatArrayOf(0.6f, 0.8f), normalized, 1e-6f)
        assertEquals(1.0, sqrt(VectorMath.dot(normalized, normalized)), 1e-6)
    }

    @Test
    fun `cosine of identical vectors is one`() {
        val v = floatArrayOf(1f, 2f, 3f)
        assertEquals(1.0, VectorMath.cosine(v, v), 1e-6)
    }

    @Test
    fun `cosine of orthogonal vectors is zero`() {
        assertEquals(0.0, VectorMath.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-6)
    }

    @Test
    fun `cosine of a zero vector is zero not a crash`() {
        assertEquals(0.0, VectorMath.cosine(floatArrayOf(0f, 0f), floatArrayOf(1f, 1f)), 1e-6)
    }

    @Test
    fun `normalizing a zero vector stays zero`() {
        val normalized = VectorMath.l2Normalize(floatArrayOf(0f, 0f, 0f))
        assertTrue(normalized.all { it == 0f })
    }

    @Test
    fun `usable vector rejects NaN, infinity and zero norm`() {
        assertThrows(IllegalArgumentException::class.java) {
            VectorMath.requireUsable(floatArrayOf(Float.NaN, 1f))
        }
        assertThrows(IllegalArgumentException::class.java) {
            VectorMath.requireUsable(floatArrayOf(Float.POSITIVE_INFINITY, 1f))
        }
        assertThrows(IllegalArgumentException::class.java) {
            VectorMath.requireUsable(floatArrayOf(0f, 0f))
        }
    }

    @Test
    fun `cosine rejects non-finite vectors instead of returning NaN`() {
        assertThrows(IllegalArgumentException::class.java) {
            VectorMath.cosine(floatArrayOf(Float.NaN, 1f), floatArrayOf(1f, 1f))
        }
    }
}

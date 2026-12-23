package com.path.player.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsIdentityTest {

    @Test
    fun `product identity is named and versioned independently of the app version`() {
        assertEquals("OS 6.0 · PRISM", OsIdentity.PRODUCT_NAME)
        assertTrue(OsIdentity.GENERATION.isNotBlank())
        assertTrue(OsIdentity.IDENTITY_LINE_FA.isNotBlank())
    }

    @Test
    fun `every primary surface has its own Persian eyebrow`() {
        val eyebrows = listOf(
            OsIdentity.EYEBROW_HOME,
            OsIdentity.EYEBROW_LIBRARY,
            OsIdentity.EYEBROW_INTELLIGENCE,
            OsIdentity.EYEBROW_SETTINGS,
            OsIdentity.EYEBROW_STUDIO
        )
        assertEquals("eyebrows must be unique", eyebrows.size, eyebrows.toSet().size)
        assertTrue("eyebrows must be Persian", eyebrows.all { it.any { ch -> ch in '\u0600'..'\u06FF' } })
    }
}

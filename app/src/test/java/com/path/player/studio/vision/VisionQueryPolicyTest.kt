package com.path.player.studio.vision

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionQueryPolicyTest {

    @Test
    fun `persian question alone never opts into a model download`() {
        assertFalse(VisionQueryPolicy.shouldTranslate("ماشین قرمز کجاست؟", allowModelDownload = false))
    }

    @Test
    fun `explicit opt-in translates persian and leaves english alone`() {
        assertTrue(VisionQueryPolicy.shouldTranslate("ماشین قرمز کجاست؟", allowModelDownload = true))
        assertFalse(VisionQueryPolicy.shouldTranslate("where is the red car?", allowModelDownload = true))
    }

    @Test
    fun `downloads require wifi unless metered access is explicitly allowed`() {
        assertTrue(VisionQueryPolicy.downloadRequiresWifi(allowMeteredDownload = false))
        assertFalse(VisionQueryPolicy.downloadRequiresWifi(allowMeteredDownload = true))
    }
}

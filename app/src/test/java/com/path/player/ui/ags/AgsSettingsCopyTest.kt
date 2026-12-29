package com.path.player.ui.ags

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Settings entry copy against re-introducing a false claim that AGS owns video fit.
 *
 * The isolation invariant is only honest if the surface the user taps also says so: AGS tunes
 * the interface, and video fit stays with the player.
 */
class AgsSettingsCopyTest {

    @Test
    fun `the settings entry never advertises a video control`() {
        val body = AgsSettingsCopy.CARD_BODY
        // The old copy read "تناسب تصویر را در یک مرکز واحد مدیریت کن" (manage video fit here),
        // which contradicts the AGS isolation invariant. That construction must never return.
        assertFalse(
            "the AGS entry must not claim it manages video fit: $body",
            body.contains("تناسب تصویر را")
        )
        assertFalse(body.contains("تغییر اندازهٔ تصویر"))
    }

    @Test
    fun `the settings entry states that AGS changes the interface only`() {
        assertTrue(
            "the AGS entry must say it is interface-only",
            AgsSettingsCopy.CARD_BODY.contains("فقط ظاهر رابط")
        )
    }

    @Test
    fun `every piece of entry copy is non-blank`() {
        listOf(
            AgsSettingsCopy.CARD_TITLE,
            AgsSettingsCopy.CARD_SUBTITLE,
            AgsSettingsCopy.CARD_BODY,
            AgsSettingsCopy.OPEN_LABEL
        ).forEach { assertTrue(it.isNotBlank()) }
    }
}

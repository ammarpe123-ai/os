package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrEnginePreferenceTest {

    @Test
    fun `only runnable engines are selectable`() {
        val selectable = AsrEnginePreference.selectable(voskRuntimeAvailable = true)
        assertEquals(listOf(AsrEngineId.VOSK), selectable.map { it.id })
        assertFalse(selectable.any { it.id == AsrEngineId.WHISPER_CPP })
    }

    @Test
    fun `no native runtime means no selectable engine`() {
        assertTrue(AsrEnginePreference.selectable(voskRuntimeAvailable = false).isEmpty())
        assertNull(AsrEnginePreference.resolve("vosk-android", voskRuntimeAvailable = false))
    }

    @Test
    fun `a saved runnable engine is honored`() {
        val resolved = AsrEnginePreference.resolve("vosk-android", voskRuntimeAvailable = true)
        assertEquals(AsrEngineId.VOSK, resolved?.id)
    }

    @Test
    fun `a saved unavailable engine falls back to the default instead of pinning it`() {
        val resolved = AsrEnginePreference.resolve("whisper-cpp", voskRuntimeAvailable = true)
        assertEquals(AsrEngineId.VOSK, resolved?.id)
        assertTrue(resolved!!.canRunInference)
    }

    @Test
    fun `an unknown saved id falls back to the default`() {
        assertEquals(
            AsrEngineId.VOSK,
            AsrEnginePreference.resolve("some-removed-engine", voskRuntimeAvailable = true)?.id
        )
    }

    @Test
    fun `no saved id resolves to the explicit default`() {
        val resolved = AsrEnginePreference.resolve(null, voskRuntimeAvailable = true)
        assertEquals(AsrEngineRegistry.defaultEngine(voskRuntimeAvailable = true), resolved?.id)
    }
}

package com.path.player.studio.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrEngineRegistryTest {

    @Test
    fun `vosk is available only when its native runtime loads`() {
        val available = AsrEngineRegistry.info(AsrEngineId.VOSK, voskRuntimeAvailable = true)
        assertTrue(available.canRunInference)
        assertEquals(AsrEngineStatus.AVAILABLE, available.status)
        assertNull(available.blocker)
        assertTrue(available.nativeLibraryBundled)

        val unavailable = AsrEngineRegistry.info(AsrEngineId.VOSK, voskRuntimeAvailable = false)
        assertFalse(unavailable.canRunInference)
        assertEquals(AsrEngineStatus.EXPERIMENTAL_UNAVAILABLE, unavailable.status)
        assertNotNull(unavailable.blocker)
    }

    @Test
    fun `whisper is honestly reported as experimental and unavailable`() {
        val whisper = AsrEngineRegistry.info(AsrEngineId.WHISPER_CPP, voskRuntimeAvailable = true)
        assertFalse(whisper.canRunInference)
        assertEquals(AsrEngineStatus.EXPERIMENTAL_UNAVAILABLE, whisper.status)
        assertFalse(whisper.nativeLibraryBundled)
        assertNotNull(whisper.blocker)
        assertTrue(whisper.blocker!!.contains("NDK"))
        assertEquals("MIT", whisper.id.license)
    }

    @Test
    fun `default engine follows real availability`() {
        assertEquals(AsrEngineId.VOSK, AsrEngineRegistry.defaultEngine(voskRuntimeAvailable = true))
        assertNull(AsrEngineRegistry.defaultEngine(voskRuntimeAvailable = false))
        assertEquals(2, AsrEngineRegistry.engines(voskRuntimeAvailable = true).size)
    }

    @Test
    fun `ggml probe recognises a real whisper tiny header`() {
        // First 16 bytes of ggml-tiny.bin: magic, n_vocab=51865, n_audio_ctx=1500, n_audio_state=384.
        val header = byteArrayOf(
            0x6c, 0x6d, 0x67, 0x67,
            0x99.toByte(), 0xca.toByte(), 0x00, 0x00,
            0xdc.toByte(), 0x05, 0x00, 0x00,
            0x80.toByte(), 0x01, 0x00, 0x00
        )
        val result = WhisperGgmlModelProbe.inspectHeader(header, sizeBytes = 75L * 1024L * 1024L)
        assertEquals(WhisperModelFormat.WHISPER_GGML, result.format)
        assertTrue(result.compatibleWithWhisperCpp)
        assertEquals(51_865, result.vocabularySize)
        assertEquals(1_500, result.audioContext)
        assertEquals(384, result.audioState)
    }

    @Test
    fun `ggml probe does not claim GGUF is whisper compatible`() {
        val gguf = byteArrayOf(0x47, 0x47, 0x55, 0x46, 0x00, 0x00, 0x00, 0x00)
        val result = WhisperGgmlModelProbe.inspectHeader(gguf)
        assertEquals(WhisperModelFormat.GGUF, result.format)
        assertFalse(result.compatibleWithWhisperCpp)
    }

    @Test
    fun `ggml probe rejects unknown headers`() {
        val result = WhisperGgmlModelProbe.inspectHeader(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        assertEquals(WhisperModelFormat.UNKNOWN, result.format)
        assertFalse(result.compatibleWithWhisperCpp)
        assertTrue(WhisperGgmlModelProbe.inspectHeader(ByteArray(0)).format == WhisperModelFormat.UNKNOWN)
    }
}

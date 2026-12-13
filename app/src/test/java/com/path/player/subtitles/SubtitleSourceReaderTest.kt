package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

class SubtitleSourceReaderTest {
    @Test fun readsUtf8WithoutBom() {
        val text = "سلام\nHello"
        assertEquals(text, SubtitleSourceReader.read(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))))
    }

    @Test fun readsUtf8WithBom() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "Persian فارسی".toByteArray(Charsets.UTF_8)
        assertEquals("Persian فارسی", SubtitleSourceReader.read(ByteArrayInputStream(bytes)))
    }

    @Test fun readsUtf16LittleEndianWithBom() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "سلام".toByteArray(StandardCharsets.UTF_16LE)
        assertEquals("سلام", SubtitleSourceReader.read(ByteArrayInputStream(bytes)))
    }

    @Test fun readsUtf16BigEndianWithBom() {
        val bytes = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + "Hello".toByteArray(StandardCharsets.UTF_16BE)
        assertEquals("Hello", SubtitleSourceReader.read(ByteArrayInputStream(bytes)))
    }

    @Test fun makesProgressWhenBulkReadTemporarilyReturnsZero() {
        val expected = "subtitle payload"
        val delegate = ByteArrayInputStream(expected.toByteArray(Charsets.UTF_8))
        val unusualStream = object : InputStream() {
            private var returnZeroOnce = true

            override fun read(): Int = delegate.read()

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (returnZeroOnce) {
                    returnZeroOnce = false
                    return 0
                }
                return delegate.read(buffer, offset, length)
            }
        }

        assertEquals(expected, SubtitleSourceReader.read(unusualStream))
    }

    @Test fun rejectsMalformedUtf8InsteadOfReplacingCharacters() {
        val malformed = byteArrayOf(0xC3.toByte(), 0x28)
        assertTrue(runCatching {
            SubtitleSourceReader.read(ByteArrayInputStream(malformed))
        }.isFailure)
    }
    @Test fun rejectsOddLengthUtf16Payload() {
        val malformed = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x41, 0x00, 0x42)
        assertTrue(runCatching {
            SubtitleSourceReader.read(ByteArrayInputStream(malformed))
        }.isFailure)
    }

    @Test fun rejectsInputAboveByteLimit() {
        val oversized = ByteArray(SubtitleSourceReader.MAX_SOURCE_BYTES + 1)
        assertTrue(runCatching {
            SubtitleSourceReader.read(ByteArrayInputStream(oversized))
        }.isFailure)
    }

    @Test fun rejectsDecodedTextAboveParserLimit() {
        val oversized = "x".repeat(SubtitleDocumentLimits.MAX_SOURCE_CHARACTERS + 1)
        assertTrue(runCatching {
            SubtitleSourceReader.read(ByteArrayInputStream(oversized.toByteArray(Charsets.UTF_8)))
        }.isFailure)
    }
}

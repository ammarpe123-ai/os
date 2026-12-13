package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class SubtitleImportValidatorTest {
    @Test fun validatesSrtAndReturnsCueCount() {
        val source = "1\n00:00:01,000 --> 00:00:02,000\nHello"
        val result = SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), "SRT")
        assertEquals("srt", result.extension)
        assertEquals(SubtitleFormat.SRT, result.format)
        assertEquals(1, result.cueCount)
    }

    @Test fun validatesWebVttAndReturnsCueCount() {
        val source = "WEBVTT\n\n00:01.000 --> 00:02.000\nHello"
        val result = SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), ".vtt")
        assertEquals(SubtitleFormat.WEBVTT, result.format)
        assertEquals(1, result.cueCount)
    }

    @Test fun validatesAssStructureWithoutClaimingTextParserSupport() {
        val source = "[Script Info]\nTitle: Example\n\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Hello"
        val result = SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), "ass")
        assertNull(result.format)
        assertNull(result.cueCount)
    }

    @Test fun rejectsAssMissingEventsOrDialogue() {
        val source = "[Script Info]\nTitle: Example"
        assertTrue(runCatching {
            SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), "ass")
        }.isFailure)
    }

    @Test fun validatesTtmlRootBodyAndParagraphWithoutClaimingCueCount() {
        val source = """<tt xmlns="http://www.w3.org/ns/ttml"><body><div><p begin="00:00:01.000" end="00:00:02.000">Hello</p></div></body></tt>"""
        val result = SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), "ttml")
        assertNull(result.format)
        assertNull(result.cueCount)
    }

    @Test fun rejectsGenericXmlWithoutTtmlStructure() {
        val source = "<root><body><p>not ttml</p></body></root>"
        assertTrue(runCatching {
            SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), "xml")
        }.isFailure)
    }

    @Test fun rejectsUnsupportedExtensions() {
        assertTrue(runCatching {
            SubtitleImportValidator.validate(ByteArrayInputStream(byteArrayOf(1)), "txt")
        }.isFailure)
    }

    @Test fun rejectsMalformedSrtBeforePlayback() {
        val source = "1\ninvalid --> 00:00:02,000\nBroken"
        assertTrue(runCatching {
            SubtitleImportValidator.validate(ByteArrayInputStream(source.toByteArray()), "srt")
        }.isFailure)
    }

    @Test fun rejectsEmptyRichFormatFile() {
        assertTrue(runCatching {
            SubtitleImportValidator.validate(ByteArrayInputStream(byteArrayOf()), "ass")
        }.isFailure)
    }

    @Test fun closesInputAfterValidation() {
        var closed = false
        val validSsa = "[Script Info]\nTitle: Example\n\n[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,Hello"
        val input = object : ByteArrayInputStream(validSsa.toByteArray()) {
            override fun close() {
                closed = true
                super.close()
            }
        }
        SubtitleImportValidator.validate(input, "ssa")
        assertTrue(closed)
    }
}

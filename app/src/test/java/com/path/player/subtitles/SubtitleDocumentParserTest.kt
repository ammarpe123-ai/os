package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SubtitleDocumentParserTest {
    @Test fun parsesSrtAndPreservesDialogue() {
        val source = "1\n00:00:01,250 --> 00:00:03,500\nHello!\nSecond line\n\n2\n00:00:04,000 --> 00:00:05,000\nDamn it."
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.SRT)
        assertEquals(2, parsed.cues.size)
        assertEquals(1250L, parsed.cues[0].startMs)
        assertEquals("Hello!\nSecond line", parsed.cues[0].text)
        assertEquals("Damn it.", parsed.cues[1].text)
    }

    @Test fun reportsBlocksThatAreNotCues() {
        val source = "1\n00:00:01,000 --> 00:00:02,000\nسلام\n\nاین یک بلوک خراب است\n\n2\n00:00:03,000 --> 00:00:04,000\nدنیا"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.SRT)
        assertEquals(2, parsed.cues.size)
        assertEquals(1, parsed.warnings.size)
        assertTrue(parsed.warnings.single().contains("بلوک خراب"))
    }

    @Test fun webVttHeadersAreNotReportedAsWarnings() {
        val source = "WEBVTT\n\nNOTE یادداشت\n\nSTYLE\n::cue { color: red }\n\n00:00:01.000 --> 00:00:02.000\nسلام"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.WEBVTT)
        assertEquals(1, parsed.cues.size)
        assertTrue(parsed.warnings.isEmpty())
    }

    @Test fun parsesWebVttCueWithIdentifier() {
        val source = "WEBVTT\n\nintro\n00:00:02.000 --> 00:00:04.250 align:start\nWelcome"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.WEBVTT)
        assertEquals(1, parsed.cues.size)
        assertEquals(4250L, parsed.cues[0].endMs)
        assertEquals("intro", parsed.cues[0].identifier)
        assertEquals("align:start", parsed.cues[0].settings)
    }

    @Test fun offsetCanAdvanceAndDelayCues() {
        val cue = SubtitleCue(1000L, 2000L, "line")
        assertEquals(1500L, SubtitleTiming.applyOffset(listOf(cue), 500L).single().startMs)
        assertEquals(500L, SubtitleTiming.applyOffset(listOf(cue), -500L).single().startMs)
        assertTrue(SubtitleTiming.applyOffset(listOf(cue), -2500L).isEmpty())
    }

    @Test fun writerProducesValidSrtTimestamps() {
        val output = SrtWriter.write(listOf(SubtitleCue(1001L, 2500L, "Test")))
        assertTrue(output.contains("00:00:01,001 --> 00:00:02,500"))
    }

    @Test fun writerTimestampsStayAsciiUnderPersianLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("fa"))
            val cue = SubtitleCue(1001L, 2500L, "Test")
            assertTrue(
                SrtWriter.write(listOf(cue)).contains("00:00:01,001 --> 00:00:02,500")
            )
            assertTrue(
                WebVttWriter.write(listOf(cue)).contains("00:00:01.001 --> 00:00:02.500")
            )
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test fun rejectsNegativeTimestampComponents() {
        listOf(
            "-1:00:00,000",
            "00:-1:00,000",
            "00:00:-1,000"
        ).forEach { timestamp ->
            val source = "1\n$timestamp --> 00:00:05,000\nInvalid"
            assertTrue(
                timestamp,
                runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }.isFailure
            )
        }
    }

    @Test fun parsesWebVttMinuteSecondTimestamp() {
        val source = "WEBVTT\n\n00:02.125 --> 00:04.500\nA cue"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.WEBVTT)
        assertEquals(2125L, parsed.cues.single().startMs)
        assertEquals(4500L, parsed.cues.single().endMs)
    }

    @Test fun webVttWriterPreservesCueIdentifiersSettingsAndDialogue() {
        val source = "WEBVTT\n\nSTYLE\n::cue { color: lime; }\n\nREGION\nid:region1\nwidth:40%\n\nchapter-one\n00:00:02.000 --> 00:00:04.250 align:start position:20%\n<i>Hello</i>"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.WEBVTT)
        val shifted = SubtitleTiming.applyOffset(parsed.cues, 500L)
        val output = WebVttWriter.write(shifted, parsed.headerBlocks)
        assertTrue(output.startsWith("WEBVTT"))
        assertTrue(output.contains("chapter-one"))
        assertTrue(output.contains("STYLE\n::cue { color: lime; }"))
        assertTrue(output.contains("REGION\nid:region1\nwidth:40%"))
        assertTrue(output.contains("00:00:02.500 --> 00:00:04.750 align:start position:20%"))
        assertTrue(output.contains("<i>Hello</i>"))
        val reparsed = SubtitleDocumentParser.parse(output, SubtitleFormat.WEBVTT)
        assertEquals(2500L, reparsed.cues.single().startMs)
        assertEquals("chapter-one", reparsed.cues.single().identifier)
    }

    @Test fun offsetArithmeticDoesNotOverflow() {
        val cue = SubtitleCue(1000L, 2000L, "safe")
        assertTrue(SubtitleTiming.applyOffset(listOf(cue), Long.MAX_VALUE).isEmpty())
        assertTrue(SubtitleTiming.applyOffset(listOf(cue), Long.MIN_VALUE).isEmpty())
    }

    @Test fun rejectsTimestampValuesThatOverflowMilliseconds() {
        val source = "1\n999999999999999999999:00:00,000 --> 999999999999999999999:00:01,000\nInvalid"
        assertTrue(runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }.isFailure)
    }

    @Test fun rejectsInvalidTimestampRanges() {
        val source = "1\n00:60:00,000 --> 00:61:00,000\nInvalid"
        val rejected = runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }
        assertTrue(rejected.isFailure)
    }

    @Test fun malformedCueFailsTheWholeDocumentInsteadOfBeingSilentlyDropped() {
        val source = "1\n00:00:01,000 --> 00:00:02,000\nValid\n\n2\nnot-a-time --> 00:00:04,000\nBroken"
        assertTrue(runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }.isFailure)
    }

    @Test fun rejectsSubtitleSourceAboveCharacterLimit() {
        val source = "x".repeat(SubtitleDocumentLimits.MAX_SOURCE_CHARACTERS + 1)
        assertTrue(runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }.isFailure)
    }

    @Test fun rejectsCueWithOverlongLine() {
        val source = "1\n00:00:01,000 --> 00:00:02,000\n" +
            "x".repeat(SubtitleDocumentLimits.MAX_LINE_CHARACTERS + 1)
        assertTrue(runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }.isFailure)
    }

    @Test fun rejectsDocumentsWithTooManyCues() {
        val cue = "00:00:01,000 --> 00:00:02,000\nline"
        val source = (1..(SubtitleDocumentLimits.MAX_CUES + 1))
            .joinToString("\n\n") { cue }
        assertTrue(source.length <= SubtitleDocumentLimits.MAX_SOURCE_CHARACTERS)
        assertTrue(runCatching { SubtitleDocumentParser.parse(source, SubtitleFormat.SRT) }.isFailure)
    }

    @Test fun writerRejectsInvalidCueRangesRatherThanClampingThem() {
        assertTrue(runCatching {
            SrtWriter.write(listOf(SubtitleCue(-1L, 1000L, "invalid")))
        }.isFailure)
        assertTrue(runCatching {
            WebVttWriter.write(listOf(SubtitleCue(1000L, 1000L, "invalid")))
        }.isFailure)
    }

    @Test fun writerDropsBlankLinesInsideCueTextSoLaterCuesStayIntact() {
        val cues = listOf(
            SubtitleCue(1_000L, 2_000L, "خط اول\r\n\nخط دوم"),
            SubtitleCue(3_000L, 4_000L, "بعدی")
        )
        val written = SrtWriter.write(cues)
        assertTrue(written.contains("خط اول\nخط دوم"))
        assertTrue(!written.contains("\n\n\n"))
        val reparsed = SubtitleDocumentParser.parse(written, SubtitleFormat.SRT)
        assertEquals(2, reparsed.cues.size)
        assertEquals("خط اول\nخط دوم", reparsed.cues[0].text)
        assertEquals("بعدی", reparsed.cues[1].text)
    }

    @Test fun webVttWriterAlsoDropsBlankLinesInsideCueText() {
        val written = WebVttWriter.write(listOf(SubtitleCue(1_000L, 2_000L, "یک\n\nدو")))
        assertTrue(written.contains("یک\nدو"))
        val reparsed = SubtitleDocumentParser.parse(written, SubtitleFormat.WEBVTT)
        assertEquals(1, reparsed.cues.size)
        assertEquals("یک\nدو", reparsed.cues[0].text)
    }

    @Test fun writerRejectsOutOfOrderCues() {
        val cues = listOf(SubtitleCue(2000L, 3000L, "second"), SubtitleCue(1000L, 1500L, "first"))
        assertTrue(runCatching { SrtWriter.write(cues) }.isFailure)
    }

    @Test fun webVttSignatureMetadataLinesAreParsed() {
        val source = "WEBVTT\nKind: captions\nLanguage: fa\n\n00:00:01.000 --> 00:00:02.000\nسلام"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.WEBVTT)
        assertEquals(listOf("Kind: captions", "Language: fa"), parsed.headerLines)
        assertEquals(1, parsed.cues.size)
        assertTrue(parsed.warnings.isEmpty())
    }

    @Test fun webVttSignatureMetadataSurvivesARewrite() {
        val source = "WEBVTT\nKind: captions\nLanguage: fa\n\n" +
            "00:00:01.000 --> 00:00:02.000\nسلام"
        val parsed = SubtitleDocumentParser.parse(source, SubtitleFormat.WEBVTT)
        val shifted = SubtitleTiming.applyOffset(parsed.cues, 500L)
        val output = WebVttWriter.write(shifted, parsed.headerBlocks, parsed.headerLines)
        assertTrue(output.startsWith("WEBVTT\nKind: captions\nLanguage: fa\n\n"))
        assertTrue(output.contains("00:00:01.500 --> 00:00:02.500"))
        val reparsed = SubtitleDocumentParser.parse(output, SubtitleFormat.WEBVTT)
        assertEquals(listOf("Kind: captions", "Language: fa"), reparsed.headerLines)
        assertEquals(1500L, reparsed.cues.single().startMs)
    }

    @Test fun webVttHeaderLineWithATimingArrowIsDropped() {
        val written = WebVttWriter.write(
            listOf(SubtitleCue(1_000L, 2_000L, "سلام")),
            headerLines = listOf("Kind: captions", "00:00:09.000 --> 00:00:10.000")
        )
        assertTrue(written.startsWith("WEBVTT\nKind: captions\n\n"))
        assertTrue(!written.contains("00:00:09.000"))
        assertEquals(1, SubtitleDocumentParser.parse(written, SubtitleFormat.WEBVTT).cues.size)
    }

    @Test fun srtDocumentsCarryNoWebVttHeaderLines() {
        val parsed = SubtitleDocumentParser.parse(
            "1\n00:00:01,000 --> 00:00:02,000\nسلام",
            SubtitleFormat.SRT
        )
        assertTrue(parsed.headerLines.isEmpty())
    }
}

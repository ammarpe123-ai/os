package com.path.player.studio

import com.path.player.core.model.MediaLibraryEntry
import com.path.player.feature.library.LocalPlaylist
import com.path.player.library.LibraryVideo
import com.path.player.subtitles.SubtitleCue
import com.path.player.subtitles.SubtitleFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class StudioCoreTest {

    private fun video(name: String, size: Long = 100L, modified: Long = 0L, path: String? = null) =
        LibraryVideo("content://media/$name", name, size, modified, path)

    @Test
    fun `transcript import preserves timing and exports srt`() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,000
            Hello world

            2
            00:00:10,000 --> 00:00:12,000
            Second line
        """.trimIndent()
        val transcript = TranscriptImport.parseSubtitle(
            srt, SubtitleFormat.SRT, "content://video/1", "en"
        )
        assertEquals(2, transcript.cues.size)
        assertEquals(1_000L, transcript.cues[0].startMs)
        assertTrue(transcript.isUsable)
        val exported = TranscriptImport.exportSrt(transcript)
        assertTrue(exported.contains("Hello world"))
        assertTrue(exported.contains("00:00:10,000 --> 00:00:12,000"))
    }

    @Test
    fun `search normalizes Persian characters and returns timestamp`() {
        val transcript = VideoTranscript(
            mediaUri = "content://video/1",
            languageTag = "fa",
            cues = listOf(
                TranscriptCue(1_000, 3_000, "سلام دنيا"),
                TranscriptCue(5_000, 7_000, "خبر دیگر")
            ),
            source = TranscriptSource.IMPORTED,
            updatedAtMs = 1L
        )
        val hits = TranscriptSearch.search(transcript, "دنيا")
        assertEquals(1, hits.size)
        assertEquals(1_000L, hits.first().startMs)
        assertEquals(0, hits.first().cueIndex)
    }

    @Test
    fun `chapter detection uses subtitle gaps not semantics`() {
        val cues = listOf(
            TranscriptCue(0, 2_000, "a"),
            TranscriptCue(2_000, 4_000, "b"),
            TranscriptCue(15_000, 17_000, "c"),
            TranscriptCue(30_000, 32_000, "d")
        )
        val chapters = ChapterDetector.detectFromSubtitleGaps(cues, minGapMs = 5_000)
        assertEquals(3, chapters.size)
        assertEquals(ChapterBasis.SUBTITLE_GAP, chapters.first().basis)
        assertEquals(0L, chapters.first().startMs)
        assertEquals(15_000L, chapters[1].startMs)
    }

    @Test
    fun `subtitle editor updates merges splits and validates`() {
        val cues = listOf(
            SubtitleCue(0, 1_000, "one two"),
            SubtitleCue(1_000, 2_000, "three four")
        )
        val updated = SubtitleStudioEditor.updateCue(cues, 0, 100, 900, "hello")
        assertEquals("hello", updated[0].text)
        val merged = SubtitleStudioEditor.mergeWithNext(updated, 0)
        assertEquals(1, merged.size)
        assertTrue(merged[0].text.contains("hello"))
        assertTrue(merged[0].text.contains("three"))
        val split = SubtitleStudioEditor.splitCue(merged, 0, 1_000)
        assertEquals(2, split.size)
        assertTrue(SubtitleStudioEditor.validate(split).isValid)
        assertFalse(SubtitleStudioEditor.validate(emptyList()).isValid)
    }

    @Test
    fun `smart collections respect unfinished favorites and educational rules`() {
        val videos = listOf(
            video("lesson-01.mp4", modified = 1_000L),
            video("Movie.2020.mp4", modified = 2_000L),
            video("Show.S01E02.mkv", modified = 3_000L)
        )
        val history = listOf(
            MediaLibraryEntry("content://media/lesson-01.mp4", "lesson-01.mp4", 30_000, 100_000, 10L)
        )
        val metadata = mapOf(
            "content://media/lesson-01.mp4" to LocalMediaMetadata(
                "content://media/lesson-01.mp4",
                kind = LocalMediaKind.EDUCATIONAL,
                updatedAtMs = 1L
            )
        )
        val unfinished = SmartCollections.evaluate(
            SmartCollectionRule.UNFINISHED, videos, history, emptySet(), metadata, nowMs = 10_000L
        )
        assertEquals(listOf("lesson-01.mp4"), unfinished.map { it.displayName })
        val educational = SmartCollections.evaluate(
            SmartCollectionRule.EDUCATIONAL, videos, history, emptySet(), metadata, nowMs = 10_000L
        )
        assertEquals(listOf("lesson-01.mp4"), educational.map { it.displayName })
        val favorites = SmartCollections.evaluate(
            SmartCollectionRule.FAVORITES, videos, history,
            setOf("content://media/Movie.2020.mp4"), metadata, nowMs = 10_000L
        )
        assertEquals(listOf("Movie.2020.mp4"), favorites.map { it.displayName })
    }

    @Test
    fun `metadata user title overrides filename but keeps filename source otherwise`() {
        val video = video("Some.Movie.2019.mp4")
        val parsed = LocalMetadataRules.resolve(video, null)
        assertEquals(TitleSource.FILENAME, parsed.titleSource)
        assertEquals("Some Movie", parsed.title)
        val edited = LocalMetadataRules.resolve(
            video,
            LocalMediaMetadata(video.uri, userTitle = "نام دلخواه", year = 2021, updatedAtMs = 1L)
        )
        assertEquals("نام دلخواه", edited.title)
        assertEquals(2021, edited.year)
        assertTrue(edited.userEdited)
    }

    @Test
    fun `educational classification is locale independent`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"))
            assertTrue(LocalMetadataRules.looksEducational("EDUCATIONAL LECTURE"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `storage analysis groups folders and duplicate candidates`() {
        val videos = listOf(
            video("a.mp4", 2_000, path = "Movies/"),
            video("b.mp4", 2_000, path = "Movies/"),
            video("c.mp4", 1_000, path = "Downloads/")
        )
        val overview = StorageAnalyzer.overview(videos, largeFileThresholdBytes = 1_500L)
        assertEquals(5_000L, overview.totalBytes)
        assertEquals(2, overview.folders.size)
        assertEquals(1, overview.duplicateCandidates.size)
        assertEquals(2, overview.largeVideos.size)
        assertEquals("Movies", overview.folders.first().label)
    }

    @Test
    fun `watch accumulator ignores pauses and large gaps`() {
        val accumulator = WatchTimeAccumulator(maxSampleGapMs = 2_000)
        assertEquals(0L, accumulator.sample("a", true, 1_000))
        assertEquals(500L, accumulator.sample("a", true, 1_500))
        assertEquals(0L, accumulator.sample("a", false, 2_000))
        assertEquals(0L, accumulator.sample("a", true, 3_000))
        assertEquals(500L, accumulator.sample("a", true, 3_500))
        assertEquals(0L, accumulator.sample("a", true, 10_000))
    }

    @Test
    fun `watch summary computes today and windows`() {
        val zone = ZoneId.of("UTC")
        val now = 1_700_000_000_000L
        val today = WatchAnalytics.epochDay(now, zone)
        val events = listOf(
            WatchEvent("a", today, 60_000),
            WatchEvent("b", today - 3, 30_000),
            WatchEvent("a", today - 20, 120_000)
        )
        val summary = WatchAnalytics.summarize(events, now, zone)
        assertEquals(60_000L, summary.todayMs)
        assertEquals(90_000L, summary.last7DaysMs)
        assertEquals(210_000L, summary.last30DaysMs)
        assertEquals(210_000L, summary.totalMs)
        assertEquals("a", summary.topMedia.first().mediaUri)
    }

    @Test
    fun `backup round trip preserves data and merge prefers newer`() {
        val backup = OsBackup(
            createdAtMs = 100L,
            appVersion = "2.0.0",
            history = listOf(BackupHistoryEntry("u1", "One", 1_000, 10_000, 50L)),
            playlists = listOf(BackupPlaylist("p1", "List", listOf("u1"), 1L, 2L)),
            metadata = listOf(LocalMediaMetadata("u1", userTitle = "Title", updatedAtMs = 5L)),
            transcripts = listOf(
                BackupTranscript(
                    "u1", "fa", TranscriptSource.IMPORTED, 6L,
                    listOf(TranscriptCue(0, 1_000, "x", sourceText = "hello")),
                    providerId = "vosk",
                    modelId = "vosk-fa",
                    translatedFrom = "en",
                    translationProviderId = "mlkit",
                    sourceLanguageTag = "en",
                    detectionEvidence = "auto:container_tag"
                )
            ),
            settings = mapOf("theme" to "amoled")
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(backup))
        assertEquals("2.0.0", decoded.appVersion)
        assertEquals(1, decoded.history.size)
        assertEquals("amoled", decoded.settings["theme"])
        assertEquals(1, decoded.transcripts.first().cues.size)
        assertEquals("en", decoded.transcripts.first().translatedFrom)
        assertEquals("mlkit", decoded.transcripts.first().translationProviderId)
        assertEquals("vosk", decoded.transcripts.first().providerId)
        assertEquals("en", decoded.transcripts.first().sourceLanguageTag)
        assertEquals("auto:container_tag", decoded.transcripts.first().detectionEvidence)
        assertEquals("hello", decoded.transcripts.first().cues.single().sourceText)

        val merged = BackupMerger.mergeHistory(
            listOf(MediaLibraryEntry("u1", "Old", 0, 0, 10L)),
            decoded.history
        )
        assertEquals("One", merged.first().displayName)
    }

    @Test
    fun `a backup without a checksum is rejected`() {
        val backup = OsBackup(createdAtMs = 1L, appVersion = "2.0.0")
        val withoutChecksum = org.json.JSONObject(BackupCodec.encode(backup)).apply { remove("checksum") }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(withoutChecksum.toString())
        }
    }

    @Test
    fun `a tampered backup fails its checksum`() {
        val backup = OsBackup(createdAtMs = 1L, appVersion = "2.0.0", settings = mapOf("theme" to "amoled"))
        val encoded = BackupCodec.encode(backup)
        val tampered = encoded.replace("\"amoled\"", "\"light\"")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.decode(tampered)
        }
    }

    @Test
    fun `local ai readiness never claims runtime is present`() {
        val model = InstalledLocalModel(
            id = "whisper-cpp-tiny",
            kind = LocalModelKind.SPEECH_TO_TEXT,
            displayName = "Whisper",
            fileName = "model.bin",
            sizeBytes = 10L,
            sha256 = "a".repeat(64),
            importedAtMs = 1L
        )
        val missing = LocalModelCatalog.readiness(LocalModelKind.SPEECH_TO_TEXT, emptyList(), false)
        assertEquals(LocalAiStatus.MODEL_MISSING, missing.status)
        val runtimeMissing = LocalModelCatalog.readiness(LocalModelKind.SPEECH_TO_TEXT, listOf(model), false)
        assertEquals(LocalAiStatus.RUNTIME_MISSING, runtimeMissing.status)
        assertFalse(runtimeMissing.isReady)
    }

    @Test
    fun `timestamp parser accepts minute and hour formats`() {
        assertEquals(65_000L, parseTimestampInput("1:05"))
        assertEquals(3_665_000L, parseTimestampInput("1:01:05"))
        assertEquals(5_000L, parseTimestampInput("5"))
        assertNull(parseTimestampInput("bad"))
        assertNotNull(parseTimestampInput("0:00"))
    }

    @Test
    fun `playlist backup converts to valid local playlist`() {
        val playlist = LocalPlaylist("p", "Name", listOf("u"), 1L, 2L)
        val roundTrip = BackupPlaylist.from(playlist).toPlaylist()
        assertEquals(playlist, roundTrip)
    }

    @Test
    fun `phase one registers no ai provider`() {
        assertNull(LocalAiProviders.speechToText())
        assertNull(LocalAiProviders.translation())
    }

    @Test
    fun `transcription result rejects fabricated or invalid cues`() {
        assertThrows(IllegalArgumentException::class.java) {
            TranscriptionResult(
                cues = listOf(SubtitleCue(1_000, 1_000, "zero duration")),
                languageTag = "fa",
                providerId = "test"
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            TranscriptionResult(
                cues = listOf(SubtitleCue(0, 1_000, " ")),
                languageTag = "fa",
                providerId = "test"
            )
        }
    }

    @Test
    fun `translation request requires cues and language tags`() {
        assertThrows(IllegalArgumentException::class.java) {
            TranslationRequest(emptyList(), "en", "fa")
        }
        assertThrows(IllegalArgumentException::class.java) {
            TranslationRequest(listOf(SubtitleCue(0, 1_000, "hello")), "", "fa")
        }
    }
}

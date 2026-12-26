package com.path.player.studio

import com.path.player.subtitles.SubtitleCue
import com.path.player.testutil.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class StudioStoreTest {

    private fun newStore(
        preferences: FakeSharedPreferences = FakeSharedPreferences(),
        directory: java.io.File = Files.createTempDirectory("studio-store-test").toFile()
    ) = StudioStore(preferences, directory)

    @Test
    fun transcriptRoundTripKeepsSourceTextAndDetectionEvidence() {
        val store = newStore()
        val transcript = VideoTranscript.fromDocument(
            mediaUri = "content://video/round-trip",
            languageTag = "fa",
            cues = listOf(SubtitleCue(0L, 1_000L, "سلام")),
            source = TranscriptSource.LOCAL_ASR,
            updatedAtMs = 7L,
            translatedFrom = "en",
            translationProviderId = "mlkit-translate",
            sourceCues = listOf(SubtitleCue(0L, 1_000L, "hello")),
            sourceLanguageTag = "en",
            detectionEvidence = "auto:container_tag:0.90"
        )
        store.saveTranscript(transcript)

        val loaded = store.transcripts().getValue("content://video/round-trip")
        assertEquals("hello", loaded.cues.single().sourceText)
        assertEquals("en", loaded.sourceLanguageTag)
        assertEquals("auto:container_tag:0.90", loaded.detectionEvidence)
        assertEquals("fa", loaded.languageTag)
    }

    @Test
    fun durableReplacementsFailWhenTheCommitFails() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] = "{}"
        preferences.values["settings"] = "{}"
        preferences.values["user_collections"] = "[]"
        preferences.failCommits = true
        val store = newStore(preferences)

        assertTrue(runCatching { store.replaceMetadata(emptyList()) }.isFailure)
        assertTrue(runCatching { store.replaceSettings(emptyMap()) }.isFailure)
        assertTrue(runCatching { store.replaceUserCollections(emptyList()) }.isFailure)
        assertEquals("{}", preferences.values["metadata"])
        assertEquals("{}", preferences.values["settings"])
        assertEquals("[]", preferences.values["user_collections"])
    }

    @Test
    fun corruptMetadataIsQuarantinedBeforeTheNextWrite() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] = "not-json"
        val store = newStore(preferences)

        assertTrue(store.metadata().isEmpty())
        assertTrue(store.hasQuarantinedData())
        assertEquals("not-json", store.quarantinedPayload("metadata"))

        store.saveMetadata(LocalMediaMetadata("content://video/1", userTitle = "One"))

        assertEquals("not-json", store.quarantinedPayload("metadata"))
        assertEquals(1, store.metadata().size)
        assertTrue(preferences.values["metadata"] != "not-json")
    }

    @Test
    fun corruptSettingsAreQuarantinedBeforeTheNextWrite() {
        val preferences = FakeSharedPreferences()
        preferences.values["settings"] = "{broken"
        val store = newStore(preferences)

        assertTrue(store.settings().isEmpty())
        assertEquals("{broken", store.quarantinedPayload("settings"))

        store.putSetting("theme", "dark")

        assertEquals("{broken", store.quarantinedPayload("settings"))
        assertEquals("dark", store.setting("theme"))
    }

    @Test
    fun corruptWatchEventsAreQuarantinedBeforeTheNextWrite() {
        val preferences = FakeSharedPreferences()
        preferences.values["watch_events"] = "]"
        val store = newStore(preferences)

        assertTrue(store.watchEvents().isEmpty())
        assertEquals("]", store.quarantinedPayload("watch_events"))

        store.recordWatch("content://video/1", 60_000L, nowMs = 1L)

        assertEquals("]", store.quarantinedPayload("watch_events"))
        assertEquals(1, store.watchEvents().size)
    }

    @Test
    fun corruptCollectionsAreQuarantinedBeforeTheNextWrite() {
        val preferences = FakeSharedPreferences()
        preferences.values["user_collections"] = "{}"
        val store = newStore(preferences)

        assertTrue(store.userCollections().isEmpty())
        assertEquals("{}", store.quarantinedPayload("user_collections"))

        store.saveUserCollection(SmartCollection("c1", "Later", SmartCollectionRule.FAVORITES))

        assertEquals("{}", store.quarantinedPayload("user_collections"))
        assertEquals(1, store.userCollections().size)
    }

    @Test
    fun `restore keeps up to one hundred collections without silent truncation`() {
        val store = newStore()
        val collections = (0 until 100).map { index ->
            SmartCollection("c$index", "Collection $index", SmartCollectionRule.FAVORITES)
        }
        store.replaceUserCollections(collections)

        assertEquals(100, store.userCollections().size)
        assertTrue(runCatching {
            store.replaceUserCollections(collections + collections.first())
        }.isFailure)
    }

    @Test
    fun quarantineKeepsTheFirstCorruptPayload() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] = "first"
        val store = newStore(preferences)

        store.metadata()
        preferences.values["metadata"] = "second"
        store.metadata()

        assertEquals("first", store.quarantinedPayload("metadata"))
    }

    @Test
    fun quarantineRedactsVaultReferences() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] =
            """{"osvault://secret-id":{"mediaUri":"osvault://secret-id","userTitle":"Secret"},"bad":42}"""
        val store = newStore(preferences)

        assertTrue(store.metadata().isEmpty())
        val quarantined = store.quarantinedPayload("metadata")
        assertTrue(quarantined != null)
        assertFalse(quarantined!!.contains("osvault"))
        assertFalse(quarantined.contains("secret-id"))
    }

    @Test
    fun quarantineRedactsVaultReferencesRegardlessOfSchemeCasing() {
        // MediaIdentity.isVault is case-insensitive, so a mixed-case scheme is still vault media.
        // The quarantine copy must therefore redact it too, or the unencrypted payload keeps it.
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] =
            """{"OSVAULT://secret-id":{"mediaUri":"OsVault://secret-id","userTitle":"Secret"},"bad":42}"""
        val store = newStore(preferences)

        assertTrue(store.metadata().isEmpty())
        val quarantined = store.quarantinedPayload("metadata")
        assertTrue(quarantined != null)
        assertFalse(quarantined!!.contains("secret-id"))
        assertFalse(quarantined.lowercase().contains("osvault"))
    }

    @Test
    fun malformedRowQuarantinesButKeepsValidRows() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] =
            """{"content://video/1":{"mediaUri":"content://video/1","userTitle":"Good"},"bad":42}"""
        val store = newStore(preferences)

        assertEquals(1, store.metadata().size)
        assertEquals("Good", store.metadata()["content://video/1"]?.userTitle)
        assertTrue(store.hasQuarantinedData())
    }

    @Test
    fun validPayloadsAreNotQuarantined() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] =
            """{"content://video/1":{"mediaUri":"content://video/1","userTitle":"Good"}}"""
        val store = newStore(preferences)

        assertEquals(1, store.metadata().size)
        assertFalse(store.hasQuarantinedData())
        assertNull(store.quarantinedPayload("metadata"))
    }

    @Test
    fun clearingQuarantineRemovesPreservedPayloads() {
        val preferences = FakeSharedPreferences()
        preferences.values["settings"] = "nope"
        val store = newStore(preferences)
        store.settings()
        assertTrue(store.hasQuarantinedData())

        store.clearQuarantine()

        assertFalse(store.hasQuarantinedData())
        assertNull(store.quarantinedPayload("settings"))
    }

    @Test
    fun replaceTranscriptsPreservesOversizedFilesWithoutReadingThem() {
        val directory = Files.createTempDirectory("studio-oversized").toFile()
        val store = newStore(directory = directory)
        val oversized = java.io.File(directory, "oversized.json")
        java.io.RandomAccessFile(oversized, "rw").use { it.setLength(33L * 1024L * 1024L) }

        store.replaceTranscripts(emptyList())

        assertTrue(oversized.isFile)
        assertEquals(33L * 1024L * 1024L, oversized.length())
    }

    @Test
    fun transcriptsSkipsOversizedFiles() {
        val directory = Files.createTempDirectory("studio-skip-oversized").toFile()
        val store = newStore(directory = directory)
        store.saveTranscript(
            VideoTranscript(
                mediaUri = "content://video/1",
                languageTag = "en",
                cues = listOf(TranscriptCue(0L, 1_000L, "hello")),
                source = TranscriptSource.IMPORTED,
                updatedAtMs = 1L
            )
        )
        val oversized = java.io.File(directory, "oversized.json")
        java.io.RandomAccessFile(oversized, "rw").use { it.setLength(33L * 1024L * 1024L) }

        assertEquals(setOf("content://video/1"), store.transcripts().keys)
    }

    @Test
    fun replaceTranscriptsPreservesBlankMediaUriFilesAndSkipsThem() {
        val directory = Files.createTempDirectory("studio-blank-uri").toFile()
        val store = newStore(directory = directory)
        val blank = java.io.File(directory, "blank.json")
        blank.writeText(
            """{"mediaUri":"","languageTag":"en","cues":[],"source":"IMPORTED","updatedAtMs":1}"""
        )

        store.replaceTranscripts(emptyList())

        assertTrue(store.transcripts().isEmpty())
        assertTrue(blank.isFile)
    }

    @Test
    fun purgeLegacyVaultTranscriptsDeletesOnlyVaultFiles() {
        val directory = Files.createTempDirectory("studio-vault-purge").toFile()
        val store = newStore(directory = directory)
        val vault = java.io.File(directory, "legacy-vault.json")
        vault.writeText(
            """{"mediaUri":"osvault://secret","languageTag":"fa","cues":[],"source":"LOCAL_ASR","updatedAtMs":1}"""
        )
        store.saveTranscript(
            VideoTranscript(
                mediaUri = "content://video/1",
                languageTag = "en",
                cues = listOf(TranscriptCue(0L, 1_000L, "hello")),
                source = TranscriptSource.IMPORTED,
                updatedAtMs = 1L
            )
        )

        assertEquals(1, store.purgeLegacyVaultTranscripts())

        assertFalse(vault.exists())
        assertEquals(setOf("content://video/1"), store.transcripts().keys)
    }

    @Test
    fun purgeLegacyVaultDataRemovesVaultRowsButKeepsMalformedRows() {
        val preferences = FakeSharedPreferences()
        preferences.values["metadata"] =
            """{"osvault://secret":{"mediaUri":"osvault://secret","userTitle":"Secret"},"content://video/1":{"mediaUri":"content://video/1","userTitle":"Keep"},"bad":42}"""
        val store = newStore(preferences)

        assertEquals(1, store.purgeLegacyVaultData())

        val raw = preferences.values["metadata"] as String
        assertFalse(raw.contains("osvault"))
        assertTrue(raw.contains("content://video/1"))
        assertTrue(raw.contains("\"bad\""))
        assertEquals(1, store.metadata().size)
    }

    @Test
    fun purgeLegacyVaultDataRemovesWatchEventsAndFavorites() {
        val preferences = FakeSharedPreferences()
        preferences.values["watch_events"] =
            """[{"mediaUri":"osvault://secret","watchedMs":1000},{"mediaUri":"content://video/1","watchedMs":2000}]"""
        preferences.values["settings"] =
            """{"favorites.uris":"[\"osvault://secret\",\"content://video/1\"]","theme":"dark"}"""
        val store = newStore(preferences)

        assertEquals(2, store.purgeLegacyVaultData())

        assertFalse((preferences.values["watch_events"] as String).contains("osvault"))
        assertFalse((preferences.values["settings"] as String).contains("osvault"))
        assertEquals("dark", store.setting("theme"))
        assertEquals(1, store.watchEvents().size)
    }

    @Test
    fun purgeLegacyVaultTranscriptsRemovesOversizedVaultFileWithoutParsingIt() {
        val directory = Files.createTempDirectory("studio-oversized-vault").toFile()
        val store = newStore(directory = directory)
        val vault = java.io.File(directory, "oversized-vault.json")
        vault.outputStream().use {
            it.write("""{"mediaUri":"osvault://secret","languageTag":"fa","cues":[]}""".toByteArray())
        }
        java.io.RandomAccessFile(vault, "rw").use { it.setLength(33L * 1024L * 1024L) }

        assertEquals(1, store.purgeLegacyVaultTranscripts())

        assertFalse(vault.exists())
    }

    @Test
    fun purgeLegacyVaultTranscriptsKeepsOversizedNonVaultFile() {
        val directory = Files.createTempDirectory("studio-oversized-normal").toFile()
        val store = newStore(directory = directory)
        val transcript = java.io.File(directory, "oversized-normal.json")
        transcript.outputStream().use {
            it.write("""{"mediaUri":"content://video/1","languageTag":"en","cues":[]}""".toByteArray())
        }
        java.io.RandomAccessFile(transcript, "rw").use { it.setLength(33L * 1024L * 1024L) }

        assertEquals(0, store.purgeLegacyVaultTranscripts())

        assertTrue(transcript.exists())
    }
}

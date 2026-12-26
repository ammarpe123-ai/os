package com.path.player.data.library

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.path.player.core.model.MediaLibraryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedPreferencesMediaLibraryRepositoryTest {

    @Test
    fun corruptPayloadIsQuarantinedBeforeTheNextWrite() {
        val preferences = FakePreferences()
        preferences.values["entries"] = "not-json"
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        assertTrue(repository.all().isEmpty())
        assertTrue(repository.corruptionDetected)
        assertEquals("not-json", repository.quarantinedHistory())

        repository.upsert(MediaLibraryEntry("content://video/1", "One", 10L, 20L, 0L))

        assertEquals("not-json", repository.quarantinedHistory())
        assertEquals(1, repository.all().size)
        assertTrue(preferences.values["entries"] != "not-json")
    }

    @Test
    fun vaultHistoryIsNeverPersistedInTheUnencryptedHistoryStore() {
        val preferences = FakePreferences()
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        repository.upsert(MediaLibraryEntry("osvault://private-id", "Secret title", 10L, 20L, 0L))
        repository.replaceAll(
            listOf(MediaLibraryEntry("osvault://private-id", "Secret title", 10L, 20L, 0L))
        )

        assertTrue(repository.all().isEmpty())
        assertTrue(preferences.values["entries"].toString().contains("osvault").not())
    }

    @Test
    fun legacyVaultRowsAreRemovedOnFirstRead() {
        val preferences = FakePreferences()
        preferences.values["entries"] = """
            [{"uri":"osvault://private-id","displayName":"Secret title","positionMs":10,
              "durationMs":20,"lastPlayedAt":1}]
        """.trimIndent()
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        assertTrue(repository.all().isEmpty())
        assertTrue(preferences.values["entries"].toString().contains("osvault").not())
    }

    @Test
    fun quarantineDoesNotPreserveVaultReferences() {
        val preferences = FakePreferences()
        preferences.values["entries"] = "broken osvault://private-id payload"
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        assertTrue(repository.all().isEmpty())
        val quarantined = repository.quarantinedHistory().orEmpty()
        assertTrue(quarantined.contains("osvault").not())
    }

    @Test
    fun quarantineRedactsEveryVaultUriGrammar() {
        // MediaIdentity.isVault accepts `osvault:<id>`, `osvault://<id>`, `osvault:///<id>` and
        // any casing. The redaction fallback for an unparseable payload must cover the same
        // grammar, otherwise a vault id survives in the plaintext quarantine copy.
        val preferences = FakePreferences()
        preferences.values["entries"] =
            "broken osvault:opaque-id OSVAULT://upper-id osvault:///slash-id osvault://double-id payload"
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        assertTrue(repository.all().isEmpty())
        val quarantined = repository.quarantinedHistory().orEmpty()
        assertTrue(quarantined, quarantined.contains("osvault", ignoreCase = true).not())
        listOf("opaque-id", "upper-id", "slash-id", "double-id").forEach { id ->
            assertTrue("$id must be redacted", quarantined.contains(id).not())
        }
    }

    @Test
    fun replaceAllKeepsRestoredTimestampsAndWritesOneDurablePayload() {
        val preferences = FakePreferences()
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))
        val entries = listOf(
            MediaLibraryEntry("content://video/old", "Old", 1_000L, 10_000L, 100L),
            MediaLibraryEntry("content://video/new", "New", 2_000L, 20_000L, 200L)
        )

        repository.replaceAll(entries)

        val restored = repository.all()
        assertEquals(listOf(100L, 200L), restored.sortedBy { it.lastPlayedAt }.map { it.lastPlayedAt })
        assertEquals(1, preferences.commitCount)
        assertNotNull(preferences.values["entries"])
    }

    @Test
    fun `duplicate media uris in a stored payload collapse to the newest row`() {
        val preferences = FakePreferences()
        // The history store's own schema is name/position/duration/playedAt (see
        // SharedPreferencesMediaLibraryRepository's FIELD_* constants); the backup model's
        // displayName/lastPlayedAt keys are a different format and would parse as defaults here.
        preferences.values["entries"] = """
            [{"uri":"content://video/dup","name":"Old","position":10,"duration":20,
              "playedAt":100},
             {"uri":"content://video/other","name":"Other","position":1,"duration":2,
              "playedAt":300},
             {"uri":"content://video/dup","name":"New","position":50,"duration":60,
              "playedAt":200}]
        """.trimIndent()
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        val entries = repository.all()

        // One row per URI: the history list is keyed by URI everywhere it is rendered.
        assertEquals(listOf("content://video/other", "content://video/dup"), entries.map { it.uri })
        assertEquals("New", entries.last().displayName)
        assertEquals(50L, entries.last().lastPositionMs)
    }

    @Test
    fun `replaceAll stores one row per media uri`() {
        val preferences = FakePreferences()
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))

        repository.replaceAll(
            listOf(
                MediaLibraryEntry("content://video/dup", "Older", 1L, 2L, 100L),
                MediaLibraryEntry("content://video/dup", "Newer", 3L, 4L, 200L)
            )
        )

        val restored = repository.all()
        assertEquals(1, restored.size)
        assertEquals("Newer", restored.single().displayName)
        assertEquals(200L, restored.single().lastPlayedAt)
    }

    private class FakeContext(
        private val preferences: SharedPreferences
    ) : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = preferences
    }

    private class FakePreferences : SharedPreferences {
        val values = mutableMapOf<String, Any?>()
        var commitCount = 0

        override fun getAll(): MutableMap<String, *> = values.toMutableMap()
        override fun getString(key: String, defValue: String?): String? =
            values[key] as? String ?: defValue
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            (values[key] as? Set<*>)?.filterIsInstance<String>()?.toMutableSet() ?: defValues
        override fun getInt(key: String, defValue: Int): Int = values[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long = values[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = values[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = values[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = values.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor(this)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    }

    private class FakeEditor(private val preferences: FakePreferences) : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clear = false

        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor =
            apply { pending[key] = values }
        override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { pending[key] = value }
        override fun remove(key: String): SharedPreferences.Editor = apply { removals += key }
        override fun clear(): SharedPreferences.Editor = apply { clear = true }
        override fun commit(): Boolean {
            if (clear) preferences.values.clear()
            removals.forEach(preferences.values::remove)
            preferences.values.putAll(pending)
            preferences.commitCount++
            return true
        }
        override fun apply() {
            commit()
        }
    }

    @Test
    fun `clear removes history and its quarantine but leaves unrelated preferences`() {
        val preferences = FakePreferences()
        preferences.values["entries"] = "not-json"
        preferences.values["unrelated"] = "keep"
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))
        repository.all()
        assertNotNull(repository.quarantinedHistory())

        repository.clear()

        assertTrue(repository.quarantinedHistory() == null)
        assertTrue(preferences.values["entries"] == null)
        assertEquals("keep", preferences.values["unrelated"])
        assertTrue(repository.all().isEmpty())
    }

    @Test
    fun `replaceAll rejects an oversized restore without dropping history`() {
        val preferences = FakePreferences()
        val repository = SharedPreferencesMediaLibraryRepository(FakeContext(preferences))
        repository.replaceAll(
            listOf(MediaLibraryEntry("content://video/keep", "Keep", 1L, 2L, 1L))
        )

        val oversized = (0..1_000).map { index ->
            MediaLibraryEntry("content://video/$index", "Video $index", 1L, 2L, index.toLong())
        }
        assertThrows(IllegalArgumentException::class.java) { repository.replaceAll(oversized) }
        assertEquals(setOf("content://video/keep"), repository.all().map { it.uri }.toSet())
    }
}

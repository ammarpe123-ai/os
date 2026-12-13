package com.path.player.data.library

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedPreferencesLocalPlaylistStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var store: SharedPreferencesLocalPlaylistStore

    @Before
    fun setUp() {
        context.getSharedPreferences("os_local_playlists", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        store = SharedPreferencesLocalPlaylistStore(context)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences("os_local_playlists", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun playlistCrudAndOrderingSurviveStoreRecreation() {
        val created = store.create("  Favorites  ")
        store.addVideos(created.id, listOf("content://one", "content://two", "content://one"))
        store.moveVideo(created.id, 1, 0)
        store.rename(created.id, "My favorites")

        val restored = SharedPreferencesLocalPlaylistStore(context).all().single()
        assertEquals(created.id, restored.id)
        assertEquals("My favorites", restored.name)
        assertEquals(listOf("content://two", "content://one"), restored.videoUris)
        assertTrue(store.delete(created.id))
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun deletingUnknownPlaylistDoesNotChangeStore() {
        store.create("Films")
        assertFalse(store.delete("missing"))
        assertEquals(1, store.all().size)
    }

    @Test
    fun malformedStoredJsonIsNotSilentlyOverwritten() {
        val preferences = context.getSharedPreferences("os_local_playlists", android.content.Context.MODE_PRIVATE)
        preferences.edit().putString("playlists", "{broken").commit()
        assertTrue(runCatching { store.all() }.isFailure)
        assertTrue(runCatching { store.create("New list") }.isFailure)
        assertEquals("{broken", preferences.getString("playlists", null))
    }

    @Test
    fun batchAddIsAllOrNothingWhenItemLimitWouldBeExceeded() {
        val created = store.create("Long list")
        val existing = (0 until 999).map { "content://media/$it" }
        store.addVideos(created.id, existing)
        val before = store.all().single()
        assertTrue(runCatching { store.addVideos(created.id, listOf("content://extra", "content://extra-two")) }.isFailure)
        val after = store.all().single()
        assertEquals(before, after)
    }
}

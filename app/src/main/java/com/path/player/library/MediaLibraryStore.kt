package com.path.player.library

import android.content.Context
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import com.path.player.domain.library.MediaLibraryRepository

/**
 * Compatibility facade for existing application call sites.
 *
 * Persistence now lives in the data layer; this class can be removed after
 * presentation code is migrated to receive MediaLibraryRepository directly.
 */
typealias MediaEntry = com.path.player.core.model.MediaLibraryEntry

class MediaLibraryStore(context: Context) : MediaLibraryRepository {
    private val repository: MediaLibraryRepository =
        SharedPreferencesMediaLibraryRepository(context.applicationContext)

    override fun all(): List<MediaEntry> = repository.all()

    override fun upsert(entry: MediaEntry) = repository.upsert(entry)

    override fun remove(uri: String) = repository.remove(uri)

    override fun clear() = repository.clear()

    override fun replaceAll(entries: List<MediaEntry>) = repository.replaceAll(entries)

    val historyRecoveryAvailable: Boolean
        get() = (repository as? SharedPreferencesMediaLibraryRepository)
            ?.quarantinedHistory() != null

    fun clearQuarantinedHistory() {
        (repository as? SharedPreferencesMediaLibraryRepository)?.clearQuarantine()
    }
}

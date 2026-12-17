package com.path.player.studio

import android.content.Context
import com.path.player.core.io.AtomicFileWriter
import com.path.player.core.model.MediaIdentity
import com.path.player.data.library.SharedPreferencesLocalPlaylistStore
import com.path.player.data.library.SharedPreferencesMediaLibraryRepository
import java.io.File
import java.io.IOException
import org.json.JSONArray

/**
 * Durable pre-restore snapshot used to recover from process death during a multi-store
 * backup restore. It is written before the first store is replaced and removed only after
 * every store has committed. On the next start, [recoverIfNeeded] rolls the whole restore
 * back to this snapshot, so the user never sees a mix of old and new stores.
 */
object BackupRestoreJournal {
    private const val DIRECTORY = "studio"
    private const val FILE_NAME = "backup-restore.journal"

    fun file(context: Context): File = File(File(context.applicationContext.filesDir, DIRECTORY), FILE_NAME)

    fun write(context: Context, backup: OsBackup) {
        AtomicFileWriter.writeText(file(context), BackupCodec.encode(backup))
    }

    fun clear(context: Context): Boolean = !file(context).exists() || file(context).delete()

    /**
     * Restores the journal snapshot. A corrupt journal is preserved under a quarantine name
     * and never interpreted as an empty restore. Returns true only after the snapshot was
     * applied and the journal was removed.
     */
    fun recoverIfNeeded(context: Context): Boolean {
        val journal = file(context)
        if (!journal.isFile) return false
        val backup = runCatching { BackupCodec.decode(journal.readText(Charsets.UTF_8)) }.getOrNull()
        if (backup == null) {
            journal.renameTo(File(journal.parentFile, "$FILE_NAME.corrupt-${System.currentTimeMillis()}"))
            return false
        }
        return try {
            apply(context, backup)
            if (!journal.delete()) throw IOException("Restore journal could not be removed.")
            true
        } catch (failure: Throwable) {
            // Keep the journal: the next start retries the same all-or-nothing rollback.
            false
        }
    }

    private fun apply(context: Context, backup: OsBackup) {
        val repository = SharedPreferencesMediaLibraryRepository(context)
        val playlistStore = SharedPreferencesLocalPlaylistStore(context)
        val favoritesPreferences = context.getSharedPreferences("os_library_favorites", Context.MODE_PRIVATE)
        val store = StudioStore(context)
        val history = backup.history.map { it.toEntry() }.filterNot { MediaIdentity.isVault(it.uri) }
        val playlists = backup.playlists.map { it.toPlaylist() }.map { playlist ->
            playlist.copy(videoUris = playlist.videoUris.filterNot(MediaIdentity::isVault))
        }
        val metadata = backup.metadata.filterNot { MediaIdentity.isVault(it.mediaUri) }
        val transcripts = backup.transcripts
            .filterNot { MediaIdentity.isVault(it.mediaUri) }
            .map { it.toTranscript() }
        val collections = backup.collections
        val settings = backup.settings.filterKeys { it != "favorites.uris" }
        val favorites = backup.settings["favorites.uris"]
            ?.let { raw -> runCatching { JSONArray(raw) }.getOrNull() }
            ?.let { array ->
                (0 until array.length()).mapNotNull {
                    array.optString(it).takeIf(String::isNotBlank)
                }
            }
            ?.filterNot(MediaIdentity::isVault)
            ?.toSet()
            .orEmpty()

        repository.replaceAll(history)
        playlistStore.replaceAll(playlists)
        store.replaceMetadata(metadata)
        store.replaceTranscripts(transcripts)
        store.replaceUserCollections(collections)
        store.replaceSettings(settings)
        check(favoritesPreferences.edit().putStringSet("uris", favorites).commit()) {
            "بازگردانی علاقه‌مندی‌ها روی حافظه ذخیره نشد."
        }
    }
}

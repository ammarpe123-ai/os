package com.path.player.subtitles

import java.io.IOException

/** A stored revision promoted back to the current attachment, ready to hand to the player. */
class RestoredRevisionPayload(
    /** `<display name>.<extension>` as the player should show it. */
    val fileName: String,
    val bytes: ByteArray
)

/**
 * The seam between the subtitle revision UI and [SubtitleAttachmentStore].
 *
 * Promoting a revision copies a file and deleting one mutates the index, so both calls touch
 * the filesystem and must run on a background dispatcher. Keeping them here means a screen
 * cannot reach the blocking store call directly, and the restore contract (which bytes, which
 * file name, which failure) is testable without Compose.
 */
object SubtitleRevisionRestore {
    /** Restores [versionId] and returns the bytes the player needs. Blocking file IO. */
    @Throws(IOException::class)
    fun restore(
        store: SubtitleAttachmentStore,
        mediaUri: String,
        versionId: String
    ): RestoredRevisionPayload {
        val restored = store.restoreVersion(mediaUri, versionId)
            ?: throw IOException("این نسخه در حافظه پیدا نشد.")
        return RestoredRevisionPayload(
            fileName = "${restored.displayName}.${restored.extension}",
            bytes = restored.file.readBytes()
        )
    }

    /** Deletes [versionId]; false when the store could not persist the removal. Blocking file IO. */
    fun delete(store: SubtitleAttachmentStore, mediaUri: String, versionId: String): Boolean =
        store.deleteVersion(mediaUri, versionId)
}

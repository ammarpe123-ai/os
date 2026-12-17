package com.path.player.library

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.path.player.library.MediaAccessScope

/** Keeps a previously known folder identity when a scan omits it. */
internal fun preserveKnownIdentity(video: LibraryVideo, previous: LibraryVideo?): LibraryVideo =
    video.copy(
        relativePath = video.relativePath?.takeIf { it.isNotBlank() } ?: previous?.relativePath,
        volumeName = video.volumeName?.takeIf { it.isNotBlank() } ?: previous?.volumeName
    )

/**
 * Durable local index for MediaStore-discovered videos.
 *
 * This database is intentionally separate from playback history and favorites.
 * SAF folder results are not written here because their visibility and persisted
 * URI permissions have a different lifecycle.
 */
class MediaLibraryIndex(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_MEDIA (
                $COLUMN_URI TEXT PRIMARY KEY NOT NULL,
                $COLUMN_NAME TEXT NOT NULL,
                $COLUMN_SIZE INTEGER NOT NULL,
                $COLUMN_MODIFIED INTEGER NOT NULL,
                $COLUMN_RELATIVE_PATH TEXT,
                $COLUMN_VOLUME_NAME TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE TABLE $TABLE_VOLUME_STATE ($COLUMN_VOLUME TEXT PRIMARY KEY NOT NULL, $COLUMN_VERSION TEXT NOT NULL, $COLUMN_GENERATION INTEGER)")
        db.execSQL(
            """
            CREATE TABLE $TABLE_META (
                $COLUMN_KEY TEXT PRIMARY KEY NOT NULL,
                $COLUMN_VALUE TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("CREATE TABLE IF NOT EXISTS $TABLE_VOLUME_STATE ($COLUMN_VOLUME TEXT PRIMARY KEY NOT NULL, $COLUMN_VERSION TEXT NOT NULL, $COLUMN_GENERATION INTEGER)")
        if (oldVersion < 3) {
            // Additive migration: existing rows keep their history and gain an empty path.
            db.execSQL("ALTER TABLE $TABLE_MEDIA ADD COLUMN $COLUMN_RELATIVE_PATH TEXT")
            db.execSQL("ALTER TABLE $TABLE_MEDIA ADD COLUMN $COLUMN_VOLUME_NAME TEXT")
        }
    }

    fun loadSnapshot(): List<LibraryVideo> {
        val result = ArrayList<LibraryVideo>()
        readableDatabase.query(
            TABLE_MEDIA,
            arrayOf(COLUMN_URI, COLUMN_NAME, COLUMN_SIZE, COLUMN_MODIFIED, COLUMN_RELATIVE_PATH, COLUMN_VOLUME_NAME),
            null,
            null,
            null,
            null,
            "$COLUMN_MODIFIED DESC, $COLUMN_NAME COLLATE NOCASE ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += LibraryVideo(
                    uri = cursor.getString(0),
                    displayName = cursor.getString(1),
                    sizeBytes = cursor.getLong(2).coerceAtLeast(0L),
                    lastModified = cursor.getLong(3).coerceAtLeast(0L),
                    relativePath = cursor.getString(4)?.takeIf { it.isNotBlank() },
                    volumeName = cursor.getString(5)?.takeIf { it.isNotBlank() }
                )
            }
        }
        return result
    }

    /**
     * FULL snapshots replace the visible device index atomically.
     * PARTIAL snapshots only upsert observed rows and never delete unseen rows.
     * UNAVAILABLE observations are ignored.
     */
    fun persistSnapshot(
        videos: List<LibraryVideo>,
        accessScope: MediaAccessScope
    ) {
        if (accessScope == MediaAccessScope.UNAVAILABLE) return

        // Keep a previously known folder identity when a provider omits RELATIVE_PATH
        // (for example a legacy or partial observation). Rows absent from a FULL scan are
        // still removed below; only present rows can inherit identity.
        val previous = loadSnapshot().associateBy { it.uri }
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (accessScope == MediaAccessScope.FULL) {
                db.delete(TABLE_MEDIA, null, null)
            }
            videos.distinctBy { it.uri }.forEach { video ->
                // An observation may omit RELATIVE_PATH/VOLUME_NAME. Replacing the whole
                // row would erase a previously known folder identity.
                val merged = preserveKnownIdentity(video, previous[video.uri])
                db.insertWithOnConflict(
                    TABLE_MEDIA,
                    null,
                    merged.toContentValues(),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.insertWithOnConflict(
                TABLE_META,
                null,
                ContentValues().apply {
                    put(COLUMN_KEY, META_LAST_SUCCESSFUL_SCAN)
                    put(COLUMN_VALUE, System.currentTimeMillis().toString())
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
            db.insertWithOnConflict(
                TABLE_META,
                null,
                ContentValues().apply {
                    put(COLUMN_KEY, META_LAST_ACCESS_SCOPE)
                    put(COLUMN_VALUE, accessScope.name)
                },
                SQLiteDatabase.CONFLICT_REPLACE
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun LibraryVideo.toContentValues() = ContentValues().apply {
        put(COLUMN_URI, uri)
        put(COLUMN_NAME, displayName)
        put(COLUMN_SIZE, sizeBytes.coerceAtLeast(0L))
        put(COLUMN_MODIFIED, lastModified.coerceAtLeast(0L))
        if (relativePath.isNullOrBlank()) putNull(COLUMN_RELATIVE_PATH) else put(COLUMN_RELATIVE_PATH, relativePath)
        if (volumeName.isNullOrBlank()) putNull(COLUMN_VOLUME_NAME) else put(COLUMN_VOLUME_NAME, volumeName)
    }

    fun loadVolumeTokens(): List<MediaStoreVolumeToken> {
        val result = ArrayList<MediaStoreVolumeToken>()
        readableDatabase.query(TABLE_VOLUME_STATE, arrayOf(COLUMN_VOLUME, COLUMN_VERSION, COLUMN_GENERATION), null, null, null, null, "$COLUMN_VOLUME ASC").use { cursor ->
            while (cursor.moveToNext()) result += MediaStoreVolumeToken(cursor.getString(0), cursor.getString(1), if (cursor.isNull(2)) null else cursor.getLong(2))
        }
        return result
    }

    fun hasSuccessfulFullSnapshot(): Boolean = readableDatabase.query(TABLE_META, arrayOf(COLUMN_VALUE), "$COLUMN_KEY=?", arrayOf(META_LAST_FULL_SCAN), null, null, null).use { it.moveToFirst() }

    fun persistFullSyncTokens(tokens: List<MediaStoreVolumeToken>, fullSnapshotAuthoritative: Boolean = true) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_VOLUME_STATE, null, null)
            tokens.forEach { token -> db.insertWithOnConflict(TABLE_VOLUME_STATE, null, ContentValues().apply {
                put(COLUMN_VOLUME, token.volumeName); put(COLUMN_VERSION, token.version)
                if (token.generation == null) putNull(COLUMN_GENERATION) else put(COLUMN_GENERATION, token.generation)
            }, SQLiteDatabase.CONFLICT_REPLACE) }
            if (fullSnapshotAuthoritative) {
                db.insertWithOnConflict(TABLE_META, null, ContentValues().apply {
                    put(COLUMN_KEY, META_LAST_FULL_SCAN)
                    put(COLUMN_VALUE, System.currentTimeMillis().toString())
                }, SQLiteDatabase.CONFLICT_REPLACE)
            } else {
                // Remember topology but force one authoritative full query before skipping.
                db.delete(TABLE_META, "$COLUMN_KEY=?", arrayOf(META_LAST_FULL_SCAN))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    private companion object {
        const val DATABASE_NAME = "os_media_library_index.db"

        const val DATABASE_VERSION = 3
        const val TABLE_MEDIA = "media_entries"
        const val TABLE_META = "scan_metadata"
        const val TABLE_VOLUME_STATE = "volume_sync_state"
        const val COLUMN_VOLUME = "volume_name"
        const val COLUMN_VERSION = "media_store_version"
        const val COLUMN_GENERATION = "generation"
        const val META_LAST_FULL_SCAN = "last_successful_full_scan"
        const val COLUMN_URI = "uri"
        const val COLUMN_NAME = "display_name"
        const val COLUMN_SIZE = "size_bytes"
        const val COLUMN_MODIFIED = "last_modified"
        const val COLUMN_RELATIVE_PATH = "relative_path"
        const val COLUMN_VOLUME_NAME = "volume_name"
        const val COLUMN_KEY = "meta_key"
        const val COLUMN_VALUE = "meta_value"
        const val META_LAST_SUCCESSFUL_SCAN = "last_successful_scan"
        const val META_LAST_ACCESS_SCOPE = "last_access_scope"
    }
}

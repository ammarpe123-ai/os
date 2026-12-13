package ir.masir.os.core.media

@JvmInline
value class VideoId(val value: String) {
    init { require(value.isNotBlank()) { "VideoId must not be blank" } }
}

@JvmInline
value class MediaReferenceId(val value: String) {
    init { require(value.isNotBlank()) { "MediaReferenceId must not be blank" } }
}

enum class MediaSourceKind { MEDIA_STORE, SAF, APP_PRIVATE }
enum class MediaAvailability { AVAILABLE, PERMISSION_REQUIRED, SOURCE_MISSING, TEMPORARILY_UNAVAILABLE }

/** Platform-neutral metadata. Android Uri, file paths and provider handles must stay outside this model. */
data class MediaItem(
    val id: VideoId,
    val displayName: String,
    val durationMs: Long?,
    val sizeBytes: Long?,
    val mimeType: String?,
    val availability: MediaAvailability = MediaAvailability.AVAILABLE,
    /** Unix epoch milliseconds from the source, when available. */
    val modifiedAtEpochMillis: Long? = null,
) {
    init {
        require(displayName.isNotBlank()) { "displayName must not be blank" }
        require(durationMs == null || durationMs >= 0) { "durationMs cannot be negative" }
        require(sizeBytes == null || sizeBytes >= 0) { "sizeBytes cannot be negative" }
        require(modifiedAtEpochMillis == null || modifiedAtEpochMillis >= 0) {
            "modifiedAtEpochMillis cannot be negative"
        }
    }
}

data class MediaReference(
    val id: MediaReferenceId,
    val videoId: VideoId,
    val source: MediaSourceKind,
    /** Opaque provider-scoped key; never assume it is a filesystem path. */
    val opaqueLocator: String,
) {
    init { require(opaqueLocator.isNotBlank()) { "opaqueLocator must not be blank" } }
}

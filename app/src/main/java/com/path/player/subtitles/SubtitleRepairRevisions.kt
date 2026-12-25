package com.path.player.subtitles

/**
 * Records a safe quality repair in the existing attachment revision store.
 *
 * Only the attachment's own revision history is used; no second store is introduced. A
 * repair is committed solely when a subtitle is already attached, carries no timing
 * offset, and its parsed cues exactly match the text being repaired. Re-saving a shifted
 * attachment would reset its recorded offset and silently change cue timing, and
 * re-saving a different attachment (for example a translated track) would overwrite it.
 */
object SubtitleRepairRevisions {

    /**
     * Saves [repairedCues] as the current attachment. The previous attachment file becomes
     * a revision automatically, so the exact prior file can be restored.
     *
     * Returns the new revision metadata, or null when no revision-safe record is possible.
     */
    fun commit(
        store: SubtitleAttachmentStore,
        mediaUri: String,
        sourceCues: List<SubtitleCue>,
        repairedCues: List<SubtitleCue>
    ): SubtitleAttachmentVersion? {
        if (repairedCues.isEmpty()) return null
        val attached = store.load(mediaUri) ?: return null
        val format = attached.format ?: return null
        if (attached.appliedOffsetMs != 0) return null
        val document = runCatching {
            SubtitleDocumentParser.parse(attached.file.readText(), format)
        }.getOrNull() ?: return null
        // Never overwrite an attachment that is not the text being repaired (for example a
        // translated attachment when the quality screen is analyzing the source transcript).
        if (document.cues != sourceCues) return null
        val text = when (format) {
            SubtitleFormat.SRT -> SrtWriter.write(repairedCues)
            SubtitleFormat.WEBVTT -> WebVttWriter.write(
                repairedCues,
                document.headerBlocks,
                document.headerLines
            )
        }
        store.saveBytes(
            mediaUri = mediaUri,
            bytes = text.toByteArray(Charsets.UTF_8),
            extension = attached.extension,
            mimeType = attached.mimeType,
            format = format,
            displayName = attached.displayName,
            languageTag = attached.languageTag
        )
        return store.versions(mediaUri).firstOrNull()
    }

    /**
     * Restores the newest revision and returns its parsed cues plus the id of the revision
     * that now holds the state being replaced, so the caller can undo again.
     */
    fun restoreLatest(
        store: SubtitleAttachmentStore,
        mediaUri: String
    ): RestoredSubtitleRevision? {
        val newest = store.versions(mediaUri).firstOrNull() ?: return null
        val restored = store.restoreVersion(mediaUri, newest.id) ?: return null
        val cues = parse(restored) ?: return null
        return RestoredSubtitleRevision(
            cues = cues,
            replacedByVersionId = store.versions(mediaUri).firstOrNull()?.id
        )
    }

    fun canRecord(store: SubtitleAttachmentStore, mediaUri: String): Boolean {
        val attached = store.load(mediaUri) ?: return false
        return attached.format != null && attached.appliedOffsetMs == 0
    }

    private fun parse(attached: AttachedSubtitle): List<SubtitleCue>? {
        val text = runCatching { attached.file.readText() }.getOrNull() ?: return null
        return runCatching {
            when (attached.format) {
                SubtitleFormat.SRT -> SubtitleDocumentParser.parse(text, SubtitleFormat.SRT).cues
                SubtitleFormat.WEBVTT -> SubtitleDocumentParser.parse(text, SubtitleFormat.WEBVTT).cues
                null -> SubtitleDocumentParser.parse(text, SubtitleFormat.SRT).cues
            }
        }.getOrNull()
    }
}

data class RestoredSubtitleRevision(
    val cues: List<SubtitleCue>,
    /** Revision that now holds the state just replaced; use it to toggle back. */
    val replacedByVersionId: String?
)

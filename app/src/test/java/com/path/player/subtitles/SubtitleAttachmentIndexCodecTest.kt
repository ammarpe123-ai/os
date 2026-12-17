package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SubtitleAttachmentIndexCodecTest {
    @Test
    fun roundTripPreservesCurrentAndPreviousRevision() {
        val record = SubtitleAttachmentRecord(
            mediaUri = "content://media/external/video/media/7",
            fileName = "current.srt",
            mimeType = "application/x-subrip",
            format = SubtitleFormat.SRT,
            displayName = "زیرنویس",
            updatedAtMs = 42L,
            languageTag = "fa",
            versions = listOf(
                SubtitleAttachmentVersion(
                    id = "old",
                    fileName = "old.srt",
                    mimeType = "application/x-subrip",
                    format = SubtitleFormat.SRT,
                    displayName = "نسخهٔ قبل",
                    updatedAtMs = 21L,
                    sizeBytes = 100L,
                    languageTag = "fa"
                )
            )
        )

        val decoded = SubtitleAttachmentIndexCodec.decode(
            SubtitleAttachmentIndexCodec.encode(mapOf(record.mediaUri to record))
        )

        assertEquals(record, decoded[record.mediaUri])
    }

    @Test
    fun malformedRootIsRejectedInsteadOfBecomingAnEmptyIndex() {
        assertThrows(org.json.JSONException::class.java) {
            SubtitleAttachmentIndexCodec.decode("{not-json")
        }
    }

    @Test
    fun malformedEntryRejectsTheWholeIndexInsteadOfDroppingRows() {
        assertThrows(IllegalArgumentException::class.java) {
            SubtitleAttachmentIndexCodec.decode(
                """{"a":{"fileName":"a.srt","format":"SRT"},"b":{"format":"SRT"}}"""
            )
        }
    }
}

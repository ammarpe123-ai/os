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
    fun offsetOriginRoundTripsAndOlderIndexesStillLoad() {
        val record = SubtitleAttachmentRecord(
            mediaUri = "content://media/external/video/media/9",
            fileName = "current.srt",
            mimeType = "application/x-subrip",
            format = SubtitleFormat.SRT,
            displayName = "زیرنویس",
            updatedAtMs = 42L,
            originFileName = "abc.origin-1.srt",
            appliedOffsetMs = -1_500
        )
        val decoded = SubtitleAttachmentIndexCodec.decode(
            SubtitleAttachmentIndexCodec.encode(mapOf(record.mediaUri to record))
        )
        assertEquals(record, decoded[record.mediaUri])

        // An index written by an older build has neither field.
        val legacy = SubtitleAttachmentIndexCodec.decode(
            """{"content://a":{"fileName":"a.srt","format":"SRT","mimeType":"application/x-subrip","displayName":"x","updatedAtMs":1}}"""
        ).getValue("content://a")
        assertEquals(null, legacy.originFileName)
        assertEquals(0, legacy.appliedOffsetMs)
    }

    @Test
    fun unsafeOriginFileNameIsDroppedOnDecode() {
        val decoded = SubtitleAttachmentIndexCodec.decode(
            """{"content://a":{"fileName":"a.srt","format":"SRT","mimeType":"application/x-subrip","displayName":"x","updatedAtMs":1,"originFileName":"../../databases/x.srt","appliedOffsetMs":900}}"""
        ).getValue("content://a")
        assertEquals(null, decoded.originFileName)
        assertEquals(900, decoded.appliedOffsetMs)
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

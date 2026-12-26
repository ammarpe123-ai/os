package com.path.player.subtitles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

    @Test
    fun quarantineOfACorruptIndexRedactsVaultReferences() {
        // Legacy builds could store vault attachments in this unencrypted index. If such an
        // index is corrupt, its raw payload is kept aside; the copy must not preserve vault
        // references (any scheme casing) or the vault item id.
        val preferences = com.path.player.testutil.FakeSharedPreferences()
        // One entry is structurally invalid (no fileName), so the whole index fails to decode
        // and its raw payload is quarantined verbatim.
        preferences.values["records"] =
            """{"OSVAULT://secret-id":{"fileName":"a.srt","format":"SRT"},"osvault://other":{"format":"SRT"}}"""
        val index = SharedPreferencesSubtitleAttachmentIndex(preferences)

        assertEquals(emptyMap<String, SubtitleAttachmentRecord>(), index.load())

        val quarantined = index.quarantinedRaw()
        assertNotNull(quarantined)
        assertFalse(quarantined!!.lowercase().contains("osvault"))
        assertFalse(quarantined.contains("secret-id"))
        assertFalse(quarantined.contains("other"))
    }
}

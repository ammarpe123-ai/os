package com.path.player.subtitles

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubtitleAttachmentStoreInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val mediaUri = "content://com.path.player.test/video/attachment"

    @Before
    fun setUp() {
        preferences().edit().clear().commit()
        SubtitleAttachmentStore.create(context).clear(mediaUri)
    }

    @After
    fun tearDown() {
        SubtitleAttachmentStore.create(context).clear(mediaUri)
        preferences().edit().clear().commit()
    }

    private fun preferences() = context.getSharedPreferences(
        SubtitleAttachmentStore.PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Test
    fun generatedSubtitleIsDurableAcrossStoreRecreation() {
        val saved = SubtitleAttachmentStore.create(context).saveCues(
            mediaUri = mediaUri,
            cues = listOf(
                SubtitleCue(0L, 1_200L, "سلام"),
                SubtitleCue(1_400L, 2_800L, "دنیا")
            ),
            format = SubtitleFormat.SRT,
            displayName = "زیرنویس آزمایشی"
        )
        assertTrue(saved.file.isFile)

        val restored = SubtitleAttachmentStore.create(context).load(mediaUri)
        assertNotNull(restored)
        assertEquals(saved.file, restored!!.file)
        assertEquals("file", restored.toUri().scheme)
        assertEquals("application/x-subrip", restored.descriptor()?.media3MimeType)
        assertTrue(restored.file.readText().contains("سلام"))
    }

    @Test
    fun rawVttAttachmentKeepsItsMimeType() {
        SubtitleAttachmentStore.create(context).saveBytes(
            mediaUri = mediaUri,
            bytes = "WEBVTT\n\n00:00.000 --> 00:01.000\nسلام".toByteArray(),
            extension = "vtt",
            mimeType = "text/vtt",
            format = SubtitleFormat.WEBVTT,
            displayName = "VTT"
        )
        val restored = SubtitleAttachmentStore.create(context).load(mediaUri)
        assertEquals("text/vtt", restored?.mimeType)
        assertEquals("vtt", restored?.extension)
    }

    @Test
    fun replacingAnAttachmentKeepsADurablePreviousRevision() {
        val store = SubtitleAttachmentStore.create(context)
        store.saveCues(
            mediaUri = mediaUri,
            cues = listOf(SubtitleCue(0L, 1_000L, "نسخهٔ اول")),
            displayName = "اول"
        )
        store.saveCues(
            mediaUri = mediaUri,
            cues = listOf(SubtitleCue(0L, 1_000L, "نسخهٔ دوم")),
            displayName = "دوم"
        )
        val versions = SubtitleAttachmentStore.create(context).versions(mediaUri)
        assertEquals(1, versions.size)
        val restored = SubtitleAttachmentStore.create(context)
            .restoreVersion(mediaUri, versions.single().id)
        assertNotNull(restored)
        assertTrue(restored!!.file.readText().contains("نسخهٔ اول"))
    }
}

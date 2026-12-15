package com.path.player.feature.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrackSelectionModelsInstrumentedTest {

    private fun group(type: Int, selectedIndex: Int, vararg formats: Format): Tracks.Group =
        Tracks.Group(
            TrackGroup("group", *formats),
            false,
            IntArray(formats.size) { C.FORMAT_HANDLED },
            BooleanArray(formats.size) { it == selectedIndex }
        )

    private fun format(type: Int, language: String): Format =
        Format.Builder()
            .setSampleMimeType(
                if (type == C.TRACK_TYPE_TEXT) MimeTypes.TEXT_VTT else MimeTypes.VIDEO_H264
            )
            .setLanguage(language)
            .build()

    @Test
    fun selectedFormatIsFoundInAnyGroupOfTheRequestedType() {
        val tracks = Tracks(
            listOf(
                group(C.TRACK_TYPE_TEXT, -1, format(C.TRACK_TYPE_TEXT, "fa")),
                group(C.TRACK_TYPE_TEXT, 0, format(C.TRACK_TYPE_TEXT, "en")),
                group(C.TRACK_TYPE_VIDEO, 0, format(C.TRACK_TYPE_VIDEO, "und"))
            )
        )

        assertEquals("en", selectedTrackFormat(tracks, C.TRACK_TYPE_TEXT)?.language)
        assertEquals("und", selectedTrackFormat(tracks, C.TRACK_TYPE_VIDEO)?.language)
    }
}

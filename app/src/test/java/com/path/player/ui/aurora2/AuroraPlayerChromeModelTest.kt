package com.path.player.ui.aurora2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraPlayerChromeModelTest {

    private fun capabilities(
        hasMedia: Boolean = true,
        audio: Boolean = true,
        subtitles: Boolean = true,
        videoFormat: Boolean = true,
        timeline: Boolean = true,
        queue: Int = 1,
        audioStudio: Boolean = true,
        sleep: Boolean = true,
        pip: Boolean = true
    ) = AuroraPlayerCapabilities(
        hasMedia = hasMedia,
        hasAudioTracks = audio,
        hasSubtitleTracks = subtitles,
        hasVideoFormat = videoFormat,
        hasSmartTimeline = timeline,
        queueSize = queue,
        audioStudioAvailable = audioStudio,
        sleepTimerAvailable = sleep,
        pipAvailable = pip
    )

    @Test
    fun `locked controls hide every overlay element`() {
        val overlay = AuroraPlayerChromeModel.overlay(
            controlsVisible = true,
            controlsLocked = true,
            isFullscreen = true,
            sheetOpen = false,
            menuOpen = false,
            hasSmartTimeline = true
        )

        assertFalse(overlay.showTopBar)
        assertFalse(overlay.showTransport)
        assertFalse(overlay.showTimeline)
        assertFalse(overlay.showInfo)
    }

    @Test
    fun `open sheet hides chrome but keeps the tools entry`() {
        val overlay = AuroraPlayerChromeModel.overlay(
            controlsVisible = true,
            controlsLocked = false,
            isFullscreen = false,
            sheetOpen = true,
            menuOpen = false,
            hasSmartTimeline = true
        )

        assertFalse(overlay.showTopBar)
        assertFalse(overlay.showTransport)
        assertFalse(overlay.showInfo)
        assertTrue(overlay.showTools)
    }

    @Test
    fun `timeline only appears when a real timeline exists`() {
        val without = AuroraPlayerChromeModel.overlay(
            controlsVisible = true,
            controlsLocked = false,
            isFullscreen = false,
            sheetOpen = false,
            menuOpen = false,
            hasSmartTimeline = false
        )
        val with = without.copy(showTimeline = true)

        assertFalse(without.showTimeline)
        assertTrue(with.showTimeline)
    }

    @Test
    fun `fullscreen hides the info card`() {
        val overlay = AuroraPlayerChromeModel.overlay(
            controlsVisible = true,
            controlsLocked = false,
            isFullscreen = true,
            sheetOpen = false,
            menuOpen = false,
            hasSmartTimeline = false
        )

        assertTrue(overlay.showTopBar)
        assertTrue(overlay.showTransport)
        assertFalse(overlay.showInfo)
    }

    @Test
    fun `tools are truthful about missing tracks and timeline`() {
        val tools = AuroraPlayerChromeModel.tools(
            capabilities(audio = false, subtitles = false, timeline = false, videoFormat = false)
        )

        assertFalse(tools.first { it.id == AuroraPlayerToolId.AUDIO }.enabled)
        assertTrue(tools.first { it.id == AuroraPlayerToolId.SUBTITLE }.enabled)
        assertFalse(tools.first { it.id == AuroraPlayerToolId.TIMELINE }.enabled)
        assertFalse(tools.first { it.id == AuroraPlayerToolId.TECHNICAL }.enabled)
        assertTrue(tools.first { it.id == AuroraPlayerToolId.TIMELINE }.hint.contains("رونویسی"))
    }

    @Test
    fun `no media disables playback tools`() {
        val tools = AuroraPlayerChromeModel.tools(capabilities(hasMedia = false))

        assertTrue(tools.filter { it.id in setOf(AuroraPlayerToolId.PLAYBACK, AuroraPlayerToolId.SUBTITLE) }.all { !it.enabled })
    }

    @Test
    fun `queue tool needs more than one item`() {
        val single = AuroraPlayerChromeModel.tools(capabilities(queue = 1))
        val multiple = AuroraPlayerChromeModel.tools(capabilities(queue = 4))

        assertFalse(single.first { it.id == AuroraPlayerToolId.QUEUE }.enabled)
        assertTrue(multiple.first { it.id == AuroraPlayerToolId.QUEUE }.enabled)
        assertTrue(multiple.first { it.id == AuroraPlayerToolId.QUEUE }.hint.contains("۴"))
    }

    @Test
    fun `transport summary includes queue position only for a real queue`() {
        val single = AuroraPlayerChromeModel.transport(10_000L, 60_000L, 0, 1)
        val queued = AuroraPlayerChromeModel.transport(10_000L, 60_000L, 1, 4)

        assertNull(single.queueLabel)
        assertEquals("۲ از ۴", queued.queueLabel)
        assertTrue(queued.clock.contains("0:10"))
    }

    @Test
    fun `pip needs media, fullscreen and permission`() {
        assertTrue(AuroraPlayerChromeModel.pipEnabled(pipAvailable = true, hasMedia = true, isFullscreen = true))
        assertFalse(AuroraPlayerChromeModel.pipEnabled(pipAvailable = false, hasMedia = true, isFullscreen = true))
        assertFalse(AuroraPlayerChromeModel.pipEnabled(pipAvailable = true, hasMedia = true, isFullscreen = false))
    }

    @Test
    fun `subtitle tool signposts the offline persian flow only when a subtitle is missing`() {
        val noTracks = AuroraPlayerChromeModel.tools(
            AuroraPlayerCapabilities(
                hasMedia = true,
                hasAudioTracks = true,
                hasSubtitleTracks = false,
                hasVideoFormat = true,
                hasSmartTimeline = false,
                queueSize = 1,
                audioStudioAvailable = false,
                sleepTimerAvailable = true,
                pipAvailable = true
            )
        ).first { it.id == AuroraPlayerToolId.SUBTITLE }

        assertTrue(noTracks.hint.contains("فارسی"))
        assertTrue(noTracks.hint.contains("مدل"))
    }

    @Test
    fun `status pills only appear for facts that are true`() {
        assertTrue(AuroraPlayerChromeModel.statuses(false, false, 1).isEmpty())

        val statuses = AuroraPlayerChromeModel.statuses(
            hasSubtitle = true,
            hasTranscript = true,
            queueSize = 3,
            audioRouteLabel = "هدفون سیمی"
        )

        assertEquals(
            listOf(
                AuroraPlayerStatusId.SUBTITLES,
                AuroraPlayerStatusId.TRANSCRIPT,
                AuroraPlayerStatusId.QUEUE,
                AuroraPlayerStatusId.ROUTE
            ),
            statuses.map { it.id }
        )
        assertTrue(statuses.first { it.id == AuroraPlayerStatusId.QUEUE }.label.contains("۳"))
        assertEquals("هدفون سیمی", statuses.first { it.id == AuroraPlayerStatusId.ROUTE }.label)
    }

    @Test
    fun `a single item queue and no route add no pills`() {
        val statuses = AuroraPlayerChromeModel.statuses(
            hasSubtitle = false,
            hasTranscript = false,
            queueSize = 1,
            audioRouteLabel = null
        )

        assertTrue(statuses.isEmpty())
    }
}

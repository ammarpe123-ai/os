package com.path.player.ui.aurora2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EffortlessHomeModelTest {

    private fun snapshot(
        videos: Int = 0,
        history: Int = 0,
        scanning: Boolean = false,
        active: Boolean = false,
        complete: Boolean = false,
        tools: Boolean = true,
        onboarding: Boolean = false
    ) = EffortlessHomeSnapshot(
        videoCount = videos,
        historyCount = history,
        isScanning = scanning,
        hasActiveMedia = active,
        activeTitle = "فیلم",
        activeSubtitle = "پخش محلی",
        activeProgress = 0.4f,
        resumeTitle = "قسمت اول",
        resumeSubtitle = "ادامه از ۱۰:۰۰",
        resumeProgress = 0.25f,
        resumeIsComplete = complete,
        toolsVisible = tools,
        onboardingCompleted = onboarding
    )

    @Test
    fun `empty library offers open video as the single primary action`() {
        val plan = EffortlessHomeModel.plan(snapshot())

        assertEquals(AuroraHeroMode.EMPTY, plan.hero.mode)
        assertEquals(EffortlessActionId.OPEN_VIDEO, plan.primary.id)
        assertTrue(plan.showEmptyLibrary)
        assertTrue(plan.sections.isEmpty())
    }

    @Test
    fun `empty library next steps are real and never repeat the primary action`() {
        val plan = EffortlessHomeModel.plan(snapshot())

        assertEquals(
            listOf(EffortlessActionId.CHOOSE_FOLDER, EffortlessActionId.SCAN_DEVICE),
            plan.emptyActions.map { it.id }
        )
        assertTrue(plan.emptyActions.none { it.id == plan.primary.id })
    }

    @Test
    fun `open video stays reachable once the library has content`() {
        val plan = EffortlessHomeModel.plan(snapshot(videos = 8))

        assertEquals(EffortlessActionId.OPEN_VIDEO, plan.primary.id)
        assertTrue(plan.emptyActions.isEmpty())
    }

    @Test
    fun `resume wins over open video and keeps open video as a quiet action`() {
        val plan = EffortlessHomeModel.plan(snapshot(videos = 8, history = 3))

        assertEquals(AuroraHeroMode.RESUME, plan.hero.mode)
        assertEquals(EffortlessActionId.RESUME, plan.primary.id)
        assertTrue(plan.secondary.any { it.id == EffortlessActionId.OPEN_VIDEO })
    }

    @Test
    fun `active playback is the primary action and open video stays reachable`() {
        val plan = EffortlessHomeModel.plan(snapshot(videos = 4, history = 2, active = true))

        assertEquals(AuroraHeroMode.NOW_PLAYING, plan.hero.mode)
        assertEquals(EffortlessActionId.OPEN_PLAYER, plan.primary.id)
        assertTrue(plan.secondary.any { it.id == EffortlessActionId.OPEN_VIDEO })
    }

    @Test
    fun `completed history is offered as a rewatch`() {
        val plan = EffortlessHomeModel.plan(snapshot(history = 1, complete = true))

        assertEquals(AuroraHeroMode.RESUME, plan.hero.mode)
        assertEquals("تماشای دوباره", plan.primary.label)
    }

    @Test
    fun `sections appear only for real data and never include statistics`() {
        val empty = EffortlessHomeModel.plan(snapshot())
        val full = EffortlessHomeModel.plan(snapshot(videos = 2, history = 1))

        assertTrue(empty.sections.isEmpty())
        assertEquals(
            listOf(EffortlessSectionId.CONTINUE, EffortlessSectionId.RECENT),
            full.sections.map { it.id }
        )
        assertTrue(full.sections.all { it.count > 0 })
    }

    @Test
    fun `simple mode hides the tools entry point`() {
        val simple = EffortlessHomeModel.plan(snapshot(videos = 3, tools = false))

        assertTrue(simple.secondary.none { it.id == EffortlessActionId.TOOLS })
        assertTrue(simple.secondary.any { it.id == EffortlessActionId.LIBRARY })
    }

    @Test
    fun `onboarding follows the persisted completion flag`() {
        assertTrue(EffortlessHomeModel.plan(snapshot(onboarding = false)).showOnboarding)
        assertFalse(EffortlessHomeModel.plan(snapshot(onboarding = true)).showOnboarding)
    }

    @Test
    fun `scanning is reported as busy instead of an empty library`() {
        val plan = EffortlessHomeModel.plan(snapshot(scanning = true))

        assertTrue(plan.isBusy)
        assertFalse(plan.showEmptyLibrary)
        assertTrue(plan.emptyActions.isEmpty())
    }

    @Test
    fun `continue row excludes the hero item and duplicates`() {
        val row = EffortlessHomeModel.continueRow(
            historyUris = listOf("hero", "a", "a", "b", "c"),
            heroUri = "hero",
            limit = 3
        )

        assertEquals(listOf("a", "b", "c"), row)
    }

    @Test
    fun `continue row keeps every entry when there is no hero`() {
        assertEquals(listOf("a", "b"), EffortlessHomeModel.continueRow(listOf("a", "b"), null))
    }

    @Test
    fun `continue row respects a non-positive limit`() {
        assertTrue(EffortlessHomeModel.continueRow(listOf("a"), null, limit = 0).isEmpty())
    }
}

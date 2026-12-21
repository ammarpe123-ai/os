package com.path.player.feature.onboarding

import com.path.player.designsystem.OsPreferenceStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePreferenceStore : OsPreferenceStore {
    val strings = mutableMapOf<String, String>()
    val booleans = mutableMapOf<String, Boolean>()

    override fun getString(key: String, defaultValue: String?): String? = strings[key] ?: defaultValue
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue
    override fun putString(key: String, value: String) {
        strings[key] = value
    }

    override fun putBoolean(key: String, value: Boolean) {
        booleans[key] = value
    }
}

class OnboardingModelTest {
    @Test
    fun `new install has not completed onboarding`() {
        val store = OnboardingStore(FakePreferenceStore())
        assertFalse(store.isCompleted())
        assertEquals(0, store.completedVersion())
    }

    @Test
    fun `marking completed persists the current version`() {
        val preferences = FakePreferenceStore()
        val store = OnboardingStore(preferences)

        store.markCompleted()

        assertTrue(store.isCompleted())
        assertEquals(OnboardingModel.VERSION.toString(), preferences.strings[OnboardingStore.KEY_COMPLETED_VERSION])
    }

    @Test
    fun `reset makes onboarding available again`() {
        val store = OnboardingStore(FakePreferenceStore())
        store.markCompleted()
        store.reset()

        assertFalse(store.isCompleted())
    }

    @Test
    fun `onboarding exposes distinct, non-empty steps`() {
        assertTrue(OnboardingModel.steps.isNotEmpty())
        assertEquals(OnboardingModel.steps.size, OnboardingModel.steps.map { it.id }.toSet().size)
        assertTrue(OnboardingModel.steps.all { it.title.isNotBlank() && it.body.isNotBlank() })
    }

    @Test
    fun `home plan offers one real primary action and a skip-safe secondary`() {
        val plan = OnboardingModel.homePlan

        assertTrue(plan.title.isNotBlank())
        assertTrue(plan.body.isNotBlank())
        assertTrue(plan.primaryLabel.contains("ویدیو"))
        assertTrue(plan.secondaryLabel.contains("پوشه"))
        assertTrue(plan.privacyNote.isNotBlank())
    }
}

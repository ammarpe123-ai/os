package com.path.player.feature.onboarding

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.path.player.designsystem.SharedPreferencesOsPreferenceStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingStoreInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun setUp() {
        preferences().edit().clear().commit()
    }

    @After
    fun tearDown() {
        preferences().edit().clear().commit()
    }

    private fun preferences() = context.getSharedPreferences(
        OnboardingStore.PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    private fun store() = OnboardingStore(SharedPreferencesOsPreferenceStore(preferences()))

    @Test
    fun completionSurvivesStoreRecreationAndCanBeReset() {
        assertFalse(store().isCompleted())
        store().markCompleted()
        assertTrue(store().isCompleted())
        assertEquals(OnboardingModel.VERSION, store().completedVersion())

        store().reset()
        assertEquals(0, store().completedVersion())
        assertFalse(store().isCompleted())
    }
}

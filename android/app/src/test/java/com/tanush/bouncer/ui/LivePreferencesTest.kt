package com.tanush.bouncer.ui

import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.utils.HapticsPreference
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reduced motion and haptics follow the saved settings as they change, not only at start-up.
 *
 * Both used to be read once, so switching either in More did nothing until a restart.
 */
class LivePreferencesTest {

    @After
    fun reset() {
        BouncerMotion.applyReducedMotionPreference(false)
        HapticsPreference.update(true)
    }

    @Test
    fun `each saved value is applied as soon as it arrives`() = runTest {
        val motionAfterEach = mutableListOf<Boolean>()
        val hapticsAfterEach = mutableListOf<Boolean>()

        observeMotionAndHaptics(
            reducedMotion = flow {
                emit(true)
                motionAfterEach += BouncerMotion.reducedMotionEnabled
                emit(false)
                motionAfterEach += BouncerMotion.reducedMotionEnabled
            },
            haptics = flow {
                emit(false)
                hapticsAfterEach += HapticsPreference.enabled
                emit(true)
                hapticsAfterEach += HapticsPreference.enabled
            },
        )

        assertEquals(listOf(true, false), motionAfterEach)
        assertEquals(listOf(false, true), hapticsAfterEach)
    }

    @Test
    fun `the latest value is the one left in force`() = runTest {
        observeMotionAndHaptics(reducedMotion = flowOf(false, true), haptics = flowOf(true, false))

        assertTrue(BouncerMotion.reducedMotionEnabled)
        assertFalse(HapticsPreference.enabled)
    }
}

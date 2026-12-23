package com.tanush.bouncer.utils

import android.view.View
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Test

/** [HapticFeedback] goes quiet the moment the setting is switched off, whatever the caller read. */
class HapticsPreferenceTest {

    @After
    fun reset() {
        HapticsPreference.update(true)
    }

    @Test
    fun `no vibration while haptics are off`() {
        val view = mockk<View>(relaxed = true)
        HapticsPreference.update(false)

        HapticFeedback(view).click()
        HapticFeedback(view).longPress()
        HapticFeedback(view).event(HapticEvent.Wicket)

        verify(exactly = 0) { view.performHapticFeedback(any<Int>()) }
    }

    @Test
    fun `vibrations resume when haptics are switched back on`() {
        val view = mockk<View>()
        every { view.performHapticFeedback(any<Int>()) } returns true
        HapticsPreference.update(false)
        HapticsPreference.update(true)

        HapticFeedback(view).click()

        verify(exactly = 1) { view.performHapticFeedback(any<Int>()) }
    }
}

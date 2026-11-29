package com.tanush.bouncer.utils

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import io.sentry.Sentry

class HapticFeedback(private val view: View) {
    fun click() {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        } catch (e: Exception) {
            // A haptic is decoration: the tap it accompanies must still happen.
            Sentry.captureException(e)
        }
    }
    
    fun longPress() {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        } catch (e: Exception) {
            // A haptic is decoration: the tap it accompanies must still happen.
            Sentry.captureException(e)
        }
    }
    
    fun success() {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        } catch (e: Exception) {
            // A haptic is decoration: the tap it accompanies must still happen.
            Sentry.captureException(e)
        }
    }
    
    fun error() {
        try {
            view.performHapticFeedback(HapticFeedbackConstants.REJECT)
        } catch (e: Exception) {
            // A haptic is decoration: the tap it accompanies must still happen.
            Sentry.captureException(e)
        }
    }

    /** Confirm-style haptic when a toggle turns on, plain click when it turns off. */
    fun toggle(turningOn: Boolean) {
        if (turningOn) success() else click()
    }

    /**
     * A live moment, felt in proportion: a four is a tick, a six a confirm, a wicket the heavy
     * long-press, a result a confirm. CONFIRM is API 30+, so older devices get a plain click.
     */
    fun event(kind: HapticEvent) {
        val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        val constant = when (kind) {
            HapticEvent.Four -> HapticFeedbackConstants.CLOCK_TICK
            HapticEvent.Six, HapticEvent.Result -> confirm
            HapticEvent.Wicket -> HapticFeedbackConstants.LONG_PRESS
        }
        try {
            view.performHapticFeedback(constant)
        } catch (e: Exception) {
            // A haptic is decoration: the update it accompanies must still show.
            Sentry.captureException(e)
        }
    }
}

enum class HapticEvent { Four, Six, Wicket, Result }

@Composable
fun rememberHapticFeedback(): HapticFeedback {
    val view = LocalView.current
    return remember(view) { HapticFeedback(view) }
}

package com.tanush.bouncer.ui.accessibility

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.sentry.Sentry

/**
 * Motion preferences: the system's animator-duration scale, read by the theme's motion scale.
 *
 * This file used to hold a whole accessibility layer (large touch targets, simplified navigation,
 * switch control, voice commands, haptic patterns, colour-blind and high-contrast modes in
 * VisualAccessibility.kt) that nothing ever switched on: `AccessibilityPreferencesProvider` had no
 * caller, so every consumer read the defaults. It was deleted rather than left to suggest the app
 * has those modes. What remains is what the app actually reads.
 */

// ==========================================
// Accessibility Preferences
// ==========================================

/**
 * In-app motion preferences on top of the system's. Nothing provides a value yet, so
 * [LocalAccessibilityPreferences] answers these defaults and `BouncerMotionScale` follows the
 * system scale alone.
 */
data class AccessibilityPreferences(
    val reducedMotionEnabled: Boolean = false,
    val animationScale: Float = 1.0f,
)

/**
 * Local composition for accessibility preferences
 */
val LocalAccessibilityPreferences = compositionLocalOf { AccessibilityPreferences() }

// ==========================================
// Reduced Motion Detection
// ==========================================

/**
 * Reduced motion detector for respecting system preferences
 */
object ReducedMotionDetector {
    
    /**
     * Check if user has enabled reduced motion in system settings
     */
    fun isReducedMotionEnabled(context: Context): Boolean {
        try {
            return try {
                val animatorDurationScale = Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
                )
                animatorDurationScale == 0f
            } catch (e: Exception) {
                false
            }
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
    
    /**
     * Get the animation duration scale from system settings
     */
    fun getAnimationScale(context: Context): Float {
        try {
            return try {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
                )
            } catch (e: Exception) {
                1.0f
            }
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }
}

/**
 * Composable to observe reduced motion preference
 */
@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember { ReducedMotionDetector.isReducedMotionEnabled(context) }
}

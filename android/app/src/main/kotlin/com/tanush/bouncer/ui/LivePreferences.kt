package com.tanush.bouncer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.utils.HapticsPreference
import com.tanush.bouncer.utils.PreferencesHelper
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Keeps [BouncerMotion] and [HapticsPreference] in step with the saved settings for as long as the
 * app is composed.
 *
 * Both used to be read once. Reduced motion was applied in a `LaunchedEffect(Unit)` at start-up and
 * haptics were read inside `remember {}` at each call site, so flipping either switch in More did
 * nothing until the app was killed, which fails exactly the people reduced motion is for.
 */
@Composable
internal fun MotionAndHapticsPreferences() {
    val context = LocalContext.current
    LaunchedEffect(context) {
        observeMotionAndHaptics(
            reducedMotion = PreferencesHelper.flowOfBoolean(context, PreferencesHelper.KEY_REDUCED_MOTION, false),
            haptics = PreferencesHelper.flowOfBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true),
        )
    }
}

/** Applies every value of each flow as it arrives. Returns only when both flows complete. */
internal suspend fun observeMotionAndHaptics(reducedMotion: Flow<Boolean>, haptics: Flow<Boolean>) {
    coroutineScope {
        launch { reducedMotion.collect { BouncerMotion.applyReducedMotionPreference(it) } }
        launch { haptics.collect { HapticsPreference.update(it) } }
    }
}

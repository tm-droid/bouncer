package com.tanush.bouncer.ui.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController

/**
 * The back arrow of a page a match can open: a series, a team, a player. Through the dispatcher, not
 * popBackStack: backing out of it returns to that match, and the arrow must take the same path as the
 * system back.
 */
@Composable
internal fun rememberBack(navController: NavHostController): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher, navController) {
        { if (dispatcher != null) dispatcher.onBackPressed() else navController.popBackStack() }
    }
}

/**
 * Navigate to a primary tab, clearing the back stack to avoid deep stacking.
 */
fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        // Home is under every tab. Not the graph's start: for the whole first session that is Onboarding,
        // which has already been popped, so the tabs piled up on each other.
        popUpTo(BouncerScreen.Home.route) {
            saveState = true
        }
        // Avoid multiple copies of the same destination
        launchSingleTop = true
        // Restore state when re-selecting a previously selected tab. Never Home's: what was opened on top
        // of it is saved by the pop above under Home's own id, so restoring put the same page straight
        // back, and a series opened from a match left the Home tab doing nothing.
        restoreState = route != BouncerScreen.Home.route
    }
}

/**
 * Navigate forward to a detail screen, adding to back stack.
 */
fun NavHostController.navigateForward(route: String) {
    navigate(route) {
        launchSingleTop = true
    }
}

/**
 * Navigate to a screen and clear everything above it in the back stack.
 */
fun NavHostController.navigateAndClearStack(route: String) {
    navigate(route) {
        popUpTo(0) {
            inclusive = true
        }
        launchSingleTop = true
    }
}

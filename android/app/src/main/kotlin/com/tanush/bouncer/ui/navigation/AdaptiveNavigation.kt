package com.tanush.bouncer.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.tanush.bouncer.ui.components.v2.BottomNavBarV2
import com.tanush.bouncer.ui.components.v2.NavigationRailV2
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Where the primary tabs live: a bottom bar on a phone held upright, a navigation rail on anything
 * wider (a phone in landscape, a foldable opened, a tablet).
 *
 * The app had no window-size handling at all, so a 12-inch tablet got the phone's bottom bar
 * stretched edge to edge, and a phone in landscape gave a fifth of its short height to the bar.
 */
enum class AppNavigationLayout { BottomBar, Rail }

/** The Material 3 rule: compact width keeps the bar, medium and expanded take the rail. */
internal fun navigationLayoutFor(widthSizeClass: WindowWidthSizeClass): AppNavigationLayout =
    if (widthSizeClass == WindowWidthSizeClass.Compact) AppNavigationLayout.BottomBar else AppNavigationLayout.Rail

/**
 * The layout for the current window. Recomputed on every configuration change, which the activity
 * handles itself (rotation and resizing do not recreate it). Without an activity (a preview) it is
 * the phone layout.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
internal fun rememberAppNavigationLayout(): AppNavigationLayout {
    val activity = LocalContext.current.findActivity() ?: return AppNavigationLayout.BottomBar
    return navigationLayoutFor(calculateWindowSizeClass(activity).widthSizeClass)
}

/**
 * The app's frame: the primary tabs as a rail or a bar, around [content], which is handed the
 * modifier that keeps it clear of them.
 *
 * One tree for both layouts, with [content] at the same place in it: switching between bar and rail
 * (a rotation, a fold opening) must not dispose the NavHost and the screens it holds.
 */
@Composable
internal fun AdaptiveNavigationFrame(
    showNavigation: Boolean,
    litRoute: String,
    onTabSelected: (String) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val layout = rememberAppNavigationLayout()
    val showBar = showNavigation && layout == AppNavigationLayout.BottomBar
    val showRail = showNavigation && layout == AppNavigationLayout.Rail
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(BouncerThemeV2.colors.background)
    ) {
        if (showRail) NavigationRailV2(currentRoute = litRoute, onTabSelected = onTabSelected)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            content(
                Modifier
                    .fillMaxSize()
                    .then(
                        when {
                            showBar -> Modifier.padding(bottom = BOTTOM_BAR_CLEARANCE)
                            // No bar to clear, but the gesture area, or the button bar on the end
                            // edge in landscape, still has to be.
                            showRail -> Modifier.windowInsetsPadding(
                                WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.End)
                            )
                            else -> Modifier
                        }
                    )
            )
            if (showBar) {
                BottomNavBarV2(
                    currentRoute = litRoute,
                    onTabSelected = onTabSelected,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/** What the content leaves below itself for the bottom bar (unchanged from before the rail). */
private val BOTTOM_BAR_CLEARANCE = 80.dp

/**
 * The widest a main list grows: the Material 3 expanded-width breakpoint. Past it, a row's single
 * line of text runs so far that the eye loses its place, so the list stops and centres instead.
 */
internal val MaxListContentWidth = 840.dp

/** Centres [content] and stops it growing past [MaxListContentWidth]. Below that it changes nothing. */
@Composable
internal fun ListWidthCap(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = MaxListContentWidth).fillMaxSize()) {
            content()
        }
    }
}

/** A primary tab: the tab transitions, and its list held to [MaxListContentWidth] on a wide window. */
internal fun NavGraphBuilder.tabDestination(route: String, content: @Composable () -> Unit) {
    composable(
        route,
        enterTransition = { BouncerMotion.Transitions.tabEnter() },
        exitTransition = { BouncerMotion.Transitions.tabExit() },
        popEnterTransition = { BouncerMotion.Transitions.tabEnter() },
        popExitTransition = { BouncerMotion.Transitions.tabExit() },
    ) {
        ListWidthCap(content)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

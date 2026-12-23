package com.tanush.bouncer.ui.components.v2

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Material 3 primary navigation — 4 tabs (Home, Series, News, More), as a bottom bar on a compact
 * window ([BottomNavBarV2]) and as a rail on a wider one ([NavigationRailV2]).
 *
 * There is no Matches tab: Home lists every match (All/Live/Upcoming/Recent), and its "All matches"
 * link opens the full list as a pushed screen.
 */

data class BottomNavItemV2(
    val route: String,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val bottomNavItemsV2 = listOf(
    BottomNavItemV2("home", R.string.nav_tab_home, Icons.Filled.Home, Icons.Outlined.Home),
    BottomNavItemV2("series", R.string.nav_tab_series, Icons.Filled.DateRange, Icons.Outlined.DateRange),
    BottomNavItemV2("news", R.string.nav_tab_news, Icons.Filled.Newspaper, Icons.Outlined.Newspaper),
    BottomNavItemV2("more", R.string.nav_tab_more, Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz),
)

@Composable
fun BottomNavBarV2(
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors

    NavigationBar(
        modifier = modifier,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        windowInsets = WindowInsets.navigationBars,
    ) {
        bottomNavItemsV2.forEach { item ->
            val isSelected = isTabActive(currentRoute, item.route)

            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(item.route) },
                // The label names the tab; an icon description repeating it made TalkBack read
                // every tab twice.
                icon = { Icon(if (isSelected) item.selectedIcon else item.unselectedIcon, contentDescription = null) },
                label = { Text(text = stringResource(item.labelRes)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.primaryText,
                    selectedTextColor = colors.primaryText,
                    unselectedIconColor = colors.textSecondary,
                    unselectedTextColor = colors.textSecondary,
                    // No pill behind the selected item: gold ink and the filled icon already mark it.
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}

/**
 * The same four tabs as [BottomNavBarV2], down the start edge of a medium or expanded window.
 * Same colours and the same selection rule, so a tab lit in one is lit in the other.
 */
@Composable
fun NavigationRailV2(
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors

    NavigationRail(
        modifier = modifier,
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        // The cutout is on the start edge in landscape, and the rail is what sits against it.
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
    ) {
        bottomNavItemsV2.forEach { item ->
            val isSelected = isTabActive(currentRoute, item.route)
            NavigationRailItem(
                selected = isSelected,
                onClick = { onTabSelected(item.route) },
                icon = { Icon(if (isSelected) item.selectedIcon else item.unselectedIcon, contentDescription = null) },
                label = { Text(text = stringResource(item.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.primaryText,
                    selectedTextColor = colors.primaryText,
                    unselectedIconColor = colors.textSecondary,
                    unselectedTextColor = colors.textSecondary,
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}

private val MORE_CHILD_ROUTES = setOf(
    "favourites", "about", "devtools",
)

// Child routes that keep a tab highlighted. Home owns match detail and the full match list it links
// to; Series owns series detail.
private val TAB_CHILDREN: Map<String, (String) -> Boolean> = mapOf(
    "home" to { route -> route.startsWith("match/") },
    "series" to { route -> route.startsWith("series/") },
    "news" to { route -> route.startsWith("news/") },
    "more" to { route -> route in MORE_CHILD_ROUTES },
)

private fun isTabActive(currentRoute: String?, tabRoute: String): Boolean = when (currentRoute) {
    null -> tabRoute == "home"
    tabRoute -> true
    else -> TAB_CHILDREN[tabRoute]?.invoke(currentRoute) == true
}

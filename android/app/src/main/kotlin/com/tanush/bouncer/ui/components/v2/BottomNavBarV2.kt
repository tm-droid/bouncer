package com.tanush.bouncer.ui.components.v2

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Menu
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    BottomNavItemV2("home", R.string.nav_tab_home, CricketBallIcon, CricketBallIcon),
    BottomNavItemV2("series", R.string.nav_tab_series, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
    BottomNavItemV2("news", R.string.nav_tab_news, Icons.Filled.Newspaper, Icons.Outlined.Newspaper),
    BottomNavItemV2("more", R.string.nav_tab_more, Icons.Filled.Menu, Icons.Outlined.Menu),
)

@Composable
fun BottomNavBarV2(
    currentRoute: String?,
    onTabSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val gestures = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    NavigationBar(
        modifier = modifier
            .height(bottomBarHeight() + gestures)
            .drawWithContent {
                drawContent()
                drawRect(colors.hairline, size = Size(size.width, 1.dp.toPx()))
            },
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
                label = { TabLabel(item, isSelected) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.batting,
                    selectedTextColor = colors.primaryText,
                    unselectedIconColor = colors.textSecondary,
                    unselectedTextColor = colors.textSecondary,
                    // No pill behind the selected item: the gold icon and the weight of its name already mark it.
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
                label = { TabLabel(item, isSelected) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.batting,
                    selectedTextColor = colors.primaryText,
                    unselectedIconColor = colors.textSecondary,
                    unselectedTextColor = colors.textSecondary,
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}

/** The tab's name. A quarter of the screen has no room for it at the largest text sizes, so it stops growing. */
@Composable
private fun TabLabel(item: BottomNavItemV2, selected: Boolean) {
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(LARGEST_LABEL_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        Text(
            text = stringResource(item.labelRes),
            style = BouncerThemeV2.typography.labelMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * The bar without the gesture area under it. Material's 80dp is room for a pill this bar does not draw;
 * large text gets that room back.
 */
@Composable
internal fun bottomBarHeight(): Dp = if (LocalDensity.current.fontScale <= COMPACT_FONT_SCALE) 66.dp else 84.dp

private const val COMPACT_FONT_SCALE = 1.15f
private const val LARGEST_LABEL_SCALE = 1.5f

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

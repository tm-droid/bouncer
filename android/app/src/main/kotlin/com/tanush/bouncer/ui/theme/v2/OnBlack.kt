package com.tanush.bouncer.ui.theme.v2

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.tanush.bouncer.ui.theme.LocalBouncerColors
import com.tanush.bouncer.ui.theme.LocalColorHierarchy
import com.tanush.bouncer.ui.theme.colorHierarchyFor
import com.tanush.bouncer.ui.theme.legacyColorsFor

/**
 * [content] in the [BlackColors] palette, whichever mode the app is in. The caller draws the black itself
 * (`BouncerThemeV2.colors.surface` inside), because only it knows the shape. Crests, bars and scores read
 * the palette as they always do, so nothing drawn here needs an "on black" version.
 */
@Composable
fun OnBlack(content: @Composable () -> Unit) {
    val black = if (BouncerThemeV2.isDark) CharcoalColors else BlackColors
    CompositionLocalProvider(
        LocalBouncerColorsV2 provides black,
        LocalBouncerColors provides legacyColorsFor(isDark = true),
        LocalColorHierarchy provides BlackHierarchy,
        LocalContentColor provides black.onSurface,
    ) {
        MaterialTheme(
            colorScheme = BlackScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}

/** While on screen, the clock and battery above a black header are white, in light mode too. */
@Composable
fun WhiteStatusBarIcons() {
    DisposableEffect(Unit) {
        BlackHeaders.shown++
        onDispose { BlackHeaders.shown-- }
    }
}

/** [WhiteStatusBarIcons] for a page that is black to its foot: the navigation bar's icons are white as well. */
@Composable
fun WhiteSystemBarIcons() {
    WhiteStatusBarIcons()
    DisposableEffect(Unit) {
        BlackHeaders.wholePages++
        onDispose { BlackHeaders.wholePages-- }
    }
}

/** How many black headers are under the status bar: two while one match screen slides over another. */
internal object BlackHeaders {
    var shown by mutableIntStateOf(0)
    var wholePages by mutableIntStateOf(0)
}

private val CharcoalColors =
    BlackColors.copy(background = DarkSurface, surface = DarkSurface, topBar = DarkSurface, hairline = DarkColors.hairline)
private val BlackScheme = materialDark(BlackColors)
private val BlackHierarchy = colorHierarchyFor(BlackColors)

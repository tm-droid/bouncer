package com.tanush.bouncer.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Team colour schemes and the composition local BouncerTheme provides them through.
// The rest of this file (TeamThemeProvider's Palette extraction, TimeBasedTheme, HighContrastMode,
// DynamicThemeWrapper, DynamicColors) was never called and was deleted.

/**
 * Team color scheme data class containing brand colors
 */
@Immutable
data class TeamColorScheme(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val surface: Color = BlackSurface,
    val onPrimary: Color = Color.White,
    val onSecondary: Color = Color.White,
    val onTertiary: Color = Color.White,
    val onSurface: Color = TextPrimaryDark
)

/**
 * Predefined team color schemes
 */
object LegacyTeamSchemes {
    val India = TeamColorScheme(
        primary = Color(0xFF138808),
        secondary = Color(0xFFFF9933),
        tertiary = Color(0xFF000080)
    )
    
    val Australia = TeamColorScheme(
        primary = Color(0xFFFFCD00),
        secondary = Color(0xFF006F3D),
        tertiary = Color.Black,
        onPrimary = Color.Black
    )
    
    val England = TeamColorScheme(
        primary = Color(0xFFCE1126),
        secondary = Color(0xFF00247D),
        tertiary = Color.White,
        onTertiary = Color.Black
    )
    
    val Pakistan = TeamColorScheme(
        primary = Color(0xFF01411C),
        secondary = Color(0xFFFFFFFF),
        tertiary = Color(0xFF00A651),
        onSecondary = Color.Black
    )
    
    val SouthAfrica = TeamColorScheme(
        primary = Color(0xFF007A4D),
        secondary = Color(0xFFFFB612),
        tertiary = Color(0xFFDE3831)
    )
    
    val NewZealand = TeamColorScheme(
        primary = Color(0xFF000000),
        secondary = Color(0xFFFFFFFF),
        tertiary = Color(0xFFC8102E),
        onSecondary = Color.Black
    )
    
    val WestIndies = TeamColorScheme(
        primary = Color(0xFF7B0031),
        secondary = Color(0xFFFFC72C),
        tertiary = Color(0xFF00A651)
    )
    
    val SriLanka = TeamColorScheme(
        primary = Color(0xFF264348),
        secondary = Color(0xFFFFBE00),
        tertiary = Color(0xFF8A1538)
    )
    
    val Bangladesh = TeamColorScheme(
        primary = Color(0xFF006A4E),
        secondary = Color(0xFFF42A41),
        tertiary = Color(0xFFFFFFFF),
        onTertiary = Color.Black
    )
    
    val Afghanistan = TeamColorScheme(
        primary = Color(0xFF000000),
        secondary = Color(0xFFD32011),
        tertiary = Color(0xFF007A36)
    )
    
    val Default = TeamColorScheme(
        primary = GoldDark,
        secondary = GoldPrimaryDark,
        tertiary = ChartCyan
    )
}

val LocalTeamColorScheme = staticCompositionLocalOf { LegacyTeamSchemes.Default }

package com.tanush.bouncer.ui.widgets

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.color.ColorProvider
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.TeamColorRegistry
import com.tanush.bouncer.ui.theme.v2.Ink
import androidx.glance.unit.ColorProvider as GlanceColorProvider

// The widget design tokens: palettes, Glance colour scheme, RemoteViews colours, type and sizes.
// The unused layouts, modifiers and style objects (Small/Medium/Large/ExtraLargeWidgetLayout,
// WidgetGlassmorphism, WidgetShadow, ResponsiveSizing...) used to live here; nothing drew them.

/**
 * Day/night pair. Glance resolves this against the *system* setting, not the in-app theme picker —
 * correct for a home-screen surface, which sits on the launcher rather than inside the app.
 */
private fun cp(light: Color, dark: Color): GlanceColorProvider = ColorProvider(day = light, night = dark)

object WidgetBrandPalette {
    val background = Color(0xFF0A0A0B)
    val surface = Color(0xFF18181A)
    val surfaceElevated = Color(0xFF2A2A2E)
    val surfaceHighest = Color(0xFF2A2A2E)
    val primary = Color(0xFFEDBB3A)
    val primaryDim = Color(0xFFA87400)
    val primaryContainer = Color(0xFF5C4C24)
    val textPrimary = Color(0xFFF5F5F6)
    val textSecondary = Color(0xFFB7B8BD)
    val textTertiary = Color(0xFFB7B8BD)
    val textOnPrimary = Color(0xFF17171A)
    val success = Color(0xFF4CC588)
    val error = Color(0xFFFF5C68)
    val warning = Color(0xFFF4B740)
    val live = Color(0xFFFF5C68)
    val wicket = Color(0xFFD7152A)
    val six = Color(0xFFEDBB3A)
    val four = Color(0xFF5C4C24)
    val dotBall = Color(0xFF2A2A2E)
    val border = Color(0x1FFFFFFF)
    val borderAccent = border
    val actionChip = Color(0xFF2A2A2E)
    val liveBadgeBackground = Color(0xFF40181C)
    val progressTrack = Color(0xFF2A2A2E)
}

/**
 * Light counterpart of [WidgetBrandPalette]. Widgets used to be fixed-dark: every colour went
 * through `cp(c)`, which hands the same value to day and night, so a charcoal card with near-white
 * text sat on a light wallpaper.
 *
 * Golds here are the ink-safe family (#8A6516), not the #EDBB3A fill gold — that measures 1.74:1 on
 * white. Mirrors res/values/colors.xml, which backs the RemoteViews widget for the same reason.
 */
object WidgetLightPalette {
    val background = Color(0xFFEFF0F2)
    val surface = Color(0xFFFFFFFF)
    val surfaceElevated = Color(0xFFEDEEF1)
    val surfaceHighest = Color(0xFFE6E7EA)
    val primary = Color(0xFF8A6516)
    val primaryDim = Color(0xFF6B4E11)
    val primaryContainer = Color(0xFFF9EAC1)
    val textPrimary = Color(0xFF17171A)
    val textSecondary = Color(0xFF63656D)
    val textTertiary = Color(0xFF63656D)
    val textOnPrimary = Color(0xFFFFFFFF)
    val success = Color(0xFF12753F)
    val error = Color(0xFFD7152A)
    val warning = Color(0xFFB45309)
    val live = Color(0xFFD7152A)
    val wicket = Color(0xFFD7152A)
    val six = Color(0xFFEDBB3A)
    val four = Color(0xFFF9E9C0)
    val dotBall = Color(0xFFEDEEF1)
    val border = Color(0x1417171A)
    val borderAccent = border
    val actionChip = Color(0xFFEDEEF1)
    val liveBadgeBackground = Color(0xFFFBE3E5)
    val progressTrack = Color(0xFFE6E7EA)
}

object WidgetColorScheme {
    /** Text on [six], which is the same gold in both modes. */
    val inkOnGold = ColorProvider(Ink, Ink)

    /** Text on [live], a deep red by day and a light one at night. */
    val inkOnLive = cp(Color.White, Ink)
    val background = cp(WidgetLightPalette.background, WidgetBrandPalette.background)
    val surface = cp(WidgetLightPalette.surface, WidgetBrandPalette.surface)
    val surfaceElevated = cp(WidgetLightPalette.surfaceElevated, WidgetBrandPalette.surfaceElevated)
    val surfaceHighest = cp(WidgetLightPalette.surfaceHighest, WidgetBrandPalette.surfaceHighest)
    val primary = cp(WidgetLightPalette.primary, WidgetBrandPalette.primary)
    val primaryDim = cp(WidgetLightPalette.primaryDim, WidgetBrandPalette.primaryDim)
    val primaryContainer = cp(WidgetLightPalette.primaryContainer, WidgetBrandPalette.primaryContainer)
    val textPrimary = cp(WidgetLightPalette.textPrimary, WidgetBrandPalette.textPrimary)
    val textSecondary = cp(WidgetLightPalette.textSecondary, WidgetBrandPalette.textSecondary)
    val textTertiary = cp(WidgetLightPalette.textTertiary, WidgetBrandPalette.textTertiary)
    val textOnPrimary = cp(WidgetLightPalette.textOnPrimary, WidgetBrandPalette.textOnPrimary)
    val success = cp(WidgetLightPalette.success, WidgetBrandPalette.success)
    val error = cp(WidgetLightPalette.error, WidgetBrandPalette.error)
    val warning = cp(WidgetLightPalette.warning, WidgetBrandPalette.warning)
    val live = cp(WidgetLightPalette.live, WidgetBrandPalette.live)
    val wicket = cp(WidgetLightPalette.wicket, WidgetBrandPalette.wicket)
    val six = cp(WidgetLightPalette.six, WidgetBrandPalette.six)
    val four = cp(WidgetLightPalette.four, WidgetBrandPalette.four)
    val dotBall = cp(WidgetLightPalette.dotBall, WidgetBrandPalette.dotBall)
    val border = cp(WidgetLightPalette.border, WidgetBrandPalette.border)
    val borderAccent = cp(WidgetLightPalette.borderAccent, WidgetBrandPalette.borderAccent)
}

/**
 * RemoteViews colours, resolved from resources against [context].
 *
 * These cannot be a `ColorProvider`: `RemoteViews.setTextColor` takes a plain ARGB int, so the
 * day/night choice has to be made when the views are built. Reading through `R.color.*` lets the
 * resource system make it — `values-night/colors.xml` carries the dark set — which is why this is a
 * per-Context instance rather than the singleton of constants it used to be. A singleton would also
 * have cached the wrong mode across a theme change.
 */
class WidgetRemoteViewsColors private constructor(ctx: Context) {
    val background = ContextCompat.getColor(ctx, R.color.black_background)
    val surface = ContextCompat.getColor(ctx, R.color.card_surface)
    val surfaceElevated = ContextCompat.getColor(ctx, R.color.card_surface_light)
    val primary = ContextCompat.getColor(ctx, R.color.shiny_gold_deep)
    val primaryDim = ContextCompat.getColor(ctx, R.color.shiny_gold_dark)
    val primaryLight = ContextCompat.getColor(ctx, R.color.shiny_gold_light)
    val primaryContainer = ContextCompat.getColor(ctx, R.color.widget_gold_container)
    val textPrimary = ContextCompat.getColor(ctx, R.color.text_primary)
    val textSecondary = ContextCompat.getColor(ctx, R.color.text_secondary)
    val textTertiary = ContextCompat.getColor(ctx, R.color.text_tertiary)
    val textOnPrimary = ContextCompat.getColor(ctx, R.color.widget_text_on_primary)
    val success = ContextCompat.getColor(ctx, R.color.success_green)
    val error = ContextCompat.getColor(ctx, R.color.error_red)
    val warning = ContextCompat.getColor(ctx, R.color.warning_orange)
    val live = ContextCompat.getColor(ctx, R.color.widget_live)
    val wicket = ContextCompat.getColor(ctx, R.color.widget_ball_wicket)
    val six = ContextCompat.getColor(ctx, R.color.widget_ball_six)
    val four = ContextCompat.getColor(ctx, R.color.widget_ball_four)
    val dotBall = ContextCompat.getColor(ctx, R.color.widget_dot_ball)
    val inkOnGold = ContextCompat.getColor(ctx, R.color.widget_ink_on_gold)
    val inkOnRed = ContextCompat.getColor(ctx, R.color.widget_ink_on_red)
    val progressTrack = ContextCompat.getColor(ctx, R.color.widget_probability_track)

    companion object {
        fun of(context: Context): WidgetRemoteViewsColors = WidgetRemoteViewsColors(context)
    }
}


object WidgetTypography {
    private fun style(weight: FontWeight, size: TextUnit, color: GlanceColorProvider) =
        TextStyle(fontWeight = weight, fontSize = size, color = color)

    val displayLarge = style(FontWeight.Bold, 32.sp, WidgetColorScheme.textPrimary)
    val displayMedium = style(FontWeight.Bold, 28.sp, WidgetColorScheme.textPrimary)
    val displaySmall = style(FontWeight.Bold, 24.sp, WidgetColorScheme.textPrimary)
    val headlineLarge = style(FontWeight.Bold, 20.sp, WidgetColorScheme.textPrimary)
    val headlineMedium = style(FontWeight.Medium, 18.sp, WidgetColorScheme.textPrimary)
    val headlineSmall = style(FontWeight.Medium, 16.sp, WidgetColorScheme.textPrimary)
    val titleLarge = style(FontWeight.Medium, 16.sp, WidgetColorScheme.textPrimary)
    val titleMedium = style(FontWeight.Medium, 14.sp, WidgetColorScheme.textPrimary)
    val titleSmall = style(FontWeight.Medium, 12.sp, WidgetColorScheme.textPrimary)
    val bodyLarge = style(FontWeight.Normal, 14.sp, WidgetColorScheme.textSecondary)
    val bodyMedium = style(FontWeight.Normal, 13.sp, WidgetColorScheme.textSecondary)
    val bodySmall = style(FontWeight.Normal, 12.sp, WidgetColorScheme.textSecondary)
    val labelLarge = style(FontWeight.Medium, 12.sp, WidgetColorScheme.textTertiary)
    val labelMedium = style(FontWeight.Medium, 11.sp, WidgetColorScheme.textTertiary)
    val labelSmall = style(FontWeight.Medium, 10.sp, WidgetColorScheme.textTertiary)
    val scoreLarge = style(FontWeight.Bold, 28.sp, WidgetColorScheme.textPrimary)
    val scoreMedium = style(FontWeight.Bold, 22.sp, WidgetColorScheme.textPrimary)
    val scoreSmall = style(FontWeight.Bold, 18.sp, WidgetColorScheme.textPrimary)
    val teamName = style(FontWeight.Medium, 14.sp, WidgetColorScheme.textPrimary)
    val teamAcronym = style(FontWeight.Bold, 12.sp, WidgetColorScheme.textSecondary)
    val statusLive = style(FontWeight.Bold, 10.sp, WidgetColorScheme.live)
    val statusNormal = style(FontWeight.Normal, 11.sp, WidgetColorScheme.textTertiary)
    val winProbability = style(FontWeight.Bold, 16.sp, WidgetColorScheme.primary)
}

object WidgetTheme {
    val radiusSmall = 8.dp
    val radiusMedium = 12.dp
    val radiusLarge = 16.dp
    val radiusXLarge = 20.dp
    val radiusFull = 100.dp

    val spacingXSmall = 4.dp
    val spacingSmall = 8.dp
    val spacingMedium = 12.dp
    val spacingLarge = 16.dp
    val spacingXLarge = 20.dp
    val spacingXXLarge = 24.dp

    val paddingSmall = 8.dp
    val paddingMedium = 12.dp
    val paddingLarge = 16.dp

    val iconSizeSmall = 16.dp
    val iconSizeMedium = 20.dp
    val iconSizeLarge = 24.dp
    val iconSizeXLarge = 32.dp

    val teamLogoSmall = 24.dp
    val teamLogoMedium = 32.dp
    val teamLogoLarge = 40.dp
    val teamLogoXLarge = 48.dp

    val ballIndicatorSize = 22.dp

    val progressBarHeightSmall = 4.dp
    val progressBarHeightMedium = 6.dp
    val progressBarHeightLarge = 8.dp

    val smallWidgetMinWidth = 110.dp
    val smallWidgetMinHeight = 110.dp
    val mediumWidgetMinWidth = 180.dp
    val mediumWidgetMinHeight = 110.dp
    val largeWidgetMinWidth = 250.dp
    val largeWidgetMinHeight = 180.dp
}

/**
 * A team's name colour on a widget: its team ink on each of the two widget grounds when the registry
 * knows the side, the plain text colour otherwise. Day and night are resolved separately because a
 * Glance colour cannot be read at composition time — the launcher picks the mode.
 */
internal fun widgetTeamInk(teamName: String): GlanceColorProvider {
    if (!TeamColorRegistry.isKnown(teamName)) return WidgetColorScheme.textPrimary
    val day = TeamColorRegistry.Ground(WidgetLightPalette.background, WidgetLightPalette.surfaceElevated, WidgetLightPalette.textPrimary)
    val night = TeamColorRegistry.Ground(WidgetBrandPalette.background, WidgetBrandPalette.surfaceElevated, WidgetBrandPalette.textPrimary)
    return cp(TeamColorRegistry.forTeam(teamName, day).ink, TeamColorRegistry.forTeam(teamName, night).ink)
}

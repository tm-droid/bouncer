package com.tanush.bouncer.ui.theme.v2

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tanush.bouncer.ui.theme.BouncerFontFamily

/**
 * Bouncer V2 typography scale.
 * One face, [BouncerFontFamily], for words and scores alike, and one body size: 16sp, with 14sp for what
 * steps back. Smaller sizes made every screen look crowded and grey.
 *
 * Hierarchy is carried by size and weight, never by colour or by wrapping something in a box.
 *
 * Anything that re-renders with new digits in place — scores, overs, run rates, stats — must use
 * a [TABULAR] style. Proportional digits are different widths, so a live score that updates in
 * place reflows its whole row on each tick (a `1` narrowing to a `4` visibly shifts the overs and
 * the win-probability labels beside it). Tabular figures pin every digit to one advance width.
 */

/**
 * OpenType `tnum`: fixed-advance digits. Required on any numeral that updates in place.
 */
private const val TABULAR = "tnum"

private fun wordStyle(weight: FontWeight, size: Int, line: Int, tracking: Float = 0f) = TextStyle(
    fontFamily = BouncerFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

private fun numberStyle(weight: FontWeight, size: Int, line: Int, tracking: Float = 0f) =
    wordStyle(weight, size, line, tracking).copy(fontFeatureSettings = TABULAR)

@Immutable
data class BouncerTypographyV2(
    /** 38sp — the one figure a card is about */
    val displayLarge: TextStyle = numberStyle(FontWeight.ExtraBold, size = 38, line = 42, tracking = -0.8f),
    /** 28sp — a screen's own title */
    val displayMedium: TextStyle = wordStyle(FontWeight.ExtraBold, size = 28, line = 34, tracking = -0.4f),
    /** 28sp — the title of a tab's screen */
    val headlineLarge: TextStyle = wordStyle(FontWeight.ExtraBold, size = 28, line = 34, tracking = -0.4f),
    /** 22sp — a screen's one featured name or headline */
    val headlineMedium: TextStyle = wordStyle(FontWeight.ExtraBold, size = 22, line = 28, tracking = -0.2f),
    /** 20sp — a pushed screen's title */
    val titleLarge: TextStyle = wordStyle(FontWeight.ExtraBold, size = 20, line = 26, tracking = -0.2f),
    /** 18sp — a card's heading, whether a name or a sentence */
    val titleMedium: TextStyle = wordStyle(FontWeight.ExtraBold, size = 18, line = 24),
    /** 16sp — the name a row is about, a tab */
    val titleSmall: TextStyle = wordStyle(FontWeight.Bold, size = 16, line = 22),
    /** 16sp — paragraphs */
    val bodyLarge: TextStyle = wordStyle(FontWeight.Normal, size = 16, line = 23),
    /** 16sp — a row's words */
    val bodyMedium: TextStyle = wordStyle(FontWeight.Normal, size = 16, line = 22),
    /** 15sp — what supports a row's title: a time, a how-out, a caption */
    val bodySmall: TextStyle = wordStyle(FontWeight.Normal, size = 15, line = 21),
    /** 16sp — buttons */
    val labelLarge: TextStyle = wordStyle(FontWeight.Bold, size = 16, line = 22),
    /** 14sp — small labels */
    val labelMedium: TextStyle = wordStyle(FontWeight.Medium, size = 14, line = 19),
    /** 12sp — the smallest size there is: a team code, a chart's axis */
    val labelSmall: TextStyle = wordStyle(FontWeight.Medium, size = 12, line = 16),
    /** 14sp — kept for the few headings still set in it; never tracked, never capitals */
    val overline: TextStyle = wordStyle(FontWeight.Medium, size = 14, line = 19),
    /** 28sp, tight — the app's name on Home */
    val wordmark: TextStyle = wordStyle(FontWeight.ExtraBold, size = 28, line = 34, tracking = -0.4f),
    /** 56sp — the score being added to, on the match page and Home's leading match */
    val scoreHero: TextStyle = numberStyle(FontWeight.ExtraBold, size = 56, line = 58, tracking = -1.5f),
    /** 28sp — standalone figures */
    val scoreLarge: TextStyle = numberStyle(FontWeight.ExtraBold, size = 28, line = 34, tracking = -0.4f),
    /** 24sp — the score on the scrolled match header */
    val scoreMedium: TextStyle = numberStyle(FontWeight.ExtraBold, size = 24, line = 28, tracking = -0.5f),
    /** 18sp — a side's score or a batter's runs in a row */
    val scoreRow: TextStyle = numberStyle(FontWeight.ExtraBold, size = 18, line = 24),
    /** 16sp — stat figures, overs, run rates in tables and rows */
    val numeric: TextStyle = numberStyle(FontWeight.Medium, size = 16, line = 22),
    /** 14sp — overs beside a score, balls faced */
    val numericSmall: TextStyle = numberStyle(FontWeight.Normal, size = 14, line = 19),
)

/** Convert to Material 3 Typography for MaterialTheme interop */
fun BouncerTypographyV2.toMaterial3(): Typography = Typography(
    displayLarge = displayLarge,
    displayMedium = displayMedium,
    headlineLarge = headlineLarge,
    headlineMedium = headlineMedium,
    titleLarge = titleLarge,
    titleMedium = titleMedium,
    titleSmall = titleSmall,
    bodyLarge = bodyLarge,
    bodyMedium = bodyMedium,
    bodySmall = bodySmall,
    labelLarge = labelLarge,
    labelMedium = labelMedium,
    labelSmall = labelSmall,
)

val LocalBouncerTypographyV2 = staticCompositionLocalOf { BouncerTypographyV2() }

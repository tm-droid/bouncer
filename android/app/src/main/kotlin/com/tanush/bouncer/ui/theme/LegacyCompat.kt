package com.tanush.bouncer.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ============================================================================
// Backward-compatibility bridge
//
// The legacy Dimensions.kt / Shape.kt / Typography.kt files exposed these
// objects. They have been superseded by BouncerDimens, BouncerShapes, and
// BouncerTypography. Spacing and CornerRadius still have callers; the seven
// objects nothing used (BorderWidth, Elevation, CardSize, LetterSpacing,
// IconSize, CricketShapes, BouncerColorsCompat) were deleted.
// **Delete this file once all callers are updated.**
// ============================================================================

// ─── Spacing ────────────────────────────────────────────────────────────────

object Spacing {
    private val d = BouncerDimens
    val micro: Dp = d.xxs
    val xs: Dp = d.xs
    val sm: Dp = d.sm
    val md: Dp = d.md
    val lg: Dp = d.lg
    val xl: Dp = d.xl
    val xxl: Dp = d.xxl

    // Numbered aliases used by legacy code
    val space1: Dp = d.xs
    val space2: Dp = d.sm
    val space3: Dp = 12.dp
    val space4: Dp = d.md
    val space5: Dp = 20.dp
    val space6: Dp = d.lg
    val space8: Dp = d.xl

    val screenHorizontal: Dp = d.screenHorizontal
    val cardPadding: Dp = d.cardPadding
    val sectionGap: Dp = d.xl
}

// ─── CornerRadius ───────────────────────────────────────────────────────────

object CornerRadius {
    private val d = BouncerDimens
    val Zero: Dp = 0.dp
    val xs: Dp = d.xs
    val sm: Dp = d.sm
    val md: Dp = 12.dp
    val lg: Dp = d.md
    val xl: Dp = d.cardPadding
    val pill: Dp = d.heroTeamLogoSizeLarge
    val circular: Dp = d.heroTeamLogoSizeLarge
}

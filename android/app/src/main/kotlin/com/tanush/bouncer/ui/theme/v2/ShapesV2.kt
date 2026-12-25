package com.tanush.bouncer.ui.theme.v2

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/**
 * Bouncer V2 shape system — consistent rounded corners.
 */

@Immutable
data class BouncerShapesV2(
    /** 8dp — small chips */
    val extraSmall: RoundedCornerShape = RoundedCornerShape(8.dp),
    /** 12dp — buttons, text fields */
    val small: RoundedCornerShape = RoundedCornerShape(12.dp),
    /** 16dp — a panel inside a card, menus */
    val medium: RoundedCornerShape = RoundedCornerShape(16.dp),
    /** 22dp — cards */
    val large: RoundedCornerShape = RoundedCornerShape(22.dp),
    /** 28dp — bottom sheets, and the foot of the match header */
    val extraLarge: RoundedCornerShape = RoundedCornerShape(28.dp),
    /** 50% — fully circular (pills, FABs, avatars) */
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50),
)

/** Convert to Material 3 Shapes for MaterialTheme interop */
fun BouncerShapesV2.toMaterial3(): Shapes = Shapes(
    extraSmall = extraSmall,
    small = small,
    medium = medium,
    large = large,
    extraLarge = extraLarge,
)

val LocalBouncerShapesV2 = staticCompositionLocalOf { BouncerShapesV2() }

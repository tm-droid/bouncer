package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.contrastRatio
import com.tanush.bouncer.ui.theme.v2.BouncerColorsV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.Ink
import com.tanush.bouncer.ui.theme.v2.White

/**
 * One delivery, in Cricbuzz's own notation: gold for a six, a paler gold for a four, red for a wicket and
 * the same quiet grey for everything else. The feed, the header and Home all draw this one.
 *
 * The glyph is whole: `Wd3` is a wide worth three, and cut to `Wd` it states a different ball. A minimum
 * size, not a fixed one, so a long glyph grows sideways and large text is not clipped.
 */
@Composable
internal fun BallChip(glyph: String, modifier: Modifier = Modifier, size: Dp = BALL_CHIP) {
    val look = ballLook(ballGlyphKindOf(glyph), BouncerThemeV2.colors)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = size, minHeight = size)
            .clip(CircleShape)
            .background(look.fill)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyphText(glyph),
            style = BouncerThemeV2.typography.numeric,
            fontWeight = FontWeight.Bold,
            color = look.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}

internal class BallLook(val fill: Color, val ink: Color)

internal fun ballLook(kind: BallGlyphKind, colors: BouncerColorsV2): BallLook = when (kind) {
    BallGlyphKind.WICKET -> BallLook(colors.wicketBall, White)
    BallGlyphKind.SIX -> BallLook(colors.gold, Ink)
    BallGlyphKind.FOUR -> BallLook(colors.gold.copy(alpha = FOUR_TINT).compositeOver(colors.surface), colors.onSurface)
    BallGlyphKind.EXTRA, BallGlyphKind.DOT, BallGlyphKind.RUNS -> BallLook(colors.surfaceVariant, colors.onSurface)
}

/**
 * The glyph colour for an event chip: whichever of white and black reads better on
 * [fill]. It was always white, on a fill drawn at 85% alpha — 2.3:1 on the dark palette's green
 * and amber, and the alpha took the light palette's fills under 4.5:1 as well. The fill is solid
 * now, so what the contrast test measures is what is drawn.
 */
internal fun ballChipInk(fill: Color): Color =
    if (White.contrastRatio(fill) >= Color.Black.contrastRatio(fill)) White else Color.Black

internal val BALL_CHIP = 34.dp
private const val FOUR_TINT = 0.32f

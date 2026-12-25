package com.tanush.bouncer.ui.components.v2

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerColorsV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlinx.coroutines.delay

/** The balls that earn a moment. Everything else is a score tick only. */
enum class BallEvent { Four, Six, Wicket }

/** One occurrence of an event; [id] changes for back-to-back sixes so the moment replays. */
data class EventMoment(val event: BallEvent, val id: Long)

/** "W" and "W+1" are wickets; "WD" is a wide. Only a plain 4 or 6 is a boundary. */
fun ballEventOf(ball: String): BallEvent? {
    val b = ball.trim().uppercase()
    return when {
        b.contains("W") && !b.startsWith("WD") -> BallEvent.Wicket
        b == "6" -> BallEvent.Six
        b == "4" -> BallEvent.Four
        else -> null
    }
}

/** prev == null is the first composition: opening a match never replays its last ball. */
fun newBallEvent(prev: List<String>?, current: List<String>): BallEvent? =
    if (prev != null && current.isNotEmpty() && current != prev) ballEventOf(current.last()) else null

private fun kindOf(event: BallEvent): BallGlyphKind = when (event) {
    BallEvent.Four -> BallGlyphKind.FOUR
    BallEvent.Six -> BallGlyphKind.SIX
    BallEvent.Wicket -> BallGlyphKind.WICKET
}

/** The chip's colour, which the header's tint shares. */
internal fun eventFill(event: BallEvent, colors: BouncerColorsV2): Color = ballLook(kindOf(event), colors).fill

private val GLYPH_SIZE = 22.dp
private const val SIX_ARC_LIFT = 0.15f
private const val BAIL_LIFT = 0.25f
private const val BAIL_TILT_DEGREES = 35f

/**
 * The peak of a live ball, drawn over the score header: a large ball chip (coloured as [BallChip]
 * colours it) with a small glyph of what happened — the six's arc out of frame, the four running to
 * the rope, the bails coming off. One event, one motion, built from the three motion durations and
 * the critically damped spring, never overshooting. Under reduced motion the chip appears and
 * leaves without moving, so the event still reads. The header owns how long it stays.
 */
@Composable
fun EventMomentV2(moment: EventMoment?, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(moment) }
    if (moment != null) shown = moment
    val reduced = BouncerMotion.reducedMotionEnabled
    AnimatedVisibility(
        visible = moment != null,
        modifier = modifier,
        enter = if (reduced) EnterTransition.None else {
            fadeIn(tween(BouncerMotion.Duration.Brisk)) + scaleIn(BouncerMotion.Springs.noBounce(), initialScale = 0.9f)
        },
        exit = if (reduced) ExitTransition.None else fadeOut(tween(BouncerMotion.Duration.Medium)),
    ) {
        shown?.let { EventChip(it, animate = !reduced) }
    }
}

@Composable
private fun EventChip(moment: EventMoment, animate: Boolean) {
    val spacing = BouncerThemeV2.spacing
    val progress = remember(moment.id) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(moment.id) {
        if (!animate) return@LaunchedEffect
        delay(BouncerMotion.Duration.Brisk.toLong())
        progress.animateTo(1f, tween(BouncerMotion.Duration.Measured, easing = FastOutSlowInEasing))
    }
    val look = ballLook(kindOf(moment.event), BouncerThemeV2.colors)
    val fill = look.fill
    val ink = look.ink
    Row(
        // The header's live region already announces the new score; the chip is not read twice.
        modifier = Modifier
            .clearAndSetSemantics {}
            .background(fill, RoundedCornerShape(50))
            .padding(horizontal = spacing.md, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Canvas(Modifier.size(GLYPH_SIZE)) {
            when (moment.event) {
                BallEvent.Six -> drawSix(progress.value, ink)
                BallEvent.Four -> drawFour(progress.value, ink)
                BallEvent.Wicket -> drawWicket(progress.value, ink)
            }
        }
        Text(
            text = stringResource(labelFor(moment.event)),
            style = BouncerThemeV2.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = ink,
        )
    }
}

@StringRes
private fun labelFor(event: BallEvent): Int = when (event) {
    BallEvent.Four -> R.string.event_moment_four
    BallEvent.Six -> R.string.event_moment_six
    BallEvent.Wicket -> R.string.event_moment_wicket
}

/** A ball rising along an arc and leaving the top right, its trail drawn behind it. */
private fun DrawScope.drawSix(t: Float, ink: Color) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.1f, h * 0.9f)
        quadraticTo(w * 0.35f, -h * SIX_ARC_LIFT, w * 0.95f, h * 0.1f)
    }
    val measure = PathMeasure().apply { setPath(path, false) }
    val head = measure.length * t
    val trail = Path()
    measure.getSegment(0f, head, trail, true)
    val stroke = w * 0.08f
    drawPath(trail, ink.copy(alpha = 0.6f), style = Stroke(width = stroke, cap = StrokeCap.Round))
    drawCircle(ink, radius = w * 0.12f, center = measure.getPosition(head))
}

/** A ball running along the ground to the rope on the right. */
private fun DrawScope.drawFour(t: Float, ink: Color) {
    val w = size.width
    val h = size.height
    val ground = h * 0.7f
    val rope = w * 0.9f
    val stroke = w * 0.08f
    drawLine(ink, Offset(rope, h * 0.15f), Offset(rope, h * 0.85f), strokeWidth = stroke, cap = StrokeCap.Round)
    val x = w * 0.12f + (rope - w * 0.26f) * t
    drawLine(ink.copy(alpha = 0.6f), Offset(w * 0.08f, ground), Offset(x, ground), strokeWidth = stroke, cap = StrokeCap.Round)
    drawCircle(ink, radius = w * 0.12f, center = Offset(x, ground))
}

/** Three stumps; the two bails lift and tip off as [t] runs. */
private fun DrawScope.drawWicket(t: Float, ink: Color) {
    val w = size.width
    val h = size.height
    val stroke = w * 0.09f
    // Stumps start low enough that the lifted bails stay inside the chip.
    val top = h * 0.45f
    listOf(0.25f, 0.5f, 0.75f).forEach { f ->
        drawLine(ink, Offset(w * f, top), Offset(w * f, h * 0.95f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
    val lift = h * BAIL_LIFT * t
    listOf(-1f, 1f).forEach { side ->
        val cx = w * (0.5f + side * 0.125f) + side * w * 0.15f * t
        val cy = top - h * 0.08f - lift
        rotate(degrees = side * BAIL_TILT_DEGREES * t, pivot = Offset(cx, cy)) {
            drawLine(ink, Offset(cx - w * 0.11f, cy), Offset(cx + w * 0.11f, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

package com.tanush.bouncer.ui.components.v2

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The umpire, from the waist up, giving the signal every cricket follower reads without a word: both arms
 * up for a six, one swept out for a four, a finger for a wicket. One flat colour, one movement.
 *
 * The figure is drawn in its own units, [HEIGHT] tall with x = 0 down its middle, and stands on the foot
 * of whatever it is drawn in. [arm] is a path to draw the arms with, kept from frame to frame.
 */
internal fun DrawScope.drawUmpire(event: BallEvent, millis: Float, arm: Path, white: Color, ground: Color) {
    val scale = min(1f, size.height / (HEIGHT * density)) * density
    withTransform({
        translate(left = REACH_LEFT * scale, top = size.height - HEIGHT * scale)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        drawPath(coat, white)
        drawPath(collar, ground)
        drawLine(ground, Offset(0f, 82f), Offset(0f, HEIGHT), strokeWidth = 2.4f)
        drawCircle(white, radius = 13f, center = Offset(0f, 47f))
        drawPath(brim, ground, style = Stroke(5f, join = StrokeJoin.Round))
        drawPath(crown, white)
        drawPath(brim, white)
        val pose = umpirePose(event, millis)
        drawArm(pose.left, arm, white, ground)
        drawArm(pose.right, arm, white, ground)
        pose.fingertip?.let { drawLine(white, pose.right.hand, it, strokeWidth = 6f, cap = StrokeCap.Round) }
    }
}

/** An outline in the ground's colour keeps an arm at rest from melting into the coat. */
private fun DrawScope.drawArm(arm: Arm, path: Path, white: Color, ground: Color) {
    path.apply {
        rewind()
        moveTo(arm.shoulder.x, arm.shoulder.y)
        lineTo(arm.elbow.x, arm.elbow.y)
        lineTo(arm.hand.x, arm.hand.y)
    }
    drawPath(path, ground, style = Stroke(20f, cap = StrokeCap.Butt, join = StrokeJoin.Round))
    drawPath(path, white, style = Stroke(15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

internal class Arm(val shoulder: Offset, val elbow: Offset, val hand: Offset)

internal class UmpirePose(val left: Arm, val right: Arm, val fingertip: Offset?)

/** How long until the signal is made and he stands still. */
internal fun signalMillis(event: BallEvent): Float =
    if (event == BallEvent.Four) RAISE_MILLIS + WAVE_MILLIS else RAISE_MILLIS

/** Where the arms are [millis] after the ball: down, then up into the signal, and for a four waved twice. */
internal fun umpirePose(event: BallEvent, millis: Float): UmpirePose {
    val raised = FastOutSlowInEasing.transform((millis / RAISE_MILLIS).coerceIn(0f, 1f))
    val signal = when (event) {
        BallEvent.Six -> Bend(149f, 183f)
        BallEvent.Four -> Bend(80f, 98f)
        BallEvent.Wicket -> Bend(126f, 183f)
    }
    val waved = ((millis - RAISE_MILLIS) / WAVE_MILLIS).coerceIn(0f, 1f)
    val wave = if (event == BallEvent.Four) WAVE_DEGREES * (1f - waved) * sin(waved * 4f * PI.toFloat()) else 0f
    val right = arm(side = 1f, REST.towards(signal, raised).turned(wave))
    return UmpirePose(
        left = arm(side = -1f, if (event == BallEvent.Six) REST.towards(signal, raised) else REST),
        right = right,
        fingertip = if (event == BallEvent.Wicket) right.hand + Offset(-3f, -24f * raised) else null,
    )
}

/** Degrees of the upper arm and forearm, out from hanging straight down. */
private class Bend(val upper: Float, val fore: Float) {
    /** The hand leads, close to the body: with both joints together the arm swings wide, into the word. */
    fun towards(to: Bend, share: Float) = Bend(
        upper = upper + (to.upper - upper) * share * share,
        fore = fore + (to.fore - fore) * min(1f, share * HAND_LEAD),
    )
    fun turned(by: Float) = Bend(upper + by, fore + by)
}

private fun arm(side: Float, bend: Bend): Arm {
    fun along(degrees: Float, length: Float): Offset {
        val radians = degrees * PI.toFloat() / 180f
        return Offset(side * sin(radians) * length, cos(radians) * length)
    }
    val shoulder = Offset(side * 21f, 77f)
    val elbow = shoulder + along(bend.upper, 31f)
    return Arm(shoulder, elbow, elbow + along(bend.fore, 31f))
}

/** How much room each signal needs either side of the umpire's middle, in his own units. */
internal fun umpireSize(event: BallEvent): Size =
    Size(REACH_LEFT + if (event == BallEvent.Four) 91f else REACH_LEFT, HEIGHT)

private val REST = Bend(14f, -3f)

private const val HEIGHT = 150f
private const val REACH_LEFT = 48f
private const val RAISE_MILLIS = 320f
private const val HAND_LEAD = 2.4f
private const val WAVE_MILLIS = 900f
private const val WAVE_DEGREES = 13f

private val coat = Path().apply {
    moveTo(-27f, HEIGHT)
    lineTo(-27f, 86f)
    cubicTo(-27f, 72f, -20f, 67f, -9f, 66f)
    lineTo(9f, 66f)
    cubicTo(20f, 67f, 27f, 72f, 27f, 86f)
    lineTo(27f, HEIGHT)
    close()
}

private val collar = Path().apply {
    moveTo(-8f, 65f)
    lineTo(0f, 83f)
    lineTo(8f, 65f)
    close()
}

private val crown = Path().apply {
    moveTo(-14.5f, 37f)
    cubicTo(-14.5f, 14f, 14.5f, 14f, 14.5f, 37f)
    close()
}

private val brim = Path().apply {
    moveTo(-28f, 40f)
    cubicTo(-16f, 32f, 16f, 32f, 28f, 40f)
    cubicTo(29f, 43f, 27f, 44f, 25f, 43f)
    cubicTo(14f, 38f, -14f, 38f, -25f, 43f)
    cubicTo(-27f, 44f, -29f, 43f, -28f, 40f)
    close()
}

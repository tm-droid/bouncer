package com.tanush.bouncer.ui.components.premium

import androidx.compose.ui.geometry.Offset

// The bouncing-ball line, worked out without drawing it. Each over is one bounce of the ball, as high as the
// over's runs, so a big over is seen before its number is read.

/** One bounce: overs [from] to [to] (the same over, except in a Test) and what came off them. */
internal data class Bounce(val from: Int, val to: Int, val runs: Int, val wickets: Int, val live: Boolean = false)

internal data class BounceRow(
    val name: String,
    /** The side's second innings of a Test, which has the same name as its first. */
    val secondInnings: Boolean,
    /** Drawn in gold. */
    val lead: Boolean,
    val bounces: List<Bounce>,
)

/** [each] is how many overs one bounce covers: one, or ten in a Test. Every row is drawn to one scale. */
internal data class BounceChart(val rows: List<BounceRow>, val each: Int, val live: Boolean) {
    /** Places along the line, as many as the longest innings needs, so that overs sit under one another. */
    val slots: Int = rows.flatMap { it.bounces }.maxOfOrNull { slotOf(it) + 1 } ?: 0
    val mostRuns: Int = rows.flatMap { it.bounces }.maxOfOrNull { it.runs } ?: 0

    fun slotOf(bounce: Bounce): Int = (bounce.from - 1) / each
}

/** All the overs across [room] while each keeps [narrowest]; past that the line scrolls. One over is not stretched. */
internal fun slotWidth(room: Float, slots: Int, narrowest: Float, widest: Float): Float =
    (room / slots.coerceAtLeast(1)).coerceIn(narrowest, widest)

/** How far up each run lifts the ball: [height] for the biggest over, but never more than [highest] a run. */
internal fun liftPerRun(mostRuns: Int, height: Float, highest: Float): Float = minOf(height / mostRuns.coerceAtLeast(1), highest)

/** A bounce's curve from the ground up and back down: a start, two pulls and an end. */
internal data class Arc(val start: Offset, val pull1: Offset, val pull2: Offset, val end: Offset)

/** The whole bounce, its top exactly [lift] above the ground. A maiden stays on the ground. */
internal fun bounceArc(left: Float, width: Float, ground: Float, lift: Float): Arc {
    val pull = ground - lift * PULL
    return Arc(
        start = Offset(left, ground),
        pull1 = Offset(left + width * STEEP, pull),
        pull2 = Offset(left + width * (1 - STEEP), pull),
        end = Offset(left + width, ground),
    )
}

/** An over still being bowled: the way up only, ending where the ball is now. */
internal fun risingArc(left: Float, width: Float, ground: Float, lift: Float): Arc = Arc(
    start = Offset(left, ground),
    pull1 = Offset(left + width * RISE_FIRST, ground - lift * RISE_HALF),
    pull2 = Offset(left + width * RISE_SECOND, ground - lift),
    end = Offset(left + width * BALL_AT, ground - lift),
)

/** A curve pulled this far past its top just reaches it. */
private const val PULL = 4f / 3f
private const val STEEP = 0.14f
private const val RISE_FIRST = 0.09f
private const val RISE_HALF = 0.75f
private const val RISE_SECOND = 0.25f

/** Where in its over the ball hangs while the over is on. */
internal const val BALL_AT = 0.56f

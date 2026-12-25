package com.tanush.bouncer.ui.components.premium

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.ceil

// Where things go on a chart, worked out without drawing any of it, so that it is tested.

/** An axis label, [overs] along the chart. */
internal data class AxisMark(val overs: Float, val text: String)

/** The overs worth naming between the start and [last], both left out: no more than five, on round numbers. */
internal fun overTicks(last: Float): List<Int> {
    val step = TICK_STEPS.firstOrNull { last / it <= MOST_TICKS } ?: TICK_STEPS.last()
    return (step..ceil(last).toInt() step step).filter { it < last }
}

/**
 * The left edge of each label centred on [centres], or null for one that would touch another. The last label
 * is kept first (it says where the match is now), then the first, then the rest in order. Labels at the ends
 * move in rather than leave the chart.
 */
internal fun axisLefts(centres: List<Float>, widths: List<Float>, room: Float, gap: Float): List<Float?> {
    val lefts = centres.zip(widths) { centre, width -> (centre - width / 2).coerceIn(0f, (room - width).coerceAtLeast(0f)) }
    val kept = mutableListOf<Int>()
    (listOf(lefts.lastIndex, 0) + lefts.indices).distinct().filter { it in lefts.indices }.forEach { i ->
        val clear = kept.all { k -> lefts[i] + widths[i] + gap <= lefts[k] || lefts[k] + widths[k] + gap <= lefts[i] }
        if (clear) kept += i
    }
    return lefts.mapIndexed { i, left -> left.takeIf { i in kept } }
}

/** Points along the line through [points], close enough together for [placeLabel] to notice the line. */
internal fun samplesAlong(points: List<Offset>, spacing: Float): List<Offset> = points.zipWithNext().flatMap { (from, to) ->
    val steps = ceil((to - from).getDistance() / spacing).toInt().coerceAtLeast(1)
    (0..steps).map { from + (to - from) * (it.toFloat() / steps) }
}.ifEmpty { points }

/**
 * The best of [options] for a label: inside [bounds], clear of the labels in [taken], and over as little of
 * the [line] as can be. The earlier option wins a tie. Null when none fits, and then the label is left out.
 */
internal fun placeLabel(options: List<Rect>, line: List<Offset>, taken: List<Rect>, bounds: Rect): Rect? = options
    .map { it.translate(sidewaysInto(it, bounds), 0f) }
    .filter { box -> box.top >= bounds.top && box.bottom <= bounds.bottom && taken.none { it.overlaps(box) } }
    .minByOrNull { box -> line.count { it in box } }

private fun sidewaysInto(box: Rect, bounds: Rect): Float = when {
    box.left < bounds.left || box.width > bounds.width -> bounds.left - box.left
    box.right > bounds.right -> bounds.right - box.right
    else -> 0f
}

/** A box of [width] by [height] centred on [x], ending [gap] above [y]. */
internal fun boxAbove(x: Float, y: Float, width: Float, height: Float, gap: Float): Rect =
    Rect(x - width / 2, y - gap - height, x + width / 2, y - gap)

/** The same box, starting [gap] below [y]. */
internal fun boxBelow(x: Float, y: Float, width: Float, height: Float, gap: Float): Rect =
    Rect(x - width / 2, y + gap, x + width / 2, y + gap + height)

/** How high a chance of 0 to 1 sits on a plot that runs from [top] down for [height]. */
internal fun chanceY(chance: Float, top: Float, height: Float): Float = top + (1f - chance.coerceIn(0f, 1f)) * height

private val TICK_STEPS = listOf(1, 2, 5, 10, 20, 50)
private const val MOST_TICKS = 5

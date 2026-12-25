package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import kotlin.math.roundToInt

/** One recorded chance of 0 to 1, [overs] into the innings. */
internal data class WinReading(val overs: Float, val chance: Float)

/** What happened at one of the line's big moves, as far as the match's own record says. */
internal sealed interface MomentWords {
    /** [names] is empty when the record counts the wickets without saying whose. */
    data class Out(val names: List<String>, val count: Int) : MomentWords
    data class Runs(val runs: Int, val overs: Int) : MomentWords
    /** An over the side batting got little from. */
    data class Quiet(val runs: Int) : MomentWords
    data class Over(val number: Int) : MomentWords
}

/** The move from reading [from] to reading [at]. */
internal data class WinMoment(val from: Int, val at: Int, val words: MomentWords, val up: Boolean)

/** The heading: whose chance the line is, and how it stands or ended. */
internal sealed interface WinTitle {
    data class Now(val name: String, val percent: Int) : WinTitle
    data class Won(val name: String) : WinTitle
    data class NobodyWon(val name: String) : WinTitle
}

/** The one other figure worth knowing: where the line came from, or how close the winners came to losing. */
internal sealed interface WinFact {
    data class ChaseBegan(val percent: Int) : WinFact
    data class AfterOver(val percent: Int, val over: Int) : WinFact
    data class LineStart(val percent: Int) : WinFact
    data class LowestAtStart(val percent: Int) : WinFact
    data class LowestAfter(val percent: Int, val over: Int) : WinFact
}

internal data class WinChart(
    val title: WinTitle,
    val fact: WinFact,
    val readings: List<WinReading>,
    val moments: List<WinMoment>,
    val live: Boolean,
    /** The readings know their over in the innings. Without it only the last can be labelled. */
    val placed: Boolean,
)

/** One side's chance of winning through the innings, with the overs that moved it most named on the line. */
@Composable
internal fun WinProbabilityChartCard(chart: WinChart, modifier: Modifier = Modifier) {
    val words = chart.moments.map { momentText(it.words) }
    ChartCard(winTitleText(chart.title), winFactText(chart.fact), modifier) {
        WinPlot(chart, words)
    }
}

@Composable
private fun WinPlot(chart: WinChart, words: List<String>) {
    val inks = rememberChartInks()
    val text = rememberChartText()
    val marks = winMarks(chart, stringResource(R.string.graphs_axis_start), stringResource(R.string.graphs_axis_now))
    val spoken = chart.moments.zip(words) { moment, said ->
        val percent = (chart.readings[moment.at].chance * PERCENT).roundToInt()
        stringResource(if (moment.up) R.string.graphs_win_spoken_up else R.string.graphs_win_spoken_down, said, percent)
    }.joinToString(" ")
    Spacer(
        Modifier
            .padding(start = CARD_INSET, end = CARD_INSET, bottom = CARD_INSET)
            .fillMaxWidth()
            .height(PLOT_TOP + PLOT_HEIGHT + AXIS_TOP + text.axisHeight())
            .semantics { if (spoken.isNotEmpty()) contentDescription = spoken }
            .drawWithCache {
                val layout = layoutWin(chart, words, marks, text)
                onDrawBehind { drawWin(layout, inks) }
            },
    )
}

/** Start and Now in words, whole overs between them. */
internal fun winMarks(chart: WinChart, start: String, now: String): List<AxisMark> {
    val first = chart.readings.first().overs
    val last = chart.readings.last().overs
    val end = if (chart.live) AxisMark(last, now) else AxisMark(last, last.roundToInt().toString()).takeIf { chart.placed }
    if (!chart.placed) return listOfNotNull(end)
    val opening = if (first == 0f) AxisMark(0f, start) else null
    val between = overTicks(last).filter { it >= first }.map { AxisMark(it.toFloat(), it.toString()) }
    return listOfNotNull(opening) + between + listOfNotNull(end)
}

private class WinLayout(
    val points: List<Offset>,
    val rings: List<Offset>,
    val labels: List<PlacedText>,
    val grid: List<PlacedText>,
    val gridEnd: Float,
    val axis: List<PlacedText>,
)

private fun CacheDrawScope.layoutWin(chart: WinChart, words: List<String>, marks: List<AxisMark>, text: ChartText): WinLayout {
    val top = PLOT_TOP.toPx()
    val height = PLOT_HEIGHT.toPx()
    val percents = GRID.map { text.axis("$it%") }
    val gridEnd = size.width - percents.maxOf { it.size.width } - GRID_GAP.toPx()
    val left = PLOT_START.toPx()
    val room = (gridEnd - PLOT_END.toPx() - left).coerceAtLeast(1f)
    val first = chart.readings.first().overs
    val span = (chart.readings.last().overs - first).coerceAtLeast(SHORTEST_SPAN)
    val x = { overs: Float -> left + (overs - first) / span * room }
    val points = chart.readings.map { Offset(x(it.overs), chanceY(it.chance, top, height)) }
    val bounds = Rect(0f, 0f, gridEnd, top + height)
    val placed = placeMoments(chart.moments, points, words.map(text::label), bounds)
    return WinLayout(
        points = points,
        rings = chart.moments.map { it.at }.filter { it != points.lastIndex }.map { points[it] },
        labels = placed,
        grid = percents.mapIndexed { i, label ->
            PlacedText(label, Offset(size.width - label.size.width, chanceY(GRID[i] / PERCENT, top, height) - label.size.height / 2f))
        },
        gridEnd = gridEnd,
        axis = axisRow(marks, text, top + height + AXIS_TOP.toPx(), x),
    )
}

/** A fall is named under its ring and a rise over it, unless the line or another name is in the way. */
private fun Density.placeMoments(
    moments: List<WinMoment>,
    points: List<Offset>,
    labels: List<TextLayoutResult>,
    bounds: Rect,
): List<PlacedText> {
    val line = samplesAlong(points, SAMPLE.toPx())
    val taken = mutableListOf<Rect>()
    val gap = LABEL_GAP.toPx()
    return moments.zip(labels).mapNotNull { (moment, label) ->
        val ring = points[moment.at]
        val middle = points[(moment.from + moment.at + 1) / 2]
        val width = label.size.width.toFloat()
        val height = label.size.height.toFloat()
        val above = boxAbove(ring.x, ring.y, width, height, gap)
        val below = boxBelow(ring.x, ring.y, width, height, gap)
        val beside = Rect(Offset(middle.x + gap / 2, middle.y + gap), above.size)
        // The line comes down to a fall from the left and leaves a rise to the right: the other side is clear.
        val clear = above.translate(if (moment.up) -width / 2 else width / 2, 0f)
        // A jump in the last over leaves room for neither: its name goes level with the ring, before the line.
        val level = Rect(Offset(ring.x - gap * 2 - width, (ring.y - height / 2).coerceAtLeast(bounds.top)), above.size)
        val options = if (moment.up) listOf(above, clear, beside, below, level) else listOf(below, clear, above, beside)
        placeLabel(options, line, taken, bounds)?.let { box ->
            taken += box
            PlacedText(label, box.topLeft)
        }
    }
}

private fun DrawScope.drawWin(layout: WinLayout, inks: ChartInks) {
    GRID.forEach { percent ->
        val y = chanceY(percent / PERCENT, PLOT_TOP.toPx(), PLOT_HEIGHT.toPx())
        val dashes = if (percent == HALF) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx())) else null
        drawLine(inks.grid, Offset(0f, y), Offset(layout.gridEnd, y), GRID_LINE.toPx(), pathEffect = dashes)
    }
    (layout.grid + layout.axis).forEach { drawPlaced(it, inks.quiet) }
    layout.labels.forEach { drawPlaced(it, inks.ink, halo = inks.card) }
    drawChartLine(layout.points, inks.lead)
    layout.rings.forEach { at ->
        drawCircle(inks.card, RING.toPx(), at)
        drawCircle(inks.lead, RING.toPx(), at, style = Stroke(RING_LINE.toPx()))
    }
    layout.points.lastOrNull()?.let { drawCircle(inks.lead, END_DOT.toPx(), it) }
}

@Composable
private fun winTitleText(title: WinTitle): String = when (title) {
    is WinTitle.Now -> stringResource(R.string.board_chance_named, title.name, title.percent)
    is WinTitle.Won -> stringResource(R.string.graphs_win_title_won, title.name)
    is WinTitle.NobodyWon -> stringResource(R.string.graphs_win_title_nobody, title.name)
}

@Composable
private fun winFactText(fact: WinFact): String = when (fact) {
    is WinFact.ChaseBegan -> stringResource(R.string.graphs_win_from_chase, fact.percent)
    is WinFact.AfterOver -> stringResource(R.string.graphs_win_from_over, fact.percent, fact.over)
    is WinFact.LineStart -> stringResource(R.string.graphs_win_from_start, fact.percent)
    is WinFact.LowestAtStart -> stringResource(R.string.graphs_win_lowest_start, fact.percent)
    is WinFact.LowestAfter -> stringResource(R.string.graphs_win_lowest_over, fact.percent, fact.over)
}

@Composable
private fun momentText(words: MomentWords): String = when (words) {
    is MomentWords.Out -> outText(words)
    is MomentWords.Runs ->
        stringResource(if (words.overs == 1) R.string.graphs_moment_runs else R.string.graphs_moment_runs_two, words.runs)
    is MomentWords.Quiet ->
        if (words.runs == 0) stringResource(R.string.graphs_moment_none) else stringResource(R.string.graphs_moment_quiet, words.runs)
    is MomentWords.Over -> stringResource(R.string.winprob_over_label, words.number.toString())
}

@Composable
private fun outText(out: MomentWords.Out): String = when (out.names.size) {
    1 -> stringResource(R.string.graphs_moment_out, out.names[0])
    2 -> stringResource(R.string.graphs_moment_two_out, out.names[0], out.names[1])
    else -> pluralStringResource(R.plurals.feed_wickets, out.count, out.count)
}

private val PLOT_TOP = 8.dp
private val PLOT_HEIGHT = 125.dp
private val PLOT_START = 9.dp
private val PLOT_END = 14.dp
private val AXIS_TOP = 12.dp
private val GRID_GAP = 10.dp
private val GRID_LINE = 1.5.dp
private val LABEL_GAP = 12.dp
private val SAMPLE = 3.dp
private val RING = 6.dp
private val RING_LINE = 3.5.dp
private val END_DOT = 9.dp
private val GRID = listOf(100, 50, 0)
private const val HALF = 50
private const val PERCENT = 100f
private const val SHORTEST_SPAN = 0.01f

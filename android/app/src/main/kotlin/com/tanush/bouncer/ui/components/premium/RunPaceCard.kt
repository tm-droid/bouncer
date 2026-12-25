package com.tanush.bouncer.ui.components.premium

import androidx.annotation.StringRes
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import java.util.Locale
import kotlin.math.abs

/** A side's [runs] after [overs] overs. */
internal data class RunPoint(val overs: Float, val runs: Int)

internal data class PaceLine(val name: String, val points: List<RunPoint>)

/** What the chart says, as its heading. */
internal sealed interface PaceTitle {
    /** [runs] is below nothing when the side batting is behind. */
    data class Gap(val runs: Int, val other: String, val afterOvers: Int) : PaceTitle
    /**
     * [onlyThen] when it was in front after that over, the last they can be compared at, and after no other;
     * [forGood] when it went on to win.
     */
    data class InFront(
        val name: String,
        val other: String,
        val fromOver: Int,
        val onlyThen: Boolean = false,
        val forGood: Boolean = false,
    ) : PaceTitle
    data class Compared(val lead: String, val other: String) : PaceTitle
    data class Lately(val runs: Int, val overs: Int) : PaceTitle
    data object Alone : PaceTitle
}

/** The sentence under it. */
internal sealed interface PaceFact {
    data class AgainstTarget(val runs: Int) : PaceFact
    data class RateNeeded(val rate: Double) : PaceFact
    data class Before(val runs: Int, val overs: Int) : PaceFact
    data object SameStage : PaceFact
}

internal data class PaceChart(
    val title: PaceTitle,
    val fact: PaceFact?,
    /** The side in gold. */
    val lead: PaceLine,
    val other: PaceLine?,
    /** What a live chase is after; it sits at the end of the last over. */
    val target: Int?,
    val maxOvers: Int,
)

/** The score at one point of the chart, for a reader who hears it instead. */
internal data class PaceStage(val over: Int, val lead: Int, val other: Int?)

/** [chart] at each over its axis names, as far as the side in gold has got. */
internal fun paceStagesOf(chart: PaceChart): List<PaceStage> {
    fun scoreAt(line: PaceLine?, over: Int) = line?.points?.firstOrNull { it.overs == over.toFloat() }?.runs
    return (overTicks(chart.maxOvers.toFloat()) + chart.maxOvers)
        .mapNotNull { over -> scoreAt(chart.lead, over)?.let { PaceStage(over, it, scoreAt(chart.other, over)) } }
}

/** Both sides' runs as they came: gold for the one batting, grey dots for the one before, and the target. */
@Composable
internal fun RunPaceCard(chart: PaceChart, modifier: Modifier = Modifier) {
    ChartCard(paceTitleText(chart.title), chart.fact?.let { paceFactText(it) }, modifier) {
        val inks = rememberChartInks()
        val text = rememberChartText()
        val start = stringResource(R.string.graphs_axis_start)
        val end = pluralStringResource(R.plurals.graphs_axis_overs, chart.maxOvers, chart.maxOvers)
        val target = chart.target?.let { stringResource(R.string.graphs_pace_target, it) }
        val spoken = paceStagesOf(chart).map { stageText(it, chart) }.joinToString(" ")
        Spacer(
            Modifier
                .padding(start = CARD_INSET, end = CARD_INSET, bottom = CARD_INSET)
                .fillMaxWidth()
                .height(PLOT_TOP + PLOT_HEIGHT + AXIS_TOP + text.axisHeight())
                .semantics { if (spoken.isNotEmpty()) contentDescription = spoken }
                .drawWithCache {
                    val layout = layoutPace(chart, paceMarks(chart.maxOvers, start, end), target, text)
                    onDrawBehind { drawPace(layout, inks) }
                },
        )
    }
}

internal fun paceMarks(maxOvers: Int, start: String, end: String): List<AxisMark> =
    listOf(AxisMark(0f, start)) + overTicks(maxOvers.toFloat()).map { AxisMark(it.toFloat(), it.toString()) } +
        AxisMark(maxOvers.toFloat(), end)

private class PaceLayout(
    val lead: List<Offset>,
    val other: List<Offset>,
    val target: Offset?,
    val names: List<PlacedText>,
    val otherName: PlacedText?,
    val axis: List<PlacedText>,
)

private fun CacheDrawScope.layoutPace(chart: PaceChart, marks: List<AxisMark>, target: String?, text: ChartText): PaceLayout {
    val ground = (PLOT_TOP + PLOT_HEIGHT).toPx()
    val left = PLOT_EDGE.toPx()
    val room = (size.width - left * 2).coerceAtLeast(1f)
    val most = (chart.lead.points + chart.other?.points.orEmpty()).maxOf { it.runs }
    val scale = PLOT_HEIGHT.toPx() / maxOf(most, chart.target ?: 0, 1)
    val x = { overs: Float -> left + overs / chart.maxOvers.coerceAtLeast(1) * room }
    val place = { point: RunPoint -> Offset(x(point.overs), ground - point.runs * scale) }
    val lead = chart.lead.points.map(place)
    val other = chart.other?.points.orEmpty().map(place)
    val end = chart.target?.let { place(RunPoint(chart.maxOvers.toFloat(), it)) }
    val gap = LABEL_GAP.toPx()
    val lines = samplesAlong(lead, SAMPLE.toPx()) + samplesAlong(other, SAMPLE.toPx())
    val bounds = Rect(0f, 0f, size.width, ground)
    val taken = mutableListOf<Rect>()
    fun put(label: TextLayoutResult, options: List<Rect>): PlacedText? = placeLabel(options, lines, taken, bounds)?.let { box ->
        taken += box
        PlacedText(label, box.topLeft)
    }
    val targetName = if (end != null && target != null) text.label(target).let { put(it, besideOptions(it, listOf(end), gap)) } else null
    val leadName = text.label("${chart.lead.name} ${chart.lead.points.last().runs}")
    val otherName = chart.other?.name?.takeIf { other.size > 1 }?.let(text::label)
    return PaceLayout(
        lead = lead,
        other = other,
        target = end,
        names = listOfNotNull(targetName, put(leadName, besideOptions(leadName, listOf(lead.last()), gap))),
        otherName = otherName?.let { put(it, besideOptions(it, OTHER_ANCHORS.map { at -> other[(other.lastIndex * at).toInt()] }, gap)) },
        axis = axisRow(marks, text, ground + AXIS_TOP.toPx(), x),
    )
}

/** Around each anchor in turn: over it, up to its left, down to its right. */
private fun besideOptions(label: TextLayoutResult, anchors: List<Offset>, gap: Float): List<Rect> = anchors.flatMap { at ->
    val above = boxAbove(at.x, at.y, label.size.width.toFloat(), label.size.height.toFloat(), gap)
    listOf(
        above,
        above.translate(-above.width / 2, 0f),
        Rect(Offset(at.x + gap / 2, at.y + gap), above.size),
    )
}

private fun DrawScope.drawPace(layout: PaceLayout, inks: ChartInks) {
    val ground = (PLOT_TOP + PLOT_HEIGHT).toPx()
    drawLine(inks.grid, Offset(0f, ground), Offset(size.width, ground), GROUND_LINE.toPx())
    layout.axis.forEach { drawPlaced(it, inks.quiet) }
    drawChartLine(layout.other, inks.other, dotted = true)
    layout.otherName?.let { drawPlaced(it, inks.quiet, halo = inks.card) }
    drawChartLine(layout.lead, inks.lead)
    layout.names.forEach { drawPlaced(it, inks.ink, halo = inks.card) }
    layout.target?.let { drawCircle(inks.ink, TARGET_DOT.toPx(), it) }
    drawCircle(inks.lead, END_DOT.toPx(), layout.lead.last())
}

@Composable
private fun paceTitleText(title: PaceTitle): String = when (title) {
    is PaceTitle.Gap -> gapText(title)
    is PaceTitle.InFront -> stringResource(title.words, title.name, title.other, title.fromOver)
    is PaceTitle.Compared -> stringResource(R.string.graphs_pace_compared, title.lead, title.other)
    is PaceTitle.Lately -> pluralStringResource(R.plurals.graphs_pace_lately, title.runs, title.runs, title.overs)
    PaceTitle.Alone -> stringResource(R.string.graphs_pace_alone)
}

private val PaceTitle.InFront.words: Int
    @StringRes get() = when {
        fromOver == 1 -> R.string.graphs_pace_in_front_always
        onlyThen -> R.string.graphs_pace_in_front_last
        forGood -> R.string.graphs_pace_in_front_for_good
        else -> R.string.graphs_pace_in_front
    }

@Composable
private fun gapText(gap: PaceTitle.Gap): String {
    val words = when {
        gap.runs > 0 -> R.plurals.graphs_pace_ahead
        gap.runs < 0 -> R.plurals.graphs_pace_behind
        else -> R.plurals.graphs_pace_level
    }
    return pluralStringResource(words, gap.afterOvers, abs(gap.runs), gap.other, gap.afterOvers)
}

@Composable
private fun paceFactText(fact: PaceFact): String = when (fact) {
    is PaceFact.AgainstTarget -> when {
        fact.runs > 0 -> stringResource(R.string.graphs_pace_target_ahead, fact.runs)
        fact.runs < 0 -> stringResource(R.string.graphs_pace_target_behind, -fact.runs)
        else -> stringResource(R.string.graphs_pace_target_level)
    }
    is PaceFact.RateNeeded -> stringResource(R.string.graphs_pace_rate, String.format(Locale.US, "%.1f", fact.rate))
    is PaceFact.Before -> stringResource(R.string.graphs_pace_before, fact.runs, fact.overs)
    PaceFact.SameStage -> stringResource(R.string.graphs_pace_same_stage)
}

@Composable
private fun stageText(stage: PaceStage, chart: PaceChart): String {
    val other = chart.other
    return if (other != null && stage.other != null) {
        pluralStringResource(
            R.plurals.graphs_pace_spoken_two, stage.over, stage.over, chart.lead.name, stage.lead, other.name, stage.other,
        )
    } else {
        pluralStringResource(R.plurals.graphs_pace_spoken, stage.over, stage.over, chart.lead.name, stage.lead)
    }
}

private val PLOT_TOP = 32.dp
private val PLOT_HEIGHT = 120.dp
private val PLOT_EDGE = 9.dp
private val AXIS_TOP = 10.dp
private val GROUND_LINE = 2.dp
private val LABEL_GAP = 12.dp
private val SAMPLE = 3.dp
private val END_DOT = 8.dp
private val TARGET_DOT = 7.dp

/** Where along the other side's line its name may go, best first. */
private val OTHER_ANCHORS = listOf(0.7f, 0.5f, 0.85f, 0.3f, 1f)

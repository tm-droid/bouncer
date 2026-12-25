package com.tanush.bouncer.ui.components.premium

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.textSizedWidth
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Runs in each over as one bouncing ball: the app's own picture of an innings. Two innings are two lines on
 * one scale, and they scroll together, so the same over of each is always in the same place.
 */
@Composable
internal fun OverBounceCard(chart: BounceChart, modifier: Modifier = Modifier) {
    ChartCard(bouncesTitle(chart), bouncesFact(chart), modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            // Wide enough for a two-figure over in bold at the reader's text size.
            val narrowest = textSizedWidth(NARROWEST, BouncerThemeV2.typography.numeric.fontSize)
            val room = (maxWidth - CARD_INSET * 2).value
            val slot = slotWidth(room, chart.slots, narrowest.value, maxOf(WIDEST, narrowest).value).dp
            // Past the end: the line opens on the over being bowled, and layout brings the figure back in range.
            val scroll = rememberScrollState(if (chart.live) Int.MAX_VALUE else 0)
            FollowTheOver(scroll, chart.live)
            BounceLines(chart, slot, Modifier.horizontalScroll(scroll).padding(horizontal = CARD_INSET).widthIn(min = room.dp))
        }
    }
}

/** [modifier] goes on each line and not round them all, so that the names above them stay put. */
@Composable
private fun BounceLines(chart: BounceChart, slot: Dp, modifier: Modifier) {
    Column {
        chart.rows.forEachIndexed { index, row ->
            if (index > 0) Spacer(Modifier.height(ROW_GAP))
            if (chart.rows.size > 1 || row.secondInnings) RowName(row)
            BounceLine(chart, row, slot, modifier)
        }
    }
}

@Composable
private fun bouncesTitle(chart: BounceChart): String =
    if (chart.each == 1) stringResource(R.string.graphs_overs_title) else stringResource(R.string.graphs_overs_title_many, chart.each)

@Composable
private fun bouncesFact(chart: BounceChart): String {
    val wickets = chart.rows.any { row -> row.bounces.any { it.wickets > 0 } }
    return stringResource(if (wickets) R.string.graphs_overs_fact_wickets else R.string.graphs_overs_fact)
}

/** A reader who is on the latest over stays on it when the next one starts. One who scrolled back is left there. */
@Composable
private fun FollowTheOver(scroll: ScrollState, live: Boolean) {
    LaunchedEffect(scroll, live) {
        if (!live) return@LaunchedEffect
        var end = scroll.maxValue
        snapshotFlow { scroll.maxValue }.collect { newEnd ->
            if (scroll.value >= end) scroll.scrollTo(newEnd)
            end = newEnd
        }
    }
}

@Composable
private fun RowName(row: BounceRow) {
    val colors = BouncerThemeV2.colors
    Text(
        text = if (row.secondInnings) stringResource(R.string.graphs_overs_second_innings, row.name) else row.name,
        style = BouncerThemeV2.typography.titleSmall,
        color = if (row.lead) colors.onSurface else colors.textSecondary,
        modifier = Modifier.padding(horizontal = CARD_INSET),
    )
}

@Composable
private fun BounceLine(chart: BounceChart, row: BounceRow, slot: Dp, modifier: Modifier) {
    val inks = rememberChartInks()
    val text = rememberChartText()
    val rising = row.bounces.lastOrNull { it.live }
    val ball = animateFloatAsState(
        targetValue = rising?.runs?.toFloat() ?: 0f,
        animationSpec = if (BouncerMotion.reducedMotionEnabled) snap() else BouncerMotion.Springs.noBounce(),
        label = "ballHeight",
    )
    val plot = if (chart.rows.size > 1) SMALL_PLOT else PLOT
    val figures = text.axisHeight() + FIGURE_ROOM
    val wickets = if (row.bounces.any { it.wickets > 0 }) WICKET_ROOM + text.axisHeight() else 0.dp
    Box(
        modifier
            .height(figures + plot + BOUNCE_AXIS_TOP + text.axisHeight() + wickets)
            .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = row.bounces.size) }
            .drawWithCache {
                val layout = layoutBounces(chart, row, BounceSpace(slot.toPx(), (figures + plot).toPx(), plot.toPx()), text)
                onDrawBehind { drawBounces(layout, inks, row.lead, ball.value) }
            },
    ) {
        SpokenOvers(chart, row, slot, Modifier.width(slot * chart.slots))
    }
}

/** An invisible box over each bounce, so that the overs are heard one at a time and in order. */
@Composable
private fun SpokenOvers(chart: BounceChart, row: BounceRow, slot: Dp, modifier: Modifier) {
    Row(modifier.fillMaxHeight()) {
        var next = 0
        row.bounces.forEachIndexed { index, bounce ->
            val place = chart.slotOf(bounce)
            if (place > next) Spacer(Modifier.width(slot * (place - next)))
            next = place + 1
            val words = spokenBounce(bounce)
            Spacer(
                Modifier.width(slot).fillMaxHeight().semantics {
                    contentDescription = words
                    collectionItemInfo = CollectionItemInfo(rowIndex = 0, rowSpan = 1, columnIndex = index, columnSpan = 1)
                },
            )
        }
    }
}

@Composable
private fun spokenBounce(bounce: Bounce): String {
    val over = when {
        bounce.from != bounce.to -> stringResource(R.string.graphs_overs_range, bounce.from, bounce.to)
        bounce.live -> stringResource(R.string.graphs_overs_spoken_live, bounce.to)
        else -> stringResource(R.string.winprob_over_label, bounce.to.toString())
    }
    val runs = pluralStringResource(R.plurals.scorecard_wagon_runs, bounce.runs, bounce.runs)
    val wickets = if (bounce.wickets > 0) pluralStringResource(R.plurals.feed_wickets, bounce.wickets, bounce.wickets) else null
    return listOfNotNull(over, runs, wickets).joinToString(", ")
}

private val WIDEST = 64.dp
private val NARROWEST = 34.dp
private val PLOT = 92.dp
private val SMALL_PLOT = 72.dp
private val ROW_GAP = 18.dp
private val FIGURE_ROOM = 14.dp
private val WICKET_ROOM = 11.dp

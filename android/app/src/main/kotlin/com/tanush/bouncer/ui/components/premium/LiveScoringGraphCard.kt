package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.ui.components.isLargeFont
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.FlowRow
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.util.Locale

/**
 * The worm's two innings, cumulative score per completed over. Team 1 batted first, so once
 * [team2Scores] has anything in it that is the innings being played.
 */
data class LiveScoringData(
    val team1Name: String,
    val team2Name: String,
    val team1Scores: List<Int>,
    val team2Scores: List<Int>,
    /** Completed overs of the innings being played. */
    val currentOver: Int,
    /** Null when a projection would say nothing: a chase, a finished match, a Test. */
    val projectedScore: Int?,
    val totalOvers: Int = 20,
    /** The match's shared chart pair — see `rememberMatchChartColors`. */
    val team1Color: Color,
    val team2Color: Color,
    val isLive: Boolean = false,
    /** The server's figure for a live chase; null draws no requirement. */
    val requiredRunRate: Double? = null,
    val runsNeeded: Int? = null,
    val ballsLeft: Int? = null,
    /** The second side is batting, whether or not it has a completed over to draw. */
    val chasing: Boolean = team2Scores.isNotEmpty(),
    /** The live score, which runs ahead of the last completed over on the chart. */
    val currentScore: Int = (if (chasing) team2Scores else team1Scores).lastOrNull() ?: 0,
) {
    val battingName: String get() = if (chasing) team2Name else team1Name
    val battingScores: List<Int> get() = if (chasing) team2Scores else team1Scores
    val maxOvers: Int get() = maxOf(team1Scores.size, team2Scores.size, totalOvers)
}

/** Run progression by over. The innings being played is the heavier line and carries the marker. */
@Composable
fun LiveScoringGraphCard(
    scoringData: LiveScoringData,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(scoringData) {
        progress.animateTo(1f, tween(durationMillis = DRAW_MS, easing = FastOutSlowInEasing))
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = BouncerThemeV2.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = BouncerThemeV2.colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text(
                text = stringResource(R.string.live_run_progression_by_over),
                style = BouncerThemeV2.typography.titleMedium,
                color = BouncerThemeV2.colors.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                LegendItem(scoringData.team1Color, scoringData.team1Name, scoringData.team1Scores.lastOrNull())
                LegendItem(scoringData.team2Color, scoringData.team2Name, scoringData.team2Scores.lastOrNull())
            }
            Spacer(modifier = Modifier.height(16.dp))
            WormChart(scoringData, progress = { progress.value })
            Spacer(modifier = Modifier.height(8.dp))
            OverAxisLabels(maxOvers = scoringData.maxOvers, modifier = Modifier.padding(horizontal = CHART_INSET))
            if (scoringData.isLive) {
                Spacer(modifier = Modifier.height(14.dp))
                LiveFigures(scoringData)
            }
        }
    }
}

@Composable
private fun WormChart(data: LiveScoringData, progress: () -> Float) {
    val colors = BouncerThemeV2.colors
    val grid = colors.divider
    // A projection is not a result, so it is not drawn in the result green.
    val projectionColor = colors.textSecondary
    val core = colors.surface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .clip(BouncerThemeV2.shapes.medium)
            .background(colors.surfaceVariant)
            .padding(CHART_INSET),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = WormScale(
                maxOvers = data.maxOvers,
                maxScore = (data.team1Scores + data.team2Scores + listOfNotNull(data.projectedScore)).maxOrNull() ?: 0,
            )
            drawGrid(scale, grid)
            if (data.chasing) drawInnings(data.team1Scores, scale, data.team1Color, FINISHED_STROKE_DP)
            val batting = if (data.chasing) data.team2Color else data.team1Color
            val shown = data.battingScores.take((data.battingScores.size * progress()).toInt().coerceAtLeast(1))
            drawInnings(shown, scale, batting, BATTING_STROKE_DP)
            shown.lastOrNull()?.let { score ->
                val end = with(scale) { point(shown.size, score) }
                drawCircle(color = batting, radius = 6.dp.toPx(), center = end)
                drawCircle(color = core, radius = 3.dp.toPx(), center = end)
            }
            data.projectedScore?.let { total ->
                val y = with(scale) { point(0, total) }.y
                drawLine(projectionColor, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = DASH)
            }
        }
        data.projectedScore?.let { ProjectedLabel(it, Modifier.align(Alignment.TopEnd)) }
    }
}

@Composable
private fun ProjectedLabel(total: Int, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    Text(
        text = stringResource(R.string.graph_projected_score, total),
        style = BouncerThemeV2.typography.labelMedium,
        color = colors.onSurface,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.surface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** Over and score to a place on the canvas. Over 0 is the left edge: every innings starts at 0 for 0. */
private class WormScale(val maxOvers: Int, maxScore: Int) {
    private val top = maxScore.coerceAtLeast(1)

    fun DrawScope.point(over: Int, score: Int) =
        Offset(size.width * over / maxOvers.coerceAtLeast(1), size.height - size.height * score / top)
}

private fun DrawScope.drawGrid(scale: WormScale, color: Color) {
    for (i in 0..GRID_LINES) {
        val y = size.height * i / GRID_LINES
        drawLine(color, Offset(0f, y), Offset(size.width, y), 0.5.dp.toPx(), pathEffect = DASH)
    }
    overTicks(scale.maxOvers).forEach { over ->
        val x = with(scale) { point(over, 0) }.x
        drawLine(color, Offset(x, 0f), Offset(x, size.height), 0.5.dp.toPx())
    }
}

private fun DrawScope.drawInnings(scores: List<Int>, scale: WormScale, color: Color, strokeDp: Float) {
    if (scores.isEmpty()) return
    val line = Path().apply {
        val start = with(scale) { point(0, 0) }
        moveTo(start.x, start.y)
        scores.forEachIndexed { index, score ->
            val p = with(scale) { point(index + 1, score) }
            lineTo(p.x, p.y)
        }
    }
    drawPath(line, color, style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round))
}

/** The innings being played, in figures. A finished match has none: its totals are in the legend. */
@Composable
private fun LiveFigures(data: LiveScoringData) {
    val figures = buildList {
        add(LiveFigure(R.string.common_current_over, data.currentOver.toString(), stringResource(R.string.graph_of_overs, data.totalOvers)))
        add(LiveFigure(R.string.live_current_score, data.currentScore.toString(), data.battingName))
        data.requiredRunRate?.let { rate ->
            val needed = requirementText(data.runsNeeded, data.ballsLeft)
            add(LiveFigure(R.string.live_required_rr, String.format(Locale.US, "%.2f", rate), needed))
        }
    }
    if (isLargeFont()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            figures.forEach { ScoringStatItem(it, Alignment.Start) }
        }
    } else {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            figures.forEach { ScoringStatItem(it, Alignment.CenterHorizontally, Modifier.weight(1f)) }
        }
    }
}

private class LiveFigure(@param:StringRes val label: Int, val value: String, val subtext: String)

@Composable
private fun requirementText(runs: Int?, balls: Int?): String = when {
    runs == null -> ""
    balls == null -> pluralStringResource(R.plurals.graph_required_runs, runs, runs)
    else -> pluralStringResource(R.plurals.graph_required_from, balls, runs, balls)
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    score: Int?,
) {
    val colors = BouncerThemeV2.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = label,
            style = BouncerThemeV2.typography.labelLarge,
            color = colors.onSurface,
            fontWeight = FontWeight.Medium,
        )

        if (score != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "($score)",
                style = BouncerThemeV2.typography.numericSmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun ScoringStatItem(figure: LiveFigure, alignment: Alignment.Horizontal, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val textAlign = if (alignment == Alignment.Start) TextAlign.Start else TextAlign.Center
    Column(modifier = modifier, horizontalAlignment = alignment) {
        Text(stringResource(figure.label), style = typography.labelMedium, color = colors.textSecondary, textAlign = textAlign)
        Text(figure.value, style = typography.scoreMedium, color = colors.onSurface, fontWeight = FontWeight.Bold)
        if (figure.subtext.isNotEmpty()) {
            Text(figure.subtext, style = typography.labelSmall, color = colors.textSecondary, textAlign = textAlign)
        }
    }
}

private val CHART_INSET = 16.dp
private val DASH = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
private const val DRAW_MS = 900
private const val GRID_LINES = 4
private const val FINISHED_STROKE_DP = 2f
private const val BATTING_STROKE_DP = 3f

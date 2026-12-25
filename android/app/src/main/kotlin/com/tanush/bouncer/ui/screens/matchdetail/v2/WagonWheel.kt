package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.WagonWheel
import com.tanush.bouncer.ui.components.premium.ChartCard
import com.tanush.bouncer.ui.components.premium.PlacedText
import com.tanush.bouncer.ui.components.premium.drawPlaced
import com.tanush.bouncer.ui.components.premium.rememberChartInks
import com.tanush.bouncer.ui.components.premium.rememberChartText
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.components.v2.textSizedWidth
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlin.math.cos
import kotlin.math.sin

/** Octants in a wheel, as the server validates them. */
internal const val WAGON_ZONES = 8
private const val ZONE_SWEEP = 360f / WAGON_ZONES

// Compose measures an arc clockwise from three o'clock; the zones run clockwise from the top.
private const val TOP = -90f
private const val LABEL_RADIUS = 0.68f
private const val MIN_FILL = 0.1f

/** The strongest slice still has to carry a figure in the text colour, which is white on a dark card. */
private const val MAX_FILL = 0.7f
private const val MAX_FILL_DARK = 0.45f
private val WHEEL_SIZE = 132.dp
private val LARGEST_WHEEL = 200.dp
private val WHEEL_ROOM = 24.dp
private val LINE = 1.5.dp

/**
 * The wheels to show for one innings: that innings' batters who scored, in the order the server
 * holds them. A wheel whose zones are not the eight the drawing expects, or do not add up to the
 * runs it claims to cover, is left out — it would be a picture of something else.
 */
internal fun wagonWheelsFor(wagon: List<WagonWheel>, inningsNumber: Int): List<WagonWheel> =
    wagon.filter { w ->
        w.innings == inningsNumber && w.runs > 0 && w.name.isNotBlank() &&
            w.zones.size == WAGON_ZONES && w.zones.all { it >= 0 } && w.zones.sum() == w.runs
    }

/** How strongly each zone is filled, 0..1 against the batter's own busiest zone. */
internal fun zoneWeights(zones: List<Int>): List<Float> {
    val most = zones.maxOrNull()?.takeIf { it > 0 } ?: return zones.map { 0f }
    return zones.map { it.toFloat() / most }
}

/** Where a zone sits, in words, for a reader who cannot see the wheel. Index 0 is zone 1. */
private val ZONE_WORDS = listOf(
    "behind the wicket, right", "square, right", "wide of straight, right", "straight, right",
    "straight, left", "wide of straight, left", "square, left", "behind the wicket, left",
)

/**
 * Where one innings' batters hit their runs: a wheel each, left and right as the ground lies with the
 * bowler's end at the bottom. [lead] is whether they are the side the charts draw in gold.
 */
@Composable
internal fun WagonWheelsCard(title: String, wheels: List<WagonWheel>, lead: Boolean, modifier: Modifier = Modifier) {
    ChartCard(title, stringResource(R.string.graphs_wagon_fact), modifier) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = CARD_INSET),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            // A name on two lines keeps its wheel level with the others.
            verticalAlignment = Alignment.Bottom,
        ) {
            itemsIndexed(wheels, key = { index, wheel -> "wagon_${index}_${wheel.innings}" }) { _, wheel -> Wheel(wheel, lead) }
        }
        Text(
            text = stringResource(R.string.scorecard_wagon_source),
            style = BouncerThemeV2.typography.labelMedium,
            color = BouncerThemeV2.colors.textSecondary,
            modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 12.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun Wheel(wheel: WagonWheel, lead: Boolean) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    val inks = rememberChartInks()
    val text = rememberChartText()
    val busiest = wheel.zones.indices.maxByOrNull { wheel.zones[it] } ?: 0
    val description = stringResource(R.string.scorecard_wagon_description, wheel.name, wheel.zones[busiest], ZONE_WORDS[busiest])
    val across = textSizedWidth(WHEEL_SIZE, typography.numericSmall.fontSize).coerceAtMost(LARGEST_WHEEL)
    val fill = if (lead) colors.gold else colors.track
    val most = if (colors.isDark) MAX_FILL_DARK else MAX_FILL
    Column(Modifier.width(across + WHEEL_ROOM), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(wheel.name, style = typography.titleSmall, color = colors.onSurface, textAlign = TextAlign.Center)
        // What the wheel covers: the snapshot's own figures, not the scorecard's.
        RunsAndBalls(wheel.runs.toString(), wheel.balls.toString(), Modifier.padding(bottom = 8.dp))
        Canvas(Modifier.size(across).semantics { contentDescription = description }) {
            val weights = zoneWeights(wheel.zones)
            wheel.zones.forEachIndexed { zone, runs ->
                if (runs > 0) {
                    drawSlice(zone, fill.copy(alpha = MIN_FILL + (most - MIN_FILL) * weights[zone]))
                    val label = text.axis(runs.toString())
                    val at = onWheel(zone + HALF, LABEL_RADIUS) - Offset(label.size.width / 2f, label.size.height / 2f)
                    drawPlaced(PlacedText(label, at), inks.ink)
                }
                drawLine(inks.grid, center, onWheel(zone.toFloat(), 1f), LINE.toPx())
            }
            drawCircle(inks.grid, style = Stroke(LINE.toPx()))
        }
    }
}

private fun DrawScope.drawSlice(zone: Int, color: Color) {
    val across = size.minDimension
    drawArc(
        color = color,
        startAngle = TOP + zone * ZONE_SWEEP,
        sweepAngle = ZONE_SWEEP,
        useCenter = true,
        topLeft = center - Offset(across / 2, across / 2),
        size = Size(across, across),
    )
}

/** The point [zones] slices round from the top and [out] of the way from the middle to the rim. */
private fun DrawScope.onWheel(zones: Float, out: Float): Offset {
    val angle = Math.toRadians((TOP + zones * ZONE_SWEEP).toDouble())
    val reach = size.minDimension / 2 * out
    return center + Offset((reach * cos(angle)).toFloat(), (reach * sin(angle)).toFloat())
}

private const val HALF = 0.5f

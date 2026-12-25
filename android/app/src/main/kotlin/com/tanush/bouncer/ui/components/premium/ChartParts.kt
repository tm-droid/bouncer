package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerColorsV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.BouncerTypographyV2

/**
 * A chart on a card: what it says in a heading, one sentence for someone who does not follow cricket's
 * figures, then the chart. The chart pads its own sides, because some of them scroll to the card's edge.
 */
@Composable
internal fun ChartCard(title: String, fact: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    BouncerCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 16.dp, bottom = 16.dp)) {
            Text(title, style = typography.titleMedium, color = colors.onSurface, modifier = Modifier.semantics { heading() })
            if (fact != null) {
                Text(fact, style = typography.bodySmall, color = colors.textSecondary, modifier = Modifier.padding(top = 2.dp))
            }
        }
        content()
    }
}

/**
 * The two colours every chart uses. Gold is the side batting now, or the side that won, and grey is the
 * other one. Team colours had to be learnt again on every card, and two reds in one match said nothing.
 */
internal class ChartInks(colors: BouncerColorsV2) {
    val lead: Color = colors.batting
    val other: Color = colors.track
    val leadFill: Color = colors.gold.copy(alpha = if (colors.isDark) DARK_FILL else LIGHT_FILL)
    val otherFill: Color = colors.track.copy(alpha = LIGHT_FILL)
    val grid: Color = colors.hairline
    val card: Color = colors.surface
    val ink: Color = colors.onSurface
    val quiet: Color = colors.textSecondary
    val wicket: Color = colors.wicketBall
}

@Composable
internal fun rememberChartInks(): ChartInks {
    val colors = BouncerThemeV2.colors
    return remember(colors) { ChartInks(colors) }
}

/** The text of a chart, measured in its three sizes. */
internal class ChartText(private val measurer: TextMeasurer, private val type: BouncerTypographyV2) {
    /** An over, a percentage: quiet, 14sp. */
    fun axis(text: String): TextLayoutResult = measurer.measure(text, type.numericSmall)

    /** A name or an event written on the chart itself. */
    fun label(text: String): TextLayoutResult = measurer.measure(text, type.labelMedium.copy(fontWeight = FontWeight.Bold))

    /** The figure a mark stands for. */
    fun figure(text: String): TextLayoutResult = measurer.measure(text, type.numeric.copy(fontWeight = FontWeight.ExtraBold))
}

@Composable
internal fun rememberChartText(): ChartText {
    val measurer = rememberTextMeasurer(cacheSize = TEXT_CACHE)
    val type = BouncerThemeV2.typography
    return remember(measurer, type) { ChartText(measurer, type) }
}

/** How tall one line of axis text is at the reader's font size. */
@Composable
internal fun ChartText.axisHeight(): Dp = with(LocalDensity.current) { axis("0").size.height.toDp() }

/** [marks] under a chart, each centred on its own place and dropped where two would touch. */
internal fun CacheDrawScope.axisRow(marks: List<AxisMark>, text: ChartText, top: Float, x: (Float) -> Float): List<PlacedText> {
    val measured = marks.map { text.axis(it.text) }
    val lefts = axisLefts(marks.map { x(it.overs) }, measured.map { it.size.width.toFloat() }, size.width, AXIS_GAP.toPx())
    return measured.zip(lefts).mapNotNull { (layout, left) -> left?.let { PlacedText(layout, Offset(it, top)) } }
}

internal class PlacedText(val layout: TextLayoutResult, val at: Offset)

/** [halo] is the card's colour around the letters, so that a line behind them does not cut through. */
internal fun DrawScope.drawPlaced(text: PlacedText, ink: Color, halo: Color? = null) {
    if (halo != null) {
        drawText(text.layout, halo, text.at, drawStyle = Stroke(width = HALO.toPx(), join = StrokeJoin.Round))
    }
    drawText(text.layout, ink, text.at, drawStyle = Fill)
}

/** One line through [points]. [dotted] is for a line that is only there to compare with. */
internal fun DrawScope.drawChartLine(points: List<Offset>, color: Color, dotted: Boolean = false) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    val dots = if (dotted) PathEffect.dashPathEffect(floatArrayOf(1f, DOT_GAP.toPx())) else null
    val width = if (dotted) DOT.toPx() else LINE.toPx()
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dots))
}

private val LINE = 4.5.dp
private val DOT = 4.dp
private val DOT_GAP = 9.dp
private val HALO = 6.dp
private val AXIS_GAP = 8.dp
private const val LIGHT_FILL = 0.18f
private const val DARK_FILL = 0.2f
private const val TEXT_CACHE = 128

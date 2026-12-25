package com.tanush.bouncer.ui.components.premium

import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.White

/** One over's [slot], the line's [ground] and the [plot] above it, in pixels. */
internal class BounceSpace(val slot: Float, val ground: Float, val plot: Float)

internal class DrawnBounce(
    val bounce: Bounce,
    val left: Float,
    val runs: TextLayoutResult,
    val over: TextLayoutResult,
    val wicket: TextLayoutResult?,
)

internal class BounceLayout(val space: BounceSpace, val lift: Float, val drawn: List<DrawnBounce>)

internal fun CacheDrawScope.layoutBounces(chart: BounceChart, row: BounceRow, space: BounceSpace, text: ChartText): BounceLayout {
    val drawn = row.bounces.map { bounce ->
        DrawnBounce(
            bounce = bounce,
            left = chart.slotOf(bounce) * space.slot,
            runs = text.figure(bounce.runs.toString()),
            over = text.axis(bounce.to.toString()),
            wicket = if (bounce.wickets > 0) text.label(if (bounce.wickets == 1) "W" else "${bounce.wickets}W") else null,
        )
    }
    return BounceLayout(space, liftPerRun(chart.mostRuns, space.plot, HIGHEST_RUN.toPx()), drawn)
}

internal fun DrawScope.drawBounces(layout: BounceLayout, inks: ChartInks, lead: Boolean, ballRuns: Float) {
    val ground = layout.space.ground
    drawLine(inks.grid, Offset(0f, ground), Offset(size.width, ground), GROUND_LINE.toPx())
    layout.drawn.forEach { drawn ->
        val figure = if (drawn.bounce.live) {
            drawRising(drawn, layout, inks, lead, ballRuns)
        } else {
            drawLanded(drawn, layout, inks, lead)
        }
        drawCentred(drawn.runs, figure.x, figure.y - drawn.runs.size.height, if (lead) inks.ink else inks.quiet)
        val under = ground + BOUNCE_AXIS_TOP.toPx()
        drawCentred(drawn.over, figure.x, under, inks.quiet)
        drawn.wicket?.let { drawWicket(it, figure.x, under + drawn.over.size.height + WICKET_TOP.toPx(), inks) }
    }
}

/** An over that is done, as a whole bounce. Returns the foot of the figure over it. */
private fun DrawScope.drawLanded(drawn: DrawnBounce, layout: BounceLayout, inks: ChartInks, lead: Boolean): Offset {
    val space = layout.space
    val lift = layout.lift * drawn.bounce.runs
    drawBounce(bounceArc(drawn.left, space.slot, space.ground, lift), inks, lead, filled = true)
    return Offset(drawn.left + space.slot * HALF, space.ground - lift - FIGURE_GAP.toPx())
}

/** The over being bowled: the ball on its way up, as high as it has scored. */
private fun DrawScope.drawRising(drawn: DrawnBounce, layout: BounceLayout, inks: ChartInks, lead: Boolean, runs: Float): Offset {
    val space = layout.space
    val lift = layout.lift * runs
    val arc = risingArc(drawn.left, space.slot, space.ground, lift)
    drawBounce(arc, inks, lead, filled = false)
    drawCircle(inks.ink, BALL.toPx(), arc.end)
    return Offset(drawn.left + space.slot * BALL_AT, space.ground - lift - BALL.toPx() - BALL_GAP.toPx())
}

private fun DrawScope.drawBounce(arc: Arc, inks: ChartInks, lead: Boolean, filled: Boolean) {
    val path = Path().apply {
        moveTo(arc.start.x, arc.start.y)
        cubicTo(arc.pull1.x, arc.pull1.y, arc.pull2.x, arc.pull2.y, arc.end.x, arc.end.y)
    }
    if (filled) drawPath(path, if (lead) inks.leadFill else inks.otherFill)
    drawPath(path, if (lead) inks.lead else inks.other, style = Stroke(LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawCentred(text: TextLayoutResult, x: Float, top: Float, ink: Color) {
    drawPlaced(PlacedText(text, Offset(x - text.size.width / 2f, top)), ink)
}

/** The red ball of a wicket. Two in an over make it a little wider, for "2W". */
private fun DrawScope.drawWicket(text: TextLayoutResult, x: Float, top: Float, inks: ChartInks) {
    val height = text.size.height + WICKET_PAD.toPx()
    val width = maxOf(height, text.size.width + WICKET_PAD.toPx() * 2)
    drawRoundRect(inks.wicket, Offset(x - width / 2, top), Size(width, height), CornerRadius(height / 2))
    drawCentred(text, x, top + WICKET_PAD.toPx() / 2, White)
}

/** Between the ground and the number of the over. */
internal val BOUNCE_AXIS_TOP = 10.dp
private val HIGHEST_RUN = 4.4.dp
private val FIGURE_GAP = 5.dp
private val WICKET_TOP = 6.dp
private val WICKET_PAD = 4.dp
private val GROUND_LINE = 2.dp
private val LINE = 4.dp
private val BALL = 8.dp
private val BALL_GAP = 4.dp
private const val HALF = 0.5f

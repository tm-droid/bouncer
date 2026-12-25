package com.tanush.bouncer.ui.components.premium

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class OverBouncesTest {

    private fun chart(overs: Int, each: Int = 1) =
        BounceChart(listOf(BounceRow("A", false, true, (1..overs).map { Bounce(it, it, 8, 0) })), each, live = false)

    @Test
    fun `one over is not stretched, five and twenty fill the card, fifty scroll`() {
        val width = { overs: Int -> slotWidth(300f, chart(overs).slots, narrowest = 34f, widest = 64f) }
        assertEquals(64f, width(1), 0f)
        assertEquals(60f, width(5), 0f)
        assertEquals(34f, width(20), 0f)
        assertEquals(34f * 50, width(50) * chart(50).slots, 0f)
    }

    @Test
    fun `an over the record misses keeps its place`() {
        val row = BounceRow("A", false, true, listOf(Bounce(1, 1, 4, 0), Bounce(4, 4, 6, 1)))
        val chart = BounceChart(listOf(row), each = 1, live = false)
        assertEquals(4, chart.slots)
        assertEquals(listOf(0, 3), row.bounces.map(chart::slotOf))
    }

    @Test
    fun `ten overs of a Test are one place`() {
        val row = BounceRow("A", false, true, listOf(Bounce(1, 10, 31, 1), Bounce(11, 20, 28, 0), Bounce(21, 24, 9, 0)))
        assertEquals(3, BounceChart(listOf(row), each = 10, live = false).slots)
    }

    @Test
    fun `the biggest over fills the height, but a quiet innings does not look like a loud one`() {
        assertEquals(92f, liftPerRun(23, 92f, 4.4f) * 23, 0.001f)
        assertEquals(4.4f, liftPerRun(6, 92f, 4.4f), 0f)
        assertEquals("nothing scored yet", 4.4f, liftPerRun(0, 92f, 4.4f), 0f)
    }

    @Test
    fun `a bounce tops out exactly at its runs`() {
        val arc = bounceArc(left = 64f, width = 64f, ground = 100f, lift = 40f)
        // Half way along a cubic: an eighth of each end and three eighths of each pull.
        val top = (arc.start + arc.end) * 0.125f + (arc.pull1 + arc.pull2) * 0.375f
        assertEquals(96f, top.x, 0.01f)
        assertEquals(60f, top.y, 0.01f)
    }

    @Test
    fun `the over being bowled ends with the ball in the air`() {
        assertEquals(Offset(100f * BALL_AT, 60f), risingArc(left = 0f, width = 100f, ground = 100f, lift = 40f).end)
    }
}

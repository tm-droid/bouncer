package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.CommentaryEntry
import com.tanush.bouncer.models.TimelineEventType
import org.junit.Assert.assertEquals
import org.junit.Test

class MeaningfulLinesTest {

    private fun ball(text: String, ball: String, key: Double, innings: Int = 1, extra: String? = null) =
        CommentaryEntry(text, TimelineEventType.OTHER, ball = ball, sortKey = key, innings = innings, extra = extra)

    @Test
    fun `a wide and the ball after it are two lines`() {
        val lines = meaningfulLines(
            listOf(ball("Starc to Gill, FOUR", "8.4", 2.0), ball("Starc to Gill, wide down leg", "8.4", 1.0, extra = "WIDE")),
        )
        assertEquals(2, lines.size)
    }

    @Test
    fun `the same ball of two innings is two lines`() {
        val lines = meaningfulLines(
            listOf(ball("Bumrah to Head, no run", "0.1", 9.0, innings = 2), ball("Starc to Gill, one run", "0.1", 1.0)),
        )
        assertEquals(2, lines.size)
    }

    @Test
    fun `a stoppage is named, and a team is not tea`() {
        assertEquals(R.string.commentary_paused_tea, commentaryPausedMessage("Day 2: Tea"))
        assertEquals(R.string.commentary_paused_bad_light, commentaryPausedMessage("Day 2: Bad Light"))
        assertEquals(R.string.commentary_paused_lunch, commentaryPausedMessage("Day 1: Lunch Break"))
        assertEquals(R.string.commentary_waiting, commentaryPausedMessage("The teams are out in the middle"))
    }
}

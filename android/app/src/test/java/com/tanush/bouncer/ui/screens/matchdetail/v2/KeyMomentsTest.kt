package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.ui.components.HighlightMoment
import com.tanush.bouncer.ui.components.KeyMomentType
import com.tanush.bouncer.ui.components.orderedKeyMoments
import com.tanush.bouncer.ui.components.overLabel
import com.tanush.bouncer.ui.components.swingPointsBetween
import org.junit.Assert.assertEquals
import org.junit.Test

/** Key moments carry the real probability swing, never an invented score (audit C8). */
class KeyMomentsTest {

    @Test
    fun `the largest swing reads first, and one with no swing reads last`() {
        val a = HighlightMoment(3f, "Wicket", KeyMomentType.WICKET, 0.4f, -5)
        val b = HighlightMoment(9f, "Wicket", KeyMomentType.WICKET, 0.2f, -20)
        val c = HighlightMoment(1f, "Wicket", KeyMomentType.WICKET, 0.5f, null)
        val d = HighlightMoment(12f, "16 runs off the over", KeyMomentType.BIG_OVER, 0.3f, 10)
        assertEquals(listOf(b, d, a, c), orderedKeyMoments(listOf(a, b, c, d)))
    }

    @Test
    fun `swing rounds to whole points`() {
        assertEquals(12, swingPointsBetween(0.40f, 0.52f))
        assertEquals(-3, swingPointsBetween(0.505f, 0.475f))
    }

    @Test
    fun `an over reads as a scoreboard writes it`() {
        assertEquals("13", overLabel(13f))
        assertEquals("12.3", overLabel(12.3f))
    }
}

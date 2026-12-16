package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.WinProbabilityPoint
import com.tanush.bouncer.ui.components.HighlightMoment
import com.tanush.bouncer.ui.components.KeyMomentType
import com.tanush.bouncer.ui.components.orderedKeyMoments
import com.tanush.bouncer.ui.components.overLabel
import com.tanush.bouncer.ui.components.premium.probabilityY
import com.tanush.bouncer.ui.components.swingPointsBetween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Graphs tab's key moments carry the real probability swing, never an invented score (audit C8). */
class KeyMomentsTest {

    private fun point(over: Float, team1: Float, event: String? = null) =
        WinProbabilityPoint(over = over, team1Probability = team1, team2Probability = 1f - team1, keyEvent = event)

    @Test
    fun `a moment's swing is the change in the first side's chance, in percentage points`() {
        val moments = buildKeyMoments(
            listOf(point(4f, 0.52f), point(5f, 0.40f, "Wicket"), point(6f, 0.41f), point(7f, 0.58f, "18 runs off the over")),
        )
        assertEquals(2, moments.size)
        assertEquals(-12, moments[0].swingPoints)
        assertEquals(0.40f, moments[0].team1Probability, 0.0001f)
        assertEquals(17, moments[1].swingPoints)
    }

    @Test
    fun `the first reading has no earlier one to swing from`() {
        val moments = buildKeyMoments(listOf(point(1f, 0.30f, "Wicket"), point(2f, 0.35f)))
        assertNull(moments.single().swingPoints)
    }

    @Test
    fun `the history's event names map to their kind, a big over before a fifty`() {
        assertEquals(KeyMomentType.WICKET, momentTypeFor("Wicket"))
        assertEquals(KeyMomentType.WICKET, momentTypeFor("2 wickets"))
        assertEquals(KeyMomentType.BIG_OVER, momentTypeFor("50 runs off the over"))
        assertEquals(KeyMomentType.MILESTONE, momentTypeFor("Kohli half century"))
        assertEquals(KeyMomentType.OTHER, momentTypeFor("Drinks"))
    }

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

    @Test
    fun `the chart plots a 0 to 1 probability across the whole height`() {
        assertEquals(40f, probabilityY(0.6f, 100f), 0.001f)
        assertEquals(100f, probabilityY(0f, 100f), 0.001f)
        assertEquals(0f, probabilityY(1.4f, 100f), 0.001f)
    }
}

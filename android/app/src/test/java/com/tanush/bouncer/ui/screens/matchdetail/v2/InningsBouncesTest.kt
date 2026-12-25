package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.premium.Bounce
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InningsBouncesTest {

    private fun factsOf(overs: List<OverPoint>) = InningsFacts(overs, null)

    @Test
    fun `every over is one bounce, whether there is one or fifty`() {
        listOf(1, 5, 20, 50).forEach { count ->
            val bounces = bouncesOf(factsOf(oversOf(1, "HBH", List(count) { it % 7 })), each = 1)
            assertEquals(count, bounces.size)
            assertEquals((count - 1) % 7, bounces.last().runs)
        }
    }

    @Test
    fun `an over with no figure is a gap, not a maiden`() {
        val overs = oversOf(1, "HBH", listOf(4, 6, 8, 2)).filterNot { it.over == 2 }
        assertEquals(listOf(1, 3, 4), bouncesOf(factsOf(overs), each = 1).map { it.from })
    }

    @Test
    fun `a Test is drawn in tens, the last one as long as it is`() {
        val overs = oversOf(1, "IND", List(24) { 3 }, wickets = { if (it > 12) 2 else 1 })
        assertEquals(
            listOf(Bounce(1, 10, 30, 1), Bounce(11, 20, 30, 1), Bounce(21, 24, 12, 0)),
            bouncesOf(factsOf(overs), each = 10),
        )
    }

    @Test
    fun `the over being bowled is the header's score less the last whole over`() {
        val facts = factsOf(oversOf(2, "MLR", listOf(5, 20)))
        assertEquals(Bounce(3, 3, 8, 1, live = true), liveBounceOf(facts, InningsNow(2, 1, 33, 1, balls = 15), each = 1))
        assertNull("between overs", liveBounceOf(facts, InningsNow(2, 1, 25, 0, balls = 12), each = 1))
        assertNull("over 3 has not reached the history", liveBounceOf(facts, InningsNow(2, 1, 40, 0, balls = 20), each = 1))
    }

    @Test
    fun `ten overs of a Test under way take in the over being bowled`() {
        val facts = factsOf(oversOf(1, "IND", List(13) { 3 }))
        val live = checkNotNull(liveBounceOf(facts, InningsNow(1, 0, 41, 0, balls = 80), each = 10))
        assertEquals(Bounce(11, 14, 11, 0, live = true), live)
        val joined = withLiveOver(listOf(InningsBounces(1, bouncesOf(facts, 10))), InningsBounces(1, listOf(live)))
        assertEquals(listOf(1, 11), joined.single().bounces.map { it.from })
    }

    @Test
    fun `an over the history already has is not replaced by an older score`() {
        val whole = listOf(InningsBounces(1, listOf(Bounce(1, 1, 9, 0))))
        assertEquals(whole, withLiveOver(whole, InningsBounces(1, listOf(Bounce(1, 1, 4, 0, live = true)))))
    }

    @Test
    fun `both innings are shown, the one batting in gold and first`() {
        val card = Scorecard(overs = oversOf(1, "HBH", List(16) { 8 }) + oversOf(2, "MLR", listOf(5, 20)))
        val match = chartMatch("Renegades need 96 runs in 81 balls", second = "33/1", secondOvers = "2.3")
        val chart = checkNotNull(bounceChartOf(match, card, inningsBouncesOf(card, MatchFormat.T20), null))
        assertEquals(listOf("Renegades", "Hurricanes"), chart.rows.map { it.name })
        assertEquals(listOf(true, false), chart.rows.map { it.lead })
        assertEquals(listOf(5, 20, 8), chart.rows.first().bounces.map { it.runs })
        assertTrue(chart.live)
        assertEquals("the longer innings sets the places", 16, chart.slots)
    }

    @Test
    fun `the first over of a match is already a chart`() {
        val match = chartMatch("Hurricanes opt to bat", first = "4/0", firstOvers = "0.3", firstBatting = true)
        val chart = checkNotNull(bounceChartOf(match, Scorecard(), emptyList(), null))
        assertEquals(listOf(Bounce(1, 1, 4, 0, live = true)), chart.rows.single().bounces)
    }

    @Test
    fun `no overs, no chart`() {
        assertNull(bounceChartOf(chartMatch("Renegades won by 8 wickets"), Scorecard(), emptyList(), null))
    }

    @Test
    fun `a Test shows its last two innings and says which are second ones`() {
        val overs = listOf("HBH", "MLR", "HBH").flatMapIndexed { i, team -> oversOf(i + 1, team, List(12) { 3 }) }
        val card = Scorecard(overs = overs)
        val match = chartMatch("Renegades won by an innings and 5 runs", type = "TEST")
        val chart = checkNotNull(bounceChartOf(match, card, inningsBouncesOf(card, MatchFormat.TEST), null))
        assertEquals(10, chart.each)
        assertEquals(setOf("Hurricanes" to true, "Renegades" to false), chart.rows.map { it.name to it.secondInnings }.toSet())
        assertFalse(chart.live)
    }
}

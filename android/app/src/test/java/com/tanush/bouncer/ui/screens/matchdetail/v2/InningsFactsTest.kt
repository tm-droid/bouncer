package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.models.Scorecard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InningsFactsTest {

    @Test
    fun `an over's runs come from the scores either side when the feed left them out`() {
        val facts = InningsFacts(listOf(OverPoint(1, 1, score = 7), OverPoint(1, 2, score = 19), OverPoint(1, 5, score = 40)), null)
        assertEquals(7, facts.runsIn(1))
        assertEquals(12, facts.runsIn(2))
        assertNull("over 4 is missing, so over 5 is unknown", facts.runsIn(5))
        assertNull(facts.runsIn(3))
    }

    @Test
    fun `a wicket counts if either record has it, in the over it fell`() {
        val card = inningsCard("Renegades", "0.4" to "Josh Brown", "1.1" to "Jake McGurk (wk)")
        val facts = InningsFacts(oversOf(2, "MLR", listOf(5, 6, 7), wickets = { if (it >= 3) 3 else 0 }), card)
        assertEquals(listOf(1, 1, 3), (1..3).map(facts::wicketsIn))
        assertEquals(listOf("Josh Brown"), facts.outBetween(0f, 1f))
        assertEquals(listOf("Josh Brown", "Jake McGurk"), facts.outBetween(0f, 2f))
    }

    @Test
    fun `the header's score says which innings it is`() {
        val chase = chartMatch("Renegades need 71 runs in 72 balls", second = "58/1", secondOvers = "4")
        assertEquals(InningsNow(innings = 2, team = 1, runs = 58, wickets = 1, balls = 24), inningsNowOf(chase, null))
        val opening = chartMatch("Hurricanes opt to bat", first = "31/0", firstOvers = "3.2", firstBatting = true)
        assertEquals(InningsNow(innings = 1, team = 0, runs = 31, wickets = 0, balls = 20), inningsNowOf(opening, null))
    }

    @Test
    fun `the side of an innings is found by its code, or by who batted in the other`() {
        val match = chartMatch("Renegades won by 8 wickets")
        val card = Scorecard(overs = oversOf(1, "HBH", listOf(8)) + oversOf(2, "RENEGADE", listOf(9)))
        assertEquals(0, teamOfInnings(match, card, 1))
        assertEquals("its code is nobody's", 1, teamOfInnings(match, card, 2))
        assertNull(teamOfInnings(match, Scorecard(), 1))
        assertNull("a third innings could be either side's", teamOfInnings(match, card, 3))
    }
}

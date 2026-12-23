package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.Scorecard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScorecardMathTest {

    private fun card(first: Pair<String, String>, second: Pair<String, String>) = Scorecard(
        innings = listOf(first, second).map { (score, overs) -> 
            Innings("A", score, overs, emptyList(), emptyList(), emptyList(), extras = "", total = score)
        },
    )

    private val bowledOutEarly = card("150/10" to "18.0", "60/2" to "10.0")

    @Test
    fun `an ODI side out in 18 overs still sets a fifty-over chase`() {
        // 91 from 240 balls. It read 9.10, as if the chase were a T20.
        assertEquals("2.28", calculateRequiredRunRate(bowledOutEarly, 1, ChaseBasis(format = MatchFormat.ODI)))
    }

    @Test
    fun `the server's rate wins, since it knows a shortened chase`() {
        assertEquals("7.40", calculateRequiredRunRate(bowledOutEarly, 1, ChaseBasis("7.40", MatchFormat.ODI)))
    }

    @Test
    fun `a Test and an unknown format have no required rate`() {
        assertNull(calculateRequiredRunRate(bowledOutEarly, 1, ChaseBasis("7.40", MatchFormat.TEST)))
        assertNull(calculateRequiredRunRate(bowledOutEarly, 1, ChaseBasis()))
        assertNull(calculateRequiredRunRate(bowledOutEarly, 0, ChaseBasis(format = MatchFormat.ODI)))
    }
}

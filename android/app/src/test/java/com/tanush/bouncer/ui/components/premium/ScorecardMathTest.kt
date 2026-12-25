package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.models.Innings
import org.junit.Assert.assertEquals
import org.junit.Test

class ScorecardMathTest {

    private fun innings(score: String, overs: String, total: String = "") =
        Innings("A", score, overs, emptyList(), emptyList(), emptyList(), extras = "", total = total)

    @Test
    fun `the total is written as every other score is, with its overs and rate`() {
        assertEquals("211/4", totalScore(innings("211-4", "30.3 Ov")))
        assertEquals("131", totalScore(innings("131/10", "30")))
        assertEquals("371/9", totalScore(innings("", "50", total = "371-9 (50 Ov, RR: 7.42)")))
        assertEquals("6.92", calculateCurrentRunRate(innings("211-4", "30.3 Ov")))
        assertEquals("-", calculateCurrentRunRate(innings("", "")))
    }
}

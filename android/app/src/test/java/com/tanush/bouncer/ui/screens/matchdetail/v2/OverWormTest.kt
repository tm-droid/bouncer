package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.ui.components.runRatesOf
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverWormTest {

    private fun p(innings: Int, over: Int, runs: Int, score: Int, team: String) =
        OverPoint(innings = innings, over = over, runs = runs, score = score, wickets = 0, team = team)

    @Test
    fun `both innings are plotted, each labelled by the side the data names`() {
        val worm = checkNotNull(
            overWormOf(
                listOf(
                    p(1, 1, 4, 4, "IND"), p(1, 2, 6, 10, "IND"),
                    p(2, 1, 9, 9, "WI"),
                ),
            ),
        )
        assertEquals("IND", worm.team1Name)
        assertEquals("WI", worm.team2Name)
        assertEquals(listOf(4, 10), worm.team1Scores)
        assertEquals(listOf(9), worm.team2Scores)
        assertEquals(2, worm.maxOver)
        assertEquals(listOf(4 to 9, 6 to null), worm.perOver.map { it.team1Runs to it.team2Runs })
    }

    @Test
    fun `a missing over ends the line there - no flat segment is invented`() {
        val worm = checkNotNull(overWormOf(listOf(p(1, 1, 4, 4, "A"), p(1, 3, 2, 12, "A"))))
        assertEquals(listOf(4), worm.team1Scores)
        assertEquals("the manhattan still shows every over it has", listOf(1, 3), worm.perOver.map { it.over })
    }

    @Test
    fun `a chase longer than the first innings keeps its last overs`() {
        val first = (1..2).map { p(1, it, 5, it * 5, "A") }
        val second = (1..4).map { p(2, it, 6, it * 6, "B") }
        val perOver = checkNotNull(overWormOf(first + second)).perOver
        assertEquals(listOf(1, 2, 3, 4), perOver.map { it.over })
        assertEquals(listOf(3 to 6f, 4 to 6f), runRatesOf(perOver) { it.team2Total }.takeLast(2))
    }

    @Test
    fun `a gap does not shift the rates after it`() {
        val perOver = checkNotNull(overWormOf(listOf(p(1, 1, 4, 4, "A"), p(1, 4, 2, 20, "A")))).perOver
        assertEquals(listOf(1 to 4f, 4 to 5f), runRatesOf(perOver) { it.team1Total })
    }

    @Test
    fun `no first-innings over one, no worm`() {
        assertNull(overWormOf(emptyList()))
        assertNull(overWormOf(listOf(p(1, 2, 3, 3, "A"))))
    }

    @Test
    fun `a chase with no first over in the history is still a chase`() {
        val worm = checkNotNull(overWormOf(listOf(p(1, 1, 8, 8, "A"), p(2, 2, 5, 11, "B"))))
        assertEquals(emptyList<Int>(), worm.team2Scores)
        assertTrue(worm.chasing)
    }

    private fun live(status: String = "India need 91 runs", secondScore: String = "90/2", secondOvers: String = "10") = CricketMatch(
        id = "1", seriesId = "1", matchTitle = "Australia vs India", matchType = "T20", status = "Live",
        teams = listOf(
            CricketMatch.Team("Australia", "180/6", "", false, null, "AUS", overs = "20"),
            CricketMatch.Team("India", secondScore, "", true, null, "IND", overs = secondOvers),
        ),
        venue = "", date = "", matchTime = "", score = null, currentStatus = status, info = "",
    )
    private val firstInnings = (1..20).map { p(1, it, 9, it * 9, "AUS") }

    @Test
    fun `a chase of 181 on 90 after 10 is read from the chasing side`() {
        val worm = checkNotNull(overWormOf(firstInnings + (1..10).map { p(2, it, 9, it * 9, "IND") }))
        val figures = chaseFigures(live(), worm, situation = null, requiredRunRate = "9.10")
        assertEquals(10, figures.currentOver)
        assertEquals(90, figures.currentScore)
        assertEquals(9.1, figures.requiredRate!!, 0.001)
        assertNull(figures.projected)
    }

    @Test
    fun `the first over of a chase is not a first innings`() {
        val worm = checkNotNull(overWormOf(firstInnings))
        val situation = LiveSituation(inningsId = 2, runsScored = 12, ballsBowled = 5)
        val figures = chaseFigures(live(secondScore = "12/0", secondOvers = "0.5"), worm, situation, "8.82")
        assertTrue(figures.chasing)
        assertEquals(0, figures.currentOver)
        assertEquals(12, figures.currentScore)
        assertNull("the chasing side has no total to project", figures.projected)
    }

    @Test
    fun `a nine-over chase is nine overs long`() {
        val worm = checkNotNull(overWormOf((1..9).map { p(1, it, 8, it * 8, "MPMR") } + (1..3).map { p(2, it, 7, it * 7, "SZP") }))
        val match = live(status = "South Zone PDC need 53 runs in 34 balls", secondScore = "22/2", secondOvers = "3.2")
        val situation = LiveSituation(inningsId = 2, runsScored = 22, ballsBowled = 20)
        assertEquals(9, chaseFigures(match, worm, situation, "9.35").oversInInnings)
        assertEquals("from the first innings alone", 9, chaseFigures(match, worm, null, "9.35").oversInInnings)
    }

    @Test
    fun `a full match keeps the length of its format`() {
        val worm = checkNotNull(overWormOf(firstInnings + (1..10).map { p(2, it, 9, it * 9, "IND") }))
        val situation = LiveSituation(inningsId = 2, runsScored = 90, ballsBowled = 60)
        val match = live(status = "India need 91 runs in 60 balls")
        assertEquals(20, chaseFigures(match, worm, situation, "9.10").oversInInnings)
    }
}

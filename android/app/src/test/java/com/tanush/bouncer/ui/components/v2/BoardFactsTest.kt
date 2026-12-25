package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.matchBarTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scoreboard's sentence, target and chance, and how a result and a title are read. */
class BoardFactsTest {

    private fun side(name: String, score: String = "", overs: String = "", acronym: String = "") =
        CricketMatch.Team(name, score, "", false, null, acronym).copy(overs = overs)

    private fun match(status: String, type: String, a: CricketMatch.Team, b: CricketMatch.Team, state: String = "Live") =
        CricketMatch(
            id = "1", seriesId = "", matchTitle = "", matchType = type, status = state, teams = listOf(a, b),
            venue = "", date = "", matchTime = "", score = null, currentStatus = status, info = "In Progress",
        )

    private val firstIn = LiveSituation(battingTeamIsTeam1 = true)
    private val secondIn = LiveSituation(battingTeamIsTeam1 = false)

    @Test
    fun `a chase says what is needed, with the balls when they are known`() {
        val sides = side("Renegades", "156/7", "20") to side("Hurricanes", "50/2", "4.4")
        val chase = match("Hurricanes need 107 runs in 92 balls", "T20", sides.first, sides.second)
        assertEquals(BoardLine.NeedFrom(107, 92), boardLineOf(chase, secondIn))
        assertEquals(BoardLine.NeedToWin(107), boardLineOf(chase.copy(currentStatus = "Hurricanes need 107 runs"), secondIn))
    }

    @Test
    fun `a stoppage outranks the chase, because it is why nothing moves`() {
        val wet = match("Rain stops play", "T20", side("A", "156/7", "20"), side("B", "50/2", "4.4"))
        assertEquals(BoardLine.Status("Rain stops play", stopped = true), boardLineOf(wet, secondIn.copy(runsNeeded = 107)))
    }

    @Test
    fun `a first innings is heading somewhere only once it has settled`() {
        fun batting(score: String, overs: String) = match("A opt to bat", "T20", side("A", score, overs), side("B"))
        assertEquals("A opt to bat", (boardLineOf(batting("12/0", "1.3"), firstIn) as BoardLine.Status).text)
        val settled = boardLineOf(batting("90/2", "10"), firstIn)
        assertTrue("$settled", settled is BoardLine.HeadingFor && settled.runs > 90)
    }

    @Test
    fun `the end of an over, which Cricbuzz writes as 9 point 6, changes nothing`() {
        val first = match("A opt to bat", "T20", side("A", "90/2", "9.6"), side("B"))
        assertTrue(boardLineOf(first, firstIn) is BoardLine.HeadingFor)
        val cut = match("B need 60 runs in 66 balls", "T20", side("A", "130/5", "16"), side("B", "50/2", "4.6"))
        assertEquals(16, reducedOversOf(cut, secondIn))
        val rain = match("Rain stops play", "T20", side("A", "156/7", "19.6"), side("B", "50/2", "4.4"))
        assertEquals("the side whose innings is over is not the one in", 1, battingIndexOf(rain))
    }

    @Test
    fun `between innings the score just made stays up, with what it leaves to get`() {
        val set = match("B need 157 runs", "T20", side("A", "156/7", "19.6"), side("B"))
        assertNull(battingIndexOf(set))
        assertEquals(0, featuredSideOf(set, null))
        assertEquals(BoardLine.Status("B need 157 runs", stopped = false), boardLineOf(set, null))
    }

    @Test
    fun `nobody is in once the match is won, whatever the list still says`() {
        assertNull(battingIndexOf(match("A won by 9 runs", "T20", side("A", "156/7", "20"), side("B", "147/8", "19.6")), secondIn))
    }

    @Test
    fun `a Test leads or trails only when both sides have batted`() {
        val day1 = match("Day 1: 2nd Session", "Test", side("India", "250/3"), side("Australia"))
        assertTrue(boardLineOf(day1, firstIn) is BoardLine.Status)
        val behind = match("Day 2: 1st Session", "Test", side("India", "300"), side("Australia", "120/2"))
        assertEquals(BoardLine.Trail(180), boardLineOf(behind, secondIn))
        val ahead = match("Day 3: 1st Session", "Test", side("India", "300 & 45/0"), side("Australia", "310"))
        assertEquals(BoardLine.Lead(35), boardLineOf(ahead, firstIn))
    }

    @Test
    fun `overs are called reduced only when rain has cut them`() {
        fun chase(balls: Int) = match("B need 60 runs in $balls balls", "T20", side("A", "130/5", "16"), side("B", "50/2", "4.4"))
        assertEquals(16, reducedOversOf(chase(68), secondIn))
        assertNull(reducedOversOf(chase(92), secondIn))
        assertNull("one over short is two figures read a moment apart", reducedOversOf(chase(86), secondIn))
    }

    @Test
    fun `a target that is not one more than the first innings is revised`() {
        fun chase(needed: Int) = match("B need $needed runs in 60 balls", "T20", side("A", "156/7", "20"), side("B", "50/2", "4.4"))
        assertEquals(BoardTarget(157, revised = false), boardTargetOf(chase(107), secondIn))
        assertEquals(BoardTarget(131, revised = true), boardTargetOf(chase(81), secondIn))
    }

    @Test
    fun `a score one ball ahead of the status is not a revised target`() {
        val ahead = match("B need 107 runs in 92 balls", "T20", side("A", "156/7", "20"), side("B", "54/2", "4.5"))
        assertEquals(BoardTarget(157, revised = false), boardTargetOf(ahead, secondIn))
        assertEquals("the server's figure settles it", BoardTarget(155, revised = true), boardTargetOf(ahead, secondIn.copy(target = 155)))
    }

    @Test
    fun `the chance is the batting side's, and absent when the server sent none`() {
        val chase = match("B need 107 runs in 92 balls", "T20", side("A", "156/7", "20"), side("B", "50/2", "4.4"))
        assertNull(boardChanceOf(chase, secondIn))
        assertEquals(BoardChance(1, 63, null), boardChanceOf(chase.copy(winProbability = 37.0), secondIn))
    }

    @Test
    fun `a result is read as a winner and a margin`() {
        fun ended(status: String) =
            resultWordsOf(match(status, "T20", side("India", "180/6"), side("Australia", "181/5"), state = "Complete"))
        assertEquals(ResultWords(1, "5 wickets"), ended("Australia won by 5 wkts"))
        assertEquals(ResultWords(0, "1 wicket"), ended("India won by 1 wkt"))
        assertEquals(ResultWords(1, "9 runs", Rain(null)), ended("Australia won by 9 runs (DLS method)"))
        assertEquals(
            ResultWords(1, "6 wickets", Rain(131)),
            ended("Australia won by 6 wkts (2nd Innings reduced to 16 overs due to rain, DLS Target 131)"),
        )
        assertEquals(
            ResultWords(0, "5 runs", Rain(169)),
            ended("India won by 5 runs (DLS method), 17 Overs game due to rain, target 169"),
        )
        assertEquals(ResultWords(0, "an innings and 20 runs"), ended("India won by an innings and 20 runs"))
        assertEquals(ResultWords(1, null), ended("Match tied (Australia won the Super Over)"))
        assertEquals("nobody is guessed to have won", ResultWords(null, null), ended("Match drawn"))
        assertNull(resultWordsOf(match("India need 20 runs", "T20", side("India", "160/6"), side("Australia", "180"))))
    }

    @Test
    fun `only the leagues known by their nicknames are shortened`() {
        assertEquals("Renegades", teamShortName("Melbourne Renegades"))
        assertEquals("Scorchers Women", teamShortName("Perth Scorchers Women"))
        assertEquals("Mumbai Indians", teamShortName("Mumbai Indians"))
    }

    @Test
    fun `a tour's match is titled by its number and a league's by the league`() {
        val base = match("", "Test", side("India"), side("Australia"))
        assertEquals("1st Test", matchBarTitle(base.copy(matchDesc = "1st Test", seriesName = "India tour of Australia, 2026")))
        assertEquals("Big Bash League", matchBarTitle(base.copy(matchDesc = "12th Match", seriesName = "Big Bash League")))
    }
}

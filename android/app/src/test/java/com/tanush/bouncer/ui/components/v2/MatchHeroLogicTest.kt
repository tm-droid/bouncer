package com.tanush.bouncer.ui.components.v2

import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchHeroLogicTest {

    private fun team(name: String, score: String = "", acronym: String = "", batting: Boolean = false) =
        CricketMatch.Team(name, score, "", batting, null, acronym)

    private fun match(
        status: String = "",
        type: String = "T20",
        info: String = "",
        a: CricketMatch.Team = team("India", acronym = "IND"),
        b: CricketMatch.Team = team("Australia", acronym = "AUS"),
    ) = CricketMatch(
        id = "1", seriesId = "s", matchTitle = "t", matchType = type, status = "", teams = listOf(a, b),
        venue = "", date = "", matchTime = "", score = null, currentStatus = status, info = info,
    )

    @Test
    fun `status text wins over situation`() {
        val situation = LiveSituation(runsNeeded = 99, oversRemaining = 5.0, battingTeamIsTeam1 = false)
        val line = chaseLineFor(match("India need 23 runs in 18 balls"), situation)
        assertEquals(HeroLine.Chase("India", 23, 18), line)
    }

    @Test
    fun `status text without balls gives runs only`() {
        assertEquals(HeroLine.Chase("India", 23, null), chaseLineFor(match("India need 23 runs to win")))
    }

    @Test
    fun `derives chase from situation when status lacks it`() {
        val situation = LiveSituation(runsNeeded = 40, oversRemaining = 2.5, battingTeamIsTeam1 = false)
        assertEquals(HeroLine.Chase("Australia", 40, 17), chaseLineFor(match("Live"), situation))
        val later = situation.copy(oversRemaining = 3.4)
        assertEquals(HeroLine.Chase("Australia", 40, 22), chaseLineFor(match("Live"), later))
    }

    @Test
    fun `derives needed runs from target and score`() {
        val situation = LiveSituation(target = 180, runsScored = 150, battingTeamIsTeam1 = true)
        assertEquals(HeroLine.Chase("India", 30, null), chaseLineFor(match("Live"), situation))
    }

    @Test
    fun `falls back to the batting flag when the side is unknown`() {
        val m = match("Live", b = team("Australia", batting = true))
        assertEquals(HeroLine.Chase("Australia", 10, null), chaseLineFor(m, LiveSituation(runsNeeded = 10)))
    }

    @Test
    fun `test chase is runs only`() {
        val situation = LiveSituation(matchFormat = "TEST", runsNeeded = 120, oversRemaining = 30.0, battingTeamIsTeam1 = true)
        assertEquals(HeroLine.TestNeed("India", 120), chaseLineFor(match("Day 5: Live", type = "Test"), situation))
        assertEquals(HeroLine.TestNeed("India", 50), chaseLineFor(match("India need 50 runs in 100 balls", type = "Test")))
    }

    @Test
    fun `no chase gives null`() {
        assertNull(chaseLineFor(match("Toss delayed")))
        assertNull(chaseLineFor(match("Live"), LiveSituation(runsNeeded = 0)))
        assertNull(chaseLineFor(match("Live"), LiveSituation(runsNeeded = 5)))
    }

    @Test
    fun `ballsFromOvers uses cricket notation`() {
        assertEquals(196, ballsFromOvers("32.4"))
        assertEquals(120, ballsFromOvers("20"))
        assertEquals(120, ballsFromOvers("20.0"))
        assertEquals(0, ballsFromOvers("0.0"))
        assertEquals(196, ballsFromOvers(32.4))
    }

    @Test
    fun `ballsFromOvers rejects invalid input`() {
        assertNull(ballsFromOvers("32.6"))
        assertNull(ballsFromOvers("32.45"))
        assertNull(ballsFromOvers(""))
        assertNull(ballsFromOvers("abc"))
        assertNull(ballsFromOvers("-1.0"))
    }

    @Test
    fun `splitInningsScore handles variants`() {
        assertEquals(listOf(InningsScore(186, 4)), splitInningsScore("186/4"))
        assertEquals(listOf(InningsScore(186, 4)), splitInningsScore("186/4 (20.0 ov)"))
        assertEquals(listOf(InningsScore(312), InningsScore(145, 3)), splitInningsScore("312 & 145/3"))
        assertEquals(listOf(InningsScore(312, 9, declared = true)), splitInningsScore("312/9d"))
        assertEquals(listOf(InningsScore(312, 9, declared = true)), splitInningsScore("312/9 dec"))
        assertEquals(
            listOf(InningsScore(312, followOn = true), InningsScore(100, 2)),
            splitInningsScore("312 f/o & 100/2"),
        )
        assertEquals(emptyList<InningsScore>(), splitInningsScore(""))
        assertEquals(emptyList<InningsScore>(), splitInningsScore("  "))
    }

    @Test
    fun `day and session parse from status`() {
        assertEquals(TestDay(2, HeroSession.Stumps), testDayFor(match("Day 2: Stumps")))
        assertEquals(TestDay(3, HeroSession.Lunch), testDayFor(match("Day 3: Lunch")))
        assertEquals(TestDay(4, HeroSession.Other), testDayFor(match("Day 4 - Rain delay")))
        assertEquals(TestDay(1, null), testDayFor(match("Day 1")))
        assertNull(testDayFor(match("India need 20 runs")))
    }

    private fun live(status: String, homeScore: String, awayScore: String, type: String = "ODI") = CricketMatch(
        id = "1", seriesId = "", matchTitle = "Tamil Nadu vs Railways", matchType = type, status = "Live",
        teams = listOf("Tamil Nadu" to homeScore, "Railways" to awayScore).map { (name, score) ->
            CricketMatch.Team(name = name, score = score, status = "", isBatting = false, logoUrl = null)
        },
        venue = "", date = "", matchTime = "", score = null, currentStatus = status, info = "In Progress",
    )

    @Test
    fun `the batting side is told from the match when the list does not flag it`() {
        assertEquals(0, battingIndexOf(live("Railways opt to bowl", "46/1", "")))
        assertEquals(1, battingIndexOf(live("Railways need 248 runs", "286/5", "39/2")))
        assertEquals(0, battingIndexOf(live("Day 2", "286/5", "39/2", "Test"), LiveSituation(battingTeamIsTeam1 = true)))
        assertNull("nobody bats at the break", battingIndexOf(live("Innings Break", "286/5", "")))
        assertNull("two scores and no clue is not a guess", battingIndexOf(live("Day 2: Session 1", "286", "39/2", "Test")))
        assertNull("nor is a side that is all out", battingIndexOf(live("Railways opt to bowl", "146/10", "")))
        assertNull(battingIndexOf(live("Tamil Nadu won by 9 runs", "286/5", "277").copy(status = "Complete")))
    }

    @Test
    fun `a situation still on the first innings does not outrank the chase`() {
        val chase = live("Railways need 239 runs", "286/5", "48/2")
        val stale = LiveSituation(battingTeamIsTeam1 = true, currentRunRate = 5.72)
        assertEquals(1, battingIndexOf(chase, stale))
        assertNull("the first innings' run rate is not this one's", currentSituation(chase, stale))
        val fresh = LiveSituation(battingTeamIsTeam1 = false, currentRunRate = 5.5)
        assertEquals(fresh, currentSituation(chase, fresh))
    }

    @Test
    fun `a server still at the innings break does not hide a chase that has begun`() {
        val begun = live("Railways need 239 runs", "286/5", "48/2").copy(status = "Railways need 239 runs")
        val stale = LiveSituation(battingTeamIsTeam1 = true, currentRunRate = 5.72)
        assertEquals(1, battingIndexOf(begun.copy(currentStatus = "Innings Break"), stale))
        assertNull(currentSituation(begun.copy(currentStatus = "Innings Break"), stale))
        val waiting = live("Innings Break", "286/5", "").copy(status = "Railways need 287 runs")
        assertNull("not a ball bowled yet", battingIndexOf(waiting, stale))
    }

    @Test
    fun `a side that is all out is written without its ten wickets`() {
        assertEquals("131", scoreText("131/10"))
        assertEquals("312 & 145", scoreText("312/10 & 145/10"))
        assertEquals("131/1", scoreText("131/1"))
    }

    @Test
    fun `a hold-up for the weather is told from play`() {
        listOf("Rain stops play", "Bad light", "Start delayed by wet outfield", "Match delayed due to rain")
            .forEach { assertTrue(it, isStoppage(it)) }
        listOf("Railways need 180 runs", "Brainerd won by 4 runs", "Day 2: Stumps").forEach { assertFalse(it, isStoppage(it)) }
    }

    @Test
    fun `the side still to finish is batting while rain holds up a chase`() {
        val out = CricketMatch.Team("India", "131/10", "20.1", false, null, "IND")
        val chasing = CricketMatch.Team("Australia", "40/2", "6.0", false, null, "AUS")
        assertEquals(1, battingIndexOf(match("Rain stops play", "ODI", a = out, b = chasing).copy(status = "Live")))
        assertNull(battingIndexOf(match("Rain stops play", "Test", a = out, b = chasing).copy(status = "Live")))
    }
}

package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.models.FallOfWicket
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.OverPoint
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.MomentumShift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.tanush.bouncer.models.CricketMatch
import org.junit.Test

class InningsPhasesTest {

    private fun innings(number: Int, overs: Int, rate: Int, wicketEvery: Int = 5) = (1..overs).map {
        OverPoint(innings = number, over = it, runs = rate, score = it * rate, wickets = it / wicketEvery)
    }

    @Test
    fun `both sides have figures in every phase of a finished match`() {
        val phases = inningsPhases(innings(1, 20, rate = 9) + innings(2, 20, rate = 8), MatchFormat.T20, isLive = false)
        assertEquals(listOf(54, 81, 45), phases.map { it.team1Runs })
        assertEquals(listOf(48, 72, 40), phases.map { it.team2Runs })
        assertEquals(listOf(1, 2, 1), phases.map { it.team1Wickets })
        assertTrue(phases.all { it.momentumShift == MomentumShift.TEAM1_STRONG })
        assertTrue(phases.none { it.isActive })
    }

    @Test
    fun `the chase under way is active in its own phase`() {
        val phases = inningsPhases(innings(1, 20, rate = 9) + innings(2, 7, rate = 9), MatchFormat.T20, isLive = true)
        assertEquals("Middle Overs", phases.single { it.isActive }.phaseName)
        val death = phases.last()
        assertNull(death.team2Runs)
        assertTrue("it has batted, only not yet here", death.team2Batted)
        assertNull("nobody won a phase one side has not played", death.momentumShift)
    }

    @Test
    fun `a first innings alone leaves the other side yet to bat`() {
        assertFalse(inningsPhases(innings(1, 8, rate = 9), MatchFormat.T20, isLive = true).first().team2Batted)
    }

    @Test
    fun `a side bowled out early still leaves the chase its later phases`() {
        val phases = inningsPhases(innings(1, 12, rate = 6, wicketEvery = 1) + innings(2, 18, rate = 4), MatchFormat.T20, isLive = false)
        assertEquals(12, phases.last().team2Runs)
        assertNull(phases.last().team1Runs)
    }

    @Test
    fun `a wicket off the first ball of over seven is not a powerplay wicket`() {
        val fow = listOf("0.4", "5.6", "6.1").map { FallOfWicket(score = "1-1", overs = it, batsman = "x") }
        val innings = Innings("A", "60/3", "8", emptyList(), emptyList(), fow, extras = "", total = "60/3")
        val card = Scorecard(listOf(innings))
        val phases = buildMatchPhases((1..8).map { it to it * 8 }, emptyList(), card, isLive = false, format = MatchFormat.T20)
        assertEquals(2, phases.first().team1Wickets)
    }

    @Test
    fun `the over in progress belongs to the death phase`() {
        val phases = inningsPhases(innings(1, 17, rate = 9), MatchFormat.T20, isLive = true)
        assertEquals("Death Overs", phases.single { it.isActive }.phaseName)
        assertEquals("16-20", phases.last().overs)
    }

    @Test
    fun `a nine-over match has no twenty-over phases`() {
        val overs = innings(1, 9, rate = 8, wicketEvery = 2) + innings(2, 3, rate = 7)
        assertTrue(inningsPhases(overs, MatchFormat.T20, isLive = true).isEmpty())
    }

    @Test
    fun `a missing last over does not make a match a short one`() {
        assertEquals(3, inningsPhases(innings(1, 19, rate = 9) + innings(2, 5, rate = 9), MatchFormat.T20, isLive = true).size)
    }

    @Test
    fun `a T10 has its own windows`() {
        val phases = inningsPhases(innings(1, 10, rate = 9), MatchFormat.T10, isLive = false)
        assertEquals(listOf("1-3", "4-7", "8-10"), phases.map { it.overs })
    }

    @Test
    fun `the server's codes label the sides, though they match neither team`() {
        val teams = listOf("South Zone", "East Zone").map { CricketMatch.Team(it, "", "", false, null, it.take(2)) }
        val match = CricketMatch(
            id = "1", seriesId = "1", matchTitle = "", matchType = "ODI", status = "", teams = teams, venue = "",
            date = "", matchTime = "", score = null, currentStatus = "", info = "",
        )
        val overs = (innings(1, 3, 5).map { it.copy(team = "EZONE") } + innings(2, 2, 5).map { it.copy(team = "SZONE") })
        assertEquals("EZONE" to "SZONE", phaseSideLabels(match, overWormOf(overs), null))
        assertEquals("So" to "Ea", phaseSideLabels(match, null, null))
    }
}

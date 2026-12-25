package com.tanush.bouncer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The phases card's sentence counts what the phases say and names no false leader. */
class MatchPhasesTallyTest {

    private fun phase(shift: MomentumShift?) =
        MatchPhaseData(phaseName = "p", overs = "1-6", team1Runs = 40, team1Wickets = 1, momentumShift = shift)

    @Test
    fun `counts each side's phases and the level ones`() {
        val tally = phaseTally(
            listOf(
                phase(MomentumShift.TEAM1_STRONG),
                phase(MomentumShift.TEAM1_STRONG),
                phase(MomentumShift.TEAM2_STRONG),
                phase(MomentumShift.BALANCED),
                phase(null),
            ),
        )
        assertEquals(PhaseTally(team1 = 2, team2 = 1, balanced = 1), tally)
        assertEquals(MomentumShift.TEAM1_STRONG, tally.leader)
    }

    @Test
    fun `the second side leads when it won more`() {
        assertEquals(MomentumShift.TEAM2_STRONG, phaseTally(listOf(phase(MomentumShift.TEAM2_STRONG))).leader)
    }

    @Test
    fun `a level count has no leader`() {
        assertNull(phaseTally(listOf(phase(MomentumShift.TEAM1_STRONG), phase(MomentumShift.TEAM2_STRONG))).leader)
        assertNull(phaseTally(emptyList()).leader)
    }

    @Test
    fun `the phase being played is not won yet`() {
        val live = phase(MomentumShift.TEAM2_STRONG).copy(isActive = true)
        assertEquals(PhaseTally(team1 = 1, team2 = 0, balanced = 0), phaseTally(listOf(phase(MomentumShift.TEAM1_STRONG), live)))
    }

    private fun both(shift: MomentumShift) = phase(shift).copy(team2Runs = 30, team2Wickets = 1)

    @Test
    fun `the sentence says who was faster, and in how many parts`() {
        val first = both(MomentumShift.TEAM1_STRONG)
        val second = both(MomentumShift.TEAM2_STRONG)
        val level = both(MomentumShift.BALANCED)
        assertEquals(PhaseFact.Most(first = false, won = 2, of = 3), phaseFactOf(listOf(first, second, second)))
        assertEquals(PhaseFact.Every(first = true), phaseFactOf(listOf(first, first, first)))
        assertEquals(PhaseFact.SoFar(first = true), phaseFactOf(listOf(first, second.copy(isActive = true))))
        assertEquals(PhaseFact.Shared(1), phaseFactOf(listOf(first, level, second)))
        assertEquals(PhaseFact.Level, phaseFactOf(listOf(level, level)))
    }

    @Test
    fun `a side measured against a par score is not compared with the other side`() {
        assertEquals(PhaseFact.Figures, phaseFactOf(listOf(phase(MomentumShift.TEAM2_STRONG), phase(MomentumShift.TEAM2_STRONG))))
    }

    @Test
    fun `a phase's overs are read however the feed joins them`() {
        assertEquals(7..15, phaseRange("7-15"))
        assertEquals(1..6, phaseRange("1–6"))
        assertNull(phaseRange("0.1-6.0"))
        assertNull(phaseRange("6-1"))
    }
}

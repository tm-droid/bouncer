package com.tanush.bouncer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The momentum summary under the phases card counts what the phases say and names no false leader. */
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
}

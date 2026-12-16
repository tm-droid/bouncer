package com.tanush.bouncer.services

import com.tanush.bouncer.network.models.SanwebMatchSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 5-minute follow-up chain runs only while a followed match is live, and its one-hour cap is a
 * cap.
 *
 * It used to chain while any match anywhere was live, and at the cap it deleted its counter, which
 * reset it, so the next 30-minute poll started another hour: following one match next week meant a
 * poll every five minutes for most of every day in season.
 */
class ScorePollingFollowUpTest {

    private val cap = 12

    @Test
    fun `only followed matches in the live list count`() {
        val live = listOf(summary("1"), summary("2"), summary("3"))
        assertEquals(setOf("2"), followedLiveIds(followed = setOf("2", "99"), live = live))
        assertEquals(emptySet<String>(), followedLiveIds(followed = setOf("99"), live = live))
    }

    @Test
    fun `live matches nobody follows do not chain`() {
        val decision = followUpDecision(emptySet(), FollowUpState.NONE, cap)
        assertFalse(decision.chain)
        assertEquals(FollowUpState.NONE, decision.next)
    }

    @Test
    fun `a followed live match chains and counts`() {
        val decision = followUpDecision(setOf("1"), FollowUpState.NONE, cap)
        assertTrue(decision.chain)
        assertEquals(FollowUpState(1, setOf("1")), decision.next)
    }

    @Test
    fun `the cap holds for as long as the followed match stays live`() {
        var state = FollowUpState.NONE
        var chained = 0
        // A whole Test day of polls: the chain, then the 30-minute periodic runs after it.
        repeat(100) {
            val decision = followUpDecision(setOf("1"), state, cap)
            if (decision.chain) chained++
            state = decision.next
        }
        assertEquals(cap, chained)
        assertEquals(cap, state.count)
    }

    @Test
    fun `the count clears when no followed match is live, and the next one gets its hour`() {
        val atCap = FollowUpState(cap, setOf("1"))
        val ended = followUpDecision(emptySet(), atCap, cap)
        assertFalse(ended.chain)
        assertEquals(FollowUpState.NONE, ended.next)

        assertTrue(followUpDecision(setOf("1"), ended.next, cap).chain)
    }

    @Test
    fun `a newly live followed match starts a fresh hour`() {
        val decision = followUpDecision(setOf("1", "2"), FollowUpState(cap, setOf("1")), cap)
        assertTrue(decision.chain)
        assertEquals(FollowUpState(1, setOf("1", "2")), decision.next)
    }

    @Test
    fun `one of two followed matches ending does not reset the count`() {
        val decision = followUpDecision(setOf("2"), FollowUpState(cap, setOf("1", "2")), cap)
        assertFalse(decision.chain)
        assertEquals(FollowUpState(cap, setOf("2")), decision.next)
    }

    private fun summary(id: String) = SanwebMatchSummary(id = id, title = "A vs B", status = "A need 20 runs")
}

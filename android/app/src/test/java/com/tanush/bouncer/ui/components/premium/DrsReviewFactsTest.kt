package com.tanush.bouncer.ui.components.premium

import com.tanush.bouncer.models.DrsReviewEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The review card states only what Cricinfo's review note says (audit C7). */
class DrsReviewFactsTest {

    private fun review(
        over: String = "12.3",
        team: String = "India",
        type: String = "Bowling",
        decision: String = "LBW",
        umpire: String = "Nitin Menon",
        batter: String = "Travis Head",
        upheld: Boolean = false,
    ) = DrsReviewEvent(over, team, type, decision, umpire, batter, upheld)

    @Test
    fun `every field of the note is carried as written`() {
        val facts = drsReviewFacts(review())
        assertEquals("India", facts.team)
        assertEquals(ReviewSide.BOWLING, facts.side)
        assertEquals("12.3", facts.over)
        assertEquals("LBW", facts.decision)
        assertEquals("Travis Head", facts.batter)
        assertEquals("Nitin Menon", facts.umpire)
        assertFalse(facts.upheld)
    }

    @Test
    fun `the outcome is the note's upheld or struck down and nothing more`() {
        assertTrue(drsReviewFacts(review(upheld = true)).upheld)
        assertFalse(drsReviewFacts(review(upheld = false)).upheld)
    }

    @Test
    fun `the reviewing side is read in any case`() {
        assertEquals(ReviewSide.BATTING, drsReviewFacts(review(type = "batting")).side)
        assertEquals(ReviewSide.BOWLING, drsReviewFacts(review(type = " BOWLING ")).side)
        assertNull(drsReviewFacts(review(type = "")).side)
    }

    @Test
    fun `a blank field is dropped rather than shown empty`() {
        val facts = drsReviewFacts(review(team = " ", umpire = "", batter = "", decision = "", over = ""))
        assertNull(facts.team)
        assertNull(facts.umpire)
        assertNull(facts.batter)
        assertNull(facts.decision)
        assertNull(facts.over)
    }

    @Test
    fun `the facts hold nothing the note does not carry`() {
        // No ball tracking, no on-field call, no reviews left: the note has none of them, and the
        // card used to invent the first two.
        val names = DrsReviewFacts::class.java.declaredFields.map { it.name }.filterNot { it.startsWith("$") }.toSet()
        assertEquals(setOf("team", "side", "over", "decision", "batter", "umpire", "upheld"), names)
    }
}

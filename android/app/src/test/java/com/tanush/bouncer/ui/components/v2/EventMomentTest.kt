package com.tanush.bouncer.ui.components.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which balls earn the header's moment, and the umpire's signal for each. */
class EventMomentTest {

    @Test
    fun `wickets, fours and sixes are events and a wide is not a wicket`() {
        assertEquals(BallEvent.Wicket, ballEventOf("W"))
        assertEquals(BallEvent.Wicket, ballEventOf(" w "))
        assertEquals(BallEvent.Wicket, ballEventOf("W+1"))
        assertEquals(BallEvent.Six, ballEventOf("6"))
        assertEquals(BallEvent.Four, ballEventOf("4"))
        assertNull(ballEventOf("WD"))
        assertNull(ballEventOf("Wd+4"))
        assertNull(ballEventOf("0"))
        assertNull(ballEventOf("1"))
        assertNull(ballEventOf("4LB"))
        assertNull(ballEventOf("NB"))
        assertNull(ballEventOf("N1"))
    }

    @Test
    fun `a boundary off a no-ball is still a boundary`() {
        assertEquals(BallEvent.Six, ballEventOf("N6"))
        assertEquals(BallEvent.Four, ballEventOf("N4"))
    }

    @Test
    fun `the umpire ends on the signal for the ball`() {
        val overHead = 30f
        val six = umpirePose(BallEvent.Six, MOMENT_MILLIS.toFloat())
        assertTrue(six.left.hand.y < overHead && six.right.hand.y < overHead)
        val four = umpirePose(BallEvent.Four, MOMENT_MILLIS.toFloat())
        assertTrue(four.right.hand.x > 70f && four.left.hand.y > four.left.shoulder.y)
        val out = umpirePose(BallEvent.Wicket, MOMENT_MILLIS.toFloat())
        assertTrue(out.fingertip!!.y < out.right.hand.y && out.left.hand.y > out.left.shoulder.y)
    }

    @Test
    fun `a rising arm never brushes the word`() {
        val sleeve = 7.5f
        for (event in listOf(BallEvent.Six, BallEvent.Wicket)) {
            val word = umpireSize(event).width / 2 + WORD_GAP.value
            val middle = (umpireSize(event).height - WORD_RISE.value) / 2
            val beside = middle - HALF_WORD..middle + HALF_WORD
            for (millis in 0..MOMENT_MILLIS.toInt() step 8) {
                val hand = umpirePose(event, millis.toFloat()).right.hand
                if (hand.y in beside) assertTrue("$event at $millis: ${hand.x}", hand.x + sleeve < word)
            }
        }
    }

    @Test
    fun `he stands still from the end of the signal, so nothing is drawn after it`() {
        for (event in BallEvent.entries) {
            val made = umpirePose(event, signalMillis(event))
            val end = umpirePose(event, MOMENT_MILLIS.toFloat())
            assertEquals(end.right.hand.x, made.right.hand.x, 0.01f)
            assertEquals(end.right.hand.y, made.right.hand.y, 0.01f)
            assertTrue(signalMillis(event) < MOMENT_MILLIS)
        }
    }

    @Test
    fun `his arms start down, whatever the ball`() {
        BallEvent.entries.forEach { assertTrue(umpirePose(it, 0f).right.hand.y > 120f) }
    }

    private companion object {
        const val HALF_WORD = 24f
    }
}

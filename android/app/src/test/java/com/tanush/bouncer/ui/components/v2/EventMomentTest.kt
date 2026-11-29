package com.tanush.bouncer.ui.components.v2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which balls earn the header's moment, and when one fires at all. */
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
    }

    @Test
    fun `opening a match never replays its last ball`() {
        assertNull(newBallEvent(prev = null, current = listOf("1", "6")))
    }

    @Test
    fun `an unchanged or empty over is not a new ball`() {
        assertNull(newBallEvent(prev = listOf("1", "6"), current = listOf("1", "6")))
        assertNull(newBallEvent(prev = listOf("1"), current = emptyList()))
    }

    @Test
    fun `the new last ball decides the event`() {
        assertEquals(BallEvent.Six, newBallEvent(prev = listOf("1"), current = listOf("1", "6")))
        assertEquals(BallEvent.Wicket, newBallEvent(prev = listOf("1", "6"), current = listOf("1", "6", "W")))
        assertNull(newBallEvent(prev = listOf("1", "6"), current = listOf("1", "6", "2")))
    }
}

package com.tanush.bouncer.liveactivity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which followed matches get a score card, and when a start push may bring one up. */
class LiveUpdateTrackingTest {

    private fun trackable(
        live: Set<String>?,
        finished: Set<String> = emptySet(),
        dismissed: Set<String> = emptySet(),
    ) = trackableIds(setOf("a", "b"), live, finished, dismissed)

    @Test
    fun `a followed match is tracked only once it is live`() {
        assertEquals(emptySet<String>(), trackable(live = emptySet()))
        assertEquals(setOf("b"), trackable(live = setOf("b", "unfollowed")))
    }

    @Test
    fun `an unknown live list means track`() {
        assertEquals(setOf("a", "b"), trackable(live = null))
    }

    @Test
    fun `finished and swiped-away matches are left out, even when the list is unknown`() {
        assertEquals(setOf("b"), trackable(live = setOf("a", "b"), finished = setOf("a")))
        assertEquals(setOf("a"), trackable(live = null, dismissed = setOf("b")))
    }

    @Test
    fun `an announced start counts as live beside the last list`() {
        assertEquals(setOf("a"), LiveSightings(announced = setOf("a")).ids)
        assertEquals(setOf("a", "b"), LiveSightings(listed = setOf("b"), announced = setOf("a")).ids)
    }

    @Test
    fun `the foreground card stays put, else goes to a match known to be live`() {
        val eligible = linkedSetOf("a", "b")
        assertEquals("a", foregroundCandidate(eligible, live = setOf("b"), current = "a"))
        assertEquals("b", foregroundCandidate(eligible, live = setOf("b"), current = "gone"))
        assertEquals("a", foregroundCandidate(eligible, live = emptySet(), current = null))
        assertNull(foregroundCandidate(emptySet(), live = setOf("b"), current = "b"))
    }

    @Test
    fun `a start push brings up the card only for a card that is on, allowed and outside quiet hours`() {
        val open = LiveCardGate(notificationsAllowed = true, quietHours = false)
        assertTrue(startsLiveCard("a", setOf("a"), open))
        assertFalse("not followed, finished or swiped away", startsLiveCard("a", setOf("b"), open))
        assertFalse(startsLiveCard("a", setOf("a"), open.copy(notificationsAllowed = false)))
        assertFalse(startsLiveCard("a", setOf("a"), open.copy(quietHours = true)))
    }

    @Test
    fun `a result in the list retires the card, though the list no longer changes who is live`() {
        LiveUpdateTracking.noteListed(setOf("x"))
        val before = LiveUpdateTracking.sightings.value
        LiveUpdateTracking.noteListed(setOf("x"), finishedIds = setOf("y"))
        assertTrue("y" in LiveUpdateTracking.finished)
        assertFalse("the running service has to hear of it", before == LiveUpdateTracking.sightings.value)
    }
}

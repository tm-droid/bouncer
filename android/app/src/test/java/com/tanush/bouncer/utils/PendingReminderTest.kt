package com.tanush.bouncer.utils

import android.content.Context
import com.tanush.bouncer.FakePreferences
import com.tanush.bouncer.managers.FollowFixture
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Reminder saved" for a match with no start time used to write a preference nothing read. These
 * pin that the reminder is kept, and what becomes of it once the match has a time.
 */
class PendingReminderTest {

    private val now = 1_800_000_000_000L
    private val minute = 60_000L

    @After
    fun tearDown() = unmockkObject(RemindersManager)

    private fun fixture(startMs: Long?, started: Boolean = false, finished: Boolean = false) =
        FollowFixture("161777", "India v England", listOf("India", "England"), startMs, started, finished)

    @Test
    fun `no list has the match yet, or it still has no time, so it waits`() {
        assertEquals(PendingReminderStep.Wait, pendingReminderStep(30, null, now))
        assertEquals(PendingReminderStep.Wait, pendingReminderStep(30, fixture(startMs = null), now))
    }

    @Test
    fun `a confirmed time schedules the chosen offset`() {
        assertEquals(PendingReminderStep.Schedule(30), pendingReminderStep(30, fixture(now + 2 * 60 * minute), now))
        assertEquals(PendingReminderStep.Schedule(0), pendingReminderStep(0, fixture(now + minute), now))
    }

    @Test
    fun `a time confirmed too late for the offset still reminds at the start`() {
        assertEquals(PendingReminderStep.Schedule(0), pendingReminderStep(120, fixture(now + 30 * minute), now))
    }

    @Test
    fun `a match that has started or finished drops the reminder`() {
        assertEquals(PendingReminderStep.Drop, pendingReminderStep(30, fixture(now - minute, started = true), now))
        assertEquals(PendingReminderStep.Drop, pendingReminderStep(30, fixture(null, finished = true), now))
    }

    @Test
    fun `a reminder with no start time is kept, and dropped once the match has started`() {
        val prefs = FakePreferences()
        val context = mockk<Context>(relaxed = true)
        every { context.getSharedPreferences(any(), any()) } returns prefs
        mockkObject(RemindersManager)
        every { RemindersManager.getReminders(any()) } returns emptyList()
        // What the sheet wrote before: never read, only cleaned up.
        prefs.values["${PrefsRegistry.Reminders.REMINDER_PREFIX}old"] = 15

        assertEquals(MatchReminderResult.PENDING, MatchReminders.set(context, "161777", "India v England", 0L, 30))
        assertTrue(MatchReminders.hasPending(context))

        MatchReminders.resolvePending(context, emptyList(), now)
        assertTrue("no list has the match: still waiting", MatchReminders.hasPending(context))
        assertFalse("the legacy key is gone", prefs.values.containsKey("${PrefsRegistry.Reminders.REMINDER_PREFIX}old"))

        MatchReminders.resolvePending(context, listOf(fixture(now - minute, started = true)), now)
        assertFalse(MatchReminders.hasPending(context))
    }
}

package com.tanush.bouncer.utils

import android.content.Context
import com.tanush.bouncer.FakePreferences
import com.tanush.bouncer.data.prefs.BouncerPreferences
import com.tanush.bouncer.data.prefs.PreferenceStore
import com.tanush.bouncer.managers.FollowFixture
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A reminder already set follows its match when the start time changes. */
class ReminderMoveTest {

    private val now = 1_800_000_000_000L
    private val minute = 60_000L
    private val matchId = "161777"
    private val start = now + 180 * minute
    private val context = mockk<Context>(relaxed = true)

    private val reminder = Reminder(
        id = matchReminderId(matchId, 30),
        title = "India v England",
        body = "Starts in 30 minutes",
        triggerAt = start - 30 * minute,
        matchId = matchId,
        minutesBefore = 30,
    )

    private fun fixture(startMs: Long?, started: Boolean = false, finished: Boolean = false) =
        FollowFixture(matchId, "India v England", listOf("India", "England"), startMs, started, finished)

    @Before
    fun setUp() {
        every { context.getSharedPreferences(any(), any()) } returns FakePreferences()
        // The record's store, as a map: DataStore writes on its own thread, which is not under test.
        val stored = mutableMapOf<String, String>()
        mockkObject(PreferenceStore, BouncerPreferences, ReminderScheduler)
        every { PreferenceStore.initialize(any()) } just runs
        every { BouncerPreferences.getString(any(), any()) } answers { stored[firstArg<String>()] ?: secondArg<String>() }
        every { BouncerPreferences.putString(any(), any()) } answers { stored[firstArg<String>()] = secondArg<String>() }
        every { ReminderScheduler.scheduleReminder(any(), any(), any(), any(), any(), any()) } just runs
        every { ReminderScheduler.cancelReminder(any(), any()) } just runs
    }

    @After
    fun tearDown() = unmockkObject(PreferenceStore, BouncerPreferences, ReminderScheduler)

    @Test
    fun `an unchanged, missing or unconfirmed fixture leaves the reminder alone`() {
        assertEquals(ReminderMove.Keep, reminderMove(reminder, fixture(start), now))
        assertEquals(ReminderMove.Keep, reminderMove(reminder, null, now))
        assertEquals(ReminderMove.Keep, reminderMove(reminder, fixture(null), now))
    }

    @Test
    fun `a match moved later or earlier takes the reminder with it`() {
        val later = start + 60 * minute
        assertEquals(ReminderMove.Reschedule(later - 30 * minute, 30, 30), reminderMove(reminder, fixture(later), now))
        val earlier = start - 60 * minute
        assertEquals(ReminderMove.Reschedule(earlier - 30 * minute, 30, 30), reminderMove(reminder, fixture(earlier), now))
    }

    @Test
    fun `a match moved inside the offset reminds at the start, once, and a later move restores the offset`() {
        val soon = now + 10 * minute
        assertEquals(ReminderMove.Reschedule(soon, 30, 0), reminderMove(reminder, fixture(soon), now))

        val atStart = reminder.copy(triggerAt = soon)
        assertEquals(ReminderMove.Keep, reminderMove(atStart, fixture(soon), now))
        assertEquals(ReminderMove.Reschedule(start - 30 * minute, 30, 30), reminderMove(atStart, fixture(start), now))
    }

    @Test
    fun `a finished match, or one under way past its start, cancels the reminder`() {
        assertEquals(ReminderMove.Cancel, reminderMove(reminder, fixture(start, finished = true), now))
        assertEquals(ReminderMove.Cancel, reminderMove(reminder, fixture(now - minute, started = true), now))
    }

    @Test
    fun `a match listed as live from the toss keeps its reminder until the start`() {
        val atStart = reminder.copy(id = matchReminderId(matchId, 0), triggerAt = start, minutesBefore = 0)
        assertEquals(ReminderMove.Keep, reminderMove(atStart, fixture(start, started = true), now))
    }

    @Test
    fun `an old record's offset comes from its id, and an unrecognisable one is left alone`() {
        val old = reminder.copy(minutesBefore = null)
        assertEquals(30, old.chosenOffset())
        val later = start + 60 * minute
        assertEquals(ReminderMove.Reschedule(later - 30 * minute, 30, 30), reminderMove(old, fixture(later), now))

        assertNull(old.copy(matchId = null).chosenOffset())
        val foreign = old.copy(id = matchReminderId(matchId, 0) - 1)
        assertNull(foreign.chosenOffset())
        assertEquals(ReminderMove.Keep, reminderMove(foreign, fixture(later), now))
    }

    @Test
    fun `a record written before the offset was stored still decodes`() {
        BouncerPreferences.putString(
            "reminders",
            """[{"id":7,"title":"t","body":"b","triggerAt":$start,"matchId":"$matchId"}]""",
        )
        assertEquals(listOf(Reminder(7, "t", "b", start, matchId)), RemindersManager.getReminders(context))
    }

    @Test
    fun `a moved fixture replaces the alarm and the stored reminder under the same id`() {
        RemindersManager.saveReminder(context, reminder)
        val later = start + 60 * minute

        MatchReminders.resolvePending(context, listOf(fixture(later)), now)
        MatchReminders.resolvePending(context, listOf(fixture(later)), now)

        assertEquals(listOf(reminder.copy(triggerAt = later - 30 * minute)), RemindersManager.getReminders(context))
        verify(exactly = 1) {
            ReminderScheduler.scheduleReminder(any(), reminder.id, any(), any(), later - 30 * minute - now, matchId)
        }
    }

    @Test
    fun `a finished match removes the alarm and the record`() {
        RemindersManager.saveReminder(context, reminder)
        MatchReminders.resolvePending(context, listOf(fixture(start, finished = true)), now)
        assertTrue(RemindersManager.getReminders(context).isEmpty())
        verify(exactly = 1) { ReminderScheduler.cancelReminder(any(), reminder.id) }
    }

    @Test
    fun `the background run has work while a match reminder is still to fire`() {
        assertFalse(MatchReminders.hasPending(context, now))
        RemindersManager.saveReminder(context, reminder)
        assertTrue(MatchReminders.hasPending(context, now))
        assertFalse("already fired", MatchReminders.hasPending(context, start))
    }
}

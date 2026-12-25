package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.network.parseSeriesSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * The series page opens on the next match, with the results under the fixtures. The fixture is five played
 * days (Feb 2024) then three to come (15, 17, 19 Oct 2026), one match a day.
 */
class SeriesScheduleTest {

    private val days by lazy {
        val html = checkNotNull(javaClass.classLoader?.getResourceAsStream("cricbuzz_series_matches.html"))
            .bufferedReader().use { it.readText() }
        parseSeriesSchedule(html)
    }

    private fun at(iso: String) = seriesScheduleOf(days, Instant.parse(iso).toEpochMilli(), ZoneOffset.UTC)

    @Test
    fun `mid-series the fixtures come soonest first and the results newest first`() {
        val schedule = at("2026-09-22T00:00:00Z")
        assertEquals(3, schedule.fixtures.size)
        assertEquals(schedule.fixtures.mapNotNull { it.date }.sorted(), schedule.fixtures.map { it.date })
        assertEquals(5, schedule.results.size)
        assertEquals(schedule.results.mapNotNull { it.startDateMs }.sortedDescending(), schedule.results.map { it.startDateMs })
    }

    @Test
    fun `a fixture that started over a day ago is no longer next`() {
        // 15 Oct's match would be a day and more old; 17 Oct's is the next one.
        val schedule = at("2026-10-16T12:00:00Z")
        assertEquals(LocalDate.of(2026, 10, 17), schedule.fixtures.first().date)
        assertEquals(6, schedule.results.size)
    }

    @Test
    fun `with nothing left to play there are only results`() {
        val schedule = at("2027-01-01T00:00:00Z")
        assertTrue(schedule.fixtures.isEmpty())
        assertEquals(8, schedule.results.size)
    }

    @Test
    fun `an empty schedule is empty`() {
        val schedule = seriesScheduleOf(emptyList(), 0L, ZoneOffset.UTC)
        assertTrue(schedule.live.isEmpty() && schedule.fixtures.isEmpty() && schedule.results.isEmpty())
    }

    @Test
    fun `a match being played leads, whatever its date`() {
        val playing = days.first().matches.first().copy(status = "Live", currentStatus = "Day 1", info = "In Progress")
        val schedule = seriesScheduleOf(
            listOf(days.first().copy(matches = listOf(playing))) + days.drop(1),
            Instant.parse("2026-09-22T00:00:00Z").toEpochMilli(),
            ZoneOffset.UTC,
        )
        assertEquals(listOf(playing.id), schedule.live.map { it.id })
        assertEquals(4, schedule.results.size)
    }

    @Test
    fun `matches with no start time keep Cricbuzz's heading, after the dated ones`() {
        val last = days.last()
        val undated = last.copy(label = "To be confirmed", matches = last.matches.map { it.copy(startDateMs = null) })
        val schedule = seriesScheduleOf(
            listOf(undated) + days.dropLast(1),
            Instant.parse("2026-09-22T00:00:00Z").toEpochMilli(),
            ZoneOffset.UTC,
        )
        assertEquals(null, schedule.fixtures.last().date)
        assertEquals("To be confirmed", schedule.fixtures.last().label)
    }

    @Test
    fun `a day says only as much of its date as it needs`() {
        val today = LocalDate.of(2026, 12, 24)
        fun title(day: LocalDate) = fixtureDayTitle(day, today, Locale.UK)
        assertEquals("Today", title(today))
        assertEquals("Tomorrow", title(today.plusDays(1)))
        assertEquals("Saturday 26", title(LocalDate.of(2026, 12, 26)))
        assertEquals("Friday 1 January 2027", title(LocalDate.of(2027, 1, 1)))
        assertEquals("Monday 30 November", title(LocalDate.of(2026, 11, 30)))
    }
}

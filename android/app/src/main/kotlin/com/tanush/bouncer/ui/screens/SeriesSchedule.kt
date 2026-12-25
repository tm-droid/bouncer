package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.SeriesMatchDay
import com.tanush.bouncer.ui.components.v2.MatchStatusType
import com.tanush.bouncer.ui.components.v2.determineMatchStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A series' matches in the order its page shows them: what is on, what is next, what has been. */
internal data class SeriesSchedule(
    val live: List<CricketMatch>,
    val fixtures: List<FixtureDay>,
    /** Newest first. */
    val results: List<CricketMatch>,
)

/** [date] is null for matches with no confirmed start; [label] is then Cricbuzz's own heading for them. */
internal data class FixtureDay(val date: LocalDate?, val label: String, val matches: List<CricketMatch>)

/**
 * [days] sorted for the page. Days are the reader's own, not Cricbuzz's, whose date can be the day before
 * the match starts here.
 *
 * A match the status classifier cannot place as finished (an abandoned one with no score reads as upcoming)
 * counts as a fixture only until a day after its start, or a washed-out game would head the list for good.
 */
internal fun seriesScheduleOf(
    days: List<SeriesMatchDay>,
    nowMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): SeriesSchedule {
    val all = days.flatMap { day -> day.matches.map { day.label to it } }.distinctBy { (_, match) -> match.id }
    val (live, rest) = all.partition { (_, match) -> determineMatchStatus(match) == MatchStatusType.Live }
    val (next, over) = rest.partition { (_, match) -> isStillToCome(match, nowMs) }
    return SeriesSchedule(
        live = live.map { it.second },
        fixtures = next
            .sortedBy { (_, match) -> match.startDateMs ?: Long.MAX_VALUE }
            .groupBy { (label, match) -> match.startDateMs?.let { dayOf(it, zone) } to label.takeIf { match.startDateMs == null } }
            .map { (key, matches) -> FixtureDay(key.first, matches.first().first, matches.map { it.second }) },
        results = over.map { it.second }.sortedByDescending { it.startDateMs ?: Long.MIN_VALUE },
    )
}

private fun isStillToCome(match: CricketMatch, nowMs: Long): Boolean =
    determineMatchStatus(match) != MatchStatusType.Completed &&
        (match.startDateMs ?: Long.MAX_VALUE) >= nowMs - STALE_FIXTURE_MS

internal fun dayOf(epochMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

/** "Today", "Saturday 26", "Friday 1 January", and the year when it is not this one. */
internal fun fixtureDayTitle(day: LocalDate, today: LocalDate, locale: Locale): String {
    val near = day in today.minusDays(1)..today.plusDays(1)
    if (near) return dayLabel(day, today, locale)
    val pattern = when {
        day.year != today.year -> "EEEE d MMMM yyyy"
        day.month != today.month -> "EEEE d MMMM"
        else -> "EEEE d"
    }
    return day.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private const val STALE_FIXTURE_MS = 24 * 60 * 60 * 1000L

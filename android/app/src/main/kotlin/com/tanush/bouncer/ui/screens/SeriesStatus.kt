package com.tanush.bouncer.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Series
import com.tanush.bouncer.ui.components.v2.BoardLine
import com.tanush.bouncer.ui.components.v2.MatchStatusType
import com.tanush.bouncer.ui.components.v2.battingIndexOf
import com.tanush.bouncer.ui.components.v2.boardLineOf
import com.tanush.bouncer.ui.components.v2.determineMatchStatus
import com.tanush.bouncer.ui.components.v2.heroOvers
import com.tanush.bouncer.ui.components.v2.matchStatusText
import com.tanush.bouncer.ui.components.v2.rememberMatchStartParts
import com.tanush.bouncer.ui.components.v2.scoreText
import com.tanush.bouncer.ui.components.v2.teamShortName
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// What a series is doing right now, for its one line in the list.

internal sealed interface SeriesStatus {
    data class Live(val count: Int) : SeriesStatus

    /** The one match that is on. [team] is the side batting, blank when [line] does not need it. */
    data class LiveLine(val team: String, val score: String, val overs: String?, val line: BoardLine) : SeriesStatus

    data class Next(val match: CricketMatch) : SeriesStatus
}

/** From the series' own [matches]: what is on, else the next one, else null and the row shows its dates. */
internal fun seriesStatusOf(matches: List<CricketMatch>, nowMs: Long): SeriesStatus? {
    val live = matches.filter { determineMatchStatus(it) == MatchStatusType.Live }
    if (live.isNotEmpty()) return live.singleOrNull()?.let(::liveLineOf) ?: SeriesStatus.Live(live.size)
    return matches
        .filter { it.teams.size >= 2 && determineMatchStatus(it) != MatchStatusType.Completed }
        .filter { (it.startDateMs ?: 0L) >= nowMs }
        .minByOrNull { it.startDateMs ?: Long.MAX_VALUE }
        ?.let(SeriesStatus::Next)
}

private fun liveLineOf(match: CricketMatch): SeriesStatus.LiveLine? {
    val line = boardLineOf(match, null) ?: return null
    val side = battingIndexOf(match)?.let(match.teams::getOrNull)
    if (side == null && line !is BoardLine.Status) return null
    return SeriesStatus.LiveLine(teamShortName(side?.name.orEmpty()), scoreText(side?.score.orEmpty()), side?.let(::heroOvers), line)
}

@Composable
internal fun seriesStatusText(status: SeriesStatus): String = when (status) {
    is SeriesStatus.Live -> stringResource(R.string.series_live_count, status.count)
    is SeriesStatus.LiveLine -> liveLineText(status)
    is SeriesStatus.Next -> nextMatchText(status.match)
}

@Composable
private fun liveLineText(status: SeriesStatus.LiveLine): String = when (val line = status.line) {
    is BoardLine.NeedFrom -> stringResource(R.string.series_live_need_from, status.team, line.runs, line.balls)
    is BoardLine.NeedToWin -> stringResource(R.string.series_live_need, status.team, line.runs)
    is BoardLine.Lead -> stringResource(R.string.series_live_lead, status.team, line.runs)
    is BoardLine.Trail -> stringResource(R.string.series_live_trail, status.team, line.runs)
    is BoardLine.HeadingFor -> if (status.overs == null) {
        stringResource(R.string.series_live_score, status.team, status.score)
    } else {
        stringResource(R.string.series_live_score_overs, status.team, status.score, status.overs)
    }
    is BoardLine.Status -> matchStatusText(line.text)
}

/** "Tomorrow, 2nd T20I" on a tour, whose sides are its name; "Today, 3:00 PM, Sixers v Heat" in a league. */
@Composable
private fun nextMatchText(match: CricketMatch): String {
    val (first, second) = match.teams
    val what = tellingMatchName(match)
        ?: stringResource(R.string.match_line_versus, teamShortName(first.name), teamShortName(second.name))
    val start = rememberMatchStartParts(match) ?: return what
    val today = LocalDate.now()
    return if (start.day == dayLabel(today, today)) {
        stringResource(R.string.series_next_today, start.day, start.time, what)
    } else {
        stringResource(R.string.series_next, start.day, what)
    }
}

/** "2nd T20I" or "Final". Null for "14th Match", which tells a reader nothing. */
internal fun tellingMatchName(match: CricketMatch): String? =
    match.matchDesc.trim().takeIf { TELLING_NAME.containsMatchIn(it) }

/** The Current list, most pressing first. */
internal class SeriesSections(val live: List<Series>, val now: List<Series>, val next: List<Series>)

/**
 * Series with a match on now, then those under way, then what is still to come, soonest first. The first two
 * lead with internationals, and one that is over but still listed is last of those under way. One whose dates
 * cannot be read is taken as under way: Cricbuzz listed it as current.
 */
internal fun seriesSections(
    series: List<Series>,
    liveIds: Set<String>,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): SeriesSections {
    val (live, rest) = series.partition { it.id in liveIds }
    val (next, now) = rest.partition { startDayOf(it, zone)?.isAfter(today) == true }
    return SeriesSections(
        live = live.sortedWith(BIGGEST_FIRST),
        now = now.sortedWith(compareBy<Series> { dayOf(it.endDate, zone)?.isBefore(today) == true }.then(BIGGEST_FIRST)),
        next = next.sortedBy { startDayOf(it, zone) },
    )
}

private val BIGGEST_FIRST = compareBy<Series>({ it.category.ordinal }, { isReserveSeries(it.name) })

private fun startDayOf(series: Series, zone: ZoneId): LocalDate? = dayOf(series.startDate, zone)

private fun dayOf(epochMs: String, zone: ZoneId): LocalDate? =
    epochMs.trim().toLongOrNull()?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

private val TELLING_NAME = Regex(
    """\b(?:Test|ODI|T20I?|\w*Final|Qualifier|Eliminator|Play-?off|Medal)\b""",
    RegexOption.IGNORE_CASE,
)

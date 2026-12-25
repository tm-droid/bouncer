package com.tanush.bouncer.ui

import com.tanush.bouncer.models.CricketMatch
import java.util.concurrent.TimeUnit

// The match Home leads with. No Compose, so it is tested.

/**
 * The match the reader most likely opened the app for: a followed team's, live (best-ranked favourite
 * first) or starting within a day; else the biggest live match; else a followed team's next within the
 * week; else the next match of note. Null only when there is nothing to come.
 */
internal fun heroMatchFor(matches: List<CricketMatch>, favouritesOrdered: List<String>, nowMs: Long): CricketMatch? {
    val names = favouritesOrdered.toSet()
    val followed = matches.filter { it.hasFavouriteTeam(names) }
    return followed.filter { it.isLive }.minByOrNull { it.bestRank(favouritesOrdered) }
        // One held up past its start time is still the one being waited for.
        ?: nextWithin(followed, nowMs, FOLLOWED_SOON_MS, LATE_MS)
        ?: biggestFirst(matches.filter { it.isLive }).firstOrNull()
        ?: nextWithin(followed, nowMs, FOLLOWED_WEEK_MS)
        ?: nextOfNote(matches, nowMs)
}

/** The soonest dated fixture still ahead of [nowMs]. */
fun nextUpcomingMatch(matches: List<CricketMatch>, nowMs: Long): CricketMatch? = nextWithin(matches, nowMs, Long.MAX_VALUE)

private fun nextWithin(matches: List<CricketMatch>, nowMs: Long, windowMs: Long, lateMs: Long = 0L): CricketMatch? =
    fixturesFrom(matches, nowMs, lateMs).firstOrNull { it.startsIn(nowMs) <= windowMs }

/** An international over the next two days before a club match in the next hour. */
private fun nextOfNote(matches: List<CricketMatch>, nowMs: Long): CricketMatch? {
    val fixtures = fixturesFrom(matches, nowMs)
    return biggestFirst(fixtures.filter { it.startsIn(nowMs) <= NEAR_MS }).firstOrNull() ?: fixtures.firstOrNull()
}

/** Dated and still to start, soonest first; at most [lateMs] past the time they were due. */
internal fun fixturesFrom(matches: List<CricketMatch>, nowMs: Long, lateMs: Long = 0L): List<CricketMatch> =
    matches.filter { it.isUpcoming && it.startsIn(nowMs) > -lateMs }.sortedBy { it.startsIn(nowMs) }

/** Milliseconds until it is due; one with no date never is. */
internal fun CricketMatch.startsIn(nowMs: Long): Long = startDateMs?.let { it - nowMs } ?: Long.MIN_VALUE

internal fun CricketMatch.hasFavouriteTeam(favouriteNames: Set<String>): Boolean =
    favouriteNames.isNotEmpty() && teams.any { it.name.trim().lowercase() in favouriteNames }

private fun CricketMatch.bestRank(favouritesOrdered: List<String>): Int =
    teams.minOf { t -> favouritesOrdered.indexOf(t.name.trim().lowercase()).let { if (it < 0) Int.MAX_VALUE else it } }

private val FOLLOWED_SOON_MS = TimeUnit.HOURS.toMillis(24)
private val FOLLOWED_WEEK_MS = TimeUnit.DAYS.toMillis(7)
private val LATE_MS = TimeUnit.HOURS.toMillis(6)

/** Near enough to fill a quiet page with. */
internal val NEAR_MS = TimeUnit.HOURS.toMillis(48)

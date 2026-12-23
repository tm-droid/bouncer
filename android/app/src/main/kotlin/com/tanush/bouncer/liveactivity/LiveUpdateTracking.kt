package com.tanush.bouncer.liveactivity

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Which matches are known to be live, from the two places that say so.
 *
 * [listed] is the last loaded match list's live matches, or null before one has loaded. [announced]
 * is every match whose start arrived as a push: in the background no list is fetched, so the cached
 * one goes on saying the match has not begun.
 */
data class LiveSightings(
    val listed: Set<String>? = null,
    val announced: Set<String> = emptySet(),
    /** Matches whose result is in. They keep their subscription but get no card in this process again. */
    val finished: Set<String> = emptySet(),
) {
    val ids: Set<String> get() = listed.orEmpty() + announced
}

/**
 * What the Live Update service has to know that outlives one run of it. The service stops when no
 * followed match is live, so whatever says "this one has started" cannot be kept inside it.
 */
object LiveUpdateTracking {
    private val _sightings = MutableStateFlow(LiveSightings())
    val sightings: StateFlow<LiveSightings> = _sightings.asStateFlow()

    val finished: Set<String> get() = _sightings.value.finished

    /** A result in the list retires a card too: the detail frame carrying it may never arrive. */
    fun noteListed(liveIds: Set<String>, finishedIds: Set<String> = emptySet()) =
        _sightings.update { it.copy(listed = liveIds, finished = it.finished + finishedIds) }

    fun noteAnnounced(matchId: String) = _sightings.update { it.copy(announced = it.announced + matchId) }

    fun markFinished(matchId: String) = _sightings.update { it.copy(finished = it.finished + matchId) }
}

/**
 * The followed matches that get a card. [live] is every match known to be live, or null when nothing
 * can say: unknown means track, because silently refusing to is the failure this feature once had.
 */
internal fun trackableIds(
    subscribed: Set<String>,
    live: Set<String>?,
    finished: Set<String>,
    dismissed: Set<String>,
): Set<String> = subscribed.filterTo(linkedSetOf()) { it !in finished && it !in dismissed && (live == null || it in live) }

/**
 * The card the service enters the foreground with, before it has read any list: the [current] one if
 * it is still wanted, else a match known to be live, else any that may be. Null when none may.
 */
internal fun foregroundCandidate(eligible: Set<String>, live: Set<String>, current: String?): String? =
    current?.takeIf { it in eligible } ?: eligible.firstOrNull { it in live } ?: eligible.firstOrNull()

/** The device's say in whether a start push may put a new card up. */
internal data class LiveCardGate(val notificationsAllowed: Boolean, val quietHours: Boolean)

/**
 * Whether a match's start push brings up its card. [eligible] is the followed matches that are not
 * finished or swiped away, so it carries the "Live score card" switch. Quiet hours hold back a card
 * that is not up yet; the next time the app is opened starts it.
 */
internal fun startsLiveCard(matchId: String, eligible: Set<String>, gate: LiveCardGate): Boolean =
    matchId in eligible && gate.notificationsAllowed && !gate.quietHours

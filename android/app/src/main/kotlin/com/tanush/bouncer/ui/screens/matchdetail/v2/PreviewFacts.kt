package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.runtime.Immutable
import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.history.isCricsheetOnly
import com.tanush.bouncer.data.report
import com.tanush.bouncer.data.repository.SeriesDiskCache
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.SeriesDetailScraper
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.screens.FormResult
import com.tanush.bouncer.ui.screens.formResult
import com.tanush.bouncer.ui.screens.resultsFor
import kotlin.math.roundToInt

// What is known of the two sides before they meet, off the composition.

/** Whole per cents that add up to 100, the draw's share included. */
@Immutable
internal data class PreviewChance(val first: Int, val second: Int, val draw: Int)

internal fun previewChanceOf(match: CricketMatch): PreviewChance? {
    val first = match.winProbability?.coerceIn(0.0, WHOLE)?.roundToInt() ?: return null
    val draw = match.winProbabilityDraw?.coerceIn(0.0, WHOLE - first)?.roundToInt() ?: 0
    return PreviewChance(first, (WHOLE.toInt() - first - draw).coerceAtLeast(0), draw)
}

/** A side's latest finished match. [side] is its index in that match, [result] how it went for them. */
@Immutable
internal data class LastResult(val match: CricketMatch, val side: Int, val result: FormResult)

/**
 * The last result of each side of [fixture] among [played], in the fixture's order. When the two last met
 * each other it is one result, told once.
 */
internal fun lastResultsOf(fixture: CricketMatch, played: List<CricketMatch>): List<LastResult> {
    val before = played.filter { it.id != fixture.id && it.teams.size == 2 && sameGame(it, fixture) }
    return fixture.teams.mapNotNull { team -> lastResultOf(team.name, before) }.distinctBy { it.match.id }
}

/** A series' own schedule does not say whether it is a women's one; being in the series settles it. */
private fun sameGame(match: CricketMatch, fixture: CricketMatch): Boolean =
    match.gender == fixture.gender || (match.seriesId.isNotBlank() && match.seriesId == fixture.seriesId)

/** Null when the latest one's result cannot be read: the match before it is not the last time out. */
private fun lastResultOf(team: String, played: List<CricketMatch>): LastResult? {
    val match = resultsFor(played, team).firstOrNull() ?: return null
    val side = match.teams.indexOfFirst { it.name.equals(team, ignoreCase = true) }
    return formResult(match, team)?.let { LastResult(match, side, it) }
}

/** From the recent list the app already has and the series' own schedule, which goes back further. */
internal suspend fun lastResultsBefore(fixture: CricketMatch): List<LastResult> {
    val recent = AppResult.runCatchingSuspend {
        MatchCacheService.getMatches(MatchCacheService.RECENT)
            ?: MatchCacheService.getOfflineMatches(MatchCacheService.RECENT, MatchCacheService.LAUNCH_SEED_MAX_AGE_MS)
    }
    val played = (recent as? AppResult.Success)?.data.orEmpty()
    return lastResultsOf(fixture, played + seriesMatches(fixture))
}

private suspend fun seriesMatches(fixture: CricketMatch): List<CricketMatch> {
    if (fixture.seriesId.isBlank() || fixture.isCricsheetOnly) return emptyList()
    val saved = SeriesDiskCache.readSchedule(fixture.seriesId)
    if (saved != null && System.currentTimeMillis() - saved.savedAtMs < SCHEDULE_FRESH_MS) {
        return saved.data.flatMap { it.matches }
    }
    return when (val fetched = SeriesDetailScraper().fetchSchedule(fixture.seriesId)) {
        is AppResult.Success -> {
            SeriesDiskCache.writeSchedule(fixture.seriesId, fetched.data)
            fetched.data.flatMap { it.matches }
        }
        else -> {
            (fetched as? AppResult.Error)?.report()
            saved?.data.orEmpty().flatMap { it.matches }
        }
    }
}

private const val WHOLE = 100.0

/** A result from this morning has to be here by the afternoon's match. */
private const val SCHEDULE_FRESH_MS = 2 * 3_600_000L

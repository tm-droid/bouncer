package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.MatchRepository
import com.tanush.bouncer.data.history.PastMatchSource
import com.tanush.bouncer.data.remote.H2HRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.utils.sentryBreadcrumb
import io.sentry.SentryLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The toss, officials and squads of a backfilled match, from the archive. */
internal suspend fun MutableStateFlow<MatchDetailViewModel.UiState>.loadPastInfo(match: CricketMatch, source: PastMatchSource) {
    source.info(match)?.let { info -> update { it.copy(pastInfo = info) } }
}

/** Head-to-head (Cricsheet pair file). */
internal suspend fun MutableStateFlow<MatchDetailViewModel.UiState>.loadHeadToHead(match: CricketMatch) {
    AppResult.runCatchingSuspend {
        val t1 = match.teams.getOrNull(0)?.name ?: return@runCatchingSuspend
        val t2 = match.teams.getOrNull(1)?.name ?: return@runCatchingSuspend
        // Cricsheet's record in this match's format; none (or a format it has no counters for)
        // leaves the Info tab to read `context.recordedMeetings()`.
        H2HRepository.getH2H(t1, t2, match.matchType)?.let { h2h -> update { it.copy(headToHead = h2h) } }
    }.onError { sentryBreadcrumb("match_detail_v2.h2h", "H2H fetch failed: ${it.message}", SentryLevel.WARNING) }
}

/** Cricinfo's match flow (reviews, powerplays, impact subs), then its pre-match pitch and team news. */
internal suspend fun MutableStateFlow<MatchDetailViewModel.UiState>.loadCricinfoData(url: String, repository: MatchRepository) {
    AppResult.runCatchingSuspend {
        val flow = repository.fetchMatchFlow(url)
        // Milestones alone are worth keeping: they are the worm and manhattan when the server
        // has no over history for the match.
        val hasAny = listOf(flow.drsReviews, flow.powerplays, flow.impactSubs, flow.overMilestones).any { it.isNotEmpty() }
        if (hasAny) update { it.copy(matchFlow = flow) }
    }.onError { sentryBreadcrumb("match_detail_v2.matchflow", "Match flow fetch failed: ${it.message}", SentryLevel.WARNING) }
    AppResult.runCatchingSuspend {
        repository.fetchPreMatchData(url)?.let { preMatch -> update { it.copy(preMatchData = preMatch) } }
    }.onError { sentryBreadcrumb("match_detail_v2.prematch", "Pre-match data fetch failed: ${it.message}", SentryLevel.WARNING) }
}

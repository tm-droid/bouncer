package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.data.history.CRICSHEET_PREFIX
import com.tanush.bouncer.data.history.HistoryCommentary
import com.tanush.bouncer.data.history.HistoryMatch
import com.tanush.bouncer.data.history.PastFeedSource
import com.tanush.bouncer.data.history.PastMatchSource
import com.tanush.bouncer.data.remote.LiveMatchDetailSource
import com.tanush.bouncer.data.history.resultText
import com.tanush.bouncer.data.history.scorecardOf
import com.tanush.bouncer.data.history.sideScoreOf
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.FailureKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The screen of a match that exists only on the Cricsheet site (`cs-` id), filled from its one
 * file: the card, the ball-by-ball, each side's score and the result line. Nothing else is asked
 * for, because no live source has a row for it.
 */
internal fun MatchDetailViewModel.UiState.withCricsheet(match: CricketMatch, history: HistoryMatch): MatchDetailViewModel.UiState {
    // The row's sides are Cricsheet's own names; position is the fallback for a spelling that differs.
    val sideOf = { slot: Int ->
        history.t.indexOfFirst { it.equals(match.teams.getOrNull(slot)?.name, ignoreCase = true) }.takeIf { it >= 0 } ?: slot
    }
    val (score1, overs1) = sideScoreOf(history, sideOf(0))
    val (score2, overs2) = sideScoreOf(history, sideOf(1))
    return copy(
        scorecard = scorecardOf(history).takeIf { it.innings.isNotEmpty() },
        commentary = HistoryCommentary.entries(history),
        commentaryError = null,
        pastFeedSource = PastFeedSource.CRICSHEET,
        hasOlderCommentary = false,
        liveVenue = venueOf(history),
        liveTeam1Score = score1,
        liveTeam1Overs = overs1,
        liveTeam2Score = score2,
        liveTeam2Overs = overs2,
        liveStatus = resultText(history),
        loadError = null,
    )
}

/** "Melbourne Cricket Ground", or "Wankhede Stadium, Mumbai" when the file names a city the ground's name lacks. */
internal fun venueOf(history: HistoryMatch): String? {
    val ground = history.ven?.takeIf { it.isNotBlank() } ?: return null
    val city = history.city?.takeIf { it.isNotBlank() && !ground.contains(it, ignoreCase = true) }
    return if (city == null) ground else "$ground, $city"
}

/** Reads the match's one Cricsheet file and fills the screen from it, or says it could not be read. */
internal suspend fun MutableStateFlow<MatchDetailViewModel.UiState>.loadCricsheet(match: CricketMatch, source: PastMatchSource) {
    val history = source.cricsheetMatch(match.id.removePrefix(CRICSHEET_PREFIX))
    update { state ->
        val filled = history?.let { state.withCricsheet(match, it) }
            ?: state.copy(
                loadError = "Couldn't load this match. Check your connection and retry.",
                scorecardFailure = FailureKind.Unknown,
            )
        filled.copy(commentaryLoading = false, scorecardLoading = false)
    }
}

/**
 * Fills a finished match's per-over points and wagon wheels when its card has none, so the charts draw: Cricbuzz's
 * own page, which a finished card comes from, carries neither. The archive or Cricsheet first (free, and
 * whole), then the row the server kept while it was on: the archive takes days to hold a match, and its
 * Graphs tab used to vanish the moment it ended. Needs a card already: a points-only one would close
 * the "no scorecard" gates while the tab still read empty.
 */
internal suspend fun MutableStateFlow<MatchDetailViewModel.UiState>.loadPastOvers(
    match: CricketMatch,
    source: PastMatchSource,
    live: LiveMatchDetailSource,
) {
    val card = value.scorecard ?: return
    if (!isMatchOver(match, value.liveStatus) || card.overs.isNotEmpty()) return
    val past = source.overs(match)
        ?: live.getScorecardForMatch(match.id)?.scorecard?.takeIf { it.overs.isNotEmpty() }
        ?: return
    update { st ->
        val current = st.scorecard
        if (current == null || current.overs.isNotEmpty()) return@update st
        st.copy(
            scorecard = current.copy(
                overs = past.overs,
                probabilityTeamId = past.probabilityTeamId ?: current.probabilityTeamId,
                wagon = current.wagon.ifEmpty { past.wagon },
            ),
        )
    }
}

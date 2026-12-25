package com.tanush.bouncer.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.SearchRepository.SearchResult.MatchResult
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.MatchCardV2
import com.tanush.bouncer.ui.components.v2.MatchLine
import com.tanush.bouncer.ui.components.v2.MatchRowFrame
import com.tanush.bouncer.ui.components.v2.SentenceRow
import com.tanush.bouncer.ui.components.v2.liveRowFactsOf
import com.tanush.bouncer.ui.components.v2.matchLineOf
import com.tanush.bouncer.ui.components.v2.resultWordsOf
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.nextUpcomingMatch
import com.tanush.bouncer.viewmodels.SearchTab

/**
 * The matches found: on the All tab the first live one gets a card to itself, and the rest are a line
 * each. [subject] is the team the reader searched for, when it was one.
 */
internal fun matchesSection(
    results: List<MatchResult>,
    limit: Int,
    compact: Boolean,
    subject: String?,
    actions: SearchActions,
): SearchSection? {
    if (results.isEmpty()) return null
    val nowMs = System.currentTimeMillis()
    val found = results.map { it.match }.distinctBy { it.id }
    val ordered = if (subject == null) found else subjectFirst(found, subject, nowMs)
    val lead = if (compact) ordered.firstOrNull { it.isLive && liveRowFactsOf(it) != null } else null
    val others = ordered.filterNot { it.id == lead?.id }
    val shown = others.take(limit)
    val nextId = subject?.let { name -> nextUpcomingMatch(ordered.filter { subjectSideOf(it, name) != null }, nowMs)?.id }
    val seeAll: (@Composable () -> Unit)? =
        if (others.size > shown.size) { { SeeAllRow(ordered.size) { actions.onSeeAll(SearchTab.MATCHES) } } } else null
    return SearchSection(results.maxOf { it.relevanceScore }) {
        if (lead != null) {
            item(key = "live_card") { SearchLiveCard(lead) { actions.onMatch(lead) } }
        }
        searchCard(
            items = shown,
            keyPrefix = "m",
            rowKey = { _, match -> "m_${match.id}" },
            footer = seeAll,
        ) { match ->
            SearchMatchRow(match, subject, isNext = match.id == nextId, onClick = { actions.onMatch(match) })
        }
    }
}

@Composable
private fun SearchMatchRow(match: CricketMatch, subject: String?, isNext: Boolean, onClick: () -> Unit) {
    val side = remember(match, subject) { subject?.let { subjectSideOf(match, it) } }
    val line = if (side != null) subjectLine(match, side, isNext) else null
    if (line == null) {
        MatchCardV2(match = match, onClick = onClick, showDivider = false)
    } else {
        MatchRowFrame(match = match, onClick = onClick) {
            SentenceRow(match, about = side ?: 0, context = "", shareCrests = false, trailing = null, line = line)
        }
    }
}

/** [match] from [side]'s end, under the other side's crest: whose page this is needs no saying on every row. */
@Composable
private fun subjectLine(match: CricketMatch, side: Int, isNext: Boolean): MatchLine? {
    val line = matchLineOf(match, side) ?: return null
    val other = match.teams[1 - side]
    val winner = remember(match) { resultWordsOf(match)?.winner }
    val words = when {
        winner == side -> R.string.search_match_beat
        winner != null -> R.string.search_match_lost
        isNext -> R.string.search_match_next
        else -> R.string.live_row_against
    }
    return line.copy(title = stringResource(words, teamShortName(other.name)), team = other)
}

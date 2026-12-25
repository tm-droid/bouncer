package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.MatchContextStore
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.models.MatchContext
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * What happened, once it is over: who won it, the best with bat and ball, then the server's words. The result
 * and every innings total are the header's; the full tables are Scorecard's; the probability arc is on Graphs.
 */
@Composable
fun SummaryTabV2(
    match: CricketMatch,
    scorecard: Scorecard?,
    /** False while the card is loading or when it could not be fetched: no card then does not mean none exists. */
    cardAnswered: Boolean,
    hasCommentary: Boolean,
    onOpenCommentary: () -> Unit,
    playersOfTheMatch: List<String> = emptyList(),
) {
    // First = loaded. Until the context file answers, an empty tab is not yet known to be empty.
    val context by produceState<Pair<Boolean, MatchContext?>>(initialValue = false to null, match.id) {
        value = true to MatchContextStore.get(match.id, finished = true)
    }
    val surface = matchSurfaceFor(context.second, isCompleted = true)
    val innings = scorecard?.innings.orEmpty()
    val featured = remember(playersOfTheMatch, innings) { featuredPlayersOf(playersOfTheMatch, innings) }
    val best = remember(innings, match.teams, featured) { bestPerformancesOf(innings, match, featured) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = CARD_GAP),
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        // Always first, as on Live: the list holds the first row it showed, and that was the commentary
        // link at the end, so the innings loaded above it and the tab opened scrolled past them.
        item(key = "top") { Spacer(Modifier) }
        if (featured.isNotEmpty()) item(key = "player_of_match") { PlayerOfTheMatchCard(featured) }
        if (best.isNotEmpty()) item(key = "best") { BestPerformancesCard(best) }
        overviewMatchSurface(surface)
        if (cardAnswered && surface == null && innings.isEmpty() && context.first) {
            item(key = "summary_empty") {
                EmptyStateV2(
                    icon = Icons.Outlined.SportsCricket,
                    title = stringResource(R.string.summary_empty_title),
                    subtitle = stringResource(R.string.summary_empty_subtitle),
                )
            }
        }
        if (hasCommentary) {
            item(key = "all_commentary") { CommentaryLinkCard(onOpenCommentary) }
        }
        item(key = "bottom") { Spacer(Modifier.height(BouncerThemeV2.spacing.xxl)) }
    }
}

/** The two highest scorers and the two best bowling figures of one innings, as the card ranks them. */
internal fun topPerformers(innings: Innings): Pair<List<BatsmanStats>, List<BowlerStats>> {
    val batters = innings.batsmen
        .filter { (it.runs.toIntOrNull() ?: 0) > 0 }
        .sortedWith(compareByDescending<BatsmanStats> { it.runs.toIntOrNull() ?: 0 }.thenBy { it.balls.toIntOrNull() ?: Int.MAX_VALUE })
        .take(TOP_PER_INNINGS)
    val bowlers = innings.bowlers
        .filter { (it.wickets.toIntOrNull() ?: 0) > 0 }
        .sortedWith(compareByDescending<BowlerStats> { it.wickets.toIntOrNull() ?: 0 }.thenBy { it.runs.toIntOrNull() ?: Int.MAX_VALUE })
        .take(TOP_PER_INNINGS)
    return batters to bowlers
}

private const val TOP_PER_INNINGS = 2

/** Which innings: the side in full, and its number when the side batted twice. */
@Immutable
internal data class InningsName(val team: String, val number: Int?)

/**
 * The scorecard's heading for an innings, read back into a side and a number. It is a code ("MLR"), with
 * the number after it in a Test ("NZ 1st Innings"), and once made a title of "NZ 1st Innings innings".
 */
internal fun inningsNameOf(heading: String, match: CricketMatch): InningsName = inningsNameOf(heading, match.teams)

internal fun inningsNameOf(heading: String, teams: List<CricketMatch.Team>): InningsName {
    val numbered = NUMBERED_INNINGS.find(heading)
    val side = (numbered?.groupValues?.get(1) ?: heading).trim()
    val team = teams.firstOrNull { team ->
        side.equals(team.name, ignoreCase = true) || side.equals(team.acronym, ignoreCase = true) ||
            side.equals(TeamAcronymManager.getAcronym(team.name), ignoreCase = true)
    }
    return InningsName(team?.name ?: side, numbered?.groupValues?.get(2)?.toIntOrNull())
}

private val NUMBERED_INNINGS = Regex("""^(.+?)\s+(\d)(?:st|nd)\s+inn""", RegexOption.IGNORE_CASE)

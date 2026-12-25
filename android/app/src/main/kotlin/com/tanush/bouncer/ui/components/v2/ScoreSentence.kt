package com.tanush.bouncer.ui.components.v2

import androidx.compose.runtime.Composable
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.utils.displayOvers

/**
 * The sentence the header speaks for [team]'s current innings ("India 187 for 4, 32.1 overs"), or
 * null before the side has a score. The collapsed bar reuses it so the screen's single live region
 * says the same thing whichever header is showing.
 */
@Composable
internal fun teamScoreSentence(team: CricketMatch.Team, isTest: Boolean): String? {
    val current = splitInningsScore(team.score).lastOrNull() ?: return null
    return scoreSentence(team.name.ifBlank { team.acronym }, current.runs, spokenWickets(current, isTest), heroOvers(team))
}

/**
 * What [VersusBoard]'s middle says: the featured side's score, or null while there is none. It goes on a
 * node that stays opaque, because Compose hides a transparent one from TalkBack and the board fades out
 * for a four, a six or a wicket just as this changes.
 */
@Composable
internal fun boardScoreSentence(match: CricketMatch, situation: LiveSituation?): String? {
    if (match.isCompleted || match.teams.size < 2) return null
    val side = featuredSideOf(match, situation) ?: return null
    return teamScoreSentence(match.teams[side], isTestMatch(match, situation))
}

internal fun heroOvers(team: CricketMatch.Team): String? =
    team.overs.takeIf { it.isNotBlank() && it != NOT_STARTED_OVERS }?.let { displayOvers(it) }

private const val NOT_STARTED_OVERS = "0.0"

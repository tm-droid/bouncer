package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.AnimatedScoreText
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.LiveNoteText
import com.tanush.bouncer.ui.components.v2.LiveRowFacts
import com.tanush.bouncer.ui.components.v2.MatchRowFrame
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.components.v2.liveRowFactsOf
import com.tanush.bouncer.ui.components.v2.liveSaysText
import com.tanush.bouncer.ui.components.v2.matchCardDescription
import com.tanush.bouncer.ui.components.v2.scoreText
import com.tanush.bouncer.ui.components.v2.shrinkToFit
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The live match a search was most likely for: the side batting and its score, then the other side. */
@Composable
internal fun SearchLiveCard(match: CricketMatch, onClick: () -> Unit) {
    val facts = remember(match) { liveRowFactsOf(match) } ?: return
    MatchRowFrame(
        match = match,
        onClick = onClick,
        modifier = Modifier.cardPart(first = true, last = true),
        description = remember(match) { matchCardDescription(match) },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = CARD_INSET, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LeadingSide(match.teams[facts.side], facts)
            OtherSide(match.teams[1 - facts.side])
        }
    }
}

@Composable
private fun LeadingSide(team: CricketMatch.Team, facts: LiveRowFacts) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SideCrest(team)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(teamShortName(team.name), style = typography.headlineMedium, color = colors.onSurface)
            val overs = facts.overs?.let { stringResource(R.string.series_overs, it) }
            val says = listOfNotNull(liveSaysText(facts), overs).joinToString(", ")
            if (says.isNotEmpty()) Text(says, style = typography.bodySmall, color = colors.textSecondary)
            facts.note?.let { LiveNoteText(it) }
        }
        if (facts.score.isNotBlank()) {
            Spacer(Modifier.width(12.dp))
            AnimatedScoreText(
                text = facts.score,
                style = typography.displayLarge,
                color = colors.batting,
                describedByParent = true,
                modifier = Modifier.widthIn(max = SCORE_ROOM).shrinkToFit(),
            )
        }
    }
}

@Composable
private fun OtherSide(team: CricketMatch.Team) {
    val colors = BouncerThemeV2.colors
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SideCrest(team)
        Spacer(Modifier.width(12.dp))
        Text(
            text = teamShortName(team.name),
            style = BouncerThemeV2.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        if (team.score.isNotBlank()) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = scoreText(team.score).replace("&", "and"),
                style = BouncerThemeV2.typography.scoreMedium,
                color = colors.textSecondary,
                maxLines = 1,
                modifier = Modifier.widthIn(max = SCORE_ROOM).shrinkToFit(),
            )
        }
    }
}

@Composable
private fun SideCrest(team: CricketMatch.Team) {
    TeamCrest(
        teamName = team.name,
        logoUrl = team.logoUrl,
        acronym = team.acronym.ifBlank { null },
        size = CREST,
        bare = true,
        modifier = Modifier.clearAndSetSemantics { },
    )
}

private val CREST = 36.dp

/** Past this a score in the largest text is drawn smaller, so that a name keeps room to be read. */
private val SCORE_ROOM = 160.dp

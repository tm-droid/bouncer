package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.premium.FigureRow
import com.tanush.bouncer.ui.components.premium.SpokenFigures
import com.tanush.bouncer.ui.components.premium.playerLink
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The match's lead story: the name, and the one figure it was given for. */
@Composable
internal fun PlayerOfTheMatchCard(players: List<FeaturedPlayer>) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    BouncerCard(Modifier.fillMaxWidth()) {
        players.forEachIndexed { index, player ->
            if (index > 0) CardHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .playerLink(player.name, player.profileUrl)
                    .semantics(mergeDescendants = true) { }
                    .padding(horizontal = CARD_INSET, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(player.name, style = typography.headlineMedium, color = colors.onSurface)
                    Text(
                        text = stringResource(R.string.match_info_player_of_match),
                        style = typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                if (player.figure.isNotEmpty()) {
                    Text(
                        text = player.figure,
                        style = typography.displayLarge,
                        color = colors.primaryText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun BestPerformancesCard(performances: List<Performance>) {
    BouncerCard(Modifier.fillMaxWidth()) {
        performances.forEachIndexed { index, one ->
            if (index > 0) CardHairline()
            FigureRow(
                title = AnnotatedString(one.player),
                detail = listOfNotNull(one.team.ifBlank { null }, noteText(one.note)).joinToString(", "),
                modifier = Modifier.playerLink(one.player, one.profileUrl),
            ) {
                SpokenFigures(spokenFigures(one)) {
                    RunsAndBalls(
                        runs = one.figure,
                        balls = one.took,
                        style = BouncerThemeV2.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

@Composable
private fun spokenFigures(one: Performance): String = if (one.isBowling) {
    stringResource(R.string.summary_spoken_bowling, one.figure.substringBefore('-'), one.figure.substringAfter('-'), one.took)
} else {
    stringResource(R.string.a11y_batter_runs_balls, one.figure.removeSuffix(NOT_OUT), one.took)
}

@Composable
private fun noteText(note: PerformanceNote): String? = when (note) {
    PerformanceNote.HighestScore -> stringResource(R.string.summary_highest_score)
    PerformanceNote.BestBowling -> stringResource(R.string.summary_best_bowling)
    PerformanceNote.Chasing -> stringResource(R.string.summary_in_the_chase)
    is PerformanceNote.InInnings -> stringResource(
        if (note.number == 1) R.string.scorecard_first_innings else R.string.scorecard_second_innings,
    )
    PerformanceNote.None -> null
}

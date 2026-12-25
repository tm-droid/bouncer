package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.ScrapedBatsman
import com.tanush.bouncer.models.ScrapedBowler
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.premium.SpokenFigures
import com.tanush.bouncer.ui.components.premium.indexOfPlayer
import com.tanush.bouncer.ui.components.premium.playerLink
import com.tanush.bouncer.ui.components.v2.BatIcon
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** Who is in and who is bowling. Either may be missing, and at a break both are. */
@Immutable
internal data class Crease(val batters: List<CreaseBatter>, val bowler: CreaseBowler?) {
    val isEmpty: Boolean get() = batters.isEmpty() && bowler == null
}

/**
 * The payload's pair and bowler, or the scorecard's not-out pair where it has none yet. The payload can
 * shorten a name that the card has whole.
 */
internal fun creaseOf(batsmen: List<ScrapedBatsman>, bowler: ScrapedBowler?, scorecard: Scorecard?): Crease {
    val card = scorecard?.innings?.lastOrNull()
    val listed = card?.batsmen.orEmpty()
    val bowlers = card?.bowlers.orEmpty()
    val batters = batsmen.take(PAIR).map { batter ->
        val row = listed.getOrNull(indexOfPlayer(listed.map { it.name }, batter.name))
        batter.toCrease().copy(name = fullNameOf(row?.name ?: batter.name), profileUrl = row?.profileUrl.orEmpty())
    }.ifEmpty { listed.filter { it.isNotOut }.take(PAIR).map { it.toCrease().copy(name = fullNameOf(it.name)) } }
    val bowling = bowler?.takeIf { it.name.isNotBlank() }?.let { now ->
        val row = bowlers.getOrNull(indexOfPlayer(bowlers.map { it.name }, now.name))
        now.toCrease().copy(name = fullNameOf(row?.name ?: now.name), profileUrl = row?.profileUrl.orEmpty())
    }
    return Crease(batters, bowling)
}

/** The pair at the crease, then the bowler under a line, each with room for a whole name. A tap opens the player. */
@Composable
internal fun CreaseCard(crease: Crease, modifier: Modifier = Modifier) {
    BouncerCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
            crease.batters.forEach { BatterLine(it) }
            if (crease.batters.isNotEmpty() && crease.bowler != null) CardHairline(Modifier.padding(vertical = 3.dp))
            crease.bowler?.let { BowlerLine(it) }
        }
    }
}

@Composable
private fun BatterLine(batter: CreaseBatter) {
    PlayerLine(batter.name, batter.profileUrl) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            CreaseName(batter.name, batter.onStrike, Modifier.weight(1f, fill = false))
            if (batter.onStrike) BatIcon(15.dp)
        }
        SpokenFigures(stringResource(R.string.a11y_batter_runs_balls, batter.runs, batter.balls)) {
            RunsAndBalls(batter.runs, batter.balls, Modifier.padding(start = 8.dp), style = BouncerThemeV2.typography.numeric)
        }
    }
}

@Composable
private fun PlayerLine(name: String, profileUrl: String, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().playerLink(name, profileUrl).heightIn(min = LINE).padding(horizontal = CARD_INSET),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun CreaseName(name: String, bold: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = name,
        style = BouncerThemeV2.typography.bodyMedium,
        fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal,
        color = BouncerThemeV2.colors.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun BowlerLine(bowler: CreaseBowler) {
    PlayerLine(bowler.name, bowler.profileUrl) {
        CreaseName(bowler.name, bold = false, Modifier.weight(1f))
        SpokenFigures(stringResource(R.string.a11y_bowling_figures, bowler.wickets, bowler.runs, bowler.overs, bowler.maidens)) {
            BowlerFigures(bowler)
        }
    }
}

/** "0-8 (0.4)": wickets and runs, and the overs they took. */
@Composable
private fun BowlerFigures(bowler: CreaseBowler) {
    Row {
        val typography = BouncerThemeV2.typography
        Text(
            text = "${bowler.wickets.ifBlank { "0" }}-${bowler.runs.ifBlank { "0" }}",
            style = typography.numeric,
            fontWeight = FontWeight.ExtraBold,
            color = BouncerThemeV2.colors.onSurface,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        if (bowler.overs.isNotBlank()) {
            Text(
                text = "(${bowler.overs})",
                style = typography.bodySmall,
                color = BouncerThemeV2.colors.textSecondary,
                maxLines = 1,
                modifier = Modifier.alignByBaseline().padding(start = 5.dp),
            )
        }
    }
}

private const val PAIR = 2
private val LINE = 34.dp

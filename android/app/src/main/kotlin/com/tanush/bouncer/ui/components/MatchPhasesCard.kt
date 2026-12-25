package com.tanush.bouncer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.premium.ChartCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Match phase data
 */
data class MatchPhaseData(
    val phaseName: String,
    val overs: String,
    val team1Runs: Int?,
    val team1Wickets: Int?,
    val team2Runs: Int? = null,
    val team2Wickets: Int? = null,
    /** The second side has batted, if not in this phase: a missing figure is a gap, not "yet to bat". */
    val team2Batted: Boolean = false,
    val keyEvent: String? = null,
    val momentumShift: MomentumShift? = null,
    val isActive: Boolean = false
)

enum class MomentumShift {
    TEAM1_STRONG,
    TEAM2_STRONG,
    BALANCED
}

/** What each side made of the start, the middle and the end of its innings, side by side. */
@Composable
internal fun MatchPhasesCard(phases: List<MatchPhaseData>, first: String, second: String, modifier: Modifier = Modifier) {
    val both = phases.any { it.team2Runs != null }
    ChartCard(stringResource(R.string.graphs_phases_title), phaseFactText(phaseFactOf(phases), first, second), modifier) {
        PhaseHeads(first, second.takeIf { both })
        phases.forEach { phase ->
            CardHairline()
            PhaseRow(phase, first, second.takeIf { both })
        }
    }
}

@Composable
private fun PhaseHeads(first: String, second: String?) {
    Row(Modifier.fillMaxWidth().padding(start = CARD_INSET, end = CARD_INSET, bottom = 8.dp).clearAndSetSemantics {}) {
        Spacer(Modifier.weight(NAME))
        listOfNotNull(first, second).forEach { name ->
            Text(
                text = name,
                style = BouncerThemeV2.typography.labelMedium,
                color = BouncerThemeV2.colors.textSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
        }
    }
}

@Composable
private fun PhaseRow(phase: MatchPhaseData, first: String, second: String?) {
    val name = phaseNameText(phase)
    val playing = if (phase.isActive) stringResource(R.string.graphs_phases_now) else null
    val spoken = listOfNotNull(
        name,
        playing,
        "$first ${spokenFigure(phase.team1Runs, phase.team1Wickets)}",
        second?.let { "$it ${spokenFigure(phase.team2Runs, phase.team2Wickets)}" },
    ).joinToString(", ")
    // Against a par score there is no faster side.
    val faster = phase.momentumShift.takeIf { phase.team1Runs != null && phase.team2Runs != null }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken }
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(NAME)) {
            Text(name, style = BouncerThemeV2.typography.bodyMedium, color = BouncerThemeV2.colors.onSurface)
            if (playing != null) {
                Text(playing, style = BouncerThemeV2.typography.bodySmall, color = BouncerThemeV2.colors.textSecondary)
            }
        }
        Figure(phase.team1Runs, phase.team1Wickets, faster == MomentumShift.TEAM1_STRONG)
        if (second != null) Figure(phase.team2Runs, phase.team2Wickets, faster == MomentumShift.TEAM2_STRONG)
    }
}

@Composable
private fun RowScope.Figure(runs: Int?, wickets: Int?, faster: Boolean) {
    Text(
        text = if (runs == null) "–" else listOfNotNull(runs, wickets).joinToString("/"),
        style = BouncerThemeV2.typography.numeric,
        fontWeight = if (faster) FontWeight.ExtraBold else FontWeight.Medium,
        color = if (runs == null) BouncerThemeV2.colors.textSecondary else BouncerThemeV2.colors.onSurface,
        textAlign = TextAlign.End,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun spokenFigure(runs: Int?, wickets: Int?): String {
    if (runs == null) return stringResource(R.string.graphs_phases_no_figure)
    val made = pluralStringResource(R.plurals.scorecard_wagon_runs, runs, runs)
    return if (wickets == null) made else "$made ${pluralStringResource(R.plurals.feed_wickets, wickets, wickets)}"
}

@Composable
private fun phaseNameText(phase: MatchPhaseData): String {
    val overs = phaseRange(phase.overs) ?: return phase.phaseName
    return when {
        overs.first == overs.last -> stringResource(R.string.winprob_over_label, overs.first.toString())
        overs.first == 1 -> stringResource(R.string.graphs_phases_first, overs.last)
        else -> stringResource(R.string.graphs_overs_range, overs.first, overs.last)
    }
}

@Composable
private fun phaseFactText(fact: PhaseFact, first: String, second: String): String {
    val side = { isFirst: Boolean -> if (isFirst) first else second }
    return when (fact) {
        is PhaseFact.SoFar -> stringResource(R.string.graphs_phases_so_far, side(fact.first))
        is PhaseFact.Every -> stringResource(R.string.graphs_phases_every, side(fact.first))
        is PhaseFact.Most -> stringResource(R.string.graphs_phases_most, side(fact.first), fact.won, fact.of)
        is PhaseFact.Shared -> pluralStringResource(R.plurals.graphs_phases_shared, fact.each, fact.each)
        PhaseFact.Level -> stringResource(R.string.graphs_phases_level)
        PhaseFact.Figures -> stringResource(R.string.graphs_phases_figures)
    }
}

/** The name of a part takes half as much again as a figure. */
private const val NAME = 1.5f

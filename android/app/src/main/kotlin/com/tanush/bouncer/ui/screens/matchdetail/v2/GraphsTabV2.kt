package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.models.WagonWheel
import com.tanush.bouncer.models.WinProbabilityPoint
import com.tanush.bouncer.ui.components.MatchPhasesCard
import com.tanush.bouncer.ui.components.MatchPredictionCard
import com.tanush.bouncer.ui.components.premium.OverBounceCard
import com.tanush.bouncer.ui.components.premium.RunPaceCard
import com.tanush.bouncer.ui.components.premium.WinProbabilityChartCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Every chart the match has data for, and nothing else, the one that says most first: who is likely to win,
 * how the two innings compare, the overs one by one, the parts of the innings, where the runs went, and what
 * else the win chance takes into account.
 *
 * Offered only when [hasGraphs] is true, so it is never a tab of empty states.
 */
@Composable
internal fun GraphsTabV2(
    match: CricketMatch,
    scorecard: Scorecard?,
    derived: OverviewDerivedData,
    probabilityHistory: List<WinProbabilityPoint>,
    situation: LiveSituation?,
    requiredRunRate: String?,
) {
    val win = remember(match, scorecard, derived, situation) { winChartOf(match, scorecard, derived.winWindow, situation) }
    val pace = remember(match, scorecard, derived, situation, requiredRunRate) {
        derived.worm?.let { paceChartOf(match, scorecard, it, situation, requiredRunRate) }
            ?: milestonePaceOf(match, scorecard, derived.milestones).takeIf { derived.worm == null }
    }
    val overs = remember(match, scorecard, derived, situation) { bounceChartOf(match, scorecard, derived.bounces, situation) }
    val wheels = remember(match, scorecard, situation) { inningsWheelsOf(match, scorecard, situation) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(CARD_GAP),
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        if (win != null) item(key = "win_prob_chart") { WinProbabilityChartCard(win) }
        if (pace != null) item(key = "scoring_graph") { RunPaceCard(pace) }
        if (overs != null) item(key = "over_bounces") { OverBounceCard(overs) }
        phases(match, scorecard, derived)
        wagonWheels(wheels)
        if (probabilityHistory.size >= 2 && match.teams.size >= 2) {
            item(key = "prediction_card") { WinFactors(match, probabilityHistory) }
        }
        item(key = "bottom") { Spacer(Modifier.height(BouncerThemeV2.spacing.xxl)) }
    }
}

private fun LazyListScope.phases(match: CricketMatch, scorecard: Scorecard?, derived: OverviewDerivedData) {
    if (derived.matchPhases.isEmpty() || match.teams.size < 2) return
    item(key = "match_phases_card") {
        val (first, second) = sideNames(match, scorecard, derived.worm)
        MatchPhasesCard(derived.matchPhases, first, second)
    }
}

/** Whether [GraphsTabV2] would draw at least one chart. Each clause is one of its gates. */
internal fun hasGraphs(
    match: CricketMatch,
    scorecard: Scorecard?,
    derived: OverviewDerivedData,
    probabilityHistory: List<WinProbabilityPoint>,
): Boolean {
    // Drawn only against two named sides.
    val sided = listOf(probabilityHistory.size >= 2, derived.milestones.isNotEmpty(), derived.matchPhases.isNotEmpty())
    val unsided = listOf(
        derived.worm != null,
        derived.bounces.isNotEmpty(),
        scorecard?.innings.orEmpty().indices.any { wagonWheelsFor(scorecard?.wagon.orEmpty(), it + 1).isNotEmpty() },
    )
    return (match.teams.size >= 2 && sided.any { it }) || unsided.any { it }
}

@Composable
private fun WinFactors(match: CricketMatch, history: List<WinProbabilityPoint>) {
    val labels = mapOf(
        "teams" to stringResource(R.string.prediction_factor_teams),
        "ground" to stringResource(R.string.prediction_factor_ground),
        "elevens" to stringResource(R.string.prediction_factor_elevens),
    )
    MatchPredictionCard(remember(match, history, labels) { predictionInfoFor(match, history, factorLabels = labels) })
}

/** The wheels of innings [number], and whose they are. */
internal class InningsWheels(val number: Int, val name: String, val secondInnings: Boolean, val lead: Boolean, val wheels: List<WagonWheel>)

/** Newest first: during a chase the chase is what is being read. */
internal fun inningsWheelsOf(match: CricketMatch, scorecard: Scorecard?, situation: LiveSituation?): List<InningsWheels> {
    val innings = scorecard?.innings.orEmpty()
    val teams = innings.indices.map { teamOfInnings(match, scorecard, it + 1) }
    val lead = leadTeamOf(match, scorecard, situation)
    return innings.indices.reversed().mapNotNull { i ->
        val wheels = wagonWheelsFor(scorecard?.wagon.orEmpty(), i + 1).ifEmpty { return@mapNotNull null }
        val team = teams[i]
        InningsWheels(
            number = i + 1,
            name = team?.let { sideName(match, it) } ?: teamShortName(innings[i].teamName),
            secondInnings = team != null && team in teams.take(i),
            lead = if (team == null || lead == null) i == innings.lastIndex else team == lead,
            wheels = wheels,
        )
    }
}

private fun LazyListScope.wagonWheels(innings: List<InningsWheels>) {
    innings.forEach { played ->
        item(key = "wagon_wheels_${played.number}") {
            val title = if (played.secondInnings) R.string.graphs_wagon_heading_second else R.string.graphs_wagon_heading
            WagonWheelsCard(stringResource(title, played.name), played.wheels, played.lead)
        }
    }
}

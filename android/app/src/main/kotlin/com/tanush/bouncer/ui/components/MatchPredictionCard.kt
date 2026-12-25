package com.tanush.bouncer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.premium.ChartCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlin.math.abs

data class MatchPredictionInfo(
    val team1Name: String,
    val team2Name: String,
    val team1WinProbability: Float,
    val team2WinProbability: Float,
    val tieDrawProbability: Float = 0f,
    val predictionFactors: List<PredictionFactor> = emptyList(),
    val predictedWinner: String = "",
    val predictionTrend: PredictionTrend = PredictionTrend.STABLE
)

data class PredictionFactor(
    val name: String,
    val impact: Float, // -1 to 1, negative favors team2, positive favors team1
    val description: String = ""
)

enum class PredictionTrend {
    TEAM1_RISING,
    TEAM2_RISING,
    STABLE
}

/** How much one factor moves the chance. Its exact size means nothing to a reader without the model beside it. */
internal enum class FactorWeight { NEITHER, LITTLE, LOT }

internal fun factorWeightOf(impact: Float): FactorWeight = when {
    abs(impact) < NOTICEABLE -> FactorWeight.NEITHER
    abs(impact) < STRONG -> FactorWeight.LITTLE
    else -> FactorWeight.LOT
}

/** What the win chance takes into account besides the score, and which side each thing helps. Nothing without any. */
@Composable
fun MatchPredictionCard(
    predictionInfo: MatchPredictionInfo,
    modifier: Modifier = Modifier
) {
    val factors = predictionInfo.predictionFactors.take(MAX_FACTORS)
    if (factors.isEmpty()) return
    ChartCard(stringResource(R.string.graphs_factors_title), stringResource(R.string.graphs_factors_fact), modifier) {
        factors.forEach { factor ->
            CardHairline()
            FactorRow(factor, teamShortName(if (factor.impact >= 0) predictionInfo.team1Name else predictionInfo.team2Name))
        }
    }
}

@Composable
private fun FactorRow(factor: PredictionFactor, helped: String) {
    val effect = when (factorWeightOf(factor.impact)) {
        FactorWeight.NEITHER -> stringResource(R.string.graphs_factors_neither)
        FactorWeight.LITTLE -> stringResource(R.string.graphs_factors_little, helped)
        FactorWeight.LOT -> stringResource(R.string.graphs_factors_lot, helped)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
    ) {
        Text(factor.name, style = BouncerThemeV2.typography.titleSmall, color = BouncerThemeV2.colors.onSurface)
        Text(effect, style = BouncerThemeV2.typography.bodySmall, color = BouncerThemeV2.colors.textSecondary)
    }
}

private const val MAX_FACTORS = 4

/** An impact of 1 is 25 points of win chance: these are one point and about twelve. */
private const val NOTICEABLE = 0.04f
private const val STRONG = 0.5f

// ── Previews ────────────────────────────────────────────────────────────────

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun MatchPredictionCardPreview() {
    com.tanush.bouncer.ui.theme.BouncerPreviewTheme {
        MatchPredictionCard(
            predictionInfo = MatchPredictionInfo(
                team1Name = "India",
                team2Name = "Australia",
                team1WinProbability = 62f,
                team2WinProbability = 38f,
                predictionFactors = listOf(
                    PredictionFactor("Teams", 0.4f),
                    PredictionFactor("Ground", -0.2f),
                ),
                predictionTrend = PredictionTrend.TEAM1_RISING
            )
        )
    }
}

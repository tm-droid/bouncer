package com.tanush.bouncer.ui.screens.matchdetail.v2

import com.tanush.bouncer.R
import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.MatchProjections
import androidx.annotation.StringRes
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.WinProbabilityPoint
import com.tanush.bouncer.models.WinProbFactor
import com.tanush.bouncer.ui.components.PredictionFactor
import kotlin.math.roundToInt
import com.tanush.bouncer.ui.components.MatchPredictionInfo
import com.tanush.bouncer.ui.components.PredictionTrend
import com.tanush.bouncer.utils.getMatchPhase
import java.util.Locale
import com.tanush.bouncer.utils.MatchPhase as StatusPhase

// Pure helpers the match tabs share.

/**
 * Bowler economy, preferring the scorecard's own figure.
 *
 * Over notation is not a decimal: "19.5" is 19 overs and 5 balls (119 balls), not 19.5 overs.
 * Dividing by the decimal reported 5.13 where the true figure was 5.04.
 */
/**
 * A required run rate worth showing, or null.
 *
 * The server sends `"0"` whenever a required rate does not exist — a first innings, a Test that is
 * not a fourth-innings chase, a completed chase — and `"RRR: 0"` is not a true statement about any
 * of them. Null is: there is no target to chase at this rate.
 */
internal fun meaningfulRequiredRunRate(raw: String?): String? =
    raw?.takeIf { it.isNotBlank() && (it.trim().toDoubleOrNull() ?: 0.0) > 0.0 }

internal fun computeEconomy(overs: String, runs: String, declared: String): String? =
    declared.takeIf { it.isNotBlank() } ?: run {
        val balls = CricketConstants.ballsFromOvers(overs) ?: return@run null
        val r = runs.toIntOrNull() ?: return@run null
        // Locale.US: cricket rates are dot-decimal by convention, and a comma-decimal locale
        // would render "8,33".
        MatchProjections.currentRunRate(r, balls)?.let { String.format(Locale.US, "%.2f", it) }
    }

internal fun predictionTrendFor(delta: Float): PredictionTrend = when {
    delta > 0.05f -> PredictionTrend.TEAM1_RISING
    delta < -0.05f -> PredictionTrend.TEAM2_RISING
    else -> PredictionTrend.STABLE
}

/** A factor of this size fills the card's bar. The model's largest groups move it about this far. */
private const val FULL_FACTOR = 0.25

/**
 * The model's own account of what moved the latest reading, as rows for the prediction card.
 *
 * [labels] maps the server's keys to words; a key with no label is one this build predates, and it
 * is dropped rather than shown under a name the app made up.
 */
internal fun predictionFactorsFor(
    factors: List<WinProbFactor>,
    labels: Map<String, String>,
): List<PredictionFactor> = factors.mapNotNull { factor ->
    val name = labels[factor.k] ?: return@mapNotNull null
    PredictionFactor(
        name = name,
        impact = (factor.d / FULL_FACTOR).toFloat().coerceIn(-1f, 1f),
        description = String.format(Locale.US, "%+d pts", (factor.d * PERCENT).roundToInt()),
    )
}

private const val PERCENT = 100

internal fun predictionInfoFor(
    match: CricketMatch,
    probabilityHistory: List<WinProbabilityPoint>,
    factorLabels: Map<String, String> = emptyMap(),
): MatchPredictionInfo {
    val latestProb = probabilityHistory.last()
    val prevProb = probabilityHistory[probabilityHistory.size - 2]
    val probDelta = latestProb.team1Probability - prevProb.team1Probability
    return MatchPredictionInfo(
        team1Name = match.teams[0].name,
        team2Name = match.teams[1].name,
        team1WinProbability = latestProb.team1Probability,
        team2WinProbability = latestProb.team2Probability,
        predictionTrend = predictionTrendFor(probDelta),
        predictedWinner = if (latestProb.team1Probability >= 0.5f) match.teams[0].name else match.teams[1].name,
        predictionFactors = predictionFactorsFor(latestProb.factors, factorLabels),
    )
}

private val pausedMessages = mapOf(
    StatusPhase.STUMPS to R.string.commentary_paused_stumps,
    StatusPhase.LUNCH to R.string.commentary_paused_lunch,
    StatusPhase.TEA to R.string.commentary_paused_tea,
    StatusPhase.DRINKS_BREAK to R.string.commentary_paused_drinks,
    StatusPhase.INNINGS_BREAK to R.string.commentary_paused_innings_break,
    StatusPhase.RAIN_DELAY to R.string.commentary_paused_rain,
    StatusPhase.BAD_LIGHT to R.string.commentary_paused_bad_light,
)

/** Why a live match has no lines, from its status: the stoppage it names, else that none came yet. */
@StringRes
internal fun commentaryPausedMessage(status: String): Int = pausedMessages[getMatchPhase(status)]
    ?: if (status.contains("break", ignoreCase = true)) R.string.commentary_paused_break else R.string.commentary_waiting

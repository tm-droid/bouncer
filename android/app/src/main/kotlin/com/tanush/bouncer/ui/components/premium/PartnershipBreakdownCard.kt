package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PartnershipStats
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.screens.matchdetail.v2.fullNameOf
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** One stand. [balls] is null when the card gives none. */
@Immutable
internal data class PartnershipEntry(
    val wicketNumber: Int,
    val batters: String,
    val runs: Int,
    val balls: Int?,
)

/** "Ben Duckett 30, Zak Crawley 31" for each stand, in the order the wickets fell. */
internal fun partnershipEntriesOf(stands: List<PartnershipStats>): List<PartnershipEntry> = stands.mapIndexed { index, stand ->
    PartnershipEntry(
        wicketNumber = index + 1,
        batters = listOf(stand.player1 to stand.contribution1, stand.player2 to stand.contribution2)
            .filter { (name, _) -> name.isNotBlank() }
            .joinToString(", ") { (name, runs) -> "${fullNameOf(name)} $runs".trim() },
        runs = stand.runs.toIntOrNull() ?: 0,
        balls = stand.balls.toIntOrNull()?.takeIf { it > 0 },
    )
}

/** Each stand as a row, with a bar as long as it was beside the innings' best. */
@Composable
internal fun PartnershipBreakdownCard(partnerships: List<PartnershipEntry>, modifier: Modifier = Modifier) {
    if (partnerships.isEmpty()) return
    val best = partnerships.maxOf { it.runs }
    Column(modifier.fillMaxWidth()) {
        CardTitle(stringResource(R.string.scorecard_partnerships))
        partnerships.forEachIndexed { index, stand ->
            if (index > 0) CardHairline()
            PartnershipRow(stand, best)
        }
    }
}

/**
 * Bar width as a fraction of the row: always finite, always within `0f..1f`.
 *
 * `maxRuns` is derived from scraped strings via `toIntOrNull() ?: 0`, so a partnership list none of
 * whose rows parsed yields a max of 0 and an unguarded `totalRuns / maxRuns` of `0f/0` = NaN.
 * `Modifier.fillMaxWidth(fraction = NaN)` does not degrade — it throws
 * `IllegalArgumentException: Cannot round NaN value`, taking down the Scorecard tab.
 */
internal fun partnershipBarFraction(totalRuns: Int, maxRuns: Int, progress: Float): Float =
    if (maxRuns <= 0) 0f else (totalRuns.toFloat() / maxRuns * progress).coerceIn(0f, 1f)

@Composable
private fun PartnershipRow(stand: PartnershipEntry, best: Int) {
    val runs = stand.runs.toString()
    val balls = stand.balls?.toString()
    val spoken = if (balls != null) stringResource(R.string.a11y_batter_runs_balls, runs, balls) else runs
    Column(Modifier.padding(bottom = 12.dp)) {
        FigureRow(
            title = AnnotatedString(stand.batters),
            detail = stringResource(R.string.scorecard_stand_wicket, ordinal(stand.wicketNumber)),
        ) {
            SpokenFigures(spoken) { RunsAndBalls(runs = runs, balls = balls) }
        }
        Box(
            Modifier
                .padding(horizontal = CARD_INSET)
                .fillMaxWidth(partnershipBarFraction(stand.runs, best, 1f))
                .height(BAR)
                .background(BouncerThemeV2.colors.gold, RoundedCornerShape(BAR / 2)),
        )
    }
}

/** "1st", "2nd", "3rd", "11th". */
internal fun ordinal(n: Int): String {
    val suffix = when {
        n % HUNDRED in TEENS -> "th"
        n % TEN == 1 -> "st"
        n % TEN == 2 -> "nd"
        n % TEN == 3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

private val BAR = 6.dp
private const val TEN = 10
private const val HUNDRED = 100
private val TEENS = 11..13

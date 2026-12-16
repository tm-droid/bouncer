package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.DrsReviewEvent
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.SectionHeaderV2
import com.tanush.bouncer.ui.components.v2.StatRowV2

/** Which side asked for the review, as Cricinfo's match notes put it: "(Batting)" or "(Bowling)". */
internal enum class ReviewSide { BATTING, BOWLING }

/**
 * What one review note actually says, with every blank field dropped.
 *
 * Cricinfo's note is the whole source: "Over 12.3: Review by India (Bowling), Decision Challenged -
 * LBW, Umpire - X, Batter - Y (Struck down)". It carries no ball tracking, no original on-field
 * call and no count of reviews left, so none of those is shown.
 */
internal data class DrsReviewFacts(
    val team: String?,
    val side: ReviewSide?,
    val over: String?,
    val decision: String?,
    val batter: String?,
    val umpire: String?,
    /** Cricinfo's "(Upheld)" against "(Struck down)". */
    val upheld: Boolean,
)

internal fun drsReviewFacts(review: DrsReviewEvent): DrsReviewFacts = DrsReviewFacts(
    team = review.teamName.trim().ifBlank { null },
    side = when (review.reviewType.trim().lowercase()) {
        "batting" -> ReviewSide.BATTING
        "bowling" -> ReviewSide.BOWLING
        else -> null
    },
    over = review.over.trim().ifBlank { null },
    decision = review.decision.trim().ifBlank { null },
    batter = review.batterName.trim().ifBlank { null },
    umpire = review.umpireName.trim().ifBlank { null },
    upheld = review.isUpheld,
)

/**
 * The latest review, as plain facts.
 *
 * It used to be a black ball-tracking plate: "PITCHING IN LINE", "IMPACT IN LINE", "WICKETS
 * HITTING", a drawn ball path, "UMPIRE'S DECISION OVERTURNED" and a large OUT/NOT OUT, all of them
 * constants or guesses. A failed review of a batter given out read "NOT OUT" beside "OVERTURNED".
 * The app knows only what the note says, so that is all this states, in the source's own words.
 */
@Composable
fun DRSReviewCard(
    review: DrsReviewEvent,
    modifier: Modifier = Modifier,
) {
    val facts = remember(review) { drsReviewFacts(review) }
    val rows = drsRows(facts)
    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeaderV2(title = stringResource(R.string.drs_latest_review))
        BouncerCard(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, (label, value) ->
                StatRowV2(label = label, value = value, showDivider = index < rows.lastIndex)
            }
        }
    }
}

@Composable
private fun drsRows(facts: DrsReviewFacts): List<Pair<String, String>> {
    val reviewedBy = facts.team?.let { reviewedByText(it, facts.side) }
    val outcome = stringResource(if (facts.upheld) R.string.drs_outcome_upheld else R.string.drs_outcome_struck_down)
    return listOfNotNull(
        reviewedBy?.let { stringResource(R.string.drs_reviewed_by) to it },
        facts.over?.let { stringResource(R.string.drs_over) to it },
        facts.decision?.let { stringResource(R.string.drs_decision_challenged) to it },
        facts.batter?.let { stringResource(R.string.premium_batter) to it },
        facts.umpire?.let { stringResource(R.string.drs_umpire) to it },
        stringResource(R.string.drs_outcome) to outcome,
    )
}

@Composable
private fun reviewedByText(team: String, side: ReviewSide?): String = when (side) {
    ReviewSide.BATTING -> stringResource(R.string.drs_team_batting, team)
    ReviewSide.BOWLING -> stringResource(R.string.drs_team_bowling, team)
    null -> team
}

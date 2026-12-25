package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.network.MatchSquads
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.ShimmerTableRows

/**
 * What the match knows that its scorecard does not: whether it is in play, the elevens (for who is still to
 * bat), the two sides as the header writes them, and who is on strike and bowling this moment.
 */
@Immutable
internal data class ScorecardPlay(
    val isLive: Boolean = false,
    val squads: MatchSquads? = null,
    val teams: List<CricketMatch.Team> = emptyList(),
    val strikerName: String? = null,
    val bowlerName: String? = null,
)

/**
 * The scorecard, its skeleton only while a load is in flight, and the empty state once it has finished with
 * nothing: a failed fetch leaves [scorecard] null with [isLoading] false, and used to spin for ever.
 * [match] names the sides in full and draws their crests; without it a card says what its heading does.
 */
@Composable
internal fun ScorecardTab(
    scorecard: Scorecard?,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
    squads: MatchSquads? = null,
    onRetry: (() -> Unit)? = null,
    match: CricketMatch? = null,
    strikerName: String? = null,
    bowlerName: String? = null,
) {
    when {
        isLoading && scorecard == null -> DelayedSkeleton(isLoading) {
            ShimmerTableRows(Modifier.fillMaxSize())
        }
        scorecard == null || scorecard.innings.isEmpty() -> EmptyStateV2(
            title = stringResource(R.string.state_scorecard_title),
            subtitle = stringResource(R.string.state_scorecard_cause),
            modifier = Modifier.fillMaxSize(),
            icon = Icons.Outlined.Scoreboard,
            onRetry = onRetry,
            actionLabel = onRetry?.let { stringResource(R.string.action_retry) },
        )
        else -> PremiumScorecardTab(
            scorecard = scorecard,
            play = ScorecardPlay(isLive, squads, match?.teams.orEmpty(), strikerName, bowlerName),
            modifier = modifier,
        )
    }
}

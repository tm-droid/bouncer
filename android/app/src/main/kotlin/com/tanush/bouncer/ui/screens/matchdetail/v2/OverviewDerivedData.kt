package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.analysis.CricketConstants.MatchFormat
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.data.remote.CommentaryEntry
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchFlowData
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.models.WinProbabilityPoint
import com.tanush.bouncer.ui.components.MatchPhaseData

/** Derived collections for the Live, Summary and Graphs tabs, memoized so per-ball recompositions don't re-derive them. */
internal class OverviewDerivedData(
    val fallbackBatsmen: List<BatsmanStats>,
    val fallbackHasNotOut: Boolean,
    val matchPhases: List<MatchPhaseData>,
    val latestLines: List<FeedLine>,
    val bounces: List<InningsBounces> = emptyList(),
    val winWindow: WinWindow = WinWindow(),
    /** Cricinfo's "50 runs in 6 overs" notes, over to runs. All there is when [worm] is null. */
    val milestones: List<Pair<Int, Int>> = emptyList(),
    /** Both innings from the server's over history; null falls back to the Cricinfo milestones. */
    val worm: OverWorm? = null,
)

@Composable
internal fun rememberOverviewDerivedData(
    match: CricketMatch,
    scorecard: Scorecard?,
    matchFlow: MatchFlowData?,
    isMatchActive: Boolean,
    probabilityHistory: List<WinProbabilityPoint>,
    commentary: List<CommentaryEntry>,
): OverviewDerivedData = remember(match, scorecard, matchFlow, isMatchActive, probabilityHistory, commentary) {
    val format = CricketConstants.formatFromMatchType(match.matchType, match.matchTitle)
    // The worm and phases compare one innings a side, which a Test does not have.
    val limitedOvers = format != MatchFormat.TEST
    val overMilestones = matchFlow?.overMilestones.orEmpty().takeIf { limitedOvers }.orEmpty()
    val worm = scorecard?.overs?.takeIf { limitedOvers }?.let(::overWormOf)
    val latestInnings = scorecard?.innings?.lastOrNull()
    val notOutBatsmen = latestInnings?.batsmen?.filter { it.isNotOut }?.take(2).orEmpty()

    OverviewDerivedData(
        fallbackBatsmen = notOutBatsmen.ifEmpty { latestInnings?.batsmen?.takeLast(2).orEmpty() },
        fallbackHasNotOut = notOutBatsmen.isNotEmpty(),
        matchPhases = when {
            !limitedOvers -> emptyList()
            worm != null -> inningsPhases(scorecard.overs.orEmpty(), format, isMatchActive)
            else -> buildMatchPhases(
                overMilestones = overMilestones,
                powerplays = matchFlow?.powerplays ?: emptyList(),
                scorecard = scorecard,
                isLive = isMatchActive,
                format = format,
            )
        },
        bounces = inningsBouncesOf(scorecard, format),
        winWindow = winWindowOf(probabilityHistory, scorecard, limitedOvers),
        milestones = overMilestones,
        worm = worm,
        latestLines = meaningfulLines(commentary),
    )
}

/** One line of the Live tab's short feed: the ball it is about ("20.3"), or null for a bulletin, and the words. */
@Immutable
internal data class FeedLine(val ball: String?, val text: String)

internal fun feedLineOf(text: String): FeedLine = feedLineOf(CommentaryEntry(text = text, event = null))

private fun feedLineOf(entry: CommentaryEntry): FeedLine = entry.parseBall().let { FeedLine(it.ballLabel, it.ballText) }

/**
 * The newest few lines worth printing on the Live tab, one per delivery. Three, not five: the feed is
 * one swipe away.
 *
 * Told apart by the commentary tab's own rule, over the rows and not their text: by text alone a
 * wide and the ball after it share a label, and so do the same balls of two innings, and only the
 * longer line of each survived.
 */
internal fun meaningfulLines(commentary: List<CommentaryEntry>): List<FeedLine> =
    filterCommentary(commentary, CommentaryFilter.ALL).asSequence()
        .filter { it.text.length > 2 && it.text != "Loading commentary..." }
        .take(LATEST_LINES)
        .map(::feedLineOf)
        .toList()

private const val LATEST_LINES = 3

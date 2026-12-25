package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.models.ScrapedBatsman
import com.tanush.bouncer.models.ScrapedBowler
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.ShimmerCommentaryList

/**
 * The match while it is on: who is in and who is bowling, then every ball. The score, the chase and the
 * win chance are the header's, and the charts have their own tab.
 */
@Composable
internal fun LiveTabV2(
    source: FeedSource,
    batsmen: List<ScrapedBatsman>,
    bowler: ScrapedBowler?,
    isLoading: Boolean,
    failure: FailureKind?,
    onRetry: () -> Unit,
    scrollToTop: Int = 0,
) {
    val crease = remember(batsmen, bowler, source.scorecard) { creaseOf(batsmen, bowler, source.scorecard) }
    MatchFeed(source, isLive = true, scrollToTop = scrollToTop, showFeed = source.commentary.isNotEmpty()) {
        if (!crease.isEmpty) {
            item(key = "crease") { CreaseCard(crease, Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP)) }
        }
        if (source.commentary.isEmpty()) noFeedYet(source, isLoading, failure, onRetry)
    }
}

/** What stands in for the feed: it is coming, it failed, or the reason nobody is bowling. */
private fun LazyListScope.noFeedYet(source: FeedSource, isLoading: Boolean, failure: FailureKind?, onRetry: () -> Unit) {
    item(key = "no_feed") {
        when {
            isLoading -> DelayedSkeleton(isLoading) { ShimmerCommentaryList(Modifier.fillMaxWidth()) }
            failure != null -> FailedState(failure, onRetry)
            else -> CommentaryPausedCard(stringResource(commentaryPausedMessage(source.match.currentStatus)))
        }
    }
}

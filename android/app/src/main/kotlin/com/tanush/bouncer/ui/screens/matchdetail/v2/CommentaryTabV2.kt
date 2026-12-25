package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.ShimmerCommentaryList

/** The whole feed on a page of its own, for a match that is over or not yet under way. In play it is on Live. */
@Composable
internal fun CommentaryTabV2(
    source: FeedSource,
    isLoading: Boolean,
    failure: FailureKind?,
    onRetry: () -> Unit,
    /** Switches to the Info tab; null when the match has none. */
    onOpenInfo: (() -> Unit)? = null,
    scrollToTop: Int = 0,
) {
    when {
        isLoading -> DelayedSkeleton(isLoading) { ShimmerCommentaryList(modifier = Modifier.fillMaxSize()) }
        source.commentary.isNotEmpty() -> MatchFeed(source, isLive = false, scrollToTop = scrollToTop)
        failure != null -> FailedState(failure, onRetry)
        else -> CommentaryEmptyState(source.match.currentStatus, onOpenInfo)
    }
}

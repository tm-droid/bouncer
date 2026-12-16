package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchFlowData
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.models.ScrapedBatsman
import com.tanush.bouncer.models.ScrapedBowler
import com.tanush.bouncer.ui.components.premium.DRSReviewCard
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.SectionHeaderV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * The state of play, while there is play: who is in, the stand, the last wicket, who is bowling,
 * and the latest lines (the forecast lives in the fixed header). Everything else has its own tab — the charts are on Graphs,
 * the fall of wickets on Scorecard, the preview and head to head on Info — and nothing here
 * restates the fixed header above the pager (score, status, CRR/RRR, this over).
 */
@Composable
internal fun LiveTabV2(
    match: CricketMatch,
    batsmen: List<ScrapedBatsman>,
    bowler: ScrapedBowler?,
    scorecard: Scorecard?,
    matchFlow: MatchFlowData?,
    derived: OverviewDerivedData,
    streamingCommentary: String,
    onOpenCommentary: () -> Unit,
    scrollToTop: Int = 0,
) {
    val spacing = BouncerThemeV2.spacing
    val partnership = remember(scorecard) { scorecard?.innings?.lastOrNull()?.let(::currentPartnership) }
    val listState = rememberLazyListState()
    ScrollToTopEffect(scrollToTop, listState)
    // Lines on this tab are the table's own commentary, so each can be reported (long press).
    CompositionLocalProvider(LocalCommentaryReportMatchId provides match.id) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            overviewBatsmen(batsmen, isMatchActive = true, isCompleted = false, derived.fallbackBatsmen, derived.fallbackHasNotOut)
            // Only beside a pair at the crease (the payload's, or the card's not-out pair at a break):
            // without one, the last innings' stand is not "current".
            if (partnership != null && (batsmen.isNotEmpty() || derived.fallbackHasNotOut)) {
                item(key = "partnership") { PartnershipLine(partnership) }
            }
            overviewLiveSituation(match, isMatchActive = true)
            overviewBowler(bowler, isMatchActive = true, isCompleted = false, scorecard)
            liveLatestReview(matchFlow)
            liveRecentCommentary(match, streamingCommentary, derived.meaningfulCommentary, onOpenCommentary)
            item(key = "bottom") { Spacer(Modifier.height(spacing.xxl)) }
        }
    }
}

@Composable
private fun PartnershipLine(partnership: Pair<Int, Int>) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    BouncerCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(BouncerThemeV2.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.live_partnership),
                style = typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.live_partnership_value, partnership.first, partnership.second),
                style = typography.numeric,
                color = colors.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** The most recent review, while play is on. The whole match's reviews are a fact on Info. */
private fun LazyListScope.liveLatestReview(matchFlow: MatchFlowData?) {
    val latest = matchFlow?.drsReviews?.lastOrNull() ?: return
    item(key = "drs_card") {
        DRSReviewCard(review = latest)
    }
}

/** The newest few lines, with the way to the whole feed. Three, not five: the feed is one swipe away. */
private fun LazyListScope.liveRecentCommentary(
    match: CricketMatch,
    streamingCommentary: String,
    meaningfulCommentary: List<String>,
    onOpenCommentary: () -> Unit,
) {
    val hasStreaming = streamingCommentary.isNotBlank()
    if (meaningfulCommentary.isEmpty() && !hasStreaming) {
        item(key = "no_commentary") {
            CommentaryLineCard(text = commentaryPausedMessage(match, isCompleted = false), highlighted = false, muted = true)
        }
        return
    }
    item(key = "commentary_header") {
        SectionHeaderV2(
            title = stringResource(R.string.overview_recent_commentary),
            action = stringResource(R.string.live_all_commentary),
            onAction = onOpenCommentary,
        )
    }
    item(key = "commentary_ai_note") { CommentaryAiNote() }
    if (hasStreaming) {
        item(key = "streaming_commentary") {
            CommentaryLineCard(text = cleanCommentary(streamingCommentary), highlighted = true, reportable = true)
        }
    }
    // Keyed by position, not by the line's hash: two identical commentary lines are ordinary
    // (successive dot balls read the same) and a repeated key is a hard crash.
    val recent = meaningfulCommentary.take(RECENT_LINES)
    recent.forEachIndexed { idx, line ->
        item(key = "live_comm_$idx") { CommentaryLineCard(text = cleanCommentary(line), highlighted = false, reportable = true) }
    }
}

private const val RECENT_LINES = 3

/**
 * One line of commentary as a card. [reportable] lines open the same long-press menu as the
 * Commentary tab's (copy, share, report this line); the paused notice is not a line and has none.
 */
@Composable
internal fun CommentaryLineCard(text: String, highlighted: Boolean, muted: Boolean = false, reportable: Boolean = false) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    // The ball in progress reads first by weight. It was drawn in the fill gold, which is the
    // interactive colour and, in light mode, 1.7:1 on white.
    val textColor = if (muted) colors.textSecondary else colors.onSurface
    // Cricbuzz marks its non-delivery bulletins ("<b>12:10 Local Time…</b>") with bold tags. The
    // Commentary tab rendered them; this card printed them literally.
    val shown = remember(text) { parseBoldTags(text) }
    var showMenu by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.commentary_line_actions)
    val longPress = if (reportable) {
        Modifier
            .pointerInput(Unit) { detectTapGestures(onLongPress = { showMenu = true }) }
            .semantics {
                onLongClick(label = menuLabel) {
                    showMenu = true
                    true
                }
            }
    } else {
        Modifier
    }
    Box {
        BouncerCard(modifier = longPress) {
            Text(
                text = shown,
                style = typography.bodyMedium,
                fontWeight = if (highlighted) FontWeight.SemiBold else null,
                color = textColor,
                modifier = Modifier.padding(spacing.md),
            )
        }
        if (reportable) {
            CommentaryLineMenu(expanded = showMenu, shareText = shown.text, onDismiss = { showMenu = false })
        }
    }
}

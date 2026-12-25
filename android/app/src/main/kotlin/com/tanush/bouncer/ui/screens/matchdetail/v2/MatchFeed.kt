package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.data.remote.CommentaryEntry
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.viewmodels.CommentaryEventKind
import com.tanush.bouncer.viewmodels.CommentaryEventPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the feed reads from the match screen, for the Live page and the Commentary page alike. */
@Stable
internal class FeedSource(
    val match: CricketMatch,
    val situation: LiveSituation?,
    val commentary: List<CommentaryEntry>,
    val scorecard: Scorecard?,
    val names: FeedNames,
    /** The payload's bowler, for the over in progress. */
    val nowBowling: String?,
    val paging: OlderPaging,
    val eventPages: Map<CommentaryEventKind, CommentaryEventPage>,
    val onOpenEvents: ((CommentaryEventKind) -> Unit)?,
    val onLoadOlderEvents: ((CommentaryEventKind) -> Unit)?,
    /** Names a source that is not the table's own lines (Cricsheet's ball-by-ball). */
    val caption: String?,
    /** The unfiltered feed when the screen has already built it, so opening the page does not. */
    val prebuilt: CommentaryFeed?,
    /** The newest line as it types out. Read inside its own row: it changes some 14 times a second. */
    val streaming: () -> String,
)

/**
 * All the commentary, an over to a card, newest first, under whatever [header] the page opens with. The
 * small menu in the first card narrows it to wickets or boundaries. The list of who was out is the
 * Scorecard's.
 */
@Composable
internal fun MatchFeed(
    source: FeedSource,
    isLive: Boolean,
    scrollToTop: Int,
    /** False before there is a line, when [header] says why. */
    showFeed: Boolean = true,
    header: LazyListScope.() -> Unit = {},
) {
    var filter by rememberSaveable { mutableStateOf(CommentaryFilter.ALL) }
    val eventKind = filter.eventKind
    val eventPage = eventKind?.let { source.eventPages[it] }
    // Asked of the table for the whole match the first time a filter is chosen: the loaded pages alone
    // hold the last few overs' events and nothing before them.
    LaunchedEffect(eventKind) { eventKind?.let { source.onOpenEvents?.invoke(it) } }
    val feed = rememberFeed(source, filter, eventPage?.entries.orEmpty())
    val finished = source.match.isCompleted
    val cards = remember(feed, finished) { if (finished) withClosingNotes(feed.cards) else feed.cards }
    val words = remember(cards, source.names, filter) { wordsOf(cards, source.names, byOver = filter == CommentaryFilter.ALL) }
    val menu = @Composable { FeedMenu(filter) { filter = it } }

    val listState = rememberLazyListState()
    ScrollToTopEffect(scrollToTop, listState)
    val scope = rememberCoroutineScope()
    val offLatest by remember { derivedStateOf { listState.firstVisibleItemIndex > LATEST_WITHIN } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            // A lazy list holds the first row it was showing, by key. This one is always first, so a card
            // that loads late cannot push the page's opening off the top.
            item(key = "top") { Spacer(Modifier.fillMaxWidth().height(CARD_GAP)) }
            header()
            when {
                !showFeed -> Unit
                cards.isEmpty() -> item(key = "feed_empty") {
                    EmptyFeedCard(menu, loading = eventPage?.loading == true, whole = eventPage?.loaded == true)
                }
                else -> feedCards(cards, words, source, filter, menu)
            }
            if (showFeed) olderAndSource(olderPagingFor(filter, source.paging, eventPage, source.onLoadOlderEvents), source.caption)
        }
        LatestPill(
            visible = isLive && offLatest,
            onClick = { scope.launch { listState.animateScrollToItem(0) } },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
        )
    }
}

/**
 * Filtering, parsing and grouping run off the main thread for every live update. The first frame uses the
 * feed the screen built ahead, or builds one there and then, so the page never opens empty; later updates
 * keep the previous feed until the new one is ready.
 */
@Composable
private fun rememberFeed(source: FeedSource, filter: CommentaryFilter, eventRows: List<CommentaryEntry>): CommentaryFeed {
    val first = remember {
        source.prebuilt?.takeIf { filter == CommentaryFilter.ALL && it.blocks.isNotEmpty() }
            ?: buildCommentaryFeed(source.commentary, filter)
    }
    val feed by produceState(first, source.commentary, filter, eventRows) {
        value = withContext(Dispatchers.Default) { buildCommentaryFeed(source.commentary, filter, eventRows) }
    }
    return feed
}

/**
 * Each card's lines as they read, worked out a card at a time as it is drawn. A filtered list's lines are overs
 * apart, so there each stands alone.
 */
private fun wordsOf(cards: List<FeedCard>, names: FeedNames, byOver: Boolean): List<Lazy<List<String>>> =
    cards.map { card ->
        lazy(LazyThreadSafetyMode.NONE) {
            val lines = card.lines.map { it.ball.ballText }
            if (byOver) names.shortened(lines) else lines.flatMap { names.shortened(listOf(it)) }
        }
    }

private fun LazyListScope.feedCards(
    cards: List<FeedCard>,
    words: List<Lazy<List<String>>>,
    source: FeedSource,
    filter: CommentaryFilter,
    menu: @Composable () -> Unit,
) {
    val byOver = filter == CommentaryFilter.ALL
    val newestOver = cards.firstOrNull { it.over != null }
    cards.forEachIndexed { index, card ->
        if (byOver && card.startsInnings) {
            item(key = "inns_${card.key}", contentType = "innings") { InningsHeading(card.innings, source) }
        }
        val headed = index == 0 || card.over != null || !byOver
        if (headed) {
            item(key = card.key, contentType = "heading") {
                CardRow(first = true, last = false) {
                    CardHeading(card, card === newestOver, byOver, source, menu.takeIf { index == 0 })
                }
            }
        }
        itemsIndexed(
            items = card.lines,
            key = { _, line -> line.key },
            contentType = { _, line -> if (line.ball.ballLabel == null) "note" else "ball" },
        ) { i, line ->
            CardRow(
                first = !headed && line === card.lines.first(),
                last = line === card.lines.last(),
                modifier = Modifier.animateItem(),
            ) {
                FeedLine(line, words[index].value[i], source, arriving = index == 0 && line === card.lines.first())
            }
        }
    }
}

@Composable
private fun CardHeading(card: FeedCard, newestOver: Boolean, byOver: Boolean, source: FeedSource, menu: (@Composable () -> Unit)?) {
    when {
        card.over != null -> OverHeading(card, newestOver, source, menu)
        byOver -> FeedHeading(null, null, menu ?: {})
        else -> FeedInningsHeading(card.innings, source, menu)
    }
}

/** [arriving] is the newest line, which types itself out. */
@Composable
private fun FeedLine(line: FeedLineItem, words: String, source: FeedSource, arriving: Boolean) {
    if (line.ball.ballLabel == null) {
        NoteLine(words)
    } else {
        BallLine(
            ball = line.ball,
            words = words,
            dismissal = remember(line, source.scorecard) { dismissalOn(line.ball, source.scorecard) },
            streaming = source.streaming.takeIf { arriving },
        )
    }
}

private fun LazyListScope.olderAndSource(older: OlderPaging, caption: String?) {
    older.onLoad?.let { load -> item(key = "load_older") { LoadOlderRow(older.isLoading, load) } }
    caption?.let { item(key = "source") { SourceCaption(it) } }
}

/** The header, a crease card and the first over's heading are still "the latest". */
private const val LATEST_WITHIN = 4

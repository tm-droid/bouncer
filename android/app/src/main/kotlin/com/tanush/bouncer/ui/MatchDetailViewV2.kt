package com.tanush.bouncer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.ArchivedInfo
import com.tanush.bouncer.data.history.PastFeedSource
import com.tanush.bouncer.managers.MatchSubscriptionManager
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.BatsmanMilestoneCard
import com.tanush.bouncer.ui.components.premium.ScorecardTab
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.MatchFollowSheet
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.ReminderBottomSheet
import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.screens.matchdetail.v2.CommentaryFeed
import com.tanush.bouncer.ui.screens.matchdetail.v2.CommentaryFilter
import com.tanush.bouncer.ui.screens.matchdetail.v2.CommentaryTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.FeedSource
import com.tanush.bouncer.ui.screens.matchdetail.v2.GraphsTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.HighlightsTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.InfoTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.LiveTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.MatchPhase
import com.tanush.bouncer.ui.screens.matchdetail.v2.MatchTab
import com.tanush.bouncer.ui.screens.matchdetail.v2.MatchTabContent
import com.tanush.bouncer.ui.screens.matchdetail.v2.OlderPaging
import com.tanush.bouncer.ui.screens.matchdetail.v2.SquadsTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.SummaryTabV2
import com.tanush.bouncer.ui.screens.matchdetail.v2.buildCommentaryFeed
import com.tanush.bouncer.ui.screens.matchdetail.v2.feedNamesOf
import com.tanush.bouncer.ui.screens.matchdetail.v2.buildOverStrip
import com.tanush.bouncer.ui.screens.matchdetail.v2.hasGraphs
import com.tanush.bouncer.ui.screens.matchdetail.v2.matchPhaseOf
import com.tanush.bouncer.ui.screens.matchdetail.v2.matchTabsFor
import com.tanush.bouncer.ui.screens.matchdetail.v2.meaningfulRequiredRunRate
import com.tanush.bouncer.ui.screens.matchdetail.v2.pageFor
import com.tanush.bouncer.ui.screens.matchdetail.v2.rememberHeaderCollapse
import com.tanush.bouncer.ui.screens.matchdetail.v2.rememberOverviewDerivedData
import com.tanush.bouncer.ui.screens.matchdetail.v2.titleRes
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.bouncerScreenBackground
import com.tanush.bouncer.viewmodels.HighlightsViewModel
import com.tanush.bouncer.viewmodels.MatchDetailViewModel
import com.tanush.bouncer.viewmodels.mergedProbabilityHistory
import com.tanush.bouncer.viewmodels.probabilityHistoryFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The match screen: the fixed score header, then the tabs [matchTabsFor] offers for the match's
 * state — Info first for a fixture, Live while it is on, Summary once it is over.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchDetailViewV2(
    match: CricketMatch,
    onBackClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing

    val context = LocalContext.current
    val vm: MatchDetailViewModel = viewModel(
        key = MatchDetailViewModel.storeKey(match.id),
        factory = MatchDetailViewModel.factory(match),
    )
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    // Not read here: a line types out word by word, and reading it would redraw the screen each time.
    val streamingCommentary = vm.streamingCommentary.collectAsStateWithLifecycle()
    val commentaryEventPages by vm.commentaryEvents.pages.collectAsStateWithLifecycle()

    // The ViewModel is keyed on the match id, so it keeps the entry it was constructed with while
    // this parameter is recomputed from the matches list on every poll. Handing the newer entry
    // over is what lets a match the server is not writing follow the list instead of freezing on
    // its open-time score — see MatchDetailViewModel.onMatchUpdated.
    LaunchedEffect(match) { vm.onMatchUpdated(match) }

    val highlightsViewModel: HighlightsViewModel = viewModel(
        key = HighlightsViewModel.storeKey(match.id),
        factory = HighlightsViewModel.factory(context, match.id),
    )
    val highlights by highlightsViewModel.highlights.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    // Bumped when the selected tab is tapped again; the tabs that scroll read it.
    var topSignal by remember { mutableIntStateOf(0) }
    // Pull-to-refresh runs the retry load; it ends when both loads have cleared. The VM's own
    // state is read, since the collected copy lags the synchronous update the retry makes.
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing, uiState.scorecardLoading, uiState.commentaryLoading) {
        val state = vm.uiState.value
        if (refreshing && !state.scorecardLoading && !state.commentaryLoading) refreshing = false
    }

    var showReminderSheet by rememberSaveable { mutableStateOf(false) }
    var showNotifPrefsSheet by rememberSaveable { mutableStateOf(false) }
    val followedCards by MatchSubscriptionManager.subscriptions.collectAsStateWithLifecycle()
    val followedAlerts by MatchSubscriptionManager.alertPrefs.collectAsStateWithLifecycle()
    val isFollowing = match.id in followedCards || followedAlerts[match.id]?.anyOn == true

    val team1 = match.teams.getOrNull(0)
    val team2 = match.teams.getOrNull(1)
    val score1 = uiState.liveTeam1Score.ifBlank { team1?.score ?: "" }
    val score2 = uiState.liveTeam2Score.ifBlank { team2?.score ?: "" }
    val overs1 = uiState.liveTeam1Overs.ifBlank { team1?.overs ?: "" }
    val overs2 = uiState.liveTeam2Overs.ifBlank { team2?.overs ?: "" }

    // Live status from the server payload supersedes the static status captured at nav time,
    // so the header/badge/result banner update when a match progresses or finishes while open.
    // matchStatus is derived (by lazy) from currentStatus, so overriding it re-derives for free.
    val liveStatus = uiState.liveStatus?.takeIf { it.isNotBlank() } ?: match.currentStatus
    // The stored probability is whatever the match list had; the detail payload is fresher, so it
    // wins when present. A completed match resolves its own from the result string.
    val liveWinProbability = uiState.liveWinProbability ?: match.winProbability
    val liveDrawProbability = uiState.liveDrawProbability ?: match.winProbabilityDraw
    val prematch = uiState.liveWinProbabilityIsPrematch || match.winProbabilityIsPrematch
    val liveMatch = if (match.teams.size >= 2) {
        match.withArchivedInfo(uiState.pastInfo).copy(
            currentStatus = liveStatus,
            venue = match.venue.ifBlank { uiState.liveVenue.orEmpty() },
            winProbability = liveWinProbability,
            winProbabilityDraw = liveDrawProbability,
            winProbabilityIsPrematch = prematch,
            teams = match.teams.mapIndexed { i, team ->
                when (i) {
                    0 -> team.copy(score = score1.ifBlank { team.score }, overs = overs1.ifBlank { team.overs })
                    1 -> team.copy(score = score2.ifBlank { team.score }, overs = overs2.ifBlank { team.overs })
                    else -> team
                }
            },
        ).let {
            // A finished match has a result, not a forecast: the draw segment goes with the
            // prediction it belonged to, or a completed Test would keep showing a chance of a draw
            // that has already not happened.
            if (it.isCompleted) {
                it.copy(
                    winProbability = it.resolvedWinProbability(),
                    winProbabilityDraw = null,
                    winProbabilityIsPrematch = false,
                )
            } else {
                it
            }
        }
    } else {
        match.copy(
            currentStatus = liveStatus,
            winProbability = liveWinProbability,
            winProbabilityDraw = liveDrawProbability,
            winProbabilityIsPrematch = prematch,
        )
    }

    // The whole match's series where the server recorded one, not only this screen's time open.
    val probabilityHistory = remember(uiState.scorecard, uiState.probabilityHistory, match.teams) {
        mergedProbabilityHistory(probabilityHistoryFrom(uiState.scorecard, match.teams), uiState.probabilityHistory)
    }
    val phase = matchPhaseOf(liveMatch)
    // Derived once for the three tabs that read it: Live, Summary and Graphs. This recomposes on
    // every ball of a live match, and every list transform in it is remembered against its inputs.
    val derived = rememberOverviewDerivedData(
        match = liveMatch,
        scorecard = uiState.scorecard,
        matchFlow = uiState.matchFlow,
        isMatchActive = phase == MatchPhase.IN_PLAY,
        probabilityHistory = probabilityHistory,
        commentary = uiState.commentary,
    )
    val tabs = matchTabsFor(
        phase,
        MatchTabContent(
            scorecard = uiState.scorecardLoading || uiState.scorecard?.innings?.isNotEmpty() == true,
            commentary = uiState.commentaryLoading || uiState.commentary.isNotEmpty(),
            graphs = hasGraphs(liveMatch, uiState.scorecard, derived, probabilityHistory),
            squads = uiState.squads != null,
            highlights = highlights.isNotEmpty(),
        ),
    )
    // The selection is a tab, and the pager is rebuilt on it whenever the set changes (Graphs
    // arriving with the first plotted over, a match starting or ending under the reader): an index
    // carried across would land on whichever tab now sits there. See pageFor.
    var selectedTab by rememberSaveable { mutableStateOf<MatchTab?>(null) }
    val pagerState = key(tabs) { rememberPagerState(initialPage = pageFor(tabs, selectedTab)) { tabs.size } }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page -> tabs.getOrNull(page)?.let { selectedTab = it } }
    }
    val collapse = rememberHeaderCollapse()
    // A new tab starts with the hero showing: its own list is at the top.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { collapse.rest() }
    }
    // Built off the main thread as the feed arrives: a finished match's is thousands of balls, and
    // the tab parsed every one of them in the frame that opened it.
    val feedLines = uiState.commentary
    val prebuiltFeed by produceState<CommentaryFeed?>(null, feedLines) {
        value = withContext(Dispatchers.Default) { buildCommentaryFeed(feedLines, CommentaryFilter.ALL) }
    }
    fun opener(tab: MatchTab): () -> Unit = {
        val page = tabs.indexOf(tab)
        if (page >= 0) scope.launch { pagerState.animateScrollToPage(page) }
    }

    val feedSource = FeedSource(
        match = liveMatch,
        situation = uiState.situation,
        commentary = uiState.commentary,
        scorecard = uiState.scorecard,
        names = remember(uiState.scorecard, uiState.squads) { feedNamesOf(uiState.scorecard, uiState.squads) },
        nowBowling = uiState.bowler?.name,
        paging = OlderPaging(vm::loadOlderCommentary.takeIf { uiState.hasOlderCommentary }, uiState.olderCommentaryLoading),
        // Cricsheet's feed is the whole match, already loaded; the table holds no events for it, so the
        // filters narrow what is here instead of asking.
        eventPages = if (uiState.pastFeedSource != null) emptyMap() else commentaryEventPages,
        onOpenEvents = vm.commentaryEvents::open.takeIf { uiState.pastFeedSource == null },
        onLoadOlderEvents = vm.commentaryEvents::loadOlder.takeIf { uiState.pastFeedSource == null },
        caption = when (uiState.pastFeedSource) {
            PastFeedSource.CRICSHEET -> stringResource(R.string.commentary_source_cricsheet)
            PastFeedSource.ARCHIVE_DELIVERIES -> archiveDeliveriesCaption(uiState.pastFeedPartial)
            else -> null
        },
        prebuilt = prebuiltFeed,
        streaming = { streamingCommentary.value },
    )
    val commentaryFailure = uiState.commentaryErrorKind.takeIf { uiState.commentaryError != null }

    Scaffold(
        containerColor = colors.background,
        // The header takes the top inset itself, because its black runs under the status bar.
        contentWindowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize().nestedScroll(collapse.connection)) {
            // For the header to mark a four, six or wicket as it lands.
            val overStrip = remember(uiState.commentary, uiState.recentBalls, uiState.recentBallsOver, uiState.situation?.inningsId) {
                buildOverStrip(uiState.commentary, uiState.recentBalls, uiState.recentBallsOver, uiState.situation?.inningsId)
            }

            MatchDetailHeader(
                match = liveMatch,
                situation = uiState.situation,
                lastUpdatedMs = uiState.lastUpdatedMs,
                overStrip = overStrip,
                loaded = !uiState.commentaryLoading && !uiState.scorecardLoading,
                collapse = collapse,
                onBack = onBackClick,
                actions = {
                    MatchBarActions(
                        match = liveMatch,
                        isFollowing = isFollowing,
                        onFollow = { showNotifPrefsSheet = true },
                        onRemind = { showReminderSheet = true },
                    )
                },
            ) {
                MatchTabRow(
                    tabs = tabs,
                    pagerState = pagerState,
                    title = { it.titleRes(uiState.squads?.hasPlayingXi == true, phase == MatchPhase.UPCOMING) },
                    onTabClick = { index ->
                        if (pagerState.currentPage == index) {
                            topSignal++
                            collapse.expand()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                )
            }

            // Live-data failure: static match info below still renders; this offers the retry.
            if (uiState.loadError != null) {
                StaleDataBanner(
                    // Unknown claims nothing: "offline" is only said when a throwable proved it.
                    kind = uiState.loadErrorKind.takeIf { it != FailureKind.Unknown } ?: FailureKind.Server,
                    savedAtMs = null,
                    onRetry = vm::retryInitialLoad,
                )
            }

            // ── Tab Content ──
            // Inside the collapse connection: the header takes the pull first, then the refresh.
            PullRefreshWrapperV2(
                isRefreshing = refreshing,
                onRefresh = {
                    refreshing = true
                    vm.retryInitialLoad()
                },
                modifier = Modifier
                    .weight(1f)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .bouncerScreenBackground(),
            ) { page ->
                when (tabs.getOrNull(page) ?: return@HorizontalPager) {
                    MatchTab.LIVE -> LiveTabV2(
                        source = feedSource,
                        batsmen = uiState.batsmen,
                        bowler = uiState.bowler,
                        isLoading = uiState.commentaryLoading,
                        failure = commentaryFailure,
                        onRetry = vm::retryInitialLoad,
                        scrollToTop = topSignal,
                    )
                    MatchTab.SUMMARY -> SummaryTabV2(
                        match = liveMatch,
                        scorecard = uiState.scorecard,
                        cardAnswered = !uiState.scorecardLoading && uiState.scorecardFailure == null,
                        hasCommentary = MatchTab.COMMENTARY in tabs,
                        onOpenCommentary = opener(MatchTab.COMMENTARY),
                        playersOfTheMatch = uiState.pastInfo?.playersOfTheMatch.orEmpty(),
                    )
                    MatchTab.SCORECARD -> ScorecardTab(
                        scorecard = uiState.scorecard,
                        isLoading = uiState.scorecardLoading,
                        // The screen's phase, not the list's status: after the toss the status line
                        // reads "India opt to bowl" for the whole first innings.
                        isLive = phase == MatchPhase.IN_PLAY,
                        squads = uiState.squads,
                        onRetry = vm::retryInitialLoad,
                        match = liveMatch,
                        strikerName = uiState.batsmen.firstOrNull { it.isStriker }?.name,
                        bowlerName = uiState.bowler?.name,
                    )
                    MatchTab.COMMENTARY -> CommentaryTabV2(
                        source = feedSource,
                        isLoading = uiState.commentaryLoading,
                        failure = commentaryFailure,
                        onRetry = vm::retryInitialLoad,
                        onOpenInfo = opener(MatchTab.INFO).takeIf { MatchTab.INFO in tabs },
                        scrollToTop = topSignal,
                    )
                    MatchTab.GRAPHS -> GraphsTabV2(
                        match = liveMatch,
                        scorecard = uiState.scorecard,
                        derived = derived,
                        probabilityHistory = probabilityHistory,
                        situation = uiState.situation,
                        requiredRunRate = meaningfulRequiredRunRate(uiState.liveRequiredRunRate),
                    )
                    MatchTab.SQUADS -> SquadsTabV2(
                        match = liveMatch,
                        squads = uiState.squads,
                        impactSubs = uiState.matchFlow?.impactSubs.orEmpty(),
                        teamNews = uiState.preMatchData?.teamNews,
                    )
                    // The live entry, not the one this screen opened with: Info's Test day and toss
                    // rows read the status line.
                    MatchTab.INFO -> InfoTabV2(
                        match = liveMatch,
                        preMatchData = uiState.preMatchData,
                        headToHead = uiState.headToHead,
                        archivedInfo = uiState.pastInfo,
                        situation = uiState.situation,
                        onOpenSquads = opener(MatchTab.SQUADS).takeIf { MatchTab.SQUADS in tabs },
                        latestReview = uiState.matchFlow?.drsReviews?.lastOrNull(),
                    )
                    MatchTab.HIGHLIGHTS -> HighlightsTabV2(highlights = highlights)
                }
            }
            }
            }

            uiState.batsmanMilestone?.let { milestone ->
                BatsmanMilestoneCard(
                    milestoneInfo = milestone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = spacing.lg)
                        .align(Alignment.BottomCenter),
                )
            }
        }

        if (showReminderSheet) {
            ReminderBottomSheet(
                matchId = match.id,
                matchTitle = match.matchTitle,
                matchStartTime = match.startDateMs ?: 0L,
                onDismiss = { showReminderSheet = false },
            )
        }

        if (showNotifPrefsSheet) {
            MatchFollowSheet(
                matchId = match.id,
                matchTitle = match.matchTitle,
                onDismiss = { showNotifPrefsSheet = false },
            )
        }
    }
}

/** The caption under a backfilled match's ball-by-ball lines, with a note for an innings the source only partly has. */
@Composable
private fun archiveDeliveriesCaption(partial: List<Int>): String {
    val base = stringResource(R.string.commentary_source_archive_deliveries)
    if (partial.isEmpty()) return base
    return base + " " + stringResource(R.string.commentary_source_partial, partial.joinToString(", "))
}

/** The match with the toss and umpires a backfilled card knows, where the list entry had none. */
private fun CricketMatch.withArchivedInfo(info: ArchivedInfo?): CricketMatch {
    if (info == null) return this
    return copy(
        tossWinner = tossWinner ?: info.tossWinner,
        tossDecision = tossDecision ?: info.tossDecision.takeIf { info.tossWinner != null },
        umpire1 = umpire1 ?: info.umpires.getOrNull(0),
        umpire2 = umpire2 ?: info.umpires.getOrNull(1),
    )
}

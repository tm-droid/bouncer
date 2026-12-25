package com.tanush.bouncer.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.BallEvent
import com.tanush.bouncer.ui.components.v2.BlackHeader
import com.tanush.bouncer.ui.components.v2.BlackHeaderBar
import com.tanush.bouncer.ui.components.v2.BoardLines
import com.tanush.bouncer.ui.components.v2.EventMoment
import com.tanush.bouncer.ui.components.v2.EventMomentV2
import com.tanush.bouncer.ui.components.v2.FreshnessLabel
import com.tanush.bouncer.ui.components.v2.MOMENT_MILLIS
import com.tanush.bouncer.ui.components.v2.MatchStatusType
import com.tanush.bouncer.ui.components.v2.ResultBoard
import com.tanush.bouncer.ui.components.v2.VersusBoard
import com.tanush.bouncer.ui.components.v2.ballEventOf
import com.tanush.bouncer.ui.components.v2.boardScoreSentence
import com.tanush.bouncer.ui.components.v2.determineMatchStatus
import com.tanush.bouncer.ui.components.v2.rememberFreshness
import com.tanush.bouncer.ui.components.v2.scoreSemantics
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.screens.matchdetail.v2.BallWatch
import com.tanush.bouncer.ui.screens.matchdetail.v2.HeaderCollapseState
import com.tanush.bouncer.ui.screens.matchdetail.v2.OverStrip
import com.tanush.bouncer.ui.screens.matchdetail.v2.pullsHeader
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.HapticEvent
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.utils.rememberHapticFeedback
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Past halfway the bar is what the reader sees, so it takes taps; before that the board keeps them. */
private const val BAR_TOUCH_FRACTION = 0.5f

/**
 * The black top of the match screen: the bar, the scoreboard, and [tabs] at its foot. As a tab scrolls
 * the board shrinks away by [collapse]'s offset and the score moves into the bar, so the tabs stay put
 * under it rather than being overlapped. [overStrip] is the over being bowled, and [loaded] whether
 * everything the screen opens with has arrived.
 */
@Composable
internal fun MatchDetailHeader(
    match: CricketMatch,
    situation: LiveSituation?,
    lastUpdatedMs: Long?,
    overStrip: OverStrip?,
    loaded: Boolean,
    collapse: HeaderCollapseState,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    tabs: @Composable () -> Unit,
) {
    val barScore = remember(collapse) { derivedStateOf { collapse.fraction > 0f } }
    val barTouchable = remember(collapse) { derivedStateOf { collapse.fraction > BAR_TOUCH_FRACTION } }
    val moment = rememberEventMoment(overStrip, loaded)
    val spoken = boardScoreSentence(match, situation).takeUnless { barTouchable.value }
    BlackHeader(Modifier.pullsHeader()) {
        BlackHeaderBar(onBack = onBack, actions = actions) {
            BarContent(match, situation, collapse, showScore = barScore.value, touchable = barTouchable.value)
        }
        BoardArea(collapse, moment, spoken) {
            ScoreBoard(
                match = match,
                situation = situation,
                lastUpdatedMs = lastUpdatedMs,
                collapse = collapse,
                tappable = moment == null,
                modifier = Modifier
                    .silentWhen(barTouchable.value)
                    .graphicsLayer { alpha = 1f - collapse.fraction }
                    .onSizeChanged { collapse.setRange(it.height.toFloat()) },
            )
        }
        tabs()
    }
}

/** The bar's two readings, one fading into the other: which match it is, and its score. */
@Composable
private fun BarContent(
    match: CricketMatch,
    situation: LiveSituation?,
    collapse: HeaderCollapseState,
    showScore: Boolean,
    touchable: Boolean,
) {
    Box(contentAlignment = Alignment.CenterStart) {
        MatchBarTitle(
            match = match,
            enabled = !touchable,
            modifier = Modifier.graphicsLayer { alpha = 1f - collapse.fraction }.silentWhen(touchable),
        )
        if (showScore) {
            CollapsedScore(
                match = match,
                situation = situation,
                touchable = touchable,
                onExpand = collapse::expand,
                modifier = Modifier.silentWhen(!touchable).graphicsLayer { alpha = collapse.fraction },
            )
        }
    }
}

/**
 * The [board], shrinking as the page scrolls, and stepping aside for a four, a six or a wicket. [spoken] is
 * its score, the screen's live region while the board is open: here and not on the board, which TalkBack
 * cannot see once it has faded out.
 */
@Composable
private fun BoardArea(
    collapse: HeaderCollapseState,
    moment: EventMoment?,
    spoken: String?,
    board: @Composable () -> Unit,
) {
    // Kept while it fades. One is gone before the other comes, so the two are never read through each other.
    var shown by remember { mutableStateOf(moment) }
    if (moment != null) shown = moment
    val score = animateFloatAsState(
        targetValue = if (moment == null) 1f else 0f,
        animationSpec = tween(BouncerMotion.Duration.Medium),
        label = "scoreAside",
    )
    val aside by remember(score) { derivedStateOf { score.value < 1f } }
    val live = if (spoken != null) Modifier.scoreSemantics(spoken, live = true) else Modifier
    Box(Modifier.fillMaxWidth().clipToBounds().collapsedBy(collapse).then(live)) {
        Box(Modifier.fillMaxWidth().graphicsLayer { alpha = (score.value * 2f - 1f).coerceAtLeast(0f) }) { board() }
        shown?.takeIf { aside || moment != null }?.let {
            EventMomentV2(
                moment = it,
                modifier = Modifier.matchParentSize().graphicsLayer {
                    alpha = (1f - score.value * 2f).coerceAtLeast(0f) * (1f - collapse.fraction)
                },
            )
        }
    }
}

/** The half of the header that has faded out is not read aloud either. */
private fun Modifier.silentWhen(hidden: Boolean): Modifier = if (hidden) clearAndSetSemantics {} else this

/** Measures the content at its full height but reports only what the collapse leaves visible. */
private fun Modifier.collapsedBy(collapse: HeaderCollapseState): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val visible = (placeable.height + collapse.offsetPx).roundToInt().coerceIn(0, placeable.height)
    layout(placeable.width, visible) { placeable.place(0, 0) }
}

@Composable
private fun ScoreBoard(
    match: CricketMatch,
    situation: LiveSituation?,
    lastUpdatedMs: Long?,
    collapse: HeaderCollapseState,
    tappable: Boolean,
    modifier: Modifier = Modifier,
) {
    val openRoute = LocalOpenRoute.current
    val openTeam: ((CricketMatch.Team) -> Unit)? =
        openRoute?.takeIf { tappable }?.let { open -> { team -> teamRoute(team.name)?.let(open) } }
    // Only an open header owns the crests: a closing one clips and fades the board.
    val expanded by remember(collapse) { derivedStateOf { collapse.fraction == 0f } }
    val crest = @Composable { index: Int -> Modifier.detailCrestShared(match.id, index, expanded) }
    val resultJustDecided = rememberResultJustDecided(match)
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (match.isCompleted) {
            val visible = remember { MutableTransitionState(!resultJustDecided) }.apply { targetState = true }
            AnimatedVisibility(visibleState = visible, enter = BouncerMotion.Transitions.verticalEnter()) {
                ResultBoard(match, crestModifier = crest, onTeamClick = openTeam)
            }
        } else {
            VersusBoard(match, situation, crestModifier = crest, onTeamClick = openTeam)
            BoardLines(match, situation, Modifier.padding(top = 9.dp))
            ScoreAge(match, lastUpdatedMs)
        }
    }
}

/** Nothing while the score is fresh; a frozen feed must not pass for a live one. */
@Composable
private fun ScoreAge(match: CricketMatch, lastUpdatedMs: Long?) {
    val live = determineMatchStatus(match) == MatchStatusType.Live
    FreshnessLabel(rememberFreshness(lastUpdatedMs, live).value, Modifier.padding(top = 4.dp))
}

/**
 * Peak moment: a wicket / four / six puts [EventMomentV2] on the board and fires one haptic — the
 * update should be felt, not just read. Haptics follow the haptic setting. Any later ball ends the
 * moment, so none is left behind; [BallWatch] says which balls are later.
 */
@Composable
private fun rememberEventMoment(overStrip: OverStrip?, loaded: Boolean): EventMoment? {
    val context = LocalContext.current
    val haptics = rememberHapticFeedback()
    val hapticEnabled = remember { PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true) }
    var moment by remember { mutableStateOf<EventMoment?>(null) }
    val watch = remember { BallWatch() }
    LaunchedEffect(overStrip, loaded) {
        if (overStrip == null || !watch.isNewBall(overStrip, loaded)) return@LaunchedEffect
        moment = ballEventOf(overStrip.balls.last())?.let { EventMoment(it, SystemClock.uptimeMillis()) }
    }
    // Apart from the strip, which can be respelled while the moment is up and must not cut it short.
    LaunchedEffect(moment) {
        val event = moment?.event ?: return@LaunchedEffect
        if (hapticEnabled) haptics.event(event.haptic)
        delay(MOMENT_MILLIS)
        moment = null
    }
    return moment
}

private val BallEvent.haptic: HapticEvent
    get() = when (this) {
        BallEvent.Four -> HapticEvent.Four
        BallEvent.Six -> HapticEvent.Six
        BallEvent.Wicket -> HapticEvent.Wicket
    }

/**
 * True once a match this screen opened live has been decided, so the result arrives as an event
 * (one confirm haptic, the banner entering) rather than appearing as if it had always been there.
 */
@Composable
private fun rememberResultJustDecided(match: CricketMatch): Boolean {
    val context = LocalContext.current
    val haptics = rememberHapticFeedback()
    val openedLive = remember(match.id) { match.isLive }
    val decided = openedLive && match.isCompleted
    LaunchedEffect(decided) {
        if (decided && PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true)) {
            haptics.event(HapticEvent.Result)
        }
    }
    return decided
}

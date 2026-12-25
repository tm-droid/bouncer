package com.tanush.bouncer.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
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
import com.tanush.bouncer.ui.components.v2.MatchStatusType
import com.tanush.bouncer.ui.components.v2.ResultBoard
import com.tanush.bouncer.ui.components.v2.VersusBoard
import com.tanush.bouncer.ui.components.v2.eventFill
import com.tanush.bouncer.ui.components.v2.determineMatchStatus
import com.tanush.bouncer.ui.components.v2.featuredSideOf
import com.tanush.bouncer.ui.components.v2.newBallEvent
import com.tanush.bouncer.ui.components.v2.rememberFreshness
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.screens.matchdetail.v2.HeaderCollapseState
import com.tanush.bouncer.ui.screens.matchdetail.v2.pullsHeader
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.HapticEvent
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.utils.rememberHapticFeedback
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val EVENT_FLASH_MILLIS = 1500L
private const val EVENT_FLASH_ALPHA = 0.2f

/** Past halfway the bar is what the reader sees, so it takes taps; before that the board keeps them. */
private const val BAR_TOUCH_FRACTION = 0.5f

/** Where a badge sits across the board, from the centre out: over it, the chip hides no figure. */
private const val BADGE_BIAS = 0.78f

/**
 * The black top of the match screen: the bar, the scoreboard, and [tabs] at its foot. As a tab scrolls
 * the board shrinks away by [collapse]'s offset and the score moves into the bar, so the tabs stay put
 * under it rather than being overlapped.
 */
@Composable
internal fun MatchDetailHeader(
    match: CricketMatch,
    situation: LiveSituation?,
    lastUpdatedMs: Long?,
    recentBalls: List<String>,
    collapse: HeaderCollapseState,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    tabs: @Composable () -> Unit,
) {
    val barScore = remember(collapse) { derivedStateOf { collapse.fraction > 0f } }
    val barTouchable = remember(collapse) { derivedStateOf { collapse.fraction > BAR_TOUCH_FRACTION } }
    BlackHeader(Modifier.pullsHeader()) {
        BlackHeaderBar(onBack = onBack, actions = actions) {
            BarContent(match, situation, collapse, showScore = barScore.value, touchable = barTouchable.value)
        }
        BoardArea(match, situation, collapse, rememberEventMoment(recentBalls), barScore.value) {
            ScoreBoard(
                match = match,
                situation = situation,
                lastUpdatedMs = lastUpdatedMs,
                collapse = collapse,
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

/** The [board], shrinking as the page scrolls, with the last ball's tint and chip over it. */
@Composable
private fun BoardArea(
    match: CricketMatch,
    situation: LiveSituation?,
    collapse: HeaderCollapseState,
    moment: EventMoment?,
    shutting: Boolean,
    board: @Composable () -> Unit,
) {
    val flash = eventTint(moment)
    Box(
        Modifier.fillMaxWidth().clipToBounds().collapsedBy(collapse).drawWithContent {
            drawContent()
            drawRect(flash)
        },
    ) {
        board()
        // Too small to read once the board is shutting; there the tint alone marks the ball.
        if (!shutting) {
            val bias = if (featuredSideOf(match, situation) == 1) BADGE_BIAS else -BADGE_BIAS
            EventMomentV2(moment, Modifier.align(BiasAlignment(bias, -1f)))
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
    modifier: Modifier = Modifier,
) {
    val openRoute = LocalOpenRoute.current
    val openTeam: ((CricketMatch.Team) -> Unit)? =
        openRoute?.let { open -> { team -> teamRoute(team.name)?.let(open) } }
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
 * Peak moment: a wicket / four / six puts [EventMomentV2] over the header, tints it in that event's
 * colour and fires one haptic — the update should be felt, not just read. Under reduced motion the
 * chip still shows (it does not move) and the tint is skipped; haptics follow the haptic setting.
 * Any later ball ends the moment, so a cancelled one never leaves the tint or chip behind.
 */
@Composable
private fun rememberEventMoment(recentBalls: List<String>): EventMoment? {
    val context = LocalContext.current
    val haptics = rememberHapticFeedback()
    val hapticEnabled = remember { PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HAPTIC_FEEDBACK, true) }
    var moment by remember { mutableStateOf<EventMoment?>(null) }
    var prevBalls by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(recentBalls) {
        val prev = prevBalls
        prevBalls = recentBalls
        moment = null
        val event = newBallEvent(prev, recentBalls) ?: return@LaunchedEffect
        if (hapticEnabled) haptics.event(event.haptic)
        moment = EventMoment(event, SystemClock.uptimeMillis())
        delay(EVENT_FLASH_MILLIS)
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

@Composable
private fun eventTint(moment: EventMoment?): Color {
    val colors = BouncerThemeV2.colors
    val target = if (moment == null || BouncerMotion.reducedMotionEnabled) {
        Color.Transparent
    } else {
        eventFill(moment.event, colors).copy(alpha = EVENT_FLASH_ALPHA)
    }
    val tint by animateColorAsState(target, tween(BouncerMotion.Duration.Measured), label = "eventFlash")
    return tint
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

package com.tanush.bouncer.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchStatus
import com.tanush.bouncer.ui.components.v2.BallEvent
import com.tanush.bouncer.ui.components.v2.EventMoment
import com.tanush.bouncer.ui.components.v2.EventMomentV2
import com.tanush.bouncer.ui.components.v2.HeroLine
import com.tanush.bouncer.ui.components.v2.HeroSize
import com.tanush.bouncer.ui.components.v2.MatchHeroV2
import com.tanush.bouncer.ui.components.v2.MatchStatusType
import com.tanush.bouncer.ui.components.v2.RecentBallsStripV2
import com.tanush.bouncer.ui.components.v2.StatusBadgeV2
import com.tanush.bouncer.ui.components.v2.WinProbabilityBarV2
import com.tanush.bouncer.ui.components.v2.chaseLineFor
import com.tanush.bouncer.ui.components.v2.collapsedSummary
import com.tanush.bouncer.ui.components.v2.colorFor
import com.tanush.bouncer.ui.components.v2.isTestMatch
import com.tanush.bouncer.ui.components.v2.newBallEvent
import com.tanush.bouncer.ui.components.v2.teamScoreSentence
import com.tanush.bouncer.ui.components.v2.testHeroLine
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.screens.matchdetail.v2.HeaderCollapseState
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.HapticEvent
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val EVENT_FLASH_MILLIS = 1500L
private const val EVENT_FLASH_ALPHA = 0.15f

/** Past halfway the bar is what the reader sees, so it takes taps; before that the hero keeps them. */
private const val BAR_TOUCH_FRACTION = 0.5f
private val COLLAPSED_BAR_HEIGHT = 56.dp

/**
 * The fixed score header above the tabs: the hero, the result or status, the win probability, the
 * over, and a slim bar it collapses into as a tab scrolls. The visible height shrinks by
 * [collapse]'s offset and clips, so the tabs under it stay pinned rather than being overlapped.
 */
@Composable
internal fun MatchDetailHeader(
    match: CricketMatch,
    situation: LiveSituation?,
    lastUpdatedMs: Long?,
    recentBalls: List<String>,
    collapse: HeaderCollapseState,
) {
    val colors = BouncerThemeV2.colors
    val barPx = with(LocalDensity.current) { COLLAPSED_BAR_HEIGHT.toPx() }
    val moment = rememberEventMoment(recentBalls)
    val flashOverlay = eventTint(moment)
    val resultJustDecided = rememberResultJustDecided(match)
    val showBar by remember(collapse) { derivedStateOf { collapse.fraction > 0f } }
    // Only an expanded header owns the crests: a collapsed one clips and fades the hero.
    val expanded by remember(collapse) { derivedStateOf { collapse.fraction == 0f } }
    val barTouchable by remember(collapse) { derivedStateOf { collapse.fraction > BAR_TOUCH_FRACTION } }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .background(flashOverlay)
            .clipToBounds()
            .collapsedBy(collapse),
    ) {
        ExpandedHeader(
            match = match,
            situation = situation,
            lastUpdatedMs = lastUpdatedMs,
            recentBalls = recentBalls,
            shareCrests = expanded,
            resultJustDecided = resultJustDecided,
            modifier = Modifier
                .then(if (barTouchable) Modifier.clearAndSetSemantics {} else Modifier)
                .graphicsLayer { alpha = 1f - collapse.fraction }
                .onSizeChanged { collapse.setRange(it.height - barPx) },
        )
        if (showBar) {
            CollapsedScoreBar(
                match = match,
                touchable = barTouchable,
                onExpand = collapse::expand,
                modifier = Modifier
                    .then(if (barTouchable) Modifier else Modifier.clearAndSetSemantics {})
                    .graphicsLayer { alpha = collapse.fraction },
            )
        }
        // Glyphs are too small to read on the collapsed bar; there the tint alone marks the ball.
        if (!showBar) {
            EventMomentV2(
                moment = moment,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = BouncerThemeV2.spacing.lg, vertical = BouncerThemeV2.spacing.md),
            )
        }
    }
    HorizontalDivider(color = colors.divider)
}

/** Measures the content at its full height but reports only what the collapse leaves visible. */
private fun Modifier.collapsedBy(collapse: HeaderCollapseState): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val visible = (placeable.height + collapse.offsetPx).roundToInt().coerceIn(0, placeable.height)
    layout(placeable.width, visible) { placeable.place(0, 0) }
}

@Composable
private fun ExpandedHeader(
    match: CricketMatch,
    situation: LiveSituation?,
    lastUpdatedMs: Long?,
    recentBalls: List<String>,
    shareCrests: Boolean,
    resultJustDecided: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = BouncerThemeV2.spacing
    val openRoute = LocalOpenRoute.current
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = spacing.lg, vertical = spacing.md)) {
        MatchContextLine(
            match = match,
            onSeriesClick = openRoute?.let { open -> { id: String -> open(seriesRoute(id)) } },
        )
        MatchHeroV2(
            match = match,
            situation = situation,
            lastUpdatedMs = lastUpdatedMs,
            size = HeroSize.Large,
            shareCrests = shareCrests,
            onTeamClick = openRoute?.let { open -> { team: CricketMatch.Team -> teamRoute(team.name)?.let(open) } },
        )
        HeaderStatus(match, situation, resultJustDecided)
        if (match.winProbability != null && !match.isCompleted) {
            Spacer(Modifier.height(spacing.md))
            WinProbabilityBarV2(match)
        }
        if (recentBalls.isNotEmpty()) {
            Spacer(Modifier.height(spacing.md))
            RecentBallsStripV2(balls = recentBalls)
        }
    }
}

/**
 * The result when decided; otherwise Cricbuzz's status line, but only where the hero is not already
 * drawing the requirement. A live hero states "X need N off M" itself, so the sentence appears once.
 */
@Composable
private fun HeaderStatus(match: CricketMatch, situation: LiveSituation?, resultJustDecided: Boolean) {
    if (match.currentStatus.isBlank()) return
    val spacing = BouncerThemeV2.spacing
    if (match.matchStatus == MatchStatus.Completed) {
        Spacer(Modifier.height(spacing.md))
        // A match opened already decided shows its result at once; one decided while open enters.
        val visible = remember { MutableTransitionState(!resultJustDecided) }.apply { targetState = true }
        AnimatedVisibility(visibleState = visible, enter = BouncerMotion.Transitions.verticalEnter()) {
            MatchResultBanner(match = match)
        }
        return
    }
    // A Test keeps its day and session status whatever the hero draws.
    if (match.isLive && !isTestMatch(match, situation) && heroLineFor(match, situation) != null) return
    Spacer(Modifier.height(spacing.sm))
    Text(
        text = match.currentStatus,
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.onSurface,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Mirrors the line [MatchHeroV2] draws for a live match, so [HeaderStatus] knows whether it did. */
private fun heroLineFor(match: CricketMatch, situation: LiveSituation?): HeroLine? =
    if (isTestMatch(match, situation)) testHeroLine(match) else chaseLineFor(match, situation)

/** "MI 186/4 · CSK 142/3 ● LIVE". Tapping brings the hero back. */
@Composable
private fun CollapsedScoreBar(
    match: CricketMatch,
    touchable: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val summary = remember(match) { collapsedSummary(match) }
    val expandLabel = stringResource(R.string.hero_expand_score)
    // The bar shows codes; TalkBack spells a code letter by letter, so it reads the full names.
    val bothSides = summary.teams.mapIndexed { i, t ->
        listOfNotNull(match.teams.getOrNull(i)?.name?.ifBlank { null } ?: t.label, t.score?.replace("/", " for "))
            .joinToString(" ")
    }.joinToString(", ")
    // While live, the bar is the screen's one live region (the expanded hero is cleared from
    // semantics whenever the bar is), so it speaks the batting side's full sentence with overs.
    val battingSide = match.teams.firstOrNull { it.isBatting }?.takeIf { summary.isLive }
    val liveSentence = battingSide?.let { teamScoreSentence(it, isTestMatch(match)) }
    val spoken = liveSentence ?: bothSides
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(COLLAPSED_BAR_HEIGHT)
            .background(colors.surface)
            .clickable(enabled = touchable, onClickLabel = expandLabel, role = Role.Button, onClick = onExpand)
            .padding(horizontal = spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Text(
            text = summary.teams.joinToString(" · ") { listOfNotNull(it.label, it.score).joinToString(" ") },
            style = BouncerThemeV2.typography.numeric,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).semantics {
                if (liveSentence != null) liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
            },
        )
        if (summary.isLive) StatusBadgeV2(MatchStatusType.Live)
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = expandLabel,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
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
    val cricket = BouncerThemeV2.colors.cricket
    val target = if (moment == null || BouncerMotion.reducedMotionEnabled) {
        Color.Transparent
    } else {
        cricket.colorFor(moment.event).copy(alpha = EVENT_FLASH_ALPHA)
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

package com.tanush.bouncer.ui.screens

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.utils.HapticsPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A team row as the list last laid it out: its place among the list's items, and where it is drawn. */
internal data class TeamRowSlot(val team: String, val index: Int, val top: Int, val height: Int)

/**
 * The place in [order] that [dragged] belongs in when its middle is at [centre], or null to stay.
 * [rows] are the team rows on screen, top to bottom; above the first or below the last counts as it.
 *
 * Drag events arrive faster than the list is laid out, so [rows] can still be the arrangement from
 * before the last swap. Acting on that would swap straight back, so it waits for the two to agree.
 */
internal fun dragTarget(dragged: String, centre: Float, rows: List<TeamRowSlot>, order: List<String>): Int? {
    val own = rows.firstOrNull { it.team == dragged } ?: return null
    val over = rows.firstOrNull { centre < it.top + it.height } ?: rows.last()
    if (over == own) return null
    val target = order.indexOf(over.team)
    return target.takeIf { it - order.indexOf(dragged) == over.index - own.index }
}

/** A copy with the item at [from] taken out and put in at [to]. */
internal fun <T> List<T>.withMoved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/**
 * The favourites as the list shows them, and the drag that rearranges them. Rows swap as the held
 * one passes them; the order is saved on the drop, once, and by each tap of an arrow.
 */
@Stable
internal class TeamReorderState(
    val listState: LazyListState,
    initial: List<String>,
    private val scope: CoroutineScope,
    private val onMoved: () -> Unit,
) {
    var order by mutableStateOf(initial)
        private set
    var dragging by mutableStateOf<String?>(null)
        private set
    private var settling by mutableStateOf<String?>(null)
    private var settleOffset by mutableFloatStateOf(0f)

    /** Where the held row is drawn, from the top of the list. Its slot moves under it on a swap. */
    private var draggedTop by mutableFloatStateOf(0f)

    /** The saved list changed: a team added, removed or put back. */
    fun accept(saved: List<String>) {
        if (dragging == null) order = saved
    }

    fun isLifted(team: String): Boolean = team == dragging || team == settling

    /** How far [team]'s row is drawn from its slot. Read while drawing, so a drag recomposes nothing. */
    fun offsetOf(team: String): Float = when (team) {
        dragging -> listState.slotOf(team)?.let { draggedTop - it.top } ?: 0f
        settling -> settleOffset
        else -> 0f
    }

    fun startDrag(team: String) {
        val slot = listState.slotOf(team) ?: return
        draggedTop = slot.top.toFloat()
        settling = null
        dragging = team
    }

    fun drag(dy: Float) {
        draggedTop += dy
        swapIfOverAnother()
    }

    fun endDrag(team: String) {
        if (dragging != team) return
        val rest = offsetOf(team)
        dragging = null
        if (order != FavouriteTeamsManager.favourites.value) FavouriteTeamsManager.reorder(order)
        order = FavouriteTeamsManager.favourites.value
        if (!BouncerMotion.reducedMotionEnabled) settle(team, rest)
    }

    fun move(team: String, by: Int) {
        val from = order.indexOf(team)
        if (dragging != null || from + by !in order.indices) return
        FavouriteTeamsManager.move(from, from + by)
        order = FavouriteTeamsManager.favourites.value
        onMoved()
    }

    /** One frame's scroll while the held row is past the top or bottom of the list. */
    fun autoScroll() {
        val slot = dragging?.let(listState::slotOf) ?: return
        val info = listState.layoutInfo
        val pastBottom = draggedTop + slot.height - (info.viewportEndOffset - info.afterContentPadding)
        val overshoot = draggedTop.coerceAtMost(0f) + pastBottom.coerceAtLeast(0f)
        if (overshoot == 0f) return
        listState.dispatchRawDelta(overshoot.coerceIn(-MAX_SCROLL_STEP_PX, MAX_SCROLL_STEP_PX))
        swapIfOverAnother()
    }

    private fun swapIfOverAnother() {
        val team = dragging ?: return
        val rows = listState.teamSlots(order)
        val own = rows.firstOrNull { it.team == team } ?: return
        val to = dragTarget(team, draggedTop + own.height / 2f, rows, order) ?: return
        // The list holds its scroll by the first row's key, so moving that row would drag the
        // whole list along with it. Hold it by position for this one change.
        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        order = order.withMoved(order.indexOf(team), to)
        onMoved()
    }

    private fun settle(team: String, from: Float) {
        settling = team
        settleOffset = from
        scope.launch {
            animate(from, 0f, animationSpec = tween(BouncerMotion.Duration.Brisk)) { value, _ ->
                if (settling == team) settleOffset = value
            }
            if (settling == team) settling = null
        }
    }
}

/** The rows of [teams] on screen, top to bottom. The list's other items are not keyed by a team. */
private fun LazyListState.teamSlots(teams: List<String>): List<TeamRowSlot> =
    layoutInfo.visibleItemsInfo.mapNotNull { item ->
        (item.key as? String)?.takeIf { it in teams }?.let { TeamRowSlot(it, item.index, item.offset, item.size) }
    }

private fun LazyListState.slotOf(team: String): TeamRowSlot? = teamSlots(listOf(team)).firstOrNull()

@Composable
internal fun rememberTeamReorderState(favorites: List<String>): TeamReorderState {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val state = remember(listState, scope, haptic) {
        TeamReorderState(listState, favorites, scope) {
            if (HapticsPreference.enabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(state, favorites) { state.accept(favorites) }
    if (state.dragging != null) {
        LaunchedEffect(state) {
            while (true) {
                withFrameNanos { }
                state.autoScroll()
            }
        }
    }
    return state
}

private const val MAX_SCROLL_STEP_PX = 24f

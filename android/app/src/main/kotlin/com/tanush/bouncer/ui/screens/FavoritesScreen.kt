package com.tanush.bouncer.ui.screens

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.rememberTeamInk
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.HapticsPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The side's place in the saved order, as a quiet tabular figure — it was a gold badge. */
@Composable
private fun PositionBadge(position: Int) {
    Text(
        text = position.toString(),
        style = BouncerThemeV2.typography.numeric,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.width(20.dp),
    )
}

/** The crest, or the team's code when there is none — unknown sides were a bare grey circle. */
@Composable
private fun TeamLogoCircle(teamName: String, size: Int) {
    TeamCrest(teamName = teamName, size = size.dp, ring = true)
}

@Composable
fun FavoritesScreen(
    onBackClick: () -> Unit,
    onTeamClick: (String) -> Unit
) {
    val spacing = BouncerThemeV2.spacing
    val resources = LocalResources.current
    val favorites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    var showAddTeamSheet by rememberSaveable { mutableStateOf(false) }
    var isEditMode by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoCount = remember { mutableIntStateOf(0) }
    val removeWithUndo = rememberRemoveWithUndo(snackbarHostState, undoCount)
    val reorder = rememberTeamReorderState(favorites)

    Box(modifier = Modifier.fillMaxSize().background(BouncerThemeV2.colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            FavoritesTopBar(
                canEdit = favorites.isNotEmpty(),
                isEditMode = isEditMode,
                onBackClick = onBackClick,
                onToggleEdit = { isEditMode = !isEditMode },
                onAddTeam = { showAddTeamSheet = true },
            )
            if (favorites.isEmpty()) {
                EmptyFavoritesState(onAddTeam = { showAddTeamSheet = true })
            } else {
                FavoritesList(reorder, isEditMode, undoCount.intValue, onTeamClick, removeWithUndo)
            }
        }
        if (favorites.isNotEmpty() && !isEditMode) {
            FloatingActionButton(
                onClick = { showAddTeamSheet = true },
                containerColor = BouncerThemeV2.colors.primary,
                contentColor = BouncerThemeV2.colors.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = spacing.lg, bottom = 116.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.favorites_add_team))
            }
        }
        // Above the system bar inset: without it the message sat behind the app's own navigation bar.
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    if (showAddTeamSheet) {
        AddTeamBottomSheet(
            currentFavorites = favorites,
            onDismiss = { showAddTeamSheet = false },
            onTeamSelected = { teamName ->
                // add() refuses past the cap; say so rather than close on nothing.
                // Its row may still remember being swiped away; see rememberRemoveWithUndo.
                undoCount.intValue++
                if (!FavouriteTeamsManager.add(teamName)) {
                    scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.teams_favourites_full)) }
                }
            },
        )
    }
}

/**
 * Removes a team at once and offers to put it back where it was. [undoCount] goes up with each one
 * put back, so its row starts afresh instead of in the swiped-away state it left in.
 */
@Composable
private fun rememberRemoveWithUndo(snackbars: SnackbarHostState, undoCount: MutableIntState): (String) -> Unit {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    return remember(snackbars, undoCount, resources, scope) {
        { teamName: String ->
            // Already gone when a swipe reports its end twice.
            val index = FavouriteTeamsManager.indexOf(teamName)
            if (index >= 0) {
                FavouriteTeamsManager.remove(teamName)
                scope.launch {
                    // Only the latest removal can be undone, and its message must not wait its turn.
                    snackbars.currentSnackbarData?.dismiss()
                    val result = snackbars.showSnackbar(
                        message = resources.getString(R.string.favorites_team_removed, teamName),
                        actionLabel = resources.getString(R.string.common_undo),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        undoCount.intValue++
                        val restored = FavouriteTeamsManager.add(teamName, at = index)
                        // Ten others were saved before Undo was tapped.
                        if (!restored) snackbars.showSnackbar(resources.getString(R.string.teams_favourites_full))
                    }
                }
            }
        }
    }
}

@Composable
private fun EditToggle(isEditMode: Boolean, onToggleEdit: () -> Unit) {
    IconButton(onClick = onToggleEdit) {
        Icon(
            imageVector = if (isEditMode) Icons.Default.Check else Icons.Default.Edit,
            contentDescription = stringResource(if (isEditMode) R.string.favorites_done else R.string.favorites_edit),
            tint = if (isEditMode) BouncerThemeV2.colors.primaryText else BouncerThemeV2.colors.textSecondary,
        )
    }
}

@Composable
private fun FavoritesTopBar(
    canEdit: Boolean,
    isEditMode: Boolean,
    onBackClick: () -> Unit,
    onToggleEdit: () -> Unit,
    onAddTeam: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = spacing.sm, vertical = spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = colors.onBackground,
            )
        }
        Text(
            text = stringResource(R.string.favorites_favorites),
            style = BouncerThemeV2.typography.titleLarge,
            color = colors.onBackground,
        )
        Row {
            if (canEdit) EditToggle(isEditMode, onToggleEdit)
            IconButton(onClick = onAddTeam) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.favorites_add_team),
                    tint = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun FavoritesList(
    reorder: TeamReorderState,
    isEditMode: Boolean,
    undoCount: Int,
    onTeamClick: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val spacing = BouncerThemeV2.spacing
    val teams = reorder.order
    LazyColumn(
        state = reorder.listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = spacing.sm, start = spacing.lg, end = spacing.lg, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        item { FavoritesHeader(count = teams.size) }
        item { TeamListLabel(isEditMode) }
        itemsIndexed(teams, key = { _, teamName -> teamName }) { index, teamName ->
            if (isEditMode) {
                ReorderableTeamCard(
                    teamName = teamName,
                    reorder = reorder,
                    onRemove = { onRemove(teamName) },
                    canMoveUp = index > 0,
                    canMoveDown = index < teams.lastIndex,
                    modifier = if (reorder.isLifted(teamName)) Modifier else Modifier.animateItem(),
                )
            } else {
                key(undoCount) {
                    SwipeableTeamRow(teamName, position = index + 1, onClick = { onTeamClick(teamName) }, onRemove = { onRemove(teamName) })
                }
            }
        }
        item {
            Spacer(modifier = Modifier.height(spacing.lg))
            Text(
                text = stringResource(if (isEditMode) R.string.favorites_order_saved_hint else R.string.favorites_edit_hint),
                style = BouncerThemeV2.typography.bodySmall,
                color = BouncerThemeV2.colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** What the list below is: the saved teams, or, while editing, something to drag. */
@Composable
private fun TeamListLabel(isEditMode: Boolean) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val ink = if (isEditMode) colors.primaryText else colors.textSecondary
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (isEditMode) Icons.Default.DragHandle else Icons.Default.Favorite,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(if (isEditMode) R.string.favorites_drag_to_reorder else R.string.favorites_saved_teams),
            style = BouncerThemeV2.typography.labelMedium,
            color = ink,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.divider)
    }
}

@Composable
private fun SwipeableTeamRow(teamName: String, position: Int, onClick: () -> Unit, onRemove: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            val swipedAway = value == SwipeToDismissBoxValue.EndToStart
            if (swipedAway) onRemove()
            swipedAway
        },
    )
    SwipeToDismissBox(
        state = swipeState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(BouncerThemeV2.shapes.medium)
                    .background(colors.error)
                    .padding(end = BouncerThemeV2.spacing.xl),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.common_remove),
                    tint = colors.cricket.onEvent,
                )
            }
        },
    ) {
        FavoriteTeamListRow(teamName = teamName, position = position, onClick = onClick, onRemove = onRemove)
    }
}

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
private class TeamReorderState(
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
private fun rememberTeamReorderState(favorites: List<String>): TeamReorderState {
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

@Composable
private fun FavoritesHeader(count: Int) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    BouncerCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(stringResource(R.string.common_favorite_teams), style = typography.headlineMedium, color = colors.onSurface)
                Text(
                    stringResource(R.string.favorites_quick_access_to_your_teams),
                    style = typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Text(text = count.toString(), style = typography.scoreLarge, color = colors.onSurface)
        }
    }
}

@Composable
private fun ReorderableTeamCard(
    teamName: String,
    reorder: TeamReorderState,
    onRemove: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val shape = BouncerThemeV2.shapes.medium
    val lifted = reorder.isLifted(teamName)
    // Leaving mid-drag (Back, the tick, the row removed) is a drop too, or the order would be lost.
    DisposableEffect(reorder, teamName) { onDispose { reorder.endDrag(teamName) } }

    BouncerCard(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (lifted) 1f else 0f)
            .graphicsLayer {
                translationY = reorder.offsetOf(teamName)
                shadowElevation = if (lifted) LIFT.toPx() else 0f
                this.shape = shape
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DragHandleIcon(teamName, reorder)
            TeamLogoCircle(teamName = teamName, size = 32)
            Text(
                text = teamName,
                style = BouncerThemeV2.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = rememberTeamInk(teamName),
                modifier = Modifier.weight(1f).padding(horizontal = spacing.sm),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ReorderControlButton(
                icon = Icons.Default.KeyboardArrowUp,
                contentDescription = stringResource(R.string.favorites_move_up),
                enabled = canMoveUp,
                onClick = { reorder.move(teamName, by = -1) },
            )
            ReorderControlButton(
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.favorites_move_down),
                enabled = canMoveDown,
                onClick = { reorder.move(teamName, by = 1) },
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.common_remove),
                    tint = colors.textSecondary,
                )
            }
        }
    }
}

/** Held to drag the row. Silent to a screen reader, which has the arrows to do the same. */
@Composable
private fun DragHandleIcon(teamName: String, reorder: TeamReorderState) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .pointerInput(teamName, reorder) {
                detectDragGestures(
                    onDragStart = { reorder.startDrag(teamName) },
                    onDragEnd = { reorder.endDrag(teamName) },
                    onDragCancel = { reorder.endDrag(teamName) },
                    onDrag = { change, amount ->
                        change.consume()
                        reorder.drag(amount.y)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.DragHandle, contentDescription = null, tint = BouncerThemeV2.colors.textSecondary)
    }
}

private val LIFT = 6.dp

@Composable
private fun ReorderControlButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    IconButton(onClick = { if (enabled) onClick() }, enabled = enabled) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) colors.onSurface else colors.textSecondary.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun FavoriteTeamListRow(
    teamName: String,
    position: Int,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    val haptic = LocalHapticFeedback.current
    val hapticEnabled = HapticsPreference.enabled

    BouncerCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PositionBadge(position = position)
            TeamLogoCircle(teamName = teamName, size = 40)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(
                    text = teamName,
                    style = typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = rememberTeamInk(teamName),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRemove()
                },
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.common_remove),
                    tint = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun EmptyFavoritesState(onAddTeam: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyStateV2(
            icon = Icons.Outlined.SportsCricket,
            title = stringResource(R.string.favorites_no_favorite_teams_yet),
            subtitle = stringResource(R.string.favorites_add_teams_to_quickly_access_fixtures),
            onRetry = onAddTeam,
            actionLabel = "Add team",
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTeamBottomSheet(
    currentFavorites: List<String>,
    onDismiss: () -> Unit,
    onTeamSelected: (String) -> Unit
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    // Every side the app knows (~1,000), not the twenty this sheet used to search.
    val catalogue = remember { TeamAcronymManager.allTeams() }
    val filteredTeams = remember(searchQuery, currentFavorites) {
        favouriteTeamResults(searchQuery, catalogue, currentFavorites)
    }
    // At the cap a tap used to close the sheet and add nothing, with no word why.
    val isFull = currentFavorites.size >= FavouriteTeamsManager.MAX_FAVOURITES

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xl)
                .padding(bottom = spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            Text(text = stringResource(R.string.favorites_add_team), style = typography.headlineMedium, color = colors.onSurface)
            if (isFull) {
                Text(
                    text = stringResource(R.string.teams_favourites_full),
                    style = typography.bodyMedium,
                    color = colors.textSecondary,
                )
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.favorites_search_teams)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    shape = BouncerThemeV2.shapes.small,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(filteredTeams, key = { it }) { teamName ->
                        TeamSelectionRow(
                            teamName = teamName,
                            onClick = {
                                onTeamSelected(teamName)
                                onDismiss()
                            },
                        )
                    }
                    if (filteredTeams.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.xxxl),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (searchQuery.isBlank()) "All teams are already in favorites" else "No teams found",
                                    color = colors.textSecondary,
                                    style = typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamSelectionRow(teamName: String, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing

    BouncerCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TeamLogoCircle(teamName = teamName, size = 40)
            Text(
                text = teamName,
                style = typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = rememberTeamInk(teamName),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.favorites_add),
                tint = colors.primaryText,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.LINE_CREST
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.SwipeAwayRow
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The crest at the start of a team's row, silent because the name is beside it. */
@Composable
internal fun TeamRowCrest(teamName: String) {
    TeamCrest(teamName = teamName, size = LINE_CREST, bare = true, modifier = Modifier.clearAndSetSemantics {})
}

/** Opens the team's page; swiped away it leaves the list, which a screen reader does by an action. */
@Composable
internal fun FavouriteTeamRow(teamName: String, onClick: () -> Unit, onRemove: () -> Unit) {
    val removeLabel = stringResource(R.string.teams_favourite_remove)
    SwipeAwayRow(onDismissed = onRemove, eitherWay = false) {
        LineRow(
            title = teamName,
            detail = "",
            onClick = onClick,
            leading = { TeamRowCrest(teamName) },
            modifier = Modifier.semantics {
                customActions = listOf(
                    CustomAccessibilityAction(removeLabel) {
                        onRemove()
                        true
                    },
                )
            },
        )
    }
}

/** While editing: held by its handle to drag, or moved a place at a time by the arrows. */
@Composable
internal fun ReorderableTeamRow(
    teamName: String,
    index: Int,
    reorder: TeamReorderState,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val lastIndex = reorder.order.lastIndex
    val lifted = reorder.isLifted(teamName)
    // Leaving mid-drag (Back, Done, the row removed) is a drop too, or the order would be lost.
    DisposableEffect(reorder, teamName) { onDispose { reorder.endDrag(teamName) } }

    CardRow(
        first = index == 0,
        last = index == lastIndex,
        modifier = modifier
            .zIndex(if (lifted) 1f else 0f)
            .graphicsLayer { translationY = reorder.offsetOf(teamName) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (lifted) colors.surfaceVariant else Color.Transparent)
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DragHandleIcon(teamName, reorder)
            TeamRowCrest(teamName)
            Text(
                text = teamName,
                style = BouncerThemeV2.typography.titleSmall,
                color = colors.onSurface,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            RowControl(Icons.Default.KeyboardArrowUp, stringResource(R.string.favorites_move_up), enabled = index > 0) {
                reorder.move(teamName, by = -1)
            }
            RowControl(Icons.Default.KeyboardArrowDown, stringResource(R.string.favorites_move_down), enabled = index < lastIndex) {
                reorder.move(teamName, by = 1)
            }
            RowControl(Icons.Default.Close, stringResource(R.string.favourite_remove_team, teamName), onClick = onRemove)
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

@Composable
private fun RowControl(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, label, tint = if (enabled) colors.onSurface else colors.textSecondary.copy(alpha = 0.4f))
    }
}

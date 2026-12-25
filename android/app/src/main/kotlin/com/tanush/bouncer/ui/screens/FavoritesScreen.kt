package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlinx.coroutines.launch

/** The teams the reader follows, in their order. */
@Composable
fun FavoritesScreen(onBackClick: () -> Unit, onTeamClick: (String) -> Unit) {
    val resources = LocalResources.current
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    var showAddTeam by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoCount = remember { mutableIntStateOf(0) }
    val removeWithUndo = rememberRemoveWithUndo(snackbars, undoCount)
    val reorder = rememberTeamReorderState(favourites)

    Scaffold(
        topBar = {
            BouncerTopBarV2(
                title = stringResource(R.string.people_favourites),
                showBack = true,
                onBack = onBackClick,
                actions = {
                    if (favourites.isNotEmpty()) FavouritesActions(editing, { editing = !editing }) { showAddTeam = true }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbars) },
        containerColor = BouncerThemeV2.colors.background,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            if (favourites.isEmpty()) {
                EmptyStateV2(
                    icon = Icons.Outlined.StarBorder,
                    title = stringResource(R.string.people_favourites_none),
                    subtitle = stringResource(R.string.people_favourites_none_cause),
                    onRetry = { showAddTeam = true },
                    actionLabel = stringResource(R.string.people_favourites_add),
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                FavouritesList(reorder, editing, undoCount.intValue, onTeamClick, removeWithUndo)
            }
        }
    }

    if (showAddTeam) {
        AddTeamSheet(
            favourites = favourites,
            onDismiss = { showAddTeam = false },
            onTeamSelected = { teamName ->
                // Its row may still remember being swiped away; see rememberRemoveWithUndo.
                undoCount.intValue++
                // add() refuses past the cap; say so rather than close on nothing.
                if (!FavouriteTeamsManager.add(teamName)) {
                    scope.launch { snackbars.showSnackbar(resources.getString(R.string.teams_favourites_full)) }
                }
            },
        )
    }
}

@Composable
private fun FavouritesActions(editing: Boolean, onToggleEdit: () -> Unit, onAdd: () -> Unit) {
    TextButton(onClick = onToggleEdit) {
        Text(
            stringResource(if (editing) R.string.favorites_done else R.string.favorites_edit),
            color = BouncerThemeV2.colors.primaryText,
        )
    }
    IconButton(onClick = onAdd) {
        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.people_favourites_add))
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
private fun FavouritesList(
    reorder: TeamReorderState,
    editing: Boolean,
    undoCount: Int,
    onTeamClick: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    val teams = reorder.order
    LazyColumn(
        state = reorder.listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = CARD_GAP, bottom = BouncerThemeV2.spacing.xxl),
    ) {
        itemsIndexed(teams, key = { _, teamName -> teamName }) { index, teamName ->
            if (editing) {
                ReorderableTeamRow(
                    teamName = teamName,
                    index = index,
                    reorder = reorder,
                    onRemove = { onRemove(teamName) },
                    modifier = if (reorder.isLifted(teamName)) Modifier else Modifier.animateItem(),
                )
            } else {
                CardRow(first = index == 0, last = index == teams.lastIndex) {
                    key(undoCount) {
                        FavouriteTeamRow(teamName, onClick = { onTeamClick(teamName) }, onRemove = { onRemove(teamName) })
                    }
                }
            }
        }
        if (editing) {
            item {
                Text(
                    text = stringResource(R.string.people_favourites_reorder),
                    style = BouncerThemeV2.typography.bodySmall,
                    color = BouncerThemeV2.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = CARD_GAP + CARD_INSET, vertical = 4.dp),
                )
            }
        }
    }
}

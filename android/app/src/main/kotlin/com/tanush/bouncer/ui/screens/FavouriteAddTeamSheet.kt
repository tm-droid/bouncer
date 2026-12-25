package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.NameSearchField
import com.tanush.bouncer.ui.components.v2.SheetTitle
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** Finds a team by name and follows it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddTeamSheet(favourites: List<String>, onDismiss: () -> Unit, onTeamSelected: (String) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BouncerThemeV2.colors.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            SheetTitle(stringResource(R.string.people_favourites_add))
            // At the cap a tap used to close the sheet and add nothing, with no word why.
            if (favourites.size >= FavouriteTeamsManager.MAX_FAVOURITES) {
                SheetNote(stringResource(R.string.teams_favourites_full))
            } else {
                TeamFinder(favourites) { team ->
                    onTeamSelected(team)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun TeamFinder(favourites: List<String>, onSelect: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    // Every side the app knows (~1,000), not the twenty this sheet used to search.
    val catalogue = remember { TeamAcronymManager.allTeams() }
    val teams = remember(query, favourites) { favouriteTeamResults(query, catalogue, favourites) }
    NameSearchField(
        query = query,
        onQueryChange = { query = it },
        hint = stringResource(R.string.people_team_search),
        fill = BouncerThemeV2.colors.surfaceVariant,
        modifier = Modifier.padding(horizontal = CARD_INSET),
    )
    if (teams.isEmpty()) {
        SheetNote(stringResource(if (query.isBlank()) R.string.people_teams_all_followed else R.string.onboarding_no_teams_found))
        return
    }
    LazyColumn(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(max = 420.dp)) {
        itemsIndexed(teams, key = { _, team -> team }) { index, team ->
            LineRow(
                title = team,
                detail = "",
                onClick = { onSelect(team) },
                leading = { TeamRowCrest(team) },
                trailing = {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.favorites_add),
                        tint = BouncerThemeV2.colors.primaryText,
                    )
                },
            )
            if (index < teams.lastIndex) CardHairline()
        }
    }
}

@Composable
private fun SheetNote(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(horizontal = CARD_INSET, vertical = 16.dp),
    )
}

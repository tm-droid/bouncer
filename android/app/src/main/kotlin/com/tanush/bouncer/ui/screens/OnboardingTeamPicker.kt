package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.rememberHapticFeedback

private val POPULAR_TEAMS = listOf(
    "India", "Australia", "England", "Pakistan", "South Africa",
    "New Zealand", "Sri Lanka", "West Indies", "Bangladesh", "Afghanistan",
    "Zimbabwe", "Ireland"
)

/** Matches shown as chips; typing another letter narrows the list better than a longer wall would. */
private const val MAX_SEARCH_CHIPS = 24

@Composable
internal fun YourCricketPage(
    selectedTeams: Set<String>,
    onTeamsChanged: (Set<String>) -> Unit,
    selectedCategory: String,
    onCategoryChanged: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    // Every side picked while this page is open keeps its chip, so a mistaken tap can be undone.
    var picked by rememberSaveable { mutableStateOf(selectedTeams) }
    val searching = query.isNotBlank()
    val onToggle: (String) -> Unit = { team ->
        picked = picked + team
        onTeamsChanged(toggleTeam(selectedTeams, team, FavouriteTeamsManager.MAX_FAVOURITES))
    }
    // While searching only the field and its matches are left, from the top, so the keyboard does
    // not cover them and the field stays put as the number of matches changes.
    OnboardingPage(verticalArrangement = if (searching) Arrangement.Top else Arrangement.Center) {
        if (!searching) TeamsHeading()
        TeamSearchField(query = query, onQueryChange = { query = it })
        Spacer(Modifier.height(BouncerThemeV2.spacing.md))
        if (selectedTeams.size >= FavouriteTeamsManager.MAX_FAVOURITES) FavouritesFullNote()
        if (searching) {
            TeamSearchResults(query, selectedTeams, onToggle)
        } else {
            TeamChips(pickerTeams(POPULAR_TEAMS, picked + selectedTeams), selectedTeams, onToggle)
            PreferredMatches(selectedCategory, onCategoryChanged)
        }
    }
}

@Composable
private fun TeamsHeading() {
    val spacing = BouncerThemeV2.spacing
    PageHeading(Icons.Default.Groups, 56.dp, R.string.onboarding_teams_title)
    Spacer(Modifier.height(spacing.sm))
    Text(
        stringResource(R.string.onboarding_teams_subtitle),
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(spacing.lg))
}

/** The same field the Favourites "Add team" sheet has, over the same ~1,000 sides. */
@Composable
private fun TeamSearchField(query: String, onQueryChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.favorites_search_teams)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.state_clear_search))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        shape = BouncerThemeV2.shapes.small,
    )
}

@Composable
private fun FavouritesFullNote() {
    Text(
        stringResource(R.string.teams_favourites_full),
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(BouncerThemeV2.spacing.md))
}

@Composable
private fun TeamSearchResults(query: String, selectedTeams: Set<String>, onToggle: (String) -> Unit) {
    val catalogue = remember { TeamAcronymManager.allTeams() }
    // Nothing is left out: a side already picked shows as picked, and can be dropped from here.
    val teams = remember(query, catalogue) {
        favouriteTeamResults(query, catalogue, exclude = emptyList()).take(MAX_SEARCH_CHIPS)
    }
    if (teams.isEmpty()) {
        Text(
            stringResource(R.string.onboarding_no_teams_found),
            style = BouncerThemeV2.typography.bodyMedium,
            color = BouncerThemeV2.colors.textSecondary,
            modifier = Modifier.padding(vertical = BouncerThemeV2.spacing.lg),
        )
    } else {
        TeamChips(teams, selectedTeams, onToggle)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamChips(teams: List<String>, selectedTeams: Set<String>, onToggle: (String) -> Unit) {
    val isFull = selectedTeams.size >= FavouriteTeamsManager.MAX_FAVOURITES
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        teams.forEach { team ->
            val selected = team in selectedTeams
            TeamChip(team = team, selected = selected, enabled = selected || !isFull) { onToggle(team) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferredMatches(selectedCategory: String, onCategoryChanged: (String) -> Unit) {
    val spacing = BouncerThemeV2.spacing
    Spacer(Modifier.height(spacing.xl))
    Text(
        stringResource(R.string.onboarding_preferred_matches),
        style = BouncerThemeV2.typography.labelMedium,
        color = BouncerThemeV2.colors.textSecondary,
    )
    Spacer(Modifier.height(spacing.sm))
    // Wraps rather than running off a narrow screen.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CATEGORY_OPTIONS.forEach { option ->
            CategoryChip(option = option, selected = option.key == selectedCategory) {
                onCategoryChanged(option.key)
            }
        }
    }
}

/**
 * toggleable, not clickable: a screen reader announces each team as a checkbox and says whether it
 * is picked. The 48dp minimum is the touch area; the chip draws at its own size inside it. Not
 * [enabled] once ten are picked, which is said above the chips.
 */
@Composable
private fun TeamChip(team: String, selected: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val haptics = rememberHapticFeedback()
    val ink = when {
        selected -> colors.onPrimary
        enabled -> colors.onSurface
        else -> colors.textSecondary
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) colors.primary else colors.surfaceVariant)
            .border(1.dp, if (selected) colors.primary else colors.surfaceVariant, RoundedCornerShape(20.dp))
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) {
                haptics.toggle(turningOn = !selected)
                onToggle()
            }
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
    ) {
        // The flag beside the name: twelve words in a block read as a wall; twelve flags are
        // found at a glance.
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamCrest(teamName = team, size = 24.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = team,
                style = BouncerThemeV2.typography.labelLarge,
                color = ink,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun CategoryChip(option: CategoryOption, selected: Boolean, onSelect: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val haptics = rememberHapticFeedback()
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.primary else colors.surfaceVariant)
            .border(1.dp, if (selected) colors.primary else colors.surfaceVariant, RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton) {
                haptics.click()
                onSelect()
            }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = stringResource(option.labelRes),
            style = BouncerThemeV2.typography.labelMedium,
            color = if (selected) colors.onPrimary else colors.textSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.NameSearchField
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.TitledCard
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.rememberHapticFeedback

private val POPULAR_TEAMS = listOf(
    "India", "Australia", "England", "Pakistan", "South Africa",
    "New Zealand", "Sri Lanka", "West Indies", "Bangladesh", "Afghanistan",
    "Zimbabwe", "Ireland"
)

/** Typing another letter narrows the list better than a longer wall would. */
private const val MAX_FOUND = 24

/** Teams to tap, over the kind of cricket Home opens on. */
@Composable
internal fun YourCricketPage(
    picks: OnboardingPicks,
    brief: Boolean,
    onTeamsChanged: (Set<String>) -> Unit,
    onCategoryChanged: (String) -> Unit,
) {
    val selectedTeams = picks.teams
    var query by rememberSaveable { mutableStateOf("") }
    // Every side picked while this page is open keeps its place, so a mistaken tap can be undone.
    var picked by rememberSaveable { mutableStateOf(selectedTeams) }
    val onToggle: (String) -> Unit = { team ->
        picked = picked + team
        onTeamsChanged(toggleTeam(selectedTeams, team, FavouriteTeamsManager.MAX_FAVOURITES))
    }
    TaskPage(R.string.people_onboarding_teams_title, stringResource(R.string.people_onboarding_teams), brief) {
        // The same field the Favourites sheet has, over the same ~1,000 sides.
        NameSearchField(query, { query = it }, hint = stringResource(R.string.people_team_search))
        Spacer(Modifier.height(CARD_GAP))
        if (selectedTeams.size >= FavouriteTeamsManager.MAX_FAVOURITES) PickerNote(R.string.teams_favourites_full)
        if (query.isNotBlank()) {
            FoundTeams(query, selectedTeams, onToggle)
        } else {
            TeamGrid(pickerTeams(POPULAR_TEAMS, picked + selectedTeams), selectedTeams, onToggle)
            Spacer(Modifier.height(CARD_GAP))
            PreferredMatches(picks.category, onCategoryChanged)
        }
    }
}

@Composable
private fun PickerNote(text: Int) {
    Text(
        text = stringResource(text),
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, bottom = CARD_GAP),
    )
}

@Composable
private fun FoundTeams(query: String, selectedTeams: Set<String>, onToggle: (String) -> Unit) {
    val catalogue = remember { TeamAcronymManager.allTeams() }
    // Nothing is left out: a side already picked shows as picked, and can be dropped from here.
    val teams = remember(query, catalogue) {
        favouriteTeamResults(query, catalogue, exclude = emptyList()).take(MAX_FOUND)
    }
    if (teams.isEmpty()) PickerNote(R.string.onboarding_no_teams_found) else TeamGrid(teams, selectedTeams, onToggle)
}

/** Crests are found at a glance where a list of names is read; fewer to a line once the names are large. */
@Composable
private fun TeamGrid(teams: List<String>, selectedTeams: Set<String>, onToggle: (String) -> Unit) {
    val isFull = selectedTeams.size >= FavouriteTeamsManager.MAX_FAVOURITES
    val columns = if (LocalDensity.current.fontScale > LARGE_TEXT) 2 else 3
    BouncerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            teams.chunked(columns).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { team ->
                        val selected = team in selectedTeams
                        TeamCell(team, selected, enabled = selected || !isFull, Modifier.weight(1f)) { onToggle(team) }
                    }
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * toggleable, not clickable: a screen reader announces each team as a checkbox and says whether it is
 * picked. Not [enabled] once ten are picked, which is said above the teams.
 */
@Composable
private fun TeamCell(team: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val haptics = rememberHapticFeedback()
    Column(
        modifier = modifier
            .clip(BouncerThemeV2.shapes.medium)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) {
                haptics.toggle(turningOn = !selected)
                onToggle()
            }
            .alpha(if (enabled) 1f else FADED)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.clearAndSetSemantics {}) {
            TeamCrest(
                teamName = team,
                size = 48.dp,
                modifier = Modifier
                    .border(2.dp, if (selected) colors.batting else Color.Transparent, CircleShape)
                    .padding(4.dp),
            )
            if (selected) PickedMark(Modifier.align(Alignment.BottomEnd))
        }
        Text(
            text = team,
            style = BouncerThemeV2.typography.labelMedium,
            color = colors.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun PickedMark(modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    Box(modifier.size(20.dp).clip(CircleShape).background(colors.gold), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
    }
}

@Composable
private fun PreferredMatches(selectedCategory: String, onCategoryChanged: (String) -> Unit) {
    TitledCard(stringResource(R.string.people_onboarding_matches)) {
        Column(Modifier.selectableGroup()) {
            CATEGORY_OPTIONS.forEachIndexed { index, option ->
                CategoryRow(option, selected = option.key == selectedCategory) { onCategoryChanged(option.key) }
                if (index < CATEGORY_OPTIONS.lastIndex) CardHairline()
            }
        }
    }
}

@Composable
private fun CategoryRow(option: CategoryOption, selected: Boolean, onSelect: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val haptics = rememberHapticFeedback()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton) {
                haptics.click()
                onSelect()
            }
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(option.labelRes),
            style = BouncerThemeV2.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = colors.batting)
    }
}

private const val LARGE_TEXT = 1.3f
private const val FADED = 0.4f

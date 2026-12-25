package com.tanush.bouncer.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.GENDER_MEN
import com.tanush.bouncer.network.GENDER_WOMEN
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.viewmodels.LiveActivityViewModel

private const val FILTER_ALL = "All"
private val CATEGORY_OPTIONS = listOf(FILTER_ALL, "International", "League", "Domestic")
private val GENDER_OPTIONS = listOf(FILTER_ALL, GENDER_MEN, GENDER_WOMEN)
private val FORMAT_OPTIONS = listOf(FILTER_ALL, "T20", "ODI", "Test", "First Class")

/**
 * Home's list filters. [FILTER_ALL] in a slot means that filter is off. Competition and gender are
 * applied by the ViewModel; format and "my teams" here, by [narrowedBy]. Format came over from the
 * All matches screen, which was Home again with that one filter added and Home's two missing.
 */
internal data class HomeFilters(
    val competition: String = FILTER_ALL,
    val gender: String = FILTER_ALL,
    val format: String = FILTER_ALL,
    val myTeams: Boolean = false,
) {
    val active: Boolean get() = competition != FILTER_ALL || gender != FILTER_ALL || format != FILTER_ALL || myTeams

    /** How the empty state names what it is showing: "women's league T20", "your teams'". */
    val label: String
        get() = labelWith(show = { it }, possessive = { "$it's" }, myTeamsText = "your teams'")

    /** [label] with [show] turning a stored option key into its display text. */
    fun labelWith(show: (String) -> String, possessive: (String) -> String, myTeamsText: String): String =
        listOfNotNull(
            gender.takeIf { it != FILTER_ALL }?.let { possessive(show(it).lowercase()) },
            competition.takeIf { it != FILTER_ALL }?.let { show(it).lowercase() },
            format.takeIf { it != FILTER_ALL }?.let(show),
            myTeamsText.takeIf { myTeams },
        ).joinToString(" ")
}

/** Display text for the stored option keys, which stay as they are: they key prefs and the ViewModel. */
private val OPTION_LABELS = mapOf(
    FILTER_ALL to R.string.home_filter_all,
    "International" to R.string.home_filter_international,
    "League" to R.string.home_filter_league,
    "Domestic" to R.string.home_filter_domestic,
    GENDER_MEN to R.string.home_filter_men,
    GENDER_WOMEN to R.string.home_filter_women,
    "T20" to R.string.home_format_t20,
    "ODI" to R.string.home_format_odi,
    "Test" to R.string.home_format_test,
    "First Class" to R.string.home_format_first_class,
)

private fun optionLabel(context: Context, key: String): String =
    OPTION_LABELS[key]?.let(context::getString) ?: key

/** [HomeFilters.label] in the user's language, for the empty state. */
@Composable
internal fun HomeFilters.displayLabel(): String {
    val context = LocalContext.current
    val resources = LocalResources.current
    return labelWith(
        show = { optionLabel(context, it) },
        possessive = { resources.getString(R.string.home_filter_label_possessive, it) },
        myTeamsText = stringResource(R.string.home_filter_label_my_teams),
    )
}

/** [matches] narrowed by the filters Home applies itself. [favouriteNames] are trimmed and lowercased. */
internal fun List<CricketMatch>.narrowedBy(filters: HomeFilters, favouriteNames: Set<String>): List<CricketMatch> =
    filter { match ->
        (filters.format == FILTER_ALL || match.matchType.contains(filters.format, ignoreCase = true)) &&
            (!filters.myTeams || match.teams.any { it.name.trim().lowercase() in favouriteNames })
    }

/** A list narrowed by [HomeFilters]: what to call it, and how to clear it. */
internal class FilteredList(val label: String, val onShowAll: () -> Unit)

/**
 * Home's two filters and the one way to change them. The choice is saved, and restored once per
 * ViewModel: it used to be read from the onboarding preference every time Home entered composition
 * and never written, so choosing "All" lasted until the next visit to the tab.
 */
@Composable
internal fun rememberHomeFilters(viewModel: LiveActivityViewModel): Pair<HomeFilters, (HomeFilters) -> Unit> {
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.restoreFilters(
            type = PreferencesHelper.getString(context, PreferencesHelper.KEY_PREFERRED_CATEGORY, FILTER_ALL),
            gender = PreferencesHelper.getString(context, PreferencesHelper.KEY_PREFERRED_GENDER, FILTER_ALL),
        )
    }
    val competition by viewModel.selectedCompetitionType.collectAsStateWithLifecycle()
    val gender by viewModel.selectedGender.collectAsStateWithLifecycle()
    var format by rememberSaveable {
        mutableStateOf(PreferencesHelper.getString(context, PreferencesHelper.KEY_PREFERRED_FORMAT, FILTER_ALL))
    }
    var myTeams by rememberSaveable {
        mutableStateOf(PreferencesHelper.getBoolean(context, PreferencesHelper.KEY_HOME_MY_TEAMS, false))
    }
    val onChanged: (HomeFilters) -> Unit = { next ->
        viewModel.setCompetitionType(next.competition)
        viewModel.setGender(next.gender)
        format = next.format
        myTeams = next.myTeams
        PreferencesHelper.setString(context, PreferencesHelper.KEY_PREFERRED_CATEGORY, next.competition)
        PreferencesHelper.setString(context, PreferencesHelper.KEY_PREFERRED_GENDER, next.gender)
        PreferencesHelper.setString(context, PreferencesHelper.KEY_PREFERRED_FORMAT, next.format)
        PreferencesHelper.setBoolean(context, PreferencesHelper.KEY_HOME_MY_TEAMS, next.myTeams)
    }
    return HomeFilters(competition.ifBlank { FILTER_ALL }, gender.ifBlank { FILTER_ALL }, format, myTeams) to onChanged
}

/** The filters as the items of a menu; [pick] closes it. */
@Composable
internal fun HomeFilterItems(filters: HomeFilters, pick: (HomeFilters) -> Unit) {
    val colors = BouncerThemeV2.colors
    FilterOptionGroup(R.string.home_filter_competition, CATEGORY_OPTIONS, filters.competition) {
        pick(filters.copy(competition = it))
    }
    HorizontalDivider(color = colors.divider)
    FilterOptionGroup(R.string.home_filter_teams, GENDER_OPTIONS, filters.gender) {
        pick(filters.copy(gender = it))
    }
    HorizontalDivider(color = colors.divider)
    FilterOptionGroup(R.string.matches_filter_format, FORMAT_OPTIONS, filters.format) {
        pick(filters.copy(format = it))
    }
    HorizontalDivider(color = colors.divider)
    FilterMenuItem(option = stringResource(R.string.home_filter_my_teams), selected = filters.myTeams) {
        pick(filters.copy(myTeams = !filters.myTeams))
    }
    if (filters.active) {
        HorizontalDivider(color = colors.divider)
        FilterMenuItem(option = stringResource(R.string.home_filter_clear), selected = false) {
            pick(HomeFilters())
        }
    }
}

/**
 * "Showing women's league matches" and the way out, over a list the filters are narrowing. They are
 * remembered between visits and set in a menu, so without this the page would be short for no visible reason.
 */
@Composable
internal fun FilteredLine(filtered: FilteredList) {
    Row(
        // The button brings its own 12dp, which lines its text up with the cards'.
        modifier = Modifier.fillMaxWidth().padding(start = CARD_GAP + CARD_INSET, end = CARD_GAP + 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.home_filters_shown, filtered.label),
            style = BouncerThemeV2.typography.bodySmall,
            color = BouncerThemeV2.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = filtered.onShowAll) { Text(stringResource(R.string.home_show_all)) }
    }
}

@Composable
private fun FilterOptionGroup(@StringRes titleRes: Int, options: List<String>, selected: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    FilterMenuLabel(stringResource(titleRes))
    options.forEach { option ->
        FilterMenuItem(option = optionLabel(context, option), selected = option == selected) { onPick(option) }
    }
}

@Composable
private fun FilterMenuLabel(text: String) {
    val spacing = BouncerThemeV2.spacing
    Text(
        text = text,
        style = BouncerThemeV2.typography.labelMedium,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.xs),
    )
}

@Composable
private fun FilterMenuItem(option: String, selected: Boolean, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    DropdownMenuItem(
        text = { Text(option, color = if (selected) colors.primaryText else colors.onSurface) },
        onClick = onClick,
        trailingIcon = {
            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = colors.primaryText)
        },
    )
}

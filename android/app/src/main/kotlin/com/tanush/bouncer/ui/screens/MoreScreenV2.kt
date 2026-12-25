package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.BuildConfig
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.TeamLogoManager
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.SettingsItemV2
import com.tanush.bouncer.ui.components.v2.SettingsTrailing
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.TipJarSheet
import com.tanush.bouncer.ui.screens.settings.DataAndStorageItem
import com.tanush.bouncer.ui.screens.settings.FeelSettings
import com.tanush.bouncer.ui.screens.settings.NotificationSettingsGroup
import com.tanush.bouncer.ui.screens.settings.SettingsCard
import com.tanush.bouncer.ui.screens.settings.ThemeItem
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.ThemeModeV2

/**
 * The More tab is the settings, not a menu leading to them: your teams (each opening its page), the
 * alerts, then the app itself. What is rarely changed sits one tap down, behind the row that names it.
 */
@Composable
fun MoreScreenV2(
    themeMode: ThemeModeV2,
    onThemeModeChanged: (ThemeModeV2) -> Unit,
    onTeamClick: (String) -> Unit,
    onEditFavourites: () -> Unit,
    onAboutClick: () -> Unit,
    onRedoSetup: () -> Unit,
    onDevToolsClick: () -> Unit,
) {
    val favourites by FavouriteTeamsManager.favourites.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { BouncerTopBarV2(title = stringResource(R.string.nav_tab_more)) },
        containerColor = BouncerThemeV2.colors.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(top = CARD_GAP, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) {
            item(key = "teams") { YourTeamsCard(favourites, onTeamClick, onEditFavourites) }
            item(key = "alerts") { SettingsCard { NotificationSettingsGroup() } }
            item(key = "app") {
                SettingsCard {
                    ThemeItem(themeMode, onThemeModeChanged)
                    FeelSettings()
                    DataAndStorageItem(onRedoSetup)
                    AboutRows(onAboutClick, onDevToolsClick)
                }
            }
            item(key = "footer") { MadeByLine() }
        }
    }
}

/** The favourite sides, each opening its team page; Edit reorders, adds and removes. */
@Composable
private fun YourTeamsCard(favourites: List<String>, onTeamClick: (String) -> Unit, onEdit: () -> Unit) {
    SettingsCard {
        if (favourites.isEmpty()) {
            SettingsItemV2(
                title = stringResource(R.string.more_add_favourites),
                trailing = SettingsTrailing.Navigation,
                showDivider = false,
                onClick = onEdit,
            )
            return@SettingsCard
        }
        CardTitle(stringResource(R.string.more_your_teams)) {
            // Moved out by its own padding, so the word meets the card's margin.
            TextButton(onClick = onEdit, modifier = Modifier.offset(x = 12.dp)) {
                Text(
                    stringResource(R.string.more_edit),
                    style = BouncerThemeV2.typography.labelLarge,
                    color = BouncerThemeV2.colors.primaryText,
                )
            }
        }
        TeamCrests(favourites, onTeamClick)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamCrests(teams: List<String>, onTeamClick: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = CARD_INSET - CREST_MARGIN, end = CARD_INSET - CREST_MARGIN, bottom = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        teams.forEach { team ->
            Box(
                modifier = Modifier
                    .size(CREST_SIZE + CREST_MARGIN * 2)
                    .clip(CircleShape)
                    .clickable(
                        onClickLabel = stringResource(R.string.cd_open_team, team),
                        role = Role.Button,
                        onClick = { onTeamClick(team) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                TeamCrest(teamName = team, logoUrl = TeamLogoManager.getLogoUrl(team), size = CREST_SIZE, bare = true)
            }
        }
    }
}

@Composable
private fun AboutRows(onAboutClick: () -> Unit, onDevToolsClick: () -> Unit) {
    if (TIP_JAR_SHOWN) TipJarRow()
    SettingsItemV2(
        title = stringResource(R.string.settings_about_bouncer),
        trailing = SettingsTrailing.Navigation,
        showDivider = BuildConfig.DEBUG,
        onClick = onAboutClick,
    )
    // Debug builds only. This row shipped in release, and the screen behind it led with an "Echo"
    // button wired to a placeholder MCP client.
    if (BuildConfig.DEBUG) {
        SettingsItemV2(
            title = stringResource(R.string.more_dev_tools),
            trailing = SettingsTrailing.Navigation,
            showDivider = false,
            onClick = onDevToolsClick,
        )
    }
}

@Composable
private fun TipJarRow() {
    var showTips by remember { mutableStateOf(false) }
    if (showTips) TipJarSheet(onDismiss = { showTips = false })
    SettingsItemV2(
        title = stringResource(R.string.tip_jar_row_title),
        trailing = SettingsTrailing.Navigation,
        onClick = { showTips = true },
    )
}

/** The app's sign-off, on More and on About. The heart is the owner's own, and the one emoji in the app. */
@Composable
internal fun MadeByLine() {
    Text(
        text = stringResource(R.string.more_made_with),
        style = BouncerThemeV2.typography.labelMedium,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 8.dp),
    )
}

/** Off until its products exist in Play Console (`TipJar`). Turning it on also means redoing the age-rating form there. */
private const val TIP_JAR_SHOWN = false

private val CREST_SIZE = 42.dp

/** Round a crest, which makes its touch area 48dp. */
private val CREST_MARGIN = 3.dp

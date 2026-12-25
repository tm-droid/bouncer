package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.CricBuzzUrls
import com.tanush.bouncer.ui.components.v2.BlackHeader
import com.tanush.bouncer.ui.components.v2.BlackHeaderBar
import com.tanush.bouncer.ui.components.v2.BlackHeaderTitle
import com.tanush.bouncer.ui.components.v2.TextTabBarV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.openLink
import com.tanush.bouncer.utils.shareText
import com.tanush.bouncer.viewmodels.LiveActivityViewModel
import com.tanush.bouncer.viewmodels.SeriesDetailViewModel
import com.tanush.bouncer.viewmodels.SeriesTabState

private const val TAB_MATCHES = 0
private const val TAB_TABLE = 1
private const val TAB_STATS = 2

/** A series: its matches, its points table and its player stats, all from the series' own Cricbuzz pages. */
@Composable
fun SeriesDetailScreen(
    seriesId: String,
    // The app's own instance, required: a default would build a second one, with its own polling.
    liveActivityViewModel: LiveActivityViewModel,
    onMatchClick: (CricketMatch) -> Unit,
    onPlayerClick: (name: String, cricbuzzId: String?) -> Unit,
    onTeamClick: (String) -> Unit,
    onBackClick: () -> Unit,
    viewModel: SeriesDetailViewModel = viewModel(),
) {
    val schedule by viewModel.schedule.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_MATCHES) }

    LaunchedEffect(seriesId) { viewModel.load(seriesId, liveActivityViewModel.currentLists) }
    LaunchedEffect(selectedTab) { if (selectedTab == TAB_STATS) viewModel.ensureStats() }

    val name = (schedule as? SeriesTabState.Loaded)?.data
        ?.firstNotNullOfOrNull { day -> day.matches.firstOrNull()?.seriesName?.takeIf { it.isNotBlank() } }

    Scaffold(
        topBar = { SeriesHeader(name, seriesId, selectedTab, onTabSelected = { selectedTab = it }, onBackClick) },
        containerColor = BouncerThemeV2.colors.background,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                TAB_MATCHES -> SeriesMatchesTab(schedule, viewModel, onMatchClick)
                TAB_TABLE -> PointsTableTab(seriesId = seriesId, onTeamClick = onTeamClick)
                TAB_STATS -> SeriesStatsTab(viewModel, onPlayerClick)
            }
        }
    }
}

/** [name] is null until the schedule, which carries it, has loaded. */
@Composable
private fun SeriesHeader(
    name: String?,
    seriesId: String,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val url = "${CricBuzzUrls.BASE}/cricket-series/$seriesId"
    val fallback = stringResource(R.string.series_series)
    BlackHeader {
        BlackHeaderBar(
            onBack = onBackClick,
            actions = {
                IconButton(onClick = { context.shareText("${name ?: fallback}\n$url", subject = name ?: fallback) }) {
                    Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.common_share))
                }
                IconButton(onClick = { context.openLink(url) }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = stringResource(R.string.news_open_original),
                    )
                }
            },
            title = { BlackHeaderTitle(name?.let { seriesTitle(it) } ?: fallback) },
        )
        TextTabBarV2(
            tabs = listOf(
                stringResource(R.string.series_tab_matches),
                stringResource(R.string.series_tab_table),
                stringResource(R.string.series_stats),
            ),
            selectedIndex = selectedTab,
            onSelect = onTabSelected,
        )
    }
}

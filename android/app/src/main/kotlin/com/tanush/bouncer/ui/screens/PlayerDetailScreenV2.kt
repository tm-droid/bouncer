package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.network.PlayerImages
import com.tanush.bouncer.ui.components.v2.BlackHeaderPage
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.NoticeBanner
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.ShimmerPlayerHeader
import com.tanush.bouncer.ui.components.v2.ShimmerStatGrid
import com.tanush.bouncer.ui.components.v2.noticeItem
import com.tanush.bouncer.ui.components.v2.pageBottomPadding
import com.tanush.bouncer.ui.screens.player.BattingNow
import com.tanush.bouncer.ui.screens.player.CardLink
import com.tanush.bouncer.ui.screens.player.FormatTabs
import com.tanush.bouncer.ui.screens.player.PlayerHeaderBlock
import com.tanush.bouncer.ui.screens.player.PlayerIdentity
import com.tanush.bouncer.ui.screens.player.careerLinkFor
import com.tanush.bouncer.ui.screens.player.careerRowFor
import com.tanush.bouncer.ui.screens.player.formatStatItems
import com.tanush.bouncer.ui.screens.player.formatsWithStats
import com.tanush.bouncer.ui.screens.player.loadPlayerProfile
import com.tanush.bouncer.ui.screens.player.playerAboutItems
import com.tanush.bouncer.ui.screens.player.playerRecentFormItems
import com.tanush.bouncer.ui.screens.player.rememberBattingNow
import com.tanush.bouncer.ui.screens.player.sectionCard
import com.tanush.bouncer.ui.screens.player.sharePlayer

private enum class LoadState { Loading, Success, Error }

private val PROFILE_FORMATS = listOf("Test", "ODI", "T20I", "IPL")

@Composable
fun PlayerDetailScreenV2(
    playerName: String,
    playerRole: String,
    playerImageUrl: String?,
    isCaptain: Boolean = false,
    isWicketKeeper: Boolean = false,
    onBackClick: () -> Unit,
    onCompareClick: (() -> Unit)? = null,
    /** Cricbuzz profile id when the caller has one (search does); opens that exact player. */
    cricbuzzId: String? = null,
    /** Opens a player's Cricsheet career (registry id, name); null leaves the link out. */
    onHistoryCareerClick: ((id: String, name: String) -> Unit)? = null,
) {
    val context = LocalContext.current

    var selectedFormat by rememberSaveable { mutableStateOf("Test") }
    var profile by remember(playerName, cricbuzzId) { mutableStateOf<PlayerProfile?>(null) }
    var loadState by remember { mutableStateOf(LoadState.Loading) }
    var retryCount by rememberSaveable { mutableIntStateOf(0) }
    val careerRow = careerRowFor(profile)
    val battingNow by rememberBattingNow(profile)

    LaunchedEffect(playerName, cricbuzzId, retryCount) {
        // The profile on screen stays there while a refresh runs.
        loadState = LoadState.Loading
        val show = { loaded: PlayerProfile ->
            profile = loaded
            PlayerImages.register(loaded.id, loaded.name, loaded.imageUrl)
            selectedFormat = formatToOpen(selectedFormat, loaded)
        }
        loadPlayerProfile(context, playerName, cricbuzzId, onSaved = show) { loaded ->
            show(loaded)
            loadState = LoadState.Success
        }
        if (loadState != LoadState.Success) loadState = LoadState.Error
    }

    val known = PlayerIdentity(playerName, "", playerRole, playerImageUrl, cricbuzzId, isCaptain, isWicketKeeper)
    val player = profile?.let { identityOf(it, known) } ?: known
    val retry: () -> Unit = { retryCount++ }
    BlackHeaderPage(
        title = player.name,
        onBack = onBackClick,
        actions = {
            PlayerActions(onShare = { context.sharePlayer(profile, playerName, cricbuzzId) }, onCompareClick = onCompareClick)
        },
        name = { PlayerNameBlock(player, battingNow, isLoading = loadState == LoadState.Loading) },
    ) { listModifier ->
        PullRefreshWrapperV2(isRefreshing = loadState == LoadState.Loading, onRefresh = retry) {
            PlayerPage(
                profile = profile,
                loadState = loadState,
                playerName = playerName,
                format = selectedFormat to { chosen: String -> selectedFormat = chosen },
                careerLink = careerLinkFor(careerRow, onHistoryCareerClick, player.name),
                onRetry = retry,
                modifier = listModifier,
            )
        }
    }
}

/** [profile] where it knows, and what the caller already [known] where it is silent. */
private fun identityOf(profile: PlayerProfile, known: PlayerIdentity) = PlayerIdentity(
    name = profile.name,
    country = profile.country,
    role = profile.role.ifEmpty { known.role },
    imageUrl = profile.imageUrl ?: known.imageUrl,
    id = profile.id.ifBlank { null },
    isCaptain = known.isCaptain,
    isKeeper = known.isKeeper,
)

/** A link from a Cricsheet career knows only the id, so there is no name to show until the profile comes. */
@Composable
private fun PlayerNameBlock(player: PlayerIdentity, battingNow: BattingNow?, isLoading: Boolean) {
    if (player.name.isBlank()) {
        DelayedSkeleton(isLoading) { ShimmerPlayerHeader() }
    } else {
        PlayerHeaderBlock(player, battingNow)
    }
}

@Composable
private fun PlayerActions(onShare: () -> Unit, onCompareClick: (() -> Unit)?) {
    if (onCompareClick != null) {
        IconButton(onClick = onCompareClick) {
            Icon(Icons.Default.SwapHoriz, stringResource(R.string.player_compare))
        }
    }
    IconButton(onClick = onShare) {
        Icon(Icons.Outlined.Share, stringResource(R.string.common_share))
    }
}

/**
 * The format tab a loaded profile opens on: the one already chosen when the player has it, else the
 * first they have. Loading runs again on the way back from Compare and on rotation.
 */
internal fun formatToOpen(selected: String, profile: PlayerProfile): String =
    if (profile.stats.containsKey(selected)) selected
    else PROFILE_FORMATS.firstOrNull(profile.stats::containsKey) ?: selected

@Composable
private fun PlayerPage(
    profile: PlayerProfile?,
    loadState: LoadState,
    playerName: String,
    format: Pair<String, (String) -> Unit>,
    careerLink: (() -> Unit)?,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    when {
        profile != null -> PlayerProfileList(
            profile = profile,
            tabs = FormatTabs(formatsWithStats(profile, PROFILE_FORMATS), format.first, format.second),
            careerLink = careerLink,
            onRetry = onRetry.takeIf { loadState == LoadState.Error },
            modifier = modifier,
        )
        loadState == LoadState.Loading -> DelayedSkeleton(isLoading = true) { PlayerLoading() }
        else -> PlayerLoadError(playerName, onRetry)
    }
}

@Composable
private fun PlayerLoading() {
    Column(
        modifier = Modifier.fillMaxSize().padding(CARD_GAP),
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        ShimmerStatGrid()
        ShimmerStatGrid(rows = 3)
    }
}

/** Honest failure state — no placeholder stats masquerading as real data. */
@Composable
private fun PlayerLoadError(playerName: String, onRetry: () -> Unit) {
    EmptyStateV2(
        // Scrolls so that the page can still be pulled to try again.
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        icon = Icons.Outlined.Person,
        title = if (playerName.isBlank()) {
            stringResource(R.string.people_player_not_loaded)
        } else {
            stringResource(R.string.player_couldn_t_load, playerName)
        },
        subtitle = stringResource(R.string.people_player_not_loaded_cause),
        onRetry = onRetry,
    )
}

/** What matters most first: the last few innings, the career in figures, then who they are. */
@Composable
private fun PlayerProfileList(
    profile: PlayerProfile,
    tabs: FormatTabs,
    careerLink: (() -> Unit)?,
    /** Set when [profile] is a saved copy that could not be refreshed. */
    onRetry: (() -> Unit)?,
    modifier: Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = pageBottomPadding()),
    ) {
        noticeItem {
            Column {
                Spacer(Modifier.height(CARD_GAP))
                onRetry?.let { NoticeBanner(stringResource(R.string.player_not_refreshed), onRetry = it) }
            }
        }
        playerRecentFormItems(profile.recentForm)
        formatStatItems(profile.stats[tabs.selected], tabs, role = profile.role)
        careerLink?.let { open ->
            sectionCard(key = "history_career") { CardLink(stringResource(R.string.people_every_match), open) }
        }
        playerAboutItems(profile)
    }
}

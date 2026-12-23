package com.tanush.bouncer.ui.screens

import com.tanush.bouncer.ui.components.v2.StaleDataBanner
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.TextTabBarV2
import com.tanush.bouncer.ui.screens.player.formatsWithStats
import com.tanush.bouncer.data.history.HistoryClient
import com.tanush.bouncer.data.history.HistoryNameRow
import com.tanush.bouncer.ui.screens.player.formatStatItems
import com.tanush.bouncer.utils.CareerJoin
import com.tanush.bouncer.utils.PlayerNameMatch
import androidx.compose.foundation.clickable
import com.tanush.bouncer.ui.screens.player.playerFactItems
import com.tanush.bouncer.ui.screens.player.PlayerHeader
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Share
import com.tanush.bouncer.network.CricBuzzUrls
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.utils.shareText
import android.content.Context
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import coil.compose.AsyncImage
import com.tanush.bouncer.R
import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.network.PlayerImages
import com.tanush.bouncer.services.PlayerCacheWorker
import com.tanush.bouncer.ui.screens.player.playerBioItems
import com.tanush.bouncer.ui.screens.player.playerRecentFormItems
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.SectionHeaderV2
import com.tanush.bouncer.ui.components.v2.ShimmerPlayerHeader
import com.tanush.bouncer.ui.components.v2.ShimmerStatGrid
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.util.Locale
import kotlinx.coroutines.CancellationException
import io.sentry.Sentry

private enum class LoadState { Loading, Success, Error }

private val PROFILE_FORMATS = listOf("Test", "ODI", "T20I", "IPL")

@OptIn(ExperimentalMaterial3Api::class)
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
    val colors = BouncerThemeV2.colors
    val context = LocalContext.current

    var selectedFormat by rememberSaveable { mutableStateOf("Test") }
    var profile by remember(playerName, cricbuzzId) { mutableStateOf<PlayerProfile?>(null) }
    var loadState by remember { mutableStateOf(LoadState.Loading) }
    var retryCount by rememberSaveable { mutableIntStateOf(0) }
    val careerRow = careerRowFor(profile)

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

    Scaffold(
        topBar = {
            PlayerTopBar(
                onBack = onBackClick,
                onShare = { context.sharePlayer(profile, playerName, cricbuzzId) },
                onCompareClick = onCompareClick,
            )
        },
        containerColor = colors.background,
    ) { padding ->
        val loaded = profile
        val retry: () -> Unit = { retryCount++ }
        PullRefreshWrapperV2(
            isRefreshing = loadState == LoadState.Loading,
            onRefresh = retry,
        ) {
            when {
                loaded == null && loadState == LoadState.Loading -> DelayedSkeleton(isLoading = true) { PlayerLoading(padding) }
                loaded == null -> PlayerLoadError(padding, playerName, retry)
                else -> PlayerProfileList(
                    padding = padding,
                    profile = loaded,
                    header = PlayerHeaderInfo(playerRole, playerImageUrl, isCaptain, isWicketKeeper),
                    selectedFormat = selectedFormat,
                    onFormatSelected = { selectedFormat = it },
                    careerLink = careerLinkFor(careerRow, onHistoryCareerClick, loaded.name),
                    onRetry = retry.takeIf { loadState == LoadState.Error },
                )
            }
        }
    }
}

@Composable
private fun PlayerTopBar(onBack: () -> Unit, onShare: () -> Unit, onCompareClick: (() -> Unit)?) {
    val colors = BouncerThemeV2.colors
    BouncerTopBarV2(
        title = stringResource(R.string.player_player),
        showBack = true,
        onBack = onBack,
        actions = {
            IconButton(onClick = onShare) {
                Icon(Icons.Outlined.Share, stringResource(R.string.common_share), tint = colors.textSecondary)
            }
            if (onCompareClick != null) {
                IconButton(onClick = onCompareClick) {
                    Icon(Icons.Default.SwapHoriz, stringResource(R.string.player_compare), tint = colors.textSecondary)
                }
            }
        }
    )
}

/**
 * The format tab a loaded profile opens on: the one already chosen when the player has it, else the
 * first they have. Loading runs again on the way back from Compare and on rotation.
 */
internal fun formatToOpen(selected: String, profile: PlayerProfile): String =
    if (profile.stats.containsKey(selected)) selected
    else PROFILE_FORMATS.firstOrNull(profile.stats::containsKey) ?: selected

/** Shares the player's name and, when a numeric Cricbuzz id is known, the profile link. */
private fun Context.sharePlayer(profile: PlayerProfile?, playerName: String, cricbuzzId: String?) {
    val name = profile?.name ?: playerName
    val id = (cricbuzzId ?: profile?.id)?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
    val text = if (id == null) name else "$name\n${CricBuzzUrls.BASE}/profiles/$id"
    shareText(text, subject = name)
}

/** Opens the Cricsheet career of [row] under [name]; null when there is no safe join or no handler. */
private fun careerLinkFor(
    row: HistoryNameRow?,
    open: ((id: String, name: String) -> Unit)?,
    name: String,
): (() -> Unit)? = row?.let { r -> open?.let { o -> { o(r.id, name) } } }

/**
 * Room, then the shared Appwrite table, then Cricbuzz — the order `PlayerCacheWorker` already uses.
 * This screen used to scrape unconditionally and read neither cache, so it disagreed with search
 * (which answers from Room) about the same player and spent a page load on every open of a profile
 * some other device had already scraped.
 *
 * [onSaved] runs at once with the device's own copy when that is past its week, so a player seen before
 * opens without a wait. [onLoaded] runs as soon as a current profile exists, and again when a scrape
 * fills in a copy that held only stats. A scrape is stored here rather than left to a worker that would
 * search and scrape the same player again. A cache failure must not fail the screen that already has
 * its profile.
 */
private suspend fun loadPlayerProfile(
    context: Context,
    playerName: String,
    cricbuzzId: String?,
    onSaved: (PlayerProfile) -> Unit,
    onLoaded: (PlayerProfile) -> Unit,
) {
    val scraped = PlayerCacheWorker.loadProfile(
        context, playerName, cricbuzzId, onSaved = onSaved, onLoaded = onLoaded,
    ) ?: return
    try {
        PlayerCacheWorker.storeProfile(
            context,
            PlayerCacheWorker.cacheKeyFor(playerName, cricbuzzId),
            scraped,
            teamName = scraped.country,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Sentry.captureException(e)
    }
}

/**
 * The player's Cricsheet record, only on a certain join (surname, first initial, side). A miss, an
 * ambiguous name or a failed load leaves it null and the page without the link.
 */
@Composable
private fun careerRowFor(profile: PlayerProfile?): HistoryNameRow? = produceState<HistoryNameRow?>(null, profile) {
    value = null
    val loaded = profile ?: return@produceState
    val letter = PlayerNameMatch.letters(loaded.name).firstOrNull() ?: return@produceState
    val names = HistoryClient.names(letter) ?: return@produceState
    value = CareerJoin.link(loaded.name, loaded.country.ifBlank { loaded.teams.firstOrNull().orEmpty() }, names, loaded.id)
}.value

@Composable
private fun PlayerLoading(padding: PaddingValues) {
    val spacing = BouncerThemeV2.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        ShimmerPlayerHeader()
        ShimmerStatGrid()
        ShimmerStatGrid(rows = 3)
    }
}

/** Honest failure state — no placeholder stats masquerading as real data. */
@Composable
private fun PlayerLoadError(padding: PaddingValues, playerName: String, onRetry: () -> Unit) {
    EmptyStateV2(
        modifier = Modifier.padding(padding),
        icon = Icons.Default.Person,
        title = stringResource(R.string.player_couldn_t_load, playerName),
        subtitle = stringResource(R.string.player_the_profile_isn_t_available_right),
        onRetry = onRetry,
    )
}

/** What the caller already knew about the player, used where the profile is silent. */
private class PlayerHeaderInfo(
    val role: String,
    val imageUrl: String?,
    val isCaptain: Boolean,
    val isWicketKeeper: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerProfileList(
    padding: PaddingValues,
    profile: PlayerProfile,
    header: PlayerHeaderInfo,
    selectedFormat: String,
    onFormatSelected: (String) -> Unit,
    careerLink: (() -> Unit)?,
    /** Set when [profile] is a saved copy that could not be refreshed. */
    onRetry: (() -> Unit)?,
) {
    val spacing = BouncerThemeV2.spacing
    val formats = formatsWithStats(profile, PROFILE_FORMATS)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(bottom = spacing.xl),
    ) {
        onRetry?.let { retry ->
            item(key = "not_refreshed") { StaleDataBanner(FailureKind.Unknown, savedAtMs = null, onRetry = retry) }
        }
        item(key = "header") {
            Column(Modifier.padding(spacing.lg)) {
                PlayerHeader(
                    name = profile.name,
                    country = profile.country,
                    role = profile.role.ifEmpty { header.role },
                    imageUrl = profile.imageUrl ?: header.imageUrl,
                    isCaptain = header.isCaptain,
                    isKeeper = header.isWicketKeeper,
                    id = profile.id.ifBlank { null },
                )
            }
        }
        playerFactItems(profile)
        // Only the formats this player has figures for; a tab that leads to "no stats" is a dead end.
        if (formats.size > 1) {
            item(key = "format_selector") {
                TextTabBarV2(
                    tabs = formats,
                    selectedIndex = formats.indexOf(selectedFormat).coerceAtLeast(0),
                    onSelect = { onFormatSelected(formats[it]) },
                )
            }
        }
        formatStatItems(profile.stats[selectedFormat], selectedFormat)
        careerLink?.let { open ->
            item(key = "history_career") {
                Text(
                    stringResource(R.string.history_career_link),
                    style = BouncerThemeV2.typography.bodyMedium,
                    color = BouncerThemeV2.colors.primaryText,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = open)
                        .padding(horizontal = spacing.lg, vertical = spacing.md),
                )
            }
        }

        playerRecentFormItems(profile)
        playerBioItems(profile)
    }
}

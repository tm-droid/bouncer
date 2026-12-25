package com.tanush.bouncer.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.HistoryCoverage
import com.tanush.bouncer.data.history.PlayerBio
import com.tanush.bouncer.data.history.PlayerCareer
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.BlackHeaderPage
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.FailedState
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.HistoryCoverageNotice
import com.tanush.bouncer.ui.components.v2.PastMatchRow
import com.tanush.bouncer.ui.components.v2.ScreenState
import com.tanush.bouncer.ui.components.v2.ShimmerPlayerHeader
import com.tanush.bouncer.ui.components.v2.ShimmerStatGrid
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.components.v2.pageBottomPadding
import com.tanush.bouncer.ui.components.v2.screenStateOf
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.screens.NOTICE_INDENT
import com.tanush.bouncer.utils.openLink
import com.tanush.bouncer.viewmodels.HistoricalPlayerState
import com.tanush.bouncer.viewmodels.HistoricalPlayerViewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Usual order first; any other format Cricsheet has (a league's own) follows.
private val FORMAT_ORDER = listOf("Test", "ODI", "T20I", "T20")

/**
 * A player's Cricsheet career: the figures per format, then the latest matches. It reuses the
 * Cricbuzz profile's header, format tabs and figures, minus the boundaries and five-wicket hauls
 * Cricsheet cannot supply. [displayName] is the full name from the link that led here; the record
 * itself only has "V Kohli".
 */
@Composable
fun HistoricalPlayerScreen(
    playerId: String,
    displayName: String?,
    onBackClick: () -> Unit,
    onMatchClick: (CricketMatch) -> Unit,
    /** Opens the live profile (photo, birth date, styles) for a Cricbuzz id Cricsheet's register names. */
    onLiveProfileClick: ((cricbuzzId: String) -> Unit)? = null,
) {
    val viewModel: HistoricalPlayerViewModel = viewModel(
        key = HistoricalPlayerViewModel.storeKey(playerId),
        factory = HistoricalPlayerViewModel.factory(playerId),
    )
    val state by viewModel.state.collectAsState()
    val loaded = state as? HistoricalPlayerState.Loaded
    val name = displayName?.takeIf { it.isNotBlank() } ?: loaded?.career?.name.orEmpty()
    BlackHeaderPage(
        title = name,
        onBack = onBackClick,
        actions = {},
        name = {
            if (name.isBlank()) {
                DelayedSkeleton(isLoading = state is HistoricalPlayerState.Loading) { ShimmerPlayerHeader() }
            } else {
                PlayerHeaderBlock(
                    PlayerIdentity(
                        name = name,
                        country = loaded?.career?.teams?.firstOrNull()?.first.orEmpty(),
                        imageUrl = loaded?.career?.bio?.photoUrl,
                    ),
                )
            }
        },
    ) { listModifier ->
        val screen = screenStateOf(
            hasContent = loaded != null,
            isLoading = state is HistoricalPlayerState.Loading,
            failure = FailureKind.Server.takeIf { state is HistoricalPlayerState.Failed },
        )
        when {
            loaded != null -> CareerList(loaded, onMatchClick, onLiveProfileClick, listModifier)
            screen is ScreenState.Failed -> FailedState(screen.kind, viewModel::retry, Modifier.fillMaxSize())
            else -> DelayedSkeleton(isLoading = true) {
                Column(Modifier.fillMaxSize().padding(CARD_GAP)) { ShimmerStatGrid() }
            }
        }
    }
}

@Composable
private fun CareerList(
    loaded: HistoricalPlayerState.Loaded,
    onMatchClick: (CricketMatch) -> Unit,
    onLiveProfileClick: ((String) -> Unit)?,
    modifier: Modifier,
) {
    val career = loaded.career
    val formats = remember(career) { orderedFormats(career) }
    var selected by rememberSaveable(career.name) { mutableStateOf(formats.firstOrNull().orEmpty()) }
    val recentTitle = stringResource(R.string.history_career_recent)
    val notice = HistoryCoverage.afghanistanNotice(
        career.teams.map { it.first },
        stringResource(R.string.history_career_missing_afghanistan),
    )
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = CARD_GAP, bottom = pageBottomPadding()),
    ) {
        notice?.let { item(key = "coverage_notice") { HistoryCoverageNotice(it, Modifier.padding(horizontal = NOTICE_INDENT)) } }
        formatStatItems(
            career.formats[selected],
            FormatTabs(formats, selected) { selected = it },
            hasBoundaries = career.hasBoundaries,
        )
        cardItems(
            items = loaded.recent,
            key = { _, row -> "match_${row.id}" },
            title = recentTitle,
        ) { _, row ->
            PastMatchRow(row = row, onClick = { onMatchClick(row.toCricketMatch()) }, showDivider = false)
        }
        careerLinks(career, onLiveProfileClick)
        item(key = "source") { CareerSource(career.bio) }
    }
}

/** The live profile and the Wikipedia page, whichever this player has. */
private fun LazyListScope.careerLinks(career: PlayerCareer, onLiveProfileClick: ((String) -> Unit)?) {
    val liveId = career.cricbuzzId.takeIf { onLiveProfileClick != null }
    val wikipedia = career.bio?.wikipediaUrl
    if (liveId == null && wikipedia == null) return
    sectionCard(key = "links") {
        val context = LocalContext.current
        if (liveId != null) CardLink(stringResource(R.string.history_live_profile_link)) { onLiveProfileClick?.invoke(liveId) }
        if (liveId != null && wikipedia != null) CardHairline()
        // openLink toasts when the device has nothing to open the link in.
        if (wikipedia != null) CardLink(stringResource(R.string.history_bio_wikipedia)) { context.openLink(wikipedia) }
    }
}

/** On the page under the last card: the birth line, where the figures come from and the photo credit. */
@Composable
private fun CareerSource(bio: PlayerBio?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = CARD_GAP + CARD_INSET, vertical = 4.dp)) {
        val style = BouncerThemeV2.typography.bodySmall
        val quiet = BouncerThemeV2.colors.textSecondary
        bio?.let { bornText(it) }?.let { Text(it, style = style, color = quiet) }
        Text(stringResource(R.string.history_career_caption), style = style, color = quiet)
        bio?.let { PhotoCredit(it) }
    }
}

@Composable
private fun bornText(bio: PlayerBio): String? {
    val date = bio.birthDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: bio.birthYear
    val place = bio.birthplace
    return when {
        date != null && place != null -> stringResource(R.string.history_bio_born_place, date, place)
        date != null -> stringResource(R.string.history_bio_born, date)
        place != null -> stringResource(R.string.history_bio_born_in, place)
        else -> null
    }
}

@Composable
private fun PhotoCredit(bio: PlayerBio) {
    val context = LocalContext.current
    val licence = bio.photoLicense
    if (bio.photoUrl == null || licence == null) return
    val artist = bio.photoArtist
    val credit = if (artist != null) stringResource(R.string.history_bio_photo_credit, artist, licence)
    else stringResource(R.string.history_bio_photo_credit_licence, licence)
    val link = bio.photoCreditUrl
    Text(
        credit,
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        textDecoration = TextDecoration.Underline.takeIf { link != null },
        modifier = if (link != null) Modifier.clickable { context.openLink(link) } else Modifier,
    )
}

private fun orderedFormats(career: PlayerCareer): List<String> =
    FORMAT_ORDER.filter { it in career.formats } + career.formats.keys.filter { it !in FORMAT_ORDER }.sorted()

package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.network.PlayerProfileScraper
import com.tanush.bouncer.network.PlayerSearchOutcome
import com.tanush.bouncer.network.PlayerSearchResult
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.LINE_CREST
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.NameSearchField
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlinx.coroutines.delay

/** A search field and the players it finds. */
@Composable
internal fun PlayerSearchBox(onPlayerSelected: (PlayerSearchResult) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    // Null until a search for the current query has answered.
    var outcome by remember { mutableStateOf<PlayerSearchOutcome?>(null) }
    var searching by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    // A query edited during the wait cancels this effect, so `searching` is reset in finally: it used to
    // stay true when the next query was too short to search, leaving a spinner that never stopped.
    LaunchedEffect(query, attempt) {
        outcome = null
        if (query.trim().length < LEAST_QUERY) return@LaunchedEffect
        searching = true
        try {
            delay(TYPING_PAUSE_MS)
            outcome = PlayerProfileScraper.searchPlayersDetailed(query)
        } finally {
            searching = false
        }
    }

    Column(Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP)) {
        NameSearchField(query, { query = it }, hint = stringResource(R.string.people_compare_search))
        if (searching) {
            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), color = BouncerThemeV2.colors.primaryText, strokeWidth = 2.dp)
            }
        }
        outcome?.let { answer ->
            PlayerSearchAnswer(
                outcome = answer,
                query = query,
                onRetry = { attempt++ },
                onClear = { query = "" },
                onSelect = { result ->
                    query = ""
                    onPlayerSelected(result)
                },
            )
        }
    }
}

/** A failed lookup and an empty one used to look the same: nothing at all. */
@Composable
private fun PlayerSearchAnswer(
    outcome: PlayerSearchOutcome,
    query: String,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    onSelect: (PlayerSearchResult) -> Unit,
) {
    val results = (outcome as? PlayerSearchOutcome.Success)?.results.orEmpty()
    when {
        outcome is PlayerSearchOutcome.Unavailable -> EmptyStateV2(
            title = stringResource(R.string.people_search_failed),
            subtitle = stringResource(R.string.state_server_cause),
            icon = Icons.Outlined.CloudOff,
            onRetry = onRetry,
        )
        outcome is PlayerSearchOutcome.Success && results.isEmpty() -> EmptyStateV2(
            title = stringResource(R.string.state_search_empty_title, query.trim()),
            subtitle = stringResource(R.string.people_search_nothing),
            onRetry = onClear,
            actionLabel = stringResource(R.string.state_clear_search),
        )
        results.isNotEmpty() -> BouncerCard(Modifier.fillMaxWidth().padding(top = CARD_GAP)) {
            results.forEachIndexed { index, result ->
                LineRow(
                    title = result.name,
                    detail = result.country,
                    onClick = { onSelect(result) },
                    leading = { PersonAvatar(name = result.name, imageUrl = result.imageUrl, size = LINE_CREST) },
                    trailing = null,
                )
                if (index < results.lastIndex) CardHairline()
            }
        }
    }
}

private const val LEAST_QUERY = 2
private const val TYPING_PAUSE_MS = 400L

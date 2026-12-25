package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.SearchRepository.SearchResult.PlayerResult
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.PlayerLookupState
import com.tanush.bouncer.viewmodels.SearchTab

/**
 * Players, plus the online lookup's state as the card's last row. The section exists while the
 * lookup is running or has failed even with no players yet, so "unavailable" is never hidden by
 * other results — it used to show only when nothing at all had matched.
 *
 * Several on the All tab are faces in a row; one or two, or the tab of their own, are rows that say which
 * team and role, because a lone surname is no way to tell two namesakes apart.
 */
internal fun playersSection(
    players: List<PlayerResult>,
    limit: Int,
    compact: Boolean,
    query: String,
    playerLookup: PlayerLookupState?,
    actions: SearchActions,
): SearchSection? {
    val lookupRow = if (playerLookup == null) null else lookupRowOf(playerLookup)
    if (compact && players.size >= FACES_FROM) return facesSection(players, limit, lookupRow, actions)
    val section = players.sectionOrNull(
        R.string.search_section_players, "p", SearchTab.PLAYERS, limit, compact, actions,
        key = { it.cricbuzzId ?: it.playerName },
        footer = lookupRow,
    ) { result ->
        PlayerSearchRow(
            playerName = result.playerName,
            teamName = result.teamName,
            role = result.role,
            imageUrl = result.imageUrl,
            query = query,
            onClick = { actions.onPlayer(result.playerName, result.cricbuzzId) },
        )
    }
    if (section != null || lookupRow == null) return section
    return SearchSection(0.0) {
        searchCard(
            items = emptyList<PlayerResult>(),
            keyPrefix = "p",
            rowKey = { index, _ -> index },
            title = { stringResource(R.string.search_section_players) },
            footer = lookupRow,
            row = {},
        )
    }
}

/** One item, title and all: with no hairline between the heading and the faces. */
private fun facesSection(
    players: List<PlayerResult>,
    limit: Int,
    lookupRow: (@Composable () -> Unit)?,
    actions: SearchActions,
): SearchSection {
    val shown = players.take(limit)
    return SearchSection(players.maxOf { it.relevanceScore }) {
        item(key = "player_faces", contentType = "player_faces") {
            Column(Modifier.cardPart(first = true, last = true)) {
                CardTitle(stringResource(R.string.search_section_players)) {
                    if (players.size > shown.size) {
                        CardAction(stringResource(R.string.search_see_all, players.size)) { actions.onSeeAll(SearchTab.PLAYERS) }
                    }
                }
                PlayerFaces(shown, columns = limit, actions)
                lookupRow?.invoke()
            }
        }
    }
}

@Composable
private fun PlayerFaces(players: List<PlayerResult>, columns: Int, actions: SearchActions) {
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
        players.forEach { player ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button) { actions.onPlayer(player.playerName, player.cricbuzzId) }
                    .semantics(mergeDescendants = true) { contentDescription = player.playerName }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PersonAvatar(
                    name = player.playerName,
                    imageUrl = player.imageUrl,
                    size = FACE,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                Text(
                    text = player.playerName,
                    style = BouncerThemeV2.typography.labelMedium,
                    color = BouncerThemeV2.colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp).clearAndSetSemantics { },
                )
            }
        }
        // Three faces keep the size and place they have among four.
        repeat(columns - players.size) { Spacer(Modifier.weight(1f)) }
    }
}

private fun lookupRowOf(lookup: PlayerLookupState): @Composable () -> Unit = { PlayerLookupRow(lookupText(lookup)) }

@Composable
private fun lookupText(lookup: PlayerLookupState): String = stringResource(
    if (lookup == PlayerLookupState.SEARCHING) R.string.search_players_searching
    else R.string.search_players_unavailable,
)

private const val FACES_FROM = 3
private val FACE = 58.dp

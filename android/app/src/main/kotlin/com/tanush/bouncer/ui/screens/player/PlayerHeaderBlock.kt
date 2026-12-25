package com.tanush.bouncer.ui.screens.player

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** Who the page is about, as far as it is known: the caller's words until the profile has loaded. */
internal class PlayerIdentity(
    val name: String,
    val country: String = "",
    val role: String = "",
    val imageUrl: String? = null,
    val id: String? = null,
    val isCaptain: Boolean = false,
    val isKeeper: Boolean = false,
)

/** The black header's name block: photo or initials, the name, "Wicketkeeper, England", and the bat if it is out. */
@Composable
internal fun PlayerHeaderBlock(player: PlayerIdentity, battingNow: BattingNow? = null) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    val words = playerWords(player)
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = HEADER_INSET, end = HEADER_INSET, top = 4.dp, bottom = if (battingNow == null) 22.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PersonAvatar(name = player.name, imageUrl = player.imageUrl, size = 84.dp, id = player.id)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    style = typography.displayMedium,
                    color = colors.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (words.isNotEmpty()) {
                    Text(words, style = typography.bodyMedium, color = colors.textSecondary, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        battingNow?.let { BattingNowStrip(it) }
    }
}

@Composable
private fun playerWords(player: PlayerIdentity): String {
    val role = playerRoleRes(player.role)?.let { stringResource(it) } ?: player.role.takeUnless { it == UNKNOWN_ROLE }.orEmpty()
    val keeper = stringResource(R.string.people_role_keeper)
    return listOf(
        if (player.isCaptain) stringResource(R.string.player_captain) else "",
        if (player.isKeeper && role != keeper) keeper else "",
        role,
        player.country,
    ).filter { it.isNotBlank() }.joinToString(", ")
}

/** Cricbuzz's role in plain English, or null for one it does not usually use. */
@StringRes
internal fun playerRoleRes(role: String): Int? = when (role.trim().lowercase()) {
    "batsman", "batter" -> R.string.people_role_batter
    "wk-batsman", "wk-batter", "wicketkeeper", "wicket-keeper", "wicketkeeper batter" -> R.string.people_role_keeper
    "bowler" -> R.string.people_role_bowler
    "allrounder", "all-rounder" -> R.string.people_role_all_rounder
    "batting allrounder" -> R.string.people_role_batting_all_rounder
    "bowling allrounder" -> R.string.people_role_bowling_all_rounder
    else -> null
}

/** What this player has made so far, while they are at the crease. */
@Composable
private fun BattingNowStrip(now: BattingNow) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    CardHairline(Modifier.padding(horizontal = CARD_GAP))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = HEADER_INSET, end = HEADER_INSET, top = 12.dp, bottom = 16.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.people_batting_now), style = typography.titleSmall, color = colors.onSurface)
            Text(
                text = stringResource(
                    if (now.sideKnown) R.string.people_batting_for else R.string.people_batting_in,
                    now.side,
                    now.opponent,
                ),
                style = typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RunsAndBalls(
            runs = now.runs,
            balls = now.balls,
            style = typography.displayLarge,
            ink = colors.gold,
        )
    }
}

private val HEADER_INSET = CARD_GAP + CARD_INSET

/** What the navigation passes when it only knows a name. */
private const val UNKNOWN_ROLE = "Player"

package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.network.MatchSquads
import com.tanush.bouncer.network.SquadPlayer
import com.tanush.bouncer.network.TeamSquad
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.navigation.BouncerScreen
import com.tanush.bouncer.ui.navigation.LocalOpenRoute
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * [squads] ordered like [CricketMatch.teams], joined on team id — never on names, which on
 * Cricbuzz are short codes on one page and full names on another.
 */
internal fun MatchSquads.alignedTo(match: CricketMatch): MatchSquads {
    val firstId = match.teams.firstOrNull()?.teamId.orEmpty()
    return if (firstId.isNotBlank() && firstId == team2.teamId) MatchSquads(team2, team1) else this
}

/** The elevens side by side, with the bench behind a toggle, or before they are named each side's squad. */
internal fun LazyListScope.teamSheetItems(match: CricketMatch, squads: MatchSquads?) {
    val sheet = squads?.alignedTo(match) ?: return
    val named = sheet.hasPlayingXi
    val left = if (named) sheet.team1.playingXi else sheet.team1.squad
    val right = if (named) sheet.team2.playingXi else sheet.team2.squad
    if (left.isEmpty() && right.isEmpty()) return
    item(key = "team_sheet") {
        TwoSides {
            SideCard(sheet.team1, left, Modifier.weight(1f))
            SideCard(sheet.team2, right, Modifier.weight(1f))
        }
    }
    if (named && (sheet.team1.bench.isNotEmpty() || sheet.team2.bench.isNotEmpty())) {
        item(key = "bench") { Bench(sheet.team1, sheet.team2) }
    }
}

@Composable
private fun TwoSides(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SIDES_GAP),
        verticalAlignment = Alignment.Top,
        content = content,
    )
}

/** One side's players in half the width. A null [team] draws no heading, which the bench has above it. */
@Composable
private fun SideCard(team: TeamSquad?, players: List<SquadPlayer>, modifier: Modifier) {
    BouncerCard(modifier) {
        Column(Modifier.padding(horizontal = SIDE_INSET)) {
            if (team != null) SideHeader(team)
            players.forEachIndexed { index, player ->
                if (index > 0 || team != null) HorizontalDivider(color = BouncerThemeV2.colors.hairline)
                PlayerRow(player)
            }
        }
    }
}

@Composable
private fun SideHeader(team: TeamSquad) {
    val open = LocalOpenRoute.current
    val link = if (open != null && team.name.isNotBlank()) {
        Modifier.clickable(onClickLabel = stringResource(R.string.cd_open_team, team.name)) {
            open(BouncerScreen.TeamDetail.createRoute(team.name))
        }
    } else {
        Modifier
    }
    Row(
        modifier = Modifier.fillMaxWidth().then(link).semantics { heading() }.heightIn(min = 52.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamCrest(teamName = team.name, size = 28.dp, acronym = team.shortName.ifBlank { null }, bare = true)
        Spacer(Modifier.width(9.dp))
        Text(
            text = teamShortName(team.name).ifBlank { team.shortName },
            style = BouncerThemeV2.typography.titleSmall,
            color = BouncerThemeV2.colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * A face and the whole name, on two lines where half a screen needs them, with the captain and keeper marks
 * after it the way a scorecard has them. TalkBack has what each player does as well.
 */
@Composable
private fun PlayerRow(player: SquadPlayer) {
    val spoken = listOfNotNull(
        player.name,
        player.role.ifBlank { null },
        stringResource(R.string.squads_captain).takeIf { player.captain },
        stringResource(R.string.squads_keeper).takeIf { player.keeper },
    ).joinToString(", ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .profileLink(player)
            .semantics { contentDescription = spoken }
            .heightIn(min = PLAYER_ROW)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(
            name = player.name,
            modifier = Modifier.clearAndSetSemantics { },
            imageUrl = player.imageUrl,
            size = 36.dp,
            id = player.id,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = markedName(player),
            style = BouncerThemeV2.typography.bodyMedium.copy(hyphens = Hyphens.Auto),
            color = BouncerThemeV2.colors.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clearAndSetSemantics { },
        )
    }
}

/** "Kusal Mendis c wk", the marks quieter and never on a line of their own. */
@Composable
private fun markedName(player: SquadPlayer): AnnotatedString {
    val marks = listOfNotNull(
        stringResource(R.string.squads_captain_mark).takeIf { player.captain },
        stringResource(R.string.squads_keeper_mark).takeIf { player.keeper },
    )
    val quiet = BouncerThemeV2.typography.labelMedium.toSpanStyle().copy(color = BouncerThemeV2.colors.textSecondary)
    return buildAnnotatedString {
        append(fullNameOf(player.name))
        marks.forEach { withStyle(quiet) { append("$NO_BREAK_SPACE$it") } }
    }
}

@Composable
private fun Bench(team1: TeamSquad, team2: TeamSquad) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
        BouncerCard(Modifier.fillMaxWidth()) {
            LineRow(
                title = stringResource(if (open) R.string.squads_hide_bench else R.string.squads_show_bench),
                detail = "",
                onClick = { open = !open },
                trailing = null,
            )
        }
        if (open) {
            TwoSides {
                BenchSide(team1.bench, Modifier.weight(1f))
                BenchSide(team2.bench, Modifier.weight(1f))
            }
        }
    }
}

/** An empty bench leaves its half blank, so the other side's stays under its own eleven. */
@Composable
private fun BenchSide(players: List<SquadPlayer>, modifier: Modifier) {
    if (players.isEmpty()) Spacer(modifier) else SideCard(null, players, modifier)
}

/** Opens [player]'s profile by name and Cricbuzz id, where something can navigate. */
@Composable
private fun Modifier.profileLink(player: SquadPlayer): Modifier {
    val open = LocalOpenRoute.current ?: return this
    val label = stringResource(R.string.cd_open_player, player.name)
    return clickable(onClickLabel = label) {
        open(BouncerScreen.PlayerDetail.createRoute(player.name, player.id.ifBlank { null }))
    }
}

private val SIDES_GAP = 10.dp
private val SIDE_INSET = 12.dp
private val PLAYER_ROW = 54.dp
private const val NO_BREAK_SPACE = '\u00A0'

package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.LARGE_FONT_SCALE
import com.tanush.bouncer.ui.components.v2.LINE_CREST
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.RowArrow
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.matchLineOf
import com.tanush.bouncer.ui.components.v2.matchStatusText
import com.tanush.bouncer.ui.components.v2.rememberMatchStartParts
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.components.v2.versusText
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.LocalDate
import java.time.ZoneId

/** Name, crest, start time, crest, name, on one centre line down the card. [name] says which match, when it tells. */
@Composable
internal fun FixtureRow(match: CricketMatch, favourites: List<String>, name: String?, modifier: Modifier) {
    val fontScale = LocalDensity.current.fontScale
    val time = rememberMatchStartParts(match)?.time
    val status = if (time == null) matchStatusText(match.currentStatus) else ""
    if (match.teams.size < 2 || fontScale > LARGE_FONT_SCALE) {
        LineRow(
            title = versusText(match),
            detail = listOfNotNull(time ?: status, name).filter { it.isNotBlank() }.joinToString(", "),
            modifier = modifier,
            trailing = { RowArrow() },
        )
        return
    }
    val (first, second) = match.teams
    val spoken = listOfNotNull(versusText(match), time, name, status.ifBlank { null }).joinToString(", ")
    Column(
        modifier = modifier.fillMaxWidth().semantics { contentDescription = spoken }.heightIn(min = FIXTURE_HEIGHT)
            .padding(horizontal = CARD_INSET, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FixtureName(first, favourites, TextAlign.End, Modifier.weight(1f))
            SeriesCrest(first, FIXTURE_CREST)
            StartTime(time, Modifier.width(TIME_WIDTH * fontScale.coerceAtLeast(1f)))
            SeriesCrest(second, FIXTURE_CREST)
            FixtureName(second, favourites, TextAlign.Start, Modifier.weight(1f))
        }
        val under = listOfNotNull(status, name).filter { it.isNotBlank() }.joinToString(", ")
        if (under.isNotEmpty()) FixtureCaption(under)
    }
}

/** When it starts, or "v" while nobody has said. */
@Composable
private fun StartTime(time: String?, modifier: Modifier) {
    val known = time != null
    Text(
        text = time ?: stringResource(R.string.series_versus_short),
        style = BouncerThemeV2.typography.numeric,
        fontWeight = if (known) FontWeight.Bold else FontWeight.Normal,
        color = if (known) BouncerThemeV2.colors.onSurface else BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
private fun FixtureName(team: CricketMatch.Team, favourites: List<String>, align: TextAlign, modifier: Modifier) {
    val followed = favourites.any { sameTeamName(it, team.name) }
    Text(
        text = teamShortName(team.name),
        style = BouncerThemeV2.typography.bodyMedium,
        fontWeight = if (followed) FontWeight.ExtraBold else FontWeight.Medium,
        color = BouncerThemeV2.colors.onSurface,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun FixtureCaption(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.labelMedium,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics {},
    )
}

/** "India beat Sri Lanka", then "by 5 wickets, 2nd T20" and the day it was. */
@Composable
internal fun ResultRow(match: CricketMatch, modifier: Modifier) {
    val line = matchLineOf(match)
    if (line == null) {
        LineRow(versusText(match), match.currentStatus, modifier, trailing = { RowArrow() })
        return
    }
    val day = remember(match.startDateMs) {
        val zone = ZoneId.systemDefault()
        match.startDateMs?.let { dayLabel(dayOf(it, zone), LocalDate.now(zone)) }
    }
    // One that never finished says its day already.
    val detail = if (match.isCompleted && day != null) "${line.detail}, $day" else line.detail
    LineRow(
        title = line.title,
        detail = detail,
        modifier = modifier,
        leading = { line.team?.let { SeriesCrest(it, LINE_CREST) } },
        trailing = { RowArrow() },
    )
}

@Composable
internal fun SeriesCrest(team: CricketMatch.Team, size: Dp) {
    TeamCrest(
        teamName = team.name,
        logoUrl = team.logoUrl,
        size = size,
        acronym = team.acronym.ifBlank { null },
        bare = true,
        modifier = Modifier.clearAndSetSemantics {},
    )
}

@Composable
private fun versusText(match: CricketMatch): String {
    val first = match.teams.getOrNull(0) ?: return match.matchTitle
    val second = match.teams.getOrNull(1) ?: return match.matchTitle
    return versusText(first, second)
}

private val FIXTURE_HEIGHT = 60.dp
private val FIXTURE_CREST = 28.dp

/** Room for "12:30 PM"; at 72 the "AM" of "10:30 AM" was dropped. */
private val TIME_WIDTH = 82.dp

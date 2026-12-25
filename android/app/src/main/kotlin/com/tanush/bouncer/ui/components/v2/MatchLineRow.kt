package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** A match said as one sentence: the crest it is about, "India beat Sri Lanka", and "by 5 wickets, 2nd T20". */
internal data class MatchLine(val title: String, val detail: String, val team: CricketMatch.Team?)

/**
 * [match] as a sentence, or null when it is on now and needs its score instead. [about] is the side the
 * reader follows, whose crest and name come first in a fixture.
 */
@Composable
internal fun matchLineOf(match: CricketMatch, about: Int = 0): MatchLine? {
    if (match.teams.size < 2 || match.isLive) return null
    return if (match.isCompleted) resultLine(match, about) else fixtureLine(match, about)
}

/** "India v Sri Lanka", or that nobody knows yet when both sides wait on other matches. */
@Composable
internal fun versusText(first: CricketMatch.Team, second: CricketMatch.Team): String =
    if (isUndecided(first.name) && isUndecided(second.name)) {
        stringResource(R.string.match_line_undecided)
    } else {
        stringResource(R.string.match_line_versus, teamShortName(first.name), teamShortName(second.name))
    }

@Composable
private fun resultLine(match: CricketMatch, about: Int): MatchLine {
    val words = remember(match) { resultWordsOf(match) }
    val winner = words?.winner
    if (winner == null) {
        val (first, second) = match.teams
        return MatchLine(
            title = stringResource(R.string.match_line_versus, teamShortName(first.name), teamShortName(second.name)),
            detail = withMatchName(match.currentStatus, match),
            team = match.teams.getOrNull(about),
        )
    }
    val title = stringResource(
        R.string.match_line_beat,
        teamShortName(match.teams[winner].name),
        teamShortName(match.teams[1 - winner].name),
    )
    val margin = words.margin?.let { stringResource(R.string.match_line_by, it) } ?: match.currentStatus
    return MatchLine(title, withMatchName(margin, match), match.teams[winner])
}

@Composable
private fun fixtureLine(match: CricketMatch, about: Int): MatchLine {
    val side = match.teams.getOrElse(about) { match.teams[0] }
    val other = match.teams.first { it !== side }
    val start = rememberMatchStartParts(match)
    return MatchLine(
        title = if (isUndecided(side.name)) {
            versusText(side, other)
        } else {
            stringResource(R.string.match_line_play, teamShortName(side.name), teamShortName(other.name))
        },
        detail = start?.let { "${it.day}, ${it.time}" } ?: matchStatusText(match.currentStatus),
        team = side,
    )
}

/** Which match of the series it was, when there is a series to be one of: "by 5 wickets, 2nd T20". */
private fun withMatchName(text: String, match: CricketMatch): String {
    val name = match.matchDesc.trim()
    return if (SERIES_MATCH.containsMatchIn(name)) "$text, $name" else text
}

/** The row for a [MatchLine]: crest, a bold sentence, what supports it, and an arrow when it opens. */
@Composable
internal fun MatchLineRow(line: MatchLine, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    LineRow(
        title = line.title,
        detail = line.detail,
        modifier = modifier,
        onClick = onClick,
        leading = {
            TeamCrest(
                teamName = line.team?.name.orEmpty(),
                logoUrl = line.team?.logoUrl,
                acronym = line.team?.acronym?.ifBlank { null },
                size = LINE_CREST,
                bare = true,
            )
        },
    )
}

/** Any two-line row of a card: something round, a bold title, a quieter line under it, an arrow. */
@Composable
internal fun LineRow(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = { if (onClick != null) RowArrow() },
) {
    val colors = BouncerThemeV2.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = BouncerThemeV2.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    style = BouncerThemeV2.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/** The arrow at the end of a row that opens something; its tip, not its box, meets the text's margin. */
@Composable
internal fun RowArrow(modifier: Modifier = Modifier) {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = BouncerThemeV2.colors.textSecondary,
        modifier = modifier.offset(x = 6.dp).size(22.dp),
    )
}

/** A crest at the start of a [LineRow]. */
internal val LINE_CREST: Dp = 34.dp
private val SERIES_MATCH =
    Regex("""^(?:\d+(?:st|nd|rd|th)\s+(?:Test|ODI|T20I?)\b|.*(?:Final|Qualifier|Eliminator))""", RegexOption.IGNORE_CASE)

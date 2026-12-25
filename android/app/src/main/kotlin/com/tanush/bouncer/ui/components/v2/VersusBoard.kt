package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlin.math.roundToInt

/**
 * The scoreboard on black: a badge either side, and between them the one number that matters, in gold.
 * While a match is on that is the score being added to; before it starts, the time. The other side's
 * score waits under its own name. The match header and Home's leading match both draw this.
 *
 * The number in the middle says nothing itself: whoever places the board speaks for it, with
 * [boardScoreSentence] or a sentence of its own.
 *
 * It is drawn inside [com.tanush.bouncer.ui.theme.v2.OnBlack], and draws no ground of its own.
 */
@Composable
internal fun VersusBoard(
    match: CricketMatch,
    situation: LiveSituation?,
    modifier: Modifier = Modifier,
    /** How each badge is shared with the same match on another screen, by team index. */
    crestModifier: @Composable (Int) -> Modifier = { Modifier },
    onTeamClick: ((CricketMatch.Team) -> Unit)? = null,
) {
    if (match.teams.size < 2) return
    val batting = remember(match, situation) { battingIndexOf(match, situation) }
    val featured = remember(match, situation) { featuredSideOf(match, situation) }
    val centre = @Composable { slot: Modifier -> BoardCentre(match, situation, featured, slot) }
    if (LocalDensity.current.fontScale > STACK_FROM_FONT_SCALE) {
        // Three columns leave a big font no room to spell a name: the score goes under the sides.
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                BoardSide(match, 0, batting, featured, crestModifier, onTeamClick)
                BoardSide(match, 1, batting, featured, crestModifier, onTeamClick)
            }
            centre(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            BoardSide(match, 0, batting, featured, crestModifier, onTeamClick)
            centre(Modifier.weight(CENTRE_SHARE).align(Alignment.CenterVertically))
            BoardSide(match, 1, batting, featured, crestModifier, onTeamClick)
        }
    }
}

@Composable
private fun RowScope.BoardSide(
    match: CricketMatch,
    index: Int,
    batting: Int?,
    featured: Int?,
    crestModifier: @Composable (Int) -> Modifier,
    onTeamClick: ((CricketMatch.Team) -> Unit)?,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val team = match.teams[index]
    val quiet = featured != null && featured != index
    Column(
        modifier = Modifier
            .weight(SIDE_SHARE)
            .then(if (onTeamClick != null) Modifier.clickable { onTeamClick(team) } else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TeamCrest(
            teamName = team.name,
            logoUrl = team.logoUrl,
            size = BADGE,
            acronym = team.acronym.ifBlank { null },
            plated = true,
            modifier = crestModifier(index),
        )
        Text(
            text = teamShortName(team.name).ifBlank { team.acronym },
            style = typography.bodySmall,
            fontWeight = if (quiet) FontWeight.Normal else FontWeight.ExtraBold,
            color = if (quiet) colors.textSecondary else colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        when {
            batting == index -> SideNote(stringResource(R.string.board_batting))
            featured == index -> Unit
            team.score.isNotBlank() -> SideScore(team, isTestMatch(match))
            batting != null -> SideNote(stringResource(R.string.board_bowling))
        }
    }
}

@Composable
private fun SideNote(text: String) {
    Text(text, style = BouncerThemeV2.typography.bodySmall, color = BouncerThemeV2.colors.textSecondary, maxLines = 1)
}

/** What a side that is not batting has made, under its name. */
@Composable
private fun SideScore(team: CricketMatch.Team, isTest: Boolean) {
    Text(
        text = scoreText(team.score).replace("&", "and"),
        style = BouncerThemeV2.typography.numeric,
        fontWeight = FontWeight.ExtraBold,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier.scoreSemantics(teamScoreSentence(team, isTest).orEmpty(), live = false),
    )
    if (!isTest) OversNote(team)
}

/** "18.3 overs" under a side's total. Silent: the score above already says it. */
@Composable
internal fun OversNote(team: CricketMatch.Team) {
    val overs = heroOvers(team) ?: return
    Text(
        text = stringResource(R.string.hero_overs, overs),
        style = BouncerThemeV2.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = BouncerThemeV2.colors.textSecondary,
        maxLines = 1,
        modifier = Modifier.clearAndSetSemantics { },
    )
}

@Composable
private fun BoardCentre(match: CricketMatch, situation: LiveSituation?, featured: Int?, modifier: Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            featured != null && match.teams[featured].score.isNotBlank() -> BoardScore(match, situation, featured)
            else -> BoardStart(match)
        }
    }
}

@Composable
private fun BoardScore(match: CricketMatch, situation: LiveSituation?, side: Int) {
    val team = match.teams[side]
    val isTest = isTestMatch(match, situation)
    val innings = splitInningsScore(team.score)
    val current = innings.lastOrNull() ?: return
    AnimatedScoreText(
        text = scoreText(if (isTest) inningsText(current) else team.score),
        style = BouncerThemeV2.typography.scoreHero,
        color = BouncerThemeV2.colors.gold,
        describedByParent = true,
        // Said by the board's parent, see [boardScoreSentence].
        modifier = Modifier.clearAndSetSemantics { }.shrinkToFit(),
    )
    val overs = heroOvers(team) ?: return
    val cut = remember(match, situation) { reducedOversOf(match, situation) }
    val before = innings.dropLast(1).takeIf { isTest && it.isNotEmpty() }?.joinToString(" and ", transform = ::inningsText)
    Text(
        text = when {
            cut != null -> stringResource(R.string.board_overs_of, overs, cut)
            else -> stringResource(R.string.hero_overs, overs)
        },
        style = BouncerThemeV2.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
        color = BouncerThemeV2.colors.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics { },
    )
    if (before != null) SideNote(stringResource(R.string.board_first_time, before))
}

/** "4:15 PM" over "Sunday", or how long there is to go once it is today. Nothing at a break. */
@Composable
private fun BoardStart(match: CricketMatch) {
    val start = rememberMatchStartParts(match) ?: return
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    val clock = start.time.split(' ')
    Text(
        text = buildAnnotatedString {
            append(clock.first())
            if (clock.size > 1) withStyle(SpanStyle(fontSize = 20.sp, letterSpacing = 0.sp)) { append(" " + clock[1].uppercase()) }
        },
        style = typography.scoreHero.copy(fontSize = 44.sp, lineHeight = 50.sp),
        color = colors.gold,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.shrinkToFit(),
    )
    val startMs = match.startDateMs
    if (startMs != null && startLabelOf(startMs, System.currentTimeMillis()) != StartLabel.Absolute) {
        MatchStartLabel(startMs, typography.bodyMedium, colors.onSurface)
    } else {
        Text(start.day, style = typography.bodyMedium, color = colors.onSurface)
    }
}

internal fun inningsText(innings: InningsScore): String = buildString {
    append(innings.runs)
    innings.wickets?.let { append('/').append(it) }
    if (innings.declared) append('d')
}

/** Draws the content smaller, still centred, when it is wider than its room: "512/8d" at the largest font. */
internal fun Modifier.shrinkToFit(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val room = constraints.maxWidth
    if (!constraints.hasBoundedWidth || placeable.width <= room) {
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val scale = room / placeable.width.toFloat()
    val height = (placeable.height * scale).roundToInt()
    layout(room, height) {
        placeable.placeWithLayer((room - placeable.width) / 2, (height - placeable.height) / 2) {
            scaleX = scale
            scaleY = scale
        }
    }
}

private val BADGE = 54.dp
private const val SIDE_SHARE = 1f
private const val CENTRE_SHARE = 1.5f
private const val STACK_FROM_FONT_SCALE = 1.35f

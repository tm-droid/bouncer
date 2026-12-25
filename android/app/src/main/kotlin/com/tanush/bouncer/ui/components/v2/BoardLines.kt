package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The sentence under the board, and the chance and target under that. Centred, and either may be missing. */
@Composable
internal fun BoardLines(match: CricketMatch, situation: LiveSituation?, modifier: Modifier = Modifier) {
    // Over: the result says it. Not started: the board already shows when, unless the line says why not.
    if (match.isCompleted || rememberMatchStartParts(match) != null) return
    val line = remember(match, situation) { boardLineOf(match, situation) }
    val under = boardUnderLine(match, situation, line)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (line != null) BoardSentence(line)
        if (under.isNotEmpty()) {
            Text(
                text = under,
                style = BouncerThemeV2.typography.bodySmall,
                color = BouncerThemeV2.colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Cricbuzz's own words are a sentence, in text size; a figure the board worked out is large. */
@Composable
private fun BoardSentence(line: BoardLine) {
    val body = BouncerThemeV2.typography.bodyMedium
    val stopped = line is BoardLine.Status && line.stopped
    Text(
        text = boldNumbers(boardLineText(line)),
        style = if (line is BoardLine.Status) body else body.copy(fontSize = 21.sp, lineHeight = 27.sp),
        color = if (stopped) BouncerThemeV2.colors.delayed else BouncerThemeV2.colors.onSurface,
        textAlign = TextAlign.Center,
    )
}

/** "**80% to win**, revised target 131". */
@Composable
private fun boardUnderLine(match: CricketMatch, situation: LiveSituation?, line: BoardLine?): AnnotatedString {
    val chance = remember(match, situation) { boardChanceOf(match, situation) }
    val target = remember(match, situation) { boardTargetOf(match, situation) }
    val batting = remember(match, situation) { battingIndexOf(match, situation) }
    val percent = chance?.let { chanceText(match, it, named = batting == null) }
    // A line in Cricbuzz's own words names the day itself.
    val day = if (line is BoardLine.Status || !isTestMatch(match, situation)) null else testDayText(match)
    val rest = listOfNotNull(
        day,
        chance?.drawPercent?.let { stringResource(R.string.board_chance_draw, it) },
        target?.let { targetText(it) },
    )
    val ink = BouncerThemeV2.colors.onSurface
    return buildAnnotatedString {
        percent?.let { withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append(it) } }
        rest.forEach {
            if (length > 0) append(", ")
            append(it)
        }
    }
}

@Composable
private fun targetText(target: BoardTarget): String =
    stringResource(if (target.revised) R.string.board_target_revised else R.string.board_target, target.runs)

/** With nobody in, the line has to say whose chance it is. */
@Composable
private fun chanceText(match: CricketMatch, chance: BoardChance, named: Boolean): String =
    if (named) {
        stringResource(R.string.board_chance_named, teamShortName(match.teams[chance.side].name), chance.percent)
    } else {
        stringResource(R.string.board_chance, chance.percent)
    }

/** "Day 2", or "Day 2, stumps" when play has stopped for one. */
@Composable
private fun testDayText(match: CricketMatch): String? {
    val day = testDayFor(match) ?: return null
    val stopped = when (day.session) {
        HeroSession.Stumps -> R.string.board_day_stumps
        HeroSession.Lunch -> R.string.board_day_lunch
        HeroSession.Tea -> R.string.board_day_tea
        HeroSession.Drinks -> R.string.board_day_drinks
        HeroSession.Other, null -> R.string.board_day
    }
    return stringResource(stopped, day.day)
}

@Composable
internal fun boardLineText(line: BoardLine): String = when (line) {
    is BoardLine.NeedFrom -> pluralStringResource(R.plurals.board_need_from, line.balls, line.runs, line.balls)
    is BoardLine.NeedToWin -> stringResource(R.string.board_need_to_win, line.runs)
    is BoardLine.Lead -> stringResource(R.string.board_lead, line.runs)
    is BoardLine.Trail -> stringResource(R.string.board_trail, line.runs)
    is BoardLine.HeadingFor -> stringResource(R.string.board_heading_for, line.runs)
    is BoardLine.Status -> matchStatusText(line.text)
}

/** The numbers in a sentence are what is read first. */
internal fun boldNumbers(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    NUMBER.findAll(text).forEach {
        addStyle(SpanStyle(fontWeight = FontWeight.ExtraBold), it.range.first, it.range.last + 1)
    }
}

private val NUMBER = Regex("""\d[\d,./]*""")

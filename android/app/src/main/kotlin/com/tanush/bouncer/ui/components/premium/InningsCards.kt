package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.Innings
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.screens.matchdetail.v2.fullNameOf
import com.tanush.bouncer.ui.screens.matchdetail.v2.topPerformers
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.displayOvers

// The innings a reader is not looking at, folded to its side, its total and who did best.

/** The whole card opens it. */
@Composable
internal fun FoldedInningsCard(sheet: InningsSheet, onOpen: () -> Unit) {
    Column(
        Modifier
            .cardPart(first = true, last = true)
            .clickable(onClickLabel = stringResource(R.string.scorecard_open_innings), role = Role.Button, onClick = onOpen),
    ) {
        InningsHeading(sheet, detail = inningsNumberText(sheet.side.number), isOpen = false)
        BestOfInnings(sheet.innings)
    }
}

/** The heading of an innings that is open; a tap folds it away again where there is another to read. */
@Composable
internal fun OpenInningsHeading(sheet: InningsSheet, onFold: () -> Unit) {
    val overs = displayOvers(plainOvers(sheet.innings.overs)).takeIf { it.isNotBlank() }
    val detail = listOfNotNull(
        inningsNumberText(sheet.side.number),
        overs?.let { stringResource(R.string.hero_overs, it) },
        runRateText(sheet.innings),
    ).joinToString(", ")
    val fold = if (sheet.folds) {
        Modifier.clickable(onClickLabel = stringResource(R.string.scorecard_fold_innings), role = Role.Button, onClick = onFold)
    } else {
        Modifier.semantics(mergeDescendants = true) { }
    }
    InningsHeading(sheet, detail, isOpen = true, modifier = fold)
}

@Composable
private fun InningsHeading(sheet: InningsSheet, detail: String?, isOpen: Boolean, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val team = sheet.side.team
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamCrest(
            teamName = team?.name ?: sheet.side.name,
            logoUrl = team?.logoUrl,
            acronym = team?.acronym?.ifBlank { null },
            size = 30.dp,
            bare = true,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = sheet.side.name,
                style = typography.titleSmall,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!detail.isNullOrBlank()) Text(detail, style = typography.bodySmall, color = colors.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Text(totalScore(sheet.innings), style = typography.scoreRow, color = colors.onSurface, maxLines = 1)
        if (sheet.folds) {
            Icon(
                imageVector = if (isOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.padding(start = 6.dp).offset(x = 4.dp).size(22.dp),
            )
        }
    }
}

/** "Shai Hope 74 (45)" at one end and "Tim Hennig 3-23" at the other, two of each. */
@Composable
private fun BestOfInnings(innings: Innings) {
    val lines = remember(innings) { bestOfInnings(innings) }
    if (lines.isEmpty()) return
    val style = BouncerThemeV2.typography.bodySmall
    val ink = BouncerThemeV2.colors.textSecondary
    lines.forEach { (batter, bowler) ->
        Row(Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 2.dp)) {
            Text(batter, style = style, color = ink, modifier = Modifier.weight(1f))
            Text(bowler, style = style, color = ink, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(12.dp))
}

/** The best of an innings, line by line: a batter with a bowler, either of them blank when there is no more. */
internal fun bestOfInnings(innings: Innings): List<Pair<String, String>> {
    val (batters, bowlers) = topPerformers(innings)
    return List(maxOf(batters.size, bowlers.size)) { line ->
        val bowler = bowlers.getOrNull(line)
        batters.getOrNull(line)?.let(::batterText).orEmpty() to
            bowler?.let { "${fullNameOf(it.name)} ${it.wickets}-${it.runs}" }.orEmpty()
    }
}

private fun batterText(batter: BatsmanStats): String {
    val star = if (batter.isNotOut) "*" else ""
    val balls = batter.balls.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
    return "${fullNameOf(batter.name)} ${batter.runs}$star$balls"
}

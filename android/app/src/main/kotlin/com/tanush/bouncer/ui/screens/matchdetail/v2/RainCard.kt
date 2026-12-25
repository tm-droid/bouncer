package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.analysis.CricketConstants
import com.tanush.bouncer.data.remote.LiveSituation
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.boardTargetOf
import com.tanush.bouncer.ui.components.v2.featuredSideOf
import com.tanush.bouncer.ui.components.v2.reducedOversOf
import com.tanush.bouncer.ui.components.v2.splitInningsScore
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** A figure that play lost has changed: [was] at the start, [now] since. */
@Immutable
internal data class Changed(val was: Int, val now: Int)

/** What a shortened match is now. Either half is null when it stands as it was. */
@Immutable
internal data class ShortenedMatch(val overs: Changed?, val target: Changed?)

/** Null when nothing was cut, or the server's figures do not say so. */
internal fun shortenedMatchOf(match: CricketMatch, situation: LiveSituation?): ShortenedMatch? {
    val format = CricketConstants.formatFromMatchType(match.matchType, match.matchTitle)
    val full = CricketConstants.inningsBalls(format)?.div(CricketConstants.BALLS_PER_OVER)
    val now = reducedOversOf(match, situation)
    val overs = if (full != null && now != null) Changed(full, now) else null
    val target = revisedTargetOf(match, situation)
    return if (overs == null && target == null) null else ShortenedMatch(overs, target)
}

private fun revisedTargetOf(match: CricketMatch, situation: LiveSituation?): Changed? {
    val target = boardTargetOf(match, situation)?.takeIf { it.revised } ?: return null
    val batting = featuredSideOf(match, situation) ?: return null
    val made = splitInningsScore(match.teams[1 - batting].score).lastOrNull()?.runs ?: return null
    return Changed(was = made + 1, now = target.runs)
}

@StringRes
private fun titleOf(cut: ShortenedMatch): Int = when {
    cut.target == null -> R.string.info_shorter_match
    cut.overs == null -> R.string.info_new_target
    else -> R.string.info_shorter_chase
}

/** The one thing about a shortened match a reader has to know before any of its figures make sense. */
@Composable
internal fun ShortenedMatchCard(cut: ShortenedMatch) {
    BouncerCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(titleOf(cut)),
                style = BouncerThemeV2.typography.headlineMedium,
                color = BouncerThemeV2.colors.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                cut.overs?.let { ChangedFigure(stringResource(R.string.info_overs), it, Modifier.weight(1f)) }
                cut.target?.let { ChangedFigure(stringResource(R.string.info_target), it, Modifier.weight(1f)) }
            }
        }
    }
}

/** The old figure struck out beside the one that replaced it. */
@Composable
private fun ChangedFigure(label: String, figure: Changed, modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spoken = "$label, " + stringResource(R.string.info_was, figure.now, figure.was)
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Text(label, style = typography.bodySmall, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = figure.was.toString(),
                style = typography.numeric,
                color = colors.textSecondary,
                textDecoration = TextDecoration.LineThrough,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = figure.now.toString(),
                style = typography.scoreLarge,
                color = colors.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
        }
    }
}

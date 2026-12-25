package com.tanush.bouncer.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.models.RecentInnings
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.RunsAndBalls
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The last few innings, newest on top: who against, what was made, and a bar as long as the runs. */
internal fun LazyListScope.playerRecentFormItems(innings: List<RecentInnings>) {
    if (innings.isEmpty()) return
    sectionCard(key = "form") {
        val names = remember { namesByCode(TeamAcronymManager.allTeams()) }
        val best = innings.maxOf { it.runs }
        CardTitle(lastInningsTitle(innings.size))
        Column(Modifier.padding(start = CARD_INSET, end = CARD_INSET, bottom = CARD_INSET)) {
            innings.forEachIndexed { index, one ->
                InningsRow(
                    innings = one,
                    opponent = teamShortName(opponentName(one.opponent, names)),
                    share = inningsShare(one.runs, best),
                    modifier = if (index == 0) Modifier else Modifier.padding(top = 13.dp),
                )
            }
        }
    }
}

/** "Last four innings". */
@Composable
private fun lastInningsTitle(count: Int): String =
    stringArrayResource(R.array.people_last_innings).getOrNull(count - 1) ?: stringResource(R.string.people_last_innings_many, count)

/** The bar's share of the row: the best innings fills it, and a small one is still there to be seen. */
internal fun inningsShare(runs: Int, best: Int): Float =
    if (best <= 0) LEAST_SHARE else (runs / best.toFloat()).coerceIn(LEAST_SHARE, 1f)

@Composable
private fun InningsRow(innings: RecentInnings, opponent: String, share: Float, modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val occasion = listOf(innings.format, innings.date).filter { it.isNotBlank() }.joinToString(", ")
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = buildAnnotatedString {
                    append(opponent)
                    if (occasion.isNotEmpty()) {
                        if (opponent.isNotEmpty()) append("  ")
                        withStyle(SpanStyle(color = colors.textSecondary, fontSize = typography.bodySmall.fontSize)) { append(occasion) }
                    }
                },
                style = typography.bodyMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            RunsAndBalls(
                runs = innings.runs.toString(),
                balls = innings.balls.takeIf { it > 0 }?.toString(),
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .fillMaxWidth(share)
                .height(9.dp)
                .background(if (innings.runs > 0) colors.gold else colors.hairline, RoundedCornerShape(5.dp)),
        )
    }
}

private const val LEAST_SHARE = 0.03f

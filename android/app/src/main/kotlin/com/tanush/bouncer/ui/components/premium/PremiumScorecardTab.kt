package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.Scorecard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardRow
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.cardPart

/**
 * The full scorecard: the latest innings laid out, and every other as a folded card under it that opens
 * where it is. An innings is one list in batting order, then who bowled, then the wickets and the stands.
 */
@Composable
internal fun PremiumScorecardTab(scorecard: Scorecard, play: ScorecardPlay, modifier: Modifier = Modifier) {
    val sheets = remember(scorecard, play) { inningsSheetsOf(scorecard, play) }
    // Keyed on the count, so a new innings starting brings the reader to it. Saveable, so a swipe to
    // another tab and back does not reset it.
    var open by rememberSaveable(sheets.size) { mutableStateOf(listOf(sheets.lastIndex)) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = CARD_GAP, bottom = LIST_END),
    ) {
        sheets.forEach { sheet ->
            if (sheet.folds && sheet.index !in open) {
                item(key = "folded_${sheet.index}", contentType = "folded") {
                    FoldedInningsCard(sheet, onOpen = { open = open + sheet.index })
                }
            } else {
                battingItems(sheet, onFold = { open = open - sheet.index })
                bowlingItems(sheet)
                wicketItems(sheet)
                partnershipItems(sheet)
            }
        }
    }
}

// Keyed by place, never by name: a card can repeat a name, and a side's batter bowls in the next innings of
// the same list. A duplicate key is a hard crash, not a rendering glitch.

private fun LazyListScope.battingItems(sheet: InningsSheet, onFold: () -> Unit) {
    val lines = sheet.battingLines
    lines.forEachIndexed { index, line ->
        item(key = "bat_${sheet.index}_$index", contentType = line::class) {
            CardRow(first = index == 0, last = index == lines.lastIndex) {
                when (line) {
                    BattingLine.Heading -> OpenInningsHeading(sheet, onFold)
                    is BattingLine.Batter -> BattingRow(sheet.innings.batsmen[line.index], onStrike = line.index == sheet.striker)
                    BattingLine.Extras -> ExtrasRow(sheet.innings.extras)
                    BattingLine.Total -> TotalRow(sheet.innings)
                    BattingLine.StillToBat -> StillToBatRow(sheet.stillToBat, battingNow = sheet.isPlaying)
                }
            }
        }
    }
}

private fun LazyListScope.bowlingItems(sheet: InningsSheet) {
    val bowlers = sheet.innings.bowlers
    bowlers.forEachIndexed { index, bowler ->
        item(key = "bowl_${sheet.index}_$index", contentType = "bowler") {
            CardRow(first = index == 0, last = index == bowlers.lastIndex) {
                BowlingRow(bowler, isOn = index == sheet.bowler)
            }
        }
    }
}

private fun LazyListScope.wicketItems(sheet: InningsSheet) {
    if (sheet.wickets.isEmpty()) return
    item(key = "wickets_${sheet.index}", contentType = "card_title") {
        CardTitle(stringResource(R.string.scorecard_wickets), Modifier.cardPart(first = true, last = false))
    }
    sheet.wickets.forEachIndexed { index, wicket ->
        item(key = "wicket_${sheet.index}_$index", contentType = "wicket") {
            CardRow(first = false, last = index == sheet.wickets.lastIndex) { WicketRow(wicket) }
        }
    }
}

private fun LazyListScope.partnershipItems(sheet: InningsSheet) {
    val stands = partnershipEntriesOf(sheet.innings.partnerships)
    if (stands.isEmpty()) return
    item(key = "stands_${sheet.index}", contentType = "partnerships") {
        PartnershipBreakdownCard(stands, Modifier.cardPart(first = true, last = true))
    }
}

/** Room to scroll the last row clear of the system's gesture area. */
private val LIST_END = 40.dp

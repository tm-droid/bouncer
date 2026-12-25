package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.ArchivedInfo
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchContext
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.StatRowV2
import com.tanush.bouncer.ui.components.v2.TitledCard

/** Where, which, when, the toss: the card needs no title, since every row says what it is. */
internal fun LazyListScope.infoDetailsItems(match: CricketMatch, preview: String = "") {
    val rows = infoDetailRows(match, preview)
    if (rows.isEmpty()) return
    item(key = "info_card") {
        BouncerCard(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { i, row ->
                StatRowV2(
                    label = stringResource(row.label),
                    value = row.phrase?.let { stringResource(it, row.value) } ?: row.value,
                    showDivider = i < rows.lastIndex,
                )
            }
        }
    }
}

/**
 * The umpires from the match listing, then Cricinfo's officials where it covers the match. The
 * on-field pair comes from Cricinfo only when the listing carried none, so no name is listed twice.
 */
internal fun LazyListScope.infoOfficialsItems(match: CricketMatch, officials: MatchContext.Officials?, archived: ArchivedInfo?) {
    val listed = listedUmpiresRow(match)
    val rows = listOfNotNull(listed) +
        officials?.let { officialRows(it, showUmpires = listed == null) }.orEmpty() +
        archived?.let(::archivedOfficialRows).orEmpty()
    if (rows.isEmpty()) return
    item(key = "officials_card") {
        TitledCard(stringResource(R.string.match_info_officials)) {
            rows.forEachIndexed { i, (label, value) ->
                StatRowV2(label = stringResource(label), value = value, showDivider = i < rows.lastIndex)
            }
        }
    }
}

package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.H2HPair
import com.tanush.bouncer.ui.components.HeadToHeadCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.HistoryCoverageNotice

internal fun LazyListScope.headToHeadItems(pair: H2HPair) {
    item(key = "head_to_head") {
        HeadToHeadCard(pair, Modifier.padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP))
    }
    if (pair.fromArchive) {
        item(key = "head_to_head_source") {
            HistoryCoverageNotice(
                stringResource(R.string.history_records_from_archive),
                Modifier.padding(horizontal = NOTICE_INDENT),
            )
        }
    }
}

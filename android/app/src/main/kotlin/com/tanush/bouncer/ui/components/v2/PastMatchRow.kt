package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tanush.bouncer.R
import com.tanush.bouncer.data.history.PastMatchRow
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A finished match from Cricsheet or the archive, said as any other result: "India beat Australia" over
 * how, when and in what.
 */
@Composable
fun PastMatchRow(
    row: PastMatchRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** The hairline under the row; off where the card draws its own. */
    showDivider: Boolean = true,
) {
    val match = remember(row) { row.toCricketMatch() }
    val words = remember(match) { resultWordsOf(match) }
    val winner = words?.winner
    val first = winner ?: 0
    val sides = listOf(row.team1, row.team2)
    // A line that names a winner has already been said by the title.
    val how = if (winner == null) match.currentStatus else words.margin?.let { stringResource(R.string.match_line_by, it) }
    val rest = remember(row) {
        listOf(row.date?.format(DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault())), row.format, row.event)
    }
    Column(modifier.fillMaxWidth()) {
        LineRow(
            title = stringResource(
                if (winner == null) R.string.match_line_versus else R.string.match_line_beat,
                teamShortName(sides[first]),
                teamShortName(sides[1 - first]),
            ),
            detail = (listOf(how) + rest).filterNot { it.isNullOrBlank() }.joinToString(", "),
            onClick = onClick,
            leading = {
                TeamCrest(sides[first], Modifier.clearAndSetSemantics { }, size = LINE_CREST, bare = true)
            },
        )
        if (showDivider) CardHairline()
    }
}

private const val DATE_PATTERN = "d MMM yyyy"

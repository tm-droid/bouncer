package com.tanush.bouncer.ui.screens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.components.v2.CARD_INSET

private val COL_RANK = 16.dp
private val COL_PLAYED = 22.dp
private val COL_RESULT = 22.dp
private val COL_NO_RESULT = 30.dp
private val COL_POINTS = 34.dp
private val COL_NRR = 50.dp
private val FORM_CELL = 20.dp
internal val STANDINGS_CREST = 28.dp
internal val STANDINGS_CREST_GAP = 8.dp

/** The narrowest a name is still a name ("Renegades" in one piece); under this the side's code says more. */
private val NAME_MIN = 88.dp

/** What a name keeps when the form takes a column: most sides then stay on one line. */
private val NAME_BESIDE_FORM = 104.dp

/** Room for a code: four or five letters. */
private val CODE_MIN = 44.dp

/** Where the last few results are written: a column of their own when the names leave room for one. */
internal enum class FormPlace { None, Column, UnderName }

/**
 * How the table fits the width it has. Every row and the header take the same one, which is what
 * keeps the columns lined up.
 *
 * @param scale the font scale the figure columns are widened by; fixed at 1.0 they clipped "+0.41" as
 *   soon as the text was enlarged.
 * @param useCode the team column shows codes, for the whole table rather than row by row.
 * @param scrolls rank and team stay put and the figures scroll sideways together, as the series
 *   stats table does, because not even the codes fit beside them. Points then come first, so the
 *   figure a table is read for is in view without a swipe.
 * @param noResults some side has a tie or a match with no result, so they get a column.
 */
@Immutable
internal data class StandingsLayout(
    val scale: Float,
    val form: FormPlace,
    val useCode: Boolean,
    val scrolls: Boolean,
    val noResults: Boolean,
) {
    val rank: Dp get() = COL_RANK * scale
    val played: Dp get() = COL_PLAYED * scale
    val result: Dp get() = COL_RESULT * scale
    val noResult: Dp get() = COL_NO_RESULT * scale
    val points: Dp get() = COL_POINTS * scale
    val nrr: Dp get() = COL_NRR * scale
    val formCell: Dp get() = FORM_CELL * scale

    /** Crest and code, the fixed team column when the figures scroll. */
    val fixedTeam: Dp get() = STANDINGS_CREST + STANDINGS_CREST_GAP + CODE_MIN * scale
}

/** The [StandingsLayout] for a table [tableWidth] wide, the card's inset included. */
internal fun standingsLayout(tableWidth: Dp, fontScale: Float, hasForm: Boolean, noResults: Boolean = false): StandingsLayout {
    val scale = fontScale.coerceAtLeast(1f)
    val figures = COL_PLAYED + COL_RESULT * 2 + (if (noResults) COL_NO_RESULT else 0.dp) + COL_POINTS + COL_NRR
    val name = tableWidth - CARD_INSET * 2 - STANDINGS_CREST - STANDINGS_CREST_GAP - (COL_RANK + figures) * scale
    val besideForm = name - FORM_CELL * STANDINGS_FORM * scale
    return StandingsLayout(
        scale = scale,
        form = when {
            !hasForm -> FormPlace.None
            besideForm >= NAME_BESIDE_FORM * scale -> FormPlace.Column
            else -> FormPlace.UnderName
        },
        useCode = name < NAME_MIN * scale,
        scrolls = name < CODE_MIN * scale,
        noResults = noResults,
    )
}

/** How many of the last results a row shows. */
internal const val STANDINGS_FORM = 3

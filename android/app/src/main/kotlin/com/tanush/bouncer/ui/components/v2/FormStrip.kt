package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.screens.FormResult
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Recent results as plain letters, newest first: a green W, and every other letter in the quiet ink. Only a
 * win is coloured, so a run of them is seen at once and a bad month is not a row of red.
 *
 * [cell] is the least width of a letter, so that strips above one another line up.
 */
@Composable
fun FormStrip(results: List<FormResult>, modifier: Modifier = Modifier, cell: Dp = 14.dp) {
    val colors = BouncerThemeV2.colors
    val style = BouncerThemeV2.typography.titleSmall
    val spoken = results.map { stringResource(it.spokenRes) }.joinToString(", ")
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(LETTER_GAP),
    ) {
        results.forEach { result ->
            val won = result == FormResult.WON
            Text(
                text = result.letter,
                style = style,
                fontWeight = if (won) FontWeight.ExtraBold else FontWeight.Normal,
                color = if (won) colors.win else colors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.widthIn(min = textSizedWidth(cell, style.fontSize)),
            )
        }
    }
}

private val FormResult.spokenRes: Int
    get() = when (this) {
        FormResult.WON -> R.string.form_won
        FormResult.LOST -> R.string.form_lost
        FormResult.DRAWN -> R.string.form_drawn
        FormResult.TIED -> R.string.form_tied
        FormResult.NO_RESULT -> R.string.form_no_result
    }

private val LETTER_GAP = 8.dp

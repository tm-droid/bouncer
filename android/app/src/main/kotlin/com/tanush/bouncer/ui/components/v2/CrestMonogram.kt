package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.tanush.bouncer.managers.TeamAcronymManager
import com.tanush.bouncer.ui.theme.TeamColorRegistry
import com.tanush.bouncer.ui.theme.ensureContrast
import com.tanush.bouncer.ui.theme.rememberTeamInk
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

// What stands in for a crest or a photo that is missing or still loading: a code on a soft disc.

internal class MonogramPlate(val fill: Color, val ink: Color)

@Composable
internal fun rememberMonogramPlate(teamName: String): MonogramPlate {
    val colors = BouncerThemeV2.colors
    if (!TeamColorRegistry.isKnown(teamName)) return MonogramPlate(colors.surfaceVariant, colors.textSecondary)
    val ink = rememberTeamInk(teamName)
    return remember(ink, colors) {
        val fill = ink.copy(alpha = MONOGRAM_TINT).compositeOver(colors.surface)
        MonogramPlate(fill, ink.ensureContrast(fill, MONOGRAM_CONTRAST))
    }
}

internal fun acronymOf(teamName: String): String? =
    teamName.takeIf { it.isNotBlank() }?.let(TeamAcronymManager::getAcronym)

@Composable
internal fun Monogram(text: String, size: Dp, color: Color) {
    val typography = BouncerThemeV2.typography
    // Scaled with the plate: a fixed label size overflows a 20dp crest and is lost in a 72dp one.
    val fontSize = (size.value * if (text.length > 2) MONOGRAM_SCALE_WIDE else MONOGRAM_SCALE).sp
    Text(
        text = text,
        style = typography.labelMedium.copy(fontSize = fontSize, lineHeight = fontSize),
        fontWeight = FontWeight.Bold,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
}

/** Up to three characters of the team's code; the name's first letter when there is no code. */
internal fun crestMonogram(acronym: String?, teamName: String): String {
    if (isUndecided(teamName)) return "?"
    val code = acronym?.filter { it.isLetterOrDigit() }?.take(MAX_CREST_CHARS)?.uppercase().orEmpty()
    return code.ifEmpty { teamName.trim().take(1).uppercase() }
}

private const val MAX_CREST_CHARS = 3
private const val MONOGRAM_SCALE = 0.4f
private const val MONOGRAM_SCALE_WIDE = 0.34f
private const val MONOGRAM_TINT = 0.15f
private const val MONOGRAM_CONTRAST = 4.5f

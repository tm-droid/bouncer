package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.Ink
import com.tanush.bouncer.ui.theme.v2.White
import com.tanush.bouncer.utils.HapticsPreference

/** What a settings row has at its end. */
sealed class SettingsTrailing {
    data class Toggle(val checked: Boolean) : SettingsTrailing()
    data object Navigation : SettingsTrailing()
    data class Value(val text: String) : SettingsTrailing()

    /** The word for what a tap on the row does, "Turn on". */
    data class Action(val text: String) : SettingsTrailing()
}

/**
 * A row of a settings card: the title, a second line only where the title is not enough, and the control at
 * the end. The card is the parent's.
 *
 * @param strong the setting the rows under it depend on, in bold.
 * @param enabled false greys the row and stops it acting: something above it has switched it off.
 */
@Composable
fun SettingsItemV2(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: SettingsTrailing? = null,
    strong: Boolean = false,
    enabled: Boolean = true,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Column {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .rowAction(trailing, enabled, onClick)
                .heightIn(min = ROW_HEIGHT)
                .padding(horizontal = CARD_INSET, vertical = 11.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsWords(title, subtitle, strong, Modifier.weight(1f))
            // A value takes half the row, so its end meets the card's margin; every other control keeps its own size.
            if (trailing != null) {
                TrailingControl(trailing, if (trailing is SettingsTrailing.Value) Modifier.weight(1f) else Modifier)
            }
        }
        if (showDivider) CardHairline()
    }
}

@Composable
private fun SettingsWords(title: String, subtitle: String?, strong: Boolean, modifier: Modifier) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    Column(modifier) {
        Text(title, style = typography.bodyMedium, fontWeight = if (strong) FontWeight.ExtraBold else null, color = colors.onSurface)
        if (subtitle != null) Text(subtitle, style = typography.bodySmall, color = colors.textSecondary)
    }
}

/**
 * The whole row acts. A toggle row is one switch, not a button with a second switch inside it: the row
 * carries the on/off state and the control at its end is drawing only.
 */
@Composable
private fun Modifier.rowAction(trailing: SettingsTrailing?, enabled: Boolean, onClick: (() -> Unit)?): Modifier {
    val haptic = LocalHapticFeedback.current
    val hapticEnabled = HapticsPreference.enabled
    if (onClick == null) return this
    val act = {
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onClick()
    }
    return when (trailing) {
        is SettingsTrailing.Toggle ->
            toggleable(value = trailing.checked, enabled = enabled, role = Role.Switch, onValueChange = { act() })
        else -> clickable(enabled = enabled, role = Role.Button, onClick = act)
    }
}

@Composable
private fun TrailingControl(trailing: SettingsTrailing, modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    when (trailing) {
        is SettingsTrailing.Toggle -> Switch(
            checked = trailing.checked,
            onCheckedChange = null,
            modifier = modifier,
            colors = bouncerSwitchColors(),
        )
        is SettingsTrailing.Navigation -> RowArrow(modifier)
        is SettingsTrailing.Value -> Text(
            text = trailing.text,
            style = typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            modifier = modifier,
        )
        is SettingsTrailing.Action ->
            Text(trailing.text, style = typography.labelLarge, color = colors.primaryText, modifier = modifier)
    }
}

/** Gold with a dark thumb when on; a grey that can be seen on a card when off. */
@Composable
internal fun bouncerSwitchColors(): SwitchColors {
    val colors = BouncerThemeV2.colors
    return SwitchDefaults.colors(
        checkedThumbColor = Ink,
        checkedTrackColor = colors.gold,
        checkedBorderColor = colors.gold,
        uncheckedThumbColor = White,
        uncheckedTrackColor = colors.track,
        uncheckedBorderColor = colors.track,
    )
}

private val ROW_HEIGHT = 52.dp
private const val DISABLED_ALPHA = 0.45f

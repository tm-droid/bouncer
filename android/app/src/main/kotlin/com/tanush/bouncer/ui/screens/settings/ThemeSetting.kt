package com.tanush.bouncer.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.LARGE_FONT_SCALE
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.ThemeModeV2

/** Light, dark or the phone's own, side by side. At a large font the three go under the word instead. */
@Composable
internal fun ThemeItem(mode: ThemeModeV2, onChange: (ThemeModeV2) -> Unit) {
    val stacked = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    val inset = Modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 4.dp)
    if (stacked) {
        Column(inset) {
            ThemeLabel(Modifier.padding(top = 8.dp))
            ThemeSwitch(mode, onChange)
        }
    } else {
        Row(inset, verticalAlignment = Alignment.CenterVertically) {
            ThemeLabel(Modifier.weight(1f))
            ThemeSwitch(mode, onChange)
        }
    }
    CardHairline()
}

@Composable
private fun ThemeLabel(modifier: Modifier) {
    Text(
        text = stringResource(R.string.more_theme),
        style = BouncerThemeV2.typography.bodyMedium,
        color = BouncerThemeV2.colors.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun ThemeSwitch(mode: ThemeModeV2, onChange: (ThemeModeV2) -> Unit) {
    Box {
        // Drawn shorter than the options are to touch.
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = 5.dp)
                .background(BouncerThemeV2.colors.surfaceVariant, RoundedCornerShape(14.dp)),
        )
        Row(Modifier.padding(horizontal = 3.dp).selectableGroup()) {
            ThemeModeV2.entries.forEach { option -> ThemeOption(option, option == mode) { onChange(option) } }
        }
    }
}

@Composable
private fun ThemeOption(option: ThemeModeV2, selected: Boolean, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    Box(
        modifier = Modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(option.label()),
            style = BouncerThemeV2.typography.labelMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else null,
            color = if (selected) colors.onSurface else colors.textSecondary,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(11.dp))
                .background(if (selected) colors.surface else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

private fun ThemeModeV2.label(): Int = when (this) {
    ThemeModeV2.Light -> R.string.appearance_light
    ThemeModeV2.Dark -> R.string.appearance_dark
    ThemeModeV2.System -> R.string.more_theme_auto
}

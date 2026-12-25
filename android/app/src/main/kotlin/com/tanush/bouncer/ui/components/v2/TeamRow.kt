package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The gold bat beside whoever is at the crease, wherever a score is shown. */
@Composable
internal fun BatIcon(size: Dp) {
    Icon(
        imageVector = Icons.Filled.SportsCricket,
        contentDescription = stringResource(R.string.hero_batting),
        tint = BouncerThemeV2.colors.batting,
        modifier = Modifier.size(size),
    )
}

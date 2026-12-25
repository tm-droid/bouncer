package com.tanush.bouncer.ui.components.v2

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

/**
 * [width] grown as much as text of [size] grows with the reader's font setting, for a column of figures.
 *
 * Not `width.sp.toDp()`: Android 14 scales large sizes less than small ones, so a 54sp column barely grew
 * around 15sp figures that grew by half, and the strike rates were cut off.
 */
@Composable
internal fun textSizedWidth(width: Dp, size: TextUnit): Dp =
    with(LocalDensity.current) { width * (size.toDp().value / size.value) }

/** Above this the text is large enough that a row has to give something up to stay readable. */
internal const val LARGE_FONT_SCALE = 1.3f

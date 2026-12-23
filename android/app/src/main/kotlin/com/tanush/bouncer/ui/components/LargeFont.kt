package com.tanush.bouncer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

private const val LARGE_FONT = 1.3f

/** The reader's font is big enough that figures side by side on a phone would squeeze the words out. */
@Composable
internal fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT

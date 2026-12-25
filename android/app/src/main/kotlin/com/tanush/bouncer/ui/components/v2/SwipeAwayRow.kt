package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * A card's row that leaves the list when swiped; the caller removes it and offers Undo. [eitherWay] is off
 * where a swipe from the start would fight with going back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeAwayRow(onDismissed: () -> Unit, eitherWay: Boolean = true, content: @Composable () -> Unit) {
    val colors = BouncerThemeV2.colors
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (target != SwipeToDismissBoxValue.Settled) onDismissed()
            true
        },
    )
    // The state is saved with the row's key, so one put back by Undo would return already swiped away.
    LaunchedEffect(state) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) state.snapTo(SwipeToDismissBoxValue.Settled)
    }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = eitherWay,
        backgroundContent = {
            val fromStart = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                modifier = Modifier.fillMaxSize().background(colors.surfaceVariant).padding(horizontal = CARD_INSET),
                contentAlignment = if (fromStart) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Text(
                    text = stringResource(R.string.common_remove),
                    style = BouncerThemeV2.typography.labelMedium,
                    color = colors.onSurface,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        },
    ) {
        Box(Modifier.background(colors.surface)) { content() }
    }
}

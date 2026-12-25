package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import com.tanush.bouncer.ui.screens.matchdetail.v2.HeaderCollapseState
import com.tanush.bouncer.ui.screens.matchdetail.v2.pullsHeader
import com.tanush.bouncer.ui.screens.matchdetail.v2.rememberHeaderCollapse
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import kotlin.math.roundToInt

/**
 * A page about one player or team. Its [BlackHeader] holds the bar and, under it, the [name] block, which
 * folds away as the page scrolls; [title] then takes its place in the bar, so the page is always named.
 *
 * [content] is handed the modifier its scrolling list must carry: on the list itself and not around a
 * pull-to-refresh, or a pull would refresh the page before the name had come back.
 */
@Composable
internal fun BlackHeaderPage(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    name: @Composable () -> Unit,
    /** For a page whose [name] block does not itself say what the page is. */
    titleAlways: Boolean = false,
    content: @Composable (listModifier: Modifier) -> Unit,
) {
    val fold = rememberHeaderCollapse()
    val folded by remember(fold) { derivedStateOf { fold.fraction > TITLE_SHOWS_AT } }
    val listModifier = remember(fold) { Modifier.nestedScroll(fold.connection) }
    Column(Modifier.fillMaxSize().background(BouncerThemeV2.colors.background)) {
        BlackHeader(listModifier.pullsHeader()) {
            BlackHeaderBar(onBack = onBack, actions = actions) { if (titleAlways || folded) BlackHeaderTitle(title) }
            FoldingBlock(fold, name)
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            content(listModifier)
        }
    }
}

/** [content] sliding up behind the bar by as much as [fold] has taken. */
@Composable
private fun FoldingBlock(fold: HeaderCollapseState, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val block = measurable.measure(constraints.copy(minHeight = 0))
                val height = (block.height + fold.offsetPx.roundToInt()).coerceAtLeast(0)
                layout(block.width, height) { block.place(0, height - block.height) }
            },
    ) {
        Box(Modifier.fillMaxWidth().onSizeChanged { fold.setRange(it.height.toFloat()) }) { content() }
    }
}

/** Under the last card of a page: clear of the gesture bar where no tab bar covers it. */
@Composable
internal fun pageBottomPadding(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BouncerThemeV2.spacing.xl

private const val TITLE_SHOWS_AT = 0.7f

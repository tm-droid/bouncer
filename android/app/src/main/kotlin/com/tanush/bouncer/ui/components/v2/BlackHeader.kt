package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.OnBlack
import com.tanush.bouncer.ui.theme.v2.WhiteStatusBarIcons

/**
 * The black top of a page about one thing: a match, a series, a team, a player. It runs under the status
 * bar and ends in two round corners, with the page grey behind them. Everything inside reads the black
 * palette. A page that lists things (Matches, Series, News, More) has a plain [BouncerTopBarV2] instead.
 */
@Composable
internal fun BlackHeader(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    WhiteStatusBarIcons()
    OnBlack {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(HEADER_FOOT)
                .background(BouncerThemeV2.colors.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            content = content,
        )
    }
}

/** Back, what the page is, and what can be done with it. */
@Composable
internal fun BlackHeaderBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    title: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
        }
        Box(Modifier.weight(1f).padding(horizontal = 4.dp)) { title() }
        actions()
    }
}

/** A plain title for [BlackHeaderBar]. */
@Composable
internal fun BlackHeaderTitle(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.titleMedium,
        color = BouncerThemeV2.colors.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() },
    )
}

private val HEADER_FOOT = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)

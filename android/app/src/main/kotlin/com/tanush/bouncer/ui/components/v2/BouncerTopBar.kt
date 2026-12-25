package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Top app bar: the page's own colour and a title on the leading edge.
 *
 * Left-aligned, not centred. `CenterAlignedTopAppBar` centres the title in whatever width the
 * actions leave over, so with three trailing icons and no leading one the wordmark sat visibly
 * off-centre — near-centred but not, which reads as a mistake rather than a choice. Cricbuzz and
 * Cricinfo both anchor their wordmark to the leading edge; so does every Material default.
 *
 * [wordmark] draws the title as the Bouncer mark, in gold; every other screen's title is plain ink.
 * [showDivider] is for the rare screen whose content scrolls hard against the bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BouncerTopBarV2(
    title: String = "Bouncer",
    modifier: Modifier = Modifier,
    showBack: Boolean = false,
    onBack: (() -> Unit)? = null,
    showDivider: Boolean = false,
    wordmark: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = BouncerThemeV2.colors

    Column(modifier = modifier) {
        TopAppBar(
            title = {
                if (wordmark) Wordmark(title) else PageTitle(title, pushed = showBack)
            },
            navigationIcon = {
                if (showBack && onBack != null) {
                    BackButton(onBack)
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.topBar,
                titleContentColor = colors.onTopBar,
                navigationIconContentColor = colors.onTopBarMuted,
                actionIconContentColor = colors.onTopBarMuted,
            ),
        )
        if (showDivider) {
            HorizontalDivider(color = colors.hairline)
        }
    }
}

/** The app's name, set tight in its own gold. */
@Composable
private fun Wordmark(name: String) {
    Text(text = name, style = BouncerThemeV2.typography.wordmark, color = BouncerThemeV2.colors.batting, maxLines = 1)
}

@Composable
private fun PageTitle(title: String, pushed: Boolean) {
    val typography = BouncerThemeV2.typography
    Text(
        text = title,
        // A pushed page is named by its subject, which can be a long series name.
        style = if (pushed) typography.titleLarge else typography.headlineLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.common_back),
        )
    }
}

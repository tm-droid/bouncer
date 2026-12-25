package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.BuildConfig
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.AppMark
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.SettingsItemV2
import com.tanush.bouncer.ui.components.v2.SettingsTrailing
import com.tanush.bouncer.ui.screens.settings.SettingsCard
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.open
import com.tanush.bouncer.utils.openStoreListing
import com.tanush.bouncer.utils.shareText
import com.tanush.bouncer.utils.storeListingUrl

/** The app's name and version, and the few places outside it that are about it. */
@Composable
fun AboutScreenV2(onBackClick: () -> Unit) {
    Scaffold(
        topBar = { BouncerTopBarV2(title = stringResource(R.string.common_about), showBack = true, onBack = onBackClick) },
        containerColor = BouncerThemeV2.colors.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(top = 24.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) {
            item(key = "header") { AppNameAndVersion() }
            item(key = "links") { AboutLinks() }
            item(key = "footer") { MadeByLine() }
        }
    }
}

@Composable
private fun AppNameAndVersion() {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppMark(size = 72.dp)
        Spacer(Modifier.height(spacing.md))
        Text(text = "Bouncer", style = typography.wordmark, color = colors.onSurface)
        Text(
            text = stringResource(R.string.more_version_build, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            style = typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}

/**
 * Every row here goes somewhere. There were four — Changelog, Open Source Licenses, Privacy Policy, Terms of
 * Service — each with a chevron and an empty onClick. The two without anything to open stay out until they
 * have it. No "Send feedback" row: the app carries no support address to mail, and one is not invented.
 */
@Composable
private fun AboutLinks() {
    val context = LocalContext.current
    val shareMessage = stringResource(R.string.about_share_message, context.storeListingUrl())
    val shareTitle = stringResource(R.string.common_share)
    SettingsCard {
        SettingsItemV2(
            title = stringResource(R.string.about_changelog),
            trailing = SettingsTrailing.Navigation,
            onClick = { context.openStoreListing() },
        )
        SettingsItemV2(
            title = stringResource(R.string.about_rate),
            trailing = SettingsTrailing.Navigation,
            onClick = { context.openStoreListing() },
        )
        SettingsItemV2(
            title = stringResource(R.string.about_share),
            trailing = SettingsTrailing.Navigation,
            onClick = { context.shareText(text = shareMessage, chooserTitle = shareTitle) },
        )
        SettingsItemV2(
            title = stringResource(R.string.about_privacy_policy),
            trailing = SettingsTrailing.Navigation,
            showDivider = false,
            onClick = { context.open(PRIVACY_POLICY_URL) },
        )
    }
}

// The address declared in Play Console (Policy › App content). Change both together.
private const val PRIVACY_POLICY_URL = "https://gist.github.com/tm-droid/e2fc757ea447c4d6970e69112a6f7b56"

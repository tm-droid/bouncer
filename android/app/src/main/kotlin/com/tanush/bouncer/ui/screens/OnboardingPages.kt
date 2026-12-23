package com.tanush.bouncer.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.AppMark
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.widgets.BouncerGlanceWidgetReceiver

/**
 * One page's content, scrolling when it is taller than the space the pager gives it (a phone in
 * landscape, or at a large font size) and placed by [verticalArrangement] when it is not.
 *
 * No page scrolled before, so on those screens the bottom of the team page, its category chips
 * included, was cut off and could not be reached.
 */
@Composable
internal fun OnboardingPage(
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/** The icon and title every page after the first opens with. */
@Composable
internal fun PageHeading(icon: ImageVector, iconSize: Dp, @StringRes title: Int) {
    val colors = BouncerThemeV2.colors
    Icon(icon, null, Modifier.size(iconSize), tint = colors.textSecondary)
    Spacer(Modifier.height(BouncerThemeV2.spacing.lg))
    Text(
        stringResource(title),
        style = BouncerThemeV2.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = colors.onSurface,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun WelcomePage() = OnboardingPage {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    AppMark(size = 88.dp)
    Spacer(Modifier.height(spacing.xl))
    Text(
        stringResource(R.string.onboarding_title),
        style = typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = colors.onSurface,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(spacing.sm))
    Text(
        stringResource(R.string.onboarding_welcome_subtitle),
        style = typography.bodyMedium,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(spacing.lg))
    listOf(
        R.string.onboarding_feature_ball_by_ball,
        R.string.onboarding_feature_win_probability,
        R.string.onboarding_feature_follow_teams,
    ).forEach { highlight ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = colors.onSurface)
            Spacer(Modifier.padding(start = spacing.sm))
            Text(stringResource(highlight), style = typography.bodyMedium, color = colors.onSurface)
        }
    }
}

@Composable
internal fun NotificationsPage(followedCount: Int, onAllow: () -> Unit, onNotNow: () -> Unit) = OnboardingPage {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    PageHeading(Icons.Default.Notifications, 56.dp, R.string.onboarding_notifications_title)
    Spacer(Modifier.height(spacing.sm))
    Text(
        stringResource(R.string.onboarding_notifications_subtitle),
        style = typography.bodyMedium,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(spacing.sm))
    Text(
        // Reciprocity priming: the value (followed teams) came first,
        // so the permission ask is scoped to it, not open-ended.
        if (followedCount > 0) {
            pluralStringResource(R.plurals.onboarding_permission_scope, followedCount, followedCount)
        } else {
            stringResource(R.string.onboarding_permission_scope_none)
        },
        style = typography.bodyMedium,
        color = colors.onSurface,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(spacing.xl))
    PrimaryOnboardingButton(text = stringResource(R.string.onboarding_allow_notifications), onClick = onAllow)
    Spacer(Modifier.height(spacing.sm))
    TextButton(onClick = onNotNow) {
        Text(stringResource(R.string.onboarding_not_now), color = colors.textSecondary)
    }
}

@Composable
internal fun CompletePage(teamCount: Int, category: String) = OnboardingPage {
    val colors = BouncerThemeV2.colors
    val spacing = BouncerThemeV2.spacing
    val context = LocalContext.current
    val appWidgetManager = AppWidgetManager.getInstance(context)
    PageHeading(Icons.Default.RocketLaunch, 72.dp, R.string.onboarding_complete_title)
    Spacer(Modifier.height(spacing.sm))
    Text(
        completionSummary(teamCount, category),
        style = BouncerThemeV2.typography.bodyMedium,
        color = colors.textSecondary,
        textAlign = TextAlign.Center,
    )
    if (appWidgetManager.isRequestPinAppWidgetSupported) {
        Spacer(Modifier.height(spacing.xl))
        TextButton(
            onClick = {
                appWidgetManager.requestPinAppWidget(
                    ComponentName(context, BouncerGlanceWidgetReceiver::class.java),
                    null,
                    null,
                )
            },
        ) {
            Text(stringResource(R.string.onboarding_add_widget), color = colors.primaryText)
        }
    }
}

/**
 * The completion line on the last onboarding page.
 *
 * The count is grammatical, so it goes through a plural rather than the `"team" + "s"` concatenation
 * this replaced — that construction has no correct translation in a language whose plural rules are
 * not English's.
 */
@Composable
private fun completionSummary(teamCount: Int, category: String): String = when {
    teamCount > 0 && category != CATEGORY_ALL ->
        pluralStringResource(R.plurals.onboarding_following_teams, teamCount, teamCount) + " " +
            stringResource(R.string.onboarding_showing_category, stringResource(categoryLabelRes(category)))
    teamCount > 0 ->
        pluralStringResource(R.plurals.onboarding_following_teams, teamCount, teamCount) + " " +
            stringResource(R.string.onboarding_start_exploring)
    else -> stringResource(R.string.onboarding_complete_generic)
}

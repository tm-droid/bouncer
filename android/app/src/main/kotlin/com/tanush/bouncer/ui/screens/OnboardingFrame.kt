package com.tanush.bouncer.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.BlackHeader
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.BouncerMotion
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.widgets.BouncerGlanceWidgetReceiver

/**
 * The black top every page shares, so only the words change from one to the next. [brief] leaves the
 * sentence out, to give a short screen or the keyboard the room.
 */
@Composable
internal fun OnboardingHeader(step: OnboardingStep, picks: OnboardingPicks, brief: Boolean, onSkip: () -> Unit) {
    val showSentence = !brief && !isShortScreen()
    BlackHeader {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = CARD_GAP + CARD_INSET, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Fading(step, Modifier.weight(1f)) { OnboardingTitle(it) }
            // Holds the row's height on the last page, which has nothing left to skip.
            Box(Modifier.heightIn(min = 48.dp)) {
                if (step != OnboardingStep.READY) {
                    TextButton(onClick = onSkip) {
                        Text(stringResource(R.string.action_skip), color = BouncerThemeV2.colors.textSecondary)
                    }
                }
            }
        }
        if (showSentence) {
            Fading(step, Modifier.fillMaxWidth().padding(horizontal = CARD_GAP + CARD_INSET)) {
                Text(
                    text = sentenceFor(it, picks),
                    style = BouncerThemeV2.typography.bodyMedium,
                    color = BouncerThemeV2.colors.textSecondary,
                    minLines = 2,
                )
            }
        }
        Box(Modifier.padding(bottom = 16.dp))
    }
}

@Composable
private fun Fading(step: OnboardingStep, modifier: Modifier, content: @Composable (OnboardingStep) -> Unit) {
    val spec: FiniteAnimationSpec<Float> = if (BouncerMotion.reducedMotionEnabled) snap() else tween(BouncerMotion.Duration.Medium)
    Crossfade(targetState = step, modifier = modifier, animationSpec = spec, label = "onboarding") { content(it) }
}

@Composable
private fun OnboardingTitle(step: OnboardingStep) {
    val typography = BouncerThemeV2.typography
    val colors = BouncerThemeV2.colors
    val isWelcome = step == OnboardingStep.WELCOME
    Text(
        text = stringResource(step.title),
        style = if (isWelcome) typography.wordmark else typography.displayMedium,
        color = if (isWelcome) colors.gold else colors.onSurface,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun sentenceFor(step: OnboardingStep, picks: OnboardingPicks): String = when (step) {
    OnboardingStep.WELCOME -> stringResource(R.string.people_onboarding_welcome)
    OnboardingStep.YOUR_CRICKET -> stringResource(R.string.people_onboarding_teams)
    OnboardingStep.ALERTS -> if (picks.teams.isEmpty()) {
        stringResource(R.string.people_onboarding_alerts_none)
    } else {
        pluralStringResource(R.plurals.people_onboarding_alerts, picks.teams.size, picks.teams.size)
    }
    OnboardingStep.READY -> if (picks.category == CATEGORY_ALL) {
        stringResource(R.string.people_onboarding_ready)
    } else {
        stringResource(R.string.people_onboarding_ready_category, stringResource(categoryLabelRes(picks.category)))
    }
}

/**
 * Where the reader is, what comes next, and under it the quieter choice a page has. The room for that
 * choice is kept on every page, so the button stays under the thumb.
 */
@Composable
internal fun OnboardingFooter(
    step: OnboardingStep,
    onNext: () -> Unit,
    onAllow: () -> Unit,
    onNotNow: () -> Unit,
    onFinish: () -> Unit,
) {
    val main: @Composable (Modifier) -> Unit = { modifier ->
        when (step) {
            OnboardingStep.ALERTS -> PrimaryOnboardingButton(stringResource(R.string.people_onboarding_allow), onAllow, modifier)
            OnboardingStep.READY -> PrimaryOnboardingButton(stringResource(R.string.people_onboarding_start), onFinish, modifier)
            else -> PrimaryOnboardingButton(stringResource(R.string.action_next), onNext, modifier)
        }
    }
    val second: @Composable () -> Unit = {
        when (step) {
            OnboardingStep.ALERTS -> QuietButton(stringResource(R.string.notifications_rationale_not_now), onNotNow)
            OnboardingStep.READY -> AddWidgetButton()
            else -> Unit
        }
    }
    if (isShortScreen()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_GAP, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageIndicator(step)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { second() }
            main(Modifier)
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_GAP),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageIndicator(step, Modifier.padding(vertical = 14.dp))
            main(Modifier.fillMaxWidth())
            Box(Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) { second() }
        }
    }
}

/** A phone on its side, where the header and the buttons would leave the page no room of its own. */
@Composable
private fun isShortScreen(): Boolean =
    with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < SHORT_SCREEN

/** "Page 2 of 4" to a screen reader; the dots alone said nothing. */
@Composable
private fun PageIndicator(step: OnboardingStep, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val description = stringResource(R.string.onboarding_page_indicator, step.ordinal + 1, OnboardingStep.entries.size)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnboardingStep.entries.forEach {
            Box(Modifier.size(8.dp).background(if (it == step) colors.batting else colors.track, CircleShape))
        }
    }
}

/** A minimum height, not a fixed one: a fixed 48dp clipped the label at large font sizes. */
@Composable
private fun PrimaryOnboardingButton(text: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = BouncerThemeV2.shapes.large,
        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
    ) {
        Text(text, style = BouncerThemeV2.typography.titleSmall)
    }
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, color = BouncerThemeV2.colors.textSecondary) }
}

/** Offers Bouncer's widget where the launcher can place one on request. */
@Composable
private fun AddWidgetButton() {
    val context = LocalContext.current
    val widgets = remember(context) { AppWidgetManager.getInstance(context) }
    if (!widgets.isRequestPinAppWidgetSupported) return
    QuietButton(stringResource(R.string.people_onboarding_widget)) {
        widgets.requestPinAppWidget(ComponentName(context, BouncerGlanceWidgetReceiver::class.java), null, null)
    }
}

private val SHORT_SCREEN = 480.dp

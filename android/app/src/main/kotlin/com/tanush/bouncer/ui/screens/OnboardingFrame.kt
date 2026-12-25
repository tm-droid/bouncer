package com.tanush.bouncer.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.Ink
import com.tanush.bouncer.ui.theme.v2.LocalBouncerColorsV2
import com.tanush.bouncer.ui.theme.v2.OnBlack
import com.tanush.bouncer.ui.theme.v2.WhiteSystemBarIcons
import com.tanush.bouncer.ui.widgets.BouncerGlanceWidgetReceiver

/**
 * One black stage for all four pages, in light mode too: the icon's own black, so the ball's square
 * canvas has no edge on it, and a card lifted just clear of it.
 */
@Composable
internal fun OnboardingStage(content: @Composable BoxScope.() -> Unit) {
    WhiteSystemBarIcons()
    OnBlack {
        CompositionLocalProvider(
            LocalBouncerColorsV2 provides BouncerThemeV2.colors.copy(background = StageBlack, surface = StageCard),
        ) {
            Box(Modifier.fillMaxSize().background(StageBlack), content = content)
        }
    }
}

/** What each page's buttons do. */
internal class OnboardingActions(
    val onNext: () -> Unit,
    val onSkip: () -> Unit,
    val onAllow: () -> Unit,
    val onNotNow: () -> Unit,
    val onFinish: () -> Unit,
)

/**
 * Where the reader is, what comes next, and under it the quieter choice. Every page has both, so the
 * button stays under the thumb.
 */
@Composable
internal fun OnboardingFooter(step: OnboardingStep, actions: OnboardingActions) {
    if (isShortScreen()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CARD_GAP, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageIndicator(step)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { SecondChoice(step, actions) }
            MainChoice(step, actions, Modifier)
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = STAGE_EDGE),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PageIndicator(step, Modifier.padding(vertical = 16.dp))
            MainChoice(step, actions, Modifier.fillMaxWidth())
            Box(Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                SecondChoice(step, actions)
            }
        }
    }
}

@Composable
private fun MainChoice(step: OnboardingStep, actions: OnboardingActions, modifier: Modifier) {
    val (label, onClick) = when (step) {
        OnboardingStep.WELCOME -> R.string.people_onboarding_choose to actions.onNext
        OnboardingStep.YOUR_CRICKET -> R.string.action_next to actions.onNext
        OnboardingStep.ALERTS -> R.string.people_onboarding_allow to actions.onAllow
        OnboardingStep.READY -> R.string.people_onboarding_start to actions.onFinish
    }
    // A minimum height, not a fixed one: a fixed 48dp clipped the label at large font sizes.
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 54.dp),
        shape = BouncerThemeV2.shapes.large,
        colors = ButtonDefaults.buttonColors(containerColor = BouncerThemeV2.colors.gold, contentColor = Ink),
    ) {
        Text(stringResource(label), style = BouncerThemeV2.typography.titleSmall)
    }
}

@Composable
private fun SecondChoice(step: OnboardingStep, actions: OnboardingActions) {
    when (step) {
        OnboardingStep.WELCOME, OnboardingStep.YOUR_CRICKET -> QuietButton(stringResource(R.string.action_skip), actions.onSkip)
        OnboardingStep.ALERTS -> QuietButton(stringResource(R.string.notifications_rationale_not_now), actions.onNotNow)
        OnboardingStep.READY -> AddWidgetButton()
    }
}

/** A phone on its side, where the header and the buttons would leave the page no room of its own. */
@Composable
internal fun isShortScreen(): Boolean =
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
            Box(Modifier.size(8.dp).background(if (it == step) colors.gold else colors.track, CircleShape))
        }
    }
}

@Composable
private fun QuietButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(text, color = BouncerThemeV2.colors.textSecondary, textAlign = TextAlign.Center) }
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

/** How far the words and the button keep from the sides of the stage. */
internal val STAGE_EDGE = 24.dp

private val StageBlack = Color(0xFF08080A)
private val StageCard = Color(0xFF1B1B1D)

package com.tanush.bouncer.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.TeamCrest
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The app's name under its mark. */
@Composable
internal fun WelcomePage(room: MarkRoom) =
    MarkPage(R.string.app_name, stringResource(R.string.people_onboarding_welcome), BouncerThemeV2.colors.gold, { room.welcome = it })

/** The teams just picked, under the mark again, and one thing worth knowing about Home. */
@Composable
internal fun CompletePage(picks: OnboardingPicks, room: MarkRoom) {
    val sentence = if (picks.category == CATEGORY_ALL) {
        stringResource(R.string.people_onboarding_ready)
    } else {
        stringResource(R.string.people_onboarding_ready_category, stringResource(categoryLabelRes(picks.category)))
    }
    MarkPage(R.string.people_onboarding_ready_title, sentence, BouncerThemeV2.colors.onSurface, { room.ready = it }) {
        if (picks.teams.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, if (isShortScreen()) Alignment.Start else Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                picks.teams.forEach { TeamCrest(teamName = it, size = PICKED_CREST) }
            }
        }
    }
}

/**
 * A page that belongs to the mark: words at its foot, clear of the ball above them, or beside it on a
 * phone on its side. It scrolls once large text no longer fits. [onTop] is told where the words begin, down
 * from the top of the stage, for the ball to keep clear of them.
 */
@Composable
private fun MarkPage(
    @StringRes title: Int,
    sentence: String,
    titleColor: Color,
    onTop: (Float) -> Unit,
    above: @Composable () -> Unit = {},
) {
    val short = isShortScreen()
    val side = if (short) Alignment.Start else Alignment.CenterHorizontally
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth(if (short) SHORT_WORDS else 1f)
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = STAGE_EDGE, vertical = 12.dp),
            verticalArrangement = if (short) Arrangement.Center else Arrangement.Bottom,
            horizontalAlignment = side,
        ) {
            Column(Modifier.onGloballyPositioned { onTop(it.positionInRoot().y) }, horizontalAlignment = side) {
                above()
                MarkWords(stringResource(title), sentence, titleColor, if (short) TextAlign.Start else TextAlign.Center)
            }
        }
    }
}

@Composable
private fun MarkWords(title: String, sentence: String, titleColor: Color, align: TextAlign) {
    Text(
        text = title,
        style = BouncerThemeV2.typography.displayLarge,
        color = titleColor,
        textAlign = align,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        text = sentence,
        style = BouncerThemeV2.typography.bodyLarge,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = align,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/**
 * A page with something to do on it: the title and a sentence beside the ball in its corner, then the
 * [content], which scrolls. [brief] leaves the words out, to give a short screen or the keyboard the room.
 */
@Composable
internal fun TaskPage(@StringRes title: Int, sentence: String, brief: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (!brief) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (isShortScreen()) 0.dp else HEADING_ROOM)
                    .padding(start = STAGE_EDGE, end = CORNER_ROOM, top = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(title),
                    style = BouncerThemeV2.typography.displayMedium,
                    color = BouncerThemeV2.colors.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                if (!isShortScreen()) {
                    Text(
                        text = sentence,
                        style = BouncerThemeV2.typography.bodyMedium,
                        color = BouncerThemeV2.colors.textSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CARD_GAP, vertical = CARD_GAP),
            content = content,
        )
    }
}

/**
 * What an alert looks like, before the phone is asked to let them through: four from one real match,
 * India v Pakistan at the 2022 T20 World Cup, worded as match-sync words them.
 */
@Composable
internal fun NotificationsPage(teams: Int) {
    val sentence = if (teams == 0) {
        stringResource(R.string.people_onboarding_alerts_none)
    } else {
        pluralStringResource(R.plurals.people_onboarding_alerts, teams, teams)
    }
    TaskPage(R.string.people_onboarding_alerts_title, sentence, brief = false) {
        Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            SAMPLE_ALERTS.forEach { alert ->
                BouncerCard(Modifier.fillMaxWidth()) {
                    LineRow(
                        title = stringResource(alert.title),
                        detail = stringResource(alert.detail),
                        leading = { TeamRowCrest(alert.team) },
                    )
                }
            }
        }
    }
}

private class SampleAlert(val team: String, @param:StringRes val title: Int, @param:StringRes val detail: Int)

private val SAMPLE_ALERTS = listOf(
    SampleAlert("Pakistan", R.string.people_onboarding_sample_start, R.string.people_onboarding_sample_start_detail),
    SampleAlert("India", R.string.people_onboarding_sample_fifty, R.string.people_onboarding_sample_fifty_detail),
    SampleAlert("Pakistan", R.string.people_onboarding_sample_wicket, R.string.people_onboarding_sample_wicket_detail),
    SampleAlert("India", R.string.people_onboarding_sample_result, R.string.people_onboarding_sample_result_detail),
)

private const val SHORT_WORDS = 0.55f
private val PICKED_CREST = 44.dp

/** The ball in the corner and its glow, which the words beside it keep clear of. */
private val CORNER_ROOM = 122.dp
private val HEADING_ROOM = 116.dp

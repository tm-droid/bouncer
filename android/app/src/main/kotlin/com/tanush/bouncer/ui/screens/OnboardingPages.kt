package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.LineRow

/**
 * One page's cards, under the header they share. It scrolls: before, a phone in landscape or a large font
 * size cut the bottom of the team page off, its category choices included.
 */
@Composable
internal fun OnboardingPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CARD_GAP, vertical = CARD_GAP),
        content = content,
    )
}

/** What the app does, in the three things a match is followed for. */
@Composable
internal fun WelcomePage() = OnboardingPage {
    LinesCard(
        listOf(
            Line(R.string.people_onboarding_balls, R.string.people_onboarding_balls_detail),
            Line(R.string.people_onboarding_chance, R.string.people_onboarding_chance_detail),
            Line(R.string.people_onboarding_yours, R.string.people_onboarding_yours_detail),
        ),
    )
}

/** What an alert is, before the phone is asked to let them through. */
@Composable
internal fun NotificationsPage() = OnboardingPage {
    LinesCard(
        listOf(
            Line(R.string.people_onboarding_starts, R.string.people_onboarding_starts_detail),
            Line(R.string.people_onboarding_wickets, R.string.people_onboarding_wickets_detail),
            Line(R.string.people_onboarding_milestones, R.string.people_onboarding_milestones_detail),
        ),
    )
}

/** The teams just picked, or where to pick some later. */
@Composable
internal fun CompletePage(teams: Set<String>) = OnboardingPage {
    BouncerCard(Modifier.fillMaxWidth()) {
        if (teams.isEmpty()) {
            LineRow(
                title = stringResource(R.string.people_favourites_none),
                detail = stringResource(R.string.people_onboarding_teams_later),
            )
        }
        teams.forEachIndexed { index, team ->
            LineRow(title = team, detail = "", leading = { TeamRowCrest(team) })
            if (index < teams.size - 1) CardHairline()
        }
    }
}

/** A sentence about the app and what supports it. */
private class Line(val title: Int, val detail: Int)

@Composable
private fun LinesCard(lines: List<Line>) {
    BouncerCard(Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, line ->
            LineRow(title = stringResource(line.title), detail = stringResource(line.detail))
            if (index < lines.lastIndex) CardHairline()
        }
    }
}

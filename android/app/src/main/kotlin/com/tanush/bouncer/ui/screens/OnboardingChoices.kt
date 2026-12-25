package com.tanush.bouncer.ui.screens

import androidx.annotation.StringRes
import com.tanush.bouncer.R

/** One "Preferred matches" choice: the key that is saved, and the words shown for it. */
internal data class CategoryOption(val key: String, @param:StringRes val labelRes: Int)

/** The key that means "no competition filter", Home's own `FILTER_ALL`. */
internal const val CATEGORY_ALL = "All"

/**
 * The saved value is the key, which is what Home's filter and `LiveActivityViewModel` compare with
 * `CricketMatch.competitionType`; the label is only ever shown. The chips used to print the key
 * itself, so they were English on every device and translating them would have changed what got
 * saved. Saved values need no migration: the keys are the same strings onboarding always wrote.
 */
internal val CATEGORY_OPTIONS = listOf(
    CategoryOption(CATEGORY_ALL, R.string.home_filter_all),
    CategoryOption("International", R.string.home_filter_international),
    CategoryOption("League", R.string.home_filter_league),
    CategoryOption("Domestic", R.string.home_filter_domestic),
)

/** The words for a saved category key. A key onboarding never wrote falls back to the words for All. */
@StringRes
internal fun categoryLabelRes(key: String): Int =
    CATEGORY_OPTIONS.firstOrNull { it.key == key }?.labelRes ?: R.string.home_filter_all

/**
 * The page system Back goes to, or null when Back should leave onboarding as usual.
 *
 * Onboarding is the start destination on a first run, so with no handler Back on page 3 closed
 * the app and threw away the team picks.
 */
internal fun previousOnboardingPage(current: Int): Int? = (current - 1).takeIf { it >= 0 }

/** The pages, in order, and what each is called. */
internal enum class OnboardingStep(@param:StringRes val title: Int) {
    WELCOME(R.string.app_name),
    YOUR_CRICKET(R.string.people_onboarding_teams_title),
    ALERTS(R.string.people_onboarding_alerts_title),
    READY(R.string.people_onboarding_ready_title),
}

/** What has been chosen so far. */
internal data class OnboardingPicks(val teams: Set<String>, val category: String)

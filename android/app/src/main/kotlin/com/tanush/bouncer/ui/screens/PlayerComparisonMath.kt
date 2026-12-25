package com.tanush.bouncer.ui.screens

import androidx.annotation.StringRes
import com.tanush.bouncer.R
import com.tanush.bouncer.models.FormatStats
import com.tanush.bouncer.ui.screens.player.figureOf
import com.tanush.bouncer.ui.screens.player.thousands

internal data class ComparisonData(
    @StringRes val label: Int,
    val value1: String,
    val value2: String,
    /** 1 or 2 for the player ahead on this figure; null when they are level or more of it is not better. */
    val leader: Int?,
)

/**
 * One format's figures in the order they matter. How many matches and innings each has played comes last and
 * has no winner: it says how much the rest is worth. Bowling is left out when neither has taken a wicket.
 */
internal fun buildComparisonRows(s1: FormatStats, s2: FormatStats): List<ComparisonData> = buildList {
    add(counted(R.string.people_compare_runs, s1.runs, s2.runs))
    add(measured(R.string.people_average, s1.average, s2.average))
    add(measured(R.string.people_strike_rate, s1.strikeRate, s2.strikeRate))
    add(counted(R.string.people_compare_hundreds, s1.hundreds, s2.hundreds))
    add(counted(R.string.people_compare_fifties, s1.fifties, s2.fifties))
    if (s1.wickets > 0 || s2.wickets > 0) {
        add(counted(R.string.people_wickets, s1.wickets, s2.wickets))
        add(measured(R.string.people_bowling_average, s1.bowlingAverage, s2.bowlingAverage, lowerIsBetter = true))
        add(measured(R.string.people_economy, s1.economy, s2.economy, lowerIsBetter = true))
    }
    add(counted(R.string.people_compare_matches, s1.matches, s2.matches).copy(leader = null))
    add(counted(R.string.people_compare_innings, s1.innings, s2.innings).copy(leader = null))
}

private fun counted(@StringRes label: Int, v1: Int, v2: Int) =
    ComparisonData(label, thousands(v1), thousands(v2), leader = leaderOf(v1.compareTo(v2)))

/** An average or a rate, where nought means there is none to compare and so cannot be ahead. */
private fun measured(@StringRes label: Int, v1: Double, v2: Double, lowerIsBetter: Boolean = false): ComparisonData {
    val bothKnown = v1 > 0 && v2 > 0
    val order = if (bothKnown && lowerIsBetter) v2.compareTo(v1) else v1.compareTo(v2)
    return ComparisonData(label, figureOf(v1), figureOf(v2), leader = leaderOf(order))
}

/** Two players level on a figure is not a win for player 1. */
private fun leaderOf(order: Int): Int? = when {
    order > 0 -> 1
    order < 0 -> 2
    else -> null
}

/** The formats a profile can carry, in the order the tabs show them. */
internal val COMPARISON_FORMATS = listOf("Test", "ODI", "T20I", "IPL")

/**
 * The tabs worth offering: formats at least one player has a record in. The four were fixed, so a
 * pair of Test specialists got an IPL tab that could only say there was nothing to compare.
 */
internal fun comparableFormats(stats1: Map<String, FormatStats>, stats2: Map<String, FormatStats>): List<String> =
    COMPARISON_FORMATS.filter { it in stats1 || it in stats2 }

/** The tab to open on: the first format both players have, else the first either has. */
internal fun defaultFormat(stats1: Map<String, FormatStats>, stats2: Map<String, FormatStats>): String? =
    COMPARISON_FORMATS.firstOrNull { it in stats1 && it in stats2 } ?: comparableFormats(stats1, stats2).firstOrNull()

package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.runtime.Immutable
import com.tanush.bouncer.models.BatsmanStats
import com.tanush.bouncer.models.BowlerStats
import com.tanush.bouncer.models.ScrapedBatsman
import com.tanush.bouncer.models.ScrapedBowler

/** A batter's line, whichever source it came from. */
@Immutable
internal data class CreaseBatter(
    val name: String,
    val runs: String,
    val balls: String,
    val fours: String,
    val sixes: String,
    val strikeRate: String,
    val onStrike: Boolean = false,
    val profileUrl: String = "",
)

@Immutable
internal data class CreaseBowler(
    val name: String,
    val overs: String,
    val maidens: String,
    val runs: String,
    val wickets: String,
    val economy: String?,
    val profileUrl: String = "",
)

internal fun ScrapedBatsman.toCrease() = CreaseBatter(name, runs, balls, fours, sixes, strikeRate, isStriker)
internal fun BatsmanStats.toCrease() = CreaseBatter(name, runs, balls, fours, sixes, strikeRate, profileUrl = profileUrl)
internal fun ScrapedBowler.toCrease() =
    CreaseBowler(name, overs, maidens, runs, wickets, computeEconomy(overs, runs, economy))
internal fun BowlerStats.toCrease() =
    CreaseBowler(name, overs, maidens, runs, wickets, computeEconomy(overs, runs, economy), profileUrl)

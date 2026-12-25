package com.tanush.bouncer.ui.screens.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tanush.bouncer.data.remote.AppwriteMatchDetailClient
import com.tanush.bouncer.data.remote.LiveDetailSnapshot
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.models.ScrapedBatsman
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.teamShortName
import com.tanush.bouncer.ui.screens.sameTeamName
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.onStart

/** An innings this player is in the middle of. */
internal data class BattingNow(
    val runs: String,
    val balls: String,
    /** The player's side when [sideKnown], else simply the first side of the match. */
    val side: String,
    val opponent: String,
    val sideKnown: Boolean,
)

/**
 * The innings [profile] is playing now, or null. Only matches already on the device's live list that one of
 * the player's sides is in are asked about, and at most [MAX_MATCHES] of them, because each costs a read. A
 * figure the server has stopped updating is dropped, not left standing.
 */
@Composable
internal fun rememberBattingNow(profile: PlayerProfile?): State<BattingNow?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState<BattingNow?>(initialValue = null, profile?.id, profile?.name, lifecycle) {
        value = null
        val player = profile ?: return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val matches = matchesOfPlayer(player, MatchCacheService.getMatches(MatchCacheService.LIVE).orEmpty())
            for (match in matches.take(MAX_MATCHES)) {
                val latest = AppwriteMatchDetailClient.getForMatch(match.id) ?: continue
                if (battingNowOf(player, match, latest) == null) continue
                AppwriteMatchDetailClient.observeMatch(match.id).onStart { emit(latest) }.collectLatest { snapshot ->
                    value = battingNowOf(player, match, snapshot)
                    delay(STOPPED_AFTER_MS)
                    value = null
                }
            }
            value = null
        }
    }
}

/** The live matches one of [player]'s sides is playing in. */
internal fun matchesOfPlayer(player: PlayerProfile, live: List<CricketMatch>): List<CricketMatch> =
    live.filter { match -> match.isLive && match.teams.size >= 2 && match.teams.any { playsFor(player, it) } }

/** [player]'s innings in [snapshot] of [match], or null when they are not at the crease or the row is old. */
internal fun battingNowOf(
    player: PlayerProfile,
    match: CricketMatch,
    snapshot: LiveDetailSnapshot,
    nowMs: Long = System.currentTimeMillis(),
): BattingNow? {
    if (!snapshot.isFresh(nowMs)) return null
    val batter = snapshot.payload.batsmen.firstOrNull { isAtCrease(it) && sameBatter(it.name, player.name) } ?: return null
    val sides = match.teams.take(2)
    val own = sides.filter { playsFor(player, it) }
    // A player who has been with both franchises could be batting for either.
    val side = own.singleOrNull() ?: sides.first()
    val opponent = sides.first { it !== side }
    return BattingNow(
        runs = batter.runs,
        balls = batter.balls,
        side = teamShortName(side.name),
        opponent = teamShortName(opponent.name),
        sideKnown = own.size == 1,
    )
}

private fun isAtCrease(batter: ScrapedBatsman): Boolean {
    val out = batter.howOut?.trim()?.lowercase().orEmpty()
    return batter.runs.isNotBlank() && (out.isEmpty() || out == "batting" || out == "not out")
}

private fun playsFor(player: PlayerProfile, team: CricketMatch.Team): Boolean =
    (player.teams + player.country).any { sameTeamName(it, team.name) }

/** "J Philippe" is "Josh Philippe"; "Josh Inglis" is not. The match has already settled the side. */
internal fun sameBatter(shown: String, name: String): Boolean {
    val a = nameWords(shown)
    val b = nameWords(name)
    if (a.isEmpty() || b.isEmpty() || a.last() != b.last()) return false
    if (a.size == 1 || b.size == 1) return a.size == b.size
    val first = a.first()
    val other = b.first()
    return first.startsWith(other) || other.startsWith(first)
}

/** Letters only, without the "(c)" and "(wk)" a scorecard adds. */
private fun nameWords(name: String): List<String> =
    name.replace(BRACKET, " ").lowercase().split(NOT_LETTER).filter { it.isNotEmpty() }

private val BRACKET = Regex("""\([^)]*\)""")
private val NOT_LETTER = Regex("""[^\p{L}]+""")
private const val MAX_MATCHES = 2

/** As long as the server's row counts as live after its last write. */
private const val STOPPED_AFTER_MS = 180_000L

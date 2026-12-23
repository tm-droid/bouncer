package com.tanush.bouncer.managers

import android.content.Context
import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.data.CricketRepository
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.MatchStatus
import com.tanush.bouncer.network.models.SanwebMatchSummary
import com.tanush.bouncer.services.LiveUpdateService
import com.tanush.bouncer.utils.MatchReminders
import com.tanush.bouncer.utils.PreferencesHelper
import com.tanush.bouncer.utils.sentryBreadcrumb

fun CricketMatch.toFollowFixture(): FollowFixture = FollowFixture(
    matchId = id,
    title = matchTitle,
    teams = teams.map { it.name },
    startMs = startDateMs?.takeIf { it > 0L },
    started = isLive,
    finished = isCompleted,
)

fun SanwebMatchSummary.toFollowFixture(): FollowFixture {
    val coarse = MatchStatus.from("$state ${this.status}")
    return FollowFixture(
        matchId = id,
        title = title,
        teams = teams.map { it.name },
        startMs = startDate.toLongOrNull()?.takeIf { it > 0L },
        started = coarse == MatchStatus.Live,
        finished = coarse == MatchStatus.Completed,
    )
}

/**
 * What happens when a match list arrives: a favourite team's matches are followed for alerts, and a
 * reminder kept for a match with no start time is scheduled once it has one.
 *
 * Two callers: the activity, with every list the screens load, and `SeriesSyncWorker`, once a day,
 * so a favourite's fixture is followed before it starts even when the app was not opened.
 */
object FixtureFollowUps {

    fun onFixtures(context: Context, fixtures: List<FollowFixture>, nowMs: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        // A worker or the first frame can get here before BouncerApp's off-thread initialisation.
        FavouriteTeamsManager.initialize(app)
        MatchSubscriptionManager.initialize(app)
        FavouriteTeamFollows.initialize(app)
        val teamAlerts = PreferencesHelper.getBoolean(
            app, FavouriteTeamFollows.KEY_TEAM_ALERTS, FavouriteTeamFollows.TEAM_ALERTS_DEFAULT,
        )
        // Switched off, no team counts as followed, which is exactly what undoes their follows.
        FavouriteTeamFollows.reconcile(fixtures, if (teamAlerts) FavouriteTeamsManager.favourites.value else emptyList())
        MatchReminders.resolvePending(app, fixtures, nowMs)
        LiveUpdateService.onMatchesListed(app, fixtures)
    }

    /** The background half: reads the Upcoming and Live lists only when something is waiting on them. */
    suspend fun refreshFromStorage(context: Context) {
        val app = context.applicationContext
        FavouriteTeamsManager.initialize(app)
        if (FavouriteTeamsManager.favourites.value.isEmpty() && !MatchReminders.hasPending(app)) return
        val fixtures = BACKGROUND_LISTS.flatMap { type ->
            when (val result = CricketRepository.getMatches(type)) {
                is AppResult.Success -> result.data.matches.map { it.toFollowFixture() }
                // CricketRepository reports its own failures; the next run tries again.
                else -> {
                    sentryBreadcrumb("follow.fixtures", "No $type list for team follows")
                    emptyList()
                }
            }
        }
        onFixtures(app, fixtures.distinctBy { it.matchId })
    }

    private val BACKGROUND_LISTS = listOf("upcoming", "live")
}

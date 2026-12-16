package com.tanush.bouncer.managers

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.tanush.bouncer.data.AppJson
import com.tanush.bouncer.utils.PrefsRegistry
import io.sentry.Sentry
import kotlinx.serialization.Serializable

/**
 * One match as following needs it. Built from the app's match lists (`CricketMatch`) and from the
 * Storage summaries a background run reads, so both paths reach the same decisions.
 */
data class FollowFixture(
    val matchId: String,
    val title: String,
    val teams: List<String>,
    /** Epoch ms, or null while the start time is not confirmed. */
    val startMs: Long?,
    val started: Boolean,
    val finished: Boolean,
)

/** A match followed because a favourite team plays in it: which favourites, and the alerts that set. */
@Serializable
data class TeamFollow(val teams: List<String>, val prefs: MatchAlertPrefs)

data class TeamFollowPlan(
    /** Matches to follow now, with the favourite teams (normalised) that are the reason. */
    val follow: Map<String, List<String>>,
    /** Team follows to undo: the team is no longer a favourite, or the match is over. */
    val unfollow: Set<String>,
    /** Team follows whose alerts the user has since changed in the bell sheet. Theirs from now on. */
    val handedOver: Set<String>,
) {
    val isEmpty: Boolean get() = follow.isEmpty() && unfollow.isEmpty() && handedOver.isEmpty()
}

/** How a team name is compared: the same rule Home uses to star a favourite's match. */
internal fun teamKey(name: String): String = name.trim().lowercase()

/**
 * What following [favourites] means for the alerts of [fixtures].
 *
 * Onboarding promises alerts "for your followed teams", and every alert is gated on a per-match
 * follow, which only the bell sheet used to set. So a team's matches are followed here with the
 * per-match defaults, and only where the user has not decided for themselves: a match that already
 * has alerts ([alerts]) or that they changed after it was followed for a team ([userOwned]) is
 * theirs, and is never switched on, changed or off by a team.
 */
fun teamFollowPlan(
    fixtures: List<FollowFixture>,
    favourites: Collection<String>,
    alerts: Map<String, MatchAlertPrefs>,
    teamFollows: Map<String, TeamFollow>,
    userOwned: Set<String>,
): TeamFollowPlan {
    val favs = favourites.mapTo(HashSet(), ::teamKey)
    val handedOver = teamFollows.filter { (id, follow) -> (alerts[id] ?: MatchAlertPrefs.NONE) != follow.prefs }.keys
    val finished = fixtures.filter { it.finished }.mapTo(HashSet()) { it.matchId }
    val unfollow = teamFollows
        .filterKeys { it !in handedOver }
        .filter { (id, follow) -> id in finished || follow.teams.none { it in favs } }
        .keys
    val follow = fixtures
        .filter { !it.finished && it.matchId !in teamFollows && it.matchId !in userOwned && it.matchId !in alerts }
        .mapNotNull { fixture ->
            val teams = fixture.teams.map(::teamKey).filter { it in favs }.distinct()
            if (teams.isEmpty()) null else fixture.matchId to teams
        }
        .toMap()
    return TeamFollowPlan(follow, unfollow, handedOver)
}

/**
 * Keeps the alerts of every favourite team's matches on, through [MatchSubscriptionManager] and so
 * through the same per-match FCM topic the bell uses. State lives in the subscriptions file next to
 * the alert choices it shadows.
 */
object FavouriteTeamFollows {
    private const val TAG = "FavouriteTeamFollows"

    /** Settings › Notifications › "Your teams' matches", in the app's preferences. Off undoes every team follow. */
    const val KEY_TEAM_ALERTS = "team_match_alerts"
    const val TEAM_ALERTS_DEFAULT = true

    // Old ids are harmless (a match id is never reused); the cap only keeps the record small.
    private const val MAX_USER_OWNED = 300
    private val KEY_TEAM_FOLLOWS = PrefsRegistry.MatchSubscriptions.TEAM_FOLLOWS
    private val KEY_USER_OWNED = PrefsRegistry.MatchSubscriptions.USER_OWNED_ALERTS

    private var prefs: SharedPreferences? = null

    @Synchronized
    fun initialize(context: Context) {
        if (prefs != null) return
        prefs = context.getSharedPreferences(PrefsRegistry.PREFS_MATCH_SUBSCRIPTIONS, Context.MODE_PRIVATE)
    }

    /**
     * Follows the favourites' matches among [fixtures] and undoes team follows that no longer hold.
     * Called with no fixtures when the favourites change, which is enough to undo a removed team.
     */
    @Synchronized
    fun reconcile(fixtures: List<FollowFixture>, favourites: List<String>) {
        val store = prefs ?: return
        try {
            val follows = readFollows(store)
            val owned = readOwned(store)
            val plan = teamFollowPlan(fixtures, favourites, MatchSubscriptionManager.alertPrefs.value, follows, owned)
            if (plan.isEmpty) return
            val next = follows.toMutableMap()
            plan.handedOver.forEach { next.remove(it) }
            plan.unfollow.forEach { id ->
                MatchSubscriptionManager.setAlerts(id, MatchAlertPrefs.NONE)
                next.remove(id)
            }
            plan.follow.forEach { (id, teams) ->
                MatchSubscriptionManager.setAlerts(id, MatchAlertPrefs.DEFAULT)
                // Recorded only once it took: a follow that did not apply would otherwise read as
                // the user having switched it off, and never be tried again.
                if (MatchSubscriptionManager.alertsFor(id) == MatchAlertPrefs.DEFAULT) {
                    next[id] = TeamFollow(teams, MatchAlertPrefs.DEFAULT)
                }
            }
            val nextOwned = (owned + plan.handedOver).toList().takeLast(MAX_USER_OWNED)
            store.edit {
                putString(KEY_TEAM_FOLLOWS, AppJson.encodeToString(next))
                putString(KEY_USER_OWNED, AppJson.encodeToString(nextOwned))
            }
            Log.d(TAG, "Team follows: +${plan.follow.size} -${plan.unfollow.size} handed over ${plan.handedOver.size}")
        } catch (e: Exception) {
            // Alerts for a favourite's match quietly not arriving is the bug this exists to fix.
            Sentry.captureException(e)
        }
    }

    private fun readFollows(store: SharedPreferences): Map<String, TeamFollow> {
        val json = store.getString(KEY_TEAM_FOLLOWS, null) ?: return emptyMap()
        return AppJson.decodeFromString<Map<String, TeamFollow>>(json)
    }

    private fun readOwned(store: SharedPreferences): Set<String> {
        val json = store.getString(KEY_USER_OWNED, null) ?: return emptySet()
        return AppJson.decodeFromString<List<String>>(json).toCollection(LinkedHashSet())
    }
}

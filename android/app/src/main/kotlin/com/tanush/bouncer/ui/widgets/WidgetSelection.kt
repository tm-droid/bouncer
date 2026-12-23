package com.tanush.bouncer.ui.widgets

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.tanush.bouncer.data.AppJson
import com.tanush.bouncer.models.CricketMatch
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * The match each configured home-screen widget was told to show.
 *
 * [WidgetConfigurationActivity] used to save the choice under `selected_match_id_<widget id>` and
 * nothing ever read it back, so every widget showed the automatic match whatever was picked. The
 * choice lives here, in the Glance widget's own preference file, beside a snapshot of each chosen
 * match that [WidgetSnapshotSource.refresh] keeps current.
 */
object WidgetSelectionStore {

    private val SNAPSHOTS = MapSerializer(String.serializer(), WidgetSnapshot.serializer())

    fun selectedMatchId(context: Context, appWidgetId: Int): String? =
        prefs(context).getString(widgetSelectionKey(appWidgetId), null)

    /**
     * Pin [snapshot]'s match to the widget. The snapshot is stored with the choice so the widget
     * shows that match straight away rather than after the next refresh.
     */
    fun select(context: Context, appWidgetId: Int, snapshot: WidgetSnapshot) {
        val updated = readSnapshots(context) + (snapshot.matchId to snapshot)
        prefs(context).edit {
            putString(widgetSelectionKey(appWidgetId), snapshot.matchId)
            putString(KEY_SELECTED_SNAPSHOTS, AppJson.encodeToString(SNAPSHOTS, updated))
        }
        BouncerGlanceWidget.storesChanged()
    }

    /** Back to the automatic match for these widgets: chosen in settings, or removed. */
    fun clear(context: Context, appWidgetIds: IntArray) {
        prefs(context).edit { appWidgetIds.forEach { remove(widgetSelectionKey(it)) } }
        BouncerGlanceWidget.storesChanged()
    }

    /** Every match some widget is pinned to. */
    fun selectedMatchIds(context: Context): Set<String> = selectedIdsIn(prefs(context).all)

    /** What the widget should render, or null when it shows the automatic match. */
    fun selectedSnapshot(context: Context, appWidgetId: Int): WidgetSnapshot? {
        val matchId = selectedMatchId(context, appWidgetId) ?: return null
        return readSnapshots(context)[matchId]
    }

    fun readSnapshots(context: Context): Map<String, WidgetSnapshot> {
        val raw = prefs(context).getString(KEY_SELECTED_SNAPSHOTS, null) ?: return emptyMap()
        // Same tolerance as WidgetSnapshotStore.read: a snapshot written by an older build with a
        // different shape is dropped and rebuilt by the next refresh.
        return runCatching { AppJson.decodeFromString(SNAPSHOTS, raw) }.getOrDefault(emptyMap())
    }

    fun writeSnapshots(context: Context, snapshots: Map<String, WidgetSnapshot>) {
        prefs(context).edit { putString(KEY_SELECTED_SNAPSHOTS, AppJson.encodeToString(SNAPSHOTS, snapshots)) }
        BouncerGlanceWidget.storesChanged()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(BouncerGlanceWidget.PREF_NAME, Context.MODE_PRIVATE)
}

internal const val SELECTED_MATCH_KEY_PREFIX = "selected_match_id_"
internal const val KEY_SELECTED_SNAPSHOTS = "selected_snapshots_json"
private const val MAX_PICKER_MATCHES = 30

internal fun widgetSelectionKey(appWidgetId: Int): String = "$SELECTED_MATCH_KEY_PREFIX$appWidgetId"

/**
 * Keys that belong to the user's widget choices rather than to the automatic snapshot.
 * [WidgetSnapshotStore.clear] keeps them: "no live match right now" does not undo a choice.
 */
internal fun isWidgetSelectionKey(key: String): Boolean =
    key.startsWith(SELECTED_MATCH_KEY_PREFIX) || key == KEY_SELECTED_SNAPSHOTS

internal fun selectedIdsIn(entries: Map<String, *>): Set<String> =
    entries.filterKeys { it.startsWith(SELECTED_MATCH_KEY_PREFIX) }
        .values
        .filterIsInstance<String>()
        .filter { it.isNotBlank() }
        .toSet()

/**
 * The snapshots to keep for the pinned [ids]: a freshly [rebuilt] one where the caches still have
 * the match, else the last one written, so a match that has dropped out of every list keeps its
 * final score instead of blanking. Matches no widget is pinned to any more are dropped.
 */
internal fun resolveSelectedSnapshots(
    ids: Set<String>,
    rebuilt: Map<String, WidgetSnapshot>,
    previous: Map<String, WidgetSnapshot>,
): Map<String, WidgetSnapshot> =
    ids.mapNotNull { id -> (rebuilt[id] ?: previous[id])?.let { id to it } }.toMap()

/**
 * The matches the configuration screen offers: live ones first (in play before merely listed),
 * then upcoming, each match once, and only those with both sides named.
 */
internal fun widgetPickerMatches(live: List<CricketMatch>?, upcoming: List<CricketMatch>?): List<CricketMatch> =
    (live.orEmpty().sortedByDescending { it.isLive } + upcoming.orEmpty())
        .distinctBy { it.id }
        .filter { match -> match.teams.size >= 2 && match.teams.take(2).all { it.name.isNotBlank() } }
        .take(MAX_PICKER_MATCHES)

/** What the Glance widget draws, from a snapshot or from its legacy keys. */
internal data class GlanceMatchView(
    val matchId: String?,
    val team1Name: String?,
    val team1Score: String?,
    val team2Name: String?,
    val team2Score: String?,
    val matchStatus: String?,
    val isLive: Boolean,
    val winProbability: Float,
    val recentBalls: String?,
    val battingPair: String?,
    val currentBowler: String?,
)

/** The same projection [WidgetSnapshotStore.write] makes into the Glance widget's keys. */
internal fun glanceViewOf(snapshot: WidgetSnapshot): GlanceMatchView = GlanceMatchView(
    matchId = snapshot.matchId.takeIf { it.isNotBlank() },
    team1Name = snapshot.team1Abbr.takeIf { it.isNotBlank() },
    team1Score = snapshot.team1Score,
    team2Name = snapshot.team2Abbr.takeIf { it.isNotBlank() },
    team2Score = snapshot.team2Score,
    matchStatus = snapshot.statusText,
    isLive = snapshot.isLive,
    winProbability = snapshot.winProbability ?: NO_WIN_PROBABILITY,
    recentBalls = snapshot.recentBalls,
    battingPair = snapshot.battingPair,
    currentBowler = snapshot.currentBowler,
)

/** The automatic match, from the keys [WidgetSnapshotStore.write] fills. */
internal fun glanceViewOf(prefs: SharedPreferences): GlanceMatchView = GlanceMatchView(
    matchId = prefs.getString("match_id", null)?.takeIf { it.isNotBlank() },
    team1Name = prefs.getString("team1_name", null),
    team1Score = prefs.getString("team1_score", null),
    team2Name = prefs.getString("team2_name", null),
    team2Score = prefs.getString("team2_score", null),
    matchStatus = prefs.getString("match_status", "No matches"),
    isLive = prefs.getBoolean("is_live", false),
    winProbability = prefs.getFloat("win_prob", NO_WIN_PROBABILITY),
    recentBalls = prefs.getString("recent_balls", null),
    battingPair = prefs.getString("batting_pair", null),
    currentBowler = prefs.getString("current_bowler", null),
)

/** The renderers' "no bar to draw" value; see [WidgetSnapshotStore.write]. */
private const val NO_WIN_PROBABILITY = 0.5f

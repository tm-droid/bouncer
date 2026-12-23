package com.tanush.bouncer.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tanush.bouncer.data.AppResult
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.failureKindOf
import com.tanush.bouncer.data.report
import com.tanush.bouncer.data.repository.SeriesDiskCache
import com.tanush.bouncer.data.repository.SeriesStore
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.SeriesMatchDay
import com.tanush.bouncer.models.SeriesStats
import com.tanush.bouncer.network.SeriesDetailScraper
import io.sentry.Sentry
import io.sentry.SentryLevel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One tab's load state. Empty is a real answer — a series with no fixtures listed yet. */
sealed interface SeriesTabState<out T> {
    data object Loading : SeriesTabState<Nothing>
    /**
     * @param savedAtMs when [data] was put on disk, while it is a saved copy still being refreshed or
     *   whose refresh failed; null for what was just fetched.
     */
    data class Loaded<T>(val data: T, val savedAtMs: Long? = null) : SeriesTabState<T>
    data object Empty : SeriesTabState<Nothing>
    data class Error(val kind: FailureKind) : SeriesTabState<Nothing>
}

/**
 * What the schedule shows once a fetch has answered with [days]. Cricbuzz sometimes answers 200
 * with no data on the page; a schedule that had matches a moment ago has not lost them and stays.
 */
private fun scheduleAfter(
    current: SeriesTabState<List<SeriesMatchDay>>,
    days: List<SeriesMatchDay>,
    live: List<CricketMatch>,
): SeriesTabState<List<SeriesMatchDay>> = when {
    days.isNotEmpty() -> SeriesTabState.Loaded(overlayLive(days, live))
    current is SeriesTabState.Loaded -> current
    else -> SeriesTabState.Empty
}

/** [days] with every match under way, or finished since, brought up to date from [matches]. */
internal fun overlayLive(days: List<SeriesMatchDay>, matches: List<CricketMatch>): List<SeriesMatchDay> {
    // Only a started match can say more than the schedule does; a fixture's row is the schedule's own.
    val started = matches.filter { it.isLive || it.isCompleted }.associateBy { it.id }
    if (days.none { day -> day.matches.any { it.id in started } }) return days
    return days.map { day ->
        day.copy(matches = day.matches.map { row -> started[row.id]?.let { withLiveScore(row, it) } ?: row })
    }
}

/**
 * [live]'s score and status on [scheduled]'s row. What the match is (its title, ground, dates and
 * crests) stays the schedule's, because the server's Live list has no ground and only the bundled
 * crests. The sides keep [live]'s order, which the win probability is written against. A match the
 * schedule already has as finished is left alone, so a saved row cannot reopen it.
 */
private fun withLiveScore(scheduled: CricketMatch, live: CricketMatch): CricketMatch {
    if (scheduled.isCompleted) return scheduled
    val row = withCarriedOverDetails(live, scheduled)
    return row.copy(
        seriesId = scheduled.seriesId,
        seriesName = scheduled.seriesName,
        matchTitle = scheduled.matchTitle,
        matchDesc = scheduled.matchDesc,
        matchType = scheduled.matchType,
        venue = scheduled.venue.ifBlank { row.venue },
        date = scheduled.date,
        matchTime = scheduled.matchTime,
        startDateMs = scheduled.startDateMs ?: row.startDateMs,
        category = scheduled.category,
        competitionType = scheduled.competitionType,
        gender = scheduled.gender,
        teams = row.teams.ifEmpty { scheduled.teams },
        score = row.score ?: scheduled.score,
    )
}

/**
 * A series' Schedule and Stats tabs.
 *
 * Schedule loads with the screen; Stats loads the first time its tab is opened, and each stat type
 * is kept once fetched, so flicking between Most Runs and Most Wickets fetches each once. Formats
 * need no fetch at all: one stats page carries every format's table.
 */
class SeriesDetailViewModel(
    private val scraper: SeriesDetailScraper = SeriesDetailScraper(),
    private val store: SeriesStore = SeriesDiskCache,
) : ViewModel() {

    private val _schedule = MutableStateFlow<SeriesTabState<List<SeriesMatchDay>>>(SeriesTabState.Loading)
    val schedule: StateFlow<SeriesTabState<List<SeriesMatchDay>>> = _schedule.asStateFlow()

    private val _stats = MutableStateFlow<SeriesTabState<SeriesStats>>(SeriesTabState.Loading)
    val stats: StateFlow<SeriesTabState<SeriesStats>> = _stats.asStateFlow()

    /** The stat type on screen; null until the first stats page names its default. */
    private val _selectedStatType = MutableStateFlow<String?>(null)
    val selectedStatType: StateFlow<String?> = _selectedStatType.asStateFlow()

    private val _selectedFormat = MutableStateFlow<String?>(null)
    val selectedFormat: StateFlow<String?> = _selectedFormat.asStateFlow()

    /** A refresh over a schedule already on screen; the first load is [SeriesTabState.Loading]. */
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** Why the last refresh failed, while the schedule from before it is still shown. */
    private val _refreshFailure = MutableStateFlow<FailureKind?>(null)
    val refreshFailure: StateFlow<FailureKind?> = _refreshFailure.asStateFlow()

    private var seriesId: String? = null
    private var liveMatches: StateFlow<List<CricketMatch>> = MutableStateFlow(emptyList())
    private var scheduleJob: Job? = null
    private var overlayJob: Job? = null
    private val statsByType = mutableMapOf<String, SeriesStats>()
    private var statsJob: Job? = null
    private var statsRequested = false
    private var driftReported = false

    /**
     * @param liveMatches every match the app has fetched lately, kept current by its own poll. The
     *   schedule is fetched once per open, so without it a match in progress kept the score it had
     *   then. Not the lists saved hours ago, whose scores are older than the schedule's own.
     */
    fun load(seriesId: String, liveMatches: StateFlow<List<CricketMatch>>) {
        if (seriesId == this.seriesId) return
        this.seriesId = seriesId
        this.liveMatches = liveMatches
        _schedule.value = SeriesTabState.Loading
        _refreshFailure.value = null
        overlayJob?.cancel()
        // Folded into the schedule rather than drawn over it: a match leaves the Live list when it
        // ends, and its row must keep the last score seen instead of falling back to an older one.
        overlayJob = viewModelScope.launch {
            liveMatches.collect { matches ->
                _schedule.update { if (it is SeriesTabState.Loaded) it.copy(data = overlayLive(it.data, matches)) else it }
            }
        }
        statsByType.clear()
        statsRequested = false
        loadSchedule(seriesId)
    }

    /** Fetches the schedule again. One already loaded stays on screen, whatever the fetch says. */
    fun refreshSchedule() {
        val id = seriesId ?: return
        if (scheduleJob?.isActive == true) {
            // Pulled while a saved copy is being replaced: that fetch is this refresh, so it shows as one.
            _isRefreshing.value = _schedule.value is SeriesTabState.Loaded
            return
        }
        if (_schedule.value !is SeriesTabState.Loaded) _schedule.value = SeriesTabState.Loading
        loadSchedule(id)
    }

    /** Called when the Stats tab is shown; fetches the default stat type once. */
    fun ensureStats() {
        if (statsRequested) return
        statsRequested = true
        loadStats(_selectedStatType.value)
    }

    fun retryStats() = loadStats(_selectedStatType.value)

    fun selectStatType(value: String) {
        if (value == _selectedStatType.value && _stats.value is SeriesTabState.Loaded) return
        _selectedStatType.value = value
        val cached = statsByType[value]
        if (cached != null) show(cached) else loadStats(value)
    }

    fun selectFormat(format: String) {
        _selectedFormat.value = format
    }

    private fun loadSchedule(seriesId: String) {
        scheduleJob?.cancel()
        _isRefreshing.value = _schedule.value is SeriesTabState.Loaded
        scheduleJob = viewModelScope.launch {
            if (_schedule.value !is SeriesTabState.Loaded) {
                store.savedSchedule(seriesId, liveMatches.value)?.let { _schedule.value = it }
            }
            val hasSchedule = _schedule.value is SeriesTabState.Loaded
            when (val result = scraper.fetchSchedule(seriesId)) {
                is AppResult.Success -> {
                    _refreshFailure.value = FailureKind.Server.takeIf { hasSchedule && result.data.isEmpty() }
                    _schedule.value = scheduleAfter(_schedule.value, result.data, liveMatches.value)
                    reportStatsDriftIfAny()
                    store.writeSchedule(seriesId, result.data)
                }
                is AppResult.Error -> {
                    result.report()
                    val kind = failureKindOf(result.exception)
                    if (hasSchedule) _refreshFailure.value = kind else _schedule.value = SeriesTabState.Error(kind)
                }
                AppResult.Loading -> Unit
            }
            _isRefreshing.value = false
        }
    }

    private fun loadStats(statType: String?) {
        val id = seriesId ?: return
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            _stats.value = SeriesTabState.Loading
            when (val result = scraper.fetchStats(id, statType)) {
                is AppResult.Success -> {
                    val stats = result.data
                    val type = stats.selectedType.ifEmpty { statType.orEmpty() }
                    if (type.isNotEmpty()) statsByType[type] = stats
                    if (_selectedStatType.value == null && type.isNotEmpty()) _selectedStatType.value = type
                    show(stats)
                    reportStatsDriftIfAny()
                }
                is AppResult.Error -> {
                    result.report()
                    _stats.value = SeriesTabState.Error(failureKindOf(result.exception))
                }
                AppResult.Loading -> Unit
            }
        }
    }

    private fun show(stats: SeriesStats) {
        val formats = stats.tables.map { it.format }
        // Keep the format the reader picked if this stat type has it too.
        if (_selectedFormat.value !in formats) {
            _selectedFormat.value = stats.defaultFormat ?: formats.firstOrNull()
        }
        // A stat type with no qualifying players ("Most Nineties") still has a menu to pick another
        // from, so only a page with neither a menu nor a row is empty.
        val nothing = stats.types.isEmpty() && stats.tables.all { it.rows.isEmpty() }
        _stats.value = if (nothing) SeriesTabState.Empty else SeriesTabState.Loaded(stats)
    }

    /**
     * No stats is normal for a series that has not started, and is the page shape a parser drift
     * would also produce. Played matches on the schedule tell the two apart.
     */
    private fun reportStatsDriftIfAny() {
        val days = (_schedule.value as? SeriesTabState.Loaded)?.data ?: return
        if (_stats.value != SeriesTabState.Empty || driftReported) return
        val played = days.any { day -> day.matches.any { it.info.equals("Complete", ignoreCase = true) } }
        if (played) {
            driftReported = true
            Sentry.captureMessage("Series $seriesId has completed matches but no stats parsed", SentryLevel.WARNING)
        }
    }
}

/** The schedule from the last visit, with whatever is live now, to show while Cricbuzz's page is fetched. */
private suspend fun SeriesStore.savedSchedule(
    seriesId: String,
    live: List<CricketMatch>,
): SeriesTabState.Loaded<List<SeriesMatchDay>>? =
    readSchedule(seriesId)?.let { SeriesTabState.Loaded(overlayLive(it.data, live), it.savedAtMs) }

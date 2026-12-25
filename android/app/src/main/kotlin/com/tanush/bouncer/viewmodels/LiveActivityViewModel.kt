package com.tanush.bouncer.viewmodels

import com.tanush.bouncer.network.isUpstreamOutage
import com.tanush.bouncer.network.isReportableScrapeFailure
import com.tanush.bouncer.network.HttpClientProvider
import com.tanush.bouncer.services.backoffDelayMs
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.utils.bouncerExceptionHandler
import com.tanush.bouncer.data.CricBuzzMatchRepository
import com.tanush.bouncer.data.MatchRepository
import com.tanush.bouncer.data.PlayedMatchIndex
import com.tanush.bouncer.data.remote.WinProbabilityStore
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.failureKindOf
import com.tanush.bouncer.network.CricBuzzUrls
import com.tanush.bouncer.network.MatchListUnavailableException
import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryLogLevel
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The home screen's "All" status: not a Cricbuzz endpoint, a union of the three that are.
 *
 * It used to be a chip that mapped to "Live" — so tapping it moved the highlight to Live and
 * changed nothing, which reads as a dead control. The All matches screen dropped the chip
 * rather than fix it; this makes it mean what it says.
 */
internal const val STATUS_ALL = "All"

/** The statuses that have a URL of their own, in the order "All" presents them. */
private val FETCHABLE_STATUSES =
    listOf(MatchCacheService.LIVE, MatchCacheService.UPCOMING, MatchCacheService.RECENT)

/** Which statuses a selection has to fetch and poll. Only "All" needs more than itself. */
internal fun statusesToFetch(status: String): List<String> =
    if (status == STATUS_ALL) FETCHABLE_STATUSES else listOf(status)

/**
 * The cached list a selection should render, or null when nothing is cached for it yet.
 *
 * Null is the caller's "not ready" path everywhere, so "All" returns null until at least one of
 * the three has landed rather than briefly emitting an empty list over a populated one.
 *
 * A match just finished can be in Live and Recent at once. The finished copy is the later one: taking
 * Live's showed a match with its result known as still live.
 */
internal fun matchesForStatus(
    cache: Map<String, List<CricketMatch>>,
    status: String,
): List<CricketMatch>? {
    if (status != STATUS_ALL) return cache[status]
    val parts = FETCHABLE_STATUSES.mapNotNull(cache::get)
    if (parts.isEmpty()) return null
    return parts.flatten().groupBy { it.id }.values
        .map { copies -> copies.singleOrNull() ?: copies.firstOrNull { it.isCompleted } ?: copies.first() }
}

/**
 * Whether a failed background poll over a non-empty list should be surfaced as the stale-data banner.
 * A list still seeded from disk is stale by definition. A list fetched this session is only stale
 * when the device is offline: a one-off server blip over fresh scores stays quiet, but offline the
 * scores stop moving and the banner (with its saved-at time) is the only offline signal Home shows.
 */
internal fun pollFailureNeedsBanner(statusIsFresh: Boolean, onScreen: Boolean, kind: FailureKind): Boolean =
    onScreen && (!statusIsFresh || kind == FailureKind.Offline)

/** Whether a list on screen under [selected] is still the one saved hours ago because its own fetch failed. */
internal fun savedListStillFailing(selected: String, saved: Set<String>, failed: Set<String>): Boolean =
    statusesToFetch(selected).any { it in saved && it in failed }

/**
 * How the three lists stand together, for a screen that reads [LiveActivityViewModel.allMatches]
 * rather than one status. [failure] is why at least one list is missing or stale, so an empty
 * result can be told from one that could not be loaded.
 */
data class AllStatusesLoad(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val failure: FailureKind? = null,
)

/** Offline explains the others: a device with no network cannot learn anything about the server. */
internal fun worstFailure(failures: Collection<FailureKind>): FailureKind? =
    failures.firstOrNull { it == FailureKind.Offline } ?: failures.firstOrNull()

/**
 * What the list says when it could not load. Never the exception's own text: that read
 * "Unable to resolve host www.cricbuzz.com" or an SSL class name to someone wanting a score.
 */
internal fun loadFailureMessage(e: Throwable): String = when {
    HttpClientProvider.isConnectivityException(e) -> "No internet connection. Check your network and try again."
    isUpstreamOutage(e) -> "Cricbuzz isn't responding right now. Pull to refresh to try again."
    else -> "Couldn't load matches. Pull to refresh to try again."
}

sealed class LoadingState {
    object Idle : LoadingState()
    object Refreshing : LoadingState()
    data class Error(val message: String, val kind: FailureKind = FailureKind.Unknown) : LoadingState()
}

/**
 * @param readPublishedLive the server's Live list. Home reads it instead of scraping Cricbuzz; the
 *   scrape through [matchRepository] is the fallback when it is missing or stale (see
 *   [LiveListLoader]). Upcoming and Recent are still scraped, once a minute at most.
 */
class LiveActivityViewModel(
    private val matchRepository: MatchRepository = CricBuzzMatchRepository(),
    readPublishedLive: suspend () -> PublishedLiveList? = { readPublishedLiveList() },
    private val nowMs: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    companion object {
        private const val TAG = "LiveActivityViewModel"
        private const val MIN_MANUAL_REFRESH_INTERVAL_MS = 10_000L
        // While anyone watches a match the server rewrites the Live list every 20 to 60 s, and
        // otherwise the phone scrapes it, at most this often. This was 6 s when every poll scraped Cricbuzz's whole page on the phone.
        private const val LIVE_POLL_INTERVAL_MS = 30_000L
        private const val SLOW_POLL_INTERVAL_MS = 60_000L
        private const val DEFAULT_POLL_INTERVAL_MS = 30_000L
        private const val MAX_BACKOFF_MULTIPLIER = 4
        private const val FAILURE_REPORT_THRESHOLD = 3
        private const val CACHED_DATA_MESSAGE = "Showing cached data — couldn't reach server"
    }

    private val _selectedStatus = MutableStateFlow(MatchCacheService.LIVE)
    val selectedStatus: StateFlow<String> = _selectedStatus.asStateFlow()

    private val _selectedCompetitionType = MutableStateFlow("All")
    val selectedCompetitionType: StateFlow<String> = _selectedCompetitionType.asStateFlow()

    private val _selectedGender = MutableStateFlow("All")
    val selectedGender: StateFlow<String> = _selectedGender.asStateFlow()

    private val _currentMatches = MutableStateFlow<List<CricketMatch>>(emptyList())
    val currentMatches: StateFlow<List<CricketMatch>> = _currentMatches.asStateFlow()

    /**
     * The selected status's list before the competition and gender filters. All matches reads
     * this: it used to read [currentMatches], so a filter chosen on Home narrowed a screen that
     * has no control for it and nothing to say it was applied.
     */
    private val _statusMatches = MutableStateFlow<List<CricketMatch>>(emptyList())
    val statusMatches: StateFlow<List<CricketMatch>> = _statusMatches.asStateFlow()

    private val _allMatchesForHome = MutableStateFlow<List<CricketMatch>>(emptyList())
    val allMatchesForHome: StateFlow<List<CricketMatch>> = _allMatchesForHome.asStateFlow()

    /**
     * Every cached match across Live, Upcoming and Recent, with no filter applied. Search reads
     * this: it used to get [currentMatches], which Home's status, type and gender filters had
     * already narrowed, so a women's match or last week's result was unfindable from the wrong tab.
     */
    private val _allMatches = MutableStateFlow<List<CricketMatch>>(emptyList())
    val allMatches: StateFlow<List<CricketMatch>> = _allMatches.asStateFlow()

    /**
     * [allMatches] without the [savedLists]: what may be acted on, not only shown. A list saved hours
     * ago can still call a finished match live, and following that match subscribes to nothing.
     */
    private val _currentLists = MutableStateFlow<List<CricketMatch>>(emptyList())
    val currentLists: StateFlow<List<CricketMatch>> = _currentLists.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _loadingState = MutableStateFlow<LoadingState>(LoadingState.Idle)
    val loadingState: StateFlow<LoadingState> = _loadingState.asStateFlow()

    private val _allStatuses = MutableStateFlow(AllStatusesLoad())
    val allStatuses: StateFlow<AllStatusesLoad> = _allStatuses.asStateFlow()

    private var lastManualRefreshMs = 0L
    private var lastAllRefreshMs = 0L

    private val cachedMatches = mutableMapOf<String, List<CricketMatch>>()

    // Statuses fetched this session. [cachedMatches] also holds lists seeded from disk at start,
    // so "has an entry" no longer means "has been fetched".
    private val freshStatuses = mutableSetOf<String>()

    /**
     * Lists on screen that were saved over an hour ago and have not been fetched since, by status,
     * with when each was saved. Home says so above them; anything that acts on a match (following a
     * favourite's fixtures) reads [currentLists] instead.
     */
    private val _savedLists = MutableStateFlow<Map<String, Long>>(emptyMap())
    val savedLists: StateFlow<Map<String, Long>> = _savedLists.asStateFlow()

    /** The fetch running for a status. A poll tick, a resume and a pull landing together share it. */
    private val inFlight = ConcurrentHashMap<String, Deferred<Unit>>()
    // Statuses a fetch has answered for this session, well or badly, and why the bad ones failed.
    private val attemptedStatuses = mutableSetOf<String>()
    private val statusFailures = mutableMapOf<String, FailureKind>()
    private val pollingTasks = ConcurrentHashMap<String, Job>()
    @Volatile private var isPollingActive = false
    private var hasCompletedInitialFetch = false
    private var initialFetchJob: Job? = null
    private val consecutiveFailures = mutableMapOf<String, Int>()

    private val liveListLoader = LiveListLoader(
        readPublished = readPublishedLive,
        scrape = {
            matchRepository.fetchLiveMatches(CricBuzzUrls.urlForStatus(MatchCacheService.LIVE), MatchCacheService.LIVE)
        },
        nowMs = nowMs,
    )

    init {
        startPolling(forceInitialFetch = true)
    }

    private fun breadcrumb(
        category: String,
        message: String,
        level: SentryLevel = SentryLevel.INFO,
        data: Map<String, Any?> = emptyMap(),
    ) {
        Sentry.addBreadcrumb(Breadcrumb().apply {
            this.category = category
            this.message = message
            this.level = level
            data.forEach { (k, v) -> setData(k, v) }
        })
    }

    // Whether a list of live scores is on screen. Becoming visible fetches at once rather than
    // waiting out the current tick; off screen the list is still kept current once a minute.
    private var liveListVisible = true

    fun setLiveListVisible(visible: Boolean) {
        if (liveListVisible == visible) return
        liveListVisible = visible
        if (!isPollingActive) return
        // The running loop is asleep on the old interval; restart it on the new one.
        pollingTasks.remove(MatchCacheService.LIVE)?.cancel()
        startPollingForStatus(MatchCacheService.LIVE)
        if (visible) runFastResumeFetch()
    }

    private fun getPollingInterval(status: String): Long = when (status) {
        MatchCacheService.LIVE -> if (liveListVisible) LIVE_POLL_INTERVAL_MS else SLOW_POLL_INTERVAL_MS
        MatchCacheService.UPCOMING, MatchCacheService.RECENT -> SLOW_POLL_INTERVAL_MS
        else -> DEFAULT_POLL_INTERVAL_MS
    }

    fun refreshMatches() {
        val now = System.currentTimeMillis()
        if (_isRefreshing.value || (now - lastManualRefreshMs) < MIN_MANUAL_REFRESH_INTERVAL_MS) return
        lastManualRefreshMs = now
        viewModelScope.launch(bouncerExceptionHandler) {
            breadcrumb("user.action", "Manual refresh triggered")
            _isRefreshing.value = true
            _loadingState.value = LoadingState.Refreshing
            fetchMatchesInternal()
            _isRefreshing.value = false
            // fetchMatchesInternal sets Error on failure — don't clobber it with Idle,
            // or the refresh failure is never surfaced to the UI.
            if (_loadingState.value == LoadingState.Refreshing) {
                _loadingState.value = LoadingState.Idle
            }
        }
    }

    /**
     * [refreshMatches] for all three lists at once, whichever tab Home is on: a team page draws on
     * every one of them. Repeating it within [MIN_MANUAL_REFRESH_INTERVAL_MS] does nothing unless
     * the last attempt failed, so a retry is never swallowed.
     */
    fun refreshAllStatuses() {
        val now = System.currentTimeMillis()
        val load = _allStatuses.value
        val tooSoon = load.failure == null && now - lastAllRefreshMs < MIN_MANUAL_REFRESH_INTERVAL_MS
        if (load.isRefreshing || tooSoon) return
        lastAllRefreshMs = now
        viewModelScope.launch(bouncerExceptionHandler) {
            breadcrumb("user.action", "Manual refresh of every status triggered")
            _allStatuses.update { it.copy(isRefreshing = true) }
            try {
                coroutineScope { FETCHABLE_STATUSES.forEach { status -> launch { refreshStatus(status) } } }
            } finally {
                _allStatuses.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private suspend fun refreshStatus(status: String) {
        try {
            updateMatches(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            breadcrumb("data.error", "Could not refresh $status: ${e.message}", SentryLevel.WARNING)
            // The scraper has already reported what it could not fetch.
            if (e !is MatchListUnavailableException && isReportableScrapeFailure(e)) Sentry.captureException(e)
            // Asked for by hand, so said even over a list fetched moments ago.
            recordFailure(status, failureKindOf(e))
        }
    }

    /** Keeps the reason already known when the new one says nothing. */
    private fun recordFailure(status: String, kind: FailureKind) {
        if (kind != FailureKind.Unknown || status !in statusFailures) statusFailures[status] = kind
        publishAllStatuses()
    }

    private fun publishAllStatuses() {
        _allStatuses.update {
            it.copy(
                isLoading = !attemptedStatuses.containsAll(FETCHABLE_STATUSES),
                failure = worstFailure(statusFailures.values),
            )
        }
    }

    fun setAndFetchMatches(status: String) {
        breadcrumb("user.action", "Status changed to: $status")
        _selectedStatus.value = status
        val held = matchesForStatus(cachedMatches, status)
        // Emptied too when there is nothing yet: the last tab's matches stood in for this one's.
        filterAndEmitMatches(held.orEmpty())

        val missing = statusesToFetch(status).filterNot(freshStatuses::contains)
        if (missing.isNotEmpty()) {
            if (held == null) _isLoading.value = true
            viewModelScope.launch(bouncerExceptionHandler) {
                showFailures(updateAll(missing))
                if (_selectedStatus.value == status) _isLoading.value = false
            }
        }

        startPolling()
    }

    fun setCompetitionType(type: String) {
        if (_selectedCompetitionType.value == type) return
        breadcrumb("user.action", "Competition type changed to: $type")
        _selectedCompetitionType.value = type
        matchesForStatus(cachedMatches, _selectedStatus.value)?.let { filterAndEmitMatches(it) }
    }

    private var filtersRestored = false

    /**
     * Applies the saved filters, once per ViewModel. Home used to re-apply the onboarding choice
     * every time it entered composition, which undid whatever the menu had been set to since.
     */
    fun restoreFilters(type: String, gender: String) {
        if (filtersRestored) return
        filtersRestored = true
        setCompetitionType(type)
        setGender(gender)
    }

    fun setGender(gender: String) {
        if (_selectedGender.value == gender) return
        breadcrumb("user.action", "Gender filter changed to: $gender")
        _selectedGender.value = gender
        matchesForStatus(cachedMatches, _selectedStatus.value)?.let { filterAndEmitMatches(it) }
    }

    /**
     * Resolve a match by id across ALL cached statuses (Live/Upcoming/Recent), not just the
     * currently-selected tab. Deep links / notification taps carry only a matchId and must not
     * depend on which tab or type/gender filter is active. Falls back to the emitted list.
     */
    fun findMatchById(id: String): CricketMatch? =
        cachedMatches.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }
            ?: _currentMatches.value.firstOrNull { it.id == id }

    /**
     * [findMatchById], waiting for what has not loaded yet. An alert tapped on a cold start
     * arrives before the first fetch, and one tapped after its match ended names a match that is
     * on Recent, which Home may never have fetched this session.
     */
    suspend fun resolveMatch(id: String): CricketMatch? {
        findMatchById(id)?.let { return it }
        initialFetchJob?.join()
        findMatchById(id)?.let { return it }
        updateAll(FETCHABLE_STATUSES.filterNot(freshStatuses::contains)).forEach { (status, e) ->
            breadcrumb("deeplink.resolve", "Could not load $status: ${e.message}")
        }
        return findMatchById(id)
    }

    private fun filterAndEmitMatches(matches: List<CricketMatch>) {
        if (_statusMatches.value != matches) _statusMatches.value = matches
        val type = _selectedCompetitionType.value
        val gender = _selectedGender.value

        val filtered = matches.filter { match ->
            val typeMatch = type == "All" || match.competitionType == type
            val genderMatch = gender == "All" || match.gender == gender
            typeMatch && genderMatch
        }
        if (_currentMatches.value != filtered) {
            _currentMatches.value = filtered
        }
    }

    fun startPolling(forceInitialFetch: Boolean = false) {
        Log.d(TAG, "Starting poll for updates")
        val wasPollingActive = isPollingActive
        isPollingActive = true

        cancelNonLivePollingTasks()
        ensurePollingForCurrentStatuses()

        val shouldRunInitialFetch = forceInitialFetch || !hasCompletedInitialFetch
        when {
            shouldRunInitialFetch && initialFetchJob?.isActive != true -> runInitialFetch()
            !wasPollingActive -> runFastResumeFetch()
        }
    }

    private fun cancelNonLivePollingTasks() {
        // Cancel only non-live polling tasks; live polling persists across status changes.
        pollingTasks.entries.removeAll { (status, job) ->
            if (status != MatchCacheService.LIVE) {
                Log.d(TAG, "Cancelling polling task for $status")
                job.cancel()
                true
            } else false
        }
    }

    private fun ensurePollingForCurrentStatuses() {
        if (!pollingTasks.containsKey(MatchCacheService.LIVE)) {
            startPollingForStatus(MatchCacheService.LIVE)
        }
        statusesToFetch(_selectedStatus.value)
            .filter { it != MatchCacheService.LIVE && !pollingTasks.containsKey(it) }
            .forEach { startPollingForStatus(it) }
    }

    private fun runInitialFetch() {
        initialFetchJob = viewModelScope.launch(bouncerExceptionHandler) {
            _isLoading.value = _currentMatches.value.isEmpty()
            // Concurrently, and loading ends with the status on screen. In sequence, an evening
            // with no live cricket showed the skeleton for all three scrapes before the empty state.
            // The selected status goes first: the saved lists are read one at a time, and the one
            // about to be looked at should not wait for the other two to decode.
            coroutineScope {
                val shown = statusesToFetch(_selectedStatus.value)
                (shown + FETCHABLE_STATUSES).distinct().forEach { status ->
                    launch {
                        seedFromDisk(status)
                        fetchInitial(status)
                    }
                }
            }
            _isLoading.value = false
            hasCompletedInitialFetch = true
        }
    }

    private suspend fun fetchInitial(status: String) {
        try {
            updateMatches(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handlePollFailure(status, e)
        }
        if (status == _selectedStatus.value) _isLoading.value = false
    }

    /**
     * Paints the list this device saved on its last poll, before any request has answered. They
     * were written on every poll and read only after a failure, so a cold start showed a skeleton
     * until Cricbuzz's page had been downloaded and parsed.
     */
    private suspend fun seedFromDisk(status: String) {
        if (status in cachedMatches) return
        val saved = MatchCacheService.getOfflineMatches(status, MatchCacheService.LAUNCH_SEED_MAX_AGE_MS)
        // A fetch may have landed while the file was being read.
        if (saved.isNullOrEmpty() || status in cachedMatches) return
        val savedAt = MatchCacheService.savedAtMs(listOf(status))
        if (savedAt != null && nowMs() - savedAt > MatchCacheService.DISK_CACHE_MAX_AGE_MS) {
            _savedLists.update { it + (status to savedAt) }
        }
        cachedMatches[status] = saved
        publish(status)
        if (_currentMatches.value.isNotEmpty()) _isLoading.value = false
    }

    private fun runFastResumeFetch() {
        // Fast resume path to avoid waiting for the next polling tick.
        val targets = (listOf(MatchCacheService.LIVE) + statusesToFetch(_selectedStatus.value)).distinct()
        viewModelScope.launch(bouncerExceptionHandler) {
            showFailures(updateAll(targets))
        }
    }

    /**
     * Puts a failure over a list on screen that has not been fetched this session, which otherwise
     * went on saying "Updating…" until the next poll. A fetched list keeps the poll's own rules.
     */
    private suspend fun showFailures(failures: Map<String, Exception>) {
        failures.filterKeys { it !in freshStatuses && statusIsOnScreen(it) }
            .forEach { (status, e) -> handlePollFailure(status, e) }
    }

    fun stopPolling() {
        Log.d(TAG, "Stopping all polling tasks")
        isPollingActive = false
        initialFetchJob?.cancel()
        initialFetchJob = null
        pollingTasks.forEach { (status, job) ->
            Log.d(TAG, "Cancelling polling task for $status")
            job.cancel()
        }
        pollingTasks.clear()
    }

    private fun startPollingForStatus(status: String) {
        Log.d(TAG, "Starting polling task for $status")
        val job = viewModelScope.launch(bouncerExceptionHandler) {
            while (isPollingActive) {
                try {
                    awaitNextPollTick(status)
                    if (!isPollingActive) break
                    runPollIteration(status)
                    onPollSuccess(status)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    handlePollFailure(status, e)
                }
            }
        }
        pollingTasks[status] = job
    }

    private suspend fun awaitNextPollTick(status: String) {
        val base = getPollingInterval(status)
        val failures = consecutiveFailures[status] ?: 0
        // On the happy path this is the plain poll interval. After a failure it becomes the shared
        // jittered exponential backoff, which is the third of three retry schemes this codebase
        // had: the one here was *linear*, capped at 5x, and completely unjittered — so every
        // device that failed on the same upstream blip retried in lockstep, which is the load
        // pattern most likely to keep it failing.
        val interval = if (failures == 0) {
            base
        } else {
            backoffDelayMs(
                attempt = failures,
                baseMs = base,
                maxMs = base * (MAX_BACKOFF_MULTIPLIER + 1),
            ).coerceAtLeast(base)
        }
        Log.d(TAG, "Waiting $interval ms before next update for $status (failures: $failures)")
        delay(interval)
    }

    private suspend fun runPollIteration(status: String) {
        if (status == MatchCacheService.LIVE) {
            updateMatches(status)
        } else if (!MatchCacheService.isCacheValid(status)) {
            updateMatches(status)
        }
    }

    private fun onPollSuccess(status: String) {
        consecutiveFailures[status] = 0
        // One state for every list: Live answering says nothing about a saved Upcoming list whose own
        // fetch failed, and clearing it swapped the banner for "Updating…" with nothing under way.
        val stillFailing = savedListStillFailing(_selectedStatus.value, _savedLists.value.keys, statusFailures.keys)
        if (_loadingState.value is LoadingState.Error && !stillFailing) {
            _loadingState.value = LoadingState.Idle
        }
    }

    private suspend fun handlePollFailure(status: String, e: Exception) {
        val failures = (consecutiveFailures[status] ?: 0) + 1
        consecutiveFailures[status] = failures
        Log.e(TAG, "Error in polling loop for $status (failure #$failures)", e)

        breadcrumb(
            category = "polling.error",
            message = "Polling failed for status: $status (attempt #$failures)",
            level = SentryLevel.WARNING,
            data = mapOf("status" to status, "failure_count" to failures),
        )
        Sentry.metrics().count("live.poll.error", 1.0)
        Sentry.logger().log(SentryLogLevel.WARN, "Polling failure #%s for %s", failures.toString(), status)

        // Suppress until 3 consecutive failures to reduce noise. The scraper has already reported
        // what it could not fetch, and an offline device is not an error.
        if (failures >= FAILURE_REPORT_THRESHOLD && e !is MatchListUnavailableException) Sentry.captureException(e)

        if (_currentMatches.value.isEmpty()) {
            applyOfflineFallback(status, e)
        } else if (pollFailureNeedsBanner(status in freshStatuses, statusIsOnScreen(status), failureKindOf(e))) {
            _loadingState.value = LoadingState.Error(CACHED_DATA_MESSAGE, failureKindOf(e))
        }
    }

    private fun statusIsOnScreen(status: String): Boolean =
        _selectedStatus.value.let { it == status || it == STATUS_ALL }

    private suspend fun applyOfflineFallback(status: String, e: Exception) {
        val offline = MatchCacheService.getOfflineMatches(status)
        _loadingState.value = if (!offline.isNullOrEmpty()) {
            Log.d(TAG, "Using offline cache for $status (${offline.size} matches)")
            filterAndEmitMatches(offline)
            LoadingState.Error(CACHED_DATA_MESSAGE, failureKindOf(e))
        } else {
            LoadingState.Error(loadFailureMessage(e), failureKindOf(e))
        }
    }

    /** Null when nothing newer than the list already held is available (see [LiveListLoader.load]). */
    private suspend fun fetchListFor(status: String): List<CricketMatch>? {
        if (status == MatchCacheService.LIVE) {
            val live = liveListLoader.load(knownMatchesById(), holdsCurrentList(status))?.distinctBy { it.id } ?: return null
            Sentry.metrics().gauge("live.matches.count", live.size.toDouble())
            return live
        }
        val fetched = matchRepository.fetchLiveMatches(CricBuzzUrls.urlForStatus(status), status).distinctBy { it.id }
        Sentry.metrics().gauge("live.matches.count", fetched.size.toDouble())
        if (status != MatchCacheService.UPCOMING || fetched.isNotEmpty()) return fetched
        // Cricbuzz's Upcoming page is sometimes empty while fixtures exist. That is their state, not a
        // failure, so it breadcrumbs rather than reports.
        return MatchCacheService.lastKnownUpcoming().also {
            breadcrumb("match.upcoming", "Upcoming empty upstream; serving ${it.size} last-known fixtures")
        }
    }

    /** Every match held for any status, by id, preferring a copy that names its ground. */
    private fun knownMatchesById(): Map<String, CricketMatch> =
        cachedMatches.values.flatten()
            .groupBy { it.id }
            .mapValues { (_, copies) -> copies.firstOrNull { it.venue.isNotBlank() } ?: copies.first() }

    /** Whether the list held for [status] is one a failed or empty-handed fetch may leave in place. */
    private fun holdsCurrentList(status: String): Boolean =
        cachedMatches[status] != null && status !in _savedLists.value

    /**
     * Fetches [statuses] at once and returns what failed, by status. They ran one after another, so
     * "All", a resume and opening search each took as long as three pages in a row, and one failure
     * could keep the rest from being asked for.
     */
    private suspend fun updateAll(statuses: List<String>): Map<String, Exception> = coroutineScope {
        statuses.map { status ->
            async {
                try {
                    updateMatches(status)
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status to e
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    /** Fetches and stores [status], sharing the fetch already running for it when there is one. */
    private suspend fun updateMatches(status: String) {
        val running = inFlight[status]?.takeIf { it.isActive }
            ?: viewModelScope.async(start = CoroutineStart.LAZY) { fetchRecorded(status) }.also { job ->
                inFlight[status] = job
                job.invokeOnCompletion { inFlight.remove(status, job) }
            }
        running.await()
    }

    /** [fetchAndStore], keeping [allStatuses] told of how it went whoever asked. */
    private suspend fun fetchRecorded(status: String) {
        try {
            fetchAndStore(status)
            attemptedStatuses += status
            publishAllStatuses()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            attemptedStatuses += status
            val kind = failureKindOf(e)
            if (pollFailureNeedsBanner(status in freshStatuses, onScreen = true, kind)) recordFailure(status, kind)
            publishAllStatuses()
            throw e
        }
    }

    private suspend fun fetchAndStore(status: String) {
        val distinctMatches = fetchListFor(status) ?: run {
            // The Live loader has nothing new: no server list, and the fallback scrape ran under a
            // minute ago. What is held stays; with nothing held this is a failure like any other.
            if (holdsCurrentList(status)) return
            throw MatchListUnavailableException("No match list available yet for $status", null)
        }
        Sentry.metrics().count("live.poll.success", 1.0)

        // Win probability is computed server-side by bouncer-match-sync and published as one
        // aggregate file; the device only joins it on. A match the server has no number for keeps
        // a null probability and renders no bar.
        //
        // The list is published first, with whatever the store already holds, and again once the
        // file has been refreshed. It used to wait for the download — an Appwrite Storage request
        // with a 10 s read timeout — so a slow one held up scores that were already in hand.
        // Until the file has been read once, a match keeps the figure it was seeded with, so a
        // cold start does not draw the bar, drop it, and draw it again.
        // Not from a list saved hours ago, whose figure belongs to another stage of the match.
        val carriesFigure = !WinProbabilityStore.hasData && holdsCurrentList(status)
        val seeded = if (carriesFigure) cachedMatches[status].orEmpty().associateBy { it.id } else emptyMap()
        val first = distinctMatches.map { withProbability(it, seeded[it.id]) }
        store(status, first)
        PlayedMatchIndex.record(status, distinctMatches)

        // On its own: waiting for it here held the pull-to-refresh spinner over a list that had
        // already been replaced.
        viewModelScope.launch(bouncerExceptionHandler) {
            refreshWinProbabilityFor(distinctMatches)
            val joined = distinctMatches.map { withProbability(it, seeded[it.id]) }
            // Only if nothing newer was stored for this status while the file was downloading.
            if (joined != first && cachedMatches[status] === first) store(status, joined)
        }
    }

    private fun withProbability(match: CricketMatch, seeded: CricketMatch?): CricketMatch = when {
        match.isCompleted -> match.copy(winProbability = match.resolvedWinProbability())
        // Upcoming fixtures were `else -> match` — no number, no bar, which is the half of
        // the original report that stayed broken longest. The server now publishes a
        // pre-match prior for the fixtures where both sides are known, and the flag rides
        // with it so the renderer can label it as a prior rather than a reading.
        match.isLive || match.isUpcoming -> {
            val probability = WinProbabilityStore.probabilityFor(match.id)
            if (probability == null && seeded != null && !WinProbabilityStore.hasData) {
                match.copy(
                    winProbability = seeded.winProbability,
                    winProbabilityDraw = seeded.winProbabilityDraw,
                    winProbabilityIsPrematch = seeded.winProbabilityIsPrematch,
                )
            } else {
                match.withStoredProbability(probability)
            }
        }
        else -> match
    }

    private suspend fun store(status: String, matches: List<CricketMatch>) {
        // Held before it is written: the write suspends, and a win-probability join for the previous
        // list, finding that one still held, stored it over this one.
        cachedMatches[status] = matches
        MatchCacheService.updateCache(matches, status)
        freshStatuses += status
        _savedLists.update { it - status }
        attemptedStatuses += status
        statusFailures -= status
        publishAllStatuses()
        publish(status)
    }

    /** Pushes [cachedMatches] to the flows the screens read, after [status] changed. */
    private fun publish(status: String) {
        val selected = _selectedStatus.value
        if (status == selected || selected == STATUS_ALL) {
            matchesForStatus(cachedMatches, selected)?.let { filterAndEmitMatches(it) }
        }

        updateHomeMatches()
        val all = matchesForStatus(cachedMatches, STATUS_ALL).orEmpty()
        if (_allMatches.value != all) _allMatches.value = all
        val saved = _savedLists.value
        _currentLists.value =
            if (saved.isEmpty()) all else matchesForStatus(cachedMatches.filterKeys { it !in saved }, STATUS_ALL).orEmpty()
    }

    /**
     * Fetches whichever of Live, Upcoming and Recent has not been loaded yet, so search can find a
     * match on a status Home never opened. Each fetch is the same cached, single-flight path the
     * tabs use, so an already-warm status costs nothing. One whose last fetch failed is asked again.
     * A failure is not thrown, but [allStatuses] carries it.
     */
    fun warmAllStatuses() {
        val missing = FETCHABLE_STATUSES.filter { it !in freshStatuses || it in statusFailures }
        if (missing.isEmpty()) return
        viewModelScope.launch(bouncerExceptionHandler) {
            updateAll(missing).forEach { (status, e) ->
                // Search still has whatever else is loaded, and [allStatuses] has the failure for the
                // screens that show one.
                breadcrumb("search.warm", "Could not warm $status: ${e.message}")
            }
        }
    }

    private fun updateHomeMatches() {
        val combined = (cachedMatches[MatchCacheService.LIVE].orEmpty() + cachedMatches[MatchCacheService.UPCOMING].orEmpty())
            .distinctBy { it.id }
        if (_allMatchesForHome.value != combined) {
            _allMatchesForHome.value = combined
        }
    }

    private suspend fun fetchMatchesInternal() {
        try {
            updateAll(statusesToFetch(_selectedStatus.value)).values.firstOrNull()?.let { throw it }
            _loadingState.value = LoadingState.Idle
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.net.UnknownHostException) {
            reportRefreshError(
                e,
                logMsg = "No internet connection during refresh",
                crumb = "No internet connection during refresh",
                userMsg = "No internet connection. Check your network and try again.",
            )
        } catch (e: java.net.SocketTimeoutException) {
            reportRefreshError(
                e,
                logMsg = "Request timed out during refresh",
                crumb = "Socket timeout during refresh",
                userMsg = "Request timed out. Pull to refresh to try again.",
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing matches", e)
            breadcrumb(
                category = "data.error",
                message = "Failed to refresh matches",
                level = SentryLevel.ERROR,
                data = mapOf("error_type" to e.javaClass.simpleName),
            )
            if (isReportableScrapeFailure(e)) Sentry.captureException(e)
            _loadingState.value = LoadingState.Error(loadFailureMessage(e), failureKindOf(e))
        }
    }

    private fun reportRefreshError(e: Exception, logMsg: String, crumb: String, userMsg: String) {
        Log.e(TAG, logMsg, e)
        breadcrumb("network.error", crumb, SentryLevel.ERROR)
        // Offline and a timeout are the network's state; the screen already says so.
        if (isReportableScrapeFailure(e)) Sentry.captureException(e)
        _loadingState.value = LoadingState.Error(userMsg, failureKindOf(e))
    }

    override fun onCleared() {
        super.onCleared()
        // viewModelScope cancellation already kills the poll jobs; this also clears the
        // isPollingActive flag so a torn-down ViewModel never reports itself as polling.
        // The real lifecycle gate is LifecycleStartEffect in MainAppContainer — without it this
        // loop ran for the whole life of the Activity, backgrounded included.
        stopPolling()
    }
}

/**
 * Only when something in the list can carry a number: a Recent-only list has none to show, and
 * this runs on every list poll.
 */
private suspend fun refreshWinProbabilityFor(matches: List<CricketMatch>) {
    if (matches.any { it.isLive || it.isUpcoming }) WinProbabilityStore.refresh()
}

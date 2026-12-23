package com.tanush.bouncer.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tanush.bouncer.data.repository.SeriesDiskCache
import com.tanush.bouncer.data.repository.SeriesStore
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.network.PointsTableScraper
import com.tanush.bouncer.network.isReportableScrapeFailure
import com.tanush.bouncer.ui.components.v2.FailureKind
import com.tanush.bouncer.ui.components.v2.failureKindOf
import io.sentry.Sentry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PointsTableViewModel(
    private val fetchTable: suspend (String) -> List<PointsTableEntry> = { PointsTableScraper().fetchPointsTable(it) },
    private val store: SeriesStore = SeriesDiskCache,
) : ViewModel() {
    private val _entries = MutableStateFlow<List<PointsTableEntry>>(emptyList())
    val entries: StateFlow<List<PointsTableEntry>> = _entries.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Why the last load failed, or null. A failed refresh leaves [entries] as they were. */
    private val _failure = MutableStateFlow<FailureKind?>(null)
    val failure: StateFlow<FailureKind?> = _failure.asStateFlow()

    /** When the table on screen was saved, while it is a copy from disk; null for a fetched one. */
    private val _savedAtMs = MutableStateFlow<Long?>(null)
    val savedAtMs: StateFlow<Long?> = _savedAtMs.asStateFlow()

    private var seriesId: String? = null
    private var loadJob: Job? = null

    fun load(seriesId: String) {
        if (seriesId == this.seriesId && _entries.value.isNotEmpty()) return
        if (seriesId != this.seriesId) {
            _entries.value = emptyList()
            _savedAtMs.value = null
            _failure.value = null
            loadJob?.cancel()
        }
        this.seriesId = seriesId
        fetch(seriesId)
    }

    fun retry() {
        seriesId?.let(::fetch)
    }

    private fun fetch(seriesId: String) {
        if (loadJob?.isActive == true) return
        _isLoading.value = true
        loadJob = viewModelScope.launch {
            try {
                if (_entries.value.isEmpty()) showSaved(seriesId)
                val table = fetchTable(seriesId)
                // Another series may have been opened meanwhile, and this table is not its.
                currentCoroutineContext().ensureActive()
                showFetched(seriesId, table)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isReportableScrapeFailure(e)) Sentry.captureException(e)
                _failure.value = failureKindOf(e)
            }
            // Not in a finally: a cancelled load ends after its replacement has begun, and would
            // clear the loading state that one had just set.
            _isLoading.value = false
        }
    }

    private suspend fun showFetched(seriesId: String, table: List<PointsTableEntry>) {
        // The page sometimes answers 200 with no table on it. Standings that were there a moment ago
        // have not gone, so over a loaded table that is a failed refresh.
        val lost = table.isEmpty() && _entries.value.isNotEmpty()
        _failure.value = if (lost) FailureKind.Server else null
        if (lost) return
        _savedAtMs.value = null
        _entries.value = table
        store.writeTable(seriesId, table)
    }

    /** The table from the last visit, while Cricbuzz's page is fetched. */
    private suspend fun showSaved(seriesId: String) {
        store.readTable(seriesId)?.let {
            _savedAtMs.value = it.savedAtMs
            _entries.value = it.data
        }
    }
}

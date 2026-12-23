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

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _failureKind = MutableStateFlow(FailureKind.Server)
    /** What the last failed load was: offline or a server problem; read only while [error] is set. */
    val failureKind: StateFlow<FailureKind> = _failureKind.asStateFlow()

    /** When the table on screen was saved, while it is a copy from disk; null for a fetched one. */
    private val _savedAtMs = MutableStateFlow<Long?>(null)
    val savedAtMs: StateFlow<Long?> = _savedAtMs.asStateFlow()

    private var lastSeriesId: String? = null
    private var loadJob: Job? = null

    fun load(seriesId: String) {
        if (seriesId == lastSeriesId && _entries.value.isNotEmpty()) return
        if (seriesId != lastSeriesId) {
            _entries.value = emptyList()
            loadJob?.cancel()
        }
        lastSeriesId = seriesId
        fetch(seriesId)
    }

    private fun fetch(seriesId: String) {
        if (loadJob?.isActive == true) return
        _isLoading.value = true
        _error.value = null
        loadJob = viewModelScope.launch {
            try {
                // The table from the last visit, while Cricbuzz's page is fetched.
                if (_entries.value.isEmpty()) {
                    store.readTable(seriesId)?.let {
                        _savedAtMs.value = it.savedAtMs
                        _entries.value = it.data
                    }
                }
                val result = fetchTable(seriesId)
                _savedAtMs.value = null
                _entries.value = result
                store.writeTable(seriesId, result)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (isReportableScrapeFailure(e)) Sentry.captureException(e)
                _failureKind.value = failureKindOf(e)
                _error.value = "Rain delay — couldn't reach the scorers. Check your connection and retry."
            }
            // Not in a finally: a cancelled load ends after its replacement has begun, and would
            // clear the loading state that one had just set.
            _isLoading.value = false
        }
    }

    fun retry() {
        val seriesId = lastSeriesId ?: return
        fetch(seriesId)
    }
}

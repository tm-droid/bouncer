package com.tanush.bouncer.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.services.PlayerCacheWorker
import io.sentry.Sentry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * One side of the comparison. A failed lookup used to keep the search stub, which has no stats, so
 * the slot showed the player's name over "Tap to search" with no error and no retry.
 */
sealed interface ComparisonSlot {
    data object Empty : ComparisonSlot
    data class Loading(val stub: PlayerProfile) : ComparisonSlot
    data class Loaded(val profile: PlayerProfile) : ComparisonSlot
    data class Failed(val stub: PlayerProfile) : ComparisonSlot
}

class PlayerComparisonViewModel(application: Application) : AndroidViewModel(application) {
    private val slots = listOf(
        MutableStateFlow<ComparisonSlot>(ComparisonSlot.Empty),
        MutableStateFlow<ComparisonSlot>(ComparisonSlot.Empty),
    )
    private val jobs = arrayOfNulls<Job>(2)

    val slot1: StateFlow<ComparisonSlot> = slots[0].asStateFlow()
    val slot2: StateFlow<ComparisonSlot> = slots[1].asStateFlow()

    fun setPlayer(slot: Int, stub: PlayerProfile) = load(slot - 1, stub)

    fun retry(slot: Int) {
        val failed = slots[slot - 1].value as? ComparisonSlot.Failed ?: return
        load(slot - 1, failed.stub)
    }

    fun clearPlayer(slot: Int) {
        jobs[slot - 1]?.cancel()
        slots[slot - 1].value = ComparisonSlot.Empty
    }

    private fun load(index: Int, stub: PlayerProfile) {
        // A slot re-picked mid-load must not be overwritten by the earlier player's answer.
        jobs[index]?.cancel()
        slots[index].value = ComparisonSlot.Loading(stub)
        jobs[index] = viewModelScope.launch {
            slots[index].value = try {
                // Null is NotFound or a scrape that ran out of retries; the scraper reports the latter.
                fullProfile(stub)?.let { ComparisonSlot.Loaded(it) } ?: ComparisonSlot.Failed(stub)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Sentry.captureException(e)
                ComparisonSlot.Failed(stub)
            }
        }
    }
}

/**
 * Room, then the shared Appwrite table, then Cricbuzz, then a Room copy past its week — the order
 * `PlayerCacheWorker` uses. Two players compared meant two Cricbuzz page loads per open, for
 * profiles the shared table usually already holds. The Cricbuzz id (from search, or the player page Compare was opened on)
 * picks the right player: a lookup by name alone could load a namesake.
 */
private suspend fun PlayerComparisonViewModel.fullProfile(stub: PlayerProfile): PlayerProfile? {
    val cricbuzzId = stub.id.takeIf { it.isNotBlank() }
    var loaded: PlayerProfile? = null
    // The comparison draws stats alone, so a stats-only copy needs no scrape to fill it in.
    PlayerCacheWorker.loadProfile(getApplication(), stub.name, cricbuzzId, fillDetails = false) { loaded = it }
    return loaded
}

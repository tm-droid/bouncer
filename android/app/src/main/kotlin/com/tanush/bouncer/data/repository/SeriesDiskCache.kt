package com.tanush.bouncer.data.repository

import com.tanush.bouncer.data.AppJson
import com.tanush.bouncer.models.PointsTableEntry
import com.tanush.bouncer.models.SeriesMatchDay
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** Something read back from disk and when it was put there. */
data class Saved<T>(val data: T, val savedAtMs: Long)

/** The last schedule and points table of each series opened, kept between launches. */
interface SeriesStore {
    suspend fun readSchedule(seriesId: String): Saved<List<SeriesMatchDay>>?
    suspend fun writeSchedule(seriesId: String, days: List<SeriesMatchDay>)
    suspend fun readTable(seriesId: String): Saved<List<PointsTableEntry>>?
    suspend fun writeTable(seriesId: String, entries: List<PointsTableEntry>)
}

/**
 * [SeriesStore] as JSON files in the app's cache directory, like [NewsDiskCache] and with its rules:
 * nothing happens until [initialize] has run, and clearing the app's cache clears it.
 *
 * Nothing was kept before, so opening a series waited on two Cricbuzz pages every time, and offline
 * it showed nothing at all.
 */
object SeriesDiskCache : SeriesStore {
    private const val SCHEDULE_PREFIX = "schedule-"
    private const val TABLE_PREFIX = "table-"
    private const val MAX_SERIES = 20
    private const val MAX_AGE_MS = 7 * 24 * 3_600_000L

    @Serializable
    private data class SavedSchedule(val savedAtMs: Long = 0L, val days: List<SeriesMatchDay> = emptyList())

    @Serializable
    private data class SavedTable(val savedAtMs: Long = 0L, val entries: List<PointsTableEntry> = emptyList())

    @Volatile
    private var dir: File? = null

    fun initialize(cacheDir: File) {
        dir = File(cacheDir, "series")
    }

    override suspend fun readSchedule(seriesId: String): Saved<List<SeriesMatchDay>>? {
        val file = fileFor(SCHEDULE_PREFIX, seriesId) ?: return null
        val saved = withContext(Dispatchers.IO) {
            readJsonFile(file) { AppJson.decodeFromString<SavedSchedule>(it) }
        }
        return saved?.let { usable(it.days, it.savedAtMs) }
    }

    override suspend fun writeSchedule(seriesId: String, days: List<SeriesMatchDay>) {
        val file = fileFor(SCHEDULE_PREFIX, seriesId)?.takeIf { days.isNotEmpty() } ?: return
        withContext(Dispatchers.IO) {
            writeJsonFile(file, AppJson.encodeToString(SavedSchedule(System.currentTimeMillis(), days)))
            pruneJsonFiles(file.parentFile, SCHEDULE_PREFIX, MAX_SERIES)
        }
    }

    override suspend fun readTable(seriesId: String): Saved<List<PointsTableEntry>>? {
        val file = fileFor(TABLE_PREFIX, seriesId) ?: return null
        val saved = withContext(Dispatchers.IO) {
            readJsonFile(file) { AppJson.decodeFromString<SavedTable>(it) }
        }
        return saved?.let { usable(it.entries, it.savedAtMs) }
    }

    override suspend fun writeTable(seriesId: String, entries: List<PointsTableEntry>) {
        val file = fileFor(TABLE_PREFIX, seriesId)?.takeIf { entries.isNotEmpty() } ?: return
        withContext(Dispatchers.IO) {
            writeJsonFile(file, AppJson.encodeToString(SavedTable(System.currentTimeMillis(), entries)))
            pruneJsonFiles(file.parentFile, TABLE_PREFIX, MAX_SERIES)
        }
    }

    private fun <T> usable(data: List<T>, savedAtMs: Long): Saved<List<T>>? =
        if (data.isEmpty() || System.currentTimeMillis() - savedAtMs > MAX_AGE_MS) null else Saved(data, savedAtMs)

    /** Null before [initialize], and for an id that could name a path outside the directory. */
    private fun fileFor(prefix: String, seriesId: String): File? =
        dir?.takeIf { seriesId.isNotEmpty() && seriesId.all(Char::isLetterOrDigit) }?.let { File(it, "$prefix$seriesId.json") }
}

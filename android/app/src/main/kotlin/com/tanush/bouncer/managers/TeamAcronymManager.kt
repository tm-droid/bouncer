package com.tanush.bouncer.managers

import com.tanush.bouncer.data.AppJson
import com.tanush.bouncer.utils.acronymFor
import android.content.Context
import androidx.annotation.VisibleForTesting
import io.sentry.Sentry

/**
 * Curated team name to code, from the `TeamAcronyms.json` asset (about 1,000 sides, 30 KB).
 *
 * The asset is parsed on first use, not in `BouncerApp.onCreate`: that parse ran on the main thread
 * for every process start, including FCM, WorkManager and widget wakes that never ask for a code.
 * `BouncerApp` warms it on a background thread when the first screen is created, so a match card
 * normally finds it ready; a caller that arrives first waits for the one parse in flight.
 */
object TeamAcronymManager {
    private const val ASSET = "TeamAcronyms.json"

    private class Tables(
        val byName: Map<String, String>,
        // Lower-cased name to code, built once. A miss on the exact key used to scan all ~1,000
        // entries with equals(ignoreCase), and every match card asks for two codes on every
        // recomposition.
        val byLowerName: Map<String, String>,
    )

    private val empty = Tables(emptyMap(), emptyMap())
    private val lock = Any()

    @Volatile private var source: (() -> String)? = null
    @Volatile private var tables: Tables? = null

    /** Records where the table comes from. No I/O: safe on the main thread. */
    fun initialize(context: Context) {
        val app = context.applicationContext
        initialize { app.assets.open(ASSET).bufferedReader().use { it.readText() } }
    }

    /** Test seam, and the one place a source is installed. Drops any table already loaded. */
    @VisibleForTesting
    internal fun initialize(readJson: () -> String) {
        synchronized(lock) {
            source = readJson
            tables = null
        }
    }

    /** Test seam: back to the state before [initialize], so one test's table does not leak. */
    @VisibleForTesting
    internal fun resetForTest() {
        synchronized(lock) {
            source = null
            tables = null
        }
    }

    /** Parses the table now, if it has not been. For a background thread. */
    fun preload() {
        loaded()
    }

    /** Every curated team, name to code. Search's team corpus: ~1,000 sides, not the 51 it hardcoded. */
    fun allTeams(): Map<String, String> = loaded().byName

    fun getAcronym(teamName: String): String {
        try {
            val table = loaded()
            // The curated map wins, but its lookup is now case-insensitive: it was an exact-key
            // match, so a scraper returning "royal challengers bengaluru" missed the entry
            // entirely and fell through to the fallback.
            table.byName[teamName]?.let { return it }
            table.byLowerName[teamName.lowercase()]?.let { return it }
            // Initials of the significant words. The old fallback took the first three letters,
            // which gave "Royal Challengers Bengaluru" -> "ROY", made both Sunrisers franchises
            // "SUN", and threw on any name shorter than three characters.
            return acronymFor(teamName)
        } catch (e: Exception) {
            Sentry.captureException(e)
            throw e
        }
    }

    /**
     * The parsed table, parsing it on first call. Before [initialize] there is nothing to read, and
     * the empty answer is not kept, so the table still loads once a source is installed. A failed
     * read or parse is kept as empty: it is reported once, not on every lookup.
     */
    private fun loaded(): Tables {
        tables?.let { return it }
        synchronized(lock) {
            tables?.let { return it }
            val read = source ?: return empty
            val parsed = try {
                val loaded = AppJson.decodeFromString<Map<String, String>>(read())
                Tables(loaded, loaded.entries.associate { (name, code) -> name.lowercase() to code })
            } catch (e: Exception) {
                // An unreadable or malformed asset: every lookup falls back to initials, as it did
                // when this parse ran in onCreate and failed there.
                Sentry.captureException(e)
                empty
            }
            tables = parsed
            return parsed
        }
    }
}

package com.tanush.bouncer.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        BouncerDatabase::class.java
    )

    @Test
    fun migrate5to7_highlightsHasNoIndex() {
        // Create v5 DB manually, add the stale index that some v5 users have
        val db = helper.createDatabase("test-db", 5)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_highlights_matched_bouncer_match_id ON highlights(matchedBouncerMatchId)")
        db.close()

        // Run migrations 5→6→7; validates schema against current entities after migration
        val migratedDb = helper.runMigrationsAndValidate(
            "test-db", 7, true,
            BouncerDatabase.MIGRATION_5_6, BouncerDatabase.MIGRATION_6_7
        )
        migratedDb.close()
        // If validation passes, the schema matches HighlightEntity (no index). Test passes.
    }

    @Test
    fun migrate8to9_createsExpectedIndices() {
        helper.createDatabase("test-db-8", 8).close()

        val db = helper.runMigrationsAndValidate(
            "test-db-8", 9, true,
            BouncerDatabase.MIGRATION_8_9
        )

        // Verify all three indices are present in sqlite_master.
        val cursor = db.query(
            "SELECT name FROM sqlite_master WHERE type='index' AND name IN (?, ?, ?)",
            arrayOf(
                "index_highlights_matchedBouncerMatchId",
                "index_highlights_fetchedAt",
                "index_ai_commentary_cache_timestamp",
            )
        )
        val count = cursor.count
        cursor.close()
        db.close()

        assertEquals("Expected 3 indices after migration 8→9, found $count", 3, count)
    }

    @Test
    fun migrate9to10_addsLastAccessedAtAndPreservesRows() {
        val v9 = helper.createDatabase("test-db-9", 9)
        v9.execSQL(
            "INSERT INTO ai_commentary_cache (cacheKey, commentary, timestamp) VALUES ('k1', 'text', 123)"
        )
        v9.close()

        val db = helper.runMigrationsAndValidate(
            "test-db-9", 10, true,
            BouncerDatabase.MIGRATION_9_10
        )

        // Existing rows survive and default to 0, so they are evicted first — correct, since
        // nothing has read them since the upgrade.
        val rows = db.query("SELECT commentary, lastAccessedAt FROM ai_commentary_cache WHERE cacheKey = 'k1'")
        rows.moveToFirst()
        assertEquals("text", rows.getString(0))
        assertEquals(0L, rows.getLong(1))
        rows.close()

        val index = db.query(
            "SELECT name FROM sqlite_master WHERE type='index' AND name = ?",
            arrayOf("index_ai_commentary_cache_lastAccessedAt")
        )
        val indexCount = index.count
        index.close()
        db.close()

        assertEquals("Expected the lastAccessedAt index after migration 9→10", 1, indexCount)
    }

    @Test
    fun migrate10to11_backfillsSyncedAtSoExistingRowsAreNotReplayed() {
        val v10 = helper.createDatabase("test-db-10", 10)
        v10.execSQL(
            "INSERT INTO ai_commentary_cache (cacheKey, commentary, timestamp, lastAccessedAt) " +
                "VALUES ('k1', 'text', ${Long.MAX_VALUE}, 5)"
        )
        v10.close()

        val db = helper.runMigrationsAndValidate(
            "test-db-10", 11, true,
            BouncerDatabase.MIGRATION_10_11
        )

        // Pre-upgrade rows are backfilled to 0, NOT left null: their true sync state is unknowable
        // and treating the whole history as unsynced would push a batch of redundant writes on the
        // first launch after upgrade.
        val rows = db.query("SELECT commentary, syncedAt FROM ai_commentary_cache WHERE cacheKey = 'k1'")
        rows.moveToFirst()
        assertEquals("text", rows.getString(0))
        assertEquals(false, rows.isNull(1))
        assertEquals(0L, rows.getLong(1))
        rows.close()

        // New rows must be able to carry null — that is what marks them for replay.
        db.execSQL(
            "INSERT INTO ai_commentary_cache (cacheKey, commentary, timestamp, lastAccessedAt) " +
                "VALUES ('k2', 'fresh', ${Long.MAX_VALUE}, 6)"
        )
        val fresh = db.query("SELECT syncedAt FROM ai_commentary_cache WHERE cacheKey = 'k2'")
        fresh.moveToFirst()
        assertEquals(true, fresh.isNull(0))
        fresh.close()
        db.close()
    }

    @Test
    fun migrate11to12_clearsEveryAiCommentaryRowIncludingPermanentOnes() {
        val v11 = helper.createDatabase("test-db-11", 11)
        // A completed-match row: timestamp is the permanent sentinel, so it would never expire on
        // its own. That is the whole reason this migration exists.
        v11.execSQL(
            "INSERT INTO ai_commentary_cache (cacheKey, commentary, timestamp, lastAccessedAt, syncedAt) " +
                "VALUES ('k1', '18.5: fabricated', ${Long.MAX_VALUE}, 5, 0)"
        )
        v11.execSQL(
            "INSERT INTO ai_commentary_cache (cacheKey, commentary, timestamp, lastAccessedAt, syncedAt) " +
                "VALUES ('k2', 'Bumrah to Root, no run', 123, 6, NULL)"
        )
        v11.close()

        val db = helper.runMigrationsAndValidate(
            "test-db-11", 12, true,
            BouncerDatabase.MIGRATION_11_12
        )

        val count = db.query("SELECT COUNT(*) FROM ai_commentary_cache")
        count.moveToFirst()
        assertEquals("every pre-fix row must be gone, permanent ones included", 0, count.getInt(0))
        count.close()

        // The table itself must survive — a drop would take the schema with it.
        db.execSQL(
            "INSERT INTO ai_commentary_cache (cacheKey, commentary, timestamp, lastAccessedAt, syncedAt) " +
                "VALUES ('k3', '4.1: written after the purge', 200, 7, NULL)"
        )
        val after = db.query("SELECT commentary FROM ai_commentary_cache WHERE cacheKey = 'k3'")
        after.moveToFirst()
        assertEquals("4.1: written after the purge", after.getString(0))
        after.close()
        db.close()
    }

    @Test
    fun migrate12to13_dropsFtsTablesAndTriggersButKeepsTheBackingRows() {
        val v12 = helper.createDatabase("test-db-12", 12)
        // A v1-upgraded database has the hand-written triggers from MIGRATION_1_2; a fresh v12
        // install has the FTS tables with no triggers at all. Recreate the trigger here so this
        // exercises the harder of the two paths.
        v12.execSQL(
            "CREATE TRIGGER IF NOT EXISTS series_cache_ai AFTER INSERT ON series_cache " +
                "BEGIN INSERT INTO series_fts(docid, seriesId, name, category) " +
                "VALUES(new.rowid, new.seriesId, new.name, new.category); END"
        )
        v12.execSQL(
            "INSERT INTO series_cache (seriesId, name, category, startDate, endDate, lastUpdated) " +
                "VALUES ('s1', 'Indian Premier League 2026', 'LEAGUE', '', '', 100)"
        )
        v12.execSQL(
            "INSERT INTO player_cache (playerId, name, country, role, teamName, statsJson, lastUpdated) " +
                "VALUES ('virat_kohli', 'Virat Kohli', 'India', 'Batsman', 'India', '{}', 100)"
        )
        v12.close()

        val db = helper.runMigrationsAndValidate(
            "test-db-12", 13, true,
            BouncerDatabase.MIGRATION_12_13
        )

        // The indexes go; the data they were supposed to index does not.
        val gone = db.query(
            "SELECT COUNT(*) FROM sqlite_master WHERE name IN " +
                "('player_fts', 'series_fts', 'historical_match_fts', 'historical_match_cache', 'series_cache_ai')"
        )
        gone.moveToFirst()
        assertEquals("every FTS table, its triggers and historical_match_cache must be dropped", 0, gone.getInt(0))
        gone.close()

        // The LIKE search that replaced the FTS MATCH has to still find the row — this is the
        // failure the whole change exists to fix, so assert the query, not just the row count.
        val series = db.query("SELECT name FROM series_cache WHERE name LIKE '%Premier%'")
        series.moveToFirst()
        assertEquals("Indian Premier League 2026", series.getString(0))
        series.close()

        val player = db.query("SELECT name FROM player_cache WHERE name LIKE '%Kohli%'")
        player.moveToFirst()
        assertEquals("Virat Kohli", player.getString(0))
        player.close()

        // An insert must not fail on a trigger that references a table that no longer exists.
        db.execSQL(
            "INSERT INTO series_cache (seriesId, name, category, startDate, endDate, lastUpdated) " +
                "VALUES ('s2', 'Big Bash League 2026', 'LEAGUE', '', '', 200)"
        )
        db.close()
    }

    @Test
    fun migrate14to15_dropsTheNeverWrittenCommentaryTableAndLeavesTheRest() {
        val v14 = helper.createDatabase("test-db-14", 14)
        v14.execSQL(
            "INSERT INTO series_cache (seriesId, name, category, startDate, endDate, lastUpdated) " +
                "VALUES ('s1', 'Indian Premier League 2026', 'LEAGUE', '', '', 100)"
        )
        v14.close()

        val db = helper.runMigrationsAndValidate(
            "test-db-14", 15, true,
            BouncerDatabase.MIGRATION_14_15
        )

        val gone = db.query(
            "SELECT COUNT(*) FROM sqlite_master WHERE name IN ('commentary', 'idx_commentary_timestamp')"
        )
        gone.moveToFirst()
        assertEquals("the commentary table and its index must be dropped", 0, gone.getInt(0))
        gone.close()

        val series = db.query("SELECT name FROM series_cache")
        series.moveToFirst()
        assertEquals("Indian Premier League 2026", series.getString(0))
        series.close()
        db.close()
    }

    @Test
    fun migrate15to16_addsANullProfileJsonAndKeepsTheCachedPlayer() {
        val v15 = helper.createDatabase("test-db-15", 15)
        v15.execSQL(
            "INSERT INTO player_cache (playerId, name, country, role, teamName, statsJson, lastUpdated) " +
                "VALUES ('cb_1413', 'Virat Kohli', 'India', 'Batsman', 'India', '{}', 100)"
        )
        v15.close()

        val db = helper.runMigrationsAndValidate(
            "test-db-15", 16, true,
            BouncerDatabase.MIGRATION_15_16
        )

        val row = db.query("SELECT name, profileJson FROM player_cache WHERE playerId = 'cb_1413'")
        row.moveToFirst()
        assertEquals("Virat Kohli", row.getString(0))
        assertEquals(true, row.isNull(1))
        row.close()
        db.close()
    }
}

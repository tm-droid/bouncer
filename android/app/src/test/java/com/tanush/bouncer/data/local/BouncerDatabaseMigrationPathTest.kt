package com.tanush.bouncer.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Runs every Room migration in CI, on the JVM.
 *
 * `androidTest/.../MigrationTest.kt` uses `MigrationTestHelper` against real SQLite, but CI has no
 * emulator, so it has never run there, and Robolectric (which would let MigrationTestHelper run on
 * the JVM) is not a dependency of this project. A broken migration crashes the app on launch for
 * every existing user, so this test does the part that needs no device:
 *
 * - every exported schema file is `<version>.json`, the versions run 1..N without a gap, and N is
 *   the `version` in `@Database`;
 * - every older version has a migration path to N, chosen the way Room chooses it;
 * - replaying each path's own `execSQL` statements, starting from the old version's exported
 *   schema, ends at exactly the schema Room validates for N (tables, columns, affinity,
 *   NOT NULL, defaults, primary keys, indexes), and no statement is one SQLite would reject
 *   (a missing table, a NOT NULL column added without a default, a duplicate index...).
 *
 * What it cannot do is execute the SQL, so data-moving statements are only checked for the
 * tables and columns they name. MigrationTest still owns row-level checks, on a device.
 */
class BouncerDatabaseMigrationPathTest {

    private val schemas: Map<Int, ExportedSchema> by lazy {
        RoomSchemaFiles.files().map(RoomSchemaFiles::load).associateBy { it.version }
    }

    private val currentVersion: Int by lazy { schemas.keys.max() }

    @Test
    fun `every schema file is named for the version it holds and none is missing`() {
        val files = RoomSchemaFiles.files()
        assertTrue("No exported schemas in ${RoomSchemaFiles.directory.absolutePath}", files.isNotEmpty())
        // A Finder copy such as "2 2.json" is not a version: it only hides a real file going stale.
        val misnamed = files.filterNot { it.name == "${RoomSchemaFiles.load(it).version}.json" }.map { it.name }
        assertEquals("Schema files whose name is not <version>.json", emptyList<String>(), misnamed)
        assertEquals((1..currentVersion).toList(), schemas.keys.sorted())
    }

    @Test
    fun `the newest exported schema is the version BouncerDatabase declares`() {
        val source = File("src/main/kotlin/com/tanush/bouncer/data/local/BouncerDatabase.kt").readText()
        val declared = Regex("""\bversion\s*=\s*(\d+)""").find(source)?.groupValues?.get(1)?.toInt()
        assertEquals("@Database(version) has no exported schema, or the schema was not committed", currentVersion, declared)
    }

    @Test
    fun `every exported schema is rebuilt exactly from its own create statements`() {
        // Proves the simulator reads Room's SQL the way Room's validation reads the database.
        val problems = schemas.values.sortedBy { it.version }.flatMap { exported ->
            simulatorAt(exported.version).snapshot().differencesFrom(exported.schema).map { "v${exported.version}: $it" }
        }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun `every older version has a migration path to the current one`() {
        val stranded = (1 until currentVersion).filter { migrationPath(it, BouncerDatabase.MIGRATIONS.toList()) == null }
        assertEquals("Versions with no migration path (users on them would crash on upgrade)", emptyList<Int>(), stranded)
    }

    @Test
    fun `upgrading from every older version ends at the current schema`() {
        val problems = (1 until currentVersion).flatMap { from ->
            upgradeProblems(from, BouncerDatabase.MIGRATIONS.toList()).map { "from v$from: $it" }
        }
        assertEquals(emptyList<String>(), problems)
    }

    @Test
    fun `a migration that leaves a dropped entity's table behind is caught`() {
        val forgetsTheTable = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS idx_commentary_timestamp")
            }
        }
        val path = listOf(forgetsTheTable) + BouncerDatabase.MIGRATIONS.filter { it.startVersion > 14 }
        val problems = upgradeProblems(14, path)
        assertTrue(problems.toString(), problems.any { "commentary" in it && "left over" in it })
    }

    @Test
    fun `a migration that misses an entity's new index is caught`() {
        val noIndexes = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_highlights_fetchedAt` ON highlights(fetchedAt)")
            }
        }
        val path = listOf(noIndexes) + BouncerDatabase.MIGRATIONS.filter { it.startVersion > 8 }
        val problems = upgradeProblems(8, path)
        assertTrue(problems.toString(), problems.any { "index_highlights_matchedBouncerMatchId" in it })
    }

    @Test
    fun `statements SQLite would reject are caught`() {
        val simulator = simulatorAt(9)
        assertThrows(AssertionError::class.java) {
            simulator.execute("ALTER TABLE ai_commentary_cache ADD COLUMN lastAccessedAt INTEGER NOT NULL")
        }
        assertThrows(AssertionError::class.java) { simulator.execute("DELETE FROM no_such_table") }
        assertThrows(AssertionError::class.java) { simulator.execute("CREATE INDEX idx_x ON highlights(noSuchColumn)") }
        assertThrows(AssertionError::class.java) { simulator.execute("VACUUM") }
    }

    /** The database as a fresh install at [version] creates it. */
    private fun simulatorAt(version: Int): SqliteSchemaSimulator = SqliteSchemaSimulator().apply {
        schemas.getValue(version).createStatements.forEach(::execute)
    }

    private fun upgradeProblems(from: Int, migrations: List<Migration>): List<String> {
        val path = migrationPath(from, migrations) ?: return listOf("no migration path to v$currentVersion")
        val simulator = simulatorAt(from)
        path.flatMap(::statementsOf).forEach(simulator::execute)
        return simulator.snapshot().differencesFrom(schemas.getValue(currentVersion).schema)
    }

    /**
     * Room's choice (MigrationContainer.findMigrationPath): from each version, the migration that
     * reaches furthest without passing the target.
     */
    private fun migrationPath(from: Int, migrations: List<Migration>): List<Migration>? {
        val path = mutableListOf<Migration>()
        var version = from
        while (version < currentVersion) {
            val next = migrations
                .filter { it.startVersion == version && it.endVersion in (version + 1)..currentVersion }
                .maxByOrNull { it.endVersion }
                ?: return null
            path += next
            version = next.endVersion
        }
        return path
    }

    /** The statements a migration runs, in order. Any call other than execSQL(String) fails the test. */
    private fun statementsOf(migration: Migration): List<String> {
        val statements = mutableListOf<String>()
        val db = mockk<SupportSQLiteDatabase>()
        every { db.execSQL(capture(statements)) } just Runs
        migration.migrate(db)
        return statements
    }
}

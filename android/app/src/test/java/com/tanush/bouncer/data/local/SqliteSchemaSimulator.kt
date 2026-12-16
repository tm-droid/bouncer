package com.tanush.bouncer.data.local

private const val IDENT = """(`[^`]+`|"[^"]+"|\[[^\]]+]|[A-Za-z_][A-Za-z0-9_]*)"""
private val OPTIONS = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)

private val CREATE_TABLE =
    Regex("""CREATE\s+(VIRTUAL\s+)?TABLE\s+(IF\s+NOT\s+EXISTS\s+)?$IDENT\s*(?:USING\s+\w+\s*)?\((.*)\)""", OPTIONS)
private val CREATE_INDEX =
    Regex("""CREATE\s+(UNIQUE\s+)?INDEX\s+(IF\s+NOT\s+EXISTS\s+)?$IDENT\s+ON\s+$IDENT\s*\((.*)\)""", OPTIONS)
private val DROP_INDEX = Regex("""DROP\s+INDEX\s+(IF\s+EXISTS\s+)?$IDENT""", OPTIONS)
private val DROP_TABLE = Regex("""DROP\s+TABLE\s+(IF\s+EXISTS\s+)?$IDENT""", OPTIONS)
private val ADD_COLUMN = Regex("""ALTER\s+TABLE\s+$IDENT\s+ADD\s+(?:COLUMN\s+)?(.+)""", OPTIONS)
private val CREATE_TRIGGER =
    Regex("""CREATE\s+(?:TEMP\s+|TEMPORARY\s+)?TRIGGER\s+(?:IF\s+NOT\s+EXISTS\s+)?$IDENT\s+.*?\bON\s+$IDENT\s+.*""", OPTIONS)
private val DROP_TRIGGER = Regex("""DROP\s+TRIGGER\s+(?:IF\s+EXISTS\s+)?$IDENT""", OPTIONS)
private val UPDATE = Regex("""UPDATE\s+(?:OR\s+\w+\s+)?$IDENT\s+SET\s+(.+?)(?:\s+WHERE\s+.*)?""", OPTIONS)
private val DELETE = Regex("""DELETE\s+FROM\s+$IDENT(?:\s+WHERE\s+.*)?""", OPTIONS)
private val INSERT = Regex("""(?:INSERT|REPLACE)(?:\s+OR\s+\w+)?\s+INTO\s+$IDENT.*""", OPTIONS)
private val ORDER_SUFFIX = Regex("""\s+(?:ASC|DESC)$""", RegexOption.IGNORE_CASE)

/** What SQLite would answer with: the statement fails, and with it the whole upgrade. */
private fun sqlError(statement: String, reason: String): Nothing =
    throw AssertionError("SQLite would reject `$statement`: $reason")

/**
 * Applies DDL to an in-memory model of a schema, failing wherever SQLite itself would fail.
 *
 * This is how the Room migrations are tested on the JVM. The real check, `MigrationTestHelper` in
 * androidTest/MigrationTest.kt, needs an emulator that CI does not have, and Robolectric is not a
 * dependency. So the migrations' own `execSQL` statements are recorded and replayed here, starting
 * from the exported schema of the old version, and the result is compared with the exported
 * schema of the current version the way Room's validation compares them.
 *
 * It understands only the statement shapes this database's migrations use. Anything else fails
 * loudly, so a new kind of statement means teaching this class, not a silently skipped check.
 */
internal class SqliteSchemaSimulator {
    private val tables = linkedMapOf<String, SqlTable>()
    private val indices = linkedMapOf<String, SqlIndex>()

    private val handlers: List<Pair<Regex, (String, MatchResult) -> Unit>> = listOf(
        CREATE_TABLE to ::createTable,
        CREATE_INDEX to ::createIndex,
        DROP_INDEX to ::dropIndex,
        DROP_TABLE to ::dropTable,
        ADD_COLUMN to ::addColumn,
        CREATE_TRIGGER to ::requireTableOfStatement,
        // Room validates no triggers for this database, and dropping a missing one is legal.
        DROP_TRIGGER to { _, _ -> },
        UPDATE to ::updateRows,
        DELETE to ::requireTableOfStatement,
        INSERT to ::requireTableOfStatement,
    )

    fun execute(sql: String) {
        val statement = sql.trim().removeSuffix(";").trim()
        for ((pattern, handler) in handlers) {
            val match = pattern.matchEntire(statement) ?: continue
            handler(statement, match)
            return
        }
        throw AssertionError("SqliteSchemaSimulator does not understand `$statement`; teach it this statement shape")
    }

    fun snapshot(): SqlSchema = SqlSchema(tables.toMap(), indices.toMap())

    private fun createTable(statement: String, match: MatchResult) {
        val name = SqlText.unquote(match.groupValues[3])
        val isFts = match.groupValues[1].isNotEmpty()
        if (name in tables) {
            if (match.groupValues[2].isEmpty()) sqlError(statement, "table $name already exists")
            return
        }
        val body = SqlText.parseTableBody(match.groupValues[4], isFts)
        tables[name] = SqlTable(name, body.columns, body.primaryKey, isFts)
    }

    private fun createIndex(statement: String, match: MatchResult) {
        val name = SqlText.unquote(match.groupValues[3])
        val table = requireTable(statement, match.groupValues[4])
        if (name in indices) {
            if (match.groupValues[2].isEmpty()) sqlError(statement, "index $name already exists")
            return
        }
        val columns = SqlText.splitTopLevel(match.groupValues[5]).map { SqlText.unquote(it.replace(ORDER_SUFFIX, "")) }
        columns.filterNot { it in table.columns }.forEach { sqlError(statement, "no column $it in ${table.name}") }
        indices[name] = SqlIndex(name, table.name, unique = match.groupValues[1].isNotEmpty(), columns = columns)
    }

    private fun dropIndex(statement: String, match: MatchResult) {
        val name = SqlText.unquote(match.groupValues[2])
        if (indices.remove(name) == null && match.groupValues[1].isEmpty()) sqlError(statement, "no index $name")
    }

    private fun dropTable(statement: String, match: MatchResult) {
        val name = SqlText.unquote(match.groupValues[2])
        if (tables.remove(name) == null && match.groupValues[1].isEmpty()) sqlError(statement, "no table $name")
        indices.entries.removeAll { it.value.table == name }
    }

    private fun addColumn(statement: String, match: MatchResult) {
        val table = requireTable(statement, match.groupValues[1])
        val parsed = SqlText.parseColumn(match.groupValues[2])
        val column = parsed.column
        val reason = when {
            column.name in table.columns -> "duplicate column ${column.name}"
            parsed.inlinePrimaryKey -> "cannot add a PRIMARY KEY column"
            column.notNull && (column.defaultValue == null || column.defaultValue.equals("NULL", ignoreCase = true)) ->
                "cannot add a NOT NULL column with default value NULL"
            else -> null
        }
        if (reason != null) sqlError(statement, reason)
        tables[table.name] = table.copy(columns = table.columns + (column.name to column))
    }

    private fun updateRows(statement: String, match: MatchResult) {
        val table = requireTable(statement, match.groupValues[1])
        SqlText.splitTopLevel(match.groupValues[2])
            .map { SqlText.unquote(it.substringBefore('=')) }
            .filterNot { it in table.columns }
            .forEach { sqlError(statement, "no column $it in ${table.name}") }
    }

    /** CREATE TRIGGER, DELETE and INSERT fail only when their table does not exist. */
    private fun requireTableOfStatement(statement: String, match: MatchResult) {
        requireTable(statement, match.groupValues[match.groupValues.size - 1])
    }

    private fun requireTable(statement: String, rawName: String): SqlTable {
        val name = SqlText.unquote(rawName)
        return tables[name] ?: sqlError(statement, "no table $name")
    }
}

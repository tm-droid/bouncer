package com.tanush.bouncer.data.local

/**
 * The parts of a SQLite schema that Room's post-migration validation compares (`TableInfo`,
 * `FtsTableInfo`): tables, their columns' affinity / NOT NULL / default, the primary key, and every
 * index by name. Triggers and views are not modelled; Room validates neither for this database.
 */
internal data class SqlColumn(
    val name: String,
    val affinity: String,
    val notNull: Boolean,
    val defaultValue: String?,
) {
    /**
     * Room's rule, from the expected (entity) side: affinity and nullability must match, and the
     * default value only when the entity declares one.
     */
    fun satisfies(expected: SqlColumn): Boolean =
        affinity == expected.affinity &&
            notNull == expected.notNull &&
            (expected.defaultValue == null || expected.defaultValue == defaultValue)
}

internal data class SqlTable(
    val name: String,
    val columns: Map<String, SqlColumn>,
    val primaryKey: List<String>,
    val isFts: Boolean,
)

internal data class SqlIndex(
    val name: String,
    val table: String,
    val unique: Boolean,
    val columns: List<String>,
)

internal data class SqlSchema(
    val tables: Map<String, SqlTable>,
    val indices: Map<String, SqlIndex>,
) {
    /**
     * Every way this (migrated) schema differs from [expected]. Stricter than Room in one place: a
     * table left over from a deleted entity is reported, although Room would not crash on it.
     */
    fun differencesFrom(expected: SqlSchema): List<String> =
        namedDifferences("table", tables, expected.tables, ::tableDifferences) +
            namedDifferences("index", indices, expected.indices) { have, want ->
                if (have == want) emptyList() else listOf("index `${want.name}` is $have, expected $want")
            }

    private fun <T> namedDifferences(
        kind: String,
        have: Map<String, T>,
        want: Map<String, T>,
        compare: (T, T) -> List<String>,
    ): List<String> {
        val missing = (want.keys - have.keys).map { "$kind `$it` is missing" }
        val leftOver = (have.keys - want.keys).map { "$kind `$it` is left over" }
        val changed = want.keys.intersect(have.keys).flatMap { compare(have.getValue(it), want.getValue(it)) }
        return missing + leftOver + changed
    }

    private fun tableDifferences(have: SqlTable, want: SqlTable): List<String> {
        if (have.columns.keys != want.columns.keys) {
            return listOf("`${want.name}` has columns ${have.columns.keys}, expected ${want.columns.keys}")
        }
        // Room checks an FTS table's column names and options, not column types.
        if (want.isFts) return emptyList()
        val problems = want.columns.values
            .filterNot { expected -> have.columns.getValue(expected.name).satisfies(expected) }
            .map { "`${want.name}.${it.name}` is ${have.columns[it.name]}, expected $it" }
            .toMutableList()
        if (have.primaryKey != want.primaryKey) {
            problems += "`${want.name}` primary key is ${have.primaryKey}, expected ${want.primaryKey}"
        }
        return problems
    }
}

internal data class ParsedColumn(val column: SqlColumn, val inlinePrimaryKey: Boolean)

internal data class TableBody(val columns: Map<String, SqlColumn>, val primaryKey: List<String>)

/** Small, deliberately literal readers for the SQL that Room and the hand-written migrations emit. */
internal object SqlText {
    private val COLUMN = Regex("""(`[^`]+`|"[^"]+"|\[[^\]]+]|\S+)\s*(.*)""", RegexOption.DOT_MATCHES_ALL)
    private val TYPE_NAME = Regex("""[A-Za-z]+(?:\s*\([^)]*\))?""")
    private val NOT_NULL = Regex("""\bNOT\s+NULL\b""", RegexOption.IGNORE_CASE)
    private val DEFAULT = Regex("""\bDEFAULT\s+('(?:[^']|'')*'|\S+)""", RegexOption.IGNORE_CASE)
    private val PRIMARY_KEY = Regex("""\bPRIMARY\s+KEY\b""", RegexOption.IGNORE_CASE)
    private val TABLE_PRIMARY_KEY =
        Regex("""PRIMARY\s+KEY\s*\((.*)\)""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val TABLE_CONSTRAINT =
        Regex("""(?:UNIQUE|FOREIGN|CHECK|CONSTRAINT)\b.*""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val CONSTRAINT_WORDS = setOf(
        "PRIMARY", "UNIQUE", "NOT", "NULL", "DEFAULT", "CHECK", "REFERENCES", "COLLATE", "CONSTRAINT",
        "GENERATED", "AS",
    )

    fun unquote(identifier: String): String {
        val trimmed = identifier.trim()
        val quoted = trimmed.length >= 2 &&
            ((trimmed.first() == '`' && trimmed.last() == '`') ||
                (trimmed.first() == '"' && trimmed.last() == '"') ||
                (trimmed.first() == '[' && trimmed.last() == ']'))
        return if (quoted) trimmed.substring(1, trimmed.length - 1) else trimmed
    }

    /** Splits on commas outside parentheses. No statement here has a comma inside a string literal. */
    fun splitTopLevel(text: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0
        for (ch in text) {
            if (ch == ',' && depth == 0) {
                parts += current.toString()
                current.clear()
                continue
            }
            if (ch == '(') depth++
            if (ch == ')') depth--
            current.append(ch)
        }
        parts += current.toString()
        return parts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** SQLite's type-affinity rules (https://www.sqlite.org/datatype3.html, section 3.1), in order. */
    fun affinityOf(declaredType: String): String {
        val upper = declaredType.uppercase()
        return when {
            "INT" in upper -> "INTEGER"
            listOf("CHAR", "CLOB", "TEXT").any { it in upper } -> "TEXT"
            upper.isEmpty() || "BLOB" in upper -> "BLOB"
            listOf("REAL", "FLOA", "DOUB").any { it in upper } -> "REAL"
            else -> "NUMERIC"
        }
    }

    fun parseColumn(definition: String): ParsedColumn {
        val match = COLUMN.matchEntire(definition.trim())
            ?: throw AssertionError("Unreadable column definition: $definition")
        val rest = match.groupValues[2]
        val typeName = TYPE_NAME.find(rest)?.takeIf { it.range.first == 0 }?.value.orEmpty()
        val declaredType = if (typeName.substringBefore('(').trim().uppercase() in CONSTRAINT_WORDS) "" else typeName
        val column = SqlColumn(
            name = unquote(match.groupValues[1]),
            affinity = affinityOf(declaredType),
            notNull = NOT_NULL.containsMatchIn(rest),
            defaultValue = DEFAULT.find(rest)?.groupValues?.get(1),
        )
        return ParsedColumn(column, inlinePrimaryKey = PRIMARY_KEY.containsMatchIn(rest))
    }

    /** The parenthesised part of a CREATE TABLE: its columns and its primary key. */
    fun parseTableBody(body: String, isFts: Boolean): TableBody {
        val columns = linkedMapOf<String, SqlColumn>()
        var primaryKey = emptyList<String>()
        for (part in splitTopLevel(body)) {
            val tablePrimaryKey = TABLE_PRIMARY_KEY.matchEntire(part)
            when {
                tablePrimaryKey != null -> primaryKey = splitTopLevel(tablePrimaryKey.groupValues[1]).map(::unquote)
                TABLE_CONSTRAINT.matches(part) -> Unit
                // An FTS option such as tokenize=porter, not a column.
                isFts && '=' in part -> Unit
                else -> {
                    val parsed = parseColumn(part)
                    columns[parsed.column.name] = parsed.column
                    if (parsed.inlinePrimaryKey) primaryKey = listOf(parsed.column.name)
                }
            }
        }
        return TableBody(columns, primaryKey)
    }
}

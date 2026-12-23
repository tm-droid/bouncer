package com.tanush.bouncer.data.local

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One exported Room schema (`app/schemas/.../<version>.json`). */
internal data class ExportedSchema(
    val version: Int,
    /** Room's own CREATE statements for this version: what a fresh install at it would run. */
    val createStatements: List<String>,
    val schema: SqlSchema,
)

/**
 * Reads the schemas KSP exports for [BouncerDatabase] (`room.schemaLocation` in
 * app/build.gradle.kts). The directory is declared as a test input there, so a new or edited
 * schema re-runs the migration tests.
 */
internal object RoomSchemaFiles {
    private const val TABLE_NAME_PLACEHOLDER = "\${TABLE_NAME}"

    /** Relative to the module directory, which is the unit tests' working directory. */
    val directory = File("schemas/com.tanush.bouncer.data.local.BouncerDatabase")

    fun files(): List<File> = directory.listFiles()?.sortedBy { it.name }.orEmpty()

    fun load(file: File): ExportedSchema {
        val database = JSONObject(file.readText()).getJSONObject("database")
        val views = database.optJSONArray("views")?.length() ?: 0
        check(views == 0) { "${file.name} declares views; the migration checks do not model them" }
        val entities = database.getJSONArray("entities").objects()
        val createStatements = entities.flatMap { entity ->
            val table = entity.getString("tableName")
            (listOf(entity.getString("createSql")) + indexJson(entity).map { it.getString("createSql") })
                .map { sql -> sql.replace(TABLE_NAME_PLACEHOLDER, table) }
        }
        return ExportedSchema(
            version = database.getInt("version"),
            createStatements = createStatements,
            schema = SqlSchema(
                tables = entities.map(::table).associateBy { it.name },
                indices = entities.flatMap(::indices).associateBy { it.name },
            ),
        )
    }

    private fun table(entity: JSONObject): SqlTable {
        val columns = entity.getJSONArray("fields").objects().map { field ->
            SqlColumn(
                name = field.getString("columnName"),
                affinity = field.getString("affinity"),
                // Room leaves `notNull` out of the export for a nullable column.
                notNull = field.optBoolean("notNull", false),
                defaultValue = if (field.has("defaultValue")) field.getString("defaultValue") else null,
            )
        }
        val primaryKey = entity.getJSONObject("primaryKey").getJSONArray("columnNames").strings()
        return SqlTable(
            name = entity.getString("tableName"),
            columns = columns.associateBy { it.name },
            primaryKey = primaryKey,
            isFts = entity.has("ftsVersion"),
        )
    }

    private fun indices(entity: JSONObject): List<SqlIndex> = indexJson(entity).map { index ->
        SqlIndex(
            name = index.getString("name"),
            table = entity.getString("tableName"),
            unique = index.getBoolean("unique"),
            columns = index.getJSONArray("columnNames").strings(),
        )
    }

    private fun indexJson(entity: JSONObject): List<JSONObject> = entity.optJSONArray("indices")?.objects().orEmpty()

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}

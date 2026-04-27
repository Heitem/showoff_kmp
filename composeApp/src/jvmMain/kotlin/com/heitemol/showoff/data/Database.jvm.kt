package com.heitemol.showoff.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.heitemol.showoff.db.ShowOffDatabase
import java.io.File
import java.util.Properties

fun createDatabase(): ShowOffDatabase {
    val dbFile = File(System.getProperty("user.home"), ".showoff/showoff.db")
    dbFile.parentFile?.mkdirs()
    val isNew = !dbFile.exists() || dbFile.length() == 0L
    val driver = JdbcSqliteDriver(
        url = "jdbc:sqlite:${dbFile.absolutePath}",
        properties = Properties()
    )
    val schema = ShowOffDatabase.Schema
    val target = schema.version

    if (isNew) {
        schema.create(driver)
    } else {
        val current = readUserVersion(driver)
        // If versioning was never set (legacy DB), assume we're at v1 — the initial schema.
        val effective = if (current == 0L) 1L else current
        if (effective < target) {
            runCatching { schema.migrate(driver, effective, target) }
        }
    }
    driver.execute(null, "PRAGMA user_version = $target", 0)
    return ShowOffDatabase(driver)
}

private fun readUserVersion(driver: JdbcSqliteDriver): Long =
    runCatching {
        driver.executeQuery(
            identifier = null,
            sql = "PRAGMA user_version",
            mapper = { cursor ->
                QueryResult.Value(if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L)
            },
            parameters = 0
        ).value
    }.getOrDefault(0L)

package com.heitemol.showoff.data

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.heitemol.showoff.db.ShowOffDatabase

fun createDatabase(context: Context): ShowOffDatabase {
    val driver = AndroidSqliteDriver(
        schema = ShowOffDatabase.Schema,
        context = context,
        name = "showoff.db"
    )
    return ShowOffDatabase(driver)
}

package org.example.clink.data.db

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

fun createAndroidSqlDriver(context: Context): SqlDriver =
    AndroidSqliteDriver(ClinkDatabase.Schema, context, "clink.db")

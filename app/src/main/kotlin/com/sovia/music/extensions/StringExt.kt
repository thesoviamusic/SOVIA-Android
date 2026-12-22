// StringExt.kt

package com.sovia.music.extensions

import androidx.sqlite.db.SimpleSQLiteQuery

inline fun <reified T : Enum<T>> String?.toEnum(defaultValue: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: defaultValue

fun String.toSQLiteQuery(): SimpleSQLiteQuery = SimpleSQLiteQuery(this)

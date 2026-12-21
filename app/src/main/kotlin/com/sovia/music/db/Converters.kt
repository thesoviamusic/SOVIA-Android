package com.sovia.music.db

import androidx.room.TypeConverter
import java.time.LocalDateTime
import java.time.ZoneOffset

class Converters {
    @TypeConverter
    fun fromTimestamp(value: Long?): LocalDateTime? {
        val millis = value ?: return null
        val seconds = Math.floorDiv(millis, 1000L)
        val nanos = Math.floorMod(millis, 1000L).toInt() * 1_000_000
        return LocalDateTime.ofEpochSecond(seconds, nanos, ZoneOffset.UTC)
    }

    @TypeConverter
    fun dateToTimestamp(date: LocalDateTime?): Long? {
        if (date == null) return null
        return date.toInstant(ZoneOffset.UTC).toEpochMilli()
    }
}

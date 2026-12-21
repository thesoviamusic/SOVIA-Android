package com.sovia.music.ui.screens.recap

import com.mochyy.mochymusic.db.RecapEventRow
import java.time.LocalDate

internal object ReplayAggregation {
    data class SongTotal(var ms: Long = 0L, var plays: Int = 0)
    data class Totals(val totalMs: Long, val songs: Map<String, SongTotal>,
        val weekday: LongArray, val hour: LongArray, val buckets: LongArray)
    private fun add(a: Long, b: Long): Long = if (Long.MAX_VALUE - a < b) Long.MAX_VALUE else a + b

    fun aggregate(range: StatsRange, events: List<RecapEventRow>): Totals {
        val songs = linkedMapOf<String, SongTotal>()
        val week = LongArray(7)
        val hours = LongArray(24)
        val buckets = LongArray(range.bucketCount)
        var total = 0L
        for (event in events) {
            val ms = event.playTime.coerceAtLeast(0L)
            val at = storedMillisToDateTime(event.timestamp)
            val song = songs.getOrPut(event.songId) { SongTotal() }
            song.ms = add(song.ms, ms)
            if (song.plays < Int.MAX_VALUE) song.plays++
            total = add(total, ms)
            val weekday = at.dayOfWeek.value - 1
            week[weekday] = add(week[weekday], ms)
            hours[at.hour] = add(hours[at.hour], ms)
            val index = if (range.kind == StatsRange.Kind.Month) at.dayOfMonth - 1 else at.monthValue - 1
            if (index in buckets.indices) buckets[index] = add(buckets[index], ms)
        }
        return Totals(total, songs, week, hours, buckets)
    }

    fun longestDailyStreak(days: Collection<LocalDate>): Int {
        var best = 0
        var current = 0
        var previous: Long? = null
        for (day in days.map { it.toEpochDay() }.distinct().sorted()) {
            current = if (previous?.plus(1) == day) current + 1 else 1
            best = maxOf(best, current)
            previous = day
        }
        return best
    }

    fun longestSession(events: List<RecapEventRow>, allowedGap: Long): Pair<Long, Long?> {
        var previous: RecapEventRow? = null
        var start: Long? = null
        var length = 0L
        var best = 0L
        var bestStart: Long? = null
        for (event in events.sortedBy { it.timestamp }) {
            val prev = previous
            if (prev == null || event.timestamp.toDouble() - prev.timestamp.toDouble() >
                maxOf(prev.playTime, event.playTime, 0L).toDouble() + allowedGap) {
                length = 0
                start = event.timestamp
            }
            length = add(length, event.playTime.coerceAtLeast(0L))
            if (bestStart == null || length > best) { best = length; bestStart = start }
            previous = event
        }
        return best to bestStart
    }

    data class Run<T>(val key: T, val start: Int, val length: Int)
    fun <T : Any> longestRun(values: List<T?>): Run<T>? {
        var current: T? = null
        var start = 0
        var best: Run<T>? = null
        for ((index, key) in values.withIndex()) {
            if (key == null || key != current) { current = key; start = index }
            val length = index - start + 1
            if (key != null && length >= 2 && length >= (best?.length ?: 0)) best = Run(key, start, length)
        }
        return best
    }
}

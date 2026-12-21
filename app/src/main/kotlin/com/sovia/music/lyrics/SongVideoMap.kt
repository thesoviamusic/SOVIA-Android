package com.sovia.music.lyrics

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Piecewise mapping from the album recording's clock to the video clock.
 * Timing samples are snapshotted, and ordered samples use logarithmic lookup.
 */
class SongVideoMap(runs: List<Run>) {
    val runs: List<Run> = runs.toList()
    private val orderedEnds = this.runs.indices.drop(1).all {
        this.runs[it - 1].toSongMs <= this.runs[it].toSongMs
    }

    class Point(val songMs: Long, val deltaMs: Long)

    class Run(
        val fromSongMs: Long,
        val toSongMs: Long,
        val deltaMs: Long,
        points: List<Point> = emptyList(),
    ) {
        val points: List<Point> = points.sortedBy { it.songMs }
        val firstDeltaMs: Long get() = points.firstOrNull()?.deltaMs ?: deltaMs
        val lastDeltaMs: Long get() = points.lastOrNull()?.deltaMs ?: deltaMs
        val driftRate: Double
            get() {
                if (points.size < 2) return 0.0
                val elapsed = distance(points.last().songMs, points.first().songMs).coerceAtLeast(1.0)
                return distance(lastDeltaMs, firstDeltaMs) / elapsed
            }

        fun deltaAt(songMs: Long): Long {
            if (points.isEmpty()) return deltaMs
            if (points.size == 1) return firstDeltaMs
            val first = points.first()
            val last = points.last()
            if (songMs <= first.songMs) {
                val reach = distance(first.songMs, songMs).coerceAtMost(30_000.0)
                return add(firstDeltaMs, (-driftRate * reach).roundToLong())
            }
            if (songMs >= last.songMs) {
                val reach = distance(songMs, last.songMs).coerceAtMost(30_000.0)
                return add(lastDeltaMs, (driftRate * reach).roundToLong())
            }
            val right = lowerBound(points.size, songMs) { points[it].songMs }
            val a = points[right - 1]
            val b = points[right]
            return interpolate(a.songMs, a.deltaMs, b.songMs, b.deltaMs, songMs)
        }
    }

    val isShifted: Boolean
        get() = runs.any { run ->
            significant(run.deltaMs) || run.points.any { significant(it.deltaMs) }
        }

    fun deltaAt(songMs: Long): Long {
        if (runs.isEmpty()) return 0L
        val next = if (orderedEnds) lowerBound(runs.size, songMs) { runs[it].toSongMs }
            else runs.indexOfFirst { it.toSongMs >= songMs }.let { if (it < 0) runs.size else it }
        if (next == runs.size) return runs.last().deltaAt(songMs)
        val right = runs[next]
        if (next == 0 || songMs >= right.fromSongMs) return right.deltaAt(songMs)

        val left = runs[next - 1]
        val gap = distance(right.fromSongMs, left.toSongMs)
        val jump = distance(right.firstDeltaMs, left.lastDeltaMs)
        val prediction = left.driftRate * gap
        val continuous = left.points.size > 1 && right.points.size > 1 &&
            abs(jump - prediction) <= 450.0 && abs(jump) <= gap / 4.0
        if (continuous) {
            return interpolate(left.toSongMs, left.lastDeltaMs, right.fromSongMs,
                right.firstDeltaMs, songMs)
        }
        val nearerLeft = distance(songMs, left.toSongMs) < distance(right.fromSongMs, songMs)
        return if (nearerLeft) left.deltaAt(songMs) else right.deltaAt(songMs)
    }

    fun videoMsAt(songMs: Long): Long = add(songMs, deltaAt(songMs))

    override fun toString(): String = runs.joinToString { run ->
        "${run.fromSongMs}..${run.toSongMs}:${run.deltaMs}" +
            if (run.points.size > 1) "(${run.firstDeltaMs}->${run.lastDeltaMs})" else ""
    }

    private companion object {
        fun significant(value: Long): Boolean = value >= 250L || value <= -250L

        // Retain exact ordinary millisecond differences, even close to the
        // signed-Long bounds. Fall back to floating arithmetic on overflow.
        fun distance(a: Long, b: Long): Double {
            val d = a - b
            return if (((a xor b) and (a xor d)) < 0L) a.toDouble() - b.toDouble()
                else d.toDouble()
        }

        fun add(a: Long, b: Long): Long {
            if (b > 0L && a > Long.MAX_VALUE - b) return Long.MAX_VALUE
            if (b < 0L && a < Long.MIN_VALUE - b) return Long.MIN_VALUE
            return a + b
        }

        inline fun lowerBound(size: Int, target: Long, time: (Int) -> Long): Int {
            var lo = 0
            var hi = size
            while (lo < hi) {
                val mid = lo + (hi - lo) / 2
                if (time(mid) < target) lo = mid + 1 else hi = mid
            }
            return lo
        }

        fun interpolate(x0: Long, y0: Long, x1: Long, y1: Long, x: Long): Long {
            if (x1 <= x0) return y1
            if (x <= x0) return y0
            if (x >= x1) return y1
            val fraction = (distance(x, x0) / distance(x1, x0)).coerceIn(0.0, 1.0)
            val difference = y1 - y0
            if (((y1 xor y0) and (y1 xor difference)) < 0L) {
                return (y0.toDouble() * (1.0 - fraction) + y1.toDouble() * fraction).roundToLong()
            }
            return add(y0, (difference.toDouble() * fraction).roundToLong())
        }
    }
}

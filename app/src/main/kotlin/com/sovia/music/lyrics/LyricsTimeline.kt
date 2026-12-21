package com.sovia.music.lyrics

internal object LyricsTimeline {
    /** Parsed lyric lines are ordered by start timestamp. Return size after the final line. */
    fun activeIndex(size: Int, position: Long, endMs: Long, leadMs: Long, timestamp: (Int) -> Long): Int {
        if (size <= 0) return -1
        if (position >= endMs) return size
        val lead = leadMs.coerceAtLeast(0)
        val target = if (position > Long.MAX_VALUE - lead) Long.MAX_VALUE else position + lead
        var left = 0
        var right = size
        while (left < right) {
            val middle = left + (right - left) / 2
            if (timestamp(middle) < target) left = middle + 1 else right = middle
        }
        return left - 1
    }
}

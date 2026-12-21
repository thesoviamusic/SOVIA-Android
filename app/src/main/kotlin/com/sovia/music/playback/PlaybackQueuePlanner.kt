package com.sovia.music.playback

import kotlin.random.Random

internal enum class PlaybackQueueKind { NORMAL, MANUAL, AUTOPLAY }

internal data class PlaybackStart<T>(val items: List<T>, val index: Int, val positionMs: Long)
internal data class PreloadCompletion<T>(val before: List<T>, val after: List<T>, val matched: Boolean)

/** Pure queue orchestration; the caller owns Media3, network requests and audio effects. */
internal object PlaybackQueuePlanner {
    fun <T> start(
        source: List<T>,
        requestedIndex: Int,
        positionMs: Long,
        manual: List<T>,
    ): PlaybackStart<T>? {
        if (source.isEmpty()) return null
        val index = requestedIndex.coerceIn(0, source.lastIndex)
        val result = buildList(source.size + manual.size) {
            addAll(source.subList(0, index + 1))
            addAll(manual)
            addAll(source.subList(index + 1, source.size))
        }
        // Do not apply a saved offset to the wrong song if a stale index is corrected.
        // For a valid index, leave Media3's special default-position sentinel untouched.
        return PlaybackStart(result, index, if (index == requestedIndex || requestedIndex == -1) positionMs else 0L)
    }

    fun <T> completePreload(source: List<T>, currentId: String, id: (T) -> String): PreloadCompletion<T> {
        val index = source.indexOfFirst { id(it) == currentId }
        if (index == -1) return PreloadCompletion(emptyList(), source.toList(), false)
        return PreloadCompletion(
            source.subList(0, index).toList(),
            source.subList(index + 1, source.size).toList(),
            true,
        )
    }

    fun shuffle(
        categories: List<PlaybackQueueKind>,
        requestedIndex: Int,
        originalCount: Int,
        playlistFirst: Boolean,
        keepHistory: Boolean,
        random: Random = Random.Default,
    ): IntArray {
        if (categories.isEmpty()) return IntArray(0)
        val current = requestedIndex.coerceIn(0, categories.lastIndex)
        val history = if (keepHistory && requestedIndex in categories.indices) current else 0
        val boundary = originalCount.coerceIn(0, categories.size)
        val manual = ArrayList<Int>()
        val normal = ArrayList<Int>()
        val autoplay = ArrayList<Int>()
        for (index in history until categories.size) {
            if (index == current) continue
            when {
                categories[index] == PlaybackQueueKind.AUTOPLAY -> autoplay.add(index)
                categories[index] == PlaybackQueueKind.MANUAL && index > current -> manual.add(index)
                else -> normal.add(index)
            }
        }
        val mixed = if (playlistFirst && boundary in 1 until categories.size) {
            normal.filter { it < boundary }.shuffled(random) +
                normal.filter { it >= boundary }.shuffled(random)
        } else normal.shuffled(random)

        return buildList(categories.size) {
            addAll(0 until history)
            add(current)
            addAll(manual)
            addAll(mixed)
            addAll(autoplay)
        }.toIntArray()
    }
}

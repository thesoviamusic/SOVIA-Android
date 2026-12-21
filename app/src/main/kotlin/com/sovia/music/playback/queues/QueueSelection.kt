package com.sovia.music.playback.queues

/**
 * Maps a source queue to its filtered version without accidentally seeking into
 * a different track. Identity is the source index, so duplicate media IDs
 * remain distinguishable. No platform or provider dependency.
 */
internal data class QueueSelection<T>(
    val items: List<T>,
    val selectedIndex: Int,
    val positionMs: Long,
    val changed: Boolean,
)

internal fun <T> selectQueueItems(
    source: List<T>,
    selectedIndex: Int,
    positionMs: Long,
    keep: (T) -> Boolean,
): QueueSelection<T> {
    val retained = ArrayList<T>(source.size)
    var exact = -1
    var next = -1
    var previous = -1

    source.forEachIndexed { index, item ->
        if (keep(item)) {
            val outputIndex = retained.size
            when {
                index == selectedIndex -> exact = outputIndex
                index > selectedIndex && next == -1 -> next = outputIndex
                index < selectedIndex -> previous = outputIndex
            }
            retained.add(item)
        }
    }

    if (retained.size == source.size) {
        return QueueSelection(source, selectedIndex, positionMs, false)
    }
    if (retained.isEmpty()) {
        return QueueSelection(emptyList(), -1, 0L, true)
    }
    // Preserve the unset-index sentinel used by queues that have no selected item.
    if (selectedIndex < 0) {
        return QueueSelection(retained, -1, 0L, true)
    }
    if (exact >= 0) {
        return QueueSelection(retained, exact, positionMs, true)
    }
    // When the original track is hidden, prefer the next surviving track;
    // otherwise use the last preceding one. Never carry its old seek offset.
    val replacement = if (next >= 0) next else previous.coerceAtLeast(0)
    return QueueSelection(retained, replacement, 0L, true)
}

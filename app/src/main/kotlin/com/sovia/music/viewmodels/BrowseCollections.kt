package com.sovia.music.viewmodels

import java.time.LocalDate

internal object BrowseCollections {
    fun <T> interleave(groups: List<List<T>>): List<T> = buildList {
        val iterators = groups.map { it.iterator() }
        while (iterators.any { it.hasNext() }) {
            for (iterator in iterators) if (iterator.hasNext()) add(iterator.next())
        }
    }
    fun <T, K> mergeUnique(first: List<T>, next: List<T>, id: (T) -> K): List<T> {
        val seen = HashSet<K>()
        return buildList {
            for (list in listOf(first, next)) for (item in list) if (seen.add(id(item))) add(item)
        }
    }
    fun <T, K> historyByDay(events: List<T>, day: (T) -> LocalDate, id: (T) -> K,
        visible: (T) -> Boolean): Map<LocalDate, List<T>> {
        val days = java.util.TreeMap<LocalDate, LinkedHashMap<K, T>>(reverseOrder())
        for (event in events) if (visible(event)) {
            days.getOrPut(day(event)) { LinkedHashMap() }.putIfAbsent(id(event), event)
        }
        return days.mapValues { it.value.values.toList() }
    }
}

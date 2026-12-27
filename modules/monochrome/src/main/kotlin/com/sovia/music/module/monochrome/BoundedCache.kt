package com.sovia.music.module.monochrome

import java.util.LinkedHashMap

/** Small synchronized LRU cache for module state that must never grow with catalog traffic. */
internal class BoundedCache<K : Any, V : Any>(private val capacity: Int) {
    init {
        require(capacity > 0) { "Cache capacity must be positive" }
    }

    private val entries = LinkedHashMap<K, V>(capacity, LoadFactor, true)

    @Synchronized
    operator fun get(key: K): V? = entries[key]

    @Synchronized
    operator fun set(key: K, value: V) {
        entries[key] = value
        while (entries.size > capacity) {
            val oldest = entries.entries.iterator()
            if (!oldest.hasNext()) break
            oldest.next()
            oldest.remove()
        }
    }

    @Synchronized
    fun remove(key: K): V? = entries.remove(key)

    @Synchronized
    fun removeIf(predicate: (K) -> Boolean) {
        val iterator = entries.keys.iterator()
        while (iterator.hasNext()) {
            if (predicate(iterator.next())) iterator.remove()
        }
    }

    @Synchronized
    fun clear() = entries.clear()

    @Synchronized
    fun size(): Int = entries.size

    private companion object {
        const val LoadFactor = 0.75f
    }
}

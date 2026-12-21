package com.sovia.music.viewmodels

import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

internal object RecommendationRanking {
    fun recencyWeight(ageDays: Double): Double {
        if (!ageDays.isFinite() || ageDays > 90.0) return 0.0
        return 0.5.pow(ageDays.coerceAtLeast(0.0) / (14.0 * kotlin.math.ln(2.0)))
    }

    /** Roulette selection without replacement; invalid or zero weights are ignored. */
    fun <T> sample(candidates: List<Pair<T, Double>>, count: Int, rng: Random = Random.Default): List<T> {
        val pool = candidates.filter { it.second.isFinite() && it.second > 0.0 }.toMutableList()
        return buildList {
            repeat(count.coerceIn(0, pool.size)) {
                val scale = pool.maxOf { it.second }
                val total = pool.sumOf { it.second / scale }
                var ticket = rng.nextDouble(total)
                var selected = pool.lastIndex
                for (i in pool.indices) {
                    ticket -= pool[i].second / scale
                    if (ticket < 0.0) { selected = i; break }
                }
                add(pool.removeAt(selected).first)
            }
        }
    }

    /** Fill from fresh tracks first, reserving a small quota for known tracks. */
    fun <T> diverseSelection(items: List<T>, limit: Int, perArtist: Int,
        familiar: (T) -> Boolean, artist: (T) -> String?, rng: Random = Random.Default): List<T> {
        if (limit <= 0 || perArtist <= 0) return emptyList()
        val known = items.filter(familiar).shuffled(rng)
        val fresh = items.filterNot(familiar).shuffled(rng)
        val result = ArrayList<T>()
        val counts = HashMap<String, Int>()
        fun accept(item: T): Boolean {
            if (result.size >= limit) return false
            val key = artist(item)?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            if (key != null && (counts[key] ?: 0) >= perArtist) return false
            result.add(item)
            if (key != null) counts[key] = (counts[key] ?: 0) + 1
            return true
        }
        val quota = minOf(known.size, (limit / 4).coerceAtLeast(1))
        val remainingKnown = ArrayList<T>()
        for (item in known) {
            if (result.size < quota) accept(item) else remainingKnown.add(item)
        }
        fresh.forEach { accept(it) }
        remainingKnown.forEach { accept(it) }
        return result.shuffled(rng)
    }
}

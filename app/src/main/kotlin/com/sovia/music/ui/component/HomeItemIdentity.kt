package com.sovia.music.ui.component

/** Preserve the caller's keys wherever unique, assign collision-free saved-state-safe
 * string keys to repeated occurrences. Never drop duplicate content. */
internal object HomeItemIdentity {
    fun unique(raw: List<Any>): List<Any> {
        val reserved = raw.toHashSet()
        val seen = HashSet<Any>()
        var serial = 0
        return raw.map { key ->
            if (seen.add(key)) key else {
                var candidate: String
                do {
                    candidate = "sovia-home-occurrence:" + serial++
                } while (candidate in reserved || !seen.add(candidate))
                candidate
            }
        }
    }
}

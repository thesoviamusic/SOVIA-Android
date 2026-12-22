package com.sovia.music.ui.screens.search

import java.text.Normalizer

internal object SearchResultRanking {
    private val marks=Regex("\\p{M}+")
    private val boundaries=Regex("[^\\p{L}\\p{N}]+")
    private fun words(text: String): List<String> =
        boundaries.split(marks.replace(Normalizer.normalize(text.lowercase(),Normalizer.Form.NFD),""))
            .filter { it.isNotEmpty() }

    fun <T> best(items: List<T>, query: String, title: (T)->String, credits: (T)->List<String>,
        artist: (T)->Boolean, video: (T)->Boolean): T? {
        if(items.isEmpty()) return null
        val requested=words(query)
        if(requested.isEmpty()) return items.first()
        var chosen=items.first()
        var max=0
        val normalized=requested.joinToString(" ")
        for(item in items) {
            val titleWords=words(title(item))
            val exact=titleWords.joinToString(" ")==normalized
            if(artist(item)&&exact) return item
            val vocabulary=HashSet(titleWords)
            for(credit in credits(item)) vocabulary.addAll(words(credit))
            val matched=requested.count { it in vocabulary }
            if(matched==0) continue
            val bonus=if(exact) 100 else if(matched==requested.size) 40 else 0
            val score=(matched*100/requested.size+bonus-if(video(item)) 5 else 0).coerceAtLeast(1)
            if(score>max) { max=score;chosen=item }
        }
        return chosen
    }
}

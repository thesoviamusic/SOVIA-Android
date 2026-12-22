package com.sovia.music.importer

/** Separate unambiguous collaborators, while leaving ambiguous band names intact. */
internal object LocalArtistNames {
    private val explicit = Regex(
        "\\s*(?:;|\\u0000|\\s/\\s|\\(?\\b(?:feat\\.?|ft\\.|featuring)\\s)\\s*",
        RegexOption.IGNORE_CASE,
    )
    private val conditional = Regex("\\s*(?:,|\\s&\\s|\\sx\\s|\\sand\\s)\\s*",RegexOption.IGNORE_CASE)

    fun split(tag: String, albumArtist: String?, known: (String) -> Boolean): List<String> {
        val result = LinkedHashMap<String,String>()
        val reference = albumArtist?.trim()
        for (raw in explicit.split(tag)) {
            val name = raw.trim().trim('(',')','[',']').trim()
            if (name.isEmpty()) continue
            val candidates = conditional.split(name).map(String::trim).filter(String::isNotEmpty)
            val confirmed = candidates.size > 1 && candidates.all {
                it.equals(reference,ignoreCase=true) || known(it)
            }
            for (artist in if (confirmed) candidates else listOf(name)) {
                result.putIfAbsent(artist.lowercase(),artist)
            }
        }
        return if (result.isEmpty()) listOf(tag.trim()) else result.values.toList()
    }
}

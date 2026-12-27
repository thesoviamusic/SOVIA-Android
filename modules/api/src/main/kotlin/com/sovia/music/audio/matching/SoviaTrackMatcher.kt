package com.sovia.music.audio.matching

import com.sovia.music.module.api.TrackQuery

import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

/** A recording returned by a source module's catalog. */
class CatalogTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long? = null,
    val isrc: String? = null,
)

/**
 * SOVIA's catalog identity resolver.
 *
 * It compares title shape, credited performers, recording-version markers and runtime.
 * The score is deliberately conservative: a false negative can try another source, while
 * a false positive can play a different recording.
 */
object SoviaTrackMatcher {
    class Scored(val track: CatalogTrack, val score: Float)

    private enum class Version(val markers: Set<String>) {
        Remix(setOf("remix", "rework", "refix")),
        Live(setOf("live", "concert")),
        Acoustic(setOf("acoustic", "unplugged")),
        Instrumental(setOf("instrumental", "karaoke")),
        Speed(setOf("sped up", "speed up", "slowed", "nightcore", "daycore")),
        Demo(setOf("demo", "rough")),
        Cover(setOf("cover", "tribute")),
        Mix(setOf("mix")),
        Edit(setOf("edit")),
        Alternate(setOf("version", "alternate")),
        Piano(setOf("piano")),
        Orchestral(setOf("orchestral", "symphonic")),
    }

    private val phraseDecorationPatterns = listOf(
        "official music video", "music video", "lyric video", "lyrics video", "official lyrics",
    ).map { Regex("""(?i)\b${Regex.escape(it)}\b""") }
    private val artistStopWords = setOf("the", "and", "with", "feat", "featuring", "ft", "x")
    private val whitespacePattern = Regex("\\s+")
    private val decorationMarkers = setOf(
        "official", "video", "audio", "lyrics", "lyric", "visualizer", "visualiser",
        "hd", "4k", "explicit", "clean", "remaster", "remastered",
    )

    private val tokenPattern = Regex("[\\p{L}\\p{N}]+")
    private val featurePattern = Regex(
        """(?i)\s*(?:\(|\[)\s*(?:feat(?:uring)?|ft|with|prod(?:uced)? by)\b[^)\]]*[)\]]"""
    )
    private val suffixDecorationPattern = Regex(
        """(?i)\s+[-–|:]\s+.*\b(?:official|video|audio|lyrics?|visuali[sz]er|remaster(?:ed)?)\b.*$"""
    )
    private val featureSuffixPattern = Regex("""(?i)\s+(?:feat(?:uring)?|ft)\.?\s+.*$""")

    fun best(query: TrackQuery, candidates: List<CatalogTrack>): Scored? =
        ranked(query, candidates).firstOrNull()

    /** Returns acceptable candidates in descending score, preserving input order for ties. */
    fun ranked(query: TrackQuery, candidates: List<CatalogTrack>): List<Scored> {
        val wantedIsrc = query.isrc.normalizedIsrc()
        return candidates.map { candidate ->
            val candidateIsrc = candidate.isrc.normalizedIsrc()
            val value = if (wantedIsrc != null && wantedIsrc == candidateIsrc) {
                1f
            } else {
                score(query, candidate)
            }
            Scored(candidate, value)
        }.filter { it.score >= ACCEPTANCE_SCORE }
            .sortedByDescending { it.score }
    }

    fun score(query: TrackQuery, song: CatalogTrack): Float {
        val wantedTitle = core(query.title)
        val candidateTitle = core(song.title)
        if (wantedTitle.isEmpty() || candidateTitle.isEmpty()) return 0f

        val titleScore = titleSimilarity(wantedTitle, candidateTitle)
        if (titleScore < MIN_TITLE_SCORE) return 0f

        val artistScore = artistSimilarity(query.artists, song.artist)
        if (artistScore < MIN_ARTIST_SCORE) return 0f

        val runtimeScore = runtimeSimilarity(query.durationMs, song.durationMs)
        val versionPenalty = versionMismatch(query.title, song.title)

        return (
            TITLE_WEIGHT * titleScore +
                ARTIST_WEIGHT * artistScore +
                DURATION_WEIGHT * runtimeScore -
                versionPenalty
            ).coerceIn(0f, 1f)
    }

    /** Normalized title used to build source search queries and compare catalog entries. */
    fun core(title: String): String {
        var value = fold(title)
        value = featurePattern.replace(value, " ")
        value = featureSuffixPattern.replace(value, " ")
        value = suffixDecorationPattern.replace(value, " ")
        phraseDecorationPatterns.forEach { pattern ->
            value = pattern.replace(value, " ")
        }
        val tokens = tokenPattern.findAll(value).map { it.value }.toList()
        val kept = tokens.filterNot { it in decorationMarkers || it == "the" || it == "and" }
        return kept.joinToString(" ")
    }

    private fun titleSimilarity(left: String, right: String): Float {
        if (left == right) return 1f
        val leftTokens = left.split(' ').filter(String::isNotBlank)
        val rightTokens = right.split(' ').filter(String::isNotBlank)
        if (leftTokens.isEmpty() || rightTokens.isEmpty()) return 0f

        val leftSet = leftTokens.toSet()
        val rightSet = rightTokens.toSet()
        val overlap = (leftSet intersect rightSet).size.toFloat()
        val dice = (2f * overlap) / (leftSet.size + rightSet.size).toFloat()
        val edit = normalizedEditSimilarity(left, right)
        return (0.62f * dice + 0.38f * edit).coerceIn(0f, 1f)
    }

    private fun normalizedEditSimilarity(left: String, right: String): Float {
        val longest = max(left.length, right.length)
        if (longest == 0) return 1f
        if (min(left.length, right.length) == 0) return 0f

        // Two rolling rows keep memory bounded by the shorter title.
        val a: String
        val b: String
        if (left.length >= right.length) {
            a = left
            b = right
        } else {
            a = right
            b = left
        }

        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in a.indices) {
            current[0] = i + 1
            for (j in b.indices) {
                val substitution = if (a[i] == b[j]) 0 else 1
                current[j + 1] = min(
                    min(current[j] + 1, previous[j + 1] + 1),
                    previous[j] + substitution,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return (1f - previous[b.length].toFloat() / longest.toFloat()).coerceIn(0f, 1f)
    }

    private fun artistSimilarity(queryArtists: List<String>, catalogArtists: String): Float {
        val catalog = artistTokens(catalogArtists)
        if (catalog.isEmpty()) return 0f

        val requested = queryArtists.flatMap(::artistTokens).toSet()
        if (requested.isEmpty()) return 0f

        // F1 balances missing requested performers against extra catalog-side credits.
        val shared = requested.count { it in catalog }.toFloat()
        val recall = shared / requested.size.toFloat()
        val precision = shared / catalog.size.toFloat()
        val denominator = precision + recall
        if (denominator == 0f) return 0f
        return (2f * precision * recall / denominator).coerceIn(0f, 1f)
    }

    private fun artistTokens(value: String): List<String> =
        tokenPattern.findAll(fold(value))
            .map { it.value }
            .filterNot { it in artistStopWords }
            .toList()

    private fun runtimeSimilarity(wantedMs: Long?, actualMs: Long?): Float {
        if (wantedMs == null || actualMs == null || wantedMs <= 0L || actualMs <= 0L) {
            return UNKNOWN_RUNTIME_SCORE
        }
        val deltaSeconds = kotlin.math.abs(wantedMs.toDouble() - actualMs.toDouble()) / 1_000.0
        return when {
            deltaSeconds <= RUNTIME_TOLERANCE_SECONDS -> 1f
            deltaSeconds >= RUNTIME_REJECTION_SECONDS -> 0f
            else -> (1.0 - (deltaSeconds - RUNTIME_TOLERANCE_SECONDS) /
                (RUNTIME_REJECTION_SECONDS - RUNTIME_TOLERANCE_SECONDS)).toFloat()
        }
    }

    private fun versionMismatch(wanted: String, actual: String): Float {
        val wantedMarkers = versionMarkers(wanted)
        val actualMarkers = versionMarkers(actual)
        val differences = (wantedMarkers - actualMarkers).size + (actualMarkers - wantedMarkers).size
        return (differences * VERSION_MISMATCH_PENALTY).coerceAtMost(MAX_VERSION_PENALTY)
    }

    private fun versionMarkers(value: String): Set<Version> {
        val normalized = " ${fold(value)} "
        return Version.entries.filterTo(mutableSetOf()) { version ->
            version.markers.any { marker ->
                val needle = " ${fold(marker)} "
                normalized.contains(needle)
            }
        }
    }

    private fun fold(value: String): String {
        val decomposed = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFKD)
        return decomposed
            .filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
            .replace('&', ' ')
            .replace(whitespacePattern, " ")
            .trim()
    }

    private fun String?.normalizedIsrc(): String? =
        this?.uppercase()?.filter(Char::isLetterOrDigit)?.takeIf { it.length == 12 }

    private const val ACCEPTANCE_SCORE = 0.70f
    private const val MIN_TITLE_SCORE = 0.55f
    private const val MIN_ARTIST_SCORE = 0.50f
    private const val TITLE_WEIGHT = 0.50f
    private const val ARTIST_WEIGHT = 0.30f
    private const val DURATION_WEIGHT = 0.20f
    private const val UNKNOWN_RUNTIME_SCORE = 0.60f
    private const val RUNTIME_TOLERANCE_SECONDS = 2.0
    private const val RUNTIME_REJECTION_SECONDS = 15.0
    private const val VERSION_MISMATCH_PENALTY = 0.22f
    private const val MAX_VERSION_PENALTY = 0.66f
}

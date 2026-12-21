package com.sovia.music.eq.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlin.math.pow

enum class ReplayGainMode { Track, Album }

data class ReplayGainParams(
    val mode: ReplayGainMode = ReplayGainMode.Track,
    val preampDb: Float = 3f,
)

class ReplayGainTags {
    private data class Snapshot(
        val trackGain: Float? = null,
        val trackPeak: Float? = null,
        val albumGain: Float? = null,
        val albumPeak: Float? = null,
    )

    @Volatile private var state = Snapshot()
    val trackGain get() = state.trackGain
    val trackPeak get() = state.trackPeak
    val albumGain get() = state.albumGain
    val albumPeak get() = state.albumPeak
    val present: Boolean get() = state.let { it.trackGain != null || it.albumGain != null }

    @OptIn(UnstableApi::class)
    fun update(tracks: Tracks) {
        val tags = buildList<Pair<String, String>> {
            tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.forEach { group ->
                repeat(group.length) { index ->
                    if (group.isTrackSelected(index)) {
                        group.getTrackFormat(index).metadata?.let { metadata ->
                            repeat(metadata.length()) { e ->
                                (metadata.get(e) as? VorbisComment)?.let { add(it.key to it.value) }
                            }
                        }
                    }
                }
            }
        }
        update(tags)
    }

    fun update(comments: List<Pair<String, String>>) {
        val values = HashMap<String, Float>()
        for ((key, text) in comments) {
            val value = number(text) ?: continue
            values[key.trim().uppercase(java.util.Locale.ROOT)] = value
        }
        state = Snapshot(
            values["REPLAYGAIN_TRACK_GAIN"],
            values["REPLAYGAIN_TRACK_PEAK"]?.takeIf { it > 0f },
            values["REPLAYGAIN_ALBUM_GAIN"],
            values["REPLAYGAIN_ALBUM_PEAK"]?.takeIf { it > 0f },
        )
    }

    fun linear(params: ReplayGainParams, normalize: Boolean): Float {
        if (!normalize) return 1f
        val snapshot = state
        val album = params.mode == ReplayGainMode.Album
        val db = if (album) snapshot.albumGain ?: snapshot.trackGain else snapshot.trackGain ?: snapshot.albumGain
        val gain = db ?: return 1f
        val peak = if (album) snapshot.albumPeak ?: snapshot.trackPeak else snapshot.trackPeak ?: snapshot.albumPeak
        val preamp = params.preampDb.takeIf { it.isFinite() } ?: 0f
        val calculated = 10.0.pow((gain.toDouble() + preamp) / 20.0)
        val ceiling = if (peak != null) minOf(1.0, 1.0 / peak) else 1.0
        // Never defeat the peak ceiling, including for outlying metadata.
        return minOf(calculated.coerceIn(0.03, 1.0), ceiling).toFloat()
    }

    companion object {
        private val numeric = Regex("""[-+]?\d+(?:\.\d+)?""")
        internal fun number(text: String): Float? =
            numeric.find(text)?.value?.toFloatOrNull()?.takeIf { it.isFinite() }
    }
}

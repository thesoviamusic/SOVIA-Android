package com.sovia.music.playback

/** Release stages are isolated: a stop or clear failure must never skip release or bookkeeping. */
internal object PlayerResourceLifecycle {
    fun dispose(
        detach: () -> Unit,
        stop: () -> Unit,
        clear: () -> Unit,
        release: () -> Unit,
        forget: () -> Unit,
        onFailure: (String, Exception) -> Unit,
    ) {
        fun stage(name: String, action: () -> Unit) {
            try {
                action()
            } catch (error: Exception) {
                try { onFailure(name, error) } catch (_: Exception) { }
            }
        }
        stage("detach", detach)
        stage("stop", stop)
        stage("clear", clear)
        try {
            stage("release", release)
        } finally {
            stage("forget", forget)
        }
    }
}

/** Existing playback buffering contract, validated before use by the player builder. */
internal data class PlaybackBufferProfile(
    val minimumMs: Int,
    val maximumMs: Int,
    val startMs: Int,
    val rebufferMs: Int,
    val targetBytes: Int,
    val prioritizeTime: Boolean,
) {
    init {
        require(startMs >= 0 && rebufferMs >= 0)
        require(minimumMs >= maxOf(startMs, rebufferMs))
        require(maximumMs >= minimumMs)
        require(targetBytes > 0)
    }

    companion object {
        val Music = PlaybackBufferProfile(15_000, 25_000, 1_500, 3_000, 6 * 1024 * 1024, true)
    }
}

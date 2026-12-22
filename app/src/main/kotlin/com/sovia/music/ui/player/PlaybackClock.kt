// PlaybackClock.kt

package com.sovia.music.ui.player

import android.view.animation.AnimationUtils
import androidx.compose.runtime.Stable
import androidx.media3.common.Player
import com.sovia.music.playback.PlayerConnection

// the playback position for the frame on screen, so lyrics and the seek bar glide every frame instead of stepping with the 66ms poller
@Stable
class PlaybackClock(
    private val readPositionMs: () -> Long,
    private val readIsPlaying: () -> Boolean,
    private val readSpeed: () -> Float = { 1f },
    private val offsetMs: () -> Long = { 0L },
    private val hasSource: () -> Boolean = { true },
) : () -> Long {
    constructor(
        player: () -> Player?,
        offsetMs: () -> Long = { 0L },
    ) : this(
        readPositionMs = { player()?.currentPosition?.coerceAtLeast(0L) ?: 0L },
        readIsPlaying = { player()?.isPlaying == true },
        readSpeed = { player()?.playbackParameters?.speed ?: 1f },
        offsetMs = offsetMs,
        hasSource = { player() != null },
    )

    constructor(
        connection: PlayerConnection?,
        offsetMs: () -> Long = { 0L },
    ) : this(
        readPositionMs = { connection?.effectivePositionMs ?: 0L },
        readIsPlaying = { connection?.isEffectivelyPlayingNow == true },
        readSpeed = { connection?.effectivePlaybackSpeed ?: 1f },
        offsetMs = offsetMs,
        hasSource = { connection != null },
    )

    private val timing = FramePlaybackTiming()

    override fun invoke(): Long {
        val now = AnimationUtils.currentAnimationTimeMillis()
        if (!hasSource()) {
            timing.reset()
            return offsetMs()
        }
        val position = if (timing.isCurrentFrame(now)) timing.positionMs else timing.sample(
            nowMs = now,
            reportedMs = readPositionMs(),
            playing = readIsPlaying(),
            speed = readSpeed(),
        )
        return FramePlaybackTiming.saturatedAdd(position, offsetMs())
    }
}

package com.sovia.music.playback

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SleepTimer(
    private val scope: CoroutineScope,
    var player: Player,
) : Player.Listener {
    private var task: Job? = null
    private var generation = 0L
    private var deadline: SleepDeadline? = null

    // Wall-clock projection retained for existing callers; expiry uses elapsedRealtime.
    var triggerTime by mutableLongStateOf(-1L)
        private set
    var totalDurationMillis by mutableLongStateOf(0L)
        private set
    var isPaused by mutableStateOf(false)
        private set
    var remainingMillisWhenPaused by mutableLongStateOf(0L)
        private set
    var pauseWhenSongEnd by mutableStateOf(false)
        private set

    val isActive: Boolean get() = isRunning || isPaused || pauseWhenSongEnd
    val isRunning: Boolean get() = triggerTime != -1L && !isPaused

    internal fun remainingNow(): Long = if (isPaused) remainingMillisWhenPaused
        else deadline?.remaining(SystemClock.elapsedRealtime()) ?: 0L

    fun start(minute: Int) {
        if (minute == -1) {
            clear()
            pauseWhenSongEnd = true
        } else startSeconds(minute * 60L)
    }

    fun startSeconds(seconds: Long) {
        clear()
        val duration = sleepMillis(seconds)
        if (duration <= 0L) return
        totalDurationMillis = duration
        arm(duration)
    }

    fun pause() {
        if (!isRunning) return
        val remaining = remainingNow()
        if (remaining == 0L) {
            finish()
            return
        }
        disarm()
        remainingMillisWhenPaused = remaining
        isPaused = true
    }

    fun resume() {
        if (!isPaused) return
        val remaining = remainingMillisWhenPaused
        if (remaining <= 0L) { clear(); return }
        arm(remaining)
    }

    fun adjust(deltaSeconds: Long) {
        if (!isRunning && !isPaused) return
        val remaining = adjustedSleepMillis(remainingNow(), deltaSeconds)
        if (remaining == 0L) {
            if (isPaused) clear() else finish()
            return
        }
        totalDurationMillis = maxOf(totalDurationMillis, remaining)
        if (isPaused) remainingMillisWhenPaused = remaining
        else arm(remaining)
    }

    fun clear() {
        disarm()
        totalDurationMillis = 0L
        remainingMillisWhenPaused = 0L
        isPaused = false
        pauseWhenSongEnd = false
    }

    private fun arm(duration: Long) {
        disarm()
        isPaused = false
        remainingMillisWhenPaused = 0L
        val target = SleepDeadline(SystemClock.elapsedRealtime(), duration)
        deadline = target
        triggerTime = System.currentTimeMillis() + duration
        val token = generation
        task = scope.launch {
            while (generation == token) {
                val left = target.remaining(SystemClock.elapsedRealtime())
                if (left <= 0L) {
                    task = null
                    finish()
                    return@launch
                }
                delay(minOf(left, 1000L))
            }
        }
    }

    private fun disarm() {
        generation++
        task?.cancel()
        task = null
        deadline = null
        triggerTime = -1L
    }

    private fun finish() {
        clear()
        player.pause()
    }

    fun notifySongTransition() {
        if (pauseWhenSongEnd) finish()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        notifySongTransition()
    }

    override fun onPlaybackStateChanged(@Player.State playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) notifySongTransition()
    }
}

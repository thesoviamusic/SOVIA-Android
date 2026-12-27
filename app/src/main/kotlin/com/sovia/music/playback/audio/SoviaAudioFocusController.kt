package com.sovia.music.playback.audio

import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.media.AudioAttributes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Owns Android audio-focus requests and the playback response to focus transitions. */
internal class SoviaAudioFocusController(
    private val audioManager: AudioManager,
    private val scope: CoroutineScope,
    private val isMixing: () -> Boolean,
    private val isMuted: () -> Boolean,
    private val userVolume: () -> Float,
    private val isPlaying: () -> Boolean,
    private val isCasting: () -> Boolean,
    private val play: () -> Unit,
    private val pause: () -> Unit,
    private val setVolume: (Float) -> Unit,
) {
    private var focusRequest: AudioFocusRequest? = null
    private var legacyListener: AudioManager.OnAudioFocusChangeListener? = null
    private var reentrantGainPending = false
    private var released = false

    var hasAudioFocus: Boolean = false
        private set

    var wasPlayingBeforeAudioFocusLoss: Boolean = false
        private set

    private var lastFocusState: Int = AudioManager.AUDIOFOCUS_NONE

    fun setup() {
        check(!released) { "The audio-focus controller has been released" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(::onFocusChange)
                .setAcceptsDelayedFocusGain(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            legacyListener = AudioManager.OnAudioFocusChangeListener(::onFocusChange)
        }
    }

    fun request(): Boolean {
        if (released) return false
        if (isMixing() || hasAudioFocus) return true

        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = focusRequest ?: return false
                audioManager.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    legacyListener ?: return false,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
        }.getOrElse { return false }

        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (hasAudioFocus && lastFocusState == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            restoreUserVolume()
            lastFocusState = AudioManager.AUDIOFOCUS_GAIN
        }
        return hasAudioFocus
    }

    fun abandon() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let(audioManager::abandonAudioFocusRequest)
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let(audioManager::abandonAudioFocus)
            }
        }
        hasAudioFocus = false
    }

    fun targetVolume(): Float = SoviaAudioVolumePolicy.calculate(
        userVolume = userVolume(),
        muted = isMuted(),
        ducked = !hasAudioFocus && lastFocusState == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
    )

    fun onMixingStarted() {
        if (released) return
        abandon()
        wasPlayingBeforeAudioFocusLoss = false
        if (lastFocusState == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            restoreUserVolume()
        }
        lastFocusState = AudioManager.AUDIOFOCUS_NONE
    }

    fun release() {
        if (released) return
        released = true
        abandon()
        focusRequest = null
        legacyListener = null
    }

    private fun onFocusChange(change: Int) {
        if (released || isMixing()) return

        when (change) {
            AudioManager.AUDIOFOCUS_GAIN,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> {
                hasAudioFocus = true
                if (wasPlayingBeforeAudioFocusLoss && !isPlaying() && !reentrantGainPending) {
                    reentrantGainPending = true
                    scope.launch {
                        delay(300)
                        if (hasAudioFocus && wasPlayingBeforeAudioFocusLoss && !isPlaying()) {
                            if (!isCasting()) play()
                            wasPlayingBeforeAudioFocusLoss = false
                        }
                        reentrantGainPending = false
                    }
                }
                restoreUserVolume()
                lastFocusState = change
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = isPlaying()
                if (isPlaying()) pause()
                abandon()
                lastFocusState = change
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = isPlaying()
                if (isPlaying()) pause()
                lastFocusState = change
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = isPlaying()
                if (isPlaying()) setVolume(
                    SoviaAudioVolumePolicy.calculate(userVolume(), isMuted(), ducked = true),
                )
                lastFocusState = change
            }

            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                hasAudioFocus = true
                restoreUserVolume()
                lastFocusState = change
            }
        }
    }

    private fun restoreUserVolume() {
        setVolume(SoviaAudioVolumePolicy.calculate(userVolume(), isMuted(), ducked = false))
    }
}

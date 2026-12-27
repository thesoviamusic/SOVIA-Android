package com.sovia.music.playback

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

/** Observes call-related audio state without allowing stale callbacks to affect playback. */
class CallWatcher(
    private val context: Context,
    private val onCallChanged: (inCall: Boolean) -> Unit,
) {
    private data class Registration(
        val stop: () -> Unit,
        val initialInCallState: Boolean? = null,
    )

    private val lock = Any()
    private var cleanup: (() -> Unit)? = null
    private var active = false
    private var inCall = false
    private var generation = 0L

    fun start() {
        val token = synchronized(lock) {
            if (active) return
            active = true
            ++generation
        }

        val registration = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                watchAudioMode(token)
            } else {
                watchPhoneState(token)
            }
        } catch (_: Exception) {
            null
        }

        if (registration == null) {
            synchronized(lock) {
                if (generation == token) {
                    active = false
                    inCall = false
                }
            }
            return
        }

        val accepted = synchronized(lock) {
            if (!active || generation != token) {
                false
            } else {
                cleanup = registration.stop
                true
            }
        }

        if (!accepted) {
            runCatching(registration.stop)
            return
        }

        registration.initialInCallState?.let { report(token, it) }
    }

    fun stop() {
        val stop = synchronized(lock) {
            active = false
            generation++
            inCall = false
            cleanup.also { cleanup = null }
        }
        runCatching { stop?.invoke() }
    }

    private fun report(token: Long, value: Boolean) {
        val changed = synchronized(lock) {
            if (!active || generation != token || value == inCall) {
                false
            } else {
                inCall = value
                true
            }
        }
        if (changed) runCatching { onCallChanged(value) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun watchAudioMode(token: Long): Registration? {
        val manager = context.getSystemService(AudioManager::class.java) ?: return null
        val listener = AudioManager.OnModeChangedListener { mode ->
            report(token, mode != AudioManager.MODE_NORMAL)
        }

        manager.addOnModeChangedListener(ContextCompat.getMainExecutor(context), listener)
        val initialState = try {
            manager.mode != AudioManager.MODE_NORMAL
        } catch (error: Exception) {
            runCatching { manager.removeOnModeChangedListener(listener) }
            throw error
        }
        return Registration(
            stop = { manager.removeOnModeChangedListener(listener) },
            initialInCallState = initialState,
        )
    }

    @Suppress("DEPRECATION")
    private fun watchPhoneState(token: Long): Registration? {
        val manager = context.getSystemService(TelephonyManager::class.java) ?: return null
        val listener = object : PhoneStateListener() {
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                report(token, state != TelephonyManager.CALL_STATE_IDLE)
            }
        }

        try {
            manager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        } catch (error: Exception) {
            runCatching { manager.listen(listener, PhoneStateListener.LISTEN_NONE) }
            throw error
        }

        return Registration(
            stop = { manager.listen(listener, PhoneStateListener.LISTEN_NONE) },
        )
    }
}

package com.mochyy.mochymusic.sovia.ads

import com.google.firebase.auth.FirebaseAuth
import com.mochyy.mochymusic.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Opt-in QA bridge. All counts are in-memory and never leave the device. */
internal object SoviaAdRuntime {
    val enabled: Boolean get() = BuildConfig.DEBUG || BuildConfig.SOVIA_AD_QA
    private val mutable = MutableStateFlow(PlaybackAdPolicy())
    val snapshot = mutable.asStateFlow()
    private var auth: FirebaseAuth? = null
    private var listener: FirebaseAuth.IdTokenListener? = null
    private var uid: String? = null
    private var generation = 0L
    private var running = false

    fun now(): Long = System.currentTimeMillis() / 1000L

    @Synchronized fun start() {
        if (!enabled || running) return
        running = true
        val instance = runCatching { FirebaseAuth.getInstance() }.getOrNull() ?: return
        auth = instance
        val observer = FirebaseAuth.IdTokenListener { refresh(it) }
        listener = observer
        instance.addIdTokenListener(observer)
    }

    @Synchronized private fun refresh(instance: FirebaseAuth) {
        if (!running || auth !== instance) return
        val user = instance.currentUser
        val currentUid = user?.uid
        if (currentUid != uid) {
            mutable.value = PlaybackAdPolicy()
            uid = currentUid
        }
        val request = ++generation
        mutable.value = mutable.value.copy(plan = VerifiedPlan.UNKNOWN, tokenExpiresAt = 0L)
        if (user == null) return
        user.getIdToken(false).addOnCompleteListener { task ->
            synchronized(this@SoviaAdRuntime) {
                if (running && generation == request && auth === instance &&
                    instance.currentUser?.uid == currentUid && task.isSuccessful) {
                    val token = task.result
                    mutable.value = mutable.value.withToken(
                        token?.claims?.get("soviaPremium"), token?.expirationTimestamp ?: 0L, now()
                    )
                }
            }
        }
    }

    @Synchronized fun recordFinished(endedCount: Int, playTimeMs: Long, adCount: Int) {
        if (!running || !enabled) return
        mutable.value = mutable.value.playbackFinished(endedCount, playTimeMs, adCount)
    }

    @Synchronized fun stop() {
        if (!running) return
        running = false
        generation++
        listener?.let { observer -> auth?.removeIdTokenListener(observer) }
        listener = null
        auth = null
        uid = null
        mutable.value = PlaybackAdPolicy()
    }
}

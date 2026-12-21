// ProviderSwitch.kt

package com.sovia.music.playback

import com.mochyy.mochymusic.module.SourceStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/** where a song is playing from right now, for stream info's provider row */
data class PlayingFrom(
    /** a module id, "youtube", or one of [Device] and [Downloads] */
    val providerId: String,
    val name: String,
    /** the module's own words for the stream ("flac 24-bit"), when it said */
    val quality: String? = null,
    /** what the module matched the song to, when it's a module */
    val matchedId: String? = null,
) {
    companion object {
        const val Device = "device"
        const val Downloads = "downloads"
    }
}

/** a provider picked by hand for one song, and (once) the stream it already found */
class ForcedRoute(val providerId: String, @Volatile var freshStream: SourceStream?)

/** what "force change" in stream info is doing */
sealed interface ProviderSwitchState {
    data object Idle : ProviderSwitchState
    data class Working(val providerId: String, val attempt: Int, val of: Int) : ProviderSwitchState
    data class Failed(val providerId: String) : ProviderSwitchState
    data class Done(val providerId: String) : ProviderSwitchState
}

/** moves the playing song to a picked provider: stop, ask up to 20 times in a minute, reload at the same spot or carry on */
// the service's scope is read on every switch: it's replaced when the service comes back after being stopped
class ProviderSwitch(private val scope: () -> CoroutineScope, private val host: Host) {

    interface Host {
        /** the song playing, null when there's nothing to move */
        fun currentMediaId(): String?

        /** stops playback and says whether it was playing, so a failed switch can carry on */
        fun holdPlayback(): Boolean

        fun resumePlayback()

        /** one try at the provider; null when it didn't have the song or didn't answer */
        suspend fun resolve(providerId: String, mediaId: String): ForcedRoute?

        /** the provider answered: remember it for the song and reload it from there */
        fun switchTo(mediaId: String, route: ForcedRoute, play: Boolean)
    }

    private val _state = MutableStateFlow<ProviderSwitchState>(ProviderSwitchState.Idle)
    val state: StateFlow<ProviderSwitchState> = _state.asStateFlow()

    private var job: Job? = null
    private var serial = 0L
    private var heldMediaId: String? = null
    private var resumeAfterHold = false

    fun force(providerId: String) {
        val mediaId = host.currentMediaId() ?: return
        val ticket = ++serial
        job?.cancel()
        job = scope().launch {
            try {
                if (heldMediaId != mediaId) {
                    heldMediaId = mediaId
                    resumeAfterHold = host.holdPlayback()
                }
                val shouldResume = resumeAfterHold
                val route = withTimeoutOrNull(DeadlineMs) {
                    var resolved: ForcedRoute? = null
                    for (attempt in 1..MaxTries) {
                        currentCoroutineContext().ensureActive()
                        if (ticket != serial || host.currentMediaId() != mediaId) break
                        _state.value = ProviderSwitchState.Working(providerId, attempt, MaxTries)
                        resolved = try { host.resolve(providerId, mediaId) }
                        catch (cancel: CancellationException) { throw cancel }
                        catch (error: Exception) {
                            Timber.tag(Tag).w(error, "Provider resolution failed")
                            null
                        }
                        if (resolved != null) break
                        if (attempt < MaxTries) delay((attempt * 400L).coerceAtMost(3000L))
                    }
                    resolved
                }
                currentCoroutineContext().ensureActive()
                if (ticket != serial) return@launch
                if (host.currentMediaId() != mediaId) {
                    _state.value = ProviderSwitchState.Idle
                } else if (route == null) {
                    _state.value = ProviderSwitchState.Failed(providerId)
                    if (shouldResume) host.resumePlayback()
                } else {
                    host.switchTo(mediaId, route, shouldResume)
                    _state.value = ProviderSwitchState.Done(providerId)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                if (ticket == serial) {
                    _state.value = ProviderSwitchState.Failed(providerId)
                    if (host.currentMediaId() == mediaId && resumeAfterHold) {
                        runCatching { host.resumePlayback() }
                    }
                }
                Timber.tag(Tag).w(error, "Provider switch failed")
            } finally {
                if (ticket == serial) {
                    heldMediaId = null
                    resumeAfterHold = false
                }
            }
        }
    }

    /** the sheet closed: a finished or failed switch has said what it had to */
    fun acknowledge() {
        if (_state.value !is ProviderSwitchState.Working) _state.value = ProviderSwitchState.Idle
    }

    companion object {
        private const val Tag = "ProviderSwitch"
        const val MaxTries = 20
        const val DeadlineMs = 60_000L
    }
}

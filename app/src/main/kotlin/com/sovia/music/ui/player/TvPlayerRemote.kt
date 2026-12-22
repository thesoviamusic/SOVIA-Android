package com.sovia.music.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class TvPlayerCommand { Lyrics,ClosePage }

object TvPlayerRemote {
    var controlsShown by mutableStateOf(false)
    // Keep the newest remote input when the collector is temporarily busy.
    private val pending=MutableSharedFlow<TvPlayerCommand>(
        replay=0,extraBufferCapacity=4,onBufferOverflow=BufferOverflow.DROP_OLDEST,
    )
    val commands:SharedFlow<TvPlayerCommand> = pending.asSharedFlow()
    fun send(command:TvPlayerCommand){pending.tryEmit(command)}
}

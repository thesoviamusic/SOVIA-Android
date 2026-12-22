package com.sovia.music.ui.player

import androidx.compose.runtime.Stable
import com.sovia.music.playback.PlayerConnection
import com.sovia.music.ui.player.models.QueueState
import com.sovia.music.ui.player.models.TrackInfo
import com.sovia.music.ui.player.models.TransportState
import kotlinx.coroutines.flow.*

@Stable
class PlayerUiState(connection:PlayerConnection) {
    private val scope=connection.scope
    private val policy=SharingStarted.WhileSubscribed(5_000)
    private fun <T> Flow<T>.observe(initial:T):StateFlow<T> =
        distinctUntilChanged().stateIn(scope,policy,initial)
    val transportState:StateFlow<TransportState> = combine(connection.isEffectivelyPlaying,connection.shuffleModeEnabled,
        connection.repeatMode,connection.canSkipNext,connection.canSkipPrevious
    ){playing,shuffle,repeat,next,previous->
        TransportState(isPlaying=playing,shuffleModeEnabled=shuffle,repeatMode=repeat,canSkipNext=next,canSkipPrevious=previous)
    }.combine(connection.effectivePlaybackState){state,playback->state.copy(playbackState=playback)}.observe(TransportState())
    val trackInfo=combine(connection.mediaMetadata,connection.currentSong){metadata,song->
        TrackInfo(mediaId=metadata?.id.orEmpty(),title=metadata?.title.orEmpty(),
            artist=metadata?.artists?.joinToString{it.name}.orEmpty(),album=metadata?.album?.title.orEmpty(),
            thumbnailUrl=metadata?.thumbnailUrl,liked=metadata!=null&&song!=null&&song.id==metadata.id&&song.song.liked)
    }.observe(TrackInfo())
    val queueState=combine(connection.queueItems,connection.currentWindowIndex,connection.queueTitle){items,index,title->
        QueueState(items=items,currentIndex=index,title=title.orEmpty())
    }.observe(QueueState())
    val progressState=connection.progressState
}

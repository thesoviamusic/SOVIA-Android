package com.sovia.music.car

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.support.v4.media.session.MediaSessionCompat
import androidx.media3.common.util.UnstableApi
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.link.LinkPlayer
import com.mochyy.mochymusic.playback.MusicService
import com.sovia.music.playback.PlayerConnection
import com.sovia.music.playback.queues.Queue
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

@UnstableApi
class CarPlayback(
    private val context:Context,private val database:MusicDatabase,private val scope:CoroutineScope,
) {
    private val state=MutableStateFlow<MusicService?>(null)
    val service:StateFlow<MusicService?> = state.asStateFlow()
    private var connection:ServiceConnection?=null
    private var standIn:PlayerConnection?=null
    private var pending:Job?=null

    fun bind() {
        if(connection!=null) return
        val binding=object:ServiceConnection {
            override fun onServiceConnected(name:ComponentName?,binder:IBinder?) {
                if(connection!==this) return
                val music=binder as? MusicService.MusicBinder ?: return
                dropStandIn()
                standIn=PlayerConnection(context,music,database,scope).also {
                    it.isUiVisible.value=false
                    LinkPlayer.background=it
                }
                state.value=music.service
            }
            override fun onServiceDisconnected(name:ComponentName?) {
                if(connection!==this) return
                state.value=null
                dropStandIn()
            }
            override fun onBindingDied(name:ComponentName?) {
                if(connection===this) { unbind();bind() }
            }
            override fun onNullBinding(name:ComponentName?) {
                if(connection===this) unbind()
            }
        }
        connection=binding
        try {
            if(!context.bindService(Intent(context,MusicService::class.java),binding,Context.BIND_AUTO_CREATE))
                connection=null
        } catch(_:SecurityException){connection=null}
    }
    fun unbind() {
        pending?.cancel();pending=null
        val previous=connection
        connection=null
        state.value=null
        dropStandIn()
        if(previous!=null) runCatching{context.unbindService(previous)}
    }
    fun sessionToken():MediaSessionCompat.Token?=
        state.value?.let{MediaSessionCompat.Token.fromToken(it.platformSessionToken)}

    fun play(queue:Queue) {
        pending?.cancel()
        state.value?.let{it.playQueue(queue);return}
        pending=scope.launch {
            val target=withTimeoutOrNull(15_000L){service.filterNotNull().first()}
            target?.playQueue(queue)
        }
    }
    fun togglePlayPause() {
        val player=state.value?.player ?: return
        if(player.isPlaying) player.pause() else player.play()
    }
    private fun dropStandIn() {
        val old=standIn ?: return
        standIn=null
        LinkPlayer.releaseBackground(old)
        old.dispose()
    }
}

package com.sovia.music.playback.queues

import androidx.media3.common.MediaItem
import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import com.sovia.music.db.entities.AlbumWithSongs
import com.sovia.music.extensions.toMediaItem
import com.mochyy.mochymusic.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LocalAlbumRadio(
    private val albumWithSongs:AlbumWithSongs,private val startIndex:Int=0,
):Queue {
    override val preloadItem:MediaMetadata?=null
    override val continuesAsRadio=true
    private val gate=Mutex()
    private var playlistId:String?=null
    @Volatile private var continuation:String?=null
    @Volatile private var first=true
    private val seen=HashSet<String>()

    override suspend fun getInitialStatus():Queue.Status=withContext(IO) {
        val tracks=albumWithSongs.songs.map{it.toMediaItem()}
        Queue.Status(title=albumWithSongs.album.title,items=tracks,
            mediaItemIndex=if(tracks.isEmpty()) 0 else startIndex.coerceIn(tracks.indices))
    }
    override fun hasNextPage()=first||continuation!=null
    override suspend fun nextPage():List<MediaItem> = withContext(IO) {
        gate.withLock {
            val token=continuation
            if(!first&&(token==null||token in seen)) return@withLock emptyList()
            val id=playlistId ?: YouTube.album(albumWithSongs.album.id).getOrThrow().album.playlistId.also{playlistId=it}
            val response=YouTube.next(WatchEndpoint(playlistId=id),token).getOrThrow()
            if(token!=null) seen.add(token)
            val songs=if(first) response.items.drop(albumWithSongs.songs.size) else response.items
            first=false
            continuation=response.continuation?.takeUnless{it in seen}
            songs.map{it.toMediaItem()}
        }
    }
}

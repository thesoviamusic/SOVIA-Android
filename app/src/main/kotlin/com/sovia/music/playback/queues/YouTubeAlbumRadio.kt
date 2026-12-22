package com.sovia.music.playback.queues

import androidx.media3.common.MediaItem
import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import com.sovia.music.extensions.toMediaItem
import com.mochyy.mochymusic.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class YouTubeAlbumRadio(private var playlistId:String):Queue {
    override val preloadItem:MediaMetadata?=null
    override val continuesAsRadio=true
    private val gate=Mutex()
    private var albumSongCount=0
    @Volatile private var continuation:String?=null
    @Volatile private var first=true
    private val consumed=HashSet<String>()

    override suspend fun getInitialStatus():Queue.Status=withContext(IO) {
        gate.withLock {
            val tracks=YouTube.albumSongs(playlistId).getOrThrow()
            albumSongCount=tracks.size
            Queue.Status(title=tracks.firstOrNull()?.album?.name.orEmpty(),
                items=tracks.map{it.toMediaItem()},mediaItemIndex=0)
        }
    }
    override fun hasNextPage()=first||continuation!=null
    override suspend fun nextPage():List<MediaItem> = withContext(IO) {
        gate.withLock {
            val cursor=continuation
            if(!first&&(cursor==null||cursor in consumed)) return@withLock emptyList()
            val page=YouTube.next(WatchEndpoint(playlistId=playlistId),cursor).getOrThrow()
            cursor?.let{consumed.add(it)}
            val items=if(first) page.items.drop(albumSongCount) else page.items
            first=false
            continuation=page.continuation?.takeUnless{it in consumed}
            items.map{it.toMediaItem()}
        }
    }
}

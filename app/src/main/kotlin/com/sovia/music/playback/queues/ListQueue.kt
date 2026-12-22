package com.sovia.music.playback.queues

import androidx.media3.common.MediaItem
import com.mochyy.mochymusic.models.MediaMetadata

class ListQueue(
    val title:String?=null,items:List<MediaItem>,val startIndex:Int=0,val position:Long=0L,
    val playlistId:String?=null,val disableShuffle:Boolean=false,
):Queue {
    val items=items.toList()
    private val initialIndex get()=if(items.isEmpty()) 0 else startIndex.coerceIn(items.indices)
    override val preloadItem:MediaMetadata?=null
    override val firstSongId:String? get()=items.getOrNull(initialIndex)?.mediaId
    override suspend fun getInitialStatus()=Queue.Status(title,items,initialIndex,position.coerceAtLeast(0))
    override fun hasNextPage()=false
    override suspend fun nextPage():List<MediaItem> = throw UnsupportedOperationException("Fixed queue has no continuation")
}

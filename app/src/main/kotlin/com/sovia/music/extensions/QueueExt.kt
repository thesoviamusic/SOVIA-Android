// QueueExt.kt

package com.sovia.music.extensions

import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.models.PersistQueue
import com.mochyy.mochymusic.models.QueueData
import com.mochyy.mochymusic.models.QueueType
import com.sovia.music.playback.queues.ListQueue
import com.sovia.music.playback.queues.LocalAlbumRadio
import com.sovia.music.playback.queues.Queue
import com.sovia.music.playback.queues.YouTubeAlbumRadio
import com.sovia.music.playback.queues.YouTubeQueue

fun Queue.toPersistQueue(
    title: String?,
    items: List<MediaMetadata>,
    mediaItemIndex: Int,
    position: Long
): PersistQueue {
    return when (this) {
        is ListQueue -> PersistQueue(
            title = title,
            items = items,
            mediaItemIndex = mediaItemIndex,
            position = position,
            queueType = QueueType.LIST
        )
        is YouTubeQueue -> {

            val endpoint = "youtube_queue"
            PersistQueue(
                title = title,
                items = items,
                mediaItemIndex = mediaItemIndex,
                position = position,
                queueType = QueueType.YOUTUBE,
                queueData = QueueData.YouTubeData(endpoint = endpoint)
            )
        }
        is YouTubeAlbumRadio -> {

            PersistQueue(
                title = title,
                items = items,
                mediaItemIndex = mediaItemIndex,
                position = position,
                queueType = QueueType.YOUTUBE_ALBUM_RADIO,
                queueData = QueueData.YouTubeAlbumRadioData(
                    playlistId = "youtube_album_radio"
                )
            )
        }
        is LocalAlbumRadio -> {

            PersistQueue(
                title = title,
                items = items,
                mediaItemIndex = mediaItemIndex,
                position = position,
                queueType = QueueType.LOCAL_ALBUM_RADIO,
                queueData = QueueData.LocalAlbumRadioData(
                    albumId = "local_album_radio",
                    startIndex = 0
                )
            )
        }
        else -> PersistQueue(
            title = title,
            items = items,
            mediaItemIndex = mediaItemIndex,
            position = position,
            queueType = QueueType.LIST
        )
    }
}

fun PersistQueue.toQueue(): Queue {
    val restoredItems = items.map { it.toMediaItem() }
    val restoredIndex = if (restoredItems.isEmpty()) 0 else mediaItemIndex.coerceIn(restoredItems.indices)
    val restoredPosition = position.coerceAtLeast(0L)
    return when (queueType) {
        is QueueType.LIST -> ListQueue(
            title = title,
            items = restoredItems,
            startIndex = restoredIndex,
            position = restoredPosition
        )
        is QueueType.YOUTUBE -> {

            ListQueue(
                title = title,
                items = restoredItems,
                startIndex = restoredIndex,
                position = restoredPosition
            )
        }
        is QueueType.YOUTUBE_ALBUM_RADIO -> {

            ListQueue(
                title = title,
                items = restoredItems,
                startIndex = restoredIndex,
                position = restoredPosition
            )
        }
        is QueueType.LOCAL_ALBUM_RADIO -> {

            ListQueue(
                title = title,
                items = restoredItems,
                startIndex = restoredIndex,
                position = restoredPosition
            )
        }
    }
}

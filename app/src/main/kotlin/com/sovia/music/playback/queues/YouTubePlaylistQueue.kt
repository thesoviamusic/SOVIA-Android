package com.sovia.music.playback.queues

import androidx.media3.common.MediaItem
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.sovia.music.extensions.toMediaItem
import com.mochyy.mochymusic.models.MediaMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class YouTubePlaylistQueue(
    private val playlistId: String,
    private val playlistTitle: String? = null,
    initialSongs: List<SongItem> = emptyList(),
    private val initialContinuation: String? = null,
    private val startIndex: Int = 0,
    override val preloadItem: MediaMetadata? = null,
): Queue {
    private val songs = initialSongs.toList()
    private val gate = Mutex()
    private val visited = HashSet<String>()
    @Volatile private var continuation = initialContinuation
    private var failures = 0

    override suspend fun getInitialStatus(): Queue.Status = withContext(IO) {
        gate.withLock {
            val (title, tracks) = if(songs.isNotEmpty()) {
                playlistTitle to songs
            } else {
                val page = YouTube.playlist(playlistId).getOrThrow()
                continuation = page.songsContinuation
                visited.clear()
                failures = 0
                page.playlist.title to page.songs
            }
            Queue.Status(title=title, items=tracks.map{it.toMediaItem()},
                mediaItemIndex=if(tracks.isEmpty()) 0 else startIndex.coerceIn(tracks.indices))
        }
    }
    override fun hasNextPage(): Boolean = continuation != null

    override suspend fun nextPage(): List<MediaItem> = withContext(IO) {
        gate.withLock {
            val token = continuation ?: return@withLock emptyList()
            if(token in visited) {
                continuation = null
                return@withLock emptyList()
            }
            var error: Exception? = null
            repeat(3) { attempt ->
                try {
                    val page = YouTube.playlistContinuation(token).getOrThrow()
                    visited.add(token)
                    continuation = page.continuation?.takeUnless{it in visited}
                    failures = 0
                    return@withLock page.songs.map{it.toMediaItem()}
                } catch(e: CancellationException) { throw e }
                catch(e: Exception) {
                    error = e
                    if(attempt<2) delay(750L*(attempt+1))
                }
            }
            if(++failures>=3) continuation=null
            throw error ?: IllegalStateException("Playlist continuation failed")
        }
    }
}

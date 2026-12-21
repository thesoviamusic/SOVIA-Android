// CachePlaylistViewModel.kt

package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.cache.SimpleCache
import com.sovia.music.constants.HideExplicitKey
import com.sovia.music.constants.HideVideoSongsKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.Song
import com.sovia.music.di.DownloadCache
import com.sovia.music.di.PlayerCache
import com.sovia.music.extensions.filterExplicit
import com.sovia.music.extensions.filterVideoSongs
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import javax.inject.Inject

@HiltViewModel
class CachePlaylistViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    @PlayerCache private val playerCache: SimpleCache,
    @DownloadCache private val downloadCache: SimpleCache
) : ViewModel() {

    // polls only while the cache playlist screen is visible and off the main thread
    val cachedSongs: StateFlow<List<Song>> = flow {
        while (true) {
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val cachedIds = playerCache.keys.toSet()
            val downloadedIds = downloadCache.keys.toSet()
            val pureCacheIds = cachedIds.subtract(downloadedIds)

            val songs = if (pureCacheIds.isNotEmpty()) {
                database.getSongsByIds(pureCacheIds.toList())
            } else {
                emptyList()
            }

            val completeSongs = songs.filter {
                val contentLength = it.format?.contentLength
                contentLength != null && contentLength > 0L && playerCache.isCached(it.song.id, 0, contentLength)
            }

            if (completeSongs.isNotEmpty()) {
                database.query {
                    completeSongs.forEach {
                        if (it.song.dateDownload == null) {
                            markCacheDateIfMissing(it.song.id, LocalDateTime.now())
                        }
                    }
                }
            }

            emit(
                completeSongs
                    .filter { it.song.dateDownload != null }
                    .sortedByDescending { it.song.dateDownload }
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs),
            )

            delay(3000)
        }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun removeSongFromCache(songId: String) {
        playerCache.removeResource(songId)
    }
}

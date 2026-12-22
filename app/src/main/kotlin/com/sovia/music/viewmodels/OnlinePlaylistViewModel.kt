package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterVideoSongs
import com.sovia.music.constants.HideVideoSongsKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@HiltViewModel
class OnlinePlaylistViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    database: MusicDatabase,
): ViewModel() {
    val playlistId = savedStateHandle.get<String>("playlistId").orEmpty()
    val playlist=MutableStateFlow<PlaylistItem?>(null)
    val playlistSongs=MutableStateFlow<List<SongItem>>(emptyList())
    val relatedItems=MutableStateFlow<List<YTItem>>(emptyList())
    private val loading=MutableStateFlow(true)
    private val failure=MutableStateFlow<String?>(null)
    private val more=MutableStateFlow(false)
    val isLoading=loading.asStateFlow()
    val error=failure.asStateFlow()
    val isLoadingMore=more.asStateFlow()
    val dbPlaylist=database.playlistByBrowseId(playlistId).stateIn(viewModelScope,SharingStarted.Lazily,null)
    var continuation: String?=null
        private set
    private var request: Job?=null
    private var generation=0L
    private val visited=HashSet<String>()

    init { retry() }

    fun retry() {
        val ticket=++generation
        request?.cancel()
        loading.value=true
        failure.value=null
        more.value=false
        continuation=null
        visited.clear()
        request=viewModelScope.launch {
            try {
                require(playlistId.isNotBlank()) { "Missing playlist identifier" }
                val page=withContext(Dispatchers.IO) { YouTube.playlist(playlistId).getOrThrow() }
                if(ticket!=generation) return@launch
                playlist.value=page.playlist
                playlistSongs.value=visible(page.songs)
                relatedItems.value=page.related.orEmpty()
                continuation=page.songsContinuation
                loading.value=false
                drain(ticket,false)
            } catch(e: CancellationException) {
                throw e
            } catch(e: Exception) {
                if(ticket==generation) failure.value=e.message ?: "Failed to load playlist"
                reportException(e)
            } finally {
                if(ticket==generation) loading.value=false
            }
        }
    }

    fun loadMoreSongs() {
        if(loading.value||request?.isActive==true||continuation==null) return
        val ticket=generation
        request=viewModelScope.launch { drain(ticket,true) }
    }

    private suspend fun drain(ticket: Long,manual: Boolean) {
        if(manual) more.value=true
        try {
            while(ticket==generation && currentCoroutineContext().isActive) {
                val token=continuation ?: break
                if(token in visited) {
                    continuation=null
                    break
                }
                val page=withContext(Dispatchers.IO) { YouTube.playlistContinuation(token).getOrThrow() }
                if(ticket!=generation) break
                visited.add(token)
                playlistSongs.value=visible(playlistSongs.value+page.songs)
                continuation=page.continuation?.takeUnless { it in visited }
                if(manual) more.value=false
            }
        } catch(e: CancellationException) {
            throw e
        } catch(e: Exception) {
            reportException(e)
        } finally {
            if(ticket==generation) more.value=false
        }
    }

    private fun visible(items: List<SongItem>): List<SongItem> =
        items.distinctBy { it.id }.filterVideoSongs(context.dataStore.get(HideVideoSongsKey,false))
}

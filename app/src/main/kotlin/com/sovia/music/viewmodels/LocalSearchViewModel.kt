package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sovia.music.constants.HideVideoSongsKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.*
import com.sovia.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

enum class LocalFilter { ALL, SONG, ALBUM, ARTIST, PLAYLIST }

data class LocalSearchResult(
    val query: String,
    val filter: LocalFilter,
    val map: Map<LocalFilter, List<LocalItem>>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LocalSearchViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val database: MusicDatabase,
) : ViewModel() {
    val query = MutableStateFlow("")
    val filter = MutableStateFlow(LocalFilter.ALL)

    private data class Request(val text: String, val category: LocalFilter, val hideVideos: Boolean)

    val result = combine(query, filter, context.dataStore.data.map { it[HideVideoSongsKey] ?: false }) {
        text, category, hide -> Request(text.trim(), category, hide)
    }.distinctUntilChanged().flatMapLatest(::search).stateIn(
        viewModelScope, SharingStarted.Lazily, LocalSearchResult("", LocalFilter.ALL, emptyMap()),
    )

    private fun search(request: Request): Flow<LocalSearchResult> {
        val (text, category, hide) = request
        fun make(groups: Map<LocalFilter,List<LocalItem>>) =
            LocalSearchResult(text, category, groups.filterValues { it.isNotEmpty() })
        if (text.isEmpty()) return flowOf(make(emptyMap()))
        return when (category) {
            LocalFilter.ALL -> combine(
                database.searchSongs(text,PREVIEW_SIZE),
                database.searchAlbums(text,PREVIEW_SIZE),
                database.searchArtists(text,PREVIEW_SIZE),
                database.searchPlaylists(text,PREVIEW_SIZE),
            ) { songs,albums,artists,playlists ->
                make(linkedMapOf(
                    LocalFilter.SONG to songs.filter { !hide || !it.song.isVideo },
                    LocalFilter.ALBUM to albums,
                    LocalFilter.ARTIST to artists,
                    LocalFilter.PLAYLIST to playlists,
                ))
            }
            LocalFilter.SONG -> database.searchSongs(text).map {
                make(mapOf(category to it.filter { song -> !hide || !song.song.isVideo }))
            }
            LocalFilter.ALBUM -> database.searchAlbums(text).map { make(mapOf(category to it)) }
            LocalFilter.ARTIST -> database.searchArtists(text).map { make(mapOf(category to it)) }
            LocalFilter.PLAYLIST -> database.searchPlaylists(text).map { make(mapOf(category to it)) }
        }
    }

    companion object { const val PREVIEW_SIZE = 3 }
}

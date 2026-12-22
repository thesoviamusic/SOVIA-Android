package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.utils.YouTubeUrlParser
import com.sovia.music.constants.HideExplicitKey
import com.sovia.music.constants.HideVideoSongsKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.SearchHistory
import com.sovia.music.utils.OfflineMode
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.ui.screens.library.searchLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchSuggestionViewState(
    val history: List<SearchHistory> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val items: List<YTItem> = emptyList(),
    val isFromLink: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    database: MusicDatabase,
) : ViewModel() {
    val query = MutableStateFlow("")
    private val state = MutableStateFlow(SearchSuggestionViewState())
    val viewState = state.asStateFlow()

    init {
        viewModelScope.launch {
            query.flatMapLatest { input ->
                when {
                    input.isEmpty() -> database.searchHistory().map { SearchSuggestionViewState(history = it) }
                    OfflineMode.isOn -> combine(
                        database.searchHistory(input),
                        database.searchSongs(input,8),
                        database.searchAlbums(input,8),
                        database.searchArtists(input,8),
                        database.searchPlaylists(input,8),
                    ) { history, songs, albums, artists, playlists ->
                        SearchSuggestionViewState(history = history.take(3),
                            items = searchLibrary(input,songs,artists,albums,playlists))
                    }
                    else -> online(database, input)
                }.catch { e ->
                    if (e is CancellationException) throw e
                    emit(SearchSuggestionViewState())
                }
            }.collect { state.value = it }
        }
    }

    private fun online(database: MusicDatabase, input: String): Flow<SearchSuggestionViewState> = flow {
        val link = YouTubeUrlParser.parse(input)
        val direct = if (link == null) null else try {
            when (link) {
                is YouTubeUrlParser.ParsedUrl.Video -> YouTube.queue(listOf(link.id)).getOrThrow().firstOrNull()
                is YouTubeUrlParser.ParsedUrl.Artist -> YouTube.artist(link.id).getOrThrow().artist
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

        val remote = if (link == null) YouTube.searchSuggestions(input).getOrNull() else null
        val explicit = context.dataStore.get(HideExplicitKey,false)
        val videos = context.dataStore.get(HideVideoSongsKey,false)
        val candidates = remote?.recommendedItems.orEmpty()
            .distinctBy { it.id }
            .filter { it.id != direct?.id }
            .filterExplicit(explicit)
            .filterVideoSongs(videos)
        val rows = listOfNotNull(direct) + candidates
        emitAll(database.searchHistory(input).map { matches ->
            val history = matches.take(3)
            val existing = history.mapTo(HashSet()) { it.query }
            val suggestions = remote?.queries.orEmpty().filterNot { it in existing }.distinct()
            SearchSuggestionViewState(history,suggestions,rows,link != null)
        })
    }
}

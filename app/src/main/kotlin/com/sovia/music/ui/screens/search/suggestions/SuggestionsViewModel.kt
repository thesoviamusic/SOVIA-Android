package com.sovia.music.ui.screens.search.suggestions

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.sovia.music.playback.PlayerConnection
import com.sovia.music.playback.queues.YouTubeQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SuggestionsViewModel @Inject constructor() : ViewModel() {
    private val tracks = MutableStateFlow<List<SuggestionTrack>?>(null)
    private val artists = MutableStateFlow<List<SuggestionArtist>?>(null)
    private val albums = MutableStateFlow<List<SuggestionAlbum>?>(null)
    private val videos = MutableStateFlow<List<SuggestionTrack>?>(null)
    private val loading = MutableStateFlow(false)
    private val manual = MutableStateFlow(false)
    val suggestionTracks: StateFlow<List<SuggestionTrack>?> = tracks.asStateFlow()
    val suggestionArtists: StateFlow<List<SuggestionArtist>?> = artists.asStateFlow()
    val suggestionAlbums: StateFlow<List<SuggestionAlbum>?> = albums.asStateFlow()
    val suggestionVideos: StateFlow<List<SuggestionTrack>?> = videos.asStateFlow()
    val isLoading: StateFlow<Boolean> = loading.asStateFlow()
    val isManualLoading: StateFlow<Boolean> = manual.asStateFlow()
    private var request: Job? = null
    private var region: String? = null
    private var generation = 0L

    fun refresh(countryCode: String = "system", force: Boolean = false) {
        val code = (if(countryCode == "system") Locale.getDefault().country else countryCode)
            .lowercase(Locale.ROOT).ifBlank { "us" }
        if (!force && request?.isActive == true && region == code) return
        val ticket = ++generation
        request?.cancel()
        if (region != code || force) {
            tracks.value = null
            artists.value = null
            albums.value = null
            videos.value = null
        }
        region = code
        loading.value = true
        manual.value = force
        request = viewModelScope.launch {
            try {
                supervisorScope {
                    launch {
                        val result = safeChart { AppleMusicScraper.fetchTopSongs(code) }
                        if (generation == ticket && result.isNotEmpty()) {
                            tracks.value = result
                            artists.value = AppleMusicScraper.getTrendingArtists(result)
                        }
                    }
                    launch {
                        val result = safeChart { AppleMusicScraper.fetchTopAlbums(code) }
                        if (generation == ticket && result.isNotEmpty()) albums.value = result
                    }
                    launch {
                        val result = safeChart { AppleMusicScraper.fetchTopVideos(code) }
                        if (generation == ticket && result.isNotEmpty()) videos.value = result
                    }
                }
            } finally {
                if (generation == ticket) {
                    loading.value = false
                    manual.value = false
                }
            }
        }
    }

    private suspend fun <T> safeChart(block: () -> List<T>): List<T> = try {
        withContext(Dispatchers.IO) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("SoviaSuggestions","Unable to load chart",e)
        emptyList()
    }

    fun playTrack(track: SuggestionTrack, playerConnection: PlayerConnection?) = play(track,playerConnection)
    fun playVideo(video: SuggestionTrack, playerConnection: PlayerConnection?) = play(video,playerConnection)

    private fun play(track: SuggestionTrack, player: PlayerConnection?) {
        if (player == null) return
        viewModelScope.launch {
            try {
                val songs = withContext(Dispatchers.IO) {
                    YouTube.search(track.title+" "+track.artist,YouTube.SearchFilter.FILTER_SONG)
                        .getOrThrow().items.filterIsInstance<SongItem>()
                }
                val match = SearchTrackMatching.best(songs,track.title,track.artist,
                    title={it.title}, artists={it.artists.map { a -> a.name }})
                if (match != null) player.playQueue(YouTubeQueue.radio(match.id))
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("SoviaSuggestions","Unable to resolve track",e) }
        }
    }

    fun navigateToArtist(artist: SuggestionArtist, navController: NavController) =
        navigate(navController,artist.name,YouTube.SearchFilter.FILTER_ARTIST) { items ->
            items.filterIsInstance<ArtistItem>().firstOrNull()?.id?.let { "artist/"+it }
        }

    fun navigateToAlbum(album: SuggestionAlbum, navController: NavController) =
        navigate(navController,album.title+" "+album.artist,YouTube.SearchFilter.FILTER_ALBUM) { items ->
            items.filterIsInstance<AlbumItem>().firstOrNull()?.id?.let { "album/"+it }
        }

    private fun navigate(controller: NavController,text: String,filter: YouTube.SearchFilter,
        route: (List<com.music.innertube.models.YTItem>) -> String?) {
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { YouTube.search(text,filter).getOrThrow() }
                route(result.items)?.let { controller.navigate(it) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("SoviaSuggestions","Unable to resolve selection",e) }
        }
    }
}

package com.sovia.music.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.PlaylistItem
import com.music.innertube.pages.BrowseResult
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GenreViewModel @Inject constructor(savedStateHandle: SavedStateHandle) : ViewModel() {
    val result = MutableStateFlow<BrowseResult?>(null)
    val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)

    init {
        val route = savedStateHandle.get<String>("browseId")
        val params = savedStateHandle.get<String>("params").takeUnless { it == "null" }
        viewModelScope.launch {
            if (route.isNullOrBlank()) {
                publishEmpty()
                return@launch
            }
            try {
                val page = YouTube.browse(route, params).getOrThrow()
                result.value = page
                val chosen = LinkedHashMap<String, PlaylistItem>()
                outer@ for (section in page.items) {
                    for (item in section.items) {
                        if (item is PlaylistItem) chosen.putIfAbsent(item.id, item)
                        if (chosen.size == 3) break@outer
                    }
                }
                communityPlaylists.value = coroutineScope {
                    chosen.values.map { playlist ->
                        async(Dispatchers.IO) {
                            try {
                                val detail = YouTube.playlist(playlist.id).getOrThrow()
                                val songs = detail.songs.take(6)
                                if (songs.isEmpty()) null else CommunityPlaylistItem(
                                    playlist.copy(songCountText = detail.playlist.songCountText ?: playlist.songCountText),
                                    songs,
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
                publishEmpty()
            }
        }
    }

    private fun publishEmpty() {
        result.value = BrowseResult(title = null, items = emptyList())
        communityPlaylists.value = emptyList()
    }
}

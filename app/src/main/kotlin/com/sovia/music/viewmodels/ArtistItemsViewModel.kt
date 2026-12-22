package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.sovia.music.constants.HideExplicitKey
import com.sovia.music.constants.HideVideoSongsKey
import com.sovia.music.models.ItemsPage
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject

@HiltViewModel
class ArtistItemsViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val artistId = savedStateHandle.get<String>("artistId")
    private val browseId = savedStateHandle.get<String>("browseId")
    private val params = savedStateHandle.get<String>("params")
    private val gate = Mutex()
    val title = MutableStateFlow("")
    val itemsPage = MutableStateFlow<ItemsPage?>(null)
    val loadFailed = MutableStateFlow(false)

    init { retry() }
    fun retry() = fetch(false)
    fun loadMore() = fetch(true)

    private suspend fun filtered(source: List<YTItem>): List<YTItem> {
        val hidden = context.dataStore.get(HideExplicitKey, false)
        val hideVideos = context.dataStore.get(HideVideoSongsKey, false)
        return source.distinctBy { it.id }.filterExplicit(hidden).filterVideoSongs(hideVideos)
    }

    private fun fetch(append: Boolean) {
        viewModelScope.launch {
            if (!gate.tryLock()) return@launch
            try {
                if (append) {
                    val old = itemsPage.value ?: return@launch
                    val token = old.continuation ?: return@launch
                    val next = YouTube.artistItemsContinuation(token).getOrThrow()
                    itemsPage.value = ItemsPage(
                        items = filtered(old.items + next.items),
                        continuation = next.continuation.takeUnless { it == token },
                    )
                } else {
                    loadFailed.value = false
                    val id = browseId
                    if (id.isNullOrBlank()) {
                        loadFailed.value = true
                        return@launch
                    }
                    val first = YouTube.artistItems(BrowseEndpoint(browseId = id, params = params)).getOrThrow()
                    title.value = first.title
                    itemsPage.value = ItemsPage(items = filtered(first.items), continuation = first.continuation)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!append) loadFailed.value = true
                reportException(e)
            } finally {
                gate.unlock()
            }
        }
    }
}

package com.sovia.music.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.SearchSummaryPage
import com.sovia.music.constants.HideExplicitKey
import com.sovia.music.constants.HideVideoSongsKey
import com.sovia.music.constants.HideYoutubeShortsKey
import com.sovia.music.models.ItemsPage
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnlineSearchViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val query = savedStateHandle.get<String>("query").orEmpty()
    val filter = MutableStateFlow<YouTube.SearchFilter?>(null)
    var summaryPage by mutableStateOf<SearchSummaryPage?>(null)
    val viewStateMap = mutableStateMapOf<String, ItemsPage?>()
    private val pending = HashSet<String>()
    private val consumed = HashMap<String, MutableSet<String>>()

    private data class Visibility(val explicit: Boolean, val videos: Boolean, val shorts: Boolean)
    private fun visibility() = Visibility(
        context.dataStore.get(HideExplicitKey,false),
        context.dataStore.get(HideVideoSongsKey,false),
        context.dataStore.get(HideYoutubeShortsKey,true),
    )

    private fun visible(items: List<YTItem>, v: Visibility): List<YTItem> =
        items.filterExplicit(v.explicit).filterVideoSongs(v.videos).filterYoutubeShorts(v.shorts)
            .distinctBy { it.id }

    init {
        viewModelScope.launch {
            filter.collectLatest { category ->
                try {
                    if (category == null) {
                        if (summaryPage == null) {
                            val response = YouTube.searchSummary(query).getOrThrow()
                            val v = visibility()
                            val filtered = response.filterExplicit(v.explicit).filterVideoSongs(v.videos)
                                .filterYoutubeShorts(v.shorts)
                            summaryPage = filtered.copy(summaries = filtered.summaries.map { shelf ->
                                shelf.copy(items = shelf.items.distinctBy { it.id })
                            })
                        }
                    } else if (viewStateMap[category.value] == null) {
                        val response = YouTube.search(query, category).getOrThrow()
                        viewStateMap[category.value] = ItemsPage(visible(response.items,visibility()),response.continuation)
                        consumed.remove(category.value)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    reportException(e)
                }
            }
        }
    }

    fun loadMore() {
        val key = filter.value?.value ?: return
        viewModelScope.launch {
            if (!pending.add(key)) return@launch
            try {
                val page = viewStateMap[key] ?: return@launch
                val cursor = page.continuation ?: return@launch
                val history = consumed.getOrPut(key) { HashSet() }
                if (cursor in history) {
                    viewStateMap[key] = page.copy(continuation = null)
                    return@launch
                }
                val next = YouTube.searchContinuation(cursor).getOrThrow()
                if (viewStateMap[key] !== page) return@launch
                history.add(cursor)
                viewStateMap[key] = ItemsPage(
                    BrowseCollections.mergeUnique(page.items,visible(next.items,visibility())) { it.id },
                    next.continuation?.takeUnless { it in history },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
            } finally {
                pending.remove(key)
            }
        }
    }
}

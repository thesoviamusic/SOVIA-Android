package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.filterExplicit
import com.music.innertube.pages.ExplorePage
import com.sovia.music.constants.HideExplicitKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExploreViewModel @Inject constructor(
    @ApplicationContext val context: Context,
    val database: MusicDatabase,
) : ViewModel() {
    val explorePage = MutableStateFlow<ExplorePage?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val remote = YouTube.explore().getOrThrow()
                val ranks = ReleaseArtistRanks(database.allArtistsByPlayTime().first().map {
                    it.id to (it.artist.bookmarkedAt != null)
                })
                val hidden = context.dataStore.get(HideExplicitKey, false)
                explorePage.value = remote.copy(newReleaseAlbums = remote.newReleaseAlbums
                    .sortedBy { album -> ranks.rank(album.artists.orEmpty().mapNotNull { it.id }) }
                    .filterExplicit(hidden))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
            }
        }
    }
}

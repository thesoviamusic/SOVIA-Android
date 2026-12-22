package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.filterExplicit
import com.sovia.music.constants.HideExplicitKey
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NewReleaseViewModel @Inject constructor(@ApplicationContext val context:Context,database:MusicDatabase):ViewModel() {
    private val _newReleaseAlbums=MutableStateFlow<List<AlbumItem>>(emptyList())
    val newReleaseAlbums=_newReleaseAlbums.asStateFlow()
    init {
        viewModelScope.launch {
            try {
                val albums=YouTube.newReleaseAlbums().getOrThrow()
                val ranks=ReleaseArtistRanks(database.allArtistsByPlayTime().first().map{it.id to (it.artist.bookmarkedAt!=null)})
                _newReleaseAlbums.value=albums.sortedBy{album->ranks.rank(album.artists.orEmpty().mapNotNull{it.id})}
                    .filterExplicit(context.dataStore.get(HideExplicitKey,false))
            } catch(e:CancellationException){throw e}
            catch(e:Exception){reportException(e)}
        }
    }
}

package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sovia.music.constants.HideVideoSongsKey
import com.sovia.music.constants.MyTopFilter
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TopPlaylistViewModel @Inject constructor(
    @ApplicationContext context: Context,
    database: MusicDatabase,savedStateHandle: SavedStateHandle,
): ViewModel() {
    val top=savedStateHandle.get<String>("top")?.toIntOrNull()?.takeIf { it>0 }?.toString() ?: "50"
    private val count=top.toInt()
    val topPeriod=MutableStateFlow(MyTopFilter.ALL_TIME)
    val topSongs=topPeriod.flatMapLatest { period ->
        combine(database.mostPlayedSongs(period.toTimeMillis(),count),
            context.dataStore.data.map { it[HideVideoSongsKey] ?: false }.distinctUntilChanged()) { songs,hide ->
            if(hide) songs.filterNot { it.song.isVideo } else songs
        }
    }.stateIn(viewModelScope,SharingStarted.Lazily,emptyList())
}

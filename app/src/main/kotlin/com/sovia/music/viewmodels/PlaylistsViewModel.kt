package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sovia.music.constants.AddToPlaylistSortDescendingKey
import com.sovia.music.constants.AddToPlaylistSortTypeKey
import com.sovia.music.constants.PlaylistSortType
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.extensions.toEnum
import com.sovia.music.utils.SyncUtils
import com.sovia.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    @ApplicationContext context: Context,database: MusicDatabase,
    private val syncUtils: SyncUtils,
): ViewModel() {
    private data class Ordering(val type: PlaylistSortType,val descending: Boolean)
    private val syncGate=Mutex()
    private val order=context.dataStore.data.map {
        Ordering(it[AddToPlaylistSortTypeKey].toEnum(PlaylistSortType.CREATE_DATE),
            it[AddToPlaylistSortDescendingKey] ?: true)
    }.distinctUntilChanged()
    val allPlaylists=order.flatMapLatest { database.playlists(it.type,it.descending) }
        .stateIn(viewModelScope,SharingStarted.Lazily,emptyList())

    suspend fun sync() { syncGate.withLock { syncUtils.syncSavedPlaylists() } }
}

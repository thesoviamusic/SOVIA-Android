package com.sovia.music.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.Album
import com.sovia.music.db.entities.Song
import com.sovia.music.importer.ImportSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@HiltViewModel
class LibraryImportedViewModel @Inject constructor(
    database: MusicDatabase,savedStateHandle: SavedStateHandle,
): ViewModel() {
    val source=ImportSource.fromKey(savedStateHandle.get<String>("source"))
    private fun <T> observe(load: (String)->Flow<List<T>>): StateFlow<List<T>> {
        val upstream=source?.key?.let(load) ?: flowOf(emptyList())
        return upstream.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5_000),emptyList())
    }
    val songs: StateFlow<List<Song>> = observe { database.importedSongsByNameAsc(it) }
    val albums: StateFlow<List<Album>> = observe { database.importedAlbums(it) }
}

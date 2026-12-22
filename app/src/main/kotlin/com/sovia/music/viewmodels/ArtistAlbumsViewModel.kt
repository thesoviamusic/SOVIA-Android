package com.sovia.music.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.db.MusicDatabase
import kotlinx.coroutines.flow.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class ArtistAlbumsViewModel @Inject constructor(database:MusicDatabase,savedStateHandle:SavedStateHandle):ViewModel() {
    private val id=savedStateHandle.get<String>("artistId")?.takeIf{it.isNotBlank()}
    val artist=(id?.let{database.artist(it)} ?: flowOf(null)).stateIn(viewModelScope,SharingStarted.Lazily,null)
    val albums=(id?.let{database.artistAlbumsPreview(it)} ?: flowOf(emptyList())).stateIn(viewModelScope,SharingStarted.Lazily,emptyList())
}

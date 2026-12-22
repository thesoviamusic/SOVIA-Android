package com.sovia.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.BrowseResult
import com.sovia.music.constants.HideExplicitKey
import com.sovia.music.constants.HideVideoSongsKey
import com.sovia.music.constants.HideYoutubeShortsKey
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class YouTubeBrowseViewModel @Inject constructor(
    @ApplicationContext val context:Context,savedStateHandle:SavedStateHandle,
):ViewModel() {
    private val id=savedStateHandle.get<String>("browseId").orEmpty()
    private val params=savedStateHandle.get<String>("params")
    val result=MutableStateFlow<BrowseResult?>(null)
    init {
        if(id.isNotBlank()) viewModelScope.launch {
            try {
                val page=YouTube.browse(id,params).getOrThrow()
                val store=context.dataStore
                result.value=page.filterExplicit(store.get(HideExplicitKey,false))
                    .filterVideoSongs(store.get(HideVideoSongsKey,false))
                    .filterYoutubeShorts(store.get(HideYoutubeShortsKey,true))
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) { reportException(e) }
        }
    }
}

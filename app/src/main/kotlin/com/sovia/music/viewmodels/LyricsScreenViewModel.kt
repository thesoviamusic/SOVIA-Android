package com.sovia.music.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.LyricsEntity
import com.sovia.music.lyrics.LyricsHelper
import com.sovia.music.lyrics.LyricsUtils
import com.mochyy.mochymusic.models.MediaMetadata
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@HiltViewModel
class LyricsScreenViewModel @Inject constructor(
    private val lyricsHelper:LyricsHelper,val database:MusicDatabase,
):ViewModel() {
    private val active=ConcurrentHashMap.newKeySet<String>()
    fun ensureLyricsLoaded(mediaMetadata:MediaMetadata) {
        val id=mediaMetadata.id
        if(id.isBlank()||!active.add(id)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val saved=database.lyrics(id).first()
                val stale=saved!=null&&saved.provider in STALE_PROVIDERS&&LyricsUtils.isSyllableSplit(saved.lyrics)
                if(saved!=null&&!stale) return@launch
                val found=lyricsHelper.getLyrics(mediaMetadata)
                if(found.provider==LyricsHelper.NoConnectionProvider) return@launch
                if(database.lyrics(id).first()!=saved) return@launch
                database.query{upsert(LyricsEntity(id=id,lyrics=found.lyrics,provider=found.provider))}
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) { reportException(e) }
            finally { active.remove(id) }
        }
    }
    private companion object { val STALE_PROVIDERS=setOf("YouLyPlus","Paxsenix") }
}

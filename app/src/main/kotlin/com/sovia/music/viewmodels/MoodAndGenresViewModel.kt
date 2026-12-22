package com.sovia.music.viewmodels

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.MoodAndGenres
import com.sovia.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import javax.inject.Inject

private object MoodCoverCache {
    val covers=mutableStateMapOf<String,List<String>>()
    val requested=HashSet<String>()
    val gate=Semaphore(3)
}
fun coverKey(browseId:String,params:String?)="$browseId|${params.orEmpty()}"

@HiltViewModel
class MoodAndGenresViewModel @Inject constructor():ViewModel() {
    val moodAndGenres=MutableStateFlow<List<MoodAndGenres>?>(null)
    val covers=MoodCoverCache.covers
    init {
        viewModelScope.launch {
            try { moodAndGenres.value=withContext(Dispatchers.IO){YouTube.moodAndGenres().getOrThrow()} }
            catch(e:CancellationException){throw e}
            catch(e:Exception){reportException(e)}
        }
    }
    fun requestCovers(browseId:String,params:String?) {
        if(browseId.isBlank()) return
        val key=coverKey(browseId,params)
        viewModelScope.launch {
            if(covers.containsKey(key)||!MoodCoverCache.requested.add(key)) return@launch
            try {
                val urls=MoodCoverCache.gate.withPermit {
                    withContext(Dispatchers.IO) {
                        val page=YouTube.browse(browseId,params).getOrThrow()
                        val unique=LinkedHashSet<String>()
                        loop@ for(section in page.items) for(item in section.items) {
                            item.thumbnail?.takeUnless{it.isBlank()}?.let{unique.add(it)}
                            if(unique.size==2) break@loop
                        }
                        unique.toList()
                    }
                }
                if(urls.isNotEmpty()) {
                    if(covers.size>=256) covers.keys.firstOrNull()?.let{covers.remove(it)}
                    covers[key]=urls
                }
            } catch(e:CancellationException){throw e}
            catch(e:Exception){reportException(e)}
            finally {MoodCoverCache.requested.remove(key)}
        }
    }
}

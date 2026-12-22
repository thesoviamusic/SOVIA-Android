package com.sovia.music.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.ChartsPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject

@HiltViewModel
class ChartsViewModel @Inject constructor() : ViewModel() {
    private val page = MutableStateFlow<ChartsPage?>(null)
    private val busy = MutableStateFlow(false)
    private val failure = MutableStateFlow<String?>(null)
    private val gate = Mutex()
    val chartsPage = page.asStateFlow()
    val isLoading = busy.asStateFlow()
    val error = failure.asStateFlow()

    fun loadCharts() = request(false)
    fun loadMore() = request(true)

    private fun request(append: Boolean) {
        viewModelScope.launch {
            if (!gate.tryLock()) return@launch
            try {
                val previous = page.value
                val continuation = if (append) previous?.continuation ?: return@launch else null
                busy.value = true
                failure.value = null
                val next = if (continuation == null) YouTube.getChartsPage().getOrThrow()
                    else YouTube.getChartsPage(continuation).getOrThrow()
                page.value = if (append && previous != null) previous.copy(
                    sections = previous.sections + next.sections,
                    continuation = next.continuation.takeUnless { it == continuation },
                ) else next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure.value = (if (append) "Failed to load more: " else "Failed to load charts: ") + e.message
            } finally {
                busy.value = false
                gate.unlock()
            }
        }
    }
}

// TvRecapAndBrowse.kt

package com.sovia.music.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.sovia.music.LocalDatabase
import com.sovia.music.R
import com.sovia.music.db.entities.Song
import com.sovia.music.ui.screens.recap.RecapAvailability
import com.sovia.music.ui.screens.recap.RecapRepository
import com.sovia.music.viewmodels.GenreViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.time.LocalDate

// the month's recap on a tv: the top artist's picture, the time spent listening, and the songs played most
@Composable
internal fun TvRecapScreen() {
    val database = LocalDatabase.current
    val actions = LocalTvActions.current
    val loaded by produceState<RecapResult>(RecapResult(false), database) {
        value = RecapResult(false)
        try {
            val ready = RecapRepository.recapFor(database, LocalDate.now()) as? RecapAvailability.Ready
            val songs = withContext(Dispatchers.IO) { ready?.stats?.topSongs.orEmpty().mapNotNull { database.getSongByIdBlocking(it.id) } }
            value = RecapResult(true, ready, songs)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            value = RecapResult(true)
        }
    }
    val stats = loaded.ready?.stats
    val songs = loaded.songs
    val tracks = remember(songs) {
        songs.map { TvTrack(it.id, it.song.title, it.artists.joinToString { a -> a.name }, it.song.thumbnailUrl, it.song.duration, it.tvRef()) }
    }
    TvTrackListPage(
        title = stats?.let { stringResource(R.string.tv_recap_title, it.range.label) }.orEmpty(),
        subtitle = stats?.let { stringResource(R.string.tv_recap_stats, (it.totalMs / 60_000L).toInt(), it.plays) }.orEmpty(),
        coverUrl = stats?.topArtists?.firstOrNull()?.thumbnailUrl,
        tracks = tracks,
        loading = !loaded.finished,
        onPlay = { index, shuffled -> actions.playSongs(songs, index, stats?.range?.label, shuffled) },
    )
}

// a mood or genre from search: its rows of playlists and albums
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TvBrowseScreen(viewModel: GenreViewModel = hiltViewModel()) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalBringIntoViewSpec provides TvColumnPivot) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = TvSpace.Top, bottom = 48.dp)) {
            item(key = "title") {
                Text(
                    result?.title ?: stringResource(R.string.tv_loading),
                    style = TvText.PageTitle,
                    modifier = Modifier.padding(start = TvSpace.Start, bottom = 18.dp),
                )
            }
            itemsIndexed(result?.items.orEmpty(), key = { index, _ -> "browse_$index" }, contentType = { _, _ -> "row" }) { _, section ->
                TvShelf(title = section.title.orEmpty(), items = section.items, modifier = Modifier.padding(bottom = 22.dp))
            }
        }
    }
}

private data class RecapResult(val finished: Boolean, val ready: RecapAvailability.Ready? = null, val songs: List<Song> = emptyList())

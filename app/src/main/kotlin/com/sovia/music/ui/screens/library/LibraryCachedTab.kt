package com.sovia.music.ui.screens.library

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.sovia.music.R
import com.sovia.music.db.entities.Song
import com.sovia.music.extensions.toMediaItem
import com.sovia.music.ui.component.SongSwipeBox
import com.sovia.music.ui.component.librarySwipeAction
import com.sovia.music.ui.component.queueSwipeAction

internal fun LazyListScope.libraryCachedTab(
    data: ShelfTabData,nowPlayingId: ()->String?,isPlaying: ()->Boolean,
    onPlay: (Song)->Unit,onMenu: (Song)->Unit,onManage: ()->Unit,navController: NavController,
) {
    val songs=data.songs.distinctBy { it.id }
    if(songs.isEmpty()) item(key="cached_empty") {
        LibraryEmptyState(text=stringResource(R.string.lib_cached_empty))
    } else libraryShelfCards(data,navController,spaceAbove=0.dp)
    item(key="cached_manage") {
        Spacer(Modifier.height(12.dp))
        LibraryManagePill(text=stringResource(R.string.lib_manage_cache_pill),onClick=onManage)
    }
    if(songs.isNotEmpty()) {
        item(key="cached_songs_header") {
            Spacer(Modifier.height(24.dp))
            LibraryCapsLabel(stringResource(R.string.lib_cached_all_music))
            Spacer(Modifier.height(8.dp))
        }
        items(songs,key={"cached_song_"+it.id},contentType={"cached_song"}) { song ->
            SongSwipeBox(slab=false,library={librarySwipeAction(song.song)},
                queue={queueSwipeAction{song.toMediaItem()}}) {
                val active=nowPlayingId()==song.id
                LibraryListRow(title=song.song.title,subtitle=song.artists.joinToString{it.name}.ifBlank{null},
                    thumbnailUrl=song.song.thumbnailUrl,isActive=active,isPlaying=active&&isPlaying(),
                    songId=song.id,onClick={onPlay(song)},onLongClick={onMenu(song)})
            }
        }
    }
}

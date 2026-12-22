package com.sovia.music.ui.screens.library

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sovia.music.LocalPlayerConnection
import com.sovia.music.R
import com.sovia.music.extensions.toMediaItem
import com.sovia.music.playback.queues.ListQueue
import com.sovia.music.ui.component.*
import com.sovia.music.ui.menu.SongMenu
import com.sovia.music.ui.screens.search.AvatarSize
import com.sovia.music.viewmodels.LibraryImportedViewModel

@Composable
fun LibraryImportedScreen(navController:NavController,modifier:Modifier=Modifier,pureBlack:Boolean=false) {
    val model:LibraryImportedViewModel=hiltViewModel()
    val songs by model.songs.collectAsStateWithLifecycle()
    val player=LocalPlayerConnection.current?:return
    val menu=LocalMenuState.current
    val source=model.source
    val label=source?.label?:stringResource(R.string.lib_imported_unknown_source)
    val queueTitle=stringResource(R.string.lib_imported_queue_title,label)
    val ordered=remember(songs){sortForLibraryIndex(songs){it.song.title}}
    val indices=remember(ordered){ordered.mapIndexed{index,song->song.id to index}.toMap()}
    val sourceIcon:(@Composable ()->Unit)?=if(source!=null){{ImportSourceIcon(source,size=AvatarSize)}}else null
    LibraryEntityListScreen(
        title=source?.label?:stringResource(R.string.library_tab_imported),
        subtitle=pluralStringResource(R.plurals.lib_imported_songs_subtitle,songs.size,songs.size,label),
        searchPlaceholder=stringResource(R.string.lib_imported_search,label),items=songs,
        idOf={it.id},nameOf={it.song.title},subtitleOf={it.artists.joinToString{a->a.name}.ifBlank{null}},
        thumbnailOf={it.song.thumbnailUrl},playingIdOf={it.id},
        onClick={song->
            val start=indices[song.id]
            if(start!=null) player.playQueue(ListQueue(title=queueTitle,items=ordered.map{it.toMediaItem()},startIndex=start))
        },
        onLongClick={song->menu.show{SongMenu(originalSong=song,navController=navController,onDismiss=menu::dismiss)}},
        modifier=modifier,pureBlack=pureBlack,
        rowWrapper={song,row->
            SongSwipeBox(slab=false,library={if(source!=null) removeImportSwipeAction(song.song,source) else librarySwipeAction(song.song)},
                queue={queueSwipeAction{song.toMediaItem()}}){row()}
        },trailing=sourceIcon)
}

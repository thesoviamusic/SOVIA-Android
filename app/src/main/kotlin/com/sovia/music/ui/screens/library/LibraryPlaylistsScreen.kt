package com.sovia.music.ui.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sovia.music.R
import com.sovia.music.importer.ImportSource
import com.sovia.music.ui.component.LocalMenuState
import com.sovia.music.ui.menu.PlaylistMenu
import com.sovia.music.viewmodels.LibraryHomeViewModel
import com.sovia.music.viewmodels.LibraryShelfKind

@Composable
fun LibraryPlaylistsScreen(
    navController: NavController,modifier: Modifier=Modifier,pureBlack: Boolean=false,
    shelf: LibraryShelfKind?=null,source: ImportSource?=null,
) {
    if(shelf==null&&source==null) {
        LibraryPlaylistsPage(navController)
        return
    }
    val model: LibraryHomeViewModel=hiltViewModel()
    val rows by (if(shelf==null)model.playlists else model.shelf(shelf).playlists).collectAsStateWithLifecycle()
    val origins by model.playlistSources.collectAsStateWithLifecycle()
    val displayed=remember(rows,origins,source){rows.filter{source==null||origins[it.id]==source}}
    val menu=LocalMenuState.current
    val scope=rememberCoroutineScope()
    val resources=LocalContext.current.resources
    val description=if(source!=null) stringResource(R.string.lib_playlists_imported_subtitle,source.label)
        else stringResource(when(shelf){
            LibraryShelfKind.Local->R.string.lib_playlists_local_subtitle
            LibraryShelfKind.Cached->R.string.lib_playlists_cached_subtitle
            null->R.string.lib_playlists_all_subtitle
        })
    LibraryEntityListScreen(
        title=stringResource(R.string.lib_playlist),subtitle=description,
        searchPlaceholder=stringResource(R.string.lib_playlists_search),items=displayed,
        idOf={it.id},nameOf={it.playlist.name},
        subtitleOf={resources.getQuantityString(R.plurals.lib_song_count,it.songCount,it.songCount)},
        thumbnailOf={it.thumbnails.firstOrNull()},sharedElementKeyOf={"playlist-"+it.id},
        onClick={navController.navigate("local_playlist/"+it.id)},
        onLongClick={playlist->menu.show{PlaylistMenu(playlist=playlist,coroutineScope=scope,
            onDismiss=menu::dismiss,navController=navController)}},
        modifier=modifier,pureBlack=pureBlack,
    )
}

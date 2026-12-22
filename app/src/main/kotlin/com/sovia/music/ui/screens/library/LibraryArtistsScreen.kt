package com.sovia.music.ui.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sovia.music.R
import com.sovia.music.ui.component.LocalMenuState
import com.sovia.music.ui.menu.ArtistMenu
import com.sovia.music.viewmodels.LibraryHomeViewModel
import com.sovia.music.viewmodels.LibraryShelfKind

@Composable
fun LibraryArtistsScreen(
    navController: NavController,modifier: Modifier=Modifier,pureBlack: Boolean=false,
    shelf: LibraryShelfKind?=null,
) {
    if(shelf==null) {
        LibraryArtistsPage(navController)
        return
    }
    val viewModel: LibraryHomeViewModel=hiltViewModel()
    val rows by viewModel.shelf(shelf).artists.collectAsStateWithLifecycle()
    val menu=LocalMenuState.current
    val scope=rememberCoroutineScope()
    val resources=LocalContext.current.resources
    val subtitle=when(shelf) {
        LibraryShelfKind.Local->R.string.lib_artists_local_subtitle
        LibraryShelfKind.Cached->R.string.lib_artists_cached_subtitle
    }
    val countFormat=when(shelf) {
        LibraryShelfKind.Local->R.string.lib_count_on_device
        LibraryShelfKind.Cached->R.string.lib_count_cached
    }
    LibraryEntityListScreen(
        title=stringResource(R.string.lib_artist),subtitle=stringResource(subtitle),
        searchPlaceholder=stringResource(R.string.lib_artists_search),items=rows,
        idOf={it.id},nameOf={it.artist.name},thumbnailOf={it.artist.thumbnailUrl},
        subtitleOf={artist->
            resources.getString(countFormat,resources.getQuantityString(R.plurals.lib_song_count,artist.songCount,artist.songCount))
        },
        roundThumbnails=true,onClick={navController.navigate("artist/"+it.id)},
        onLongClick={artist->menu.show{ArtistMenu(originalArtist=artist,coroutineScope=scope,onDismiss=menu::dismiss)}},
        modifier=modifier,pureBlack=pureBlack,
    )
}

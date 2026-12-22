package com.sovia.music.ui.screens.artist

import androidx.compose.runtime.*
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sovia.music.ui.utils.resize
import com.sovia.music.utils.ArtistPageCache
import com.sovia.music.viewmodels.ArtistSimilarViewModel

@Composable
fun ArtistSimilarScreen(navController:NavController,viewModel:ArtistSimilarViewModel=hiltViewModel()) {
    val page by viewModel.page.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val loading by viewModel.deepLoading.collectAsStateWithLifecycle()
    val header=ArtistPageCache.header(viewModel.artistId)
    val avatar=page?.artist?.thumbnail?:viewModel.picks?.artistThumbnailUrl
    val image=remember(header?.bannerUrl,avatar){header?.bannerUrl?.takeUnless{it.isBlank()}?:avatar?.resize(544,544)}
    SimilarPage(navController=navController,bandImageUrl=image,smallLine="similar to",
        bigLine=header?.name?:page?.artist?.title?:viewModel.picks?.artistName.orEmpty(),
        groups=groups,deepLoading=loading,artistsTitle="Similar Artist")
}

package com.sovia.music.ui.screens.search

import android.net.Uri
import com.music.innertube.utils.YouTubeUrlParser

fun searchRoute(query: String): String = "search/"+Uri.encode(query)

internal sealed interface SearchDestination {
    data class Video(val id: String): SearchDestination
    data class Artist(val id: String): SearchDestination
    data class Results(val route: String): SearchDestination
}

internal fun searchDestination(text: String): SearchDestination =
    when(val link=YouTubeUrlParser.parse(text)) {
        is YouTubeUrlParser.ParsedUrl.Video -> SearchDestination.Video(link.id)
        is YouTubeUrlParser.ParsedUrl.Artist -> SearchDestination.Artist(link.id)
        null -> SearchDestination.Results(searchRoute(text))
    }

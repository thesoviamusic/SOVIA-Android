package com.sovia.music.extensions

import com.sovia.music.db.entities.Album
import com.sovia.music.db.entities.Playlist
import com.sovia.music.db.entities.Song

fun <T> List<T>.reversed(reversed: Boolean): List<T> =
    if(reversed) asReversed() else this

fun <T> MutableList<T>.move(fromIndex: Int,toIndex: Int): MutableList<T> {
    if(fromIndex !in indices || toIndex !in indices) throw IndexOutOfBoundsException("Invalid move")
    if(fromIndex!=toIndex) add(toIndex,removeAt(fromIndex))
    return this
}

fun <T:Any> List<T>.mergeNearbyElements(
    key: (T)->Any={it},merge: (first:T,second:T)->T={first,_->first},
): List<T> = buildList {
    val source=this@mergeNearbyElements.iterator()
    if(!source.hasNext()) return@buildList
    var pending=source.next()
    while(source.hasNext()) {
        val next=source.next()
        if(key(pending)==key(next)) pending=merge(pending,next)
        else { add(pending);pending=next }
    }
    add(pending)
}

fun List<Song>.filterExplicit(enabled: Boolean=true)=if(enabled) filterNot{it.song.explicit} else this
fun List<Song>.filterVideoSongs(enabled: Boolean=true)=if(enabled) filterNot{it.song.isVideo} else this
fun List<Album>.filterExplicitAlbums(enabled: Boolean=true)=if(enabled) filterNot{it.album.explicit} else this
fun List<Playlist>.filterYoutubeShorts(enabled: Boolean=false)=
    if(enabled) filterNot{it.playlist.browseId?.startsWith("SS")==true} else this

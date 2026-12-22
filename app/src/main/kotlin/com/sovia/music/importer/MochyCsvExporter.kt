package com.sovia.music.importer

import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.PlaylistEntity
import com.sovia.music.db.entities.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

object MochyCsvExporter {
    data class Summary(val likedSongs:Int,val playlists:Int,val playlistSongs:Int)
    suspend fun build(database:MusicDatabase):Pair<String,Summary> = withContext(Dispatchers.IO) {
        val rows=ArrayList<CsvExportRow>()
        val liked=database.likedSongsByCreateDateAsc().first().asReversed()
        for(song in liked){coroutineContext.ensureActive();rows.add(song.row(null))}
        val lists=database.playlistsByNameAsc().first().filter {
            it.playlist.id!=PlaylistEntity.LIKED_PLAYLIST_ID&&it.playlist.id!=PlaylistEntity.DOWNLOADED_PLAYLIST_ID
        }
        val names=HashSet<String>()
        var count=0
        for(entry in lists) {
            coroutineContext.ensureActive()
            val stem=entry.playlist.name.ifBlank{"Untitled playlist"}
            var name=stem
            var suffix=2
            while(!names.add(name)) name="$stem (${suffix++})"
            val songs=database.playlistSongs(entry.playlist.id).first().sortedBy{it.map.position}
            if(songs.isEmpty()) rows.add(CsvExportRow(name,null,null,null,null,null,null))
            else for(item in songs) {
                coroutineContext.ensureActive()
                rows.add(item.song.row(name))
                count++
            }
        }
        writeMochyCsv(rows) to Summary(liked.size,lists.size,count)
    }
    private fun Song.row(name:String?)=CsvExportRow(
        playlistName=name,title=song.title,artist=artists.joinToString(", "){it.name},
        album=album?.title ?: song.albumName,durationMs=song.duration.takeIf{it>0}?.times(1000L),
        videoId=song.id.takeUnless{song.isLocal},
        thumbnailUrl=song.thumbnailUrl?.takeIf{it.startsWith("https://")},
    )
}

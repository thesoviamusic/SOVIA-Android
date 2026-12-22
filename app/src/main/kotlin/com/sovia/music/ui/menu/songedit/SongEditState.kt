package com.sovia.music.ui.menu.songedit

import androidx.compose.runtime.*
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.EditedArtist
import com.sovia.music.lyrics.LyricsHelper
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.models.toMediaMetadata
import com.sovia.music.playback.SongTuning
import com.sovia.music.songedit.CoverPick
import com.sovia.music.songedit.PickedLyrics
import com.sovia.music.songedit.SongEditDraft
import kotlin.math.abs

internal const val OffsetMinMs=-120_000
internal const val OffsetMaxMs=180_000
internal const val SpeedMin=0.25f
internal const val SpeedMax=5f
private fun validSpeed(speed:Float)=if(speed.isFinite()) speed.coerceIn(SpeedMin,SpeedMax) else 1f

@Stable internal class SongEditState(val metadata:MediaMetadata,val currentCover:String?,title:String,artists:List<EditedArtist>,
    album:String,year:Int?,lyricsOffsetMs:Int,speed:Float,eqPresetId:String?) {
    private val startSpeed=validSpeed(speed)
    var title by mutableStateOf(title)
    var cover by mutableStateOf<CoverPick?>(null)
    val artists=mutableStateListOf<EditedArtist>().apply{addAll(artists)}
    var album by mutableStateOf(album)
    var year by mutableStateOf(year?.toString().orEmpty())
    var lyricsOffsetMs by mutableIntStateOf(lyricsOffsetMs.coerceIn(OffsetMinMs,OffsetMaxMs))
    var speed by mutableFloatStateOf(startSpeed)
    var eqPresetId by mutableStateOf(eqPresetId)
    var pickedLyrics by mutableStateOf<PickedLyrics?>(null)
    var lyricsSource by mutableStateOf<LyricsHelper.ProviderCandidate?>(null)
    var busy by mutableStateOf(false)
    val songId:String get()=metadata.id
    fun draft():SongEditDraft {
        val chosen=validSpeed(speed)
        return SongEditDraft(title=title,cover=cover,artists=artists.toList(),album=album,
            year=year.trim().toIntOrNull(),lyricsOffsetMs=lyricsOffsetMs.coerceIn(OffsetMinMs,OffsetMaxMs),
            speed=chosen.takeIf{abs(it-startSpeed)>0.001f},eqPresetId=eqPresetId,customLyrics=pickedLyrics?.text)
    }
    companion object {
        suspend fun load(database:MusicDatabase,tuning:SongTuning,songId:String):SongEditState? {
            if(songId.isBlank()) return null
            val song=database.getSongById(songId)?:return null
            val row=song.song
            return SongEditState(song.toMediaMetadata(),row.thumbnailUrl,row.title,
                song.artists.map{EditedArtist(it.id,it.name,it.thumbnailUrl)},row.albumName?:song.album?.title.orEmpty(),
                row.year,row.lyricsOffset,tuning.of(songId)?.speed?:1f,tuning.eqPresetOf(songId))
        }
    }
}

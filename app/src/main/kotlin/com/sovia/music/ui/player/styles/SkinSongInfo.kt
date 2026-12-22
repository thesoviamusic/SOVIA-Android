package com.sovia.music.ui.player.styles

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.sovia.music.LocalDatabase
import com.sovia.music.LocalPlayerConnection
import com.sovia.music.modules.skin.SkinSongInfoField
import com.sovia.music.ui.player.info.*
import java.util.Locale

@Stable internal class SkinSongInfo {
    var about:SongAbout? by mutableStateOf(null)
    val hasAbout:Boolean get()=description(about)!=null
    fun fill(text:String):String {
        val facts=about
        return SkinSongInfoField.replace(text){match->
            when(match.groupValues[1].lowercase(Locale.ROOT)) {
                "about"->description(facts)
                "genre","genres"->facts?.genre
                "released"->facts?.released
                "year"->facts?.released?.let{year.find(it)?.value}
                "writers"->facts?.writtenBy
                "producers"->facts?.producedBy
                "label"->facts?.label
                else->null
            }.orEmpty()
        }
    }
    private fun description(facts:SongAbout?):String? {
        if(facts==null) return null
        for(source in order) {
            val text=textFor(facts,source)?.trim()
            if(!text.isNullOrEmpty()) return text
        }
        return null
    }
    companion object {
        private val order=listOf(AboutSource.Modules,AboutSource.Genius,AboutSource.Wikipedia,AboutSource.Musixmatch,AboutSource.YouTube)
        private val year=Regex("\\b(1[89]|20)\\d{2}\\b")
    }
}
@Composable
internal fun rememberSkinSongInfo(needed:Boolean,preview:Boolean):SkinSongInfo? {
    if(!needed||preview) return null
    val connection=LocalPlayerConnection.current?:return null
    val database=LocalDatabase.current
    val app=LocalContext.current.applicationContext
    val song by connection.mediaMetadata.collectAsState()
    val current=song
    val info=remember(current?.id,connection){SkinSongInfo()}
    LaunchedEffect(info,database,app) {
        if(current!=null) SongAboutLoader.load(current,database,app).collect{info.about=it}
    }
    return info
}

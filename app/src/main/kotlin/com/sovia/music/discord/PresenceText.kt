package com.sovia.music.discord

object PresenceText {
    const val AppName="SOVIA"
    val Placeholders=listOf(
        "{name}" to "Song name","{artist}" to "Artist name","{album}" to "Album",
        "{app}" to AppName,"{quality}" to "Format and bitrate, like OPUS · 160 kbps",
        "{apple}" to "The Apple logo (only Apple devices can show it)",
    )
    private val placeholder=Regex("\\{(name|artist|album|app|quality|apple)\\}")
    private val whitespace=Regex("\\s+")
    private const val blank="⠀"

    fun fill(template:String,track:NowPlaying):String = placeholder.replace(template) {
        when(it.groupValues[1]) {
            "name"->track.title
            "artist"->track.artist
            "album"->track.album.orEmpty()
            "app"->AppName
            "quality"->track.quality.orEmpty()
            "apple"->""
            else->it.value
        }
    }
    fun line(template:String,track:NowPlaying,maxLength:Int=128):String? {
        if(maxLength<2) return null
        val value=whitespace.replace(fill(template,track).trim()," ")
        if(value.isEmpty()) return null
        if(value.length==1) return value+blank
        if(value.length<=maxLength) return value
        var end=maxLength-1
        if(end>0&&Character.isHighSurrogate(value[end-1])) end--
        return value.substring(0,end).trimEnd()+"…"
    }
}

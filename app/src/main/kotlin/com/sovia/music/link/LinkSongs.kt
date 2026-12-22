package com.sovia.music.link

import com.mochyy.mochymusic.models.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject

/** Wire metadata only; no local file paths or credentials are serialized. */
internal object LinkSongs {
    fun toJson(song:MediaMetadata):JSONObject {
        val artists=JSONArray()
        for(artist in song.artists) {
            artists.put(JSONObject().put("id",artist.id).put("name",artist.name))
        }
        return JSONObject().apply {
            put("id",song.id)
            put("title",song.title)
            put("duration",song.duration)
            put("thumbnailUrl",song.thumbnailUrl)
            put("explicit",song.explicit)
            put("artists",artists)
            song.album?.let{put("album",JSONObject().put("id",it.id).put("title",it.title))}
        }
    }

    private fun JSONObject.optionalText(key:String):String? =
        optString(key).takeUnless{it.isBlank()||it=="null"}

    fun fromJson(json:JSONObject):MediaMetadata? {
        val id=json.optionalText("id")?:return null
        val credits=buildList {
            val rows=json.optJSONArray("artists")?:return@buildList
            for(index in 0 until rows.length()) {
                val artist=rows.optJSONObject(index)?:continue
                add(MediaMetadata.Artist(id=artist.optionalText("id"),name=artist.optString("name")))
            }
        }
        val album=json.optJSONObject("album")?.let {
            MediaMetadata.Album(it.optString("id"),it.optString("title"))
        }
        return MediaMetadata(id=id,title=json.optString("title"),artists=credits,
            duration=json.optInt("duration",-1).coerceAtLeast(-1),
            thumbnailUrl=json.optionalText("thumbnailUrl"),album=album,explicit=json.optBoolean("explicit"))
    }

    fun listToJson(songs:List<MediaMetadata>):JSONArray=JSONArray().apply {
        for(song in songs) put(toJson(song))
    }
    fun listFromJson(array:JSONArray?):List<MediaMetadata> = buildList {
        if(array==null) return@buildList
        for(index in 0 until array.length()) {
            val row=array.optJSONObject(index)?:continue
            fromJson(row)?.let{add(it)}
        }
    }
}

package com.sovia.music.ui.screens.search.suggestions

import android.util.Log
import com.sovia.music.utils.AppProxy
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Reads public chart metadata only; never requests audio streams or user credentials. */
object AppleMusicScraper {
    private val client by lazy {
        OkHttpClient.Builder().dispatcher(AppProxy.dispatcher).connectionPool(AppProxy.connectionPool)
            .connectTimeout(15,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS)
            .callTimeout(25,TimeUnit.SECONDS).build()
    }
    private val countryPattern = Regex("[a-z]{2}")
    private val dimensions = Regex("\\d+x\\d+")
    private const val maxBodyBytes = 2L * 1024 * 1024

    private data class Entry(
        val rank: Int,val id: String,val title: String,val artist: String,
        val artwork: String?,val url: String?,
    )

    private fun fetch(country: String, endpoint: String, limit: Int, resolution: String): List<Entry> {
        val code = country.lowercase(Locale.ROOT)
        if (!countryPattern.matches(code)) return emptyList()
        val url = "https://rss.applemarketingtools.com/api/v2/$code/music/most-played/$limit/$endpoint.json"
        return try {
            val request = Request.Builder().url(url).header("Accept","application/json")
                .header("User-Agent","SOVIA/4.0").build()
            client.newCall(request).execute().use { response ->
                val body = response.body ?: return emptyList()
                if (!response.isSuccessful || body.contentLength() > maxBodyBytes) return emptyList()
                val source = body.source()
                if (source.request(maxBodyBytes + 1)) return emptyList()
                val results = JSONObject(source.readUtf8()).optJSONObject("feed")?.optJSONArray("results")
                    ?: return emptyList()
                buildList {
                    for (i in 0 until minOf(results.length(),limit)) {
                        val item = results.optJSONObject(i) ?: continue
                        val title = item.optString("name").trim()
                        val artist = item.optString("artistName").trim()
                        if (title.isEmpty() || artist.isEmpty()) continue
                        add(Entry(i+1,item.optString("id"),title,artist,
                            item.optString("artworkUrl100").takeIf { it.startsWith("https://") }?.replace(dimensions,resolution),
                            item.optString("url").takeIf { it.startsWith("https://") }))
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("SoviaChartMetadata","Chart request failed for $code/$endpoint",e)
            emptyList()
        }
    }

    fun fetchTopSongs(countryCode: String = "us"): List<SuggestionTrack> =
        fetch(countryCode,"songs",100,"1400x1400").map { SuggestionTrack(it.rank,it.title,it.artist,it.artwork,it.url) }

    fun fetchTopAlbums(countryCode: String = "us"): List<SuggestionAlbum> =
        fetch(countryCode,"albums",20,"1400x1400").map { SuggestionAlbum(it.rank,it.title,it.artist,it.artwork,it.url) }

    fun fetchTopVideos(countryCode: String = "us"): List<SuggestionTrack> =
        fetch(countryCode,"music-videos",20,"1920x1080")
            .distinctBy { it.id.ifBlank { it.title + "\u0000" + it.artist } }
            .map { SuggestionTrack(it.rank,it.title,it.artist,it.artwork,it.url) }

    fun getTrendingArtists(tracks: List<SuggestionTrack>): List<SuggestionArtist> {
        val count = LinkedHashMap<String,Int>()
        val image = HashMap<String,String?>()
        for (track in tracks) {
            val name = track.artist.split(",","&","feat.","ft.").first().trim()
            if (name.isEmpty()) continue
            count[name] = (count[name] ?: 0) + 1
            if (image[name] == null) image[name] = track.thumbnailUrl?.replace("1920x1080","500x500")
        }
        return count.entries.sortedByDescending { it.value }.take(15).mapIndexed { index,entry ->
            SuggestionArtist(index+1,entry.key,image[entry.key])
        }
    }
}

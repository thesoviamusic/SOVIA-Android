package com.sovia.music.ui.screens.recap

import android.content.Context
import androidx.compose.runtime.Immutable
import com.sovia.music.utils.ArtistGenres

@Immutable
data class GenreShare(val name:String,val fraction:Float,val playTimeMs:Long)

internal object RecapGenres {
    suspend fun shares(context:Context,artists:List<RecapArtist>):List<GenreShare>? {
        val eligible=artists.filter{it.name.isNotBlank()&&it.playTimeMs>0}
        if(eligible.isEmpty()) return null
        val known=ArtistGenres.lookUp(context,eligible.map{it.name}.distinct())
        val totals=LinkedHashMap<String,Long>()
        for(artist in eligible) {
            val genre=known[ArtistGenres.keyOf(artist.name)]?.takeUnless{it.isBlank()} ?: continue
            val prior=totals[genre]?:0L
            val amount=artist.playTimeMs
            totals[genre]=if(amount>Long.MAX_VALUE-prior) Long.MAX_VALUE else prior+amount
        }
        val total=totals.values.sumOf{it.toDouble()}
        if(total<=0) return null
        return totals.entries.sortedByDescending{it.value}.take(10).map {
            GenreShare(it.key,(it.value/total).toFloat(),it.value)
        }
    }
}

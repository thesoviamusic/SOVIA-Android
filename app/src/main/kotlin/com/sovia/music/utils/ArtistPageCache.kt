package com.sovia.music.utils

import com.sovia.music.models.ArtistGroup
import com.music.innertube.pages.ArtistPage

data class ArtistHeader(val id:String,val name:String,val avatarUrl:String?,val bannerUrl:String?,
    val motionUrl:String?,val logoUrl:String?,val logoAspect:Float?)
data class ArtistBannerLook(val hasStill:Boolean,val hasMotion:Boolean)

object ArtistPageCache {
    private data class Entry(var page:ArtistPage?=null,var header:ArtistHeader?=null,
        var picks:ArtistGroup?=null,var look:ArtistBannerLook?=null)
    private val records=object:LinkedHashMap<String,Entry>(64,0.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,Entry>?)=size>64
    }
    private fun record(id:String)=records.getOrPut(id){Entry()}
    @Synchronized fun page(artistId:String):ArtistPage?=records[artistId]?.page
    @Synchronized fun header(artistId:String):ArtistHeader?=records[artistId]?.header
    @Synchronized fun bannerLook(artistId:String):ArtistBannerLook?=records[artistId]?.look
    @Synchronized fun picks(artistId:String):ArtistGroup?=records[artistId]?.picks
    @Synchronized fun putBannerLook(artistId:String,look:ArtistBannerLook){record(artistId).look=look}
    @Synchronized fun putPage(artistId:String,page:ArtistPage){record(artistId).page=page}
    @Synchronized fun putHeader(header:ArtistHeader){record(header.id).header=header}
    @Synchronized fun putPicks(artistId:String,group:ArtistGroup){record(artistId).picks=group}
    @Synchronized fun clear(){records.clear()}
}

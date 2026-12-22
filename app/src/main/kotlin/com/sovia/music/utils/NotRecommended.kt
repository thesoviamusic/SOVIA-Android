package com.sovia.music.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object NotRecommended {
    const val PREFS_NAME="not_recommended"
    private const val KEY_SONGS="songs"
    private var prefs:SharedPreferences?=null
    @Volatile private var snapshot:Set<String>?=null

    @Synchronized
    fun init(context:Context) {
        if(prefs==null) {
            prefs=context.applicationContext.getSharedPreferences(PREFS_NAME,Context.MODE_PRIVATE)
            val previous=snapshot.orEmpty()
            val loaded=prefs?.getStringSet(KEY_SONGS,null).orEmpty().toSet()
            snapshot=loaded+previous
            if(previous.isNotEmpty()) prefs?.edit{putStringSet(KEY_SONGS,snapshot)}
        }
    }
    val songs:Set<String> get()=snapshot ?: synchronized(this) {
        snapshot ?: prefs?.getStringSet(KEY_SONGS,null).orEmpty().toSet().also{snapshot=it}
    }
    operator fun contains(songId:String)=songId in songs
    @Synchronized fun add(songId:String) { if(songId.isNotBlank()&&songId !in songs) persist(songs+songId) }
    @Synchronized fun remove(songId:String) { if(songId in songs) persist(songs-songId) }
    private fun persist(next:Set<String>) {
        snapshot=next
        prefs?.edit{putStringSet(KEY_SONGS,next)}
    }
}

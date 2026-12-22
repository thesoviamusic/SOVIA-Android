package com.sovia.music.ui.utils

import java.util.concurrent.atomic.AtomicLong

object KeyUtils {
    private val counter=AtomicLong()
    private fun key(baseId:String,prefix:String,qualifier:String?):String=buildString {
        if(prefix.isNotEmpty()){append(prefix);append('_')}
        append(baseId)
        if(qualifier!=null){append('_');append(qualifier)}
        append('_');append(counter.incrementAndGet())
    }
    fun generateUniqueKey(baseId:String,prefix:String="")=key(baseId,prefix,null)
    fun generateIndexedKey(baseId:String,index:Int,prefix:String="")=key(baseId,prefix,index.toString())
    fun generateTimestampKey(baseId:String,prefix:String="")=key(baseId,prefix,System.currentTimeMillis().toString())
}

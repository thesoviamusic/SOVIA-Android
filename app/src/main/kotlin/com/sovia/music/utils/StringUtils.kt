package com.sovia.music.utils

import java.security.MessageDigest

fun makeTimeString(duration: Long?): String {
    if(duration==null || duration<0) return ""
    val seconds=duration/1000
    val days=seconds/86400
    val hours=seconds/3600%24
    val minutes=seconds/60%60
    val tail=seconds%60
    return buildString {
        fun field(value:Long,padded:Boolean) {
            if(isNotEmpty()) append(':')
            if(padded && value<10) append('0')
            append(value)
        }
        if(days>0) field(days,false)
        if(days>0 || hours>0) field(hours,days>0)
        field(minutes,isNotEmpty())
        field(tail,true)
    }
}

fun md5(str: String): String {
    val bytes=MessageDigest.getInstance("MD5").digest(str.toByteArray(Charsets.UTF_8))
    val alphabet="0123456789abcdef"
    return buildString(32) {
        for(b in bytes) { val v=b.toInt() and 255;append(alphabet[v ushr 4]);append(alphabet[v and 15]) }
    }
}

fun joinByBullet(vararg str: String?) = str.filterNotNull().filter { it.isNotEmpty() }.joinToString(" • ")

fun youtubeIdOrNull(id: String?): String? = id?.takeIf { value ->
    value.length==11 && value.all { it in 'a'..'z'||it in 'A'..'Z'||it in '0'..'9'||it=='-'||it=='_' }
}

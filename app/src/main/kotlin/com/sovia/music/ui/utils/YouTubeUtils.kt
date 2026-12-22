package com.sovia.music.ui.utils

import java.net.URI
import java.util.Locale

private val videoQuality=Regex("(default|mqdefault|hqdefault|sddefault|maxresdefault)\\.jpg$")
private val googleHost=Regex("lh\\d+\\.googleusercontent\\.com")

fun String.resize(width: Int?=null,height: Int?=null): String {
    if(width==null && height==null) return this
    if(width!=null&&width<=0 || height!=null&&height<=0) return this
    val parsed=try { URI(this) } catch(_:Exception) { return this }
    val host=parsed.host?.lowercase(Locale.ROOT) ?: return this
    if(parsed.scheme!="https"&&parsed.scheme!="http") return this
    if(host=="i.ytimg.com") {
        val original=parsed.rawPath ?: return this
        val quality=if((width?:0)>=1200) "maxresdefault.jpg" else "hqdefault.jpg"
        val changed=videoQuality.replace(original,quality)
        if(changed==original) return this
        val start=indexOf(original,indexOf("://")+3)
        return if(start<0) this else replaceRange(start,start+original.length,changed)
    }
    if(host=="yt3.ggpht.com") return substringBefore('=')+"=s"+(width?:height)
    if(host.endsWith(".googleusercontent.com")&&(contains("=w")||googleHost.matches(host))) {
        return substringBefore('=')+"=w"+(width?:0)+"-h"+(height?:width?:0)+"-p-l90-rj"
    }
    return this
}

package com.sovia.music.car

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import java.util.concurrent.CopyOnWriteArraySet

@UnstableApi
class CarLyricsPlayer(player:Player):ForwardingPlayer(player) {
    class Overlay(val mediaId:String,val title:String,val line:String,val lineAsTitle:Boolean=false)
    private val listeners=CopyOnWriteArraySet<Player.Listener>()
    @Volatile private var overlay:Overlay?=null

    fun show(next:Overlay?) {
        val old=overlay
        if(old==null&&next==null) return
        if(old!=null&&next!=null&&old.mediaId==next.mediaId&&old.title==next.title&&
            old.line==next.line&&old.lineAsTitle==next.lineAsTitle) return
        overlay=next
        val updated=mediaMetadata
        for(listener in listeners) listener.onMediaMetadataChanged(updated)
    }
    override fun addListener(listener:Player.Listener) {
        if(listeners.add(listener)) {
            try {super.addListener(listener)} catch(e:Exception){listeners.remove(listener);throw e}
        }
    }
    override fun removeListener(listener:Player.Listener) {
        super.removeListener(listener)
        listeners.remove(listener)
    }
    override fun getMediaMetadata():MediaMetadata {
        val original=super.getMediaMetadata()
        val current=overlay ?: return original
        if(currentMediaItem?.mediaId!=current.mediaId) return original
        val title=if(current.lineAsTitle) current.line else current.title
        val subtitle=if(current.lineAsTitle) current.title else current.line
        return original.buildUpon().setTitle(title).setDisplayTitle(title)
            .setArtist(subtitle).setSubtitle(subtitle).build()
    }
}

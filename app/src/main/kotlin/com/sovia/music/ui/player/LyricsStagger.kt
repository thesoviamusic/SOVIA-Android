package com.sovia.music.ui.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.exp

@Stable internal class LyricsStagger(rowCount:Int) {
    private val lags=FloatArray(rowCount.coerceAtLeast(0))
    private val speeds=FloatArray(lags.size)
    private val active=LinkedHashSet<Int>()
    private val revision=mutableIntStateOf(0)
    private val moving=mutableStateOf(false)
    var anchorRow=-1
    fun lagOf(row:Int):Float {revision.intValue;return lags.getOrElse(row){0f}}
    fun observe(){revision.intValue}
    fun holdBack(row:Int,px:Float) {
        if(row !in lags.indices||!px.isFinite()||px==0f) return
        lags[row]=(lags[row]+px).takeIf{it.isFinite()}?:0f
        active.add(row);revision.intValue++;moving.value=true
    }
    suspend fun run() {
        while(true) {
            snapshotFlow{moving.value}.first{it}
            var previous:Long?=null
            while(active.isNotEmpty()) {
                withFrameNanos{now->
                    val dt=previous?.let{((now-it)/1_000_000_000f).coerceIn(0f,0.064f)}?:0.016f
                    previous=now
                    val iterator=active.iterator()
                    while(iterator.hasNext()) {
                        val row=iterator.next()
                        val distance=(row.toLong()-anchorRow).coerceIn(1L,9L).toFloat()
                        val omega=1000f/(55f*distance)
                        val e=exp(-omega*dt)
                        val v=speeds[row]
                        val tmp=(v+omega*lags[row])*dt
                        val lag=(lags[row]+tmp)*e
                        val speed=(v-omega*tmp)*e
                        if(!lag.isFinite()||!speed.isFinite()||abs(lag)<0.3f&&abs(speed)<4f) {
                            lags[row]=0f;speeds[row]=0f;iterator.remove()
                        } else {lags[row]=lag;speeds[row]=speed}
                    }
                    revision.intValue++
                }
            }
            moving.value=false
        }
    }
}

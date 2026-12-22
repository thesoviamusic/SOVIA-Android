package com.sovia.music.ui.utils

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

private class CappedFrameClock(private val real:MonotonicFrameClock):MonotonicFrameClock {
    private val lock=Any()
    private var last:Long?=null
    private var virtual=0L
    override suspend fun <R> withFrameNanos(onFrame:(Long)->R):R = real.withFrameNanos{now->
        val time=synchronized(lock) {
            val before=last
            if(before==null) virtual=now
            else if(now>before) {
                val advance=(now-before).coerceIn(0L,25_000_000L)
                virtual=if(virtual>Long.MAX_VALUE-advance) Long.MAX_VALUE else virtual+advance
            }
            if(before==null||now>=before) last=now
            virtual
        }
        onFrame(time)
    }
}
suspend fun <T> smoothFrames(block:suspend CoroutineScope.()->T):T {
    val clock=coroutineContext[MonotonicFrameClock] ?: return coroutineScope(block)
    return if(clock is CappedFrameClock) coroutineScope(block) else withContext(CappedFrameClock(clock),block)
}

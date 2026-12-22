package com.sovia.music.utils

import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.request.ErrorResult
import coil3.request.ImageResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import timber.log.Timber
import java.io.IOException

object ImageRetry:Interceptor {
    override suspend fun intercept(chain:Interceptor.Chain):ImageResult {
        var result=chain.proceed()
        val url=chain.request.data.toString()
        if(!url.startsWith("https://",true)&&!url.startsWith("http://",true)) return result
        var attempts=0
        while(attempts<2) {
            val failure=(result as? ErrorResult)?.throwable ?: return result
            if(failure is CancellationException) throw failure
            val retry=when(failure) {
                is HttpException->failure.response.code.let{it==408||it==429||it in 500..599}
                is IOException->true
                else->false
            }
            if(!retry) return result
            delay(if(attempts==0) 1000L else 3000L)
            attempts++
            result=chain.proceed()
        }
        (result as? ErrorResult)?.let { Timber.tag("Covers").w(it.throwable,"Cover request exhausted retries") }
        return result
    }
}

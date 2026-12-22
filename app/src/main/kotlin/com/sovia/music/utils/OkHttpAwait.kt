package com.sovia.music.utils

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

suspend fun Call.await():Response=suspendCancellableCoroutine { continuation->
    continuation.invokeOnCancellation{cancel()}
    if(!continuation.isActive) return@suspendCancellableCoroutine
    val handler=object:Callback {
        override fun onFailure(call:Call,e:IOException) {
            if(continuation.isActive) continuation.resumeWithException(e)
        }
        override fun onResponse(call:Call,response:Response) {
            continuation.resume(response){_,unused,_->unused.close()}
        }
    }
    try { enqueue(handler) } catch(e:IllegalStateException) {
        if(continuation.isActive) continuation.resumeWithException(e)
    }
}

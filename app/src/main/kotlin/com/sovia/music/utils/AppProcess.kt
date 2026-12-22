package com.sovia.music.utils

import android.app.Application
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.io.File

internal fun isMainProcess(context:Context):Boolean {
    val name=if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.P) Application.getProcessName()
        else runCatching {
            File("/proc/self/cmdline").inputStream().use { stream->
                val bytes=ByteArray(4096)
                val length=stream.read(bytes).coerceAtLeast(0)
                String(bytes,0,length,Charsets.UTF_8).substringBefore('\u0000').trim()
            }
        }.getOrNull()
    val resolved=name?.takeIf{it.isNotEmpty()} ?: runCatching {
        val manager=context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        manager?.runningAppProcesses?.firstOrNull{it.pid==Process.myPid()}?.processName
    }.getOrNull()
    return resolved.isNullOrEmpty()||resolved==context.packageName
}

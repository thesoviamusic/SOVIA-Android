package com.sovia.music.utils

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class PlaybackLogLevel { INFO, WARNING, ERROR, DEBUG, BOT }
data class PlaybackLogEntry(val timestamp:String,val level:PlaybackLogLevel,val message:String,val details:String?=null)

object PlaybackLogManager {
    private val formatter=DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val lock=Any()
    private val entries=ArrayDeque<PlaybackLogEntry>(500)
    private val state=MutableStateFlow<List<PlaybackLogEntry>>(emptyList())
    val logs:StateFlow<List<PlaybackLogEntry>> = state.asStateFlow()

    fun log(level:PlaybackLogLevel,message:String,details:String?=null) {
        synchronized(lock) {
            while(entries.size>=500) entries.removeFirst()
            entries.addLast(PlaybackLogEntry(LocalDateTime.now().format(formatter),level,message,details))
            state.value=entries.toList()
        }
    }
    fun trimMemory()=synchronized(lock) {
        if(entries.size>80) {
            while(entries.size>80) entries.removeFirst()
            state.value=entries.toList()
        }
    }
    fun clearLogs()=synchronized(lock) { entries.clear();state.value=emptyList() }
}

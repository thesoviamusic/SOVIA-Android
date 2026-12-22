package com.sovia.music.models

import androidx.compose.runtime.Immutable

enum class TransferState { Waiting, Running, Done, Failed }

@Immutable
data class TransferItem(
    val key:String,val title:String,val subtitle:String?,val artworkUrl:String?,
    val state:TransferState,val progress:Float=0f,val songId:String?=null,
)

@Immutable
data class TransferBatch(val items:List<TransferItem> = emptyList()) {
    val isEmpty:Boolean get()=items.isEmpty()
    val isRunning:Boolean get() {
        for(item in items) if(item.state==TransferState.Waiting||item.state==TransferState.Running) return true
        return false
    }
    val doneCount:Int get()=items.count{it.state==TransferState.Done}
    val fraction:Float get() {
        if(items.isEmpty()) return 0f
        var total=0.0
        for(item in items) total+=when(item.state) {
            TransferState.Done,TransferState.Failed->1.0
            TransferState.Waiting->0.0
            TransferState.Running->if(item.progress.isFinite()) item.progress.coerceIn(0f,1f).toDouble() else 0.0
        }
        return (total/items.size).toFloat()
    }
    val finishedSongIds:List<String> get()=buildList {
        for(item in items) if(item.state==TransferState.Done) item.songId?.let(::add)
    }
}
